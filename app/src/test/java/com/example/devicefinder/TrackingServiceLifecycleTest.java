package com.example.devicefinder;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.nio.charset.StandardCharsets;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TrackingServiceLifecycleTest {
    public static class BlockingSecondaryListenerService extends TrackingService {
        static volatile CountDownLatch packetEntered;
        static volatile CountDownLatch allowPacketProcessing;
        static volatile CountDownLatch interruptObserved;

        @Override
        void handleSecondaryLanRealtimePacket(DatagramSocket socket, DatagramPacket packet,
                long packetReceivedAtElapsedMs, LanChatDispatchContext ingressContext) {
            CountDownLatch entered = packetEntered;
            CountDownLatch release = allowPacketProcessing;
            CountDownLatch interrupted = interruptObserved;
            if (entered != null) entered.countDown();
            boolean sawInterrupt = false;
            while (release != null && release.getCount() > 0L) {
                try {
                    release.await();
                } catch (InterruptedException expectedDuringDestroy) {
                    sawInterrupt = true;
                }
            }
            if (sawInterrupt && interrupted != null) interrupted.countDown();
            super.handleSecondaryLanRealtimePacket(
                    socket, packet, packetReceivedAtElapsedMs, ingressContext);
        }
    }


    private static Field declaredField(Object target, String name) throws Exception {
        Class<?> type = target.getClass();
        while (type != null) {
            try {
                Field field = type.getDeclaredField(name);
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException notDeclaredHere) {
                type = type.getSuperclass();
            }
        }
        throw new NoSuchFieldException(name);
    }

    private static Object field(Object target, String name) throws Exception {
        return declaredField(target, name).get(target);
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        Class<?> type = target.getClass();
        while (type != null) {
            try {
                Field field = type.getDeclaredField(name);
                field.setAccessible(true);
                field.set(target, value);
                return;
            } catch (NoSuchFieldException notDeclaredHere) {
                type = type.getSuperclass();
            }
        }
        throw new NoSuchFieldException(name);
    }

    private static boolean booleanField(Object target, String name) throws Exception {
        return declaredField(target, name).getBoolean(target);
    }

    @Test
    public void recoveredCompletePathPlanUpgradesLegacyPrimaryListenerOwnership() {
        LanChatListenerInstance legacy =
                new LanChatListenerInstance("wifi:legacy-primary", 1L);
        assertTrue(TrackingService.requiresPathOwnedPrimaryListenerRestart(legacy, true));
        assertFalse(TrackingService.requiresPathOwnedPrimaryListenerRestart(legacy, false));
        assertFalse(TrackingService.requiresPathOwnedPrimaryListenerRestart(null, true));

        LanPathIdentity identity = new LanPathIdentity(
                LanNetworkPath.Kind.LOCAL_INTERFACE_CANDIDATE, null, "wlan0");
        LanPathVersion version = new LanPathVersion("epoch-A", identity, 1L);
        LanChatListenerInstance pathOwned =
                new LanChatListenerInstance("LOCAL_INTERFACE_CANDIDATE|wlan0", version);
        assertFalse(TrackingService.requiresPathOwnedPrimaryListenerRestart(pathOwned, true));
    }

    @Test
    public void destroyClosesIngressAndInterruptsOwnedWorkers() throws Exception {
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService service = controller.get();
        Thread startup = (Thread) field(service, "startupThread");
        Thread listener = (Thread) field(service, "rescueListenerThread");
        DatagramSocket ingress = (DatagramSocket) field(service, "rescueSocketRef");

        controller.destroy();

        // Startup cancellation is asynchronous; give the worker a bounded opportunity
        // to observe serviceDestroyed and unwind before asserting its terminal state.
        if (startup != null && startup != Thread.currentThread()) {
            startup.join(1000L);
        }

        assertTrue("service must publish teardown before returning",
                booleanField(service, "serviceDestroyed"));
        assertNull("UDP ingress reference must be revoked", field(service, "rescueSocketRef"));
        if (ingress != null) {
            assertTrue("published UDP ingress must be closed", ingress.isClosed());
        }
        if (startup != null) {
            assertTrue("startup worker must be interrupted or already terminated",
                    startup.isInterrupted() || !startup.isAlive());
        }
        if (listener != null) {
            assertTrue("listener worker must be interrupted or already terminated",
                    listener.isInterrupted() || !listener.isAlive());
        }
    }

    @Test
    public void destroyRevokesAndStopsSecondaryListenerWorker() throws Exception {
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService service = controller.get();
        LanPathLifecycle lifecycle = (LanPathLifecycle) field(service, "lanPathLifecycle");
        LanChatListenerRuntime runtime =
                (LanChatListenerRuntime) field(service, "lanChatListenerRuntime");

        // Add a deterministic synthetic secondary path without replacing any path already
        // published by this Service. The test does not depend on host Wi-Fi topology.
        LanNetworkPath secondaryPath = LanNetworkPath.localInterfaceCandidate(
                "test-secondary-destroy",
                (Inet4Address) InetAddress.getByName("192.168.44.2"),
                24,
                (Inet4Address) InetAddress.getByName("192.168.44.255"));
        List<LanNetworkPath> completePlan = new ArrayList<>();
        LanPathLifecycle.Snapshot current = lifecycle.currentSnapshot();
        if (current != null) completePlan.addAll(current.paths());
        completePlan.add(secondaryPath);
        lifecycle.reconcileCompletePlan(completePlan);
        LanPathVersion version = lifecycle.versionFor(secondaryPath.identity());
        assertNotNull("synthetic secondary path must receive a current generation", version);

        LanPathResourceOwner owner = new LanPathResourceOwner(version, lifecycle);
        LanChatListenerInstance instance =
                new LanChatListenerInstance(secondaryPath.diagnosticFingerprint(), version, owner);
        DatagramSocket socket = new DatagramSocket(null);
        socket.bind(new java.net.InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0));
        assertTrue("secondary instance must attach its socket", instance.attachSocket(socket));
        assertTrue("secondary instance must be installed", runtime.installInstance(instance));
        runtime.register(instance.pathFingerprint, socket, version, owner);

        CountDownLatch workerStarted = new CountDownLatch(1);
        CountDownLatch workerExited = new CountDownLatch(1);
        Thread worker = new Thread(() -> {
            workerStarted.countDown();
            try {
                new CountDownLatch(1).await();
            } catch (InterruptedException expectedDuringDestroy) {
                Thread.currentThread().interrupt();
            } finally {
                workerExited.countDown();
            }
        }, "test-secondary-listener-worker");
        assertTrue("secondary instance must attach its worker", instance.attachThread(worker));
        worker.start();
        assertTrue("secondary worker must enter its receive-loop stand-in",
                workerStarted.await(1L, TimeUnit.SECONDS));

        controller.destroy();

        assertTrue("Service Destroy must revoke the secondary instance",
                instance.isStopRequested());
        assertFalse("Service Destroy must revoke the secondary Path Owner", owner.isActive());
        assertTrue("secondary UDP socket must close", socket.isClosed());
        assertNull("secondary Lease must be removed", runtime.get(instance.pathFingerprint));
        assertNull("secondary Instance must be removed", runtime.getInstance(instance.pathFingerprint));
        assertTrue("secondary worker must observe interruption and exit",
                workerExited.await(1L, TimeUnit.SECONDS));
        worker.join(1000L);
        assertFalse("secondary worker must be terminated", worker.isAlive());
    }

    @Test
    public void destroyStopsProductionSecondaryReceiveLoopDuringPacketProcessing() throws Exception {
        CountDownLatch packetEntered = new CountDownLatch(1);
        CountDownLatch allowPacketProcessing = new CountDownLatch(1);
        CountDownLatch interruptObserved = new CountDownLatch(1);
        BlockingSecondaryListenerService.packetEntered = packetEntered;
        BlockingSecondaryListenerService.allowPacketProcessing = allowPacketProcessing;
        BlockingSecondaryListenerService.interruptObserved = interruptObserved;
        ServiceController<BlockingSecondaryListenerService> controller =
                Robolectric.buildService(BlockingSecondaryListenerService.class).create();
        DatagramSocket sender = null;
        boolean destroyed = false;
        Thread worker = null;
        try {
            BlockingSecondaryListenerService service = controller.get();
            Thread startup = (Thread) field(service, "startupThread");
            if (startup != null) {
                startup.interrupt();
                startup.join(1000L);
            }

            LanPathLifecycle lifecycle = (LanPathLifecycle) field(service, "lanPathLifecycle");
            LanChatListenerRuntime runtime =
                    (LanChatListenerRuntime) field(service, "lanChatListenerRuntime");
            LanNetworkPath secondaryPath = LanNetworkPath.localInterfaceCandidate(
                    "test-secondary-loopback",
                    (Inet4Address) InetAddress.getByName("127.0.0.1"),
                    8,
                    null);
            List<LanNetworkPath> completePlan = new ArrayList<>();
            LanPathLifecycle.Snapshot current = lifecycle.currentSnapshot();
            if (current != null) completePlan.addAll(current.paths());
            completePlan.add(secondaryPath);
            lifecycle.reconcileCompletePlan(completePlan);
            LanPathVersion version = lifecycle.versionFor(secondaryPath.identity());
            assertNotNull("loopback secondary path must receive a current generation", version);

            Constructor<LanChatListenerPathPlan> planConstructor =
                    LanChatListenerPathPlan.class.getDeclaredConstructor(
                            LanNetworkPath.class, List.class);
            planConstructor.setAccessible(true);
            LanChatListenerPathPlan plan = planConstructor.newInstance(
                    secondaryPath, Collections.singletonList(secondaryPath));
            setField(service, "lanChatListenerPathPlan", plan);

            Method startListener = TrackingService.class.getDeclaredMethod(
                    "startSecondaryLanChatListener", LanNetworkPath.class, LanPathVersion.class);
            startListener.setAccessible(true);
            startListener.invoke(service, secondaryPath, version);

            String fingerprint = secondaryPath.diagnosticFingerprint();
            LanChatListenerInstance instance = null;
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3L);
            while (System.nanoTime() < deadline) {
                instance = runtime.getInstance(fingerprint);
                if (instance != null && instance.socket() != null
                        && runtime.get(fingerprint) != null) break;
                Thread.sleep(10L);
            }
            assertNotNull("production secondary listener instance must be installed", instance);
            assertNotNull("production secondary listener must publish its socket", instance.socket());
            assertNotNull("production secondary listener must publish its Lease",
                    runtime.get(fingerprint));
            worker = instance.thread();
            assertNotNull("production secondary listener must own its receive worker", worker);

            sender = new DatagramSocket();
            byte[] payload = "hold-secondary-handler".getBytes(StandardCharsets.UTF_8);
            sender.send(new DatagramPacket(payload, payload.length,
                    InetAddress.getByName("127.0.0.1"), 8888));
            assertTrue("real UDP receive loop must enter packet processing",
                    packetEntered.await(2L, TimeUnit.SECONDS));

            controller.destroy();
            destroyed = true;

            assertTrue("Destroy must revoke the active secondary instance",
                    instance.isStopRequested());
            assertFalse("Destroy must revoke the secondary Path Owner", instance.resourceOwner.isActive());
            assertTrue("Destroy must close the production receive socket", instance.socket().isClosed());
            assertNull("Destroy must remove the secondary Lease", runtime.get(fingerprint));
            assertNull("Destroy must remove the secondary Instance", runtime.getInstance(fingerprint));
            assertTrue("in-flight packet processing must observe Worker interruption",
                    interruptObserved.await(1L, TimeUnit.SECONDS));
            assertTrue("the deliberately blocked in-flight handler remains owned until released",
                    worker.isAlive());

            allowPacketProcessing.countDown();
            worker.join(1500L);
            assertFalse("production secondary receive worker must exit after packet handling unwinds",
                    worker.isAlive());
        } finally {
            allowPacketProcessing.countDown();
            if (sender != null) sender.close();
            if (!destroyed) controller.destroy();
            BlockingSecondaryListenerService.packetEntered = null;
            BlockingSecondaryListenerService.allowPacketProcessing = null;
            BlockingSecondaryListenerService.interruptObserved = null;
        }
    }

    @Test
    public void recreatedServiceGetsFreshInstanceIdentityAndLiveLifecycleState() throws Exception {
        ServiceController<TrackingService> firstController =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService first = firstController.get();
        String firstId = (String) field(first, "serviceInstanceId");
        firstController.destroy();

        ServiceController<TrackingService> secondController =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService second = secondController.get();
        try {
            String secondId = (String) field(second, "serviceInstanceId");
            assertNotNull(firstId);
            assertNotNull(secondId);
            assertNotEquals("a recreated service must own a new instance identity",
                    firstId, secondId);
            assertFalse("new service must not inherit destroyed state",
                    booleanField(second, "serviceDestroyed"));
        } finally {
            secondController.destroy();
        }
    }
}
