package com.example.devicefinder;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.lang.reflect.Field;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TrackingServiceLifecycleTest {
    private static Object field(Object target, String name) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(target);
    }

    private static boolean booleanField(Object target, String name) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.getBoolean(target);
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
    public void destroyRevokesAndStopsSecondaryListenerWorkerBeforeStoreDrain() throws Exception {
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
