package com.example.devicefinder;

import static org.junit.Assert.*;

import android.content.Context;
import android.net.ConnectivityManager;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.annotation.Config;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Enumeration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TrackingServicePrimaryListenerUdpLoopIntegrationTest {
    public static class LifecycleTestService extends TrackingService {
        volatile CountDownLatch stopSnapshotEntered = new CountDownLatch(1);
        volatile CountDownLatch allowStopSnapshot = new CountDownLatch(1);
        volatile boolean pauseStopSnapshot;
        volatile boolean observedStopSnapshot;
        volatile Runnable scheduledRetry;
        volatile long scheduledDelayMs = -1L;

        @Override
        boolean capturePrimaryListenerStopIntent(LanChatListenerInstance instance) {
            boolean snapshot = super.capturePrimaryListenerStopIntent(instance);
            observedStopSnapshot = snapshot;
            if (pauseStopSnapshot) {
                stopSnapshotEntered.countDown();
                try {
                    if (!allowStopSnapshot.await(5, TimeUnit.SECONDS)) {
                        throw new AssertionError("stop snapshot barrier timed out");
                    }
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new AssertionError("stop snapshot barrier interrupted", interrupted);
                }
            }
            return snapshot;
        }

        @Override
        boolean postLanChatListenerRetry(Runnable callback, long delayMs) {
            scheduledRetry = callback;
            scheduledDelayMs = delayMs;
            return true;
        }
    }

    private static final String DB_NAME = "lan_p2p_delivery.db";
    private static final String PEER_ID = "primary-loop-peer";
    private static final String MESSAGE_ID = "primary-loop-ack";
    private static final String LATE_MESSAGE_ID = "primary-loop-late-ack";

    private ServiceController<LifecycleTestService> controller;
    private LifecycleTestService service;
    private LanChatStore store;
    private LanChatListenerRuntime runtime;
    private LanChatPathRegistry registry;
    private LanPathLifecycle lifecycle;
    private LanNetworkPath path;
    private LanPathVersion pathVersion;
    private LanPathResourceOwner owner;
    private LanChatListenerRuntime.Lease lease;
    private DatagramSocket peerSocket;
    private Inet4Address localAddress;
    private int prefixLength;

    @Before public void setUp() throws Exception {
        RuntimeEnvironment.getApplication().deleteDatabase(DB_NAME);
        controller = Robolectric.buildService(LifecycleTestService.class).create();
        service = controller.get();
        runtime = (LanChatListenerRuntime) getField(service, "lanChatListenerRuntime");
        // Finish real startup and retire its listeners before publishing the deterministic
        // Path snapshot. The receive loop under test is started afresh through production code.
        awaitStartupAndQuiesceLanListeners();
        store = (LanChatStore) getField(service, "lanChatStore");
        registry = (LanChatPathRegistry) getField(service, "lanChatPathRegistry");
        lifecycle = (LanPathLifecycle) getField(service, "lanPathLifecycle");

        localAddress = findSiteLocalAddress();
        prefixLength = findPrefixLength(localAddress);
        peerSocket = new DatagramSocket(new InetSocketAddress(localAddress, 8887));
        peerSocket.setSoTimeout(2000);

        path = LanNetworkPath.localInterfaceCandidate(
                "primary-loop-test-iface", localAddress, prefixLength, findBroadcast(localAddress));
        LanTransferPathSet pathSet = LanTransferPathSet.select(
                Collections.<LanNetworkPath>emptyList(),
                Collections.singletonList(path),
                Collections.<String>emptySet());
        LanChatListenerPathPlan plan = LanChatListenerPathPlan.from(pathSet);
        lifecycle.reconcileCompletePlan(Collections.singletonList(path));
        pathVersion = lifecycle.versionFor(path.identity());
        assertNotNull(pathVersion);
        setField(service, "lanChatListenerPathPlan", plan);
        setField(service, "lanChatPathPlanReady", true);

        // The startup listener was fully retired before this deterministic Path was published.
        // Start a fresh production listener so its Lease belongs to this exact PathVersion.
        invoke(service, "triggerRescueListener");
        // The new worker binds UDP/8888, publishes its Runtime/Registry Lease, and runs
        // the production receive loop; no test-side receive/dispatch seam is used here.
        awaitListenerReady();
        awaitLanListenerState("READY");
        assertTrue("READY must be backed by the exact active primary Listener",
                (Boolean) getField(service, "lanListenerReady"));
        assertEquals("READY", service.getSharedPreferences(
                "device_finder_prefs", Context.MODE_PRIVATE)
                .getString("lan_listener_state_v1", ""));
        lease = runtime.get(path.diagnosticFingerprint());
        assertNotNull(lease);
        owner = lease.resourceOwner;
        assertNotNull(owner);
        assertTrue(runtime.isCurrent(lease));

        long now = android.os.SystemClock.elapsedRealtime();
        registry.recordVerifiedPeer(PEER_ID, path.diagnosticFingerprint(),
                new InetSocketAddress(localAddress, peerSocket.getLocalPort()),
                now, now + 120000L, lease.socket, lease.generation);
        assertTrue(store.enqueueWithRecipientSnapshot(MESSAGE_ID, "local-sender",
                "primary receive loop ACK", System.currentTimeMillis(),
                Collections.singletonMap(PEER_ID,
                        new InetSocketAddress(localAddress, peerSocket.getLocalPort()))));
    }

    @After public void tearDown() throws Exception {
        if (peerSocket != null) peerSocket.close();
        List<Thread> listenerWorkers = new ArrayList<>();
        DatagramSocket primarySocket = null;
        if (service != null) {
            Object socket = getField(service, "rescueSocketRef");
            if (socket instanceof DatagramSocket) primarySocket = (DatagramSocket) socket;
            Object primaryWorkerObject = getField(service, "rescueListenerThread");
            if (primaryWorkerObject instanceof Thread) {
                listenerWorkers.add((Thread) primaryWorkerObject);
            }
            Object current = getField(service, "activeLanChatListenerInstance");
            if (current instanceof LanChatListenerInstance) {
                Thread activeWorker = ((LanChatListenerInstance) current).thread();
                if (activeWorker != null && !listenerWorkers.contains(activeWorker)) {
                    listenerWorkers.add(activeWorker);
                }
            }
            for (LanChatListenerInstance instance : runtime == null
                    ? Collections.<LanChatListenerInstance>emptyList() : runtime.instanceSnapshot()) {
                Thread worker = instance == null ? null : instance.thread();
                if (worker != null && !listenerWorkers.contains(worker)) listenerWorkers.add(worker);
            }
        }
        if (controller != null) controller.destroy();
        for (Thread worker : listenerWorkers) {
            if (worker != Thread.currentThread()) {
                worker.join(5_000L);
                assertFalse("Service destroy must terminate primary Listener worker: "
                        + worker.getName(), worker.isAlive());
            }
        }
        if (primarySocket != null) {
            assertTrue("Service destroy must close the primary UDP ingress socket",
                    primarySocket.isClosed());
        }
        if (runtime != null) {
            assertTrue("Service destroy must retire all primary Listener instances",
                    runtime.instanceSnapshot().isEmpty());
        }
        RuntimeEnvironment.getApplication().deleteDatabase(DB_NAME);
    }

    @Test public void authenticatedAckIsReceivedByProductionPrimaryListenerLoop() throws Exception {
        sendAck(MESSAGE_ID);
        awaitTargetAck(MESSAGE_ID, true);
        assertTrue(store.allTargetsAcked(MESSAGE_ID));

        // Revoke the exact resource incarnation while retaining the already captured
        // listener thread. A later datagram must not mutate the durable recipient ledger.
        assertTrue(owner.isActive());
        owner.revoke();
        runtime.remove(lease);
        assertFalse(runtime.isCurrent(lease));
        assertTrue(store.enqueueWithRecipientSnapshot(LATE_MESSAGE_ID, "local-sender",
                "late ACK must be rejected", System.currentTimeMillis(),
                Collections.singletonMap(PEER_ID,
                        new InetSocketAddress(localAddress, peerSocket.getLocalPort()))));

        sendAck(LATE_MESSAGE_ID);
        awaitTargetAck(LATE_MESSAGE_ID, false);
        assertFalse(store.isTargetAcked(LATE_MESSAGE_ID, PEER_ID));
        assertFalse(store.allTargetsAcked(LATE_MESSAGE_ID));
    }

    @Test public void idleListenerBlocksWithoutPollingAndSocketCloseWakesRestart() throws Exception {
        DatagramSocket oldSocket = (DatagramSocket) getField(service, "rescueSocketRef");
        Thread oldThread = (Thread) getField(service, "rescueListenerThread");
        assertNotNull(oldSocket);
        assertNotNull(oldThread);
        assertEquals("primary receive loop must block indefinitely while idle", 0,
                oldSocket.getSoTimeout());
        assertTrue(oldThread.isAlive());

        // With no datagrams or timeout, the receive worker remains parked rather than
        // waking every few seconds to poll lifecycle flags.
        Thread.sleep(350L);
        assertTrue("idle blocking receive worker should remain alive", oldThread.isAlive());
        assertFalse(oldSocket.isClosed());

        invoke(service, "requestRescueListenerRestart",
                new Class<?>[]{String.class}, "blocking-receive-wakeup-test");
        awaitThreadStopped(oldThread);
        awaitListenerReady();
        awaitLanListenerState("READY");

        DatagramSocket replacementSocket = (DatagramSocket) getField(service, "rescueSocketRef");
        Thread replacementThread = (Thread) getField(service, "rescueListenerThread");
        assertNotNull(replacementSocket);
        assertNotNull(replacementThread);
        assertNotSame("restart must publish a new socket incarnation", oldSocket, replacementSocket);
        assertNotSame("restart must publish a new receive worker", oldThread, replacementThread);
        assertEquals("replacement listener must also use blocking receive", 0,
                replacementSocket.getSoTimeout());
        assertTrue(replacementThread.isAlive());
        assertTrue("replacement Lease must be current", runtime.isCurrent(
                runtime.get(path.diagnosticFingerprint())));
    }

    @Test public void unexpectedPrimarySocketCloseCountsExactlyOneFailureAndSchedulesOneRetry()
            throws Exception {
        LanChatListenerInstance instance =
                (LanChatListenerInstance) getField(service, "activeLanChatListenerInstance");
        DatagramSocket socket = (DatagramSocket) getField(service, "rescueSocketRef");
        Thread worker = (Thread) getField(service, "rescueListenerThread");
        assertNotNull(instance);
        assertNotNull(socket);
        assertNotNull(worker);
        service.scheduledRetry = null;
        service.scheduledDelayMs = -1L;

        socket.close();
        awaitThreadStopped(worker);
        awaitLanListenerState("FAILED");
        assertFalse((Boolean) getField(service, "lanListenerReady"));

        LanChatListenerRetryBackoff backoff =
                (LanChatListenerRetryBackoff) getField(service, "lanChatListenerRetryBackoff");
        assertEquals("a genuine receive failure must be counted once", 1, backoff.failureCount());
        assertNotNull("a genuine failure must schedule one retry", service.scheduledRetry);
        assertEquals("first failure uses the existing 3x bounded backoff", 15_000L,
                service.scheduledDelayMs);
        assertNull(getField(service, "activeLanChatListenerInstance"));
    }

    @Test public void intentionalStopVisibleBeforeFailureSnapshotDoesNotCountOrRetry()
            throws Exception {
        LanChatListenerInstance instance =
                (LanChatListenerInstance) getField(service, "activeLanChatListenerInstance");
        DatagramSocket socket = (DatagramSocket) getField(service, "rescueSocketRef");
        Thread worker = (Thread) getField(service, "rescueListenerThread");
        service.scheduledRetry = null;
        instance.requestStop();
        socket.close();
        awaitThreadStopped(worker);
        awaitLanListenerState("STARTING");
        assertFalse((Boolean) getField(service, "lanListenerReady"));

        LanChatListenerRetryBackoff backoff =
                (LanChatListenerRetryBackoff) getField(service, "lanChatListenerRetryBackoff");
        assertEquals(0, backoff.failureCount());
        assertNull("intentional stop must not create a retry", service.scheduledRetry);
    }

    @Test public void stopAfterFailureSnapshotCannotRetroactivelySuppressObservedFailure()
            throws Exception {
        LanChatListenerInstance instance =
                (LanChatListenerInstance) getField(service, "activeLanChatListenerInstance");
        DatagramSocket socket = (DatagramSocket) getField(service, "rescueSocketRef");
        Thread worker = (Thread) getField(service, "rescueListenerThread");
        service.pauseStopSnapshot = true;
        service.stopSnapshotEntered = new CountDownLatch(1);
        service.allowStopSnapshot = new CountDownLatch(1);
        service.scheduledRetry = null;
        try {
            socket.close();
            assertTrue("finalizer must expose the pre-cleanup stop snapshot",
                    service.stopSnapshotEntered.await(5, TimeUnit.SECONDS));
            assertFalse("the observed failure had no prior stop request", service.observedStopSnapshot);
            instance.requestStop();
            service.allowStopSnapshot.countDown();
            awaitThreadStopped(worker);

            LanChatListenerRetryBackoff backoff =
                    (LanChatListenerRetryBackoff) getField(service, "lanChatListenerRetryBackoff");
            assertEquals(1, backoff.failureCount());
            awaitLanListenerState("FAILED");
            assertFalse((Boolean) getField(service, "lanListenerReady"));
            assertNotNull("a post-snapshot stop cannot erase the classified failure",
                    service.scheduledRetry);
        } finally {
            service.allowStopSnapshot.countDown();
        }
    }

    @Test public void stalePrimaryFinalizerCannotMutateReplacementOwnerOrFailureBudget()
            throws Exception {
        LanChatListenerInstance oldInstance =
                (LanChatListenerInstance) getField(service, "activeLanChatListenerInstance");
        DatagramSocket oldSocket = (DatagramSocket) getField(service, "rescueSocketRef");
        Thread oldWorker = (Thread) getField(service, "rescueListenerThread");
        LanChatListenerRuntime runtime =
                (LanChatListenerRuntime) getField(service, "lanChatListenerRuntime");
        service.pauseStopSnapshot = true;
        service.stopSnapshotEntered = new CountDownLatch(1);
        service.allowStopSnapshot = new CountDownLatch(1);
        service.scheduledRetry = null;
        DatagramSocket replacementSocket = null;
        LanChatListenerInstance replacementInstance = null;
        try {
            oldSocket.close();
            assertTrue(service.stopSnapshotEntered.await(5, TimeUnit.SECONDS));

            // Model a replacement owner becoming authoritative while this old finalizer is paused.
            assertTrue(runtime.removeInstance(oldInstance));
            replacementInstance =
                    new LanChatListenerInstance("replacement-primary-path", 77L);
            replacementSocket = new DatagramSocket(0);
            Thread replacementWorker = new Thread(() -> { }, "replacement-primary-listener");
            assertTrue(replacementInstance.attachSocket(replacementSocket));
            assertTrue(replacementInstance.attachThread(replacementWorker));
            assertTrue(runtime.installInstance(replacementInstance));
            setField(service, "activeLanChatListenerInstance", replacementInstance);
            setField(service, "rescueListenerThread", replacementWorker);
            setField(service, "isListeningForRescue", true);
            setField(service, "rescueSocketRef", replacementSocket);
            setField(service, "rescueSocketPathFingerprint", replacementInstance.pathFingerprint);
            setField(service, "multicastLockOwner", replacementInstance);
            // Model the production replacement admission's STARTING publication.
            setField(service, "lanListenerState", "STARTING");
            setField(service, "lanListenerReady", false);

            service.allowStopSnapshot.countDown();
            awaitThreadStopped(oldWorker);

            LanChatListenerRetryBackoff backoff =
                    (LanChatListenerRetryBackoff) getField(service, "lanChatListenerRetryBackoff");
            assertEquals("a stale owner must not charge the replacement's failure budget",
                    0, backoff.failureCount());
            assertNull("a stale owner must not schedule a replacement retry", service.scheduledRetry);
            assertSame(replacementInstance, getField(service, "activeLanChatListenerInstance"));
            assertEquals("STARTING", getField(service, "lanListenerState"));
            assertFalse((Boolean) getField(service, "lanListenerReady"));
            assertSame(replacementWorker, getField(service, "rescueListenerThread"));
            assertSame(replacementSocket, getField(service, "rescueSocketRef"));
            assertSame(replacementInstance, getField(service, "multicastLockOwner"));
            assertFalse(replacementSocket.isClosed());
        } finally {
            service.allowStopSnapshot.countDown();
            // This synthetic replacement is only an ownership-race fixture, not a live
            // Path registration; remove its registry entry before the shared Service teardown.
            if (replacementInstance != null) runtime.removeInstance(replacementInstance);
            if (replacementSocket != null) replacementSocket.close();
        }
    }

    private void awaitThreadStopped(Thread thread) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
        while (System.nanoTime() < deadline && thread.isAlive()) Thread.sleep(5L);
        assertFalse("closing the listener socket must wake and terminate its receive worker",
                thread.isAlive());
    }

    private void sendAck(String messageId) throws Exception {
        String localDeviceId = (String) invoke(service, "getUniqueDeviceId");
        JSONObject ack = LanP2pProtocol.create("chat.ack", PEER_ID, "android", "android-main");
        ack.put("target_peer_id", localDeviceId);
        ack.put("message_id", messageId);
        ack.put("status", "stored");
        byte[] bytes = LanP2pProtocol.encode(ack, "your_private_secret_key");
        peerSocket.send(new DatagramPacket(bytes, bytes.length, localAddress, 8888));
    }

    /**
     * Finish real Service startup and retire its callback/Listener owners before installing
     * the synthetic Path. This keeps the production UDP receive loop under test while
     * preventing startup reconciliation from racing the deterministic Path snapshot.
     */
    private void awaitStartupAndQuiesceLanListeners() throws Exception {
        Thread startup = (Thread) getField(service, "startupThread");
        if (startup != null && startup != Thread.currentThread()) {
            startup.join(15_000L);
            assertFalse("TrackingService startup worker must finish before synthetic Path installation",
                    startup.isAlive());
        }

        ConnectivityManager connectivity = (ConnectivityManager)
                service.getSystemService(Context.CONNECTIVITY_SERVICE);
        Method cleanupCallbacks = TrackingService.class.getDeclaredMethod(
                "cleanupNetworkCallbacks", ConnectivityManager.class);
        cleanupCallbacks.setAccessible(true);
        assertTrue("startup NetworkCallbacks must be unregistered before fixture installation",
                (Boolean) cleanupCallbacks.invoke(service, connectivity));
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        setField(service, "lanChatListenerPathPlan", null);
        List<Thread> workers = new ArrayList<>();
        Thread primaryWorker = (Thread) getField(service, "rescueListenerThread");
        if (primaryWorker != null) workers.add(primaryWorker);
        for (LanChatListenerInstance instance : runtime.instanceSnapshot()) {
            Thread worker = instance == null ? null : instance.thread();
            if (worker != null && !workers.contains(worker)) workers.add(worker);
        }

        Method closeIngress = TrackingService.class.getDeclaredMethod("closeLanChatIngressSocket");
        closeIngress.setAccessible(true);
        closeIngress.invoke(service);
        for (Thread worker : workers) {
            if (worker != Thread.currentThread()) {
                worker.join(5_000L);
                assertFalse("startup Listener worker must exit before synthetic Path installation: "
                        + worker.getName(), worker.isAlive());
            }
        }

        ((Handler) getField(service, "handler")).removeCallbacksAndMessages(null);
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertNull("startup primary Listener must be retired before synthetic Path installation",
                getField(service, "activeLanChatListenerInstance"));
        assertFalse("startup primary Listener running flag must be cleared",
                (Boolean) getField(service, "isListeningForRescue"));
        assertTrue("all startup Listener instances must be retired", runtime.instanceSnapshot().isEmpty());
    }

    private void awaitLanListenerState(String expected) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(4L);
        while (!expected.equals(getField(service, "lanListenerState"))
                && System.nanoTime() < deadline) Thread.sleep(10L);
        assertEquals("LAN Listener readiness must reach " + expected,
                expected, getField(service, "lanListenerState"));
    }

    private void awaitListenerReady() throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (System.nanoTime() < deadline) {
            Object socket = getField(service, "rescueSocketRef");
            LanChatListenerRuntime.Lease current = runtime.get(path.diagnosticFingerprint());
            if (socket instanceof DatagramSocket && current != null
                    && current.socket == socket && runtime.isCurrent(current)) return;
            Thread.sleep(10L);
        }
        fail("TrackingService primary listener did not publish a current UDP/8888 Lease");
    }

    private void awaitTargetAck(String messageId, boolean expected) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
        while (System.nanoTime() < deadline) {
            if (store.isTargetAcked(messageId, PEER_ID) == expected) return;
            Thread.sleep(10L);
        }
        assertEquals(expected, store.isTargetAcked(messageId, PEER_ID));
    }

    private static Inet4Address findSiteLocalAddress() throws Exception {
        Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
        while (interfaces != null && interfaces.hasMoreElements()) {
            NetworkInterface network = interfaces.nextElement();
            if (!network.isUp() || network.isLoopback()) continue;
            for (InterfaceAddress item : network.getInterfaceAddresses()) {
                InetAddress address = item.getAddress();
                if (address instanceof Inet4Address && address.isSiteLocalAddress()
                        && !address.isLoopbackAddress()) return (Inet4Address) address;
            }
        }
        throw new AssertionError("CI runner has no usable site-local IPv4 interface");
    }

    private static int findPrefixLength(Inet4Address address) throws Exception {
        Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
        while (interfaces != null && interfaces.hasMoreElements()) {
            for (InterfaceAddress item : interfaces.nextElement().getInterfaceAddresses()) {
                if (address.equals(item.getAddress())) {
                    short prefix = item.getNetworkPrefixLength();
                    if (prefix >= 1 && prefix <= 30) return prefix;
                }
            }
        }
        throw new AssertionError("CI site-local IPv4 interface has no broadcast-capable prefix");
    }

    private static Inet4Address findBroadcast(Inet4Address address) throws Exception {
        Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
        while (interfaces != null && interfaces.hasMoreElements()) {
            for (InterfaceAddress item : interfaces.nextElement().getInterfaceAddresses()) {
                if (address.equals(item.getAddress())
                        && item.getBroadcast() instanceof Inet4Address)
                    return (Inet4Address) item.getBroadcast();
            }
        }
        byte[] bytes = address.getAddress().clone();
        bytes[3] = (byte) 255;
        return (Inet4Address) InetAddress.getByAddress(bytes);
    }

    private static Field findField(Class<?> type, String name) throws NoSuchFieldException {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            try {
                return current.getDeclaredField(name);
            } catch (NoSuchFieldException ignored) {
                // Test services subclass TrackingService; continue through the superclass chain.
            }
        }
        throw new NoSuchFieldException(name);
    }

    private static Method findMethod(Class<?> type, String name, Class<?>... parameterTypes)
            throws NoSuchMethodException {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            try {
                return current.getDeclaredMethod(name, parameterTypes);
            } catch (NoSuchMethodException ignored) {
                // Private production seams are declared on TrackingService, not the test subclass.
            }
        }
        throw new NoSuchMethodException(name);
    }

    private static Object getField(Object target, String name) throws Exception {
        Field field = findField(target.getClass(), name);
        field.setAccessible(true);
        return field.get(target);
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        Field field = findField(target.getClass(), name);
        field.setAccessible(true);
        field.set(target, value);
    }

    private static Object invoke(Object target, String name,
            Class<?>[] parameterTypes, Object... arguments) throws Exception {
        Method method = findMethod(target.getClass(), name, parameterTypes);
        method.setAccessible(true);
        return method.invoke(target, arguments);
    }

    private static Object invoke(Object target, String name) throws Exception {
        Method method = findMethod(target.getClass(), name);
        method.setAccessible(true);
        return method.invoke(target);
    }
}
