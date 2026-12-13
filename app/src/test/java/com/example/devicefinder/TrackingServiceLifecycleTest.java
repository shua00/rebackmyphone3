package com.example.devicefinder;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import android.location.LocationListener;
import android.net.ConnectivityManager;
import org.robolectric.shadows.ShadowNetwork;
import android.net.NetworkCapabilities;
import android.net.LinkProperties;
import android.net.Network;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import java.util.concurrent.atomic.AtomicBoolean;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.SocketTimeoutException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TrackingServiceLifecycleTest {
    /** A controllable unbound UDP socket that exercises the real primary receive loop. */
    static final class TracingDatagramSocket extends DatagramSocket {
        final java.util.concurrent.atomic.AtomicInteger receiveCount =
                new java.util.concurrent.atomic.AtomicInteger();
        final CountDownLatch ackIngressCaptured = new CountDownLatch(1);
        final CountDownLatch allowAckIngress = new CountDownLatch(1);
        volatile String lastSource = "";
        volatile int lastSourcePort = -1;
        volatile int lastLength = -1;

        TracingDatagramSocket() throws java.net.SocketException {
            super((java.net.SocketAddress) null);
        }

        @Override public void receive(DatagramPacket packet) throws java.io.IOException {
            super.receive(packet);
            receiveCount.incrementAndGet();
            lastSource = packet.getAddress() == null ? "" : packet.getAddress().getHostAddress();
            lastSourcePort = packet.getPort();
            lastLength = packet.getLength();
            try {
                JSONObject envelope = LanP2pProtocol.decode(packet.getData(), packet.getOffset(),
                        packet.getLength(), "your_private_secret_key");
                if ("chat.ack".equals(envelope.optString("type"))) {
                    ackIngressCaptured.countDown();
                    // Robolectric Services share one application SharedPreferences file.
                    // Hold only the real ACK ingress until the test restores sender A's ID.
                    if (!allowAckIngress.await(5L, TimeUnit.SECONDS)) {
                        throw new java.net.SocketTimeoutException(
                                "test did not release authenticated ACK ingress");
                    }
                }
            } catch (java.net.SocketTimeoutException timeout) {
                throw timeout;
            } catch (Exception notAuthenticatedChatAck) {
                // Other authenticated packet types continue through the production loop.
            }
        }
    }

    /** Real socket seam: production listener bind/Lease/receive loop remain active. */
    public static class RealPrimaryListenerService extends TrackingService {
        final java.util.concurrent.CopyOnWriteArrayList<DatagramSocket> sockets =
                new java.util.concurrent.CopyOnWriteArrayList<>();
        final CountDownLatch firstSocketCreated = new CountDownLatch(1);
        final CountDownLatch secondSocketCreated = new CountDownLatch(1);

        @Override
        DatagramSocket createPrimaryListenerSocket() throws java.net.SocketException {
            DatagramSocket socket = new TracingDatagramSocket();
            sockets.add(socket);
            if (sockets.size() == 1) firstSocketCreated.countDown();
            if (sockets.size() == 2) secondSocketCreated.countDown();
            return socket;
        }
    }

    public static class DelayedPrimaryCleanupService extends TrackingService {
        final java.util.concurrent.CopyOnWriteArrayList<ControlledDatagramSocket> sockets =
                new java.util.concurrent.CopyOnWriteArrayList<>();
        final CountDownLatch firstSocketCreated = new CountDownLatch(1);
        final CountDownLatch secondSocketCreated = new CountDownLatch(1);
        final CountDownLatch oldFinallyEntered = new CountDownLatch(1);
        final CountDownLatch releaseOldFinally = new CountDownLatch(1);
        private final java.util.concurrent.atomic.AtomicBoolean delayFirstCleanup =
                new java.util.concurrent.atomic.AtomicBoolean(true);

        @Override
        DatagramSocket createPrimaryListenerSocket() throws java.net.SocketException {
            ControlledDatagramSocket socket = new ControlledDatagramSocket();
            sockets.add(socket);
            if (sockets.size() == 1) firstSocketCreated.countDown();
            if (sockets.size() == 2) secondSocketCreated.countDown();
            return socket;
        }

        @Override
        void onPrimaryListenerAfterCleanupBeforeRetry(LanChatListenerInstance instance) {
            if (delayFirstCleanup.compareAndSet(true, false)) {
                oldFinallyEntered.countDown();
                try { releaseOldFinally.await(10, TimeUnit.SECONDS); }
                catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                }
            }
        }
    }

    public static class ControlledPrimaryListenerService extends TrackingService {
        final java.util.concurrent.CopyOnWriteArrayList<ControlledDatagramSocket> sockets =
                new java.util.concurrent.CopyOnWriteArrayList<>();
        final CountDownLatch firstSocketCreated = new CountDownLatch(1);
        final CountDownLatch secondSocketCreated = new CountDownLatch(1);

        @Override
        DatagramSocket createPrimaryListenerSocket() throws java.net.SocketException {
            ControlledDatagramSocket socket = new ControlledDatagramSocket();
            sockets.add(socket);
            if (sockets.size() == 1) firstSocketCreated.countDown();
            if (sockets.size() == 2) secondSocketCreated.countDown();
            return socket;
        }
    }

    static class ControlledDatagramSocket extends DatagramSocket {
        private final CountDownLatch closed = new CountDownLatch(1);
        private volatile boolean bound;
        private volatile InetAddress localAddress;
        private volatile int localPort = -1;

        ControlledDatagramSocket() throws java.net.SocketException {
            super((java.net.SocketAddress) null);
        }
        @Override public void bind(java.net.SocketAddress address) throws java.net.SocketException {
            if (!(address instanceof java.net.InetSocketAddress))
                throw new java.net.SocketException("unexpected bind address");
            java.net.InetSocketAddress inet = (java.net.InetSocketAddress) address;
            localAddress = inet.getAddress();
            localPort = inet.getPort();
            bound = true;
        }
        @Override public boolean isBound() { return bound; }
        @Override public InetAddress getLocalAddress() {
            return localAddress == null ? InetAddress.getLoopbackAddress() : localAddress;
        }
        @Override public int getLocalPort() { return localPort; }
        @Override public void setReuseAddress(boolean value) {}
        @Override public void setBroadcast(boolean value) {}
        @Override public void setSoTimeout(int timeout) {}
        @Override public void receive(DatagramPacket packet) throws java.io.IOException {
            try { closed.await(); }
            catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new java.net.SocketException("controlled receive interrupted");
            }
            throw new java.net.SocketException("controlled socket closed");
        }
        @Override public void close() {
            super.close();
            closed.countDown();
        }
    }

    public static class FailOnceBindPrimaryListenerService extends TrackingService {
        final java.util.concurrent.CopyOnWriteArrayList<ControlledDatagramSocket> sockets =
                new java.util.concurrent.CopyOnWriteArrayList<>();
        final CountDownLatch firstSocketCreated = new CountDownLatch(1);
        final CountDownLatch secondSocketCreated = new CountDownLatch(1);
        final CountDownLatch firstCleanupComplete = new CountDownLatch(1);
        final CountDownLatch allowRetryScheduling = new CountDownLatch(1);

        @Override
        void onPrimaryListenerAfterCleanupBeforeRetry(LanChatListenerInstance instance) {
            if (firstCleanupComplete.getCount() != 0) {
                firstCleanupComplete.countDown();
                try { allowRetryScheduling.await(10, TimeUnit.SECONDS); }
                catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                }
            }
        }

        @Override
        DatagramSocket createPrimaryListenerSocket() throws java.net.SocketException {
            ControlledDatagramSocket socket = sockets.isEmpty()
                    ? new FailFirstBindDatagramSocket() : new ControlledDatagramSocket();
            sockets.add(socket);
            if (sockets.size() == 1) firstSocketCreated.countDown();
            if (sockets.size() == 2) secondSocketCreated.countDown();
            return socket;
        }
    }

    private static final class FailFirstBindDatagramSocket extends ControlledDatagramSocket {
        private boolean failed;
        FailFirstBindDatagramSocket() throws java.net.SocketException { super(); }
        @Override public void bind(java.net.SocketAddress address) throws java.net.SocketException {
            if (!failed) {
                failed = true;
                throw new java.net.BindException("deterministic first bind failure");
            }
            super.bind(address);
        }
    }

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
            while (release != null && release.getCount() > 0L) {
                try {
                    release.await();
                } catch (InterruptedException expectedDuringDestroy) {
                    if (interrupted != null) interrupted.countDown();
                }
            }
            super.handleSecondaryLanRealtimePacket(
                    socket, packet, packetReceivedAtElapsedMs, ingressContext);
        }
    }


    public static class BlockingPersistSecondaryListenerService extends TrackingService {
        static volatile CountDownLatch persistEntered;
        static volatile CountDownLatch allowPersist;
        static volatile CountDownLatch persistCompleted;
        static volatile boolean persisted;

        @Override
        boolean persistIncomingLanChat(String senderId, String messageId, String body,
                String displayName) {
            CountDownLatch entered = persistEntered;
            CountDownLatch release = allowPersist;
            CountDownLatch completed = persistCompleted;
            if (entered != null) entered.countDown();
            while (release != null && release.getCount() > 0L) {
                try {
                    release.await();
                } catch (InterruptedException unexpected) {
                    Thread.currentThread().interrupt();
                    if (completed != null) completed.countDown();
                    return false;
                }
            }
            boolean stored = super.persistIncomingLanChat(senderId, messageId, body, displayName);
            persisted = stored;
            if (completed != null) completed.countDown();
            return stored;
        }
    }

    public static class FailFirstPersistSecondaryListenerService extends TrackingService {
        static volatile java.util.concurrent.atomic.AtomicBoolean failFirst;
        static volatile CountDownLatch persistAttempted;

        @Override
        boolean persistIncomingLanChat(String senderId, String messageId, String body,
                String displayName) {
            java.util.concurrent.atomic.AtomicBoolean failure = failFirst;
            if (failure != null && failure.compareAndSet(true, false)) {
                CountDownLatch attempted = persistAttempted;
                if (attempted != null) attempted.countDown();
                return false;
            }
            return super.persistIncomingLanChat(senderId, messageId, body, displayName);
        }
    }

    public static class BlockingFragmentAdvanceService extends TrackingService {
        static volatile CountDownLatch continuationExecuteEntered;
        static volatile CountDownLatch allowContinuationExecute;
        static volatile CountDownLatch continuationRejected;

        @Override
        void executeLanChatFragmentAdvance(Runnable task) {
            CountDownLatch entered = continuationExecuteEntered;
            CountDownLatch release = allowContinuationExecute;
            CountDownLatch rejectedLatch = continuationRejected;
            if (entered != null) entered.countDown();
            if (release != null) {
                try {
                    release.await();
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException("test continuation barrier interrupted", interrupted);
                }
            }
            try {
                super.executeLanChatFragmentAdvance(task);
            } catch (java.util.concurrent.RejectedExecutionException rejected) {
                if (rejectedLatch != null) rejectedLatch.countDown();
                throw rejected;
            }
        }
    }

    private static int countOccurrences(String value, String needle) {
        if (value == null || needle == null || needle.isEmpty()) return 0;
        int count = 0;
        int offset = 0;
        while ((offset = value.indexOf(needle, offset)) >= 0) {
            count++;
            offset += needle.length();
        }
        return count;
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

    private static Object staticField(Class<?> type, String name) throws Exception {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(null);
    }

    private static Object trackingField(TrackingService service, String name) throws Exception {
        Field field = TrackingService.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(service);
    }

    private static void setStaticField(Class<?> type, String name, Object value) throws Exception {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        field.set(null, value);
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


    public static class StartupStageFaultInjectionService extends TrackingService {
        volatile String failAtStage;
        final CountDownLatch injectedFailure = new CountDownLatch(1);
        final java.util.concurrent.atomic.AtomicBoolean failOnlyOnce =
                new java.util.concurrent.atomic.AtomicBoolean(true);

        @Override
        void onStartupStageTransition(String stage) {
            if (stage != null && stage.equals(failAtStage)
                    && failOnlyOnce.compareAndSet(true, false)) {
                injectedFailure.countDown();
                throw new IllegalStateException("injected startup failure at " + stage);
            }
        }
    }

    @Test
    public void startupReadyBelongsToItsServiceInstanceAndIsClearedOnDestroy() throws Exception {
        TrackingService first = new TrackingService();
        TrackingService second = new TrackingService();
        Field readyField = declaredField(first, "startupReady");

        assertFalse("startup READY must be instance-scoped, not process-global",
                java.lang.reflect.Modifier.isStatic(readyField.getModifiers()));
        setField(first, "startupReady", true);
        assertTrue("first Service instance should retain its own READY state",
                booleanField(first, "startupReady"));
        assertFalse("a separate Service instance must not inherit another instance's READY state",
                booleanField(second, "startupReady"));

        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService active = controller.get();
        Thread startup = (Thread) field(active, "startupThread");
        if (startup != null) {
            startup.interrupt();
            startup.join(1000L);
        }
        setField(active, "startupReady", true);
        controller.destroy();
        assertFalse("destroyed Service must not remain READY",
                booleanField(active, "startupReady"));
    }

    @Test
    public void startupReadyRequiresSuccessfulForegroundPromotion() throws Exception {
        TrackingService service = new TrackingService();
        java.lang.reflect.Method requireForeground = TrackingService.class.getDeclaredMethod(
                "requireForegroundPromotionForStartupReady");
        requireForeground.setAccessible(true);

        setField(service, "isForegroundStarted", false);
        try {
            requireForeground.invoke(service);
            assertTrue("startup must stop before watchdog/READY when both foreground promotion attempts failed", false);
        } catch (java.lang.reflect.InvocationTargetException expected) {
            assertTrue(expected.getCause() instanceof IllegalStateException);
        }
        assertFalse("failed foreground promotion must leave Service not READY",
                booleanField(service, "startupReady"));

        setField(service, "isForegroundStarted", true);
        requireForeground.invoke(service);
        assertFalse("the prerequisite check itself must not publish READY",
                booleanField(service, "startupReady"));
    }

    @Test
    public void listenerSelfCheckDoesNotTrustTheRunningFlagAlone() throws Exception {
        TrackingService service = new TrackingService();
        setField(service, "isListeningForRescue", true);
        java.lang.reflect.Method healthy = TrackingService.class.getDeclaredMethod(
                "isPrimaryLanListenerHealthy");
        healthy.setAccessible(true);
        assertFalse("running flag without a live socket/thread/Lease is not healthy",
                (Boolean) healthy.invoke(service));

        java.lang.reflect.Method status = TrackingService.class.getDeclaredMethod(
                "getLanListenerSelfCheckStatus");
        status.setAccessible(true);
        assertEquals("no valid LAN Path must be reported as unavailable, not READY",
                "不可用（无有效 LAN Path）", status.invoke(service));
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
    public void snapshotOnlyRefreshRetiresTheActualPrimaryServiceLease() throws Exception {
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService service = controller.get();
        DatagramSocket socket = null;
        try {
            LanPathLifecycle lifecycle = (LanPathLifecycle) field(service, "lanPathLifecycle");
            LanDispatchGate gate = (LanDispatchGate) field(service, "lanDispatchGate");
            LanChatListenerRuntime runtime =
                    (LanChatListenerRuntime) field(service, "lanChatListenerRuntime");
            java.lang.reflect.Method refresh = TrackingService.class.getDeclaredMethod(
                    "refreshLanChatListenerPathPlan", String.class,
                    LanTransferPathSet.class, android.net.Network.class);
            refresh.setAccessible(true);

            LanNetworkPath initial = LanNetworkPath.localInterfaceCandidate("wlan0",
                    (Inet4Address) InetAddress.getByName("192.168.44.2"), 24,
                    (Inet4Address) InetAddress.getByName("192.168.44.255"));
            LanTransferPathSet initialSet = LanTransferPathSet.select(Collections.emptyList(),
                    Collections.singletonList(initial), Collections.emptySet());

            // Mark the listener as already running so this test exercises reconciliation,
            // not asynchronous startup/bind against Robolectric's synthetic interfaces.
            setField(service, "isListeningForRescue", true);
            refresh.invoke(service, "test initial plan", initialSet, null);
            LanPathVersion version = lifecycle.versionFor(initial.identity());
            assertNotNull(version);

            LanPathResourceOwner owner = new LanPathResourceOwner(version, lifecycle);
            long serviceGeneration =
                    ((java.util.concurrent.atomic.AtomicLong) field(service, "lanSocketGeneration")).get();
            LanChatListenerInstance instance = new LanChatListenerInstance(
                    initial.snapshotFingerprint(), version, serviceGeneration, owner);
            socket = new DatagramSocket(0, InetAddress.getByName("127.0.0.1"));
            assertTrue(instance.attachSocket(socket));
            assertTrue(runtime.installInstance(instance));
            LanChatListenerRuntime.Lease lease = runtime.register(
                    initial.snapshotFingerprint(), socket, version, owner);
            LanChatDispatchContext oldContext = LanChatDispatchContext.capture(
                    runtime, socket, initial.snapshotFingerprint(), lease.generation);
            assertNotNull(oldContext);
            setField(service, "activeLanChatListenerInstance", instance);
            setField(service, "rescueSocketRef", socket);
            setField(service, "rescueSocketPathFingerprint", initial.snapshotFingerprint());

            // Replaying the exact same complete snapshot must not restart the live resource.
            refresh.invoke(service, "test stable plan", initialSet, null);
            LanChatListenerRuntime.Lease stableLease = runtime.get(initial.snapshotFingerprint());
            assertNotNull("stable snapshot must preserve the published Lease", stableLease);
            // Stress the complete production reconciliation entry point, not just the filter.
            for (int i = 0; i < 1000; i++) {
                refresh.invoke(service, "stable pressure iteration " + i, initialSet, null);
            }
            assertSame("identical snapshots must not replace the Listener Lease",
                    stableLease, runtime.get(initial.snapshotFingerprint()));
            assertTrue("stable snapshot must preserve the active owner", owner.isActive());
            assertTrue("stable snapshot must preserve the bound socket", !socket.isClosed());
            assertTrue(oldContext.isCurrent());
            assertEquals(serviceGeneration,
                    ((java.util.concurrent.atomic.AtomicLong) field(service, "lanSocketGeneration")).get());

            LanNetworkPath changed = LanNetworkPath.localInterfaceCandidate("wlan0",
                    (Inet4Address) InetAddress.getByName("192.168.45.2"), 24,
                    (Inet4Address) InetAddress.getByName("192.168.45.255"));
            LanTransferPathSet changedSet = LanTransferPathSet.select(Collections.emptyList(),
                    Collections.singletonList(changed), Collections.emptySet());
            refresh.invoke(service, "test snapshot-only change", changedSet, null);

            assertEquals("Snapshot-only update must preserve Path Generation", version,
                    lifecycle.versionFor(changed.identity()));
            assertFalse("service coordinator must revoke the old Resource Owner", owner.isActive());
            assertTrue("service coordinator must close the retired primary Socket", socket.isClosed());
            assertFalse("captured old Dispatch Context must be rejected", oldContext.isCurrent());
            assertNull("old Lease must be removed from the production Runtime",
                    runtime.get(initial.snapshotFingerprint()));
            assertEquals(serviceGeneration + 1L,
                    ((java.util.concurrent.atomic.AtomicLong) field(service, "lanSocketGeneration")).get());
        } finally {
            if (socket != null && !socket.isClosed()) socket.close();
            controller.destroy();
        }
    }

    @Test
    public void delayedOldPrimaryFinallyCannotRevokeReplacementSnapshotLease() throws Exception {
        ServiceController<DelayedPrimaryCleanupService> controller =
                Robolectric.buildService(DelayedPrimaryCleanupService.class).create();
        DelayedPrimaryCleanupService service = controller.get();
        try {
            LanChatListenerRuntime runtime =
                    (LanChatListenerRuntime) field(service, "lanChatListenerRuntime");
            LanPathLifecycle lifecycle = (LanPathLifecycle) field(service, "lanPathLifecycle");
            Method refresh = TrackingService.class.getDeclaredMethod(
                    "refreshLanChatListenerPathPlan", String.class,
                    LanTransferPathSet.class, Network.class);
            refresh.setAccessible(true);
            LanNetworkPath initial = LanNetworkPath.localInterfaceCandidate("wlan0",
                    (Inet4Address) InetAddress.getByName("192.168.56.2"), 24,
                    (Inet4Address) InetAddress.getByName("192.168.56.255"));
            LanTransferPathSet initialSet = LanTransferPathSet.select(Collections.emptyList(),
                    Collections.singletonList(initial), Collections.emptySet());
            refresh.invoke(service, "initial primary before delayed cleanup", initialSet, null);
            assertTrue(service.firstSocketCreated.await(3, TimeUnit.SECONDS));
            ControlledDatagramSocket oldSocket = service.sockets.get(0);
            awaitPrimaryLease(runtime, initial.snapshotFingerprint());
            LanChatListenerRuntime.Lease oldLease = runtime.get(initial.snapshotFingerprint());
            assertNotNull(oldLease);

            LanNetworkPath replacement = LanNetworkPath.localInterfaceCandidate("wlan0",
                    (Inet4Address) InetAddress.getByName("192.168.57.2"), 24,
                    (Inet4Address) InetAddress.getByName("192.168.57.255"));
            LanTransferPathSet replacementSet = LanTransferPathSet.select(Collections.emptyList(),
                    Collections.singletonList(replacement), Collections.emptySet());
            refresh.invoke(service, "replacement snapshot while old finally is delayed",
                    replacementSet, null);
            assertTrue("old listener must enter its delayed finally",
                    service.oldFinallyEntered.await(3, TimeUnit.SECONDS));
            assertTrue("old socket should be closed before its delayed cleanup resumes",
                    oldSocket.isClosed());

            assertNull("old Lease must be retired before replacement publication",
                    runtime.get(initial.snapshotFingerprint()));
            assertFalse("old listener owner must be cleared before the handoff seam",
                    (Boolean) field(service, "isListeningForRescue"));

            // The old finally is paused after its own cleanup. Deliver the current path
            // event now that the previous listener owner is retired, then let the replacement
            // publish while the old finally tail is delayed.
            refresh.invoke(service, "replacement path event after old owner cleanup",
                    replacementSet, null);
            assertTrue("replacement listener must start while old finally tail is delayed",
                    service.secondSocketCreated.await(5, TimeUnit.SECONDS));
            ControlledDatagramSocket newSocket = service.sockets.get(1);
            awaitPrimaryLease(runtime, replacement.snapshotFingerprint());
            LanChatListenerRuntime.Lease newLease = runtime.get(replacement.snapshotFingerprint());
            assertNotNull(newLease);
            assertTrue("replacement must publish a distinct Lease", oldLease != newLease);
            assertTrue(newSocket.isBound());
            assertFalse(newSocket.isClosed());
            assertTrue(lifecycle.isCurrent(newLease.pathVersion));
            assertEquals(1, runtime.listenerCount());

            service.releaseOldFinally.countDown();
            Thread.sleep(100L);
            assertNull("old finally must not resurrect its retired Snapshot Lease",
                    runtime.get(initial.snapshotFingerprint()));
            assertSame("new Lease identity must survive delayed old finally tail", newLease,
                    runtime.get(replacement.snapshotFingerprint()));
            assertTrue("new socket must remain open after old finally tail", !newSocket.isClosed());
            assertTrue("new Lease must remain current", runtime.isCurrent(newLease));
            assertEquals("only the replacement Lease remains", 1, runtime.listenerCount());

            refresh.invoke(service, "stable duplicate replacement snapshot", replacementSet, null);
            Thread.sleep(150L);
            assertEquals("stable Snapshot must not churn sockets", 2, service.sockets.size());
            assertSame(newLease, runtime.get(replacement.snapshotFingerprint()));
        } finally {
            service.releaseOldFinally.countDown();
            controller.destroy();
        }
    }

    @Test
    public void validNetworkEventWakesPrimaryListenerAfterBindFailureWithoutPublishingFailedLease()
            throws Exception {
        ServiceController<FailOnceBindPrimaryListenerService> controller =
                Robolectric.buildService(FailOnceBindPrimaryListenerService.class).create();
        FailOnceBindPrimaryListenerService service = controller.get();
        try {
            LanChatListenerRuntime runtime =
                    (LanChatListenerRuntime) field(service, "lanChatListenerRuntime");
            LanPathLifecycle lifecycle =
                    (LanPathLifecycle) field(service, "lanPathLifecycle");
            Method refresh = TrackingService.class.getDeclaredMethod(
                    "refreshLanChatListenerPathPlan", String.class,
                    LanTransferPathSet.class, Network.class);
            refresh.setAccessible(true);
            LanNetworkPath path = LanNetworkPath.localInterfaceCandidate("wlan0",
                    (Inet4Address) InetAddress.getByName("192.168.54.2"), 24,
                    (Inet4Address) InetAddress.getByName("192.168.54.255"));
            LanTransferPathSet completeSet = LanTransferPathSet.select(Collections.emptyList(),
                    Collections.singletonList(path), Collections.emptySet());

            refresh.invoke(service, "initial path before forced bind failure", completeSet, null);
            assertTrue(service.firstSocketCreated.await(3, TimeUnit.SECONDS));
            assertTrue("bind failure must complete cleanup before retry scheduling",
                    service.firstCleanupComplete.await(5, TimeUnit.SECONDS));
            assertFalse("failed listener must leave the running state",
                    (Boolean) field(service, "isListeningForRescue"));
            assertNull("a socket whose Network/path bind failed must never publish a Lease",
                    runtime.get(path.snapshotFingerprint()));
            assertEquals("failed bind must not leave a Runtime Lease", 0, runtime.listenerCount());
            assertEquals("the first socket must have been closed after bind failure",
                    true, service.sockets.get(0).isClosed());

            // A subsequent valid Network/Path event with the same complete topology is a
            // recovery signal. It must not wait for the pending exponential retry timer.
            refresh.invoke(service, "valid path event after listener bind failure", completeSet, null);
            assertTrue("new path event must start a replacement primary socket promptly",
                    service.secondSocketCreated.await(5, TimeUnit.SECONDS));
            service.allowRetryScheduling.countDown();
            awaitPrimaryLease(runtime, path.snapshotFingerprint());
            assertTrue("replacement socket must be successfully bound",
                    service.sockets.get(1).isBound());
            assertEquals("only the replacement Listener Lease may be published",
                    1, runtime.listenerCount());
            assertNotNull(lifecycle.versionFor(path.identity()));
        } finally {
            controller.destroy();
        }
    }

    @Test
    public void snapshotOnlyRefreshRunsRealPrimaryListenerHandoff() throws Exception {
        ServiceController<ControlledPrimaryListenerService> controller =
                Robolectric.buildService(ControlledPrimaryListenerService.class).create();
        ControlledPrimaryListenerService service = controller.get();
        try {
            LanChatListenerRuntime runtime =
                    (LanChatListenerRuntime) field(service, "lanChatListenerRuntime");
            LanPathLifecycle lifecycle = (LanPathLifecycle) field(service, "lanPathLifecycle");
            java.lang.reflect.Method refresh = TrackingService.class.getDeclaredMethod(
                    "refreshLanChatListenerPathPlan", String.class,
                    LanTransferPathSet.class, android.net.Network.class);
            refresh.setAccessible(true);
            LanNetworkPath initial = LanNetworkPath.localInterfaceCandidate("wlan0",
                    (Inet4Address) InetAddress.getByName("192.168.44.2"), 24,
                    (Inet4Address) InetAddress.getByName("192.168.44.255"));
            LanTransferPathSet initialSet = LanTransferPathSet.select(Collections.emptyList(),
                    Collections.singletonList(initial), Collections.emptySet());
            refresh.invoke(service, "controlled initial listener", initialSet, null);

            assertTrue("production coordinator must create the initial listener socket",
                    service.firstSocketCreated.await(3, TimeUnit.SECONDS));
            ControlledDatagramSocket first = service.sockets.get(0);
            awaitPrimaryLease(runtime, initial.snapshotFingerprint());
            LanPathVersion originalVersion = lifecycle.versionFor(initial.identity());
            assertNotNull(originalVersion);
            assertTrue("first receive loop must own a bound socket", first.isBound());
            assertFalse(first.isClosed());

            LanNetworkPath changed = LanNetworkPath.localInterfaceCandidate("wlan0",
                    (Inet4Address) InetAddress.getByName("192.168.45.2"), 24,
                    (Inet4Address) InetAddress.getByName("192.168.45.255"));
            LanTransferPathSet changedSet = LanTransferPathSet.select(Collections.emptyList(),
                    Collections.singletonList(changed), Collections.emptySet());
            refresh.invoke(service, "controlled snapshot-only refresh", changedSet, null);

            assertTrue("old receive socket must close and unwind its receive loop", first.isClosed());
            assertTrue("old receive-loop finally must start a replacement listener",
                    service.secondSocketCreated.await(3, TimeUnit.SECONDS));
            ControlledDatagramSocket second = service.sockets.get(1);
            awaitPrimaryLease(runtime, changed.snapshotFingerprint());
            assertNull("old Snapshot Lease must be gone", runtime.get(initial.snapshotFingerprint()));
            assertTrue("replacement listener must publish a bound socket", second.isBound());
            assertFalse(second.isClosed());
            assertEquals("Snapshot-only refresh must retain logical Path Generation",
                    originalVersion, lifecycle.versionFor(changed.identity()));
            assertEquals("only one primary receive-loop Lease may remain", 1, runtime.listenerCount());
        } finally {
            controller.destroy();
        }
    }

    @Test
    public void incompletePathSnapshotRetainsListenerUntilCompleteReplacementArrives() throws Exception {
        ServiceController<ControlledPrimaryListenerService> controller =
                Robolectric.buildService(ControlledPrimaryListenerService.class).create();
        ControlledPrimaryListenerService service = controller.get();
        try {
            LanChatListenerRuntime runtime =
                    (LanChatListenerRuntime) field(service, "lanChatListenerRuntime");
            LanPathLifecycle lifecycle = (LanPathLifecycle) field(service, "lanPathLifecycle");
            Method refresh = TrackingService.class.getDeclaredMethod(
                    "refreshLanChatListenerPathPlan", String.class,
                    LanTransferPathSet.class, Network.class);
            refresh.setAccessible(true);

            LanNetworkPath initial = LanNetworkPath.localInterfaceCandidate("wlan0",
                    (Inet4Address) InetAddress.getByName("192.168.48.2"), 24,
                    (Inet4Address) InetAddress.getByName("192.168.48.255"));
            LanTransferPathSet initialSet = LanTransferPathSet.select(Collections.emptyList(),
                    Collections.singletonList(initial), Collections.emptySet());
            refresh.invoke(service, "complete initial Path Set", initialSet, null);
            assertTrue(service.firstSocketCreated.await(3, TimeUnit.SECONDS));
            ControlledDatagramSocket first = service.sockets.get(0);
            awaitPrimaryLease(runtime, initial.snapshotFingerprint());
            LanPathVersion originalVersion = lifecycle.versionFor(initial.identity());
            assertNotNull(originalVersion);

            // A null Path Set represents a failed/incomplete topology observation. It must
            // not be interpreted as an empty network or revoke the last complete Listener.
            refresh.invoke(service, "incomplete Path Set", (LanTransferPathSet) null, (Network) null);
            assertFalse("incomplete snapshot must retain the current primary socket", first.isClosed());
            assertNotNull("incomplete snapshot must retain the current primary Lease",
                    runtime.get(initial.snapshotFingerprint()));
            assertEquals("incomplete snapshot must not rotate Path Generation", originalVersion,
                    lifecycle.versionFor(initial.identity()));
            assertEquals("incomplete snapshot must not create another listener",
                    1, service.sockets.size());

            LanNetworkPath replacement = LanNetworkPath.localInterfaceCandidate("wlan0",
                    (Inet4Address) InetAddress.getByName("192.168.49.2"), 24,
                    (Inet4Address) InetAddress.getByName("192.168.49.255"));
            LanTransferPathSet completeReplacement = LanTransferPathSet.select(
                    Collections.emptyList(), Collections.singletonList(replacement),
                    Collections.emptySet());
            refresh.invoke(service, "complete replacement Path Set", completeReplacement, null);

            assertTrue("complete replacement must retire the old receive socket", first.isClosed());
            assertTrue("complete replacement must start the next receive loop",
                    service.secondSocketCreated.await(3, TimeUnit.SECONDS));
            ControlledDatagramSocket second = service.sockets.get(1);
            awaitPrimaryLease(runtime, replacement.snapshotFingerprint());
            assertNull("old Snapshot Lease must be removed after complete replacement",
                    runtime.get(initial.snapshotFingerprint()));
            assertNotNull("new Snapshot Lease must be published",
                    runtime.get(replacement.snapshotFingerprint()));
            assertEquals("Snapshot-only replacement must preserve Path Generation",
                    originalVersion, lifecycle.versionFor(replacement.identity()));
            assertEquals("only the current Listener Lease may remain", 1, runtime.listenerCount());
            assertFalse(second.isClosed());
        } finally {
            controller.destroy();
        }
    }

    private static void awaitPrimaryLease(LanChatListenerRuntime runtime, String fingerprint)
            throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
        while (System.nanoTime() < deadline) {
            LanChatListenerRuntime.Lease lease = runtime.get(fingerprint);
            if (lease != null && lease.pathFingerprint.equals(fingerprint)) return;
            Thread.sleep(10L);
        }
        throw new AssertionError("primary Listener Lease was not published for " + fingerprint);
    }

    @Test
    public void listenerReadyRecoveryReopensOnlyOriginalFixedOutboxRecipients() throws Exception {
        ServiceController<ControlledPrimaryListenerService> controller =
                Robolectric.buildService(ControlledPrimaryListenerService.class).create();
        ControlledPrimaryListenerService service = controller.get();
        try {
            LanChatStore store = (LanChatStore) field(service, "lanChatStore");
            LanChatListenerRuntime runtime =
                    (LanChatListenerRuntime) field(service, "lanChatListenerRuntime");
            LanPathLifecycle lifecycle = (LanPathLifecycle) field(service, "lanPathLifecycle");
            String messageId = "listener-recovery-" + System.nanoTime();
            java.util.Map<String, java.net.InetSocketAddress> frozenRoutes =
                    Collections.singletonMap("android-fixed-recipient",
                            new java.net.InetSocketAddress("192.0.2.77", 8888));
            assertTrue("test Outbox message must persist its original recipient snapshot",
                    store.enqueueWithRecipientSnapshot(messageId, "desktop-peer",
                            "listener recovery body", System.currentTimeMillis(), frozenRoutes));
            for (int attempt = 1; attempt <= LanChatStore.MAX_AUTOMATIC_RETRY_ATTEMPTS; attempt++) {
                assertTrue("precondition: exhaust fixed target retry budget " + attempt,
                        store.markAttempt(messageId, "android-fixed-recipient",
                                "192.0.2." + (80 + attempt) + ":8888", ""));
            }
            assertTrue("precondition: exhausted fixed-target row is paused",
                    store.loadPending(10).isEmpty());
            assertEquals(LanChatStore.MAX_AUTOMATIC_RETRY_ATTEMPTS,
                    store.loadTargets(messageId).get(0).attemptCount);

            java.lang.reflect.Method refresh = TrackingService.class.getDeclaredMethod(
                    "refreshLanChatListenerPathPlan", String.class,
                    LanTransferPathSet.class, android.net.Network.class);
            refresh.setAccessible(true);
            LanNetworkPath initial = LanNetworkPath.localInterfaceCandidate("wlan0",
                    (Inet4Address) InetAddress.getByName("192.168.46.2"), 24,
                    (Inet4Address) InetAddress.getByName("192.168.46.255"));
            LanTransferPathSet initialSet = LanTransferPathSet.select(Collections.emptyList(),
                    Collections.singletonList(initial), Collections.emptySet());
            refresh.invoke(service, "outbox recovery initial path", initialSet, null);
            assertTrue(service.firstSocketCreated.await(3, TimeUnit.SECONDS));
            awaitPrimaryLease(runtime, initial.snapshotFingerprint());

            LanNetworkPath changed = LanNetworkPath.localInterfaceCandidate("wlan0",
                    (Inet4Address) InetAddress.getByName("192.168.47.2"), 24,
                    (Inet4Address) InetAddress.getByName("192.168.47.255"));
            LanTransferPathSet changedSet = LanTransferPathSet.select(Collections.emptyList(),
                    Collections.singletonList(changed), Collections.emptySet());
            refresh.invoke(service, "outbox recovery after path snapshot change", changedSet, null);
            assertTrue("replacement receive loop must start",
                    service.secondSocketCreated.await(3, TimeUnit.SECONDS));
            awaitPrimaryLease(runtime, changed.snapshotFingerprint());
            assertEquals("snapshot-only path change must not rotate Path Generation",
                    lifecycle.versionFor(initial.identity()),
                    lifecycle.versionFor(changed.identity()));

            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(6);
            boolean recovered = false;
            while (System.nanoTime() < deadline) {
                for (LanChatStore.PendingMessage pending : store.loadPending(10)) {
                    if (messageId.equals(pending.messageId)) {
                        recovered = true;
                        break;
                    }
                }
                if (recovered) break;
                Thread.sleep(20L);
            }
            assertTrue("listener-ready recovery event must reopen the durable Outbox row",
                    recovered);
            List<LanChatStore.Target> targets = store.loadTargets(messageId);
            assertEquals("recovery must not add late recipients", 1, targets.size());
            assertEquals("android-fixed-recipient", targets.get(0).peerId);
            assertTrue("original target must remain unacked and eligible for another route attempt",
                    !"acked".equals(targets.get(0).status)
                            && targets.get(0).attemptCount
                                    < LanChatStore.MAX_AUTOMATIC_RETRY_ATTEMPTS);
        } finally {
            controller.destroy();
        }
    }

    @Test
    public void destroyWaitsForInFlightPathPublicationAndRejectsLatePathWork() throws Exception {
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService service = controller.get();
        LanDispatchGate gate = (LanDispatchGate) field(service, "lanDispatchGate");
        LanPathLifecycle lifecycle = (LanPathLifecycle) field(service, "lanPathLifecycle");
        java.util.concurrent.locks.ReentrantReadWriteLock serviceLock =
                (java.util.concurrent.locks.ReentrantReadWriteLock) field(gate, "serviceLock");

        LanNetworkPath path = LanNetworkPath.localInterfaceCandidate(
                "test-destroy-path-gate",
                (Inet4Address) InetAddress.getByName("192.168.45.2"),
                24,
                (Inet4Address) InetAddress.getByName("192.168.45.255"));
        List<LanNetworkPath> plan = new ArrayList<>();
        LanPathLifecycle.Snapshot current = lifecycle.currentSnapshot();
        if (current != null) plan.addAll(current.paths());
        plan.add(path);
        lifecycle.reconcileCompletePlan(plan);
        LanPathVersion version = lifecycle.versionFor(path.identity());
        LanPathResourceOwner owner = new LanPathResourceOwner(version, lifecycle);

        CountDownLatch publicationEntered = new CountDownLatch(1);
        CountDownLatch releasePublication = new CountDownLatch(1);
        AtomicBoolean destroyWriterObservedQueued = new AtomicBoolean(false);
        AtomicBoolean lateMutationRan = new AtomicBoolean(false);
        AtomicBoolean dispatchRan = new AtomicBoolean(false);
        Thread destroyThread = Thread.currentThread();

        Thread publisher = new Thread(() -> gate.withPathWrite(path.identity(), () -> {
            publicationEntered.countDown();
            try {
                if (!releasePublication.await(5L, TimeUnit.SECONDS)) {
                    throw new AssertionError("path publication release timed out");
                }
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new AssertionError("path publication interrupted", interrupted);
            }
        }), "test-path-publication-before-destroy");
        publisher.start();
        assertTrue("path publication must enter the real Service Dispatch Gate",
                publicationEntered.await(2L, TimeUnit.SECONDS));

        // Observe the actual Service write-lock queue instead of guessing with a delay.
        Thread releaser = new Thread(() -> {
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2L);
            while (!serviceLock.hasQueuedThread(destroyThread)
                    && System.nanoTime() < deadline) {
                Thread.yield();
            }
            if (!serviceLock.hasQueuedThread(destroyThread)) {
                throw new AssertionError("Service destroy never queued behind Path publication");
            }
            destroyWriterObservedQueued.set(true);
            releasePublication.countDown();
        }, "test-release-path-publication-after-destroy-queues");
        releaser.start();

        // Robolectric requires ServiceController.destroy() to run on the test/main thread.
        controller.destroy();

        publisher.join(2000L);
        releaser.join(2000L);
        assertFalse("path publisher must terminate", publisher.isAlive());
        assertFalse("path releaser must terminate", releaser.isAlive());
        assertTrue("Service teardown must queue behind the in-flight Path publication",
                destroyWriterObservedQueued.get());
        assertTrue("Service teardown must publish destroyed state",
                booleanField(service, "serviceDestroyed"));

        assertTrue("Service teardown must close the Dispatch Gate", gate.isServiceClosed());
        gate.withPathWrite(path.identity(), () -> lateMutationRan.set(true));
        assertFalse("late Dispatch must be rejected after Service teardown",
                gate.dispatch(version, owner, lifecycle, () -> dispatchRan.set(true)));
        assertFalse("rejected Path mutation must not run", lateMutationRan.get());
        assertFalse("rejected Dispatch must not run", dispatchRan.get());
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
    public void destroyRejectsLateAuthenticatedPacketFromInFlightSecondaryReceiveLoop() throws Exception {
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

            Method getPeerId = TrackingService.class.getDeclaredMethod("getUniqueDeviceId");
            getPeerId.setAccessible(true);
            String localPeerId = (String) getPeerId.invoke(service);
            java.lang.reflect.Field secretField = TrackingService.class.getDeclaredField("RESCUE_SECRET");
            secretField.setAccessible(true);
            String secret = (String) secretField.get(null);
            JSONObject envelope = LanP2pProtocol.create(
                    "chat.message", "late-lifecycle-peer", "android", "android-main");
            envelope.put("target_peer_id", localPeerId);
            envelope.put("message_id", "late-destroy-" + System.nanoTime());
            envelope.put("body", "must-not-be-accepted-after-destroy");
            envelope.put("display_name", "Late Lifecycle Test");
            envelope.put("created_at_ms", System.currentTimeMillis());
            byte[] payload = LanP2pProtocol.encode(envelope, secret);

            sender = new DatagramSocket();
            sender.setSoTimeout(350);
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

            java.util.concurrent.ExecutorService ioExecutor =
                    (java.util.concurrent.ExecutorService) field(service, "lanChatIoExecutor");
            assertTrue("Destroy must shut down the LAN IO executor before the held packet resumes",
                    ioExecutor.isShutdown());
            java.util.concurrent.ConcurrentHashMap<?, ?> pendingReceives =
                    (java.util.concurrent.ConcurrentHashMap<?, ?>)
                            field(service, "pendingLanChatV2Receives");
            assertTrue("late authenticated packet must remove its receive reservation after rejection",
                    pendingReceives.isEmpty());
            try {
                DatagramPacket ack = new DatagramPacket(new byte[LanP2pProtocol.MAX_DATAGRAM_BYTES],
                        LanP2pProtocol.MAX_DATAGRAM_BYTES);
                sender.receive(ack);
                assertTrue("late authenticated packet must not receive a stored ACK after executor shutdown",
                        false);
            } catch (SocketTimeoutException expectedNoAckAfterDestroy) {
                // The authenticated packet reached the real handler only after its executor was shut down.
            }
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
    public void destroyDrainsAcceptedAuthenticatedMessageBeforeClosingStoreAndSuppressesAck()
            throws Exception {
        CountDownLatch persistEntered = new CountDownLatch(1);
        CountDownLatch allowPersist = new CountDownLatch(1);
        CountDownLatch persistCompleted = new CountDownLatch(1);
        BlockingPersistSecondaryListenerService.persistEntered = persistEntered;
        BlockingPersistSecondaryListenerService.allowPersist = allowPersist;
        BlockingPersistSecondaryListenerService.persistCompleted = persistCompleted;
        BlockingPersistSecondaryListenerService.persisted = false;

        ServiceController<BlockingPersistSecondaryListenerService> controller =
                Robolectric.buildService(BlockingPersistSecondaryListenerService.class).create();
        DatagramSocket sender = null;
        boolean destroyed = false;
        try {
            BlockingPersistSecondaryListenerService service = controller.get();
            Thread startup = (Thread) field(service, "startupThread");
            if (startup != null) {
                startup.interrupt();
                startup.join(1000L);
            }

            LanPathLifecycle lifecycle = (LanPathLifecycle) field(service, "lanPathLifecycle");
            LanChatListenerRuntime runtime =
                    (LanChatListenerRuntime) field(service, "lanChatListenerRuntime");
            LanNetworkPath secondaryPath = LanNetworkPath.localInterfaceCandidate(
                    "test-authenticated-destroy", (Inet4Address) InetAddress.getByName("127.0.0.1"),
                    8, null);
            List<LanNetworkPath> completePlan = new ArrayList<>();
            LanPathLifecycle.Snapshot current = lifecycle.currentSnapshot();
            if (current != null) completePlan.addAll(current.paths());
            completePlan.add(secondaryPath);
            lifecycle.reconcileCompletePlan(completePlan);
            LanPathVersion version = lifecycle.versionFor(secondaryPath.identity());
            assertNotNull("authenticated test path must have a current generation", version);

            Constructor<LanChatListenerPathPlan> planConstructor =
                    LanChatListenerPathPlan.class.getDeclaredConstructor(
                            LanNetworkPath.class, List.class);
            planConstructor.setAccessible(true);
            setField(service, "lanChatListenerPathPlan", planConstructor.newInstance(
                    secondaryPath, Collections.singletonList(secondaryPath)));

            Method startListener = TrackingService.class.getDeclaredMethod(
                    "startSecondaryLanChatListener", LanNetworkPath.class, LanPathVersion.class);
            startListener.setAccessible(true);
            startListener.invoke(service, secondaryPath, version);

            String fingerprint = secondaryPath.diagnosticFingerprint();
            LanChatListenerInstance instance = null;
            long listenerDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3L);
            while (System.nanoTime() < listenerDeadline) {
                instance = runtime.getInstance(fingerprint);
                if (instance != null && instance.socket() != null
                        && runtime.get(fingerprint) != null) break;
                Thread.sleep(10L);
            }
            assertNotNull("production secondary listener must be installed", instance);
            assertNotNull("production secondary listener socket must be published", instance.socket());
            assertNotNull("production secondary listener Lease must be published",
                    runtime.get(fingerprint));

            LanChatStore storeBeforeDestroy = (LanChatStore) field(service, "lanChatStore");
            java.util.concurrent.ExecutorService ioExecutor =
                    (java.util.concurrent.ExecutorService) field(service, "lanChatIoExecutor");
            assertNotNull("LAN Store must be initialized", storeBeforeDestroy);
            assertNotNull("LAN IO executor must be initialized", ioExecutor);

            Method getPeerId = TrackingService.class.getDeclaredMethod("getUniqueDeviceId");
            getPeerId.setAccessible(true);
            String localPeerId = (String) getPeerId.invoke(service);
            java.lang.reflect.Field secretField = TrackingService.class.getDeclaredField("RESCUE_SECRET");
            secretField.setAccessible(true);
            String secret = (String) secretField.get(null);

            JSONObject envelope = LanP2pProtocol.create(
                    "chat.message", "lifecycle-authenticated-peer", "android", "android-main");
            envelope.put("target_peer_id", localPeerId);
            envelope.put("message_id", "destroy-drain-" + System.nanoTime());
            envelope.put("body", "accepted-before-service-destroy");
            envelope.put("display_name", "Lifecycle Test");
            envelope.put("created_at_ms", System.currentTimeMillis());
            byte[] payload = LanP2pProtocol.encode(envelope, secret);

            sender = new DatagramSocket(8887, InetAddress.getByName("127.0.0.1"));
            sender.setSoTimeout(350);
            sender.send(new DatagramPacket(payload, payload.length,
                    InetAddress.getByName("127.0.0.1"), 8888));

            assertTrue("valid authenticated chat.message must enter the accepted IO task",
                    persistEntered.await(2L, TimeUnit.SECONDS));

            // The message task is now running inside the production IO executor and is
            // deliberately held immediately before its SQLite inbox commit.
            controller.destroy();
            destroyed = true;
            assertTrue("Service Destroy must publish the closed epoch",
                    booleanField(service, "serviceDestroyed"));
            assertSame("Store reference must remain available while accepted IO is draining",
                    storeBeforeDestroy, field(service, "lanChatStore"));
            assertTrue("the accepted IO task must still be running during teardown",
                    !ioExecutor.isTerminated());

            allowPersist.countDown();
            assertTrue("accepted message persistence must finish after Destroy",
                    persistCompleted.await(3L, TimeUnit.SECONDS));
            assertTrue("accepted message must commit successfully before Store close",
                    BlockingPersistSecondaryListenerService.persisted);

            long closeDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5L);
            while (System.nanoTime() < closeDeadline && field(service, "lanChatStore") != null) {
                Thread.sleep(10L);
            }
            assertNull("Store reference is cleared only after all communication executors drain",
                    field(service, "lanChatStore"));
            assertTrue("IO executor must be terminated before Store reference is cleared",
                    ioExecutor.isTerminated());

            try {
                DatagramPacket ack = new DatagramPacket(new byte[LanP2pProtocol.MAX_DATAGRAM_BYTES],
                        LanP2pProtocol.MAX_DATAGRAM_BYTES);
                sender.receive(ack);
                assertTrue("chat.ack must not be sent after the Service Epoch and ingress Lease close",
                        false);
            } catch (SocketTimeoutException expectedNoAckAfterDestroy) {
                // Durable storage completed, but the revoked ingress context cannot ACK.
            }
        } finally {
            allowPersist.countDown();
            if (sender != null) sender.close();
            if (!destroyed) controller.destroy();
            BlockingPersistSecondaryListenerService.persistEntered = null;
            BlockingPersistSecondaryListenerService.allowPersist = null;
            BlockingPersistSecondaryListenerService.persistCompleted = null;
        }
    }

    @Test
    public void destroyDrainsAcceptedAuthenticatedFragmentBeforeClosingStoreAndSuppressesFinalAck()
            throws Exception {
        CountDownLatch persistEntered = new CountDownLatch(1);
        CountDownLatch allowPersist = new CountDownLatch(1);
        CountDownLatch persistCompleted = new CountDownLatch(1);
        BlockingPersistSecondaryListenerService.persistEntered = persistEntered;
        BlockingPersistSecondaryListenerService.allowPersist = allowPersist;
        BlockingPersistSecondaryListenerService.persistCompleted = persistCompleted;
        BlockingPersistSecondaryListenerService.persisted = false;

        ServiceController<BlockingPersistSecondaryListenerService> controller =
                Robolectric.buildService(BlockingPersistSecondaryListenerService.class).create();
        DatagramSocket sender = null;
        boolean destroyed = false;
        try {
            BlockingPersistSecondaryListenerService service = controller.get();
            Thread startup = (Thread) field(service, "startupThread");
            if (startup != null) {
                startup.interrupt();
                startup.join(1000L);
            }

            LanPathLifecycle lifecycle = (LanPathLifecycle) field(service, "lanPathLifecycle");
            LanChatListenerRuntime runtime = (LanChatListenerRuntime) field(service, "lanChatListenerRuntime");
            LanNetworkPath secondaryPath = LanNetworkPath.localInterfaceCandidate(
                    "test-fragment-authenticated-destroy",
                    (Inet4Address) InetAddress.getByName("127.0.0.1"), 8, null);
            List<LanNetworkPath> completePlan = new ArrayList<>();
            LanPathLifecycle.Snapshot current = lifecycle.currentSnapshot();
            if (current != null) completePlan.addAll(current.paths());
            completePlan.add(secondaryPath);
            lifecycle.reconcileCompletePlan(completePlan);
            LanPathVersion version = lifecycle.versionFor(secondaryPath.identity());
            assertNotNull("fragment test path must have a current generation", version);

            Constructor<LanChatListenerPathPlan> planConstructor =
                    LanChatListenerPathPlan.class.getDeclaredConstructor(LanNetworkPath.class, List.class);
            planConstructor.setAccessible(true);
            setField(service, "lanChatListenerPathPlan",
                    planConstructor.newInstance(secondaryPath, Collections.singletonList(secondaryPath)));
            Method startListener = TrackingService.class.getDeclaredMethod(
                    "startSecondaryLanChatListener", LanNetworkPath.class, LanPathVersion.class);
            startListener.setAccessible(true);
            startListener.invoke(service, secondaryPath, version);

            String fingerprint = secondaryPath.diagnosticFingerprint();
            LanChatListenerInstance instance = null;
            long listenerDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3L);
            while (System.nanoTime() < listenerDeadline) {
                instance = runtime.getInstance(fingerprint);
                if (instance != null && instance.socket() != null
                        && runtime.get(fingerprint) != null) break;
                Thread.sleep(10L);
            }
            assertNotNull("production secondary fragment listener must be installed", instance);
            assertNotNull("production secondary fragment listener socket must be published", instance.socket());
            assertNotNull("production secondary fragment listener Lease must be published",
                    runtime.get(fingerprint));

            LanChatStore storeBeforeDestroy = (LanChatStore) field(service, "lanChatStore");
            java.util.concurrent.ExecutorService ioExecutor =
                    (java.util.concurrent.ExecutorService) field(service, "lanChatIoExecutor");
            assertNotNull("LAN Store must be initialized", storeBeforeDestroy);
            assertNotNull("LAN IO executor must be initialized", ioExecutor);

            Method getPeerId = TrackingService.class.getDeclaredMethod("getUniqueDeviceId");
            getPeerId.setAccessible(true);
            String localPeerId = (String) getPeerId.invoke(service);
            Field secretField = TrackingService.class.getDeclaredField("RESCUE_SECRET");
            secretField.setAccessible(true);
            String secret = (String) secretField.get(null);
            String senderId = "fragment-lifecycle-peer";
            String messageId = "fragment-destroy-" + System.nanoTime();
            long createdAtMs = System.currentTimeMillis();
            String body = new String(new char[601]).replace('\0', 'f');
            List<LanP2pFragments.Fragment> fragments = LanP2pFragments.split(body);
            assertTrue("test body must exercise multi-fragment receive", fragments.size() > 1);

            sender = new DatagramSocket(8887, InetAddress.getByName("127.0.0.1"));
            sender.setSoTimeout(2000);
            for (int i = 0; i < fragments.size() - 1; i++) {
                LanP2pFragments.Fragment fragment = fragments.get(i);
                JSONObject envelope = LanP2pProtocol.create(
                        "chat.fragment", senderId, "android", "android-main");
                envelope.put("target_peer_id", localPeerId);
                envelope.put("message_id", messageId);
                envelope.put("fragment_index", fragment.index);
                envelope.put("fragment_count", fragment.count);
                envelope.put("total_bytes", fragment.totalBytes);
                envelope.put("sha256", fragment.sha256);
                envelope.put("created_at_ms", createdAtMs);
                envelope.put("fragment_data", fragment.base64Data);
                envelope.put("display_name", "Fragment Lifecycle Test");
                byte[] payload = LanP2pProtocol.encode(envelope, secret);
                sender.send(new DatagramPacket(payload, payload.length,
                        InetAddress.getByName("127.0.0.1"), 8888));

                DatagramPacket fragmentAck = new DatagramPacket(
                        new byte[LanP2pProtocol.MAX_DATAGRAM_BYTES],
                        LanP2pProtocol.MAX_DATAGRAM_BYTES);
                sender.receive(fragmentAck);
                JSONObject ack = new JSONObject(new String(fragmentAck.getData(),
                        fragmentAck.getOffset(), fragmentAck.getLength(), StandardCharsets.UTF_8));
                assertTrue("each durably cached fragment must receive only its fragment ACK",
                        "chat.fragment.ack".equals(ack.optString("type", "")));
                assertTrue("fragment ACK must identify the acknowledged index",
                        ack.optInt("fragment_index", -1) == fragment.index);
            }

            LanP2pFragments.Fragment finalFragment = fragments.get(fragments.size() - 1);
            JSONObject finalEnvelope = LanP2pProtocol.create(
                    "chat.fragment", senderId, "android", "android-main");
            finalEnvelope.put("target_peer_id", localPeerId);
            finalEnvelope.put("message_id", messageId);
            finalEnvelope.put("fragment_index", finalFragment.index);
            finalEnvelope.put("fragment_count", finalFragment.count);
            finalEnvelope.put("total_bytes", finalFragment.totalBytes);
            finalEnvelope.put("sha256", finalFragment.sha256);
            finalEnvelope.put("created_at_ms", createdAtMs);
            finalEnvelope.put("fragment_data", finalFragment.base64Data);
            finalEnvelope.put("display_name", "Fragment Lifecycle Test");
            byte[] finalPayload = LanP2pProtocol.encode(finalEnvelope, secret);
            sender.send(new DatagramPacket(finalPayload, finalPayload.length,
                    InetAddress.getByName("127.0.0.1"), 8888));

            DatagramPacket finalFragmentAck = new DatagramPacket(
                    new byte[LanP2pProtocol.MAX_DATAGRAM_BYTES],
                    LanP2pProtocol.MAX_DATAGRAM_BYTES);
            sender.receive(finalFragmentAck);
            JSONObject fragmentAckEnvelope = new JSONObject(new String(finalFragmentAck.getData(),
                    finalFragmentAck.getOffset(), finalFragmentAck.getLength(), StandardCharsets.UTF_8));
            assertTrue("final fragment cache admission must be ACKed before inbox assembly completes",
                    "chat.fragment.ack".equals(fragmentAckEnvelope.optString("type", "")));
            assertTrue("final fragment ACK must identify the final fragment",
                    fragmentAckEnvelope.optInt("fragment_index", -1) == finalFragment.index);

            assertTrue("complete authenticated fragment set must enter the accepted Inbox commit",
                    persistEntered.await(2L, TimeUnit.SECONDS));

            // The accepted fragment task is held inside the production IO executor,
            // after fragment ACK but before the durable whole-message Inbox commit.
            controller.destroy();
            destroyed = true;
            assertTrue("Destroy must publish the closed Service Epoch",
                    booleanField(service, "serviceDestroyed"));
            assertSame("Store must remain available while accepted fragment IO drains",
                    storeBeforeDestroy, field(service, "lanChatStore"));
            assertTrue("accepted fragment IO must still be running during teardown",
                    !ioExecutor.isTerminated());

            allowPersist.countDown();
            assertTrue("accepted fragment Inbox commit must finish after Destroy",
                    persistCompleted.await(3L, TimeUnit.SECONDS));
            assertTrue("complete message must commit before Store close",
                    BlockingPersistSecondaryListenerService.persisted);

            long closeDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5L);
            while (System.nanoTime() < closeDeadline && field(service, "lanChatStore") != null) {
                Thread.sleep(10L);
            }
            assertNull("Store reference clears only after accepted fragment IO drains",
                    field(service, "lanChatStore"));
            assertTrue("IO executor must terminate before Store reference is cleared",
                    ioExecutor.isTerminated());

            sender.setSoTimeout(350);
            try {
                DatagramPacket finalAck = new DatagramPacket(
                        new byte[LanP2pProtocol.MAX_DATAGRAM_BYTES],
                        LanP2pProtocol.MAX_DATAGRAM_BYTES);
                sender.receive(finalAck);
                assertTrue("final chat.ack must be suppressed after the Service Epoch and ingress Lease close",
                        false);
            } catch (SocketTimeoutException expectedNoFinalAckAfterDestroy) {
                // The fragments and Inbox are durable, but the revoked ingress cannot send final delivery ACK.
            }
        } finally {
            allowPersist.countDown();
            if (sender != null) sender.close();
            if (!destroyed) controller.destroy();
            BlockingPersistSecondaryListenerService.persistEntered = null;
            BlockingPersistSecondaryListenerService.allowPersist = null;
            BlockingPersistSecondaryListenerService.persistCompleted = null;
        }
    }

    @Test
    public void destroyRejectsFragmentWindowContinuationAfterPersistingAuthenticatedAckBitmap()
            throws Exception {
        CountDownLatch continuationExecuteEntered = new CountDownLatch(1);
        CountDownLatch allowContinuationExecute = new CountDownLatch(1);
        CountDownLatch continuationRejected = new CountDownLatch(1);
        BlockingFragmentAdvanceService.continuationExecuteEntered = continuationExecuteEntered;
        BlockingFragmentAdvanceService.allowContinuationExecute = allowContinuationExecute;
        BlockingFragmentAdvanceService.continuationRejected = continuationRejected;

        ServiceController<BlockingFragmentAdvanceService> controller =
                Robolectric.buildService(BlockingFragmentAdvanceService.class).create();
        DatagramSocket sender = null;
        boolean destroyed = false;
        try {
            BlockingFragmentAdvanceService service = controller.get();
            Thread startup = (Thread) field(service, "startupThread");
            if (startup != null) {
                startup.interrupt();
                startup.join(1000L);
            }

            LanPathLifecycle lifecycle = (LanPathLifecycle) field(service, "lanPathLifecycle");
            LanChatListenerRuntime runtime = (LanChatListenerRuntime) field(service, "lanChatListenerRuntime");
            LanNetworkPath secondaryPath = LanNetworkPath.localInterfaceCandidate(
                    "test-fragment-ack-destroy",
                    (Inet4Address) InetAddress.getByName("127.0.0.1"), 8, null);
            List<LanNetworkPath> completePlan = new ArrayList<>();
            LanPathLifecycle.Snapshot current = lifecycle.currentSnapshot();
            if (current != null) completePlan.addAll(current.paths());
            completePlan.add(secondaryPath);
            lifecycle.reconcileCompletePlan(completePlan);
            LanPathVersion version = lifecycle.versionFor(secondaryPath.identity());
            assertNotNull("fragment ACK test path must receive a current generation", version);

            Constructor<LanChatListenerPathPlan> planConstructor =
                    LanChatListenerPathPlan.class.getDeclaredConstructor(LanNetworkPath.class, List.class);
            planConstructor.setAccessible(true);
            setField(service, "lanChatListenerPathPlan",
                    planConstructor.newInstance(secondaryPath, Collections.singletonList(secondaryPath)));
            Method startListener = TrackingService.class.getDeclaredMethod(
                    "startSecondaryLanChatListener", LanNetworkPath.class, LanPathVersion.class);
            startListener.setAccessible(true);
            startListener.invoke(service, secondaryPath, version);

            String fingerprint = secondaryPath.diagnosticFingerprint();
            LanChatListenerInstance instance = null;
            long listenerDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3L);
            while (System.nanoTime() < listenerDeadline) {
                instance = runtime.getInstance(fingerprint);
                if (instance != null && instance.socket() != null
                        && runtime.get(fingerprint) != null) break;
                Thread.sleep(10L);
            }
            assertNotNull("production secondary ACK listener must be installed", instance);
            assertNotNull("production secondary ACK listener socket must be published", instance.socket());
            assertNotNull("production secondary ACK listener Lease must be published",
                    runtime.get(fingerprint));

            LanChatStore store = (LanChatStore) field(service, "lanChatStore");
            assertNotNull("LAN Store must be initialized", store);
            Method getPeerId = TrackingService.class.getDeclaredMethod("getUniqueDeviceId");
            getPeerId.setAccessible(true);
            String localPeerId = (String) getPeerId.invoke(service);
            Field secretField = TrackingService.class.getDeclaredField("RESCUE_SECRET");
            secretField.setAccessible(true);
            String secret = (String) secretField.get(null);
            String senderId = "fragment-ack-peer";
            String messageId = "fragment-ack-destroy-" + System.nanoTime();
            long createdAtMs = System.currentTimeMillis();
            String body = new String(new char[601]).replace('\0', 'a');
            List<LanP2pFragments.Fragment> fragments = LanP2pFragments.split(body);
            assertTrue("ACK test message must exercise multiple fragments", fragments.size() > 1);
            assertTrue("empty recipient snapshot must create the discovery-pending Outbox row",
                    store.enqueueWithRecipientSnapshot(messageId, localPeerId, body,
                            createdAtMs, Collections.emptyMap()));

            android.content.ContentValues deadline = new android.content.ContentValues();
            deadline.put("delivery_deadline_ms", System.currentTimeMillis() + 60000L);
            assertTrue("test must open the bounded discovery ACK window",
                    store.getWritableDatabase().update("lan_outbox", deadline,
                            "message_id=?", new String[]{messageId}) == 1);

            sender = new DatagramSocket(8887, InetAddress.getByName("127.0.0.1"));
            JSONObject ack = LanP2pProtocol.create(
                    "chat.fragment.ack", senderId, "android", "android-main");
            ack.put("target_peer_id", localPeerId);
            ack.put("message_id", messageId);
            ack.put("fragment_index", 0);
            ack.put("status", "received");
            byte[] payload = LanP2pProtocol.encode(ack, secret);
            sender.send(new DatagramPacket(payload, payload.length,
                    InetAddress.getByName("127.0.0.1"), 8888));

            assertTrue("authenticated fragment ACK must persist and reach continuation submission",
                    continuationExecuteEntered.await(3L, TimeUnit.SECONDS));
            String persistedBitmap = store.loadTargetFragmentAckBitmap(messageId, senderId);
            assertNotNull("authenticated broadcast fragment ACK must create a durable target bitmap",
                    persistedBitmap);
            assertTrue("first ACK bit must be durable before continuation submission",
                    persistedBitmap.charAt(0) == '1');
            assertTrue("all remaining fragment bits must remain pending",
                    persistedBitmap.substring(1).matches("0+"));

            // The ACK executor has committed the bitmap and passed the schedule guard,
            // but the Fragment Send executor submission has not happened yet.
            controller.destroy();
            destroyed = true;
            assertTrue("Destroy must close the Service Epoch before continuation submission",
                    booleanField(service, "serviceDestroyed"));
            allowContinuationExecute.countDown();
            assertTrue("closed Fragment Send executor must reject the late continuation",
                    continuationRejected.await(2L, TimeUnit.SECONDS));

            long cleanupDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2L);
            java.util.Set<?> active = (java.util.Set<?>) field(service, "activeLanChatFragmentAdvances");
            java.util.Set<?> pending = (java.util.Set<?>) field(service, "pendingLanChatFragmentAdvances");
            while (System.nanoTime() < cleanupDeadline && (!active.isEmpty() || !pending.isEmpty())) {
                Thread.sleep(10L);
            }
            assertTrue("rejected continuation must release its active coalescing key", active.isEmpty());
            assertTrue("rejected continuation must clear its pending coalescing key", pending.isEmpty());
            // The durable bitmap was verified above before teardown. onDestroy() closes the
            // Store asynchronously only after executor drain, so reading it through this
            // handle after destroy would race the intentional close rather than test durability.
        } finally {
            allowContinuationExecute.countDown();
            if (sender != null) sender.close();
            if (!destroyed) controller.destroy();
            BlockingFragmentAdvanceService.continuationExecuteEntered = null;
            BlockingFragmentAdvanceService.allowContinuationExecute = null;
            BlockingFragmentAdvanceService.continuationRejected = null;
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


    @Test
    public void ordinaryChatAckUsesProductionSecondaryListenerAndRespectsDiscoveryWindow()
            throws Exception {
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        DatagramSocket sender = null;
        try {
            TrackingService service = controller.get();
            Thread startup = (Thread) field(service, "startupThread");
            if (startup != null) {
                startup.interrupt();
                startup.join(1000L);
            }

            LanPathLifecycle lifecycle = (LanPathLifecycle) field(service, "lanPathLifecycle");
            LanChatListenerRuntime runtime =
                    (LanChatListenerRuntime) field(service, "lanChatListenerRuntime");
            LanNetworkPath secondaryPath = LanNetworkPath.localInterfaceCandidate(
                    "test-ordinary-chat-ack",
                    (Inet4Address) InetAddress.getByName("127.0.0.1"), 8, null);
            List<LanNetworkPath> completePlan = new ArrayList<>();
            LanPathLifecycle.Snapshot current = lifecycle.currentSnapshot();
            if (current != null) completePlan.addAll(current.paths());
            completePlan.add(secondaryPath);
            lifecycle.reconcileCompletePlan(completePlan);
            LanPathVersion version = lifecycle.versionFor(secondaryPath.identity());
            assertNotNull("ordinary ACK test path must receive a current generation", version);

            Constructor<LanChatListenerPathPlan> planConstructor =
                    LanChatListenerPathPlan.class.getDeclaredConstructor(LanNetworkPath.class, List.class);
            planConstructor.setAccessible(true);
            setField(service, "lanChatListenerPathPlan",
                    planConstructor.newInstance(secondaryPath, Collections.singletonList(secondaryPath)));
            Method startListener = TrackingService.class.getDeclaredMethod(
                    "startSecondaryLanChatListener", LanNetworkPath.class, LanPathVersion.class);
            startListener.setAccessible(true);
            startListener.invoke(service, secondaryPath, version);

            String fingerprint = secondaryPath.diagnosticFingerprint();
            LanChatListenerInstance instance = null;
            long listenerDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3L);
            while (System.nanoTime() < listenerDeadline) {
                instance = runtime.getInstance(fingerprint);
                if (instance != null && instance.socket() != null
                        && runtime.get(fingerprint) != null) break;
                Thread.sleep(10L);
            }
            assertNotNull("production secondary listener must be installed", instance);
            assertNotNull("production secondary listener socket must be published", instance.socket());
            assertNotNull("production secondary listener Lease must be published",
                    runtime.get(fingerprint));

            LanChatStore store = (LanChatStore) field(service, "lanChatStore");
            assertNotNull("LAN Store must be initialized", store);
            Method getPeerId = TrackingService.class.getDeclaredMethod("getUniqueDeviceId");
            getPeerId.setAccessible(true);
            String localPeerId = (String) getPeerId.invoke(service);
            Field secretField = TrackingService.class.getDeclaredField("RESCUE_SECRET");
            secretField.setAccessible(true);
            String secret = (String) secretField.get(null);
            String senderId = "ordinary-chat-ack-peer";
            sender = new DatagramSocket(8887, InetAddress.getByName("127.0.0.1"));

            String openMessageId = "ordinary-chat-ack-open-" + System.nanoTime();
            assertTrue("empty recipient snapshot must enqueue a discovery-pending message",
                    store.enqueueWithRecipientSnapshot(openMessageId, localPeerId, "open-window",
                            System.currentTimeMillis(), Collections.emptyMap()));
            assertTrue("test must open the first-discovery window",
                    store.beginOrReadDiscoveryWindow(openMessageId)
                            == LanChatStore.DISCOVERY_WINDOW_STARTED);

            JSONObject openAck = LanP2pProtocol.create(
                    "chat.ack", senderId, "android", "android-main");
            openAck.put("target_peer_id", localPeerId);
            openAck.put("message_id", openMessageId);
            openAck.put("status", "stored");
            byte[] openPayload = LanP2pProtocol.encode(openAck, secret);
            sender.send(new DatagramPacket(openPayload, openPayload.length,
                    InetAddress.getByName("127.0.0.1"), 8888));

            long ackDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3L);
            List<LanChatStore.Target> openTargets = Collections.emptyList();
            while (System.nanoTime() < ackDeadline) {
                openTargets = store.loadTargets(openMessageId);
                if (!openTargets.isEmpty()) break;
                Thread.sleep(10L);
            }
            assertTrue("authenticated ordinary chat.ack must create a message-scoped target",
                    openTargets.size() == 1);
            assertTrue("the newly admitted target must be durably ACKed",
                    "acked".equals(openTargets.get(0).status));
            assertTrue("ordinary chat.ack must not promote a reusable peer route",
                    !((java.util.Map<?, ?>) field(service, "verifiedChatPeers")).containsKey(senderId));

            String fixedMessageId = "ordinary-chat-ack-fixed-" + System.nanoTime();
            assertTrue("known-recipient snapshot must enqueue its frozen target set",
                    store.enqueueWithRecipientSnapshot(fixedMessageId, localPeerId, "fixed-window",
                            System.currentTimeMillis(), Collections.singletonMap(
                                    "ordinary-chat-fixed-peer",
                                    new java.net.InetSocketAddress("192.0.2.12", 8888))));
            List<LanChatStore.Target> fixedBefore = store.loadTargets(fixedMessageId);
            assertTrue("fixed snapshot must contain exactly its original recipient",
                    fixedBefore.size() == 1
                            && "ordinary-chat-fixed-peer".equals(fixedBefore.get(0).peerId));

            JSONObject outsiderAck = LanP2pProtocol.create(
                    "chat.ack", senderId, "android", "android-main");
            outsiderAck.put("target_peer_id", localPeerId);
            outsiderAck.put("message_id", fixedMessageId);
            outsiderAck.put("status", "stored");
            byte[] outsiderPayload = LanP2pProtocol.encode(outsiderAck, secret);
            sender.send(new DatagramPacket(outsiderPayload, outsiderPayload.length,
                    InetAddress.getByName("127.0.0.1"), 8888));

            Thread.sleep(500L);
            List<LanChatStore.Target> fixedAfter = store.loadTargets(fixedMessageId);
            assertTrue("an authenticated ACK from an unknown peer must not expand a fixed snapshot",
                    fixedAfter.size() == 1
                            && "ordinary-chat-fixed-peer".equals(fixedAfter.get(0).peerId)
                            && "pending".equals(fixedAfter.get(0).status));

            String closedMessageId = "ordinary-chat-ack-closed-" + System.nanoTime();
            assertTrue("second empty recipient snapshot must enqueue",
                    store.enqueueWithRecipientSnapshot(closedMessageId, localPeerId, "closed-window",
                            System.currentTimeMillis(), Collections.emptyMap()));
            assertTrue("second message must open its own discovery window",
                    store.beginOrReadDiscoveryWindow(closedMessageId)
                            == LanChatStore.DISCOVERY_WINDOW_STARTED);
            store.getWritableDatabase().execSQL(
                    "UPDATE lan_outbox SET delivery_deadline_ms=1 WHERE message_id=?",
                    new Object[]{closedMessageId});

            JSONObject lateAck = LanP2pProtocol.create(
                    "chat.ack", senderId, "android", "android-main");
            lateAck.put("target_peer_id", localPeerId);
            lateAck.put("message_id", closedMessageId);
            lateAck.put("status", "stored");
            byte[] latePayload = LanP2pProtocol.encode(lateAck, secret);
            sender.send(new DatagramPacket(latePayload, latePayload.length,
                    InetAddress.getByName("127.0.0.1"), 8888));

            Thread.sleep(500L);
            assertTrue("late authenticated chat.ack must not create a target after window close",
                    store.loadTargets(closedMessageId).isEmpty());
        } finally {
            if (sender != null) sender.close();
            controller.destroy();
        }
    }


    private static void invokePrivate(Object target, String name) throws Exception {
        Method method = target.getClass().getDeclaredMethod(name);
        method.setAccessible(true);
        method.invoke(target);
    }

    @Test
    public void destroyWaitsForAnInFlightRegistrationCriticalSection() throws Exception {
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService service = controller.get();
        ServiceRegistrationGate registrationGate = (ServiceRegistrationGate) field(service, "registrationGate");
        CountDownLatch registrationEntered = new CountDownLatch(1);
        CountDownLatch allowRegistrationToFinish = new CountDownLatch(1);
        AtomicBoolean registrationExited = new AtomicBoolean(false);

        Thread registration = new Thread(() -> {
            registrationGate.runIfOpen(() -> {
                registrationEntered.countDown();
                try {
                    if (!allowRegistrationToFinish.await(5, TimeUnit.SECONDS)) {
                        throw new AssertionError("registration release timed out");
                    }
                    registrationExited.set(true);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new AssertionError("registration critical section interrupted", e);
                }
            });
        }, "test-registration-critical-section");
        registration.start();
        assertTrue(registrationEntered.await(5, TimeUnit.SECONDS));

        Thread release = new Thread(() -> {
            try {
                allowRegistrationToFinish.await(100, TimeUnit.MILLISECONDS);
                allowRegistrationToFinish.countDown();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }, "test-registration-release");
        release.start();
        controller.destroy();

        assertTrue(registrationExited.get());
        assertTrue(booleanField(service, "serviceDestroyed"));
        registration.join(5000);
        release.join(5000);
    }

    @Test
    public void destroyClearsOneShotLocationListenerAndCallbackOwnership() throws Exception {
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService service = controller.get();
        LocationListener listener = new LocationListener() {
            @Override public void onLocationChanged(android.location.Location location) {}
            @Override public void onStatusChanged(String provider, int status, Bundle extras) {}
            @Override public void onProviderEnabled(String provider) {}
            @Override public void onProviderDisabled(String provider) {}
        };
        setField(service, "singleLocationListener", listener);
        setField(service, "singleLocationTimeoutHandler", new Handler(Looper.getMainLooper()));
        setField(service, "singleLocationTimeoutRunnable", (Runnable) () -> {});
        controller.destroy();

        assertNull(field(service, "singleLocationListener"));
        assertNull(field(service, "singleLocationTimeoutHandler"));
        assertNull(field(service, "singleLocationTimeoutRunnable"));
        assertNull(field(service, "batteryMonitor"));
        assertNull(field(service, "networkCallback"));
        assertNull(field(service, "wifiLanNetworkCallback"));
    }

    @Test
    public void registrationEntryPointsCannotRegisterAfterDestroy() throws Exception {
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService service = controller.get();
        controller.destroy();
        invokePrivate(service, "registerBatteryMonitor");
        invokePrivate(service, "registerNetworkCallback");
        invokePrivate(service, "startLocationUpdates");
        invokePrivate(service, "requestSingleLocationAndReport");

        assertTrue(booleanField(service, "serviceDestroyed"));
        assertNull(field(service, "batteryMonitor"));
        assertNull(field(service, "networkCallback"));
        assertNull(field(service, "wifiLanNetworkCallback"));
        assertNull(field(service, "singleLocationListener"));
        assertNull(field(service, "singleLocationTimeoutHandler"));
        assertNull(field(service, "singleLocationTimeoutRunnable"));
    }

    @Test
    public void liveRescueListenerDoesNotSchedulePeriodicNoOpRetry() throws Exception {
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService service = controller.get();
        setField(service, "isListeningForRescue", true);
        invokePrivate(service, "triggerRescueListener");
        assertFalse(((AtomicBoolean) field(service, "rescueListenerRetryScheduled")).get());
        controller.destroy();
    }


    @Test
    public void registrationEntrypointsAreRejectedAfterServiceDestroy() throws Exception {
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService service = controller.get();

        controller.destroy();

        ServiceRegistrationGate gate =
                (ServiceRegistrationGate) field(service, "registrationGate");
        assertTrue("destroy must close the registration gate", gate.isClosed());

        invokePrivate(service, "registerBatteryMonitor");
        invokePrivate(service, "registerNetworkCallback");
        invokePrivate(service, "startLocationUpdates");
        invokePrivate(service, "requestSingleLocationAndReport");

        assertNull(field(service, "batteryMonitor"));
        assertNull(field(service, "networkCallback"));
        assertNull(field(service, "wifiLanNetworkCallback"));
        assertNull(field(service, "singleLocationListener"));
    }
    @Test
    public void hotspotPathRefreshBurstCoalescesToOneFreshSnapshotRerun() throws Exception {
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService service = controller.get();
        java.util.concurrent.ThreadPoolExecutor maintenance =
                (java.util.concurrent.ThreadPoolExecutor) field(service, "maintenanceExecutor");
        CountDownLatch blockerEntered = new CountDownLatch(1);
        CountDownLatch releaseBlocker = new CountDownLatch(1);
        try {
            maintenance.execute(() -> {
                blockerEntered.countDown();
                try {
                    releaseBlocker.await();
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                }
            });
            assertTrue("maintenance worker must reach the deterministic queue barrier",
                    blockerEntered.await(2, TimeUnit.SECONDS));

            java.util.concurrent.atomic.AtomicInteger refreshRuns =
                    new java.util.concurrent.atomic.AtomicInteger();
            CountDownLatch twoRefreshPasses = new CountDownLatch(2);
            Runnable refreshCurrentSnapshot = () -> {
                refreshRuns.incrementAndGet();
                twoRefreshPasses.countDown();
            };
            Method executeMaintenance = TrackingService.class.getDeclaredMethod(
                    "executeMaintenance", String.class, Runnable.class);
            executeMaintenance.setAccessible(true);
            int queuedBeforeBurst = maintenance.getQueue().size();
            executeMaintenance.invoke(service, "hotspot-path-refresh", refreshCurrentSnapshot);
            executeMaintenance.invoke(service, "hotspot-path-refresh", refreshCurrentSnapshot);
            executeMaintenance.invoke(service, "hotspot-path-refresh", refreshCurrentSnapshot);

            assertEquals("three AP/tether events must add only one queued maintenance worker",
                    1, maintenance.getQueue().size() - queuedBeforeBurst);
            releaseBlocker.countDown();
            assertTrue("coalescer must run the latest snapshot pass plus one rerun",
                    twoRefreshPasses.await(2, TimeUnit.SECONDS));
            assertEquals("additional burst events must collapse into one fresh-snapshot rerun",
                    2, refreshRuns.get());
            java.util.concurrent.atomic.AtomicInteger hotspotState =
                    (java.util.concurrent.atomic.AtomicInteger)
                            ((java.util.concurrent.ConcurrentHashMap<?, ?>)
                                    field(service, "coalescedMaintenanceStates"))
                                    .get("hotspot-path-refresh");
            assertNotNull("hotspot coalescing state must be retained for diagnostics", hotspotState);
            long idleDeadlineNanos = System.nanoTime() + TimeUnit.SECONDS.toNanos(1);
            while (hotspotState.get() != 0 && System.nanoTime() < idleDeadlineNanos) {
                Thread.yield();
            }
            assertEquals("hotspot coalescing state must return to idle", 0, hotspotState.get());
        } finally {
            releaseBlocker.countDown();
            controller.destroy();
        }
    }


    @Test
    public void coalescedNetworkRefreshRetriesAfterMaintenanceQueueRejection() throws Exception {
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService service = controller.get();
        java.util.concurrent.ThreadPoolExecutor maintenance =
                (java.util.concurrent.ThreadPoolExecutor) field(service, "maintenanceExecutor");
        CountDownLatch blockerEntered = new CountDownLatch(1);
        CountDownLatch releaseBlocker = new CountDownLatch(1);
        CountDownLatch refreshExecuted = new CountDownLatch(1);
        java.util.concurrent.atomic.AtomicInteger refreshRuns =
                new java.util.concurrent.atomic.AtomicInteger();
        try {
            maintenance.execute(() -> {
                blockerEntered.countDown();
                try {
                    releaseBlocker.await();
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                }
            });
            assertTrue("maintenance worker must reach the deterministic queue barrier",
                    blockerEntered.await(2, TimeUnit.SECONDS));
            // Service creation may already have queued startup maintenance work.
            // Fill only the capacity that remains, and tolerate a concurrent producer
            // winning the final slot; the blocked worker makes queue occupancy stable.
            while (maintenance.getQueue().remainingCapacity() > 0) {
                try {
                    maintenance.execute(() -> { /* fill the bounded maintenance queue */ });
                } catch (java.util.concurrent.RejectedExecutionException saturated) {
                    break;
                }
            }
            assertEquals("test must saturate the bounded maintenance queue",
                    8, maintenance.getQueue().size());

            Method executeMaintenance = TrackingService.class.getDeclaredMethod(
                    "executeMaintenance", String.class, Runnable.class);
            executeMaintenance.setAccessible(true);
            executeMaintenance.invoke(service, "hotspot-path-refresh", (Runnable) () -> {
                refreshRuns.incrementAndGet();
                refreshExecuted.countDown();
            });
            assertEquals("rejected network refresh must not create an unbounded queue entry",
                    8, maintenance.getQueue().size());
            assertEquals("rejected refresh must be retained as one pending retry",
                    3, ((java.util.concurrent.atomic.AtomicInteger)
                            ((java.util.concurrent.ConcurrentHashMap<?, ?>)
                                    field(service, "coalescedMaintenanceStates"))
                                    .get("hotspot-path-refresh")).get());

            releaseBlocker.countDown();
            assertTrue("rejected network refresh must run after queue capacity returns",
                    refreshExecuted.await(3, TimeUnit.SECONDS));
            assertEquals("one rejected burst must produce one fresh-snapshot refresh",
                    1, refreshRuns.get());
        } finally {
            releaseBlocker.countDown();
            controller.destroy();
        }
    }



    private static void startLoopbackSecondaryListener(TrackingService service, String iface)
            throws Exception {
        LanPathLifecycle lifecycle = (LanPathLifecycle) field(service, "lanPathLifecycle");
        LanChatListenerRuntime runtime =
                (LanChatListenerRuntime) field(service, "lanChatListenerRuntime");
        LanNetworkPath path = LanNetworkPath.localInterfaceCandidate(iface,
                (Inet4Address) InetAddress.getByName("127.0.0.1"), 8, null);
        List<LanNetworkPath> completePlan = new ArrayList<>();
        LanPathLifecycle.Snapshot current = lifecycle.currentSnapshot();
        if (current != null) completePlan.addAll(current.paths());
        completePlan.add(path);
        lifecycle.reconcileCompletePlan(completePlan);
        LanPathVersion version = lifecycle.versionFor(path.identity());
        assertNotNull("loopback test path must have a current generation", version);
        Constructor<LanChatListenerPathPlan> planConstructor =
                LanChatListenerPathPlan.class.getDeclaredConstructor(LanNetworkPath.class, List.class);
        planConstructor.setAccessible(true);
        setField(service, "lanChatListenerPathPlan",
                planConstructor.newInstance(path, Collections.singletonList(path)));
        Method startListener = TrackingService.class.getDeclaredMethod(
                "startSecondaryLanChatListener", LanNetworkPath.class, LanPathVersion.class);
        startListener.setAccessible(true);
        startListener.invoke(service, path, version);
        String fingerprint = path.diagnosticFingerprint();
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3L);
        while (System.nanoTime() < deadline) {
            LanChatListenerInstance instance = runtime.getInstance(fingerprint);
            if (instance != null && instance.socket() != null && runtime.get(fingerprint) != null) {
                assertEquals("test must have exactly one unicast ingress path",
                        1, ((LanChatPathRegistry) field(service, "lanChatPathRegistry"))
                                .unicastListenerCount());
                return;
            }
            Thread.sleep(10L);
        }
        throw new AssertionError("loopback production listener did not become ready");
    }

    @Test
    public void chatMessageLostAckSurvivesServiceRestartAndRemainsIdempotent() throws Exception {
        final String senderId = "chat-e2e-restart-peer";
        final String messageId = "chat-e2e-lost-ack-" + System.nanoTime();
        final String body = "durable message survives receiver restart";
        DatagramSocket sender = new DatagramSocket(8887, InetAddress.getByName("127.0.0.1"));
        sender.setSoTimeout(3500);
        ServiceController<TrackingService> firstController =
                Robolectric.buildService(TrackingService.class).create();
        ServiceController<TrackingService> secondController = null;
        try {
            TrackingService first = firstController.get();
            Thread startup = (Thread) field(first, "startupThread");
            if (startup != null) {
                startup.interrupt();
                startup.join(1000L);
            }
            startLoopbackSecondaryListener(first, "test-chat-e2e-first");
            Method getPeerId = TrackingService.class.getDeclaredMethod("getUniqueDeviceId");
            getPeerId.setAccessible(true);
            String localPeerId = (String) getPeerId.invoke(first);
            Field secretField = TrackingService.class.getDeclaredField("RESCUE_SECRET");
            secretField.setAccessible(true);
            String secret = (String) secretField.get(null);
            // The first durable delivery succeeds, but the test deliberately discards its ACK.
            JSONObject message = LanP2pProtocol.create(
                    "chat.message", senderId, "android", "android-main");
            message.put("target_peer_id", localPeerId);
            message.put("message_id", messageId);
            message.put("body", body);
            message.put("display_name", "E2E Peer");
            message.put("created_at_ms", System.currentTimeMillis());
            byte[] messageBytes = LanP2pProtocol.encode(message, secret);
            sender.send(new DatagramPacket(messageBytes, messageBytes.length,
                    InetAddress.getByName("127.0.0.1"), 8888));
            DatagramPacket lostAck = new DatagramPacket(new byte[LanP2pProtocol.MAX_DATAGRAM_BYTES],
                    LanP2pProtocol.MAX_DATAGRAM_BYTES);
            sender.receive(lostAck);
            JSONObject firstAck = LanP2pProtocol.decode(
                    lostAck.getData(), lostAck.getOffset(), lostAck.getLength(),
                    secret);
            assertEquals("first attempt must produce a stored ACK", "chat.ack",
                    firstAck.optString("type"));

            LanChatStore firstStore = (LanChatStore) field(first, "lanChatStore");
            android.database.Cursor firstCount = firstStore.getReadableDatabase().rawQuery(
                    "SELECT COUNT(*) FROM lan_inbox WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?",
                    new String[]{"android:" + localPeerId, senderId, messageId});
            try {
                assertTrue(firstCount.moveToFirst());
                assertEquals("first receive must commit one durable Inbox row", 1, firstCount.getInt(0));
            } finally {
                firstCount.close();
            }

            // Simulate process/service loss after Inbox commit but before the sender records ACK.
            firstController.destroy();
            firstController = null;
            secondController = Robolectric.buildService(TrackingService.class).create();
            TrackingService second = secondController.get();
            Thread secondStartup = (Thread) field(second, "startupThread");
            if (secondStartup != null) {
                secondStartup.interrupt();
                secondStartup.join(1000L);
            }
            startLoopbackSecondaryListener(second, "test-chat-e2e-second");

            // Same message_id is retransmitted after restart. SQLite, not the in-memory
            // pending-receive map, must provide idempotency and allow the ACK to be repeated.
            sender.send(new DatagramPacket(messageBytes, messageBytes.length,
                    InetAddress.getByName("127.0.0.1"), 8888));
            DatagramPacket recoveredAck = new DatagramPacket(
                    new byte[LanP2pProtocol.MAX_DATAGRAM_BYTES],
                    LanP2pProtocol.MAX_DATAGRAM_BYTES);
            sender.receive(recoveredAck);
            JSONObject secondAck = LanP2pProtocol.decode(
                    recoveredAck.getData(), recoveredAck.getOffset(), recoveredAck.getLength(),
                    secret);
            assertEquals("retransmission after restart must receive another stored ACK",
                    "chat.ack", secondAck.optString("type"));
            assertEquals(messageId, secondAck.optString("message_id"));
            assertEquals(senderId, secondAck.optString("target_peer_id"));

            LanChatStore store = (LanChatStore) field(second, "lanChatStore");
            android.database.Cursor count = store.getReadableDatabase().rawQuery(
                    "SELECT COUNT(*) FROM lan_inbox WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?",
                    new String[]{"android:" + localPeerId, senderId, messageId});
            try {
                assertTrue(count.moveToFirst());
                assertEquals("duplicate delivery after service restart must not insert a second row",
                        1, count.getInt(0));
            } finally {
                count.close();
            }

            // Exercise the production ACK ingress handler against a fixed recipient row.
            // The endpoint is recorded as successfully sent evidence; an unrelated peer
            // cannot be added because the recipient snapshot is already frozen.
            String outgoingId = "chat-e2e-outgoing-" + System.nanoTime();
            java.util.Map<String, java.net.InetSocketAddress> fixedRecipients =
                    Collections.singletonMap(senderId,
                            new java.net.InetSocketAddress("127.0.0.1", 8887));
            assertTrue(store.enqueueWithRecipientSnapshot(outgoingId, localPeerId,
                    "outgoing fixed-recipient message", System.currentTimeMillis(), fixedRecipients));
            assertTrue(store.markAttempt(outgoingId, senderId, "127.0.0.1:8887", ""));
            assertTrue(store.recordSuccessfulSendEndpoint(
                    outgoingId, senderId, "127.0.0.1:8887"));
            JSONObject ack = LanP2pProtocol.create(
                    "chat.ack", senderId, "android", "android-main");
            ack.put("target_peer_id", localPeerId);
            ack.put("message_id", outgoingId);
            ack.put("status", "stored");
            byte[] ackBytes = LanP2pProtocol.encode(ack, secret);
            sender.send(new DatagramPacket(ackBytes, ackBytes.length,
                    InetAddress.getByName("127.0.0.1"), 8888));

            long ackDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3L);
            List<LanChatStore.Target> targets = Collections.emptyList();
            while (System.nanoTime() < ackDeadline) {
                targets = store.loadTargets(outgoingId);
                if (!targets.isEmpty() && "acked".equals(targets.get(0).status)) break;
                Thread.sleep(10L);
            }
            assertEquals("ACK must update the existing fixed target, not create another Peer",
                    1, targets.size());
            assertEquals(senderId, targets.get(0).peerId);
            assertEquals("acked", targets.get(0).status);
        } finally {
            sender.close();
            if (secondController != null) secondController.destroy();
            if (firstController != null) firstController.destroy();
        }
    }


    private static final class IsolatedLanChatDatabaseContext extends android.content.ContextWrapper {
        private final java.io.File databaseDirectory;
        IsolatedLanChatDatabaseContext(android.content.Context base, String namespace) {
            super(base);
            databaseDirectory = new java.io.File(base.getCacheDir(), "lan-chat-e2e-" + namespace);
            if (!databaseDirectory.exists() && !databaseDirectory.mkdirs()) {
                throw new IllegalStateException("Unable to create isolated SQLite directory");
            }
        }
        @Override public android.content.Context getApplicationContext() { return this; }
        @Override public java.io.File getDatabasePath(String name) {
            return new java.io.File(databaseDirectory, name);
        }
        @Override public android.database.sqlite.SQLiteDatabase openOrCreateDatabase(
                String name, int mode, android.database.sqlite.SQLiteDatabase.CursorFactory factory) {
            return android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(
                    getDatabasePath(name).getAbsolutePath(), factory);
        }
        @Override public android.database.sqlite.SQLiteDatabase openOrCreateDatabase(
                String name, int mode, android.database.sqlite.SQLiteDatabase.CursorFactory factory,
                android.database.DatabaseErrorHandler errorHandler) {
            return android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(
                    getDatabasePath(name).getAbsolutePath(), factory, errorHandler);
        }
        @Override public boolean deleteDatabase(String name) {
            java.io.File file = getDatabasePath(name);
            boolean deleted = !file.exists() || file.delete();
            new java.io.File(file.getPath() + "-wal").delete();
            new java.io.File(file.getPath() + "-shm").delete();
            return deleted;
        }
    }

    private static final class ServiceDatagramEndpoint {
        final TrackingService service;
        final LanNetworkPath path;
        final LanPathLifecycle lifecycle;
        final LanChatListenerRuntime runtime;
        final LanPathResourceOwner owner;
        final LanChatListenerRuntime.Lease lease;
        final LanChatDispatchContext context;
        final DatagramSocket socket;
        final LanChatStore store;

        ServiceDatagramEndpoint(TrackingService service, LanNetworkPath path,
                LanPathLifecycle lifecycle, LanChatListenerRuntime runtime,
                LanPathResourceOwner owner, LanChatListenerRuntime.Lease lease,
                LanChatDispatchContext context, DatagramSocket socket, LanChatStore store) {
            this.service = service;
            this.path = path;
            this.lifecycle = lifecycle;
            this.runtime = runtime;
            this.owner = owner;
            this.lease = lease;
            this.context = context;
            this.socket = socket;
            this.store = store;
        }

        void retire() {
            owner.revoke();
            runtime.remove(lease);
            if (!socket.isClosed()) socket.close();
        }
    }

    private static String getUniqueDeviceIdForTest(TrackingService service) throws Exception {
        Method method = TrackingService.class.getDeclaredMethod("getUniqueDeviceId");
        method.setAccessible(true);
        return (String) method.invoke(service);
    }

    private static void setTestDeviceId(TrackingService service, String peerId) {
        service.getSharedPreferences("device_finder_prefs", android.content.Context.MODE_PRIVATE)
                .edit().putString("saved_device_id", peerId).commit();
    }

    private static ServiceDatagramEndpoint installServiceDatagramEndpoint(
            TrackingService service, String iface, int port, String databaseNamespace)
            throws Exception {
        return installServiceDatagramEndpoint(service, iface,
                (Inet4Address) InetAddress.getByName("127.0.0.1"), 8, port, databaseNamespace);
    }

    private static ServiceDatagramEndpoint installServiceDatagramEndpoint(
            TrackingService service, String iface, Inet4Address localAddress,
            int prefixLength, int port, String databaseNamespace) throws Exception {
        Thread startup = (Thread) field(service, "startupThread");
        if (startup != null) {
            startup.interrupt();
            startup.join(1000L);
        }
        LanChatStore previousStore = (LanChatStore) field(service, "lanChatStore");
        if (previousStore != null) previousStore.close();
        LanChatStore isolatedStore = new LanChatStore(
                new IsolatedLanChatDatabaseContext(service, databaseNamespace));
        setField(service, "lanChatStore", isolatedStore);

        LanPathLifecycle lifecycle = (LanPathLifecycle) field(service, "lanPathLifecycle");
        LanChatListenerRuntime runtime =
                (LanChatListenerRuntime) field(service, "lanChatListenerRuntime");
        LanNetworkPath path = LanNetworkPath.localInterfaceCandidate(
                iface, localAddress, prefixLength, null);
        lifecycle.reconcileCompletePlan(Collections.singletonList(path));
        LanPathVersion version = lifecycle.versionFor(path.identity());
        assertNotNull("isolated service endpoint must have a current Path Version", version);
        LanPathResourceOwner owner = new LanPathResourceOwner(version, lifecycle);
        DatagramSocket socket = new DatagramSocket(port, localAddress);
        socket.setSoTimeout(3500);
        LanChatListenerRuntime.Lease lease = runtime.register(
                path.snapshotFingerprint(), socket, version, owner);
        LanChatDispatchContext context = LanChatDispatchContext.capture(
                runtime, socket, path.snapshotFingerprint(), lease.generation);
        assertNotNull("isolated service endpoint must capture its production Dispatch Context", context);
        return new ServiceDatagramEndpoint(service, path, lifecycle, runtime,
                owner, lease, context, socket, isolatedStore);
    }

    private static final class SiteLocalAddressInfo {
        final Inet4Address address;
        final int prefixLength;
        final String interfaceName;
        SiteLocalAddressInfo(Inet4Address address, int prefixLength, String interfaceName) {
            this.address = address;
            this.prefixLength = prefixLength;
            this.interfaceName = interfaceName;
        }
    }

    private static LanTransferPathSet singlePathPlanForLifecycleTest(LanNetworkPath path)
            throws Exception {
        Constructor<LanTransferPathSet> constructor =
                LanTransferPathSet.class.getDeclaredConstructor(List.class);
        constructor.setAccessible(true);
        return constructor.newInstance(Collections.singletonList(path));
    }

    private static Inet4Address broadcastForPrefix(Inet4Address address, int prefix)
            throws Exception {
        if (address == null || prefix < 1 || prefix > 30)
            throw new IllegalArgumentException("Test LAN prefix must be between /1 and /30");
        byte[] raw = address.getAddress();
        long value = ((raw[0] & 255L) << 24) | ((raw[1] & 255L) << 16)
                | ((raw[2] & 255L) << 8) | (raw[3] & 255L);
        long mask = (0xffffffffL << (32 - prefix)) & 0xffffffffL;
        long broadcast = (value & mask) | (~mask & 0xffffffffL);
        byte[] bytes = new byte[] {
                (byte) (broadcast >>> 24), (byte) (broadcast >>> 16),
                (byte) (broadcast >>> 8), (byte) broadcast };
        return (Inet4Address) InetAddress.getByAddress(bytes);
    }

    private static SiteLocalAddressInfo findSiteLocalAddressInfo() throws Exception {
        java.util.Enumeration<java.net.NetworkInterface> interfaces =
                java.net.NetworkInterface.getNetworkInterfaces();
        while (interfaces != null && interfaces.hasMoreElements()) {
            java.net.NetworkInterface networkInterface = interfaces.nextElement();
            if (!networkInterface.isUp() || networkInterface.isLoopback()) continue;
            for (java.net.InterfaceAddress candidate : networkInterface.getInterfaceAddresses()) {
                InetAddress address = candidate.getAddress();
                if (address instanceof Inet4Address && address.isSiteLocalAddress()
                        && !address.isLoopbackAddress() && !address.isAnyLocalAddress()) {
                    int prefix = candidate.getNetworkPrefixLength();
                    if (prefix < 1 || prefix > 32) prefix = 16;
                    return new SiteLocalAddressInfo((Inet4Address) address, prefix,
                            networkInterface.getName());
                }
            }
        }
        throw new AssertionError("CI host must expose one bindable site-local IPv4 interface");
    }

    private static void attachEndpointAsPrimarySender(ServiceDatagramEndpoint endpoint)
            throws Exception {
        LanChatListenerInstance instance = new LanChatListenerInstance(
                endpoint.path.snapshotFingerprint(), endpoint.lease.pathVersion, endpoint.owner);
        assertTrue(instance.attachSocket(endpoint.socket));
        setField(endpoint.service, "rescueSocketRef", endpoint.socket);
        setField(endpoint.service, "rescueSocketBoundPath", endpoint.path);
        setField(endpoint.service, "rescueSocketPathFingerprint", endpoint.path.snapshotFingerprint());
        setField(endpoint.service, "activeLanChatListenerInstance", instance);
        Constructor<LanChatListenerPathPlan> constructor =
                LanChatListenerPathPlan.class.getDeclaredConstructor(LanNetworkPath.class, List.class);
        constructor.setAccessible(true);
        setField(endpoint.service, "lanChatListenerPathPlan",
                constructor.newInstance(endpoint.path, Collections.singletonList(endpoint.path)));
    }

    private static DatagramPacket receiveDatagram(DatagramSocket socket) throws Exception {
        DatagramPacket packet = new DatagramPacket(new byte[4096], 4096);
        socket.receive(packet);
        return packet;
    }

    private static void awaitTargetStatus(LanChatStore store, String messageId,
            String peerId, String expectedStatus) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3L);
        while (System.nanoTime() < deadline) {
            List<LanChatStore.Target> targets = store.loadTargets(messageId);
            for (LanChatStore.Target target : targets) {
                if (peerId.equals(target.peerId) && expectedStatus.equals(target.status)) return;
            }
            Thread.sleep(10L);
        }
        throw new AssertionError("Outbox target did not reach status " + expectedStatus
                + " for " + messageId + " / " + peerId);
    }

    @Test
    public void twoServiceEndpointsCompleteChatMessageAckOverRealUdpAndIndependentSqlite()
            throws Exception {
        final String peerA = "android-e2e-peer-a";
        final String peerB = "android-e2e-peer-b";
        final String messageId = "two-service-chat-e2e-" + System.nanoTime();
        final String body = "two independent services over real loopback UDP";
        ServiceController<TrackingService> controllerA =
                Robolectric.buildService(TrackingService.class).create();
        ServiceController<TrackingService> controllerB =
                Robolectric.buildService(TrackingService.class).create();
        ServiceDatagramEndpoint endpointA = null;
        ServiceDatagramEndpoint endpointB = null;
        try {
            TrackingService serviceA = controllerA.get();
            TrackingService serviceB = controllerB.get();
            endpointA = installServiceDatagramEndpoint(
                    serviceA, "two-service-e2e-a", 8889, "sender-a");
            endpointB = installServiceDatagramEndpoint(
                    serviceB, "two-service-e2e-b", 8888, "receiver-b");
            assertFalse("sender and receiver must own independent SQLite helpers",
                    endpointA.store == endpointB.store);

            setTestDeviceId(serviceA, peerA);
            java.util.Map<String, java.net.InetSocketAddress> fixedRecipients =
                    Collections.singletonMap(peerB,
                            new java.net.InetSocketAddress("127.0.0.1", 8888));
            assertTrue(endpointA.store.enqueueWithRecipientSnapshot(messageId, peerA,
                    body, System.currentTimeMillis(), fixedRecipients));
            assertTrue(endpointA.store.markAttempt(messageId, peerB, "127.0.0.1:8888", ""));
            assertTrue(endpointA.store.recordSuccessfulSendEndpoint(
                    messageId, peerB, "127.0.0.1:8888"));
            Method packetBuilder = TrackingService.class.getDeclaredMethod(
                    "buildAuthenticatedLanChatPacket",
                    String.class, String.class, String.class, String.class);
            packetBuilder.setAccessible(true);
            byte[] messageBytes = (byte[]) packetBuilder.invoke(
                    serviceA, peerA, peerB, messageId, body);

            // The production receive handler authenticates target_peer_id against the
            // receiver's local identity, so establish B's test identity before ingress.
            setTestDeviceId(serviceB, peerB);

            // A -> B: the real production packet builder emits a UDP datagram from A's
            // bound socket; B's production authenticated receive handler commits its own DB.
            endpointA.socket.send(new DatagramPacket(messageBytes, messageBytes.length,
                    InetAddress.getByName("127.0.0.1"), 8888));
            assertTrue(endpointA.store.recordSuccessfulSendEndpoint(
                    messageId, peerB, "127.0.0.1:8888"));
            DatagramPacket firstMessage = receiveDatagram(endpointB.socket);
            assertEquals(8889, firstMessage.getPort());
            serviceB.handleSecondaryLanRealtimePacket(
                    endpointB.socket, firstMessage, android.os.SystemClock.elapsedRealtime(),
                    endpointB.context);

            // B -> A: receive and deliberately discard the first stored ACK to simulate loss.
            DatagramPacket lostAck = receiveDatagram(endpointA.socket);
            JSONObject lostAckEnvelope = LanP2pProtocol.decode(
                    lostAck.getData(), lostAck.getOffset(), lostAck.getLength(),
                    "your_private_secret_key");
            assertEquals("chat.ack", lostAckEnvelope.optString("type"));
            assertEquals(messageId, lostAckEnvelope.optString("message_id"));

            android.database.Cursor inboxAfterFirstDelivery =
                    endpointB.store.getReadableDatabase().rawQuery(
                            "SELECT COUNT(*) FROM lan_inbox WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?",
                            new String[]{"android:" + peerB, peerA, messageId});
            try {
                assertTrue(inboxAfterFirstDelivery.moveToFirst());
                assertEquals("receiver must commit before the first ACK is emitted",
                        1, inboxAfterFirstDelivery.getInt(0));
            } finally {
                inboxAfterFirstDelivery.close();
            }

            // Retransmit the same immutable message ID. B must not create another Inbox row,
            // but must repeat chat.ack so A can finish its own durable Outbox target.
            endpointA.socket.send(new DatagramPacket(messageBytes, messageBytes.length,
                    InetAddress.getByName("127.0.0.1"), 8888));
            DatagramPacket repeatedMessage = receiveDatagram(endpointB.socket);
            serviceB.handleSecondaryLanRealtimePacket(
                    endpointB.socket, repeatedMessage, android.os.SystemClock.elapsedRealtime(),
                    endpointB.context);
            DatagramPacket finalAck = receiveDatagram(endpointA.socket);
            JSONObject finalAckEnvelope = LanP2pProtocol.decode(
                    finalAck.getData(), finalAck.getOffset(), finalAck.getLength(),
                    "your_private_secret_key");
            assertEquals("chat.ack", finalAckEnvelope.optString("type"));
            assertEquals(messageId, finalAckEnvelope.optString("message_id"));
            setTestDeviceId(serviceA, peerA);
            serviceA.handleSecondaryLanRealtimePacket(
                    endpointA.socket, finalAck, android.os.SystemClock.elapsedRealtime(),
                    endpointA.context);
            awaitTargetStatus(endpointA.store, messageId, peerB, "acked");

            android.database.Cursor finalInboxCount = endpointB.store.getReadableDatabase().rawQuery(
                    "SELECT COUNT(*) FROM lan_inbox WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?",
                    new String[]{"android:" + peerB, peerA, messageId});
            try {
                assertTrue(finalInboxCount.moveToFirst());
                assertEquals("lost ACK retransmission must remain exactly-once in receiver SQLite",
                        1, finalInboxCount.getInt(0));
            } finally {
                finalInboxCount.close();
            }
            android.database.Cursor senderMustNotSeeReceiverInbox =
                    endpointA.store.getReadableDatabase().rawQuery(
                            "SELECT COUNT(*) FROM lan_inbox WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?",
                            new String[]{"android:" + peerB, peerA, messageId});
            try {
                assertTrue(senderMustNotSeeReceiverInbox.moveToFirst());
                assertEquals("independent sender DB must not contain receiver Inbox rows",
                        0, senderMustNotSeeReceiverInbox.getInt(0));
            } finally {
                senderMustNotSeeReceiverInbox.close();
            }
            List<LanChatStore.Target> finalTargets = endpointA.store.loadTargets(messageId);
            assertEquals("sender's fixed recipient snapshot must remain unchanged", 1, finalTargets.size());
            assertEquals(peerB, finalTargets.get(0).peerId);
            assertEquals("acked", finalTargets.get(0).status);
        } finally {
            if (endpointA != null) endpointA.retire();
            if (endpointB != null) endpointB.retire();
            controllerA.destroy();
            controllerB.destroy();
        }
    }

    @Test
    public void inboxCommitFailureDoesNotAckAndRetryAfterReceiverRestartRecovers()
            throws Exception {
        final String peerA = "android-precommit-peer-a";
        final String peerB = "android-precommit-peer-b";
        final String messageId = "precommit-recovery-" + System.nanoTime();
        final String body = "message must remain pending when receiver commit fails";
        final String receiverDatabaseNamespace = "precommit-receiver-" + System.nanoTime();
        FailFirstPersistSecondaryListenerService.failFirst =
                new java.util.concurrent.atomic.AtomicBoolean(true);
        CountDownLatch firstPersistAttempt = new CountDownLatch(1);
        FailFirstPersistSecondaryListenerService.persistAttempted = firstPersistAttempt;

        ServiceController<TrackingService> controllerA =
                Robolectric.buildService(TrackingService.class).create();
        ServiceController<FailFirstPersistSecondaryListenerService> controllerB1 =
                Robolectric.buildService(FailFirstPersistSecondaryListenerService.class).create();
        ServiceDatagramEndpoint endpointA = null;
        ServiceDatagramEndpoint endpointB1 = null;
        ServiceDatagramEndpoint endpointB2 = null;
        ServiceController<TrackingService> controllerB2 = null;
        try {
            TrackingService serviceA = controllerA.get();
            FailFirstPersistSecondaryListenerService serviceB1 = controllerB1.get();
            endpointA = installServiceDatagramEndpoint(
                    serviceA, "precommit-sender", 8889, "precommit-sender-" + System.nanoTime());
            endpointB1 = installServiceDatagramEndpoint(
                    serviceB1, "precommit-receiver-b1", 8888, receiverDatabaseNamespace);
            setTestDeviceId(serviceA, peerA);
            setTestDeviceId(serviceB1, peerB);

            java.util.Map<String, java.net.InetSocketAddress> fixedRecipients =
                    Collections.singletonMap(peerB,
                            new java.net.InetSocketAddress("127.0.0.1", 8888));
            assertTrue(endpointA.store.enqueueWithRecipientSnapshot(messageId, peerA,
                    body, System.currentTimeMillis(), fixedRecipients));
            assertTrue(endpointA.store.markAttempt(messageId, peerB, "127.0.0.1:8888", ""));
            Method packetBuilder = TrackingService.class.getDeclaredMethod(
                    "buildAuthenticatedLanChatPacket",
                    String.class, String.class, String.class, String.class);
            packetBuilder.setAccessible(true);
            byte[] immutablePacket = (byte[]) packetBuilder.invoke(
                    serviceA, peerA, peerB, messageId, body);

            endpointA.socket.send(new DatagramPacket(immutablePacket, immutablePacket.length,
                    InetAddress.getByName("127.0.0.1"), 8888));
            assertTrue("sender must persist the successful endpoint before accepting its ACK",
                    endpointA.store.recordSuccessfulSendEndpoint(
                            messageId, peerB, "127.0.0.1:8888"));
            DatagramPacket firstAttempt = receiveDatagram(endpointB1.socket);
            serviceB1.handleSecondaryLanRealtimePacket(endpointB1.socket, firstAttempt,
                    android.os.SystemClock.elapsedRealtime(), endpointB1.context);
            assertTrue("first persistence attempt must reach the injected pre-commit failure",
                    firstPersistAttempt.await(3L, TimeUnit.SECONDS));

            android.database.Cursor emptyInbox = endpointB1.store.getReadableDatabase().rawQuery(
                    "SELECT COUNT(*) FROM lan_inbox WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?",
                    new String[]{"android:" + peerB, peerA, messageId});
            try {
                assertTrue(emptyInbox.moveToFirst());
                assertEquals("failed Inbox commit must leave no durable row", 0, emptyInbox.getInt(0));
            } finally {
                emptyInbox.close();
            }

            endpointA.socket.setSoTimeout(450);
            try {
                receiveDatagram(endpointA.socket);
                throw new AssertionError("receiver must not ACK a message whose Inbox commit failed");
            } catch (SocketTimeoutException expectedNoAck) {
                // No durable Inbox commit means no stored ACK.
            }

            // Recreate the receiver against the same durable database and resend the
            // exact immutable packet. The fixed recipient is not expanded or rewritten.
            endpointB1.retire();
            endpointB1 = null;
            controllerB1.destroy();
            controllerB2 = Robolectric.buildService(TrackingService.class).create();
            TrackingService serviceB2 = controllerB2.get();
            endpointB2 = installServiceDatagramEndpoint(
                    serviceB2, "precommit-receiver-b2", 8888, receiverDatabaseNamespace);
            setTestDeviceId(serviceB2, peerB);
            endpointA.socket.setSoTimeout(3500);
            endpointA.socket.send(new DatagramPacket(immutablePacket, immutablePacket.length,
                    InetAddress.getByName("127.0.0.1"), 8888));
            DatagramPacket retriedMessage = receiveDatagram(endpointB2.socket);
            serviceB2.handleSecondaryLanRealtimePacket(endpointB2.socket, retriedMessage,
                    android.os.SystemClock.elapsedRealtime(), endpointB2.context);
            DatagramPacket storedAck = receiveDatagram(endpointA.socket);
            JSONObject ackEnvelope = LanP2pProtocol.decode(
                    storedAck.getData(), storedAck.getOffset(), storedAck.getLength(),
                    "your_private_secret_key");
            assertEquals("chat.ack", ackEnvelope.optString("type"));
            assertEquals(messageId, ackEnvelope.optString("message_id"));
            setTestDeviceId(serviceA, peerA);
            serviceA.handleSecondaryLanRealtimePacket(endpointA.socket, storedAck,
                    android.os.SystemClock.elapsedRealtime(), endpointA.context);
            awaitTargetStatus(endpointA.store, messageId, peerB, "acked");

            android.database.Cursor recoveredInbox = endpointB2.store.getReadableDatabase().rawQuery(
                    "SELECT COUNT(*),MAX(body) FROM lan_inbox WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?",
                    new String[]{"android:" + peerB, peerA, messageId});
            try {
                assertTrue(recoveredInbox.moveToFirst());
                assertEquals("successful retry must create exactly one Inbox row",
                        1, recoveredInbox.getInt(0));
                assertEquals(body, recoveredInbox.getString(1));
            } finally {
                recoveredInbox.close();
            }
            List<LanChatStore.Target> targets = endpointA.store.loadTargets(messageId);
            assertEquals("retry must preserve the original fixed recipient set", 1, targets.size());
            assertEquals(peerB, targets.get(0).peerId);
            assertEquals("acked", targets.get(0).status);
        } finally {
            if (endpointA != null) endpointA.retire();
            if (endpointB1 != null) endpointB1.retire();
            if (endpointB2 != null) endpointB2.retire();
            if (controllerB2 != null) controllerB2.destroy();
            controllerB1.destroy();
            controllerA.destroy();
            FailFirstPersistSecondaryListenerService.failFirst = null;
            FailFirstPersistSecondaryListenerService.persistAttempted = null;
        }
    }

    @Test
    public void receiverProcessRestartReplaysDuplicateMessageFromDurableInboxAndReacks()
            throws Exception {
        final String peerA = "android-restart-peer-a";
        final String peerB = "android-restart-peer-b";
        final String messageId = "receiver-restart-dedupe-" + System.nanoTime();
        final String body = "same immutable message survives receiver process restart";
        final String receiverDatabaseNamespace = "restart-receiver-" + System.nanoTime();
        ServiceController<TrackingService> controllerA =
                Robolectric.buildService(TrackingService.class).create();
        ServiceController<TrackingService> controllerB1 =
                Robolectric.buildService(TrackingService.class).create();
        ServiceDatagramEndpoint endpointA = null;
        ServiceDatagramEndpoint endpointB1 = null;
        ServiceDatagramEndpoint endpointB2 = null;
        ServiceController<TrackingService> controllerB2 = null;
        try {
            TrackingService serviceA = controllerA.get();
            TrackingService serviceB1 = controllerB1.get();
            endpointA = installServiceDatagramEndpoint(
                    serviceA, "receiver-restart-a", 8889, "restart-sender-" + System.nanoTime());
            endpointB1 = installServiceDatagramEndpoint(
                    serviceB1, "receiver-restart-b1", 8888, receiverDatabaseNamespace);
            setTestDeviceId(serviceA, peerA);
            setTestDeviceId(serviceB1, peerB);

            java.util.Map<String, java.net.InetSocketAddress> fixedRecipients =
                    Collections.singletonMap(peerB,
                            new java.net.InetSocketAddress("127.0.0.1", 8888));
            assertTrue(endpointA.store.enqueueWithRecipientSnapshot(messageId, peerA,
                    body, System.currentTimeMillis(), fixedRecipients));
            assertTrue(endpointA.store.markAttempt(messageId, peerB, "127.0.0.1:8888", ""));
            Method packetBuilder = TrackingService.class.getDeclaredMethod(
                    "buildAuthenticatedLanChatPacket",
                    String.class, String.class, String.class, String.class);
            packetBuilder.setAccessible(true);
            byte[] messageBytes = (byte[]) packetBuilder.invoke(
                    serviceA, peerA, peerB, messageId, body);

            // First receiver process commits Inbox and emits ACK; deliberately lose that ACK.
            endpointA.socket.send(new DatagramPacket(messageBytes, messageBytes.length,
                    InetAddress.getByName("127.0.0.1"), 8888));
            assertTrue(endpointA.store.recordSuccessfulSendEndpoint(
                    messageId, peerB, "127.0.0.1:8888"));
            DatagramPacket firstMessage = receiveDatagram(endpointB1.socket);
            serviceB1.handleSecondaryLanRealtimePacket(endpointB1.socket, firstMessage,
                    android.os.SystemClock.elapsedRealtime(), endpointB1.context);
            DatagramPacket lostAck = receiveDatagram(endpointA.socket);
            JSONObject firstAck = LanP2pProtocol.decode(
                    lostAck.getData(), lostAck.getOffset(), lostAck.getLength(),
                    "your_private_secret_key");
            assertEquals("chat.ack", firstAck.optString("type"));
            assertEquals(messageId, firstAck.optString("message_id"));

            android.database.Cursor firstInbox = endpointB1.store.getReadableDatabase().rawQuery(
                    "SELECT COUNT(*),MAX(body) FROM lan_inbox "
                            + "WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?",
                    new String[]{"android:" + peerB, peerA, messageId});
            try {
                assertTrue(firstInbox.moveToFirst());
                assertEquals(1, firstInbox.getInt(0));
                assertEquals(body, firstInbox.getString(1));
            } finally {
                firstInbox.close();
            }

            // Destroy the actual receiver Service and its SQLite helper. The next Service
            // opens the same isolated database namespace, modeling process/service restart.
            endpointB1.retire();
            endpointB1 = null;
            controllerB1.destroy();

            controllerB2 = Robolectric.buildService(TrackingService.class).create();
            TrackingService serviceB2 = controllerB2.get();
            endpointB2 = installServiceDatagramEndpoint(
                    serviceB2, "receiver-restart-b2", 8888, receiverDatabaseNamespace);
            setTestDeviceId(serviceB2, peerB);

            // A retries the exact packet/message ID after restart. Durable Inbox uniqueness,
            // not the in-memory pendingReceive map, must suppress duplicate storage and re-ACK.
            endpointA.socket.send(new DatagramPacket(messageBytes, messageBytes.length,
                    InetAddress.getByName("127.0.0.1"), 8888));
            DatagramPacket repeatedMessage = receiveDatagram(endpointB2.socket);
            serviceB2.handleSecondaryLanRealtimePacket(endpointB2.socket, repeatedMessage,
                    android.os.SystemClock.elapsedRealtime(), endpointB2.context);
            DatagramPacket recoveryAck = receiveDatagram(endpointA.socket);
            JSONObject recoveryEnvelope = LanP2pProtocol.decode(
                    recoveryAck.getData(), recoveryAck.getOffset(), recoveryAck.getLength(),
                    "your_private_secret_key");
            assertEquals("restarted receiver must re-ACK the durable duplicate",
                    "chat.ack", recoveryEnvelope.optString("type"));
            assertEquals(messageId, recoveryEnvelope.optString("message_id"));
            setTestDeviceId(serviceA, peerA);
            serviceA.handleSecondaryLanRealtimePacket(endpointA.socket, recoveryAck,
                    android.os.SystemClock.elapsedRealtime(), endpointA.context);
            awaitTargetStatus(endpointA.store, messageId, peerB, "acked");

            android.database.Cursor finalInbox = endpointB2.store.getReadableDatabase().rawQuery(
                    "SELECT COUNT(*),MAX(body) FROM lan_inbox "
                            + "WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?",
                    new String[]{"android:" + peerB, peerA, messageId});
            try {
                assertTrue(finalInbox.moveToFirst());
                assertEquals("receiver restart must not duplicate the durable Inbox row",
                        1, finalInbox.getInt(0));
                assertEquals(body, finalInbox.getString(1));
            } finally {
                finalInbox.close();
            }
            List<LanChatStore.Target> targets = endpointA.store.loadTargets(messageId);
            assertEquals(1, targets.size());
            assertEquals("fixed recipient remains the original peer", peerB, targets.get(0).peerId);
            assertEquals("acked", targets.get(0).status);

            // Recover the legacy UI projection after the durable ACK boundary.
            setTestDeviceId(serviceB2, peerB);
            Method projection = TrackingService.class.getDeclaredMethod("projectUndisplayedLanChatInbox");
            projection.setAccessible(true);
            projection.invoke(serviceB2);
            android.content.SharedPreferences prefs = serviceB2.getSharedPreferences(
                    "device_finder_prefs", android.content.Context.MODE_PRIVATE);
            String historyAfterRecovery = prefs.getString("chat_history", "");
            assertTrue("restart projection must restore the durable message into chat history",
                    historyAfterRecovery.contains(body));
            assertTrue("projection must persist the stable message ID",
                    prefs.getString("lan_chat_received_message_ids", "").contains(peerA + ":" + messageId));
            projection.invoke(serviceB2);
            assertEquals("replayed projection must not duplicate the visible message",
                    1, countOccurrences(prefs.getString("chat_history", ""), body));
            android.database.Cursor displayed = endpointB2.store.getReadableDatabase().rawQuery(
                    "SELECT displayed FROM lan_inbox WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?",
                    new String[]{"android:" + peerB, peerA, messageId});
            try {
                assertTrue(displayed.moveToFirst());
                assertEquals("successful recovery projection must mark the Inbox row displayed",
                        1, displayed.getInt(0));
            } finally {
                displayed.close();
            }
        } finally {
            if (endpointA != null) endpointA.retire();
            if (endpointB1 != null) endpointB1.retire();
            if (endpointB2 != null) endpointB2.retire();
            if (controllerB2 != null) controllerB2.destroy();
            controllerB1.destroy();
            controllerA.destroy();
        }
    }


    @Test
    public void senderRestartAfterAckLedgerFailureReplaysAckWithoutDuplicateInbox()
            throws Exception {
        final String peerA = "android-ack-restart-a";
        final String peerB = "android-ack-restart-b";
        final String messageId = "sender-ack-restart-" + System.nanoTime();
        final String body = "sender must recover a stored ACK after its ledger commit fails";
        final String senderDatabaseNamespace = "ack-restart-sender-" + System.nanoTime();
        ServiceController<TrackingService> controllerA1 =
                Robolectric.buildService(TrackingService.class).create();
        ServiceController<TrackingService> controllerA2 = null;
        ServiceController<TrackingService> controllerB =
                Robolectric.buildService(TrackingService.class).create();
        ServiceDatagramEndpoint endpointA1 = null;
        ServiceDatagramEndpoint endpointA2 = null;
        ServiceDatagramEndpoint endpointB = null;
        try {
            TrackingService serviceA1 = controllerA1.get();
            TrackingService serviceB = controllerB.get();
            endpointA1 = installServiceDatagramEndpoint(
                    serviceA1, "ack-restart-a1", 8889, senderDatabaseNamespace);
            endpointB = installServiceDatagramEndpoint(
                    serviceB, "ack-restart-b", 8888, "ack-restart-receiver");
            setTestDeviceId(serviceA1, peerA);
            setTestDeviceId(serviceB, peerB);

            java.util.Map<String, java.net.InetSocketAddress> fixedRecipients = Collections.singletonMap(peerB,
                    new java.net.InetSocketAddress("127.0.0.1", 8888));
            assertTrue(endpointA1.store.enqueueWithRecipientSnapshot(messageId, peerA,
                    body, System.currentTimeMillis(), fixedRecipients));
            assertTrue(endpointA1.store.markAttempt(messageId, peerB, "127.0.0.1:8888", ""));
            Method packetBuilder = TrackingService.class.getDeclaredMethod(
                    "buildAuthenticatedLanChatPacket",
                    String.class, String.class, String.class, String.class);
            packetBuilder.setAccessible(true);
            byte[] immutablePacket = (byte[]) packetBuilder.invoke(
                    serviceA1, peerA, peerB, messageId, body);

            endpointA1.socket.send(new DatagramPacket(immutablePacket, immutablePacket.length,
                    InetAddress.getByName("127.0.0.1"), 8888));
            assertTrue(endpointA1.store.recordSuccessfulSendEndpoint(
                    messageId, peerB, "127.0.0.1:8888"));
            DatagramPacket firstMessage = receiveDatagram(endpointB.socket);
            serviceB.handleSecondaryLanRealtimePacket(endpointB.socket, firstMessage,
                    android.os.SystemClock.elapsedRealtime(), endpointB.context);
            DatagramPacket firstAck = receiveDatagram(endpointA1.socket);
            JSONObject firstAckEnvelope = LanP2pProtocol.decode(
                    firstAck.getData(), firstAck.getOffset(), firstAck.getLength(),
                    "your_private_secret_key");
            assertEquals("chat.ack", firstAckEnvelope.optString("type"));
            assertEquals(messageId, firstAckEnvelope.optString("message_id"));

            // Force the durable target update to fail after the ACK has reached A1.
            // The production handler must fail closed and leave the fixed target pending.
            endpointA1.store.getWritableDatabase().execSQL(
                    "CREATE TRIGGER fail_ack_ledger_commit BEFORE UPDATE OF status ON lan_outbox_targets "
                    + "WHEN OLD.message_id='" + messageId + "' "
                    + "BEGIN SELECT RAISE(ABORT, 'injected ACK ledger failure'); END");
            setTestDeviceId(serviceA1, peerA);
            serviceA1.handleSecondaryLanRealtimePacket(endpointA1.socket, firstAck,
                    android.os.SystemClock.elapsedRealtime(), endpointA1.context);
            Thread.sleep(300L);
            List<LanChatStore.Target> beforeRestart = endpointA1.store.loadTargets(messageId);
            assertEquals(1, beforeRestart.size());
            assertFalse("failed ACK ledger transaction must not confirm the target",
                    "acked".equals(beforeRestart.get(0).status));

            // Destroy sender Service and reopen the same durable Outbox namespace.
            endpointA1.retire();
            endpointA1 = null;
            controllerA1.destroy();
            controllerA1 = null;
            controllerA2 = Robolectric.buildService(TrackingService.class).create();
            TrackingService serviceA2 = controllerA2.get();
            endpointA2 = installServiceDatagramEndpoint(
                    serviceA2, "ack-restart-a2", 8889, senderDatabaseNamespace);
            setTestDeviceId(serviceA2, peerA);
            List<LanChatStore.Target> reopened = endpointA2.store.loadTargets(messageId);
            assertEquals("sender restart must preserve the exact fixed recipient", 1, reopened.size());
            assertEquals(peerB, reopened.get(0).peerId);
            assertFalse("sender restart must not invent an ACK after failed commit",
                    "acked".equals(reopened.get(0).status));

            // Retransmit identical bytes/message_id. B's durable Inbox deduplicates and re-ACKs.
            setTestDeviceId(serviceB, peerB);
            endpointA2.socket.send(new DatagramPacket(immutablePacket, immutablePacket.length,
                    InetAddress.getByName("127.0.0.1"), 8888));
            DatagramPacket duplicateMessage = receiveDatagram(endpointB.socket);
            serviceB.handleSecondaryLanRealtimePacket(endpointB.socket, duplicateMessage,
                    android.os.SystemClock.elapsedRealtime(), endpointB.context);
            DatagramPacket replayedAck = receiveDatagram(endpointA2.socket);
            JSONObject replayedEnvelope = LanP2pProtocol.decode(
                    replayedAck.getData(), replayedAck.getOffset(), replayedAck.getLength(),
                    "your_private_secret_key");
            assertEquals("receiver must re-ACK the durable duplicate", "chat.ack",
                    replayedEnvelope.optString("type"));
            assertEquals(messageId, replayedEnvelope.optString("message_id"));

            // Remove the injected failure only after the ACK is received, then run the
            // real authenticated ACK ingress and SQLite target mutation on the new sender.
            endpointA2.store.getWritableDatabase().execSQL("DROP TRIGGER IF EXISTS fail_ack_ledger_commit");
            setTestDeviceId(serviceA2, peerA);
            serviceA2.handleSecondaryLanRealtimePacket(endpointA2.socket, replayedAck,
                    android.os.SystemClock.elapsedRealtime(), endpointA2.context);
            awaitTargetStatus(endpointA2.store, messageId, peerB, "acked");

            android.database.Cursor inbox = endpointB.store.getReadableDatabase().rawQuery(
                    "SELECT COUNT(*),MAX(body) FROM lan_inbox "
                            + "WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?",
                    new String[]{"android:" + peerB, peerA, messageId});
            try {
                assertTrue(inbox.moveToFirst());
                assertEquals("ACK replay must not duplicate the receiver Inbox", 1, inbox.getInt(0));
                assertEquals(body, inbox.getString(1));
            } finally {
                inbox.close();
            }
            List<LanChatStore.Target> finalTargets = endpointA2.store.loadTargets(messageId);
            assertEquals(1, finalTargets.size());
            assertEquals(peerB, finalTargets.get(0).peerId);
            assertEquals("acked", finalTargets.get(0).status);
        } finally {
            if (endpointA1 != null) endpointA1.retire();
            if (endpointA2 != null) endpointA2.retire();
            if (endpointB != null) endpointB.retire();
            if (controllerA2 != null) controllerA2.destroy();
            if (controllerA1 != null) controllerA1.destroy();
            controllerB.destroy();
        }
    }

    @Test
    public void inboxProjectionCommitBeforeDisplayedMarkerSurvivesRestartIdempotently()
            throws Exception {
        final String peerA = "android-projection-restart-peer";
        final String peerB = "android-projection-restart-local";
        final String messageId = "projection-commit-gap-" + System.nanoTime();
        final String body = "history commit must not duplicate after marker failure";
        final String receiverDatabaseNamespace = "projection-restart-" + System.nanoTime();
        ServiceController<TrackingService> controllerB1 =
                Robolectric.buildService(TrackingService.class).create();
        ServiceController<TrackingService> controllerB2 = null;
        ServiceDatagramEndpoint endpointB1 = null;
        ServiceDatagramEndpoint endpointB2 = null;
        try {
            TrackingService serviceB1 = controllerB1.get();
            endpointB1 = installServiceDatagramEndpoint(
                    serviceB1, "projection-restart-b1", 8888, receiverDatabaseNamespace);
            setTestDeviceId(serviceB1, peerB);
            assertTrue(endpointB1.store.storeIncoming("android:" + peerB, peerA, messageId,
                    body, "Projection Peer", System.currentTimeMillis(), "12:34"));

            // The trigger aborts only the SQLite displayed marker, after the production
            // projection has successfully committed chat history and the stable-ID index.
            endpointB1.store.getWritableDatabase().execSQL(
                    "CREATE TRIGGER fail_inbox_display_marker BEFORE UPDATE OF displayed ON lan_inbox "
                    + "WHEN OLD.message_id='" + messageId + "' "
                    + "BEGIN SELECT RAISE(ABORT, 'injected displayed marker failure'); END");
            Method projection = TrackingService.class.getDeclaredMethod("projectUndisplayedLanChatInbox");
            projection.setAccessible(true);
            projection.invoke(serviceB1);

            android.content.SharedPreferences prefsB1 = serviceB1.getSharedPreferences(
                    "device_finder_prefs", android.content.Context.MODE_PRIVATE);
            String firstHistory = prefsB1.getString("chat_history", "");
            String firstIds = prefsB1.getString("lan_chat_received_message_ids", "");
            assertTrue("history must commit before the displayed marker update", firstHistory.contains(body));
            assertTrue("stable ID must commit with history", firstIds.contains(peerA + ":" + messageId));
            android.database.Cursor beforeRestart = endpointB1.store.getReadableDatabase().rawQuery(
                    "SELECT displayed FROM lan_inbox WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?",
                    new String[]{"android:" + peerB, peerA, messageId});
            try {
                assertTrue(beforeRestart.moveToFirst());
                assertEquals("injected failure must leave the durable row replayable",
                        0, beforeRestart.getInt(0));
            } finally {
                beforeRestart.close();
            }

            endpointB1.retire();
            endpointB1 = null;
            controllerB1.destroy();
            controllerB1 = null;
            controllerB2 = Robolectric.buildService(TrackingService.class).create();
            TrackingService serviceB2 = controllerB2.get();
            endpointB2 = installServiceDatagramEndpoint(
                    serviceB2, "projection-restart-b2", 8888, receiverDatabaseNamespace);
            setTestDeviceId(serviceB2, peerB);
            endpointB2.store.getWritableDatabase().execSQL(
                    "DROP TRIGGER IF EXISTS fail_inbox_display_marker");

            Method replayProjection = TrackingService.class.getDeclaredMethod(
                    "projectUndisplayedLanChatInbox");
            replayProjection.setAccessible(true);
            replayProjection.invoke(serviceB2);
            android.content.SharedPreferences prefsB2 = serviceB2.getSharedPreferences(
                    "device_finder_prefs", android.content.Context.MODE_PRIVATE);
            assertEquals("restart must not append the already-committed history a second time",
                    1, countOccurrences(prefsB2.getString("chat_history", ""), body));
            assertTrue("stable message ID must survive service restart",
                    prefsB2.getString("lan_chat_received_message_ids", "")
                            .contains(peerA + ":" + messageId));
            android.database.Cursor afterRestart = endpointB2.store.getReadableDatabase().rawQuery(
                    "SELECT COUNT(*),MIN(displayed),MAX(body) FROM lan_inbox "
                            + "WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?",
                    new String[]{"android:" + peerB, peerA, messageId});
            try {
                assertTrue(afterRestart.moveToFirst());
                assertEquals(1, afterRestart.getInt(0));
                assertEquals("replayed projection must finally commit displayed=1",
                        1, afterRestart.getInt(1));
                assertEquals(body, afterRestart.getString(2));
            } finally {
                afterRestart.close();
            }
        } finally {
            if (endpointB1 != null) endpointB1.retire();
            if (endpointB2 != null) endpointB2.retire();
            if (controllerB2 != null) controllerB2.destroy();
            if (controllerB1 != null) controllerB1.destroy();
        }
    }

    @Test
    public void delayedAckFromRetiredPathCannotConfirmFixedOutboxTarget() throws Exception {
        final String localPeer = "android-stale-ack-local";
        final String remotePeer = "android-stale-ack-remote";
        final String messageId = "retired-path-ack-" + System.nanoTime();
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        ServiceDatagramEndpoint endpoint = null;
        DatagramSocket remote = null;
        try {
            TrackingService service = controller.get();
            endpoint = installServiceDatagramEndpoint(
                    service, "retired-path-ack-test", 8888, "retired-path");
            setTestDeviceId(service, localPeer);
            java.util.Map<String, java.net.InetSocketAddress> fixedRecipients =
                    Collections.singletonMap(remotePeer,
                            new java.net.InetSocketAddress("127.0.0.1", 8887));
            assertTrue(endpoint.store.enqueueWithRecipientSnapshot(messageId, localPeer,
                    "must remain pending after stale ACK", System.currentTimeMillis(), fixedRecipients));
            assertTrue(endpoint.store.markAttempt(messageId, remotePeer, "127.0.0.1:8887", ""));
            assertTrue(endpoint.store.recordSuccessfulSendEndpoint(
                    messageId, remotePeer, "127.0.0.1:8887"));

            remote = new DatagramSocket(8887, InetAddress.getByName("127.0.0.1"));
            JSONObject ack = LanP2pProtocol.create(
                    "chat.ack", remotePeer, "android", "android-main");
            ack.put("target_peer_id", localPeer);
            ack.put("message_id", messageId);
            ack.put("status", "stored");
            byte[] ackBytes = LanP2pProtocol.encode(ack, "your_private_secret_key");
            remote.send(new DatagramPacket(ackBytes, ackBytes.length,
                    InetAddress.getByName("127.0.0.1"), 8888));
            DatagramPacket delayedAck = receiveDatagram(endpoint.socket);

            // The UDP packet was already received, but its handler is delayed until after
            // the old Path Owner/Lease is retired. No ingress receipt may be minted now.
            endpoint.owner.revoke();
            endpoint.runtime.remove(endpoint.lease);
            endpoint.lifecycle.reconcileCompletePlan(Collections.emptyList());
            assertFalse("retired Path context must no longer authorize ACK persistence",
                    endpoint.context.isCurrent());
            endpoint.socket.close();
            Method captureReceipt = TrackingService.class.getDeclaredMethod(
                    "captureLanChatAckIngressReceipt", String.class, String.class,
                    InetAddress.class, int.class, LanChatDispatchContext.class,
                    String.class, int.class);
            captureReceipt.setAccessible(true);
            Object staleReceipt = captureReceipt.invoke(service, messageId, remotePeer,
                    InetAddress.getByName("127.0.0.1"), 8887, endpoint.context, "chat.ack", -1);
            assertNull("retired ingress must not mint an ACK persistence receipt", staleReceipt);

            service.handleSecondaryLanRealtimePacket(
                    endpoint.socket, delayedAck, android.os.SystemClock.elapsedRealtime(),
                    endpoint.context);
            Method processAck = TrackingService.class.getDeclaredMethod(
                    "processAuthenticatedLanChatAck", String.class, String.class,
                    InetAddress.class, int.class, LanChatStore.class,
                    LanChatDispatchContext.class, long.class, boolean.class,
                    LanChatAckIngressReceipt.class);
            processAck.setAccessible(true);
            processAck.invoke(service, messageId, remotePeer, InetAddress.getByName("127.0.0.1"),
                    8887, endpoint.store, endpoint.context,
                    android.os.SystemClock.elapsedRealtime(), false, null);

            Object ackExecutorValue = field(service, "lanChatAckExecutor");
            assertTrue("ACK worker must be a ThreadPoolExecutor",
                    ackExecutorValue instanceof java.util.concurrent.ThreadPoolExecutor);
            java.util.concurrent.ThreadPoolExecutor ackExecutor =
                    (java.util.concurrent.ThreadPoolExecutor) ackExecutorValue;
            long idleDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2L);
            while (System.nanoTime() < idleDeadline
                    && (ackExecutor.getActiveCount() != 0 || !ackExecutor.getQueue().isEmpty())) {
                Thread.sleep(10L);
            }
            assertEquals("stale ACK worker must finish before state is inspected",
                    0, ackExecutor.getActiveCount());
            assertTrue(ackExecutor.getQueue().isEmpty());

            List<LanChatStore.Target> targets = endpoint.store.loadTargets(messageId);
            assertEquals(1, targets.size());
            assertEquals(remotePeer, targets.get(0).peerId);
            assertEquals(LanChatDeliveryState.TARGET_ATTEMPT_RESERVED, targets.get(0).status);
        } finally {
            if (remote != null) remote.close();
            if (endpoint != null) endpoint.retire();
            controller.destroy();
        }
    }


    @Test
    public void pathRefreshListenerReadyAutomaticallyResumesProductionOutboxToRealAck()
            throws Exception {
        final String peerA = "android-path-resume-a";
        final String peerB = "android-path-resume-b";
        final String messageId = "path-resume-e2e-" + System.nanoTime();
        final String body = "path refresh resumes the original durable Outbox message";
        final String secret = "your_private_secret_key";
        final SiteLocalAddressInfo local = findSiteLocalAddressInfo();
        final Inet4Address localAddress = local.address;
        final int firstPrefix = Math.min(local.prefixLength, 24);
        final int currentPrefix = firstPrefix + 1;
        ServiceController<RealPrimaryListenerService> controllerA =
                Robolectric.buildService(RealPrimaryListenerService.class).create();
        ServiceController<TrackingService> controllerB =
                Robolectric.buildService(TrackingService.class).create();
        ServiceDatagramEndpoint endpointB = null;
        try {
            RealPrimaryListenerService serviceA = controllerA.get();
            TrackingService serviceB = controllerB.get();
            Thread startupA = (Thread) field(serviceA, "startupThread");
            if (startupA != null) {
                startupA.interrupt();
                startupA.join(1000L);
            }

            LanPathLifecycle lifecycleA =
                    (LanPathLifecycle) field(serviceA, "lanPathLifecycle");
            LanChatListenerRuntime runtimeA =
                    (LanChatListenerRuntime) field(serviceA, "lanChatListenerRuntime");
            Method refresh = TrackingService.class.getDeclaredMethod(
                    "refreshLanChatListenerPathPlan", String.class,
                    LanTransferPathSet.class, android.net.Network.class);
            refresh.setAccessible(true);

            setTestDeviceId(serviceA, peerA);
            LanChatStore storeA = (LanChatStore) field(serviceA, "lanChatStore");
            java.util.Map<String, java.net.InetSocketAddress> frozenRecipients =
                    Collections.singletonMap(peerB,
                            new java.net.InetSocketAddress(localAddress, 8889));
            assertTrue("message must be durably queued before Listener readiness",
                    storeA.enqueueWithRecipientSnapshot(messageId, peerA, body,
                            System.currentTimeMillis(), frozenRecipients));
            for (int attempt = 1; attempt <= LanChatStore.MAX_AUTOMATIC_RETRY_ATTEMPTS; attempt++) {
                assertTrue("precondition: exhaust original fixed target retry budget " + attempt,
                        storeA.markAttempt(messageId, peerB,
                                localAddress.getHostAddress() + ":" + (8889 + attempt), ""));
            }
            assertTrue("exhausted target must wait for a Listener-ready recovery event",
                    storeA.loadPending(10).isEmpty());

            LanNetworkPath firstPath = LanNetworkPath.localInterfaceCandidate(
                    local.interfaceName, localAddress, firstPrefix,
                    broadcastForPrefix(localAddress, firstPrefix));
            LanTransferPathSet firstPlan = LanTransferPathSet.select(
                    Collections.emptyList(), Collections.singletonList(firstPath),
                    Collections.emptySet());
            refresh.invoke(serviceA, "integrated E2E initial path", firstPlan, null);
            assertTrue("initial production primary listener socket must be created",
                    serviceA.firstSocketCreated.await(3, TimeUnit.SECONDS));
            awaitPrimaryLease(runtimeA, firstPath.snapshotFingerprint());
            long firstDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3L);
            while ((field(serviceA, "rescueSocketRef") == null
                    || !((DatagramSocket) field(serviceA, "rescueSocketRef")).isBound())
                    && System.nanoTime() < firstDeadline) Thread.sleep(10L);
            DatagramSocket firstSocket =
                    (DatagramSocket) field(serviceA, "rescueSocketRef");
            assertNotNull(firstSocket);
            assertTrue(firstSocket.isBound());

            // The same interface identity receives a new address snapshot. Production
            // reconciliation must retire the old receive-loop Lease/socket and publish
            // a replacement before the Outbox retry can use the current route.
            LanNetworkPath currentPath = LanNetworkPath.localInterfaceCandidate(
                    local.interfaceName, localAddress, currentPrefix,
                    broadcastForPrefix(localAddress, currentPrefix));
            LanTransferPathSet currentPlan = LanTransferPathSet.select(
                    Collections.emptyList(), Collections.singletonList(currentPath),
                    Collections.emptySet());
            refresh.invoke(serviceA, "integrated E2E path refresh", currentPlan, null);
            assertTrue("replacement production listener socket must be created",
                    serviceA.secondSocketCreated.await(3, TimeUnit.SECONDS));
            awaitPrimaryLease(runtimeA, currentPath.snapshotFingerprint());
            long replacementDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3L);
            DatagramSocket senderSocket = null;
            while (System.nanoTime() < replacementDeadline) {
                Object current = field(serviceA, "rescueSocketRef");
                if (current instanceof DatagramSocket
                        && current != firstSocket
                        && ((DatagramSocket) current).isBound()
                        && runtimeA.get(currentPath.snapshotFingerprint()) != null) {
                    senderSocket = (DatagramSocket) current;
                    break;
                }
                Thread.sleep(10L);
            }
            assertNotNull("new Listener Lease must publish the replacement bound socket",
                    senderSocket);
            assertTrue("old listener socket must be retired", firstSocket.isClosed());
            assertEquals("snapshot-only address refresh must retain logical Path Generation",
                    lifecycleA.versionFor(firstPath.identity()),
                    lifecycleA.versionFor(currentPath.identity()));
            LanChatListenerRuntime.Lease senderLease =
                    runtimeA.get(currentPath.snapshotFingerprint());
            assertNotNull(senderLease);
            LanChatDispatchContext senderContext = LanChatDispatchContext.capture(
                    runtimeA, senderSocket, currentPath.snapshotFingerprint(),
                    senderLease.generation);
            assertNotNull("replacement listener must have a current ingress context", senderContext);

            // The receiver binds a distinct UDP port on the same real site-local interface;
            // both endpoints remain independent kernel sockets with no packet fabrication.
            endpointB = installServiceDatagramEndpoint(
                    serviceB, local.interfaceName, localAddress, firstPrefix,
                    8889, "path-resume-peer-b");
            endpointB.socket.setSoTimeout(7000);
            LanChatPathRegistry registryA =
                    (LanChatPathRegistry) field(serviceA, "lanChatPathRegistry");
            long verifiedAt = android.os.SystemClock.elapsedRealtime();
            registryA.recordVerifiedPeer(peerB, currentPath.snapshotFingerprint(),
                    new java.net.InetSocketAddress(localAddress, 8889),
                    verifiedAt, verifiedAt + 60000L, senderSocket, senderLease.generation);
            Method hasUsablePath = TrackingService.class.getDeclaredMethod("hasUsableWifiLanPath");
            hasUsablePath.setAccessible(true);
            assertTrue("refreshed production path must be usable for LAN dispatch",
                    (Boolean) hasUsablePath.invoke(serviceA));
            assertNotNull("refreshed path must authorize an exact current Peer Route Binding",
                    registryA.getFreshPeerRouteBinding(peerB,
                            currentPath.snapshotFingerprint(),
                            android.os.SystemClock.elapsedRealtime()));

            // No direct retry call here: only the production Listener-ready callback may
            // reopen the exhausted target and schedule the production Outbox executor.
            DatagramPacket delivered = receiveDatagram(endpointB.socket);
            JSONObject message = LanP2pProtocol.decode(delivered.getData(),
                    delivered.getOffset(), delivered.getLength(), secret);
            assertEquals("chat.message", message.optString("type"));
            assertEquals(messageId, message.optString("message_id"));
            assertEquals(peerA, message.optString("sender_peer_id"));
            assertEquals(peerB, message.optString("target_peer_id"));
            assertEquals(body, message.optString("body"));

            // Robolectric services share application preferences: switch identity only
            // while B handles the inbound packet, then restore A before its ACK worker runs.
            setTestDeviceId(serviceB, peerB);
            serviceB.handleSecondaryLanRealtimePacket(
                    endpointB.socket, delivered, android.os.SystemClock.elapsedRealtime(),
                    endpointB.context);
            Object receiverIoValue = field(serviceB, "lanChatIoExecutor");
            assertTrue("receiver must use the production bounded chat IO executor",
                    receiverIoValue instanceof java.util.concurrent.ThreadPoolExecutor);
            java.util.concurrent.ThreadPoolExecutor receiverIo =
                    (java.util.concurrent.ThreadPoolExecutor) receiverIoValue;
            long receiverDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3L);
            while (System.nanoTime() < receiverDeadline
                    && (receiverIo.getActiveCount() != 0 || !receiverIo.getQueue().isEmpty())) {
                Thread.sleep(10L);
            }
            assertEquals("receiver must finish durable Inbox and synchronous ACK dispatch",
                    0, receiverIo.getActiveCount());
            assertTrue("receiver chat IO queue must be drained before restoring sender identity",
                    receiverIo.getQueue().isEmpty());
            String ackTxMarker = "P2P chat.ack TX message=" + messageId;
            long ackTxDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2L);
            while (!FileLogger.getMemoryLogs().contains(ackTxMarker)
                    && System.nanoTime() < ackTxDeadline) Thread.sleep(10L);
            assertTrue("receiver must log the successful production ACK send before identity restore",
                    FileLogger.getMemoryLogs().contains(ackTxMarker));
            assertEquals("receiver identity must remain B through production ACK construction",
                    peerB, getUniqueDeviceIdForTest(serviceB));
            assertTrue("real refreshed primary listener must receive the production ACK",
                    ((TracingDatagramSocket) senderSocket).ackIngressCaptured.await(
                            3L, TimeUnit.SECONDS));
            setTestDeviceId(serviceA, peerA);
            assertEquals("sender identity must be restored before ACK handler executes",
                    peerA, getUniqueDeviceIdForTest(serviceA));
            ((TracingDatagramSocket) senderSocket).allowAckIngress.countDown();
            // The receiver's production handler persists Inbox before sending stored ACK.
            // The sender's real replacement primary receive loop must ingest and persist it.
            long ackDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(4L);
            List<LanChatStore.Target> targets = Collections.emptyList();
            while (System.nanoTime() < ackDeadline) {
                targets = storeA.loadTargets(messageId);
                if (!targets.isEmpty() && "acked".equals(targets.get(0).status)) break;
                Thread.sleep(10L);
            }
            if (targets.isEmpty() || !"acked".equals(targets.get(0).status)) {
                Object ackValue = field(serviceA, "lanChatAckExecutor");
                StringBuilder diagnostic = new StringBuilder("sender ACK not committed");
                diagnostic.append(" targets=");
                for (LanChatStore.Target target : targets) {
                    diagnostic.append("{peer=").append(target.peerId)
                            .append(",status=").append(target.status)
                            .append(",attempts=").append(target.attemptCount)
                            .append(",endpoint=").append(target.endpointIp).append(':')
                            .append(target.endpointPort).append('}');
                }
                Thread senderListenerThread = (Thread) field(serviceA, "rescueListenerThread");
                diagnostic.append(" senderContextCurrent=").append(senderContext.isCurrent())
                        .append(" senderLeaseCurrent=").append(runtimeA.isCurrent(senderLease))
                        .append(" routeCurrent=").append(registryA.getFreshPeerRouteBinding(peerB,
                                currentPath.snapshotFingerprint(),
                                android.os.SystemClock.elapsedRealtime()) != null)
                        .append(" senderListenerAlive=")
                        .append(senderListenerThread != null && senderListenerThread.isAlive())
                        .append(" isListening=").append(booleanField(serviceA, "isListeningForRescue"))
                        .append(" senderDeviceId=").append(getUniqueDeviceIdForTest(serviceA))
                        .append(" firstSocketClosed=").append(firstSocket.isClosed())
                        .append(" senderSocket=").append(senderSocket.getLocalSocketAddress())
                        .append(" senderSocketClosed=").append(senderSocket.isClosed())
                        .append(" receiverSocket=").append(endpointB.socket.getLocalSocketAddress());
                if (senderSocket instanceof TracingDatagramSocket) {
                    TracingDatagramSocket traced = (TracingDatagramSocket) senderSocket;
                    diagnostic.append(" receiveTrace{count=").append(traced.receiveCount.get())
                            .append(",lastSource=").append(traced.lastSource).append(':')
                            .append(traced.lastSourcePort).append(",lastLength=")
                            .append(traced.lastLength).append('}');
                }
                if (ackValue instanceof java.util.concurrent.ThreadPoolExecutor) {
                    java.util.concurrent.ThreadPoolExecutor ackExecutor =
                            (java.util.concurrent.ThreadPoolExecutor) ackValue;
                    diagnostic.append(" ackExecutor{active=").append(ackExecutor.getActiveCount())
                            .append(",queued=").append(ackExecutor.getQueue().size())
                            .append(",completed=").append(ackExecutor.getCompletedTaskCount()).append('}');
                }
                android.database.Cursor receiverInbox = endpointB.store.getReadableDatabase().rawQuery(
                        "SELECT COUNT(*) FROM lan_inbox WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?",
                        new String[]{"android:" + peerB, peerA, messageId});
                try {
                    diagnostic.append(" receiverInboxRows=")
                            .append(receiverInbox.moveToFirst() ? receiverInbox.getInt(0) : -1);
                } finally {
                    receiverInbox.close();
                }
                String memoryLogs = FileLogger.getMemoryLogs();
                for (String logLine : memoryLogs.split("\\n")) {
                    if (logLine.contains(messageId)) diagnostic.append(" log{").append(logLine).append('}');
                }
                System.err.println("PATH_REFRESH_ACK_DIAGNOSTIC " + diagnostic);
                throw new AssertionError(diagnostic.toString());
            }

            // Preserve the single fixed target and inspect the durable receiver Inbox.
            targets = storeA.loadTargets(messageId);
            assertEquals("path recovery must not expand the frozen recipient set",
                    1, targets.size());
            assertEquals(peerB, targets.get(0).peerId);
            assertEquals("acked", targets.get(0).status);
            assertTrue("production retry executor must persist a real send attempt",
                    targets.get(0).attemptCount >= 1);
            android.database.Cursor inbox = endpointB.store.getReadableDatabase().rawQuery(
                    "SELECT COUNT(*),MAX(body) FROM lan_inbox "
                            + "WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?",
                    new String[]{"android:" + peerB, peerA, messageId});
            try {
                assertTrue(inbox.moveToFirst());
                assertEquals(1, inbox.getInt(0));
                assertEquals(body, inbox.getString(1));
            } finally {
                inbox.close();
            }
            assertTrue("the current listener ingress context must remain valid through ACK",
                    senderContext.isCurrent());
        } finally {
            if (endpointB != null) endpointB.retire();
            controllerA.destroy();
            controllerB.destroy();
        }
    }

package com.example.devicefinder;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import android.location.LocationListener;
import android.net.ConnectivityManager;
import org.robolectric.shadows.ShadowNetwork;
import android.net.NetworkCapabilities;
import android.net.LinkProperties;
import android.net.Network;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import java.util.concurrent.atomic.AtomicBoolean;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.SocketTimeoutException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TrackingServiceLifecycleTest {
    /** A controllable unbound UDP socket that exercises the real primary receive loop. */
    static final class TracingDatagramSocket extends DatagramSocket {
        final java.util.concurrent.atomic.AtomicInteger receiveCount =
                new java.util.concurrent.atomic.AtomicInteger();
        final CountDownLatch ackIngressCaptured = new CountDownLatch(1);
        final CountDownLatch allowAckIngress = new CountDownLatch(1);
        volatile String lastSource = "";
        volatile int lastSourcePort = -1;
        volatile int lastLength = -1;

        TracingDatagramSocket() throws java.net.SocketException {
            super((java.net.SocketAddress) null);
        }

        @Override public void receive(DatagramPacket packet) throws java.io.IOException {
            super.receive(packet);
            receiveCount.incrementAndGet();
            lastSource = packet.getAddress() == null ? "" : packet.getAddress().getHostAddress();
            lastSourcePort = packet.getPort();
            lastLength = packet.getLength();
            try {
                JSONObject envelope = LanP2pProtocol.decode(packet.getData(), packet.getOffset(),
                        packet.getLength(), "your_private_secret_key");
                if ("chat.ack".equals(envelope.optString("type"))) {
                    ackIngressCaptured.countDown();
                    // Robolectric Services share one application SharedPreferences file.
                    // Hold only the real ACK ingress until the test restores sender A's ID.
                    if (!allowAckIngress.await(5L, TimeUnit.SECONDS)) {
                        throw new java.net.SocketTimeoutException(
                                "test did not release authenticated ACK ingress");
                    }
                }
            } catch (java.net.SocketTimeoutException timeout) {
                throw timeout;
            } catch (Exception notAuthenticatedChatAck) {
                // Other authenticated packet types continue through the production loop.
            }
        }
    }

    /** Real socket seam: production listener bind/Lease/receive loop remain active. */
    public static class RealPrimaryListenerService extends TrackingService {
        final java.util.concurrent.CopyOnWriteArrayList<DatagramSocket> sockets =
                new java.util.concurrent.CopyOnWriteArrayList<>();
        final CountDownLatch firstSocketCreated = new CountDownLatch(1);
        final CountDownLatch secondSocketCreated = new CountDownLatch(1);

        @Override
        DatagramSocket createPrimaryListenerSocket() throws java.net.SocketException {
            DatagramSocket socket = new TracingDatagramSocket();
            sockets.add(socket);
            if (sockets.size() == 1) firstSocketCreated.countDown();
            if (sockets.size() == 2) secondSocketCreated.countDown();
            return socket;
        }
    }

    public static class DelayedPrimaryCleanupService extends TrackingService {
        final java.util.concurrent.CopyOnWriteArrayList<ControlledDatagramSocket> sockets =
                new java.util.concurrent.CopyOnWriteArrayList<>();
        final CountDownLatch firstSocketCreated = new CountDownLatch(1);
        final CountDownLatch secondSocketCreated = new CountDownLatch(1);
        final CountDownLatch oldFinallyEntered = new CountDownLatch(1);
        final CountDownLatch releaseOldFinally = new CountDownLatch(1);
        private final java.util.concurrent.atomic.AtomicBoolean delayFirstCleanup =
                new java.util.concurrent.atomic.AtomicBoolean(true);

        @Override
        DatagramSocket createPrimaryListenerSocket() throws java.net.SocketException {
            ControlledDatagramSocket socket = new ControlledDatagramSocket();
            sockets.add(socket);
            if (sockets.size() == 1) firstSocketCreated.countDown();
            if (sockets.size() == 2) secondSocketCreated.countDown();
            return socket;
        }

        @Override
        void onPrimaryListenerAfterCleanupBeforeRetry(LanChatListenerInstance instance) {
            if (delayFirstCleanup.compareAndSet(true, false)) {
                oldFinallyEntered.countDown();
                try { releaseOldFinally.await(10, TimeUnit.SECONDS); }
                catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                }
            }
        }
    }

    public static class ControlledPrimaryListenerService extends TrackingService {
        final java.util.concurrent.CopyOnWriteArrayList<ControlledDatagramSocket> sockets =
                new java.util.concurrent.CopyOnWriteArrayList<>();
        final CountDownLatch firstSocketCreated = new CountDownLatch(1);
        final CountDownLatch secondSocketCreated = new CountDownLatch(1);

        @Override
        DatagramSocket createPrimaryListenerSocket() throws java.net.SocketException {
            ControlledDatagramSocket socket = new ControlledDatagramSocket();
            sockets.add(socket);
            if (sockets.size() == 1) firstSocketCreated.countDown();
            if (sockets.size() == 2) secondSocketCreated.countDown();
            return socket;
        }
    }

    static class ControlledDatagramSocket extends DatagramSocket {
        private final CountDownLatch closed = new CountDownLatch(1);
        private volatile boolean bound;
        private volatile InetAddress localAddress;
        private volatile int localPort = -1;

        ControlledDatagramSocket() throws java.net.SocketException {
            super((java.net.SocketAddress) null);
        }
        @Override public void bind(java.net.SocketAddress address) throws java.net.SocketException {
            if (!(address instanceof java.net.InetSocketAddress))
                throw new java.net.SocketException("unexpected bind address");
            java.net.InetSocketAddress inet = (java.net.InetSocketAddress) address;
            localAddress = inet.getAddress();
            localPort = inet.getPort();
            bound = true;
        }
        @Override public boolean isBound() { return bound; }
        @Override public InetAddress getLocalAddress() {
            return localAddress == null ? InetAddress.getLoopbackAddress() : localAddress;
        }
        @Override public int getLocalPort() { return localPort; }
        @Override public void setReuseAddress(boolean value) {}
        @Override public void setBroadcast(boolean value) {}
        @Override public void setSoTimeout(int timeout) {}
        @Override public void receive(DatagramPacket packet) throws java.io.IOException {
            try { closed.await(); }
            catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new java.net.SocketException("controlled receive interrupted");
            }
            throw new java.net.SocketException("controlled socket closed");
        }
        @Override public void close() {
            super.close();
            closed.countDown();
        }
    }

    public static class FailOnceBindPrimaryListenerService extends TrackingService {
        final java.util.concurrent.CopyOnWriteArrayList<ControlledDatagramSocket> sockets =
                new java.util.concurrent.CopyOnWriteArrayList<>();
        final CountDownLatch firstSocketCreated = new CountDownLatch(1);
        final CountDownLatch secondSocketCreated = new CountDownLatch(1);
        final CountDownLatch firstCleanupComplete = new CountDownLatch(1);
        final CountDownLatch allowRetryScheduling = new CountDownLatch(1);

        @Override
        void onPrimaryListenerAfterCleanupBeforeRetry(LanChatListenerInstance instance) {
            if (firstCleanupComplete.getCount() != 0) {
                firstCleanupComplete.countDown();
                try { allowRetryScheduling.await(10, TimeUnit.SECONDS); }
                catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                }
            }
        }

        @Override
        DatagramSocket createPrimaryListenerSocket() throws java.net.SocketException {
            ControlledDatagramSocket socket = sockets.isEmpty()
                    ? new FailFirstBindDatagramSocket() : new ControlledDatagramSocket();
            sockets.add(socket);
            if (sockets.size() == 1) firstSocketCreated.countDown();
            if (sockets.size() == 2) secondSocketCreated.countDown();
            return socket;
        }
    }

    private static final class FailFirstBindDatagramSocket extends ControlledDatagramSocket {
        private boolean failed;
        FailFirstBindDatagramSocket() throws java.net.SocketException { super(); }
        @Override public void bind(java.net.SocketAddress address) throws java.net.SocketException {
            if (!failed) {
                failed = true;
                throw new java.net.BindException("deterministic first bind failure");
            }
            super.bind(address);
        }
    }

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
            while (release != null && release.getCount() > 0L) {
                try {
                    release.await();
                } catch (InterruptedException expectedDuringDestroy) {
                    if (interrupted != null) interrupted.countDown();
                }
            }
            super.handleSecondaryLanRealtimePacket(
                    socket, packet, packetReceivedAtElapsedMs, ingressContext);
        }
    }


    public static class BlockingPersistSecondaryListenerService extends TrackingService {
        static volatile CountDownLatch persistEntered;
        static volatile CountDownLatch allowPersist;
        static volatile CountDownLatch persistCompleted;
        static volatile boolean persisted;

        @Override
        boolean persistIncomingLanChat(String senderId, String messageId, String body,
                String displayName) {
            CountDownLatch entered = persistEntered;
            CountDownLatch release = allowPersist;
            CountDownLatch completed = persistCompleted;
            if (entered != null) entered.countDown();
            while (release != null && release.getCount() > 0L) {
                try {
                    release.await();
                } catch (InterruptedException unexpected) {
                    Thread.currentThread().interrupt();
                    if (completed != null) completed.countDown();
                    return false;
                }
            }
            boolean stored = super.persistIncomingLanChat(senderId, messageId, body, displayName);
            persisted = stored;
            if (completed != null) completed.countDown();
            return stored;
        }
    }

    public static class FailFirstPersistSecondaryListenerService extends TrackingService {
        static volatile java.util.concurrent.atomic.AtomicBoolean failFirst;
        static volatile CountDownLatch persistAttempted;

        @Override
        boolean persistIncomingLanChat(String senderId, String messageId, String body,
                String displayName) {
            java.util.concurrent.atomic.AtomicBoolean failure = failFirst;
            if (failure != null && failure.compareAndSet(true, false)) {
                CountDownLatch attempted = persistAttempted;
                if (attempted != null) attempted.countDown();
                return false;
            }
            return super.persistIncomingLanChat(senderId, messageId, body, displayName);
        }
    }

    public static class BlockingFragmentAdvanceService extends TrackingService {
        static volatile CountDownLatch continuationExecuteEntered;
        static volatile CountDownLatch allowContinuationExecute;
        static volatile CountDownLatch continuationRejected;

        @Override
        void executeLanChatFragmentAdvance(Runnable task) {
            CountDownLatch entered = continuationExecuteEntered;
            CountDownLatch release = allowContinuationExecute;
            CountDownLatch rejectedLatch = continuationRejected;
            if (entered != null) entered.countDown();
            if (release != null) {
                try {
                    release.await();
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException("test continuation barrier interrupted", interrupted);
                }
            }
            try {
                super.executeLanChatFragmentAdvance(task);
            } catch (java.util.concurrent.RejectedExecutionException rejected) {
                if (rejectedLatch != null) rejectedLatch.countDown();
                throw rejected;
            }
        }
    }

    private static int countOccurrences(String value, String needle) {
        if (value == null || needle == null || needle.isEmpty()) return 0;
        int count = 0;
        int offset = 0;
        while ((offset = value.indexOf(needle, offset)) >= 0) {
            count++;
            offset += needle.length();
        }
        return count;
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

    private static Object staticField(Class<?> type, String name) throws Exception {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(null);
    }

    private static Object trackingField(TrackingService service, String name) throws Exception {
        Field field = TrackingService.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(service);
    }

    private static void setStaticField(Class<?> type, String name, Object value) throws Exception {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        field.set(null, value);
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


    public static class StartupStageFaultInjectionService extends TrackingService {
        volatile String failAtStage;
        final CountDownLatch injectedFailure = new CountDownLatch(1);
        final java.util.concurrent.atomic.AtomicBoolean failOnlyOnce =
                new java.util.concurrent.atomic.AtomicBoolean(true);

        @Override
        void onStartupStageTransition(String stage) {
            if (stage != null && stage.equals(failAtStage)
                    && failOnlyOnce.compareAndSet(true, false)) {
                injectedFailure.countDown();
                throw new IllegalStateException("injected startup failure at " + stage);
            }
        }
    }

    @Test
    public void startupReadyBelongsToItsServiceInstanceAndIsClearedOnDestroy() throws Exception {
        TrackingService first = new TrackingService();
        TrackingService second = new TrackingService();
        Field readyField = declaredField(first, "startupReady");

        assertFalse("startup READY must be instance-scoped, not process-global",
                java.lang.reflect.Modifier.isStatic(readyField.getModifiers()));
        setField(first, "startupReady", true);
        assertTrue("first Service instance should retain its own READY state",
                booleanField(first, "startupReady"));
        assertFalse("a separate Service instance must not inherit another instance's READY state",
                booleanField(second, "startupReady"));

        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService active = controller.get();
        Thread startup = (Thread) field(active, "startupThread");
        if (startup != null) {
            startup.interrupt();
            startup.join(1000L);
        }
        setField(active, "startupReady", true);
        controller.destroy();
        assertFalse("destroyed Service must not remain READY",
                booleanField(active, "startupReady"));
    }

    @Test
    public void startupReadyRequiresSuccessfulForegroundPromotion() throws Exception {
        TrackingService service = new TrackingService();
        java.lang.reflect.Method requireForeground = TrackingService.class.getDeclaredMethod(
                "requireForegroundPromotionForStartupReady");
        requireForeground.setAccessible(true);

        setField(service, "isForegroundStarted", false);
        try {
            requireForeground.invoke(service);
            assertTrue("startup must stop before watchdog/READY when both foreground promotion attempts failed", false);
        } catch (java.lang.reflect.InvocationTargetException expected) {
            assertTrue(expected.getCause() instanceof IllegalStateException);
        }
        assertFalse("failed foreground promotion must leave Service not READY",
                booleanField(service, "startupReady"));

        setField(service, "isForegroundStarted", true);
        requireForeground.invoke(service);
        assertFalse("the prerequisite check itself must not publish READY",
                booleanField(service, "startupReady"));
    }

    @Test
    public void listenerSelfCheckDoesNotTrustTheRunningFlagAlone() throws Exception {
        TrackingService service = new TrackingService();
        setField(service, "isListeningForRescue", true);
        java.lang.reflect.Method healthy = TrackingService.class.getDeclaredMethod(
                "isPrimaryLanListenerHealthy");
        healthy.setAccessible(true);
        assertFalse("running flag without a live socket/thread/Lease is not healthy",
                (Boolean) healthy.invoke(service));

        java.lang.reflect.Method status = TrackingService.class.getDeclaredMethod(
                "getLanListenerSelfCheckStatus");
        status.setAccessible(true);
        assertEquals("no valid LAN Path must be reported as unavailable, not READY",
                "不可用（无有效 LAN Path）", status.invoke(service));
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
    public void snapshotOnlyRefreshRetiresTheActualPrimaryServiceLease() throws Exception {
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService service = controller.get();
        DatagramSocket socket = null;
        try {
            LanPathLifecycle lifecycle = (LanPathLifecycle) field(service, "lanPathLifecycle");
            LanDispatchGate gate = (LanDispatchGate) field(service, "lanDispatchGate");
            LanChatListenerRuntime runtime =
                    (LanChatListenerRuntime) field(service, "lanChatListenerRuntime");
            java.lang.reflect.Method refresh = TrackingService.class.getDeclaredMethod(
                    "refreshLanChatListenerPathPlan", String.class,
                    LanTransferPathSet.class, android.net.Network.class);
            refresh.setAccessible(true);

            LanNetworkPath initial = LanNetworkPath.localInterfaceCandidate("wlan0",
                    (Inet4Address) InetAddress.getByName("192.168.44.2"), 24,
                    (Inet4Address) InetAddress.getByName("192.168.44.255"));
            LanTransferPathSet initialSet = LanTransferPathSet.select(Collections.emptyList(),
                    Collections.singletonList(initial), Collections.emptySet());

            // Mark the listener as already running so this test exercises reconciliation,
            // not asynchronous startup/bind against Robolectric's synthetic interfaces.
            setField(service, "isListeningForRescue", true);
            refresh.invoke(service, "test initial plan", initialSet, null);
            LanPathVersion version = lifecycle.versionFor(initial.identity());
            assertNotNull(version);

            LanPathResourceOwner owner = new LanPathResourceOwner(version, lifecycle);
            long serviceGeneration =
                    ((java.util.concurrent.atomic.AtomicLong) field(service, "lanSocketGeneration")).get();
            LanChatListenerInstance instance = new LanChatListenerInstance(
                    initial.snapshotFingerprint(), version, serviceGeneration, owner);
            socket = new DatagramSocket(0, InetAddress.getByName("127.0.0.1"));
            assertTrue(instance.attachSocket(socket));
            assertTrue(runtime.installInstance(instance));
            LanChatListenerRuntime.Lease lease = runtime.register(
                    initial.snapshotFingerprint(), socket, version, owner);
            LanChatDispatchContext oldContext = LanChatDispatchContext.capture(
                    runtime, socket, initial.snapshotFingerprint(), lease.generation);
            assertNotNull(oldContext);
            setField(service, "activeLanChatListenerInstance", instance);
            setField(service, "rescueSocketRef", socket);
            setField(service, "rescueSocketPathFingerprint", initial.snapshotFingerprint());

            // Replaying the exact same complete snapshot must not restart the live resource.
            refresh.invoke(service, "test stable plan", initialSet, null);
            LanChatListenerRuntime.Lease stableLease = runtime.get(initial.snapshotFingerprint());
            assertNotNull("stable snapshot must preserve the published Lease", stableLease);
            // Stress the complete production reconciliation entry point, not just the filter.
            for (int i = 0; i < 1000; i++) {
                refresh.invoke(service, "stable pressure iteration " + i, initialSet, null);
            }
            assertSame("identical snapshots must not replace the Listener Lease",
                    stableLease, runtime.get(initial.snapshotFingerprint()));
            assertTrue("stable snapshot must preserve the active owner", owner.isActive());
            assertTrue("stable snapshot must preserve the bound socket", !socket.isClosed());
            assertTrue(oldContext.isCurrent());
            assertEquals(serviceGeneration,
                    ((java.util.concurrent.atomic.AtomicLong) field(service, "lanSocketGeneration")).get());

            LanNetworkPath changed = LanNetworkPath.localInterfaceCandidate("wlan0",
                    (Inet4Address) InetAddress.getByName("192.168.45.2"), 24,
                    (Inet4Address) InetAddress.getByName("192.168.45.255"));
            LanTransferPathSet changedSet = LanTransferPathSet.select(Collections.emptyList(),
                    Collections.singletonList(changed), Collections.emptySet());
            refresh.invoke(service, "test snapshot-only change", changedSet, null);

            assertEquals("Snapshot-only update must preserve Path Generation", version,
                    lifecycle.versionFor(changed.identity()));
            assertFalse("service coordinator must revoke the old Resource Owner", owner.isActive());
            assertTrue("service coordinator must close the retired primary Socket", socket.isClosed());
            assertFalse("captured old Dispatch Context must be rejected", oldContext.isCurrent());
            assertNull("old Lease must be removed from the production Runtime",
                    runtime.get(initial.snapshotFingerprint()));
            assertEquals(serviceGeneration + 1L,
                    ((java.util.concurrent.atomic.AtomicLong) field(service, "lanSocketGeneration")).get());
        } finally {
            if (socket != null && !socket.isClosed()) socket.close();
            controller.destroy();
        }
    }

    @Test
    public void delayedOldPrimaryFinallyCannotRevokeReplacementSnapshotLease() throws Exception {
        ServiceController<DelayedPrimaryCleanupService> controller =
                Robolectric.buildService(DelayedPrimaryCleanupService.class).create();
        DelayedPrimaryCleanupService service = controller.get();
        try {
            LanChatListenerRuntime runtime =
                    (LanChatListenerRuntime) field(service, "lanChatListenerRuntime");
            LanPathLifecycle lifecycle = (LanPathLifecycle) field(service, "lanPathLifecycle");
            Method refresh = TrackingService.class.getDeclaredMethod(
                    "refreshLanChatListenerPathPlan", String.class,
                    LanTransferPathSet.class, Network.class);
            refresh.setAccessible(true);
            LanNetworkPath initial = LanNetworkPath.localInterfaceCandidate("wlan0",
                    (Inet4Address) InetAddress.getByName("192.168.56.2"), 24,
                    (Inet4Address) InetAddress.getByName("192.168.56.255"));
            LanTransferPathSet initialSet = LanTransferPathSet.select(Collections.emptyList(),
                    Collections.singletonList(initial), Collections.emptySet());
            refresh.invoke(service, "initial primary before delayed cleanup", initialSet, null);
            assertTrue(service.firstSocketCreated.await(3, TimeUnit.SECONDS));
            ControlledDatagramSocket oldSocket = service.sockets.get(0);
            awaitPrimaryLease(runtime, initial.snapshotFingerprint());
            LanChatListenerRuntime.Lease oldLease = runtime.get(initial.snapshotFingerprint());
            assertNotNull(oldLease);

            LanNetworkPath replacement = LanNetworkPath.localInterfaceCandidate("wlan0",
                    (Inet4Address) InetAddress.getByName("192.168.57.2"), 24,
                    (Inet4Address) InetAddress.getByName("192.168.57.255"));
            LanTransferPathSet replacementSet = LanTransferPathSet.select(Collections.emptyList(),
                    Collections.singletonList(replacement), Collections.emptySet());
            refresh.invoke(service, "replacement snapshot while old finally is delayed",
                    replacementSet, null);
            assertTrue("old listener must enter its delayed finally",
                    service.oldFinallyEntered.await(3, TimeUnit.SECONDS));
            assertTrue("old socket should be closed before its delayed cleanup resumes",
                    oldSocket.isClosed());

            assertNull("old Lease must be retired before replacement publication",
                    runtime.get(initial.snapshotFingerprint()));
            assertFalse("old listener owner must be cleared before the handoff seam",
                    (Boolean) field(service, "isListeningForRescue"));

            // The old finally is paused after its own cleanup. Deliver the current path
            // event now that the previous listener owner is retired, then let the replacement
            // publish while the old finally tail is delayed.
            refresh.invoke(service, "replacement path event after old owner cleanup",
                    replacementSet, null);
            assertTrue("replacement listener must start while old finally tail is delayed",
                    service.secondSocketCreated.await(5, TimeUnit.SECONDS));
            ControlledDatagramSocket newSocket = service.sockets.get(1);
            awaitPrimaryLease(runtime, replacement.snapshotFingerprint());
            LanChatListenerRuntime.Lease newLease = runtime.get(replacement.snapshotFingerprint());
            assertNotNull(newLease);
            assertTrue("replacement must publish a distinct Lease", oldLease != newLease);
            assertTrue(newSocket.isBound());
            assertFalse(newSocket.isClosed());
            assertTrue(lifecycle.isCurrent(newLease.pathVersion));
            assertEquals(1, runtime.listenerCount());

            service.releaseOldFinally.countDown();
            Thread.sleep(100L);
            assertNull("old finally must not resurrect its retired Snapshot Lease",
                    runtime.get(initial.snapshotFingerprint()));
            assertSame("new Lease identity must survive delayed old finally tail", newLease,
                    runtime.get(replacement.snapshotFingerprint()));
            assertTrue("new socket must remain open after old finally tail", !newSocket.isClosed());
            assertTrue("new Lease must remain current", runtime.isCurrent(newLease));
            assertEquals("only the replacement Lease remains", 1, runtime.listenerCount());

            refresh.invoke(service, "stable duplicate replacement snapshot", replacementSet, null);
            Thread.sleep(150L);
            assertEquals("stable Snapshot must not churn sockets", 2, service.sockets.size());
            assertSame(newLease, runtime.get(replacement.snapshotFingerprint()));
        } finally {
            service.releaseOldFinally.countDown();
            controller.destroy();
        }
    }

    @Test
    public void validNetworkEventWakesPrimaryListenerAfterBindFailureWithoutPublishingFailedLease()
            throws Exception {
        ServiceController<FailOnceBindPrimaryListenerService> controller =
                Robolectric.buildService(FailOnceBindPrimaryListenerService.class).create();
        FailOnceBindPrimaryListenerService service = controller.get();
        try {
            LanChatListenerRuntime runtime =
                    (LanChatListenerRuntime) field(service, "lanChatListenerRuntime");
            LanPathLifecycle lifecycle =
                    (LanPathLifecycle) field(service, "lanPathLifecycle");
            Method refresh = TrackingService.class.getDeclaredMethod(
                    "refreshLanChatListenerPathPlan", String.class,
                    LanTransferPathSet.class, Network.class);
            refresh.setAccessible(true);
            LanNetworkPath path = LanNetworkPath.localInterfaceCandidate("wlan0",
                    (Inet4Address) InetAddress.getByName("192.168.54.2"), 24,
                    (Inet4Address) InetAddress.getByName("192.168.54.255"));
            LanTransferPathSet completeSet = LanTransferPathSet.select(Collections.emptyList(),
                    Collections.singletonList(path), Collections.emptySet());

            refresh.invoke(service, "initial path before forced bind failure", completeSet, null);
            assertTrue(service.firstSocketCreated.await(3, TimeUnit.SECONDS));
            assertTrue("bind failure must complete cleanup before retry scheduling",
                    service.firstCleanupComplete.await(5, TimeUnit.SECONDS));
            assertFalse("failed listener must leave the running state",
                    (Boolean) field(service, "isListeningForRescue"));
            assertNull("a socket whose Network/path bind failed must never publish a Lease",
                    runtime.get(path.snapshotFingerprint()));
            assertEquals("failed bind must not leave a Runtime Lease", 0, runtime.listenerCount());
            assertEquals("the first socket must have been closed after bind failure",
                    true, service.sockets.get(0).isClosed());

            // A subsequent valid Network/Path event with the same complete topology is a
            // recovery signal. It must not wait for the pending exponential retry timer.
            refresh.invoke(service, "valid path event after listener bind failure", completeSet, null);
            assertTrue("new path event must start a replacement primary socket promptly",
                    service.secondSocketCreated.await(5, TimeUnit.SECONDS));
            service.allowRetryScheduling.countDown();
            awaitPrimaryLease(runtime, path.snapshotFingerprint());
            assertTrue("replacement socket must be successfully bound",
                    service.sockets.get(1).isBound());
            assertEquals("only the replacement Listener Lease may be published",
                    1, runtime.listenerCount());
            assertNotNull(lifecycle.versionFor(path.identity()));
        } finally {
            controller.destroy();
        }
    }

    @Test
    public void snapshotOnlyRefreshRunsRealPrimaryListenerHandoff() throws Exception {
        ServiceController<ControlledPrimaryListenerService> controller =
                Robolectric.buildService(ControlledPrimaryListenerService.class).create();
        ControlledPrimaryListenerService service = controller.get();
        try {
            LanChatListenerRuntime runtime =
                    (LanChatListenerRuntime) field(service, "lanChatListenerRuntime");
            LanPathLifecycle lifecycle = (LanPathLifecycle) field(service, "lanPathLifecycle");
            java.lang.reflect.Method refresh = TrackingService.class.getDeclaredMethod(
                    "refreshLanChatListenerPathPlan", String.class,
                    LanTransferPathSet.class, android.net.Network.class);
            refresh.setAccessible(true);
            LanNetworkPath initial = LanNetworkPath.localInterfaceCandidate("wlan0",
                    (Inet4Address) InetAddress.getByName("192.168.44.2"), 24,
                    (Inet4Address) InetAddress.getByName("192.168.44.255"));
            LanTransferPathSet initialSet = LanTransferPathSet.select(Collections.emptyList(),
                    Collections.singletonList(initial), Collections.emptySet());
            refresh.invoke(service, "controlled initial listener", initialSet, null);

            assertTrue("production coordinator must create the initial listener socket",
                    service.firstSocketCreated.await(3, TimeUnit.SECONDS));
            ControlledDatagramSocket first = service.sockets.get(0);
            awaitPrimaryLease(runtime, initial.snapshotFingerprint());
            LanPathVersion originalVersion = lifecycle.versionFor(initial.identity());
            assertNotNull(originalVersion);
            assertTrue("first receive loop must own a bound socket", first.isBound());
            assertFalse(first.isClosed());

            LanNetworkPath changed = LanNetworkPath.localInterfaceCandidate("wlan0",
                    (Inet4Address) InetAddress.getByName("192.168.45.2"), 24,
                    (Inet4Address) InetAddress.getByName("192.168.45.255"));
            LanTransferPathSet changedSet = LanTransferPathSet.select(Collections.emptyList(),
                    Collections.singletonList(changed), Collections.emptySet());
            refresh.invoke(service, "controlled snapshot-only refresh", changedSet, null);

            assertTrue("old receive socket must close and unwind its receive loop", first.isClosed());
            assertTrue("old receive-loop finally must start a replacement listener",
                    service.secondSocketCreated.await(3, TimeUnit.SECONDS));
            ControlledDatagramSocket second = service.sockets.get(1);
            awaitPrimaryLease(runtime, changed.snapshotFingerprint());
            assertNull("old Snapshot Lease must be gone", runtime.get(initial.snapshotFingerprint()));
            assertTrue("replacement listener must publish a bound socket", second.isBound());
            assertFalse(second.isClosed());
            assertEquals("Snapshot-only refresh must retain logical Path Generation",
                    originalVersion, lifecycle.versionFor(changed.identity()));
            assertEquals("only one primary receive-loop Lease may remain", 1, runtime.listenerCount());
        } finally {
            controller.destroy();
        }
    }

    @Test
    public void incompletePathSnapshotRetainsListenerUntilCompleteReplacementArrives() throws Exception {
        ServiceController<ControlledPrimaryListenerService> controller =
                Robolectric.buildService(ControlledPrimaryListenerService.class).create();
        ControlledPrimaryListenerService service = controller.get();
        try {
            LanChatListenerRuntime runtime =
                    (LanChatListenerRuntime) field(service, "lanChatListenerRuntime");
            LanPathLifecycle lifecycle = (LanPathLifecycle) field(service, "lanPathLifecycle");
            Method refresh = TrackingService.class.getDeclaredMethod(
                    "refreshLanChatListenerPathPlan", String.class,
                    LanTransferPathSet.class, Network.class);
            refresh.setAccessible(true);

            LanNetworkPath initial = LanNetworkPath.localInterfaceCandidate("wlan0",
                    (Inet4Address) InetAddress.getByName("192.168.48.2"), 24,
                    (Inet4Address) InetAddress.getByName("192.168.48.255"));
            LanTransferPathSet initialSet = LanTransferPathSet.select(Collections.emptyList(),
                    Collections.singletonList(initial), Collections.emptySet());
            refresh.invoke(service, "complete initial Path Set", initialSet, null);
            assertTrue(service.firstSocketCreated.await(3, TimeUnit.SECONDS));
            ControlledDatagramSocket first = service.sockets.get(0);
            awaitPrimaryLease(runtime, initial.snapshotFingerprint());
            LanPathVersion originalVersion = lifecycle.versionFor(initial.identity());
            assertNotNull(originalVersion);

            // A null Path Set represents a failed/incomplete topology observation. It must
            // not be interpreted as an empty network or revoke the last complete Listener.
            refresh.invoke(service, "incomplete Path Set", (LanTransferPathSet) null, (Network) null);
            assertFalse("incomplete snapshot must retain the current primary socket", first.isClosed());
            assertNotNull("incomplete snapshot must retain the current primary Lease",
                    runtime.get(initial.snapshotFingerprint()));
            assertEquals("incomplete snapshot must not rotate Path Generation", originalVersion,
                    lifecycle.versionFor(initial.identity()));
            assertEquals("incomplete snapshot must not create another listener",
                    1, service.sockets.size());

            LanNetworkPath replacement = LanNetworkPath.localInterfaceCandidate("wlan0",
                    (Inet4Address) InetAddress.getByName("192.168.49.2"), 24,
                    (Inet4Address) InetAddress.getByName("192.168.49.255"));
            LanTransferPathSet completeReplacement = LanTransferPathSet.select(
                    Collections.emptyList(), Collections.singletonList(replacement),
                    Collections.emptySet());
            refresh.invoke(service, "complete replacement Path Set", completeReplacement, null);

            assertTrue("complete replacement must retire the old receive socket", first.isClosed());
            assertTrue("complete replacement must start the next receive loop",
                    service.secondSocketCreated.await(3, TimeUnit.SECONDS));
            ControlledDatagramSocket second = service.sockets.get(1);
            awaitPrimaryLease(runtime, replacement.snapshotFingerprint());
            assertNull("old Snapshot Lease must be removed after complete replacement",
                    runtime.get(initial.snapshotFingerprint()));
            assertNotNull("new Snapshot Lease must be published",
                    runtime.get(replacement.snapshotFingerprint()));
            assertEquals("Snapshot-only replacement must preserve Path Generation",
                    originalVersion, lifecycle.versionFor(replacement.identity()));
            assertEquals("only the current Listener Lease may remain", 1, runtime.listenerCount());
            assertFalse(second.isClosed());
        } finally {
            controller.destroy();
        }
    }

    private static void awaitPrimaryLease(LanChatListenerRuntime runtime, String fingerprint)
            throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
        while (System.nanoTime() < deadline) {
            LanChatListenerRuntime.Lease lease = runtime.get(fingerprint);
            if (lease != null && lease.pathFingerprint.equals(fingerprint)) return;
            Thread.sleep(10L);
        }
        throw new AssertionError("primary Listener Lease was not published for " + fingerprint);
    }

    @Test
    public void listenerReadyRecoveryReopensOnlyOriginalFixedOutboxRecipients() throws Exception {
        ServiceController<ControlledPrimaryListenerService> controller =
                Robolectric.buildService(ControlledPrimaryListenerService.class).create();
        ControlledPrimaryListenerService service = controller.get();
        try {
            LanChatStore store = (LanChatStore) field(service, "lanChatStore");
            LanChatListenerRuntime runtime =
                    (LanChatListenerRuntime) field(service, "lanChatListenerRuntime");
            LanPathLifecycle lifecycle = (LanPathLifecycle) field(service, "lanPathLifecycle");
            String messageId = "listener-recovery-" + System.nanoTime();
            java.util.Map<String, java.net.InetSocketAddress> frozenRoutes =
                    Collections.singletonMap("android-fixed-recipient",
                            new java.net.InetSocketAddress("192.0.2.77", 8888));
            assertTrue("test Outbox message must persist its original recipient snapshot",
                    store.enqueueWithRecipientSnapshot(messageId, "desktop-peer",
                            "listener recovery body", System.currentTimeMillis(), frozenRoutes));
            for (int attempt = 1; attempt <= LanChatStore.MAX_AUTOMATIC_RETRY_ATTEMPTS; attempt++) {
                assertTrue("precondition: exhaust fixed target retry budget " + attempt,
                        store.markAttempt(messageId, "android-fixed-recipient",
                                "192.0.2." + (80 + attempt) + ":8888", ""));
            }
            assertTrue("precondition: exhausted fixed-target row is paused",
                    store.loadPending(10).isEmpty());
            assertEquals(LanChatStore.MAX_AUTOMATIC_RETRY_ATTEMPTS,
                    store.loadTargets(messageId).get(0).attemptCount);

            java.lang.reflect.Method refresh = TrackingService.class.getDeclaredMethod(
                    "refreshLanChatListenerPathPlan", String.class,
                    LanTransferPathSet.class, android.net.Network.class);
            refresh.setAccessible(true);
            LanNetworkPath initial = LanNetworkPath.localInterfaceCandidate("wlan0",
                    (Inet4Address) InetAddress.getByName("192.168.46.2"), 24,
                    (Inet4Address) InetAddress.getByName("192.168.46.255"));
            LanTransferPathSet initialSet = LanTransferPathSet.select(Collections.emptyList(),
                    Collections.singletonList(initial), Collections.emptySet());
            refresh.invoke(service, "outbox recovery initial path", initialSet, null);
            assertTrue(service.firstSocketCreated.await(3, TimeUnit.SECONDS));
            awaitPrimaryLease(runtime, initial.snapshotFingerprint());

            LanNetworkPath changed = LanNetworkPath.localInterfaceCandidate("wlan0",
                    (Inet4Address) InetAddress.getByName("192.168.47.2"), 24,
                    (Inet4Address) InetAddress.getByName("192.168.47.255"));
            LanTransferPathSet changedSet = LanTransferPathSet.select(Collections.emptyList(),
                    Collections.singletonList(changed), Collections.emptySet());
            refresh.invoke(service, "outbox recovery after path snapshot change", changedSet, null);
            assertTrue("replacement receive loop must start",
                    service.secondSocketCreated.await(3, TimeUnit.SECONDS));
            awaitPrimaryLease(runtime, changed.snapshotFingerprint());
            assertEquals("snapshot-only path change must not rotate Path Generation",
                    lifecycle.versionFor(initial.identity()),
                    lifecycle.versionFor(changed.identity()));

            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(6);
            boolean recovered = false;
            while (System.nanoTime() < deadline) {
                for (LanChatStore.PendingMessage pending : store.loadPending(10)) {
                    if (messageId.equals(pending.messageId)) {
                        recovered = true;
                        break;
                    }
                }
                if (recovered) break;
                Thread.sleep(20L);
            }
            assertTrue("listener-ready recovery event must reopen the durable Outbox row",
                    recovered);
            List<LanChatStore.Target> targets = store.loadTargets(messageId);
            assertEquals("recovery must not add late recipients", 1, targets.size());
            assertEquals("android-fixed-recipient", targets.get(0).peerId);
            assertTrue("original target must remain unacked and eligible for another route attempt",
                    !"acked".equals(targets.get(0).status)
                            && targets.get(0).attemptCount
                                    < LanChatStore.MAX_AUTOMATIC_RETRY_ATTEMPTS);
        } finally {
            controller.destroy();
        }
    }

    @Test
    public void destroyWaitsForInFlightPathPublicationAndRejectsLatePathWork() throws Exception {
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService service = controller.get();
        LanDispatchGate gate = (LanDispatchGate) field(service, "lanDispatchGate");
        LanPathLifecycle lifecycle = (LanPathLifecycle) field(service, "lanPathLifecycle");
        java.util.concurrent.locks.ReentrantReadWriteLock serviceLock =
                (java.util.concurrent.locks.ReentrantReadWriteLock) field(gate, "serviceLock");

        LanNetworkPath path = LanNetworkPath.localInterfaceCandidate(
                "test-destroy-path-gate",
                (Inet4Address) InetAddress.getByName("192.168.45.2"),
                24,
                (Inet4Address) InetAddress.getByName("192.168.45.255"));
        List<LanNetworkPath> plan = new ArrayList<>();
        LanPathLifecycle.Snapshot current = lifecycle.currentSnapshot();
        if (current != null) plan.addAll(current.paths());
        plan.add(path);
        lifecycle.reconcileCompletePlan(plan);
        LanPathVersion version = lifecycle.versionFor(path.identity());
        LanPathResourceOwner owner = new LanPathResourceOwner(version, lifecycle);

        CountDownLatch publicationEntered = new CountDownLatch(1);
        CountDownLatch releasePublication = new CountDownLatch(1);
        AtomicBoolean destroyWriterObservedQueued = new AtomicBoolean(false);
        AtomicBoolean lateMutationRan = new AtomicBoolean(false);
        AtomicBoolean dispatchRan = new AtomicBoolean(false);
        Thread destroyThread = Thread.currentThread();

        Thread publisher = new Thread(() -> gate.withPathWrite(path.identity(), () -> {
            publicationEntered.countDown();
            try {
                if (!releasePublication.await(5L, TimeUnit.SECONDS)) {
                    throw new AssertionError("path publication release timed out");
                }
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new AssertionError("path publication interrupted", interrupted);
            }
        }), "test-path-publication-before-destroy");
        publisher.start();
        assertTrue("path publication must enter the real Service Dispatch Gate",
                publicationEntered.await(2L, TimeUnit.SECONDS));

        // Observe the actual Service write-lock queue instead of guessing with a delay.
        Thread releaser = new Thread(() -> {
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2L);
            while (!serviceLock.hasQueuedThread(destroyThread)
                    && System.nanoTime() < deadline) {
                Thread.yield();
            }
            if (!serviceLock.hasQueuedThread(destroyThread)) {
                throw new AssertionError("Service destroy never queued behind Path publication");
            }
            destroyWriterObservedQueued.set(true);
            releasePublication.countDown();
        }, "test-release-path-publication-after-destroy-queues");
        releaser.start();

        // Robolectric requires ServiceController.destroy() to run on the test/main thread.
        controller.destroy();

        publisher.join(2000L);
        releaser.join(2000L);
        assertFalse("path publisher must terminate", publisher.isAlive());
        assertFalse("path releaser must terminate", releaser.isAlive());
        assertTrue("Service teardown must queue behind the in-flight Path publication",
                destroyWriterObservedQueued.get());
        assertTrue("Service teardown must publish destroyed state",
                booleanField(service, "serviceDestroyed"));

        assertTrue("Service teardown must close the Dispatch Gate", gate.isServiceClosed());
        gate.withPathWrite(path.identity(), () -> lateMutationRan.set(true));
        assertFalse("late Dispatch must be rejected after Service teardown",
                gate.dispatch(version, owner, lifecycle, () -> dispatchRan.set(true)));
        assertFalse("rejected Path mutation must not run", lateMutationRan.get());
        assertFalse("rejected Dispatch must not run", dispatchRan.get());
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
    public void destroyRejectsLateAuthenticatedPacketFromInFlightSecondaryReceiveLoop() throws Exception {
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

            Method getPeerId = TrackingService.class.getDeclaredMethod("getUniqueDeviceId");
            getPeerId.setAccessible(true);
            String localPeerId = (String) getPeerId.invoke(service);
            java.lang.reflect.Field secretField = TrackingService.class.getDeclaredField("RESCUE_SECRET");
            secretField.setAccessible(true);
            String secret = (String) secretField.get(null);
            JSONObject envelope = LanP2pProtocol.create(
                    "chat.message", "late-lifecycle-peer", "android", "android-main");
            envelope.put("target_peer_id", localPeerId);
            envelope.put("message_id", "late-destroy-" + System.nanoTime());
            envelope.put("body", "must-not-be-accepted-after-destroy");
            envelope.put("display_name", "Late Lifecycle Test");
            envelope.put("created_at_ms", System.currentTimeMillis());
            byte[] payload = LanP2pProtocol.encode(envelope, secret);

            sender = new DatagramSocket();
            sender.setSoTimeout(350);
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

            java.util.concurrent.ExecutorService ioExecutor =
                    (java.util.concurrent.ExecutorService) field(service, "lanChatIoExecutor");
            assertTrue("Destroy must shut down the LAN IO executor before the held packet resumes",
                    ioExecutor.isShutdown());
            java.util.concurrent.ConcurrentHashMap<?, ?> pendingReceives =
                    (java.util.concurrent.ConcurrentHashMap<?, ?>)
                            field(service, "pendingLanChatV2Receives");
            assertTrue("late authenticated packet must remove its receive reservation after rejection",
                    pendingReceives.isEmpty());
            try {
                DatagramPacket ack = new DatagramPacket(new byte[LanP2pProtocol.MAX_DATAGRAM_BYTES],
                        LanP2pProtocol.MAX_DATAGRAM_BYTES);
                sender.receive(ack);
                assertTrue("late authenticated packet must not receive a stored ACK after executor shutdown",
                        false);
            } catch (SocketTimeoutException expectedNoAckAfterDestroy) {
                // The authenticated packet reached the real handler only after its executor was shut down.
            }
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
    public void destroyDrainsAcceptedAuthenticatedMessageBeforeClosingStoreAndSuppressesAck()
            throws Exception {
        CountDownLatch persistEntered = new CountDownLatch(1);
        CountDownLatch allowPersist = new CountDownLatch(1);
        CountDownLatch persistCompleted = new CountDownLatch(1);
        BlockingPersistSecondaryListenerService.persistEntered = persistEntered;
        BlockingPersistSecondaryListenerService.allowPersist = allowPersist;
        BlockingPersistSecondaryListenerService.persistCompleted = persistCompleted;
        BlockingPersistSecondaryListenerService.persisted = false;

        ServiceController<BlockingPersistSecondaryListenerService> controller =
                Robolectric.buildService(BlockingPersistSecondaryListenerService.class).create();
        DatagramSocket sender = null;
        boolean destroyed = false;
        try {
            BlockingPersistSecondaryListenerService service = controller.get();
            Thread startup = (Thread) field(service, "startupThread");
            if (startup != null) {
                startup.interrupt();
                startup.join(1000L);
            }

            LanPathLifecycle lifecycle = (LanPathLifecycle) field(service, "lanPathLifecycle");
            LanChatListenerRuntime runtime =
                    (LanChatListenerRuntime) field(service, "lanChatListenerRuntime");
            LanNetworkPath secondaryPath = LanNetworkPath.localInterfaceCandidate(
                    "test-authenticated-destroy", (Inet4Address) InetAddress.getByName("127.0.0.1"),
                    8, null);
            List<LanNetworkPath> completePlan = new ArrayList<>();
            LanPathLifecycle.Snapshot current = lifecycle.currentSnapshot();
            if (current != null) completePlan.addAll(current.paths());
            completePlan.add(secondaryPath);
            lifecycle.reconcileCompletePlan(completePlan);
            LanPathVersion version = lifecycle.versionFor(secondaryPath.identity());
            assertNotNull("authenticated test path must have a current generation", version);

            Constructor<LanChatListenerPathPlan> planConstructor =
                    LanChatListenerPathPlan.class.getDeclaredConstructor(
                            LanNetworkPath.class, List.class);
            planConstructor.setAccessible(true);
            setField(service, "lanChatListenerPathPlan", planConstructor.newInstance(
                    secondaryPath, Collections.singletonList(secondaryPath)));

            Method startListener = TrackingService.class.getDeclaredMethod(
                    "startSecondaryLanChatListener", LanNetworkPath.class, LanPathVersion.class);
            startListener.setAccessible(true);
            startListener.invoke(service, secondaryPath, version);

            String fingerprint = secondaryPath.diagnosticFingerprint();
            LanChatListenerInstance instance = null;
            long listenerDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3L);
            while (System.nanoTime() < listenerDeadline) {
                instance = runtime.getInstance(fingerprint);
                if (instance != null && instance.socket() != null
                        && runtime.get(fingerprint) != null) break;
                Thread.sleep(10L);
            }
            assertNotNull("production secondary listener must be installed", instance);
            assertNotNull("production secondary listener socket must be published", instance.socket());
            assertNotNull("production secondary listener Lease must be published",
                    runtime.get(fingerprint));

            LanChatStore storeBeforeDestroy = (LanChatStore) field(service, "lanChatStore");
            java.util.concurrent.ExecutorService ioExecutor =
                    (java.util.concurrent.ExecutorService) field(service, "lanChatIoExecutor");
            assertNotNull("LAN Store must be initialized", storeBeforeDestroy);
            assertNotNull("LAN IO executor must be initialized", ioExecutor);

            Method getPeerId = TrackingService.class.getDeclaredMethod("getUniqueDeviceId");
            getPeerId.setAccessible(true);
            String localPeerId = (String) getPeerId.invoke(service);
            java.lang.reflect.Field secretField = TrackingService.class.getDeclaredField("RESCUE_SECRET");
            secretField.setAccessible(true);
            String secret = (String) secretField.get(null);

            JSONObject envelope = LanP2pProtocol.create(
                    "chat.message", "lifecycle-authenticated-peer", "android", "android-main");
            envelope.put("target_peer_id", localPeerId);
            envelope.put("message_id", "destroy-drain-" + System.nanoTime());
            envelope.put("body", "accepted-before-service-destroy");
            envelope.put("display_name", "Lifecycle Test");
            envelope.put("created_at_ms", System.currentTimeMillis());
            byte[] payload = LanP2pProtocol.encode(envelope, secret);

            sender = new DatagramSocket(8887, InetAddress.getByName("127.0.0.1"));
            sender.setSoTimeout(350);
            sender.send(new DatagramPacket(payload, payload.length,
                    InetAddress.getByName("127.0.0.1"), 8888));

            assertTrue("valid authenticated chat.message must enter the accepted IO task",
                    persistEntered.await(2L, TimeUnit.SECONDS));

            // The message task is now running inside the production IO executor and is
            // deliberately held immediately before its SQLite inbox commit.
            controller.destroy();
            destroyed = true;
            assertTrue("Service Destroy must publish the closed epoch",
                    booleanField(service, "serviceDestroyed"));
            assertSame("Store reference must remain available while accepted IO is draining",
                    storeBeforeDestroy, field(service, "lanChatStore"));
            assertTrue("the accepted IO task must still be running during teardown",
                    !ioExecutor.isTerminated());

            allowPersist.countDown();
            assertTrue("accepted message persistence must finish after Destroy",
                    persistCompleted.await(3L, TimeUnit.SECONDS));
            assertTrue("accepted message must commit successfully before Store close",
                    BlockingPersistSecondaryListenerService.persisted);

            long closeDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5L);
            while (System.nanoTime() < closeDeadline && field(service, "lanChatStore") != null) {
                Thread.sleep(10L);
            }
            assertNull("Store reference is cleared only after all communication executors drain",
                    field(service, "lanChatStore"));
            assertTrue("IO executor must be terminated before Store reference is cleared",
                    ioExecutor.isTerminated());

            try {
                DatagramPacket ack = new DatagramPacket(new byte[LanP2pProtocol.MAX_DATAGRAM_BYTES],
                        LanP2pProtocol.MAX_DATAGRAM_BYTES);
                sender.receive(ack);
                assertTrue("chat.ack must not be sent after the Service Epoch and ingress Lease close",
                        false);
            } catch (SocketTimeoutException expectedNoAckAfterDestroy) {
                // Durable storage completed, but the revoked ingress context cannot ACK.
            }
        } finally {
            allowPersist.countDown();
            if (sender != null) sender.close();
            if (!destroyed) controller.destroy();
            BlockingPersistSecondaryListenerService.persistEntered = null;
            BlockingPersistSecondaryListenerService.allowPersist = null;
            BlockingPersistSecondaryListenerService.persistCompleted = null;
        }
    }

    @Test
    public void destroyDrainsAcceptedAuthenticatedFragmentBeforeClosingStoreAndSuppressesFinalAck()
            throws Exception {
        CountDownLatch persistEntered = new CountDownLatch(1);
        CountDownLatch allowPersist = new CountDownLatch(1);
        CountDownLatch persistCompleted = new CountDownLatch(1);
        BlockingPersistSecondaryListenerService.persistEntered = persistEntered;
        BlockingPersistSecondaryListenerService.allowPersist = allowPersist;
        BlockingPersistSecondaryListenerService.persistCompleted = persistCompleted;
        BlockingPersistSecondaryListenerService.persisted = false;

        ServiceController<BlockingPersistSecondaryListenerService> controller =
                Robolectric.buildService(BlockingPersistSecondaryListenerService.class).create();
        DatagramSocket sender = null;
        boolean destroyed = false;
        try {
            BlockingPersistSecondaryListenerService service = controller.get();
            Thread startup = (Thread) field(service, "startupThread");
            if (startup != null) {
                startup.interrupt();
                startup.join(1000L);
            }

            LanPathLifecycle lifecycle = (LanPathLifecycle) field(service, "lanPathLifecycle");
            LanChatListenerRuntime runtime = (LanChatListenerRuntime) field(service, "lanChatListenerRuntime");
            LanNetworkPath secondaryPath = LanNetworkPath.localInterfaceCandidate(
                    "test-fragment-authenticated-destroy",
                    (Inet4Address) InetAddress.getByName("127.0.0.1"), 8, null);
            List<LanNetworkPath> completePlan = new ArrayList<>();
            LanPathLifecycle.Snapshot current = lifecycle.currentSnapshot();
            if (current != null) completePlan.addAll(current.paths());
            completePlan.add(secondaryPath);
            lifecycle.reconcileCompletePlan(completePlan);
            LanPathVersion version = lifecycle.versionFor(secondaryPath.identity());
            assertNotNull("fragment test path must have a current generation", version);

            Constructor<LanChatListenerPathPlan> planConstructor =
                    LanChatListenerPathPlan.class.getDeclaredConstructor(LanNetworkPath.class, List.class);
            planConstructor.setAccessible(true);
            setField(service, "lanChatListenerPathPlan",
                    planConstructor.newInstance(secondaryPath, Collections.singletonList(secondaryPath)));
            Method startListener = TrackingService.class.getDeclaredMethod(
                    "startSecondaryLanChatListener", LanNetworkPath.class, LanPathVersion.class);
            startListener.setAccessible(true);
            startListener.invoke(service, secondaryPath, version);

            String fingerprint = secondaryPath.diagnosticFingerprint();
            LanChatListenerInstance instance = null;
            long listenerDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3L);
            while (System.nanoTime() < listenerDeadline) {
                instance = runtime.getInstance(fingerprint);
                if (instance != null && instance.socket() != null
                        && runtime.get(fingerprint) != null) break;
                Thread.sleep(10L);
            }
            assertNotNull("production secondary fragment listener must be installed", instance);
            assertNotNull("production secondary fragment listener socket must be published", instance.socket());
            assertNotNull("production secondary fragment listener Lease must be published",
                    runtime.get(fingerprint));

            LanChatStore storeBeforeDestroy = (LanChatStore) field(service, "lanChatStore");
            java.util.concurrent.ExecutorService ioExecutor =
                    (java.util.concurrent.ExecutorService) field(service, "lanChatIoExecutor");
            assertNotNull("LAN Store must be initialized", storeBeforeDestroy);
            assertNotNull("LAN IO executor must be initialized", ioExecutor);

            Method getPeerId = TrackingService.class.getDeclaredMethod("getUniqueDeviceId");
            getPeerId.setAccessible(true);
            String localPeerId = (String) getPeerId.invoke(service);
            Field secretField = TrackingService.class.getDeclaredField("RESCUE_SECRET");
            secretField.setAccessible(true);
            String secret = (String) secretField.get(null);
            String senderId = "fragment-lifecycle-peer";
            String messageId = "fragment-destroy-" + System.nanoTime();
            long createdAtMs = System.currentTimeMillis();
            String body = new String(new char[601]).replace('\0', 'f');
            List<LanP2pFragments.Fragment> fragments = LanP2pFragments.split(body);
            assertTrue("test body must exercise multi-fragment receive", fragments.size() > 1);

            sender = new DatagramSocket(8887, InetAddress.getByName("127.0.0.1"));
            sender.setSoTimeout(2000);
            for (int i = 0; i < fragments.size() - 1; i++) {
                LanP2pFragments.Fragment fragment = fragments.get(i);
                JSONObject envelope = LanP2pProtocol.create(
                        "chat.fragment", senderId, "android", "android-main");
                envelope.put("target_peer_id", localPeerId);
                envelope.put("message_id", messageId);
                envelope.put("fragment_index", fragment.index);
                envelope.put("fragment_count", fragment.count);
                envelope.put("total_bytes", fragment.totalBytes);
                envelope.put("sha256", fragment.sha256);
                envelope.put("created_at_ms", createdAtMs);
                envelope.put("fragment_data", fragment.base64Data);
                envelope.put("display_name", "Fragment Lifecycle Test");
                byte[] payload = LanP2pProtocol.encode(envelope, secret);
                sender.send(new DatagramPacket(payload, payload.length,
                        InetAddress.getByName("127.0.0.1"), 8888));

                DatagramPacket fragmentAck = new DatagramPacket(
                        new byte[LanP2pProtocol.MAX_DATAGRAM_BYTES],
                        LanP2pProtocol.MAX_DATAGRAM_BYTES);
                sender.receive(fragmentAck);
                JSONObject ack = new JSONObject(new String(fragmentAck.getData(),
                        fragmentAck.getOffset(), fragmentAck.getLength(), StandardCharsets.UTF_8));
                assertTrue("each durably cached fragment must receive only its fragment ACK",
                        "chat.fragment.ack".equals(ack.optString("type", "")));
                assertTrue("fragment ACK must identify the acknowledged index",
                        ack.optInt("fragment_index", -1) == fragment.index);
            }

            LanP2pFragments.Fragment finalFragment = fragments.get(fragments.size() - 1);
            JSONObject finalEnvelope = LanP2pProtocol.create(
                    "chat.fragment", senderId, "android", "android-main");
            finalEnvelope.put("target_peer_id", localPeerId);
            finalEnvelope.put("message_id", messageId);
            finalEnvelope.put("fragment_index", finalFragment.index);
            finalEnvelope.put("fragment_count", finalFragment.count);
            finalEnvelope.put("total_bytes", finalFragment.totalBytes);
            finalEnvelope.put("sha256", finalFragment.sha256);
            finalEnvelope.put("created_at_ms", createdAtMs);
            finalEnvelope.put("fragment_data", finalFragment.base64Data);
            finalEnvelope.put("display_name", "Fragment Lifecycle Test");
            byte[] finalPayload = LanP2pProtocol.encode(finalEnvelope, secret);
            sender.send(new DatagramPacket(finalPayload, finalPayload.length,
                    InetAddress.getByName("127.0.0.1"), 8888));

            DatagramPacket finalFragmentAck = new DatagramPacket(
                    new byte[LanP2pProtocol.MAX_DATAGRAM_BYTES],
                    LanP2pProtocol.MAX_DATAGRAM_BYTES);
            sender.receive(finalFragmentAck);
            JSONObject fragmentAckEnvelope = new JSONObject(new String(finalFragmentAck.getData(),
                    finalFragmentAck.getOffset(), finalFragmentAck.getLength(), StandardCharsets.UTF_8));
            assertTrue("final fragment cache admission must be ACKed before inbox assembly completes",
                    "chat.fragment.ack".equals(fragmentAckEnvelope.optString("type", "")));
            assertTrue("final fragment ACK must identify the final fragment",
                    fragmentAckEnvelope.optInt("fragment_index", -1) == finalFragment.index);

            assertTrue("complete authenticated fragment set must enter the accepted Inbox commit",
                    persistEntered.await(2L, TimeUnit.SECONDS));

            // The accepted fragment task is held inside the production IO executor,
            // after fragment ACK but before the durable whole-message Inbox commit.
            controller.destroy();
            destroyed = true;
            assertTrue("Destroy must publish the closed Service Epoch",
                    booleanField(service, "serviceDestroyed"));
            assertSame("Store must remain available while accepted fragment IO drains",
                    storeBeforeDestroy, field(service, "lanChatStore"));
            assertTrue("accepted fragment IO must still be running during teardown",
                    !ioExecutor.isTerminated());

            allowPersist.countDown();
            assertTrue("accepted fragment Inbox commit must finish after Destroy",
                    persistCompleted.await(3L, TimeUnit.SECONDS));
            assertTrue("complete message must commit before Store close",
                    BlockingPersistSecondaryListenerService.persisted);

            long closeDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5L);
            while (System.nanoTime() < closeDeadline && field(service, "lanChatStore") != null) {
                Thread.sleep(10L);
            }
            assertNull("Store reference clears only after accepted fragment IO drains",
                    field(service, "lanChatStore"));
            assertTrue("IO executor must terminate before Store reference is cleared",
                    ioExecutor.isTerminated());

            sender.setSoTimeout(350);
            try {
                DatagramPacket finalAck = new DatagramPacket(
                        new byte[LanP2pProtocol.MAX_DATAGRAM_BYTES],
                        LanP2pProtocol.MAX_DATAGRAM_BYTES);
                sender.receive(finalAck);
                assertTrue("final chat.ack must be suppressed after the Service Epoch and ingress Lease close",
                        false);
            } catch (SocketTimeoutException expectedNoFinalAckAfterDestroy) {
                // The fragments and Inbox are durable, but the revoked ingress cannot send final delivery ACK.
            }
        } finally {
            allowPersist.countDown();
            if (sender != null) sender.close();
            if (!destroyed) controller.destroy();
            BlockingPersistSecondaryListenerService.persistEntered = null;
            BlockingPersistSecondaryListenerService.allowPersist = null;
            BlockingPersistSecondaryListenerService.persistCompleted = null;
        }
    }

    @Test
    public void destroyRejectsFragmentWindowContinuationAfterPersistingAuthenticatedAckBitmap()
            throws Exception {
        CountDownLatch continuationExecuteEntered = new CountDownLatch(1);
        CountDownLatch allowContinuationExecute = new CountDownLatch(1);
        CountDownLatch continuationRejected = new CountDownLatch(1);
        BlockingFragmentAdvanceService.continuationExecuteEntered = continuationExecuteEntered;
        BlockingFragmentAdvanceService.allowContinuationExecute = allowContinuationExecute;
        BlockingFragmentAdvanceService.continuationRejected = continuationRejected;

        ServiceController<BlockingFragmentAdvanceService> controller =
                Robolectric.buildService(BlockingFragmentAdvanceService.class).create();
        DatagramSocket sender = null;
        boolean destroyed = false;
        try {
            BlockingFragmentAdvanceService service = controller.get();
            Thread startup = (Thread) field(service, "startupThread");
            if (startup != null) {
                startup.interrupt();
                startup.join(1000L);
            }

            LanPathLifecycle lifecycle = (LanPathLifecycle) field(service, "lanPathLifecycle");
            LanChatListenerRuntime runtime = (LanChatListenerRuntime) field(service, "lanChatListenerRuntime");
            LanNetworkPath secondaryPath = LanNetworkPath.localInterfaceCandidate(
                    "test-fragment-ack-destroy",
                    (Inet4Address) InetAddress.getByName("127.0.0.1"), 8, null);
            List<LanNetworkPath> completePlan = new ArrayList<>();
            LanPathLifecycle.Snapshot current = lifecycle.currentSnapshot();
            if (current != null) completePlan.addAll(current.paths());
            completePlan.add(secondaryPath);
            lifecycle.reconcileCompletePlan(completePlan);
            LanPathVersion version = lifecycle.versionFor(secondaryPath.identity());
            assertNotNull("fragment ACK test path must receive a current generation", version);

            Constructor<LanChatListenerPathPlan> planConstructor =
                    LanChatListenerPathPlan.class.getDeclaredConstructor(LanNetworkPath.class, List.class);
            planConstructor.setAccessible(true);
            setField(service, "lanChatListenerPathPlan",
                    planConstructor.newInstance(secondaryPath, Collections.singletonList(secondaryPath)));
            Method startListener = TrackingService.class.getDeclaredMethod(
                    "startSecondaryLanChatListener", LanNetworkPath.class, LanPathVersion.class);
            startListener.setAccessible(true);
            startListener.invoke(service, secondaryPath, version);

            String fingerprint = secondaryPath.diagnosticFingerprint();
            LanChatListenerInstance instance = null;
            long listenerDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3L);
            while (System.nanoTime() < listenerDeadline) {
                instance = runtime.getInstance(fingerprint);
                if (instance != null && instance.socket() != null
                        && runtime.get(fingerprint) != null) break;
                Thread.sleep(10L);
            }
            assertNotNull("production secondary ACK listener must be installed", instance);
            assertNotNull("production secondary ACK listener socket must be published", instance.socket());
            assertNotNull("production secondary ACK listener Lease must be published",
                    runtime.get(fingerprint));

            LanChatStore store = (LanChatStore) field(service, "lanChatStore");
            assertNotNull("LAN Store must be initialized", store);
            Method getPeerId = TrackingService.class.getDeclaredMethod("getUniqueDeviceId");
            getPeerId.setAccessible(true);
            String localPeerId = (String) getPeerId.invoke(service);
            Field secretField = TrackingService.class.getDeclaredField("RESCUE_SECRET");
            secretField.setAccessible(true);
            String secret = (String) secretField.get(null);
            String senderId = "fragment-ack-peer";
            String messageId = "fragment-ack-destroy-" + System.nanoTime();
            long createdAtMs = System.currentTimeMillis();
            String body = new String(new char[601]).replace('\0', 'a');
            List<LanP2pFragments.Fragment> fragments = LanP2pFragments.split(body);
            assertTrue("ACK test message must exercise multiple fragments", fragments.size() > 1);
            assertTrue("empty recipient snapshot must create the discovery-pending Outbox row",
                    store.enqueueWithRecipientSnapshot(messageId, localPeerId, body,
                            createdAtMs, Collections.emptyMap()));

            android.content.ContentValues deadline = new android.content.ContentValues();
            deadline.put("delivery_deadline_ms", System.currentTimeMillis() + 60000L);
            assertTrue("test must open the bounded discovery ACK window",
                    store.getWritableDatabase().update("lan_outbox", deadline,
                            "message_id=?", new String[]{messageId}) == 1);

            sender = new DatagramSocket(8887, InetAddress.getByName("127.0.0.1"));
            JSONObject ack = LanP2pProtocol.create(
                    "chat.fragment.ack", senderId, "android", "android-main");
            ack.put("target_peer_id", localPeerId);
            ack.put("message_id", messageId);
            ack.put("fragment_index", 0);
            ack.put("status", "received");
            byte[] payload = LanP2pProtocol.encode(ack, secret);
            sender.send(new DatagramPacket(payload, payload.length,
                    InetAddress.getByName("127.0.0.1"), 8888));

            assertTrue("authenticated fragment ACK must persist and reach continuation submission",
                    continuationExecuteEntered.await(3L, TimeUnit.SECONDS));
            String persistedBitmap = store.loadTargetFragmentAckBitmap(messageId, senderId);
            assertNotNull("authenticated broadcast fragment ACK must create a durable target bitmap",
                    persistedBitmap);
            assertTrue("first ACK bit must be durable before continuation submission",
                    persistedBitmap.charAt(0) == '1');
            assertTrue("all remaining fragment bits must remain pending",
                    persistedBitmap.substring(1).matches("0+"));

            // The ACK executor has committed the bitmap and passed the schedule guard,
            // but the Fragment Send executor submission has not happened yet.
            controller.destroy();
            destroyed = true;
            assertTrue("Destroy must close the Service Epoch before continuation submission",
                    booleanField(service, "serviceDestroyed"));
            allowContinuationExecute.countDown();
            assertTrue("closed Fragment Send executor must reject the late continuation",
                    continuationRejected.await(2L, TimeUnit.SECONDS));

            long cleanupDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2L);
            java.util.Set<?> active = (java.util.Set<?>) field(service, "activeLanChatFragmentAdvances");
            java.util.Set<?> pending = (java.util.Set<?>) field(service, "pendingLanChatFragmentAdvances");
            while (System.nanoTime() < cleanupDeadline && (!active.isEmpty() || !pending.isEmpty())) {
                Thread.sleep(10L);
            }
            assertTrue("rejected continuation must release its active coalescing key", active.isEmpty());
            assertTrue("rejected continuation must clear its pending coalescing key", pending.isEmpty());
            // The durable bitmap was verified above before teardown. onDestroy() closes the
            // Store asynchronously only after executor drain, so reading it through this
            // handle after destroy would race the intentional close rather than test durability.
        } finally {
            allowContinuationExecute.countDown();
            if (sender != null) sender.close();
            if (!destroyed) controller.destroy();
            BlockingFragmentAdvanceService.continuationExecuteEntered = null;
            BlockingFragmentAdvanceService.allowContinuationExecute = null;
            BlockingFragmentAdvanceService.continuationRejected = null;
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


    @Test
    public void ordinaryChatAckUsesProductionSecondaryListenerAndRespectsDiscoveryWindow()
            throws Exception {
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        DatagramSocket sender = null;
        try {
            TrackingService service = controller.get();
            Thread startup = (Thread) field(service, "startupThread");
            if (startup != null) {
                startup.interrupt();
                startup.join(1000L);
            }

            LanPathLifecycle lifecycle = (LanPathLifecycle) field(service, "lanPathLifecycle");
            LanChatListenerRuntime runtime =
                    (LanChatListenerRuntime) field(service, "lanChatListenerRuntime");
            LanNetworkPath secondaryPath = LanNetworkPath.localInterfaceCandidate(
                    "test-ordinary-chat-ack",
                    (Inet4Address) InetAddress.getByName("127.0.0.1"), 8, null);
            List<LanNetworkPath> completePlan = new ArrayList<>();
            LanPathLifecycle.Snapshot current = lifecycle.currentSnapshot();
            if (current != null) completePlan.addAll(current.paths());
            completePlan.add(secondaryPath);
            lifecycle.reconcileCompletePlan(completePlan);
            LanPathVersion version = lifecycle.versionFor(secondaryPath.identity());
            assertNotNull("ordinary ACK test path must receive a current generation", version);

            Constructor<LanChatListenerPathPlan> planConstructor =
                    LanChatListenerPathPlan.class.getDeclaredConstructor(LanNetworkPath.class, List.class);
            planConstructor.setAccessible(true);
            setField(service, "lanChatListenerPathPlan",
                    planConstructor.newInstance(secondaryPath, Collections.singletonList(secondaryPath)));
            Method startListener = TrackingService.class.getDeclaredMethod(
                    "startSecondaryLanChatListener", LanNetworkPath.class, LanPathVersion.class);
            startListener.setAccessible(true);
            startListener.invoke(service, secondaryPath, version);

            String fingerprint = secondaryPath.diagnosticFingerprint();
            LanChatListenerInstance instance = null;
            long listenerDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3L);
            while (System.nanoTime() < listenerDeadline) {
                instance = runtime.getInstance(fingerprint);
                if (instance != null && instance.socket() != null
                        && runtime.get(fingerprint) != null) break;
                Thread.sleep(10L);
            }
            assertNotNull("production secondary listener must be installed", instance);
            assertNotNull("production secondary listener socket must be published", instance.socket());
            assertNotNull("production secondary listener Lease must be published",
                    runtime.get(fingerprint));

            LanChatStore store = (LanChatStore) field(service, "lanChatStore");
            assertNotNull("LAN Store must be initialized", store);
            Method getPeerId = TrackingService.class.getDeclaredMethod("getUniqueDeviceId");
            getPeerId.setAccessible(true);
            String localPeerId = (String) getPeerId.invoke(service);
            Field secretField = TrackingService.class.getDeclaredField("RESCUE_SECRET");
            secretField.setAccessible(true);
            String secret = (String) secretField.get(null);
            String senderId = "ordinary-chat-ack-peer";
            sender = new DatagramSocket(8887, InetAddress.getByName("127.0.0.1"));

            String openMessageId = "ordinary-chat-ack-open-" + System.nanoTime();
            assertTrue("empty recipient snapshot must enqueue a discovery-pending message",
                    store.enqueueWithRecipientSnapshot(openMessageId, localPeerId, "open-window",
                            System.currentTimeMillis(), Collections.emptyMap()));
            assertTrue("test must open the first-discovery window",
                    store.beginOrReadDiscoveryWindow(openMessageId)
                            == LanChatStore.DISCOVERY_WINDOW_STARTED);

            JSONObject openAck = LanP2pProtocol.create(
                    "chat.ack", senderId, "android", "android-main");
            openAck.put("target_peer_id", localPeerId);
            openAck.put("message_id", openMessageId);
            openAck.put("status", "stored");
            byte[] openPayload = LanP2pProtocol.encode(openAck, secret);
            sender.send(new DatagramPacket(openPayload, openPayload.length,
                    InetAddress.getByName("127.0.0.1"), 8888));

            long ackDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3L);
            List<LanChatStore.Target> openTargets = Collections.emptyList();
            while (System.nanoTime() < ackDeadline) {
                openTargets = store.loadTargets(openMessageId);
                if (!openTargets.isEmpty()) break;
                Thread.sleep(10L);
            }
            assertTrue("authenticated ordinary chat.ack must create a message-scoped target",
                    openTargets.size() == 1);
            assertTrue("the newly admitted target must be durably ACKed",
                    "acked".equals(openTargets.get(0).status));
            assertTrue("ordinary chat.ack must not promote a reusable peer route",
                    !((java.util.Map<?, ?>) field(service, "verifiedChatPeers")).containsKey(senderId));

            String fixedMessageId = "ordinary-chat-ack-fixed-" + System.nanoTime();
            assertTrue("known-recipient snapshot must enqueue its frozen target set",
                    store.enqueueWithRecipientSnapshot(fixedMessageId, localPeerId, "fixed-window",
                            System.currentTimeMillis(), Collections.singletonMap(
                                    "ordinary-chat-fixed-peer",
                                    new java.net.InetSocketAddress("192.0.2.12", 8888))));
            List<LanChatStore.Target> fixedBefore = store.loadTargets(fixedMessageId);
            assertTrue("fixed snapshot must contain exactly its original recipient",
                    fixedBefore.size() == 1
                            && "ordinary-chat-fixed-peer".equals(fixedBefore.get(0).peerId));

            JSONObject outsiderAck = LanP2pProtocol.create(
                    "chat.ack", senderId, "android", "android-main");
            outsiderAck.put("target_peer_id", localPeerId);
            outsiderAck.put("message_id", fixedMessageId);
            outsiderAck.put("status", "stored");
            byte[] outsiderPayload = LanP2pProtocol.encode(outsiderAck, secret);
            sender.send(new DatagramPacket(outsiderPayload, outsiderPayload.length,
                    InetAddress.getByName("127.0.0.1"), 8888));

            Thread.sleep(500L);
            List<LanChatStore.Target> fixedAfter = store.loadTargets(fixedMessageId);
            assertTrue("an authenticated ACK from an unknown peer must not expand a fixed snapshot",
                    fixedAfter.size() == 1
                            && "ordinary-chat-fixed-peer".equals(fixedAfter.get(0).peerId)
                            && "pending".equals(fixedAfter.get(0).status));

            String closedMessageId = "ordinary-chat-ack-closed-" + System.nanoTime();
            assertTrue("second empty recipient snapshot must enqueue",
                    store.enqueueWithRecipientSnapshot(closedMessageId, localPeerId, "closed-window",
                            System.currentTimeMillis(), Collections.emptyMap()));
            assertTrue("second message must open its own discovery window",
                    store.beginOrReadDiscoveryWindow(closedMessageId)
                            == LanChatStore.DISCOVERY_WINDOW_STARTED);
            store.getWritableDatabase().execSQL(
                    "UPDATE lan_outbox SET delivery_deadline_ms=1 WHERE message_id=?",
                    new Object[]{closedMessageId});

            JSONObject lateAck = LanP2pProtocol.create(
                    "chat.ack", senderId, "android", "android-main");
            lateAck.put("target_peer_id", localPeerId);
            lateAck.put("message_id", closedMessageId);
            lateAck.put("status", "stored");
            byte[] latePayload = LanP2pProtocol.encode(lateAck, secret);
            sender.send(new DatagramPacket(latePayload, latePayload.length,
                    InetAddress.getByName("127.0.0.1"), 8888));

            Thread.sleep(500L);
            assertTrue("late authenticated chat.ack must not create a target after window close",
                    store.loadTargets(closedMessageId).isEmpty());
        } finally {
            if (sender != null) sender.close();
            controller.destroy();
        }
    }


    private static void invokePrivate(Object target, String name) throws Exception {
        Method method = target.getClass().getDeclaredMethod(name);
        method.setAccessible(true);
        method.invoke(target);
    }

    @Test
    public void destroyWaitsForAnInFlightRegistrationCriticalSection() throws Exception {
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService service = controller.get();
        ServiceRegistrationGate registrationGate = (ServiceRegistrationGate) field(service, "registrationGate");
        CountDownLatch registrationEntered = new CountDownLatch(1);
        CountDownLatch allowRegistrationToFinish = new CountDownLatch(1);
        AtomicBoolean registrationExited = new AtomicBoolean(false);

        Thread registration = new Thread(() -> {
            registrationGate.runIfOpen(() -> {
                registrationEntered.countDown();
                try {
                    if (!allowRegistrationToFinish.await(5, TimeUnit.SECONDS)) {
                        throw new AssertionError("registration release timed out");
                    }
                    registrationExited.set(true);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new AssertionError("registration critical section interrupted", e);
                }
            });
        }, "test-registration-critical-section");
        registration.start();
        assertTrue(registrationEntered.await(5, TimeUnit.SECONDS));

        Thread release = new Thread(() -> {
            try {
                allowRegistrationToFinish.await(100, TimeUnit.MILLISECONDS);
                allowRegistrationToFinish.countDown();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }, "test-registration-release");
        release.start();
        controller.destroy();

        assertTrue(registrationExited.get());
        assertTrue(booleanField(service, "serviceDestroyed"));
        registration.join(5000);
        release.join(5000);
    }

    @Test
    public void destroyClearsOneShotLocationListenerAndCallbackOwnership() throws Exception {
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService service = controller.get();
        LocationListener listener = new LocationListener() {
            @Override public void onLocationChanged(android.location.Location location) {}
            @Override public void onStatusChanged(String provider, int status, Bundle extras) {}
            @Override public void onProviderEnabled(String provider) {}
            @Override public void onProviderDisabled(String provider) {}
        };
        setField(service, "singleLocationListener", listener);
        setField(service, "singleLocationTimeoutHandler", new Handler(Looper.getMainLooper()));
        setField(service, "singleLocationTimeoutRunnable", (Runnable) () -> {});
        controller.destroy();

        assertNull(field(service, "singleLocationListener"));
        assertNull(field(service, "singleLocationTimeoutHandler"));
        assertNull(field(service, "singleLocationTimeoutRunnable"));
        assertNull(field(service, "batteryMonitor"));
        assertNull(field(service, "networkCallback"));
        assertNull(field(service, "wifiLanNetworkCallback"));
    }

    @Test
    public void registrationEntryPointsCannotRegisterAfterDestroy() throws Exception {
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService service = controller.get();
        controller.destroy();
        invokePrivate(service, "registerBatteryMonitor");
        invokePrivate(service, "registerNetworkCallback");
        invokePrivate(service, "startLocationUpdates");
        invokePrivate(service, "requestSingleLocationAndReport");

        assertTrue(booleanField(service, "serviceDestroyed"));
        assertNull(field(service, "batteryMonitor"));
        assertNull(field(service, "networkCallback"));
        assertNull(field(service, "wifiLanNetworkCallback"));
        assertNull(field(service, "singleLocationListener"));
        assertNull(field(service, "singleLocationTimeoutHandler"));
        assertNull(field(service, "singleLocationTimeoutRunnable"));
    }

    @Test
    public void liveRescueListenerDoesNotSchedulePeriodicNoOpRetry() throws Exception {
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService service = controller.get();
        setField(service, "isListeningForRescue", true);
        invokePrivate(service, "triggerRescueListener");
        assertFalse(((AtomicBoolean) field(service, "rescueListenerRetryScheduled")).get());
        controller.destroy();
    }


    @Test
    public void registrationEntrypointsAreRejectedAfterServiceDestroy() throws Exception {
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService service = controller.get();

        controller.destroy();

        ServiceRegistrationGate gate =
                (ServiceRegistrationGate) field(service, "registrationGate");
        assertTrue("destroy must close the registration gate", gate.isClosed());

        invokePrivate(service, "registerBatteryMonitor");
        invokePrivate(service, "registerNetworkCallback");
        invokePrivate(service, "startLocationUpdates");
        invokePrivate(service, "requestSingleLocationAndReport");

        assertNull(field(service, "batteryMonitor"));
        assertNull(field(service, "networkCallback"));
        assertNull(field(service, "wifiLanNetworkCallback"));
        assertNull(field(service, "singleLocationListener"));
    }
    @Test
    public void hotspotPathRefreshBurstCoalescesToOneFreshSnapshotRerun() throws Exception {
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService service = controller.get();
        java.util.concurrent.ThreadPoolExecutor maintenance =
                (java.util.concurrent.ThreadPoolExecutor) field(service, "maintenanceExecutor");
        CountDownLatch blockerEntered = new CountDownLatch(1);
        CountDownLatch releaseBlocker = new CountDownLatch(1);
        try {
            maintenance.execute(() -> {
                blockerEntered.countDown();
                try {
                    releaseBlocker.await();
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                }
            });
            assertTrue("maintenance worker must reach the deterministic queue barrier",
                    blockerEntered.await(2, TimeUnit.SECONDS));

            java.util.concurrent.atomic.AtomicInteger refreshRuns =
                    new java.util.concurrent.atomic.AtomicInteger();
            CountDownLatch twoRefreshPasses = new CountDownLatch(2);
            Runnable refreshCurrentSnapshot = () -> {
                refreshRuns.incrementAndGet();
                twoRefreshPasses.countDown();
            };
            Method executeMaintenance = TrackingService.class.getDeclaredMethod(
                    "executeMaintenance", String.class, Runnable.class);
            executeMaintenance.setAccessible(true);
            int queuedBeforeBurst = maintenance.getQueue().size();
            executeMaintenance.invoke(service, "hotspot-path-refresh", refreshCurrentSnapshot);
            executeMaintenance.invoke(service, "hotspot-path-refresh", refreshCurrentSnapshot);
            executeMaintenance.invoke(service, "hotspot-path-refresh", refreshCurrentSnapshot);

            assertEquals("three AP/tether events must add only one queued maintenance worker",
                    1, maintenance.getQueue().size() - queuedBeforeBurst);
            releaseBlocker.countDown();
            assertTrue("coalescer must run the latest snapshot pass plus one rerun",
                    twoRefreshPasses.await(2, TimeUnit.SECONDS));
            assertEquals("additional burst events must collapse into one fresh-snapshot rerun",
                    2, refreshRuns.get());
            java.util.concurrent.atomic.AtomicInteger hotspotState =
                    (java.util.concurrent.atomic.AtomicInteger)
                            ((java.util.concurrent.ConcurrentHashMap<?, ?>)
                                    field(service, "coalescedMaintenanceStates"))
                                    .get("hotspot-path-refresh");
            assertNotNull("hotspot coalescing state must be retained for diagnostics", hotspotState);
            long idleDeadlineNanos = System.nanoTime() + TimeUnit.SECONDS.toNanos(1);
            while (hotspotState.get() != 0 && System.nanoTime() < idleDeadlineNanos) {
                Thread.yield();
            }
            assertEquals("hotspot coalescing state must return to idle", 0, hotspotState.get());
        } finally {
            releaseBlocker.countDown();
            controller.destroy();
        }
    }


    @Test
    public void coalescedNetworkRefreshRetriesAfterMaintenanceQueueRejection() throws Exception {
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService service = controller.get();
        java.util.concurrent.ThreadPoolExecutor maintenance =
                (java.util.concurrent.ThreadPoolExecutor) field(service, "maintenanceExecutor");
        CountDownLatch blockerEntered = new CountDownLatch(1);
        CountDownLatch releaseBlocker = new CountDownLatch(1);
        CountDownLatch refreshExecuted = new CountDownLatch(1);
        java.util.concurrent.atomic.AtomicInteger refreshRuns =
                new java.util.concurrent.atomic.AtomicInteger();
        try {
            maintenance.execute(() -> {
                blockerEntered.countDown();
                try {
                    releaseBlocker.await();
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                }
            });
            assertTrue("maintenance worker must reach the deterministic queue barrier",
                    blockerEntered.await(2, TimeUnit.SECONDS));
            // Service creation may already have queued startup maintenance work.
            // Fill only the capacity that remains, and tolerate a concurrent producer
            // winning the final slot; the blocked worker makes queue occupancy stable.
            while (maintenance.getQueue().remainingCapacity() > 0) {
                try {
                    maintenance.execute(() -> { /* fill the bounded maintenance queue */ });
                } catch (java.util.concurrent.RejectedExecutionException saturated) {
                    break;
                }
            }
            assertEquals("test must saturate the bounded maintenance queue",
                    8, maintenance.getQueue().size());

            Method executeMaintenance = TrackingService.class.getDeclaredMethod(
                    "executeMaintenance", String.class, Runnable.class);
            executeMaintenance.setAccessible(true);
            executeMaintenance.invoke(service, "hotspot-path-refresh", (Runnable) () -> {
                refreshRuns.incrementAndGet();
                refreshExecuted.countDown();
            });
            assertEquals("rejected network refresh must not create an unbounded queue entry",
                    8, maintenance.getQueue().size());
            assertEquals("rejected refresh must be retained as one pending retry",
                    3, ((java.util.concurrent.atomic.AtomicInteger)
                            ((java.util.concurrent.ConcurrentHashMap<?, ?>)
                                    field(service, "coalescedMaintenanceStates"))
                                    .get("hotspot-path-refresh")).get());

            releaseBlocker.countDown();
            assertTrue("rejected network refresh must run after queue capacity returns",
                    refreshExecuted.await(3, TimeUnit.SECONDS));
            assertEquals("one rejected burst must produce one fresh-snapshot refresh",
                    1, refreshRuns.get());
        } finally {
            releaseBlocker.countDown();
            controller.destroy();
        }
    }



    private static void startLoopbackSecondaryListener(TrackingService service, String iface)
            throws Exception {
        LanPathLifecycle lifecycle = (LanPathLifecycle) field(service, "lanPathLifecycle");
        LanChatListenerRuntime runtime =
                (LanChatListenerRuntime) field(service, "lanChatListenerRuntime");
        LanNetworkPath path = LanNetworkPath.localInterfaceCandidate(iface,
                (Inet4Address) InetAddress.getByName("127.0.0.1"), 8, null);
        List<LanNetworkPath> completePlan = new ArrayList<>();
        LanPathLifecycle.Snapshot current = lifecycle.currentSnapshot();
        if (current != null) completePlan.addAll(current.paths());
        completePlan.add(path);
        lifecycle.reconcileCompletePlan(completePlan);
        LanPathVersion version = lifecycle.versionFor(path.identity());
        assertNotNull("loopback test path must have a current generation", version);
        Constructor<LanChatListenerPathPlan> planConstructor =
                LanChatListenerPathPlan.class.getDeclaredConstructor(LanNetworkPath.class, List.class);
        planConstructor.setAccessible(true);
        setField(service, "lanChatListenerPathPlan",
                planConstructor.newInstance(path, Collections.singletonList(path)));
        Method startListener = TrackingService.class.getDeclaredMethod(
                "startSecondaryLanChatListener", LanNetworkPath.class, LanPathVersion.class);
        startListener.setAccessible(true);
        startListener.invoke(service, path, version);
        String fingerprint = path.diagnosticFingerprint();
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3L);
        while (System.nanoTime() < deadline) {
            LanChatListenerInstance instance = runtime.getInstance(fingerprint);
            if (instance != null && instance.socket() != null && runtime.get(fingerprint) != null) {
                assertEquals("test must have exactly one unicast ingress path",
                        1, ((LanChatPathRegistry) field(service, "lanChatPathRegistry"))
                                .unicastListenerCount());
                return;
            }
            Thread.sleep(10L);
        }
        throw new AssertionError("loopback production listener did not become ready");
    }

    @Test
    public void chatMessageLostAckSurvivesServiceRestartAndRemainsIdempotent() throws Exception {
        final String senderId = "chat-e2e-restart-peer";
        final String messageId = "chat-e2e-lost-ack-" + System.nanoTime();
        final String body = "durable message survives receiver restart";
        DatagramSocket sender = new DatagramSocket(8887, InetAddress.getByName("127.0.0.1"));
        sender.setSoTimeout(3500);
        ServiceController<TrackingService> firstController =
                Robolectric.buildService(TrackingService.class).create();
        ServiceController<TrackingService> secondController = null;
        try {
            TrackingService first = firstController.get();
            Thread startup = (Thread) field(first, "startupThread");
            if (startup != null) {
                startup.interrupt();
                startup.join(1000L);
            }
            startLoopbackSecondaryListener(first, "test-chat-e2e-first");
            Method getPeerId = TrackingService.class.getDeclaredMethod("getUniqueDeviceId");
            getPeerId.setAccessible(true);
            String localPeerId = (String) getPeerId.invoke(first);
            Field secretField = TrackingService.class.getDeclaredField("RESCUE_SECRET");
            secretField.setAccessible(true);
            String secret = (String) secretField.get(null);
            // The first durable delivery succeeds, but the test deliberately discards its ACK.
            JSONObject message = LanP2pProtocol.create(
                    "chat.message", senderId, "android", "android-main");
            message.put("target_peer_id", localPeerId);
            message.put("message_id", messageId);
            message.put("body", body);
            message.put("display_name", "E2E Peer");
            message.put("created_at_ms", System.currentTimeMillis());
            byte[] messageBytes = LanP2pProtocol.encode(message, secret);
            sender.send(new DatagramPacket(messageBytes, messageBytes.length,
                    InetAddress.getByName("127.0.0.1"), 8888));
            DatagramPacket lostAck = new DatagramPacket(new byte[LanP2pProtocol.MAX_DATAGRAM_BYTES],
                    LanP2pProtocol.MAX_DATAGRAM_BYTES);
            sender.receive(lostAck);
            JSONObject firstAck = LanP2pProtocol.decode(
                    lostAck.getData(), lostAck.getOffset(), lostAck.getLength(),
                    secret);
            assertEquals("first attempt must produce a stored ACK", "chat.ack",
                    firstAck.optString("type"));

            LanChatStore firstStore = (LanChatStore) field(first, "lanChatStore");
            android.database.Cursor firstCount = firstStore.getReadableDatabase().rawQuery(
                    "SELECT COUNT(*) FROM lan_inbox WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?",
                    new String[]{"android:" + localPeerId, senderId, messageId});
            try {
                assertTrue(firstCount.moveToFirst());
                assertEquals("first receive must commit one durable Inbox row", 1, firstCount.getInt(0));
            } finally {
                firstCount.close();
            }

            // Simulate process/service loss after Inbox commit but before the sender records ACK.
            firstController.destroy();
            firstController = null;
            secondController = Robolectric.buildService(TrackingService.class).create();
            TrackingService second = secondController.get();
            Thread secondStartup = (Thread) field(second, "startupThread");
            if (secondStartup != null) {
                secondStartup.interrupt();
                secondStartup.join(1000L);
            }
            startLoopbackSecondaryListener(second, "test-chat-e2e-second");

            // Same message_id is retransmitted after restart. SQLite, not the in-memory
            // pending-receive map, must provide idempotency and allow the ACK to be repeated.
            sender.send(new DatagramPacket(messageBytes, messageBytes.length,
                    InetAddress.getByName("127.0.0.1"), 8888));
            DatagramPacket recoveredAck = new DatagramPacket(
                    new byte[LanP2pProtocol.MAX_DATAGRAM_BYTES],
                    LanP2pProtocol.MAX_DATAGRAM_BYTES);
            sender.receive(recoveredAck);
            JSONObject secondAck = LanP2pProtocol.decode(
                    recoveredAck.getData(), recoveredAck.getOffset(), recoveredAck.getLength(),
                    secret);
            assertEquals("retransmission after restart must receive another stored ACK",
                    "chat.ack", secondAck.optString("type"));
            assertEquals(messageId, secondAck.optString("message_id"));
            assertEquals(senderId, secondAck.optString("target_peer_id"));

            LanChatStore store = (LanChatStore) field(second, "lanChatStore");
            android.database.Cursor count = store.getReadableDatabase().rawQuery(
                    "SELECT COUNT(*) FROM lan_inbox WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?",
                    new String[]{"android:" + localPeerId, senderId, messageId});
            try {
                assertTrue(count.moveToFirst());
                assertEquals("duplicate delivery after service restart must not insert a second row",
                        1, count.getInt(0));
            } finally {
                count.close();
            }

            // Exercise the production ACK ingress handler against a fixed recipient row.
            // The endpoint is recorded as successfully sent evidence; an unrelated peer
            // cannot be added because the recipient snapshot is already frozen.
            String outgoingId = "chat-e2e-outgoing-" + System.nanoTime();
            java.util.Map<String, java.net.InetSocketAddress> fixedRecipients =
                    Collections.singletonMap(senderId,
                            new java.net.InetSocketAddress("127.0.0.1", 8887));
            assertTrue(store.enqueueWithRecipientSnapshot(outgoingId, localPeerId,
                    "outgoing fixed-recipient message", System.currentTimeMillis(), fixedRecipients));
            assertTrue(store.markAttempt(outgoingId, senderId, "127.0.0.1:8887", ""));
            assertTrue(store.recordSuccessfulSendEndpoint(
                    outgoingId, senderId, "127.0.0.1:8887"));
            JSONObject ack = LanP2pProtocol.create(
                    "chat.ack", senderId, "android", "android-main");
            ack.put("target_peer_id", localPeerId);
            ack.put("message_id", outgoingId);
            ack.put("status", "stored");
            byte[] ackBytes = LanP2pProtocol.encode(ack, secret);
            sender.send(new DatagramPacket(ackBytes, ackBytes.length,
                    InetAddress.getByName("127.0.0.1"), 8888));

            long ackDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3L);
            List<LanChatStore.Target> targets = Collections.emptyList();
            while (System.nanoTime() < ackDeadline) {
                targets = store.loadTargets(outgoingId);
                if (!targets.isEmpty() && "acked".equals(targets.get(0).status)) break;
                Thread.sleep(10L);
            }
            assertEquals("ACK must update the existing fixed target, not create another Peer",
                    1, targets.size());
            assertEquals(senderId, targets.get(0).peerId);
            assertEquals("acked", targets.get(0).status);
        } finally {
            sender.close();
            if (secondController != null) secondController.destroy();
            if (firstController != null) firstController.destroy();
        }
    }


    private static final class IsolatedLanChatDatabaseContext extends android.content.ContextWrapper {
        private final java.io.File databaseDirectory;
        IsolatedLanChatDatabaseContext(android.content.Context base, String namespace) {
            super(base);
            databaseDirectory = new java.io.File(base.getCacheDir(), "lan-chat-e2e-" + namespace);
            if (!databaseDirectory.exists() && !databaseDirectory.mkdirs()) {
                throw new IllegalStateException("Unable to create isolated SQLite directory");
            }
        }
        @Override public android.content.Context getApplicationContext() { return this; }
        @Override public java.io.File getDatabasePath(String name) {
            return new java.io.File(databaseDirectory, name);
        }
        @Override public android.database.sqlite.SQLiteDatabase openOrCreateDatabase(
                String name, int mode, android.database.sqlite.SQLiteDatabase.CursorFactory factory) {
            return android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(
                    getDatabasePath(name).getAbsolutePath(), factory);
        }
        @Override public android.database.sqlite.SQLiteDatabase openOrCreateDatabase(
                String name, int mode, android.database.sqlite.SQLiteDatabase.CursorFactory factory,
                android.database.DatabaseErrorHandler errorHandler) {
            return android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(
                    getDatabasePath(name).getAbsolutePath(), factory, errorHandler);
        }
        @Override public boolean deleteDatabase(String name) {
            java.io.File file = getDatabasePath(name);
            boolean deleted = !file.exists() || file.delete();
            new java.io.File(file.getPath() + "-wal").delete();
            new java.io.File(file.getPath() + "-shm").delete();
            return deleted;
        }
    }

    private static final class ServiceDatagramEndpoint {
        final TrackingService service;
        final LanNetworkPath path;
        final LanPathLifecycle lifecycle;
        final LanChatListenerRuntime runtime;
        final LanPathResourceOwner owner;
        final LanChatListenerRuntime.Lease lease;
        final LanChatDispatchContext context;
        final DatagramSocket socket;
        final LanChatStore store;

        ServiceDatagramEndpoint(TrackingService service, LanNetworkPath path,
                LanPathLifecycle lifecycle, LanChatListenerRuntime runtime,
                LanPathResourceOwner owner, LanChatListenerRuntime.Lease lease,
                LanChatDispatchContext context, DatagramSocket socket, LanChatStore store) {
            this.service = service;
            this.path = path;
            this.lifecycle = lifecycle;
            this.runtime = runtime;
            this.owner = owner;
            this.lease = lease;
            this.context = context;
            this.socket = socket;
            this.store = store;
        }

        void retire() {
            owner.revoke();
            runtime.remove(lease);
            if (!socket.isClosed()) socket.close();
        }
    }

    private static String getUniqueDeviceIdForTest(TrackingService service) throws Exception {
        Method method = TrackingService.class.getDeclaredMethod("getUniqueDeviceId");
        method.setAccessible(true);
        return (String) method.invoke(service);
    }

    private static void setTestDeviceId(TrackingService service, String peerId) {
        service.getSharedPreferences("device_finder_prefs", android.content.Context.MODE_PRIVATE)
                .edit().putString("saved_device_id", peerId).commit();
    }

    private static ServiceDatagramEndpoint installServiceDatagramEndpoint(
            TrackingService service, String iface, int port, String databaseNamespace)
            throws Exception {
        return installServiceDatagramEndpoint(service, iface,
                (Inet4Address) InetAddress.getByName("127.0.0.1"), 8, port, databaseNamespace);
    }

    private static ServiceDatagramEndpoint installServiceDatagramEndpoint(
            TrackingService service, String iface, Inet4Address localAddress,
            int prefixLength, int port, String databaseNamespace) throws Exception {
        Thread startup = (Thread) field(service, "startupThread");
        if (startup != null) {
            startup.interrupt();
            startup.join(1000L);
        }
        LanChatStore previousStore = (LanChatStore) field(service, "lanChatStore");
        if (previousStore != null) previousStore.close();
        LanChatStore isolatedStore = new LanChatStore(
                new IsolatedLanChatDatabaseContext(service, databaseNamespace));
        setField(service, "lanChatStore", isolatedStore);

        LanPathLifecycle lifecycle = (LanPathLifecycle) field(service, "lanPathLifecycle");
        LanChatListenerRuntime runtime =
                (LanChatListenerRuntime) field(service, "lanChatListenerRuntime");
        LanNetworkPath path = LanNetworkPath.localInterfaceCandidate(
                iface, localAddress, prefixLength, null);
        lifecycle.reconcileCompletePlan(Collections.singletonList(path));
        LanPathVersion version = lifecycle.versionFor(path.identity());
        assertNotNull("isolated service endpoint must have a current Path Version", version);
        LanPathResourceOwner owner = new LanPathResourceOwner(version, lifecycle);
        DatagramSocket socket = new DatagramSocket(port, localAddress);
        socket.setSoTimeout(3500);
        LanChatListenerRuntime.Lease lease = runtime.register(
                path.snapshotFingerprint(), socket, version, owner);
        LanChatDispatchContext context = LanChatDispatchContext.capture(
                runtime, socket, path.snapshotFingerprint(), lease.generation);
        assertNotNull("isolated service endpoint must capture its production Dispatch Context", context);
        return new ServiceDatagramEndpoint(service, path, lifecycle, runtime,
                owner, lease, context, socket, isolatedStore);
    }

    private static final class SiteLocalAddressInfo {
        final Inet4Address address;
        final int prefixLength;
        final String interfaceName;
        SiteLocalAddressInfo(Inet4Address address, int prefixLength, String interfaceName) {
            this.address = address;
            this.prefixLength = prefixLength;
            this.interfaceName = interfaceName;
        }
    }

    private static LanTransferPathSet singlePathPlanForLifecycleTest(LanNetworkPath path)
            throws Exception {
        Constructor<LanTransferPathSet> constructor =
                LanTransferPathSet.class.getDeclaredConstructor(List.class);
        constructor.setAccessible(true);
        return constructor.newInstance(Collections.singletonList(path));
    }

    private static Inet4Address broadcastForPrefix(Inet4Address address, int prefix)
            throws Exception {
        if (address == null || prefix < 1 || prefix > 30)
            throw new IllegalArgumentException("Test LAN prefix must be between /1 and /30");
        byte[] raw = address.getAddress();
        long value = ((raw[0] & 255L) << 24) | ((raw[1] & 255L) << 16)
                | ((raw[2] & 255L) << 8) | (raw[3] & 255L);
        long mask = (0xffffffffL << (32 - prefix)) & 0xffffffffL;
        long broadcast = (value & mask) | (~mask & 0xffffffffL);
        byte[] bytes = new byte[] {
                (byte) (broadcast >>> 24), (byte) (broadcast >>> 16),
                (byte) (broadcast >>> 8), (byte) broadcast };
        return (Inet4Address) InetAddress.getByAddress(bytes);
    }

    private static SiteLocalAddressInfo findSiteLocalAddressInfo() throws Exception {
        java.util.Enumeration<java.net.NetworkInterface> interfaces =
                java.net.NetworkInterface.getNetworkInterfaces();
        while (interfaces != null && interfaces.hasMoreElements()) {
            java.net.NetworkInterface networkInterface = interfaces.nextElement();
            if (!networkInterface.isUp() || networkInterface.isLoopback()) continue;
            for (java.net.InterfaceAddress candidate : networkInterface.getInterfaceAddresses()) {
                InetAddress address = candidate.getAddress();
                if (address instanceof Inet4Address && address.isSiteLocalAddress()
                        && !address.isLoopbackAddress() && !address.isAnyLocalAddress()) {
                    int prefix = candidate.getNetworkPrefixLength();
                    if (prefix < 1 || prefix > 32) prefix = 16;
                    return new SiteLocalAddressInfo((Inet4Address) address, prefix,
                            networkInterface.getName());
                }
            }
        }
        throw new AssertionError("CI host must expose one bindable site-local IPv4 interface");
    }

    private static void attachEndpointAsPrimarySender(ServiceDatagramEndpoint endpoint)
            throws Exception {
        LanChatListenerInstance instance = new LanChatListenerInstance(
                endpoint.path.snapshotFingerprint(), endpoint.lease.pathVersion, endpoint.owner);
        assertTrue(instance.attachSocket(endpoint.socket));
        setField(endpoint.service, "rescueSocketRef", endpoint.socket);
        setField(endpoint.service, "rescueSocketBoundPath", endpoint.path);
        setField(endpoint.service, "rescueSocketPathFingerprint", endpoint.path.snapshotFingerprint());
        setField(endpoint.service, "activeLanChatListenerInstance", instance);
        Constructor<LanChatListenerPathPlan> constructor =
                LanChatListenerPathPlan.class.getDeclaredConstructor(LanNetworkPath.class, List.class);
        constructor.setAccessible(true);
        setField(endpoint.service, "lanChatListenerPathPlan",
                constructor.newInstance(endpoint.path, Collections.singletonList(endpoint.path)));
    }

    private static DatagramPacket receiveDatagram(DatagramSocket socket) throws Exception {
        DatagramPacket packet = new DatagramPacket(new byte[4096], 4096);
        socket.receive(packet);
        return packet;
    }

    private static void awaitTargetStatus(LanChatStore store, String messageId,
            String peerId, String expectedStatus) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3L);
        while (System.nanoTime() < deadline) {
            List<LanChatStore.Target> targets = store.loadTargets(messageId);
            for (LanChatStore.Target target : targets) {
                if (peerId.equals(target.peerId) && expectedStatus.equals(target.status)) return;
            }
            Thread.sleep(10L);
        }
        throw new AssertionError("Outbox target did not reach status " + expectedStatus
                + " for " + messageId + " / " + peerId);
    }

    @Test
    public void twoServiceEndpointsCompleteChatMessageAckOverRealUdpAndIndependentSqlite()
            throws Exception {
        final String peerA = "android-e2e-peer-a";
        final String peerB = "android-e2e-peer-b";
        final String messageId = "two-service-chat-e2e-" + System.nanoTime();
        final String body = "two independent services over real loopback UDP";
        ServiceController<TrackingService> controllerA =
                Robolectric.buildService(TrackingService.class).create();
        ServiceController<TrackingService> controllerB =
                Robolectric.buildService(TrackingService.class).create();
        ServiceDatagramEndpoint endpointA = null;
        ServiceDatagramEndpoint endpointB = null;
        try {
            TrackingService serviceA = controllerA.get();
            TrackingService serviceB = controllerB.get();
            endpointA = installServiceDatagramEndpoint(
                    serviceA, "two-service-e2e-a", 8889, "sender-a");
            endpointB = installServiceDatagramEndpoint(
                    serviceB, "two-service-e2e-b", 8888, "receiver-b");
            assertFalse("sender and receiver must own independent SQLite helpers",
                    endpointA.store == endpointB.store);

            setTestDeviceId(serviceA, peerA);
            java.util.Map<String, java.net.InetSocketAddress> fixedRecipients =
                    Collections.singletonMap(peerB,
                            new java.net.InetSocketAddress("127.0.0.1", 8888));
            assertTrue(endpointA.store.enqueueWithRecipientSnapshot(messageId, peerA,
                    body, System.currentTimeMillis(), fixedRecipients));
            assertTrue(endpointA.store.markAttempt(messageId, peerB, "127.0.0.1:8888", ""));
            assertTrue(endpointA.store.recordSuccessfulSendEndpoint(
                    messageId, peerB, "127.0.0.1:8888"));
            Method packetBuilder = TrackingService.class.getDeclaredMethod(
                    "buildAuthenticatedLanChatPacket",
                    String.class, String.class, String.class, String.class);
            packetBuilder.setAccessible(true);
            byte[] messageBytes = (byte[]) packetBuilder.invoke(
                    serviceA, peerA, peerB, messageId, body);

            // The production receive handler authenticates target_peer_id against the
            // receiver's local identity, so establish B's test identity before ingress.
            setTestDeviceId(serviceB, peerB);

            // A -> B: the real production packet builder emits a UDP datagram from A's
            // bound socket; B's production authenticated receive handler commits its own DB.
            endpointA.socket.send(new DatagramPacket(messageBytes, messageBytes.length,
                    InetAddress.getByName("127.0.0.1"), 8888));
            assertTrue(endpointA.store.recordSuccessfulSendEndpoint(
                    messageId, peerB, "127.0.0.1:8888"));
            DatagramPacket firstMessage = receiveDatagram(endpointB.socket);
            assertEquals(8889, firstMessage.getPort());
            serviceB.handleSecondaryLanRealtimePacket(
                    endpointB.socket, firstMessage, android.os.SystemClock.elapsedRealtime(),
                    endpointB.context);

            // B -> A: receive and deliberately discard the first stored ACK to simulate loss.
            DatagramPacket lostAck = receiveDatagram(endpointA.socket);
            JSONObject lostAckEnvelope = LanP2pProtocol.decode(
                    lostAck.getData(), lostAck.getOffset(), lostAck.getLength(),
                    "your_private_secret_key");
            assertEquals("chat.ack", lostAckEnvelope.optString("type"));
            assertEquals(messageId, lostAckEnvelope.optString("message_id"));

            android.database.Cursor inboxAfterFirstDelivery =
                    endpointB.store.getReadableDatabase().rawQuery(
                            "SELECT COUNT(*) FROM lan_inbox WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?",
                            new String[]{"android:" + peerB, peerA, messageId});
            try {
                assertTrue(inboxAfterFirstDelivery.moveToFirst());
                assertEquals("receiver must commit before the first ACK is emitted",
                        1, inboxAfterFirstDelivery.getInt(0));
            } finally {
                inboxAfterFirstDelivery.close();
            }

            // Retransmit the same immutable message ID. B must not create another Inbox row,
            // but must repeat chat.ack so A can finish its own durable Outbox target.
            endpointA.socket.send(new DatagramPacket(messageBytes, messageBytes.length,
                    InetAddress.getByName("127.0.0.1"), 8888));
            DatagramPacket repeatedMessage = receiveDatagram(endpointB.socket);
            serviceB.handleSecondaryLanRealtimePacket(
                    endpointB.socket, repeatedMessage, android.os.SystemClock.elapsedRealtime(),
                    endpointB.context);
            DatagramPacket finalAck = receiveDatagram(endpointA.socket);
            JSONObject finalAckEnvelope = LanP2pProtocol.decode(
                    finalAck.getData(), finalAck.getOffset(), finalAck.getLength(),
                    "your_private_secret_key");
            assertEquals("chat.ack", finalAckEnvelope.optString("type"));
            assertEquals(messageId, finalAckEnvelope.optString("message_id"));
            setTestDeviceId(serviceA, peerA);
            serviceA.handleSecondaryLanRealtimePacket(
                    endpointA.socket, finalAck, android.os.SystemClock.elapsedRealtime(),
                    endpointA.context);
            awaitTargetStatus(endpointA.store, messageId, peerB, "acked");

            android.database.Cursor finalInboxCount = endpointB.store.getReadableDatabase().rawQuery(
                    "SELECT COUNT(*) FROM lan_inbox WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?",
                    new String[]{"android:" + peerB, peerA, messageId});
            try {
                assertTrue(finalInboxCount.moveToFirst());
                assertEquals("lost ACK retransmission must remain exactly-once in receiver SQLite",
                        1, finalInboxCount.getInt(0));
            } finally {
                finalInboxCount.close();
            }
            android.database.Cursor senderMustNotSeeReceiverInbox =
                    endpointA.store.getReadableDatabase().rawQuery(
                            "SELECT COUNT(*) FROM lan_inbox WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?",
                            new String[]{"android:" + peerB, peerA, messageId});
            try {
                assertTrue(senderMustNotSeeReceiverInbox.moveToFirst());
                assertEquals("independent sender DB must not contain receiver Inbox rows",
                        0, senderMustNotSeeReceiverInbox.getInt(0));
            } finally {
                senderMustNotSeeReceiverInbox.close();
            }
            List<LanChatStore.Target> finalTargets = endpointA.store.loadTargets(messageId);
            assertEquals("sender's fixed recipient snapshot must remain unchanged", 1, finalTargets.size());
            assertEquals(peerB, finalTargets.get(0).peerId);
            assertEquals("acked", finalTargets.get(0).status);
        } finally {
            if (endpointA != null) endpointA.retire();
            if (endpointB != null) endpointB.retire();
            controllerA.destroy();
            controllerB.destroy();
        }
    }

    @Test
    public void inboxCommitFailureDoesNotAckAndRetryAfterReceiverRestartRecovers()
            throws Exception {
        final String peerA = "android-precommit-peer-a";
        final String peerB = "android-precommit-peer-b";
        final String messageId = "precommit-recovery-" + System.nanoTime();
        final String body = "message must remain pending when receiver commit fails";
        final String receiverDatabaseNamespace = "precommit-receiver-" + System.nanoTime();
        FailFirstPersistSecondaryListenerService.failFirst =
                new java.util.concurrent.atomic.AtomicBoolean(true);
        CountDownLatch firstPersistAttempt = new CountDownLatch(1);
        FailFirstPersistSecondaryListenerService.persistAttempted = firstPersistAttempt;

        ServiceController<TrackingService> controllerA =
                Robolectric.buildService(TrackingService.class).create();
        ServiceController<FailFirstPersistSecondaryListenerService> controllerB1 =
                Robolectric.buildService(FailFirstPersistSecondaryListenerService.class).create();
        ServiceDatagramEndpoint endpointA = null;
        ServiceDatagramEndpoint endpointB1 = null;
        ServiceDatagramEndpoint endpointB2 = null;
        ServiceController<TrackingService> controllerB2 = null;
        try {
            TrackingService serviceA = controllerA.get();
            FailFirstPersistSecondaryListenerService serviceB1 = controllerB1.get();
            endpointA = installServiceDatagramEndpoint(
                    serviceA, "precommit-sender", 8889, "precommit-sender-" + System.nanoTime());
            endpointB1 = installServiceDatagramEndpoint(
                    serviceB1, "precommit-receiver-b1", 8888, receiverDatabaseNamespace);
            setTestDeviceId(serviceA, peerA);
            setTestDeviceId(serviceB1, peerB);

            java.util.Map<String, java.net.InetSocketAddress> fixedRecipients =
                    Collections.singletonMap(peerB,
                            new java.net.InetSocketAddress("127.0.0.1", 8888));
            assertTrue(endpointA.store.enqueueWithRecipientSnapshot(messageId, peerA,
                    body, System.currentTimeMillis(), fixedRecipients));
            assertTrue(endpointA.store.markAttempt(messageId, peerB, "127.0.0.1:8888", ""));
            Method packetBuilder = TrackingService.class.getDeclaredMethod(
                    "buildAuthenticatedLanChatPacket",
                    String.class, String.class, String.class, String.class);
            packetBuilder.setAccessible(true);
            byte[] immutablePacket = (byte[]) packetBuilder.invoke(
                    serviceA, peerA, peerB, messageId, body);

            endpointA.socket.send(new DatagramPacket(immutablePacket, immutablePacket.length,
                    InetAddress.getByName("127.0.0.1"), 8888));
            assertTrue("sender must persist the successful endpoint before accepting its ACK",
                    endpointA.store.recordSuccessfulSendEndpoint(
                            messageId, peerB, "127.0.0.1:8888"));
            DatagramPacket firstAttempt = receiveDatagram(endpointB1.socket);
            serviceB1.handleSecondaryLanRealtimePacket(endpointB1.socket, firstAttempt,
                    android.os.SystemClock.elapsedRealtime(), endpointB1.context);
            assertTrue("first persistence attempt must reach the injected pre-commit failure",
                    firstPersistAttempt.await(3L, TimeUnit.SECONDS));

            android.database.Cursor emptyInbox = endpointB1.store.getReadableDatabase().rawQuery(
                    "SELECT COUNT(*) FROM lan_inbox WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?",
                    new String[]{"android:" + peerB, peerA, messageId});
            try {
                assertTrue(emptyInbox.moveToFirst());
                assertEquals("failed Inbox commit must leave no durable row", 0, emptyInbox.getInt(0));
            } finally {
                emptyInbox.close();
            }

            endpointA.socket.setSoTimeout(450);
            try {
                receiveDatagram(endpointA.socket);
                throw new AssertionError("receiver must not ACK a message whose Inbox commit failed");
            } catch (SocketTimeoutException expectedNoAck) {
                // No durable Inbox commit means no stored ACK.
            }

            // Recreate the receiver against the same durable database and resend the
            // exact immutable packet. The fixed recipient is not expanded or rewritten.
            endpointB1.retire();
            endpointB1 = null;
            controllerB1.destroy();
            controllerB2 = Robolectric.buildService(TrackingService.class).create();
            TrackingService serviceB2 = controllerB2.get();
            endpointB2 = installServiceDatagramEndpoint(
                    serviceB2, "precommit-receiver-b2", 8888, receiverDatabaseNamespace);
            setTestDeviceId(serviceB2, peerB);
            endpointA.socket.setSoTimeout(3500);
            endpointA.socket.send(new DatagramPacket(immutablePacket, immutablePacket.length,
                    InetAddress.getByName("127.0.0.1"), 8888));
            DatagramPacket retriedMessage = receiveDatagram(endpointB2.socket);
            serviceB2.handleSecondaryLanRealtimePacket(endpointB2.socket, retriedMessage,
                    android.os.SystemClock.elapsedRealtime(), endpointB2.context);
            DatagramPacket storedAck = receiveDatagram(endpointA.socket);
            JSONObject ackEnvelope = LanP2pProtocol.decode(
                    storedAck.getData(), storedAck.getOffset(), storedAck.getLength(),
                    "your_private_secret_key");
            assertEquals("chat.ack", ackEnvelope.optString("type"));
            assertEquals(messageId, ackEnvelope.optString("message_id"));
            setTestDeviceId(serviceA, peerA);
            serviceA.handleSecondaryLanRealtimePacket(endpointA.socket, storedAck,
                    android.os.SystemClock.elapsedRealtime(), endpointA.context);
            awaitTargetStatus(endpointA.store, messageId, peerB, "acked");

            android.database.Cursor recoveredInbox = endpointB2.store.getReadableDatabase().rawQuery(
                    "SELECT COUNT(*),MAX(body) FROM lan_inbox WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?",
                    new String[]{"android:" + peerB, peerA, messageId});
            try {
                assertTrue(recoveredInbox.moveToFirst());
                assertEquals("successful retry must create exactly one Inbox row",
                        1, recoveredInbox.getInt(0));
                assertEquals(body, recoveredInbox.getString(1));
            } finally {
                recoveredInbox.close();
            }
            List<LanChatStore.Target> targets = endpointA.store.loadTargets(messageId);
            assertEquals("retry must preserve the original fixed recipient set", 1, targets.size());
            assertEquals(peerB, targets.get(0).peerId);
            assertEquals("acked", targets.get(0).status);
        } finally {
            if (endpointA != null) endpointA.retire();
            if (endpointB1 != null) endpointB1.retire();
            if (endpointB2 != null) endpointB2.retire();
            if (controllerB2 != null) controllerB2.destroy();
            controllerB1.destroy();
            controllerA.destroy();
            FailFirstPersistSecondaryListenerService.failFirst = null;
            FailFirstPersistSecondaryListenerService.persistAttempted = null;
        }
    }

    @Test
    public void receiverProcessRestartReplaysDuplicateMessageFromDurableInboxAndReacks()
            throws Exception {
        final String peerA = "android-restart-peer-a";
        final String peerB = "android-restart-peer-b";
        final String messageId = "receiver-restart-dedupe-" + System.nanoTime();
        final String body = "same immutable message survives receiver process restart";
        final String receiverDatabaseNamespace = "restart-receiver-" + System.nanoTime();
        ServiceController<TrackingService> controllerA =
                Robolectric.buildService(TrackingService.class).create();
        ServiceController<TrackingService> controllerB1 =
                Robolectric.buildService(TrackingService.class).create();
        ServiceDatagramEndpoint endpointA = null;
        ServiceDatagramEndpoint endpointB1 = null;
        ServiceDatagramEndpoint endpointB2 = null;
        ServiceController<TrackingService> controllerB2 = null;
        try {
            TrackingService serviceA = controllerA.get();
            TrackingService serviceB1 = controllerB1.get();
            endpointA = installServiceDatagramEndpoint(
                    serviceA, "receiver-restart-a", 8889, "restart-sender-" + System.nanoTime());
            endpointB1 = installServiceDatagramEndpoint(
                    serviceB1, "receiver-restart-b1", 8888, receiverDatabaseNamespace);
            setTestDeviceId(serviceA, peerA);
            setTestDeviceId(serviceB1, peerB);

            java.util.Map<String, java.net.InetSocketAddress> fixedRecipients =
                    Collections.singletonMap(peerB,
                            new java.net.InetSocketAddress("127.0.0.1", 8888));
            assertTrue(endpointA.store.enqueueWithRecipientSnapshot(messageId, peerA,
                    body, System.currentTimeMillis(), fixedRecipients));
            assertTrue(endpointA.store.markAttempt(messageId, peerB, "127.0.0.1:8888", ""));
            Method packetBuilder = TrackingService.class.getDeclaredMethod(
                    "buildAuthenticatedLanChatPacket",
                    String.class, String.class, String.class, String.class);
            packetBuilder.setAccessible(true);
            byte[] messageBytes = (byte[]) packetBuilder.invoke(
                    serviceA, peerA, peerB, messageId, body);

            // First receiver process commits Inbox and emits ACK; deliberately lose that ACK.
            endpointA.socket.send(new DatagramPacket(messageBytes, messageBytes.length,
                    InetAddress.getByName("127.0.0.1"), 8888));
            assertTrue(endpointA.store.recordSuccessfulSendEndpoint(
                    messageId, peerB, "127.0.0.1:8888"));
            DatagramPacket firstMessage = receiveDatagram(endpointB1.socket);
            serviceB1.handleSecondaryLanRealtimePacket(endpointB1.socket, firstMessage,
                    android.os.SystemClock.elapsedRealtime(), endpointB1.context);
            DatagramPacket lostAck = receiveDatagram(endpointA.socket);
            JSONObject firstAck = LanP2pProtocol.decode(
                    lostAck.getData(), lostAck.getOffset(), lostAck.getLength(),
                    "your_private_secret_key");
            assertEquals("chat.ack", firstAck.optString("type"));
            assertEquals(messageId, firstAck.optString("message_id"));

            android.database.Cursor firstInbox = endpointB1.store.getReadableDatabase().rawQuery(
                    "SELECT COUNT(*),MAX(body) FROM lan_inbox "
                            + "WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?",
                    new String[]{"android:" + peerB, peerA, messageId});
            try {
                assertTrue(firstInbox.moveToFirst());
                assertEquals(1, firstInbox.getInt(0));
                assertEquals(body, firstInbox.getString(1));
            } finally {
                firstInbox.close();
            }

            // Destroy the actual receiver Service and its SQLite helper. The next Service
            // opens the same isolated database namespace, modeling process/service restart.
            endpointB1.retire();
            endpointB1 = null;
            controllerB1.destroy();

            controllerB2 = Robolectric.buildService(TrackingService.class).create();
            TrackingService serviceB2 = controllerB2.get();
            endpointB2 = installServiceDatagramEndpoint(
                    serviceB2, "receiver-restart-b2", 8888, receiverDatabaseNamespace);
            setTestDeviceId(serviceB2, peerB);

            // A retries the exact packet/message ID after restart. Durable Inbox uniqueness,
            // not the in-memory pendingReceive map, must suppress duplicate storage and re-ACK.
            endpointA.socket.send(new DatagramPacket(messageBytes, messageBytes.length,
                    InetAddress.getByName("127.0.0.1"), 8888));
            DatagramPacket repeatedMessage = receiveDatagram(endpointB2.socket);
            serviceB2.handleSecondaryLanRealtimePacket(endpointB2.socket, repeatedMessage,
                    android.os.SystemClock.elapsedRealtime(), endpointB2.context);
            DatagramPacket recoveryAck = receiveDatagram(endpointA.socket);
            JSONObject recoveryEnvelope = LanP2pProtocol.decode(
                    recoveryAck.getData(), recoveryAck.getOffset(), recoveryAck.getLength(),
                    "your_private_secret_key");
            assertEquals("restarted receiver must re-ACK the durable duplicate",
                    "chat.ack", recoveryEnvelope.optString("type"));
            assertEquals(messageId, recoveryEnvelope.optString("message_id"));
            setTestDeviceId(serviceA, peerA);
            serviceA.handleSecondaryLanRealtimePacket(endpointA.socket, recoveryAck,
                    android.os.SystemClock.elapsedRealtime(), endpointA.context);
            awaitTargetStatus(endpointA.store, messageId, peerB, "acked");

            android.database.Cursor finalInbox = endpointB2.store.getReadableDatabase().rawQuery(
                    "SELECT COUNT(*),MAX(body) FROM lan_inbox "
                            + "WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?",
                    new String[]{"android:" + peerB, peerA, messageId});
            try {
                assertTrue(finalInbox.moveToFirst());
                assertEquals("receiver restart must not duplicate the durable Inbox row",
                        1, finalInbox.getInt(0));
                assertEquals(body, finalInbox.getString(1));
            } finally {
                finalInbox.close();
            }
            List<LanChatStore.Target> targets = endpointA.store.loadTargets(messageId);
            assertEquals(1, targets.size());
            assertEquals("fixed recipient remains the original peer", peerB, targets.get(0).peerId);
            assertEquals("acked", targets.get(0).status);

            // Recover the legacy UI projection after the durable ACK boundary.
            setTestDeviceId(serviceB2, peerB);
            Method projection = TrackingService.class.getDeclaredMethod("projectUndisplayedLanChatInbox");
            projection.setAccessible(true);
            projection.invoke(serviceB2);
            android.content.SharedPreferences prefs = serviceB2.getSharedPreferences(
                    "device_finder_prefs", android.content.Context.MODE_PRIVATE);
            String historyAfterRecovery = prefs.getString("chat_history", "");
            assertTrue("restart projection must restore the durable message into chat history",
                    historyAfterRecovery.contains(body));
            assertTrue("projection must persist the stable message ID",
                    prefs.getString("lan_chat_received_message_ids", "").contains(peerA + ":" + messageId));
            projection.invoke(serviceB2);
            assertEquals("replayed projection must not duplicate the visible message",
                    1, countOccurrences(prefs.getString("chat_history", ""), body));
            android.database.Cursor displayed = endpointB2.store.getReadableDatabase().rawQuery(
                    "SELECT displayed FROM lan_inbox WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?",
                    new String[]{"android:" + peerB, peerA, messageId});
            try {
                assertTrue(displayed.moveToFirst());
                assertEquals("successful recovery projection must mark the Inbox row displayed",
                        1, displayed.getInt(0));
            } finally {
                displayed.close();
            }
        } finally {
            if (endpointA != null) endpointA.retire();
            if (endpointB1 != null) endpointB1.retire();
            if (endpointB2 != null) endpointB2.retire();
            if (controllerB2 != null) controllerB2.destroy();
            controllerB1.destroy();
            controllerA.destroy();
        }
    }


    @Test
    public void senderRestartAfterAckLedgerFailureReplaysAckWithoutDuplicateInbox()
            throws Exception {
        final String peerA = "android-ack-restart-a";
        final String peerB = "android-ack-restart-b";
        final String messageId = "sender-ack-restart-" + System.nanoTime();
        final String body = "sender must recover a stored ACK after its ledger commit fails";
        final String senderDatabaseNamespace = "ack-restart-sender-" + System.nanoTime();
        ServiceController<TrackingService> controllerA1 =
                Robolectric.buildService(TrackingService.class).create();
        ServiceController<TrackingService> controllerA2 = null;
        ServiceController<TrackingService> controllerB =
                Robolectric.buildService(TrackingService.class).create();
        ServiceDatagramEndpoint endpointA1 = null;
        ServiceDatagramEndpoint endpointA2 = null;
        ServiceDatagramEndpoint endpointB = null;
        try {
            TrackingService serviceA1 = controllerA1.get();
            TrackingService serviceB = controllerB.get();
            endpointA1 = installServiceDatagramEndpoint(
                    serviceA1, "ack-restart-a1", 8889, senderDatabaseNamespace);
            endpointB = installServiceDatagramEndpoint(
                    serviceB, "ack-restart-b", 8888, "ack-restart-receiver");
            setTestDeviceId(serviceA1, peerA);
            setTestDeviceId(serviceB, peerB);

            java.util.Map<String, java.net.InetSocketAddress> fixedRecipients = Collections.singletonMap(peerB,
                    new java.net.InetSocketAddress("127.0.0.1", 8888));
            assertTrue(endpointA1.store.enqueueWithRecipientSnapshot(messageId, peerA,
                    body, System.currentTimeMillis(), fixedRecipients));
            assertTrue(endpointA1.store.markAttempt(messageId, peerB, "127.0.0.1:8888", ""));
            Method packetBuilder = TrackingService.class.getDeclaredMethod(
                    "buildAuthenticatedLanChatPacket",
                    String.class, String.class, String.class, String.class);
            packetBuilder.setAccessible(true);
            byte[] immutablePacket = (byte[]) packetBuilder.invoke(
                    serviceA1, peerA, peerB, messageId, body);

            endpointA1.socket.send(new DatagramPacket(immutablePacket, immutablePacket.length,
                    InetAddress.getByName("127.0.0.1"), 8888));
            assertTrue(endpointA1.store.recordSuccessfulSendEndpoint(
                    messageId, peerB, "127.0.0.1:8888"));
            DatagramPacket firstMessage = receiveDatagram(endpointB.socket);
            serviceB.handleSecondaryLanRealtimePacket(endpointB.socket, firstMessage,
                    android.os.SystemClock.elapsedRealtime(), endpointB.context);
            DatagramPacket firstAck = receiveDatagram(endpointA1.socket);
            JSONObject firstAckEnvelope = LanP2pProtocol.decode(
                    firstAck.getData(), firstAck.getOffset(), firstAck.getLength(),
                    "your_private_secret_key");
            assertEquals("chat.ack", firstAckEnvelope.optString("type"));
            assertEquals(messageId, firstAckEnvelope.optString("message_id"));

            // Force the durable target update to fail after the ACK has reached A1.
            // The production handler must fail closed and leave the fixed target pending.
            endpointA1.store.getWritableDatabase().execSQL(
                    "CREATE TRIGGER fail_ack_ledger_commit BEFORE UPDATE OF status ON lan_outbox_targets "
                    + "WHEN OLD.message_id='" + messageId + "' "
                    + "BEGIN SELECT RAISE(ABORT, 'injected ACK ledger failure'); END");
            setTestDeviceId(serviceA1, peerA);
            serviceA1.handleSecondaryLanRealtimePacket(endpointA1.socket, firstAck,
                    android.os.SystemClock.elapsedRealtime(), endpointA1.context);
            Thread.sleep(300L);
            List<LanChatStore.Target> beforeRestart = endpointA1.store.loadTargets(messageId);
            assertEquals(1, beforeRestart.size());
            assertFalse("failed ACK ledger transaction must not confirm the target",
                    "acked".equals(beforeRestart.get(0).status));

            // Destroy sender Service and reopen the same durable Outbox namespace.
            endpointA1.retire();
            endpointA1 = null;
            controllerA1.destroy();
            controllerA1 = null;
            controllerA2 = Robolectric.buildService(TrackingService.class).create();
            TrackingService serviceA2 = controllerA2.get();
            endpointA2 = installServiceDatagramEndpoint(
                    serviceA2, "ack-restart-a2", 8889, senderDatabaseNamespace);
            setTestDeviceId(serviceA2, peerA);
            List<LanChatStore.Target> reopened = endpointA2.store.loadTargets(messageId);
            assertEquals("sender restart must preserve the exact fixed recipient", 1, reopened.size());
            assertEquals(peerB, reopened.get(0).peerId);
            assertFalse("sender restart must not invent an ACK after failed commit",
                    "acked".equals(reopened.get(0).status));

            // Retransmit identical bytes/message_id. B's durable Inbox deduplicates and re-ACKs.
            setTestDeviceId(serviceB, peerB);
            endpointA2.socket.send(new DatagramPacket(immutablePacket, immutablePacket.length,
                    InetAddress.getByName("127.0.0.1"), 8888));
            DatagramPacket duplicateMessage = receiveDatagram(endpointB.socket);
            serviceB.handleSecondaryLanRealtimePacket(endpointB.socket, duplicateMessage,
                    android.os.SystemClock.elapsedRealtime(), endpointB.context);
            DatagramPacket replayedAck = receiveDatagram(endpointA2.socket);
            JSONObject replayedEnvelope = LanP2pProtocol.decode(
                    replayedAck.getData(), replayedAck.getOffset(), replayedAck.getLength(),
                    "your_private_secret_key");
            assertEquals("receiver must re-ACK the durable duplicate", "chat.ack",
                    replayedEnvelope.optString("type"));
            assertEquals(messageId, replayedEnvelope.optString("message_id"));

            // Remove the injected failure only after the ACK is received, then run the
            // real authenticated ACK ingress and SQLite target mutation on the new sender.
            endpointA2.store.getWritableDatabase().execSQL("DROP TRIGGER IF EXISTS fail_ack_ledger_commit");
            setTestDeviceId(serviceA2, peerA);
            serviceA2.handleSecondaryLanRealtimePacket(endpointA2.socket, replayedAck,
                    android.os.SystemClock.elapsedRealtime(), endpointA2.context);
            awaitTargetStatus(endpointA2.store, messageId, peerB, "acked");

            android.database.Cursor inbox = endpointB.store.getReadableDatabase().rawQuery(
                    "SELECT COUNT(*),MAX(body) FROM lan_inbox "
                            + "WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?",
                    new String[]{"android:" + peerB, peerA, messageId});
            try {
                assertTrue(inbox.moveToFirst());
                assertEquals("ACK replay must not duplicate the receiver Inbox", 1, inbox.getInt(0));
                assertEquals(body, inbox.getString(1));
            } finally {
                inbox.close();
            }
            List<LanChatStore.Target> finalTargets = endpointA2.store.loadTargets(messageId);
            assertEquals(1, finalTargets.size());
            assertEquals(peerB, finalTargets.get(0).peerId);
            assertEquals("acked", finalTargets.get(0).status);
        } finally {
            if (endpointA1 != null) endpointA1.retire();
            if (endpointA2 != null) endpointA2.retire();
            if (endpointB != null) endpointB.retire();
            if (controllerA2 != null) controllerA2.destroy();
            if (controllerA1 != null) controllerA1.destroy();
            controllerB.destroy();
        }
    }

    @Test
    public void inboxProjectionCommitBeforeDisplayedMarkerSurvivesRestartIdempotently()
            throws Exception {
        final String peerA = "android-projection-restart-peer";
        final String peerB = "android-projection-restart-local";
        final String messageId = "projection-commit-gap-" + System.nanoTime();
        final String body = "history commit must not duplicate after marker failure";
        final String receiverDatabaseNamespace = "projection-restart-" + System.nanoTime();
        ServiceController<TrackingService> controllerB1 =
                Robolectric.buildService(TrackingService.class).create();
        ServiceController<TrackingService> controllerB2 = null;
        ServiceDatagramEndpoint endpointB1 = null;
        ServiceDatagramEndpoint endpointB2 = null;
        try {
            TrackingService serviceB1 = controllerB1.get();
            endpointB1 = installServiceDatagramEndpoint(
                    serviceB1, "projection-restart-b1", 8888, receiverDatabaseNamespace);
            setTestDeviceId(serviceB1, peerB);
            assertTrue(endpointB1.store.storeIncoming("android:" + peerB, peerA, messageId,
                    body, "Projection Peer", System.currentTimeMillis(), "12:34"));

            // The trigger aborts only the SQLite displayed marker, after the production
            // projection has successfully committed chat history and the stable-ID index.
            endpointB1.store.getWritableDatabase().execSQL(
                    "CREATE TRIGGER fail_inbox_display_marker BEFORE UPDATE OF displayed ON lan_inbox "
                    + "WHEN OLD.message_id='" + messageId + "' "
                    + "BEGIN SELECT RAISE(ABORT, 'injected displayed marker failure'); END");
            Method projection = TrackingService.class.getDeclaredMethod("projectUndisplayedLanChatInbox");
            projection.setAccessible(true);
            projection.invoke(serviceB1);

            android.content.SharedPreferences prefsB1 = serviceB1.getSharedPreferences(
                    "device_finder_prefs", android.content.Context.MODE_PRIVATE);
            String firstHistory = prefsB1.getString("chat_history", "");
            String firstIds = prefsB1.getString("lan_chat_received_message_ids", "");
            assertTrue("history must commit before the displayed marker update", firstHistory.contains(body));
            assertTrue("stable ID must commit with history", firstIds.contains(peerA + ":" + messageId));
            android.database.Cursor beforeRestart = endpointB1.store.getReadableDatabase().rawQuery(
                    "SELECT displayed FROM lan_inbox WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?",
                    new String[]{"android:" + peerB, peerA, messageId});
            try {
                assertTrue(beforeRestart.moveToFirst());
                assertEquals("injected failure must leave the durable row replayable",
                        0, beforeRestart.getInt(0));
            } finally {
                beforeRestart.close();
            }

            endpointB1.retire();
            endpointB1 = null;
            controllerB1.destroy();
            controllerB1 = null;
            controllerB2 = Robolectric.buildService(TrackingService.class).create();
            TrackingService serviceB2 = controllerB2.get();
            endpointB2 = installServiceDatagramEndpoint(
                    serviceB2, "projection-restart-b2", 8888, receiverDatabaseNamespace);
            setTestDeviceId(serviceB2, peerB);
            endpointB2.store.getWritableDatabase().execSQL(
                    "DROP TRIGGER IF EXISTS fail_inbox_display_marker");

            Method replayProjection = TrackingService.class.getDeclaredMethod(
                    "projectUndisplayedLanChatInbox");
            replayProjection.setAccessible(true);
            replayProjection.invoke(serviceB2);
            android.content.SharedPreferences prefsB2 = serviceB2.getSharedPreferences(
                    "device_finder_prefs", android.content.Context.MODE_PRIVATE);
            assertEquals("restart must not append the already-committed history a second time",
                    1, countOccurrences(prefsB2.getString("chat_history", ""), body));
            assertTrue("stable message ID must survive service restart",
                    prefsB2.getString("lan_chat_received_message_ids", "")
                            .contains(peerA + ":" + messageId));
            android.database.Cursor afterRestart = endpointB2.store.getReadableDatabase().rawQuery(
                    "SELECT COUNT(*),MIN(displayed),MAX(body) FROM lan_inbox "
                            + "WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?",
                    new String[]{"android:" + peerB, peerA, messageId});
            try {
                assertTrue(afterRestart.moveToFirst());
                assertEquals(1, afterRestart.getInt(0));
                assertEquals("replayed projection must finally commit displayed=1",
                        1, afterRestart.getInt(1));
                assertEquals(body, afterRestart.getString(2));
            } finally {
                afterRestart.close();
            }
        } finally {
            if (endpointB1 != null) endpointB1.retire();
            if (endpointB2 != null) endpointB2.retire();
            if (controllerB2 != null) controllerB2.destroy();
            if (controllerB1 != null) controllerB1.destroy();
        }
    }

    @Test
    public void delayedAckFromRetiredPathCannotConfirmFixedOutboxTarget() throws Exception {
        final String localPeer = "android-stale-ack-local";
        final String remotePeer = "android-stale-ack-remote";
        final String messageId = "retired-path-ack-" + System.nanoTime();
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        ServiceDatagramEndpoint endpoint = null;
        DatagramSocket remote = null;
        try {
            TrackingService service = controller.get();
            endpoint = installServiceDatagramEndpoint(
                    service, "retired-path-ack-test", 8888, "retired-path");
            setTestDeviceId(service, localPeer);
            java.util.Map<String, java.net.InetSocketAddress> fixedRecipients =
                    Collections.singletonMap(remotePeer,
                            new java.net.InetSocketAddress("127.0.0.1", 8887));
            assertTrue(endpoint.store.enqueueWithRecipientSnapshot(messageId, localPeer,
                    "must remain pending after stale ACK", System.currentTimeMillis(), fixedRecipients));
            assertTrue(endpoint.store.markAttempt(messageId, remotePeer, "127.0.0.1:8887", ""));
            assertTrue(endpoint.store.recordSuccessfulSendEndpoint(
                    messageId, remotePeer, "127.0.0.1:8887"));

            remote = new DatagramSocket(8887, InetAddress.getByName("127.0.0.1"));
            JSONObject ack = LanP2pProtocol.create(
                    "chat.ack", remotePeer, "android", "android-main");
            ack.put("target_peer_id", localPeer);
            ack.put("message_id", messageId);
            ack.put("status", "stored");
            byte[] ackBytes = LanP2pProtocol.encode(ack, "your_private_secret_key");
            remote.send(new DatagramPacket(ackBytes, ackBytes.length,
                    InetAddress.getByName("127.0.0.1"), 8888));
            DatagramPacket delayedAck = receiveDatagram(endpoint.socket);

            // The UDP packet was already received, but its handler is delayed until after
            // the old Path Owner/Lease is retired. No ingress receipt may be minted now.
            endpoint.owner.revoke();
            endpoint.runtime.remove(endpoint.lease);
            endpoint.lifecycle.reconcileCompletePlan(Collections.emptyList());
            assertFalse("retired Path context must no longer authorize ACK persistence",
                    endpoint.context.isCurrent());
            endpoint.socket.close();
            Method captureReceipt = TrackingService.class.getDeclaredMethod(
                    "captureLanChatAckIngressReceipt", String.class, String.class,
                    InetAddress.class, int.class, LanChatDispatchContext.class,
                    String.class, int.class);
            captureReceipt.setAccessible(true);
            Object staleReceipt = captureReceipt.invoke(service, messageId, remotePeer,
                    InetAddress.getByName("127.0.0.1"), 8887, endpoint.context, "chat.ack", -1);
            assertNull("retired ingress must not mint an ACK persistence receipt", staleReceipt);

            service.handleSecondaryLanRealtimePacket(
                    endpoint.socket, delayedAck, android.os.SystemClock.elapsedRealtime(),
                    endpoint.context);
            Method processAck = TrackingService.class.getDeclaredMethod(
                    "processAuthenticatedLanChatAck", String.class, String.class,
                    InetAddress.class, int.class, LanChatStore.class,
                    LanChatDispatchContext.class, long.class, boolean.class,
                    LanChatAckIngressReceipt.class);
            processAck.setAccessible(true);
            processAck.invoke(service, messageId, remotePeer, InetAddress.getByName("127.0.0.1"),
                    8887, endpoint.store, endpoint.context,
                    android.os.SystemClock.elapsedRealtime(), false, null);

            Object ackExecutorValue = field(service, "lanChatAckExecutor");
            assertTrue("ACK worker must be a ThreadPoolExecutor",
                    ackExecutorValue instanceof java.util.concurrent.ThreadPoolExecutor);
            java.util.concurrent.ThreadPoolExecutor ackExecutor =
                    (java.util.concurrent.ThreadPoolExecutor) ackExecutorValue;
            long idleDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2L);
            while (System.nanoTime() < idleDeadline
                    && (ackExecutor.getActiveCount() != 0 || !ackExecutor.getQueue().isEmpty())) {
                Thread.sleep(10L);
            }
            assertEquals("stale ACK worker must finish before state is inspected",
                    0, ackExecutor.getActiveCount());
            assertTrue(ackExecutor.getQueue().isEmpty());

            List<LanChatStore.Target> targets = endpoint.store.loadTargets(messageId);
            assertEquals(1, targets.size());
            assertEquals(remotePeer, targets.get(0).peerId);
            assertEquals(LanChatDeliveryState.TARGET_ATTEMPT_RESERVED, targets.get(0).status);
        } finally {
            if (remote != null) remote.close();
            if (endpoint != null) endpoint.retire();
            controller.destroy();
        }
    }


    @Test
    public void pathRefreshListenerReadyAutomaticallyResumesProductionOutboxToRealAck()
            throws Exception {
        final String peerA = "android-path-resume-a";
        final String peerB = "android-path-resume-b";
        final String messageId = "path-resume-e2e-" + System.nanoTime();
        final String body = "path refresh resumes the original durable Outbox message";
        final String secret = "your_private_secret_key";
        final SiteLocalAddressInfo local = findSiteLocalAddressInfo();
        final Inet4Address localAddress = local.address;
        final int firstPrefix = Math.min(local.prefixLength, 24);
        final int currentPrefix = firstPrefix + 1;
        ServiceController<RealPrimaryListenerService> controllerA =
                Robolectric.buildService(RealPrimaryListenerService.class).create();
        ServiceController<TrackingService> controllerB =
                Robolectric.buildService(TrackingService.class).create();
        ServiceDatagramEndpoint endpointB = null;
        try {
            RealPrimaryListenerService serviceA = controllerA.get();
            TrackingService serviceB = controllerB.get();
            Thread startupA = (Thread) field(serviceA, "startupThread");
            if (startupA != null) {
                startupA.interrupt();
                startupA.join(1000L);
            }

            LanPathLifecycle lifecycleA =
                    (LanPathLifecycle) field(serviceA, "lanPathLifecycle");
            LanChatListenerRuntime runtimeA =
                    (LanChatListenerRuntime) field(serviceA, "lanChatListenerRuntime");
            Method refresh = TrackingService.class.getDeclaredMethod(
                    "refreshLanChatListenerPathPlan", String.class,
                    LanTransferPathSet.class, android.net.Network.class);
            refresh.setAccessible(true);

            setTestDeviceId(serviceA, peerA);
            LanChatStore storeA = (LanChatStore) field(serviceA, "lanChatStore");
            java.util.Map<String, java.net.InetSocketAddress> frozenRecipients =
                    Collections.singletonMap(peerB,
                            new java.net.InetSocketAddress(localAddress, 8889));
            assertTrue("message must be durably queued before Listener readiness",
                    storeA.enqueueWithRecipientSnapshot(messageId, peerA, body,
                            System.currentTimeMillis(), frozenRecipients));
            for (int attempt = 1; attempt <= LanChatStore.MAX_AUTOMATIC_RETRY_ATTEMPTS; attempt++) {
                assertTrue("precondition: exhaust original fixed target retry budget " + attempt,
                        storeA.markAttempt(messageId, peerB,
                                localAddress.getHostAddress() + ":" + (8889 + attempt), ""));
            }
            assertTrue("exhausted target must wait for a Listener-ready recovery event",
                    storeA.loadPending(10).isEmpty());

            LanNetworkPath firstPath = LanNetworkPath.localInterfaceCandidate(
                    local.interfaceName, localAddress, firstPrefix,
                    broadcastForPrefix(localAddress, firstPrefix));
            LanTransferPathSet firstPlan = LanTransferPathSet.select(
                    Collections.emptyList(), Collections.singletonList(firstPath),
                    Collections.emptySet());
            refresh.invoke(serviceA, "integrated E2E initial path", firstPlan, null);
            assertTrue("initial production primary listener socket must be created",
                    serviceA.firstSocketCreated.await(3, TimeUnit.SECONDS));
            awaitPrimaryLease(runtimeA, firstPath.snapshotFingerprint());
            long firstDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3L);
            while ((field(serviceA, "rescueSocketRef") == null
                    || !((DatagramSocket) field(serviceA, "rescueSocketRef")).isBound())
                    && System.nanoTime() < firstDeadline) Thread.sleep(10L);
            DatagramSocket firstSocket =
                    (DatagramSocket) field(serviceA, "rescueSocketRef");
            assertNotNull(firstSocket);
            assertTrue(firstSocket.isBound());

            // The same interface identity receives a new address snapshot. Production
            // reconciliation must retire the old receive-loop Lease/socket and publish
            // a replacement before the Outbox retry can use the current route.
            LanNetworkPath currentPath = LanNetworkPath.localInterfaceCandidate(
                    local.interfaceName, localAddress, currentPrefix,
                    broadcastForPrefix(localAddress, currentPrefix));
            LanTransferPathSet currentPlan = LanTransferPathSet.select(
                    Collections.emptyList(), Collections.singletonList(currentPath),
                    Collections.emptySet());
            refresh.invoke(serviceA, "integrated E2E path refresh", currentPlan, null);
            assertTrue("replacement production listener socket must be created",
                    serviceA.secondSocketCreated.await(3, TimeUnit.SECONDS));
            awaitPrimaryLease(runtimeA, currentPath.snapshotFingerprint());
            long replacementDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3L);
            DatagramSocket senderSocket = null;
            while (System.nanoTime() < replacementDeadline) {
                Object current = field(serviceA, "rescueSocketRef");
                if (current instanceof DatagramSocket
                        && current != firstSocket
                        && ((DatagramSocket) current).isBound()
                        && runtimeA.get(currentPath.snapshotFingerprint()) != null) {
                    senderSocket = (DatagramSocket) current;
                    break;
                }
                Thread.sleep(10L);
            }
            assertNotNull("new Listener Lease must publish the replacement bound socket",
                    senderSocket);
            assertTrue("old listener socket must be retired", firstSocket.isClosed());
            assertEquals("snapshot-only address refresh must retain logical Path Generation",
                    lifecycleA.versionFor(firstPath.identity()),
                    lifecycleA.versionFor(currentPath.identity()));
            LanChatListenerRuntime.Lease senderLease =
                    runtimeA.get(currentPath.snapshotFingerprint());
            assertNotNull(senderLease);
            LanChatDispatchContext senderContext = LanChatDispatchContext.capture(
                    runtimeA, senderSocket, currentPath.snapshotFingerprint(),
                    senderLease.generation);
            assertNotNull("replacement listener must have a current ingress context", senderContext);

            // The receiver binds a distinct UDP port on the same real site-local interface;
            // both endpoints remain independent kernel sockets with no packet fabrication.
            endpointB = installServiceDatagramEndpoint(
                    serviceB, local.interfaceName, localAddress, firstPrefix,
                    8889, "path-resume-peer-b");
            endpointB.socket.setSoTimeout(7000);
            LanChatPathRegistry registryA =
                    (LanChatPathRegistry) field(serviceA, "lanChatPathRegistry");
            long verifiedAt = android.os.SystemClock.elapsedRealtime();
            registryA.recordVerifiedPeer(peerB, currentPath.snapshotFingerprint(),
                    new java.net.InetSocketAddress(localAddress, 8889),
                    verifiedAt, verifiedAt + 60000L, senderSocket, senderLease.generation);
            Method hasUsablePath = TrackingService.class.getDeclaredMethod("hasUsableWifiLanPath");
            hasUsablePath.setAccessible(true);
            assertTrue("refreshed production path must be usable for LAN dispatch",
                    (Boolean) hasUsablePath.invoke(serviceA));
            assertNotNull("refreshed path must authorize an exact current Peer Route Binding",
                    registryA.getFreshPeerRouteBinding(peerB,
                            currentPath.snapshotFingerprint(),
                            android.os.SystemClock.elapsedRealtime()));

            // No direct retry call here: only the production Listener-ready callback may
            // reopen the exhausted target and schedule the production Outbox executor.
            DatagramPacket delivered = receiveDatagram(endpointB.socket);
            JSONObject message = LanP2pProtocol.decode(delivered.getData(),
                    delivered.getOffset(), delivered.getLength(), secret);
            assertEquals("chat.message", message.optString("type"));
            assertEquals(messageId, message.optString("message_id"));
            assertEquals(peerA, message.optString("sender_peer_id"));
            assertEquals(peerB, message.optString("target_peer_id"));
            assertEquals(body, message.optString("body"));

            // Robolectric services share application preferences: switch identity only
            // while B handles the inbound packet, then restore A before its ACK worker runs.
            setTestDeviceId(serviceB, peerB);
            serviceB.handleSecondaryLanRealtimePacket(
                    endpointB.socket, delivered, android.os.SystemClock.elapsedRealtime(),
                    endpointB.context);
            Object receiverIoValue = field(serviceB, "lanChatIoExecutor");
            assertTrue("receiver must use the production bounded chat IO executor",
                    receiverIoValue instanceof java.util.concurrent.ThreadPoolExecutor);
            java.util.concurrent.ThreadPoolExecutor receiverIo =
                    (java.util.concurrent.ThreadPoolExecutor) receiverIoValue;
            long receiverDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3L);
            while (System.nanoTime() < receiverDeadline
                    && (receiverIo.getActiveCount() != 0 || !receiverIo.getQueue().isEmpty())) {
                Thread.sleep(10L);
            }
            assertEquals("receiver must finish durable Inbox and synchronous ACK dispatch",
                    0, receiverIo.getActiveCount());
            assertTrue("receiver chat IO queue must be drained before restoring sender identity",
                    receiverIo.getQueue().isEmpty());
            String ackTxMarker = "P2P chat.ack TX message=" + messageId;
            long ackTxDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2L);
            while (!FileLogger.getMemoryLogs().contains(ackTxMarker)
                    && System.nanoTime() < ackTxDeadline) Thread.sleep(10L);
            assertTrue("receiver must log the successful production ACK send before identity restore",
                    FileLogger.getMemoryLogs().contains(ackTxMarker));
            assertEquals("receiver identity must remain B through production ACK construction",
                    peerB, getUniqueDeviceIdForTest(serviceB));
            assertTrue("real refreshed primary listener must receive the production ACK",
                    ((TracingDatagramSocket) senderSocket).ackIngressCaptured.await(
                            3L, TimeUnit.SECONDS));
            setTestDeviceId(serviceA, peerA);
            assertEquals("sender identity must be restored before ACK handler executes",
                    peerA, getUniqueDeviceIdForTest(serviceA));
            ((TracingDatagramSocket) senderSocket).allowAckIngress.countDown();
            // The receiver's production handler persists Inbox before sending stored ACK.
            // The sender's real replacement primary receive loop must ingest and persist it.
            long ackDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(4L);
            List<LanChatStore.Target> targets = Collections.emptyList();
            while (System.nanoTime() < ackDeadline) {
                targets = storeA.loadTargets(messageId);
                if (!targets.isEmpty() && "acked".equals(targets.get(0).status)) break;
                Thread.sleep(10L);
            }
            if (targets.isEmpty() || !"acked".equals(targets.get(0).status)) {
                Object ackValue = field(serviceA, "lanChatAckExecutor");
                StringBuilder diagnostic = new StringBuilder("sender ACK not committed");
                diagnostic.append(" targets=");
                for (LanChatStore.Target target : targets) {
                    diagnostic.append("{peer=").append(target.peerId)
                            .append(",status=").append(target.status)
                            .append(",attempts=").append(target.attemptCount)
                            .append(",endpoint=").append(target.endpointIp).append(':')
                            .append(target.endpointPort).append('}');
                }
                Thread senderListenerThread = (Thread) field(serviceA, "rescueListenerThread");
                diagnostic.append(" senderContextCurrent=").append(senderContext.isCurrent())
                        .append(" senderLeaseCurrent=").append(runtimeA.isCurrent(senderLease))
                        .append(" routeCurrent=").append(registryA.getFreshPeerRouteBinding(peerB,
                                currentPath.snapshotFingerprint(),
                                android.os.SystemClock.elapsedRealtime()) != null)
                        .append(" senderListenerAlive=")
                        .append(senderListenerThread != null && senderListenerThread.isAlive())
                        .append(" isListening=").append(booleanField(serviceA, "isListeningForRescue"))
                        .append(" senderDeviceId=").append(getUniqueDeviceIdForTest(serviceA))
                        .append(" firstSocketClosed=").append(firstSocket.isClosed())
                        .append(" senderSocket=").append(senderSocket.getLocalSocketAddress())
                        .append(" senderSocketClosed=").append(senderSocket.isClosed())
                        .append(" receiverSocket=").append(endpointB.socket.getLocalSocketAddress());
                if (senderSocket instanceof TracingDatagramSocket) {
                    TracingDatagramSocket traced = (TracingDatagramSocket) senderSocket;
                    diagnostic.append(" receiveTrace{count=").append(traced.receiveCount.get())
                            .append(",lastSource=").append(traced.lastSource).append(':')
                            .append(traced.lastSourcePort).append(",lastLength=")
                            .append(traced.lastLength).append('}');
                }
                if (ackValue instanceof java.util.concurrent.ThreadPoolExecutor) {
                    java.util.concurrent.ThreadPoolExecutor ackExecutor =
                            (java.util.concurrent.ThreadPoolExecutor) ackValue;
                    diagnostic.append(" ackExecutor{active=").append(ackExecutor.getActiveCount())
                            .append(",queued=").append(ackExecutor.getQueue().size())
                            .append(",completed=").append(ackExecutor.getCompletedTaskCount()).append('}');
                }
                android.database.Cursor receiverInbox = endpointB.store.getReadableDatabase().rawQuery(
                        "SELECT COUNT(*) FROM lan_inbox WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?",
                        new String[]{"android:" + peerB, peerA, messageId});
                try {
                    diagnostic.append(" receiverInboxRows=")
                            .append(receiverInbox.moveToFirst() ? receiverInbox.getInt(0) : -1);
                } finally {
                    receiverInbox.close();
                }
                String memoryLogs = FileLogger.getMemoryLogs();
                for (String logLine : memoryLogs.split("\\n")) {
                    if (logLine.contains(messageId)) diagnostic.append(" log{").append(logLine).append('}');
                }
                System.err.println("PATH_REFRESH_ACK_DIAGNOSTIC " + diagnostic);
                throw new AssertionError(diagnostic.toString());
            }

            // Preserve the single fixed target and inspect the durable receiver Inbox.
            targets = storeA.loadTargets(messageId);
            assertEquals("path recovery must not expand the frozen recipient set",
                    1, targets.size());
            assertEquals(peerB, targets.get(0).peerId);
            assertEquals("acked", targets.get(0).status);
            assertTrue("production retry executor must persist a real send attempt",
                    targets.get(0).attemptCount >= 1);
            android.database.Cursor inbox = endpointB.store.getReadableDatabase().rawQuery(
                    "SELECT COUNT(*),MAX(body) FROM lan_inbox "
                            + "WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?",
                    new String[]{"android:" + peerB, peerA, messageId});
            try {
                assertTrue(inbox.moveToFirst());
                assertEquals(1, inbox.getInt(0));
                assertEquals(body, inbox.getString(1));
            } finally {
                inbox.close();
            }
            assertTrue("the current listener ingress context must remain valid through ACK",
                    senderContext.isCurrent());
        } finally {
            if (endpointB != null) endpointB.retire();
            controllerA.destroy();
            controllerB.destroy();
        }
    }

package com.example.devicefinder;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import android.location.LocationListener;
import android.net.ConnectivityManager;
import org.robolectric.shadows.ShadowNetwork;
import android.net.NetworkCapabilities;
import android.net.LinkProperties;
import android.net.Network;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import java.util.concurrent.atomic.AtomicBoolean;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.SocketTimeoutException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TrackingServiceLifecycleTest {
    /** A controllable unbound UDP socket that exercises the real primary receive loop. */
    static final class TracingDatagramSocket extends DatagramSocket {
        final java.util.concurrent.atomic.AtomicInteger receiveCount =
                new java.util.concurrent.atomic.AtomicInteger();
        final CountDownLatch ackIngressCaptured = new CountDownLatch(1);
        final CountDownLatch allowAckIngress = new CountDownLatch(1);
        volatile String lastSource = "";
        volatile int lastSourcePort = -1;
        volatile int lastLength = -1;

        TracingDatagramSocket() throws java.net.SocketException {
            super((java.net.SocketAddress) null);
        }

        @Override public void receive(DatagramPacket packet) throws java.io.IOException {
            super.receive(packet);
            receiveCount.incrementAndGet();
            lastSource = packet.getAddress() == null ? "" : packet.getAddress().getHostAddress();
            lastSourcePort = packet.getPort();
            lastLength = packet.getLength();
            try {
                JSONObject envelope = LanP2pProtocol.decode(packet.getData(), packet.getOffset(),
                        packet.getLength(), "your_private_secret_key");
                if ("chat.ack".equals(envelope.optString("type"))) {
                    ackIngressCaptured.countDown();
                    // Robolectric Services share one application SharedPreferences file.
                    // Hold only the real ACK ingress until the test restores sender A's ID.
                    if (!allowAckIngress.await(5L, TimeUnit.SECONDS)) {
                        throw new java.net.SocketTimeoutException(
                                "test did not release authenticated ACK ingress");
                    }
                }
            } catch (java.net.SocketTimeoutException timeout) {
                throw timeout;
            } catch (Exception notAuthenticatedChatAck) {
                // Other authenticated packet types continue through the production loop.
            }
        }
    }

    /** Real socket seam: production listener bind/Lease/receive loop remain active. */
    public static class RealPrimaryListenerService extends TrackingService {
        final java.util.concurrent.CopyOnWriteArrayList<DatagramSocket> sockets =
                new java.util.concurrent.CopyOnWriteArrayList<>();
        final CountDownLatch firstSocketCreated = new CountDownLatch(1);
        final CountDownLatch secondSocketCreated = new CountDownLatch(1);

        @Override
        DatagramSocket createPrimaryListenerSocket() throws java.net.SocketException {
            DatagramSocket socket = new TracingDatagramSocket();
            sockets.add(socket);
            if (sockets.size() == 1) firstSocketCreated.countDown();
            if (sockets.size() == 2) secondSocketCreated.countDown();
            return socket;
        }
    }

    public static class DelayedPrimaryCleanupService extends TrackingService {
        final java.util.concurrent.CopyOnWriteArrayList<ControlledDatagramSocket> sockets =
                new java.util.concurrent.CopyOnWriteArrayList<>();
        final CountDownLatch firstSocketCreated = new CountDownLatch(1);
        final CountDownLatch secondSocketCreated = new CountDownLatch(1);
        final CountDownLatch oldFinallyEntered = new CountDownLatch(1);
        final CountDownLatch releaseOldFinally = new CountDownLatch(1);
        private final java.util.concurrent.atomic.AtomicBoolean delayFirstCleanup =
                new java.util.concurrent.atomic.AtomicBoolean(true);

        @Override
        DatagramSocket createPrimaryListenerSocket() throws java.net.SocketException {
            ControlledDatagramSocket socket = new ControlledDatagramSocket();
            sockets.add(socket);
            if (sockets.size() == 1) firstSocketCreated.countDown();
            if (sockets.size() == 2) secondSocketCreated.countDown();
            return socket;
        }

        @Override
        void onPrimaryListenerAfterCleanupBeforeRetry(LanChatListenerInstance instance) {
            if (delayFirstCleanup.compareAndSet(true, false)) {
                oldFinallyEntered.countDown();
                try { releaseOldFinally.await(10, TimeUnit.SECONDS); }
                catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                }
            }
        }
    }

    public static class ControlledPrimaryListenerService extends TrackingService {
        final java.util.concurrent.CopyOnWriteArrayList<ControlledDatagramSocket> sockets =
                new java.util.concurrent.CopyOnWriteArrayList<>();
        final CountDownLatch firstSocketCreated = new CountDownLatch(1);
        final CountDownLatch secondSocketCreated = new CountDownLatch(1);

        @Override
        DatagramSocket createPrimaryListenerSocket() throws java.net.SocketException {
            ControlledDatagramSocket socket = new ControlledDatagramSocket();
            sockets.add(socket);
            if (sockets.size() == 1) firstSocketCreated.countDown();
            if (sockets.size() == 2) secondSocketCreated.countDown();
            return socket;
        }
    }

    static class ControlledDatagramSocket extends DatagramSocket {
        private final CountDownLatch closed = new CountDownLatch(1);
        private volatile boolean bound;
        private volatile InetAddress localAddress;
        private volatile int localPort = -1;

        ControlledDatagramSocket() throws java.net.SocketException {
            super((java.net.SocketAddress) null);
        }
        @Override public void bind(java.net.SocketAddress address) throws java.net.SocketException {
            if (!(address instanceof java.net.InetSocketAddress))
                throw new java.net.SocketException("unexpected bind address");
            java.net.InetSocketAddress inet = (java.net.InetSocketAddress) address;
            localAddress = inet.getAddress();
            localPort = inet.getPort();
            bound = true;
        }
        @Override public boolean isBound() { return bound; }
        @Override public InetAddress getLocalAddress() {
            return localAddress == null ? InetAddress.getLoopbackAddress() : localAddress;
        }
        @Override public int getLocalPort() { return localPort; }
        @Override public void setReuseAddress(boolean value) {}
        @Override public void setBroadcast(boolean value) {}
        @Override public void setSoTimeout(int timeout) {}
        @Override public void receive(DatagramPacket packet) throws java.io.IOException {
            try { closed.await(); }
            catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new java.net.SocketException("controlled receive interrupted");
            }
            throw new java.net.SocketException("controlled socket closed");
        }
        @Override public void close() {
            super.close();
            closed.countDown();
        }
    }

    public static class FailOnceBindPrimaryListenerService extends TrackingService {
        final java.util.concurrent.CopyOnWriteArrayList<ControlledDatagramSocket> sockets =
                new java.util.concurrent.CopyOnWriteArrayList<>();
        final CountDownLatch firstSocketCreated = new CountDownLatch(1);
        final CountDownLatch secondSocketCreated = new CountDownLatch(1);
        final CountDownLatch firstCleanupComplete = new CountDownLatch(1);
        final CountDownLatch allowRetryScheduling = new CountDownLatch(1);

        @Override
        void onPrimaryListenerAfterCleanupBeforeRetry(LanChatListenerInstance instance) {
            if (firstCleanupComplete.getCount() != 0) {
                firstCleanupComplete.countDown();
                try { allowRetryScheduling.await(10, TimeUnit.SECONDS); }
                catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                }
            }
        }

        @Override
        DatagramSocket createPrimaryListenerSocket() throws java.net.SocketException {
            ControlledDatagramSocket socket = sockets.isEmpty()
                    ? new FailFirstBindDatagramSocket() : new ControlledDatagramSocket();
            sockets.add(socket);
            if (sockets.size() == 1) firstSocketCreated.countDown();
            if (sockets.size() == 2) secondSocketCreated.countDown();
            return socket;
        }
    }

    private static final class FailFirstBindDatagramSocket extends ControlledDatagramSocket {
        private boolean failed;
        FailFirstBindDatagramSocket() throws java.net.SocketException { super(); }
        @Override public void bind(java.net.SocketAddress address) throws java.net.SocketException {
            if (!failed) {
                failed = true;
                throw new java.net.BindException("deterministic first bind failure");
            }
            super.bind(address);
        }
    }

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
            while (release != null && release.getCount() > 0L) {
                try {
                    release.await();
                } catch (InterruptedException expectedDuringDestroy) {
                    if (interrupted != null) interrupted.countDown();
                }
            }
            super.handleSecondaryLanRealtimePacket(
                    socket, packet, packetReceivedAtElapsedMs, ingressContext);
        }
    }


    public static class BlockingPersistSecondaryListenerService extends TrackingService {
        static volatile CountDownLatch persistEntered;
        static volatile CountDownLatch allowPersist;
        static volatile CountDownLatch persistCompleted;
        static volatile boolean persisted;

        @Override
        boolean persistIncomingLanChat(String senderId, String messageId, String body,
                String displayName) {
            CountDownLatch entered = persistEntered;
            CountDownLatch release = allowPersist;
            CountDownLatch completed = persistCompleted;
            if (entered != null) entered.countDown();
            while (release != null && release.getCount() > 0L) {
                try {
                    release.await();
                } catch (InterruptedException unexpected) {
                    Thread.currentThread().interrupt();
                    if (completed != null) completed.countDown();
                    return false;
                }
            }
            boolean stored = super.persistIncomingLanChat(senderId, messageId, body, displayName);
            persisted = stored;
            if (completed != null) completed.countDown();
            return stored;
        }
    }

    public static class FailFirstPersistSecondaryListenerService extends TrackingService {
        static volatile java.util.concurrent.atomic.AtomicBoolean failFirst;
        static volatile CountDownLatch persistAttempted;

        @Override
        boolean persistIncomingLanChat(String senderId, String messageId, String body,
                String displayName) {
            java.util.concurrent.atomic.AtomicBoolean failure = failFirst;
            if (failure != null && failure.compareAndSet(true, false)) {
                CountDownLatch attempted = persistAttempted;
                if (attempted != null) attempted.countDown();
                return false;
            }
            return super.persistIncomingLanChat(senderId, messageId, body, displayName);
        }
    }

    public static class BlockingFragmentAdvanceService extends TrackingService {
        static volatile CountDownLatch continuationExecuteEntered;
        static volatile CountDownLatch allowContinuationExecute;
        static volatile CountDownLatch continuationRejected;

        @Override
        void executeLanChatFragmentAdvance(Runnable task) {
            CountDownLatch entered = continuationExecuteEntered;
            CountDownLatch release = allowContinuationExecute;
            CountDownLatch rejectedLatch = continuationRejected;
            if (entered != null) entered.countDown();
            if (release != null) {
                try {
                    release.await();
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException("test continuation barrier interrupted", interrupted);
                }
            }
            try {
                super.executeLanChatFragmentAdvance(task);
            } catch (java.util.concurrent.RejectedExecutionException rejected) {
                if (rejectedLatch != null) rejectedLatch.countDown();
                throw rejected;
            }
        }
    }

    private static int countOccurrences(String value, String needle) {
        if (value == null || needle == null || needle.isEmpty()) return 0;
        int count = 0;
        int offset = 0;
        while ((offset = value.indexOf(needle, offset)) >= 0) {
            count++;
            offset += needle.length();
        }
        return count;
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

    private static Object staticField(Class<?> type, String name) throws Exception {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(null);
    }

    private static Object trackingField(TrackingService service, String name) throws Exception {
        Field field = TrackingService.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(service);
    }

    private static void setStaticField(Class<?> type, String name, Object value) throws Exception {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        field.set(null, value);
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


    public static class StartupStageFaultInjectionService extends TrackingService {
        volatile String failAtStage;
        final CountDownLatch injectedFailure = new CountDownLatch(1);
        final java.util.concurrent.atomic.AtomicBoolean failOnlyOnce =
                new java.util.concurrent.atomic.AtomicBoolean(true);

        @Override
        void onStartupStageTransition(String stage) {
            if (stage != null && stage.equals(failAtStage)
                    && failOnlyOnce.compareAndSet(true, false)) {
                injectedFailure.countDown();
                throw new IllegalStateException("injected startup failure at " + stage);
            }
        }
    }

    @Test
    public void startupReadyBelongsToItsServiceInstanceAndIsClearedOnDestroy() throws Exception {
        TrackingService first = new TrackingService();
        TrackingService second = new TrackingService();
        Field readyField = declaredField(first, "startupReady");

        assertFalse("startup READY must be instance-scoped, not process-global",
                java.lang.reflect.Modifier.isStatic(readyField.getModifiers()));
        setField(first, "startupReady", true);
        assertTrue("first Service instance should retain its own READY state",
                booleanField(first, "startupReady"));
        assertFalse("a separate Service instance must not inherit another instance's READY state",
                booleanField(second, "startupReady"));

        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService active = controller.get();
        Thread startup = (Thread) field(active, "startupThread");
        if (startup != null) {
            startup.interrupt();
            startup.join(1000L);
        }
        setField(active, "startupReady", true);
        controller.destroy();
        assertFalse("destroyed Service must not remain READY",
                booleanField(active, "startupReady"));
    }

    @Test
    public void startupReadyRequiresSuccessfulForegroundPromotion() throws Exception {
        TrackingService service = new TrackingService();
        java.lang.reflect.Method requireForeground = TrackingService.class.getDeclaredMethod(
                "requireForegroundPromotionForStartupReady");
        requireForeground.setAccessible(true);

        setField(service, "isForegroundStarted", false);
        try {
            requireForeground.invoke(service);
            assertTrue("startup must stop before watchdog/READY when both foreground promotion attempts failed", false);
        } catch (java.lang.reflect.InvocationTargetException expected) {
            assertTrue(expected.getCause() instanceof IllegalStateException);
        }
        assertFalse("failed foreground promotion must leave Service not READY",
                booleanField(service, "startupReady"));

        setField(service, "isForegroundStarted", true);
        requireForeground.invoke(service);
        assertFalse("the prerequisite check itself must not publish READY",
                booleanField(service, "startupReady"));
    }

    @Test
    public void listenerSelfCheckDoesNotTrustTheRunningFlagAlone() throws Exception {
        TrackingService service = new TrackingService();
        setField(service, "isListeningForRescue", true);
        java.lang.reflect.Method healthy = TrackingService.class.getDeclaredMethod(
                "isPrimaryLanListenerHealthy");
        healthy.setAccessible(true);
        assertFalse("running flag without a live socket/thread/Lease is not healthy",
                (Boolean) healthy.invoke(service));

        java.lang.reflect.Method status = TrackingService.class.getDeclaredMethod(
                "getLanListenerSelfCheckStatus");
        status.setAccessible(true);
        assertEquals("no valid LAN Path must be reported as unavailable, not READY",
                "不可用（无有效 LAN Path）", status.invoke(service));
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
    public void snapshotOnlyRefreshRetiresTheActualPrimaryServiceLease() throws Exception {
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService service = controller.get();
        DatagramSocket socket = null;
        try {
            LanPathLifecycle lifecycle = (LanPathLifecycle) field(service, "lanPathLifecycle");
            LanDispatchGate gate = (LanDispatchGate) field(service, "lanDispatchGate");
            LanChatListenerRuntime runtime =
                    (LanChatListenerRuntime) field(service, "lanChatListenerRuntime");
            java.lang.reflect.Method refresh = TrackingService.class.getDeclaredMethod(
                    "refreshLanChatListenerPathPlan", String.class,
                    LanTransferPathSet.class, android.net.Network.class);
            refresh.setAccessible(true);

            LanNetworkPath initial = LanNetworkPath.localInterfaceCandidate("wlan0",
                    (Inet4Address) InetAddress.getByName("192.168.44.2"), 24,
                    (Inet4Address) InetAddress.getByName("192.168.44.255"));
            LanTransferPathSet initialSet = LanTransferPathSet.select(Collections.emptyList(),
                    Collections.singletonList(initial), Collections.emptySet());

            // Mark the listener as already running so this test exercises reconciliation,
            // not asynchronous startup/bind against Robolectric's synthetic interfaces.
            setField(service, "isListeningForRescue", true);
            refresh.invoke(service, "test initial plan", initialSet, null);
            LanPathVersion version = lifecycle.versionFor(initial.identity());
            assertNotNull(version);

            LanPathResourceOwner owner = new LanPathResourceOwner(version, lifecycle);
            long serviceGeneration =
                    ((java.util.concurrent.atomic.AtomicLong) field(service, "lanSocketGeneration")).get();
            LanChatListenerInstance instance = new LanChatListenerInstance(
                    initial.snapshotFingerprint(), version, serviceGeneration, owner);
            socket = new DatagramSocket(0, InetAddress.getByName("127.0.0.1"));
            assertTrue(instance.attachSocket(socket));
            assertTrue(runtime.installInstance(instance));
            LanChatListenerRuntime.Lease lease = runtime.register(
                    initial.snapshotFingerprint(), socket, version, owner);
            LanChatDispatchContext oldContext = LanChatDispatchContext.capture(
                    runtime, socket, initial.snapshotFingerprint(), lease.generation);
            assertNotNull(oldContext);
            setField(service, "activeLanChatListenerInstance", instance);
            setField(service, "rescueSocketRef", socket);
            setField(service, "rescueSocketPathFingerprint", initial.snapshotFingerprint());

            // Replaying the exact same complete snapshot must not restart the live resource.
            refresh.invoke(service, "test stable plan", initialSet, null);
            LanChatListenerRuntime.Lease stableLease = runtime.get(initial.snapshotFingerprint());
            assertNotNull("stable snapshot must preserve the published Lease", stableLease);
            // Stress the complete production reconciliation entry point, not just the filter.
            for (int i = 0; i < 1000; i++) {
                refresh.invoke(service, "stable pressure iteration " + i, initialSet, null);
            }
            assertSame("identical snapshots must not replace the Listener Lease",
                    stableLease, runtime.get(initial.snapshotFingerprint()));
            assertTrue("stable snapshot must preserve the active owner", owner.isActive());
            assertTrue("stable snapshot must preserve the bound socket", !socket.isClosed());
            assertTrue(oldContext.isCurrent());
            assertEquals(serviceGeneration,
                    ((java.util.concurrent.atomic.AtomicLong) field(service, "lanSocketGeneration")).get());

            LanNetworkPath changed = LanNetworkPath.localInterfaceCandidate("wlan0",
                    (Inet4Address) InetAddress.getByName("192.168.45.2"), 24,
                    (Inet4Address) InetAddress.getByName("192.168.45.255"));
            LanTransferPathSet changedSet = LanTransferPathSet.select(Collections.emptyList(),
                    Collections.singletonList(changed), Collections.emptySet());
            refresh.invoke(service, "test snapshot-only change", changedSet, null);

            assertEquals("Snapshot-only update must preserve Path Generation", version,
                    lifecycle.versionFor(changed.identity()));
            assertFalse("service coordinator must revoke the old Resource Owner", owner.isActive());
            assertTrue("service coordinator must close the retired primary Socket", socket.isClosed());
            assertFalse("captured old Dispatch Context must be rejected", oldContext.isCurrent());
            assertNull("old Lease must be removed from the production Runtime",
                    runtime.get(initial.snapshotFingerprint()));
            assertEquals(serviceGeneration + 1L,
                    ((java.util.concurrent.atomic.AtomicLong) field(service, "lanSocketGeneration")).get());
        } finally {
            if (socket != null && !socket.isClosed()) socket.close();
            controller.destroy();
        }
    }

    @Test
    public void delayedOldPrimaryFinallyCannotRevokeReplacementSnapshotLease() throws Exception {
        ServiceController<DelayedPrimaryCleanupService> controller =
                Robolectric.buildService(DelayedPrimaryCleanupService.class).create();
        DelayedPrimaryCleanupService service = controller.get();
        try {
            LanChatListenerRuntime runtime =
                    (LanChatListenerRuntime) field(service, "lanChatListenerRuntime");
            LanPathLifecycle lifecycle = (LanPathLifecycle) field(service, "lanPathLifecycle");
            Method refresh = TrackingService.class.getDeclaredMethod(
                    "refreshLanChatListenerPathPlan", String.class,
                    LanTransferPathSet.class, Network.class);
            refresh.setAccessible(true);
            LanNetworkPath initial = LanNetworkPath.localInterfaceCandidate("wlan0",
                    (Inet4Address) InetAddress.getByName("192.168.56.2"), 24,
                    (Inet4Address) InetAddress.getByName("192.168.56.255"));
            LanTransferPathSet initialSet = LanTransferPathSet.select(Collections.emptyList(),
                    Collections.singletonList(initial), Collections.emptySet());
            refresh.invoke(service, "initial primary before delayed cleanup", initialSet, null);
            assertTrue(service.firstSocketCreated.await(3, TimeUnit.SECONDS));
            ControlledDatagramSocket oldSocket = service.sockets.get(0);
            awaitPrimaryLease(runtime, initial.snapshotFingerprint());
            LanChatListenerRuntime.Lease oldLease = runtime.get(initial.snapshotFingerprint());
            assertNotNull(oldLease);

            LanNetworkPath replacement = LanNetworkPath.localInterfaceCandidate("wlan0",
                    (Inet4Address) InetAddress.getByName("192.168.57.2"), 24,
                    (Inet4Address) InetAddress.getByName("192.168.57.255"));
            LanTransferPathSet replacementSet = LanTransferPathSet.select(Collections.emptyList(),
                    Collections.singletonList(replacement), Collections.emptySet());
            refresh.invoke(service, "replacement snapshot while old finally is delayed",
                    replacementSet, null);
            assertTrue("old listener must enter its delayed finally",
                    service.oldFinallyEntered.await(3, TimeUnit.SECONDS));
            assertTrue("old socket should be closed before its delayed cleanup resumes",
                    oldSocket.isClosed());

            assertNull("old Lease must be retired before replacement publication",
                    runtime.get(initial.snapshotFingerprint()));
            assertFalse("old listener owner must be cleared before the handoff seam",
                    (Boolean) field(service, "isListeningForRescue"));

            // The old finally is paused after its own cleanup. Deliver the current path
            // event now that the previous listener owner is retired, then let the replacement
            // publish while the old finally tail is delayed.
            refresh.invoke(service, "replacement path event after old owner cleanup",
                    replacementSet, null);
            assertTrue("replacement listener must start while old finally tail is delayed",
                    service.secondSocketCreated.await(5, TimeUnit.SECONDS));
            ControlledDatagramSocket newSocket = service.sockets.get(1);
            awaitPrimaryLease(runtime, replacement.snapshotFingerprint());
            LanChatListenerRuntime.Lease newLease = runtime.get(replacement.snapshotFingerprint());
            assertNotNull(newLease);
            assertTrue("replacement must publish a distinct Lease", oldLease != newLease);
            assertTrue(newSocket.isBound());
            assertFalse(newSocket.isClosed());
            assertTrue(lifecycle.isCurrent(newLease.pathVersion));
            assertEquals(1, runtime.listenerCount());

            service.releaseOldFinally.countDown();
            Thread.sleep(100L);
            assertNull("old finally must not resurrect its retired Snapshot Lease",
                    runtime.get(initial.snapshotFingerprint()));
            assertSame("new Lease identity must survive delayed old finally tail", newLease,
                    runtime.get(replacement.snapshotFingerprint()));
            assertTrue("new socket must remain open after old finally tail", !newSocket.isClosed());
            assertTrue("new Lease must remain current", runtime.isCurrent(newLease));
            assertEquals("only the replacement Lease remains", 1, runtime.listenerCount());

            refresh.invoke(service, "stable duplicate replacement snapshot", replacementSet, null);
            Thread.sleep(150L);
            assertEquals("stable Snapshot must not churn sockets", 2, service.sockets.size());
            assertSame(newLease, runtime.get(replacement.snapshotFingerprint()));
        } finally {
            service.releaseOldFinally.countDown();
            controller.destroy();
        }
    }

    @Test
    public void validNetworkEventWakesPrimaryListenerAfterBindFailureWithoutPublishingFailedLease()
            throws Exception {
        ServiceController<FailOnceBindPrimaryListenerService> controller =
                Robolectric.buildService(FailOnceBindPrimaryListenerService.class).create();
        FailOnceBindPrimaryListenerService service = controller.get();
        try {
            LanChatListenerRuntime runtime =
                    (LanChatListenerRuntime) field(service, "lanChatListenerRuntime");
            LanPathLifecycle lifecycle =
                    (LanPathLifecycle) field(service, "lanPathLifecycle");
            Method refresh = TrackingService.class.getDeclaredMethod(
                    "refreshLanChatListenerPathPlan", String.class,
                    LanTransferPathSet.class, Network.class);
            refresh.setAccessible(true);
            LanNetworkPath path = LanNetworkPath.localInterfaceCandidate("wlan0",
                    (Inet4Address) InetAddress.getByName("192.168.54.2"), 24,
                    (Inet4Address) InetAddress.getByName("192.168.54.255"));
            LanTransferPathSet completeSet = LanTransferPathSet.select(Collections.emptyList(),
                    Collections.singletonList(path), Collections.emptySet());

            refresh.invoke(service, "initial path before forced bind failure", completeSet, null);
            assertTrue(service.firstSocketCreated.await(3, TimeUnit.SECONDS));
            assertTrue("bind failure must complete cleanup before retry scheduling",
                    service.firstCleanupComplete.await(5, TimeUnit.SECONDS));
            assertFalse("failed listener must leave the running state",
                    (Boolean) field(service, "isListeningForRescue"));
            assertNull("a socket whose Network/path bind failed must never publish a Lease",
                    runtime.get(path.snapshotFingerprint()));
            assertEquals("failed bind must not leave a Runtime Lease", 0, runtime.listenerCount());
            assertEquals("the first socket must have been closed after bind failure",
                    true, service.sockets.get(0).isClosed());

            // A subsequent valid Network/Path event with the same complete topology is a
            // recovery signal. It must not wait for the pending exponential retry timer.
            refresh.invoke(service, "valid path event after listener bind failure", completeSet, null);
            assertTrue("new path event must start a replacement primary socket promptly",
                    service.secondSocketCreated.await(5, TimeUnit.SECONDS));
            service.allowRetryScheduling.countDown();
            awaitPrimaryLease(runtime, path.snapshotFingerprint());
            assertTrue("replacement socket must be successfully bound",
                    service.sockets.get(1).isBound());
            assertEquals("only the replacement Listener Lease may be published",
                    1, runtime.listenerCount());
            assertNotNull(lifecycle.versionFor(path.identity()));
        } finally {
            controller.destroy();
        }
    }

    @Test
    public void snapshotOnlyRefreshRunsRealPrimaryListenerHandoff() throws Exception {
        ServiceController<ControlledPrimaryListenerService> controller =
                Robolectric.buildService(ControlledPrimaryListenerService.class).create();
        ControlledPrimaryListenerService service = controller.get();
        try {
            LanChatListenerRuntime runtime =
                    (LanChatListenerRuntime) field(service, "lanChatListenerRuntime");
            LanPathLifecycle lifecycle = (LanPathLifecycle) field(service, "lanPathLifecycle");
            java.lang.reflect.Method refresh = TrackingService.class.getDeclaredMethod(
                    "refreshLanChatListenerPathPlan", String.class,
                    LanTransferPathSet.class, android.net.Network.class);
            refresh.setAccessible(true);
            LanNetworkPath initial = LanNetworkPath.localInterfaceCandidate("wlan0",
                    (Inet4Address) InetAddress.getByName("192.168.44.2"), 24,
                    (Inet4Address) InetAddress.getByName("192.168.44.255"));
            LanTransferPathSet initialSet = LanTransferPathSet.select(Collections.emptyList(),
                    Collections.singletonList(initial), Collections.emptySet());
            refresh.invoke(service, "controlled initial listener", initialSet, null);

            assertTrue("production coordinator must create the initial listener socket",
                    service.firstSocketCreated.await(3, TimeUnit.SECONDS));
            ControlledDatagramSocket first = service.sockets.get(0);
            awaitPrimaryLease(runtime, initial.snapshotFingerprint());
            LanPathVersion originalVersion = lifecycle.versionFor(initial.identity());
            assertNotNull(originalVersion);
            assertTrue("first receive loop must own a bound socket", first.isBound());
            assertFalse(first.isClosed());

            LanNetworkPath changed = LanNetworkPath.localInterfaceCandidate("wlan0",
                    (Inet4Address) InetAddress.getByName("192.168.45.2"), 24,
                    (Inet4Address) InetAddress.getByName("192.168.45.255"));
            LanTransferPathSet changedSet = LanTransferPathSet.select(Collections.emptyList(),
                    Collections.singletonList(changed), Collections.emptySet());
            refresh.invoke(service, "controlled snapshot-only refresh", changedSet, null);

            assertTrue("old receive socket must close and unwind its receive loop", first.isClosed());
            assertTrue("old receive-loop finally must start a replacement listener",
                    service.secondSocketCreated.await(3, TimeUnit.SECONDS));
            ControlledDatagramSocket second = service.sockets.get(1);
            awaitPrimaryLease(runtime, changed.snapshotFingerprint());
            assertNull("old Snapshot Lease must be gone", runtime.get(initial.snapshotFingerprint()));
            assertTrue("replacement listener must publish a bound socket", second.isBound());
            assertFalse(second.isClosed());
            assertEquals("Snapshot-only refresh must retain logical Path Generation",
                    originalVersion, lifecycle.versionFor(changed.identity()));
            assertEquals("only one primary receive-loop Lease may remain", 1, runtime.listenerCount());
        } finally {
            controller.destroy();
        }
    }

    @Test
    public void incompletePathSnapshotRetainsListenerUntilCompleteReplacementArrives() throws Exception {
        ServiceController<ControlledPrimaryListenerService> controller =
                Robolectric.buildService(ControlledPrimaryListenerService.class).create();
        ControlledPrimaryListenerService service = controller.get();
        try {
            LanChatListenerRuntime runtime =
                    (LanChatListenerRuntime) field(service, "lanChatListenerRuntime");
            LanPathLifecycle lifecycle = (LanPathLifecycle) field(service, "lanPathLifecycle");
            Method refresh = TrackingService.class.getDeclaredMethod(
                    "refreshLanChatListenerPathPlan", String.class,
                    LanTransferPathSet.class, Network.class);
            refresh.setAccessible(true);

            LanNetworkPath initial = LanNetworkPath.localInterfaceCandidate("wlan0",
                    (Inet4Address) InetAddress.getByName("192.168.48.2"), 24,
                    (Inet4Address) InetAddress.getByName("192.168.48.255"));
            LanTransferPathSet initialSet = LanTransferPathSet.select(Collections.emptyList(),
                    Collections.singletonList(initial), Collections.emptySet());
            refresh.invoke(service, "complete initial Path Set", initialSet, null);
            assertTrue(service.firstSocketCreated.await(3, TimeUnit.SECONDS));
            ControlledDatagramSocket first = service.sockets.get(0);
            awaitPrimaryLease(runtime, initial.snapshotFingerprint());
            LanPathVersion originalVersion = lifecycle.versionFor(initial.identity());
            assertNotNull(originalVersion);

            // A null Path Set represents a failed/incomplete topology observation. It must
            // not be interpreted as an empty network or revoke the last complete Listener.
            refresh.invoke(service, "incomplete Path Set", (LanTransferPathSet) null, (Network) null);
            assertFalse("incomplete snapshot must retain the current primary socket", first.isClosed());
            assertNotNull("incomplete snapshot must retain the current primary Lease",
                    runtime.get(initial.snapshotFingerprint()));
            assertEquals("incomplete snapshot must not rotate Path Generation", originalVersion,
                    lifecycle.versionFor(initial.identity()));
            assertEquals("incomplete snapshot must not create another listener",
                    1, service.sockets.size());

            LanNetworkPath replacement = LanNetworkPath.localInterfaceCandidate("wlan0",
                    (Inet4Address) InetAddress.getByName("192.168.49.2"), 24,
                    (Inet4Address) InetAddress.getByName("192.168.49.255"));
            LanTransferPathSet completeReplacement = LanTransferPathSet.select(
                    Collections.emptyList(), Collections.singletonList(replacement),
                    Collections.emptySet());
            refresh.invoke(service, "complete replacement Path Set", completeReplacement, null);

            assertTrue("complete replacement must retire the old receive socket", first.isClosed());
            assertTrue("complete replacement must start the next receive loop",
                    service.secondSocketCreated.await(3, TimeUnit.SECONDS));
            ControlledDatagramSocket second = service.sockets.get(1);
            awaitPrimaryLease(runtime, replacement.snapshotFingerprint());
            assertNull("old Snapshot Lease must be removed after complete replacement",
                    runtime.get(initial.snapshotFingerprint()));
            assertNotNull("new Snapshot Lease must be published",
                    runtime.get(replacement.snapshotFingerprint()));
            assertEquals("Snapshot-only replacement must preserve Path Generation",
                    originalVersion, lifecycle.versionFor(replacement.identity()));
            assertEquals("only the current Listener Lease may remain", 1, runtime.listenerCount());
            assertFalse(second.isClosed());
        } finally {
            controller.destroy();
        }
    }

    private static void awaitPrimaryLease(LanChatListenerRuntime runtime, String fingerprint)
            throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
        while (System.nanoTime() < deadline) {
            LanChatListenerRuntime.Lease lease = runtime.get(fingerprint);
            if (lease != null && lease.pathFingerprint.equals(fingerprint)) return;
            Thread.sleep(10L);
        }
        throw new AssertionError("primary Listener Lease was not published for " + fingerprint);
    }

    @Test
    public void listenerReadyRecoveryReopensOnlyOriginalFixedOutboxRecipients() throws Exception {
        ServiceController<ControlledPrimaryListenerService> controller =
                Robolectric.buildService(ControlledPrimaryListenerService.class).create();
        ControlledPrimaryListenerService service = controller.get();
        try {
            LanChatStore store = (LanChatStore) field(service, "lanChatStore");
            LanChatListenerRuntime runtime =
                    (LanChatListenerRuntime) field(service, "lanChatListenerRuntime");
            LanPathLifecycle lifecycle = (LanPathLifecycle) field(service, "lanPathLifecycle");
            String messageId = "listener-recovery-" + System.nanoTime();
            java.util.Map<String, java.net.InetSocketAddress> frozenRoutes =
                    Collections.singletonMap("android-fixed-recipient",
                            new java.net.InetSocketAddress("192.0.2.77", 8888));
            assertTrue("test Outbox message must persist its original recipient snapshot",
                    store.enqueueWithRecipientSnapshot(messageId, "desktop-peer",
                            "listener recovery body", System.currentTimeMillis(), frozenRoutes));
            for (int attempt = 1; attempt <= LanChatStore.MAX_AUTOMATIC_RETRY_ATTEMPTS; attempt++) {
                assertTrue("precondition: exhaust fixed target retry budget " + attempt,
                        store.markAttempt(messageId, "android-fixed-recipient",
                                "192.0.2." + (80 + attempt) + ":8888", ""));
            }
            assertTrue("precondition: exhausted fixed-target row is paused",
                    store.loadPending(10).isEmpty());
            assertEquals(LanChatStore.MAX_AUTOMATIC_RETRY_ATTEMPTS,
                    store.loadTargets(messageId).get(0).attemptCount);

            java.lang.reflect.Method refresh = TrackingService.class.getDeclaredMethod(
                    "refreshLanChatListenerPathPlan", String.class,
                    LanTransferPathSet.class, android.net.Network.class);
            refresh.setAccessible(true);
            LanNetworkPath initial = LanNetworkPath.localInterfaceCandidate("wlan0",
                    (Inet4Address) InetAddress.getByName("192.168.46.2"), 24,
                    (Inet4Address) InetAddress.getByName("192.168.46.255"));
            LanTransferPathSet initialSet = LanTransferPathSet.select(Collections.emptyList(),
                    Collections.singletonList(initial), Collections.emptySet());
            refresh.invoke(service, "outbox recovery initial path", initialSet, null);
            assertTrue(service.firstSocketCreated.await(3, TimeUnit.SECONDS));
            awaitPrimaryLease(runtime, initial.snapshotFingerprint());

            LanNetworkPath changed = LanNetworkPath.localInterfaceCandidate("wlan0",
                    (Inet4Address) InetAddress.getByName("192.168.47.2"), 24,
                    (Inet4Address) InetAddress.getByName("192.168.47.255"));
            LanTransferPathSet changedSet = LanTransferPathSet.select(Collections.emptyList(),
                    Collections.singletonList(changed), Collections.emptySet());
            refresh.invoke(service, "outbox recovery after path snapshot change", changedSet, null);
            assertTrue("replacement receive loop must start",
                    service.secondSocketCreated.await(3, TimeUnit.SECONDS));
            awaitPrimaryLease(runtime, changed.snapshotFingerprint());
            assertEquals("snapshot-only path change must not rotate Path Generation",
                    lifecycle.versionFor(initial.identity()),
                    lifecycle.versionFor(changed.identity()));

            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(6);
            boolean recovered = false;
            while (System.nanoTime() < deadline) {
                for (LanChatStore.PendingMessage pending : store.loadPending(10)) {
                    if (messageId.equals(pending.messageId)) {
                        recovered = true;
                        break;
                    }
                }
                if (recovered) break;
                Thread.sleep(20L);
            }
            assertTrue("listener-ready recovery event must reopen the durable Outbox row",
                    recovered);
            List<LanChatStore.Target> targets = store.loadTargets(messageId);
            assertEquals("recovery must not add late recipients", 1, targets.size());
            assertEquals("android-fixed-recipient", targets.get(0).peerId);
            assertTrue("original target must remain unacked and eligible for another route attempt",
                    !"acked".equals(targets.get(0).status)
                            && targets.get(0).attemptCount
                                    < LanChatStore.MAX_AUTOMATIC_RETRY_ATTEMPTS);
        } finally {
            controller.destroy();
        }
    }

    @Test
    public void destroyWaitsForInFlightPathPublicationAndRejectsLatePathWork() throws Exception {
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService service = controller.get();
        LanDispatchGate gate = (LanDispatchGate) field(service, "lanDispatchGate");
        LanPathLifecycle lifecycle = (LanPathLifecycle) field(service, "lanPathLifecycle");
        java.util.concurrent.locks.ReentrantReadWriteLock serviceLock =
                (java.util.concurrent.locks.ReentrantReadWriteLock) field(gate, "serviceLock");

        LanNetworkPath path = LanNetworkPath.localInterfaceCandidate(
                "test-destroy-path-gate",
                (Inet4Address) InetAddress.getByName("192.168.45.2"),
                24,
                (Inet4Address) InetAddress.getByName("192.168.45.255"));
        List<LanNetworkPath> plan = new ArrayList<>();
        LanPathLifecycle.Snapshot current = lifecycle.currentSnapshot();
        if (current != null) plan.addAll(current.paths());
        plan.add(path);
        lifecycle.reconcileCompletePlan(plan);
        LanPathVersion version = lifecycle.versionFor(path.identity());
        LanPathResourceOwner owner = new LanPathResourceOwner(version, lifecycle);

        CountDownLatch publicationEntered = new CountDownLatch(1);
        CountDownLatch releasePublication = new CountDownLatch(1);
        AtomicBoolean destroyWriterObservedQueued = new AtomicBoolean(false);
        AtomicBoolean lateMutationRan = new AtomicBoolean(false);
        AtomicBoolean dispatchRan = new AtomicBoolean(false);
        Thread destroyThread = Thread.currentThread();

        Thread publisher = new Thread(() -> gate.withPathWrite(path.identity(), () -> {
            publicationEntered.countDown();
            try {
                if (!releasePublication.await(5L, TimeUnit.SECONDS)) {
                    throw new AssertionError("path publication release timed out");
                }
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new AssertionError("path publication interrupted", interrupted);
            }
        }), "test-path-publication-before-destroy");
        publisher.start();
        assertTrue("path publication must enter the real Service Dispatch Gate",
                publicationEntered.await(2L, TimeUnit.SECONDS));

        // Observe the actual Service write-lock queue instead of guessing with a delay.
        Thread releaser = new Thread(() -> {
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2L);
            while (!serviceLock.hasQueuedThread(destroyThread)
                    && System.nanoTime() < deadline) {
                Thread.yield();
            }
            if (!serviceLock.hasQueuedThread(destroyThread)) {
                throw new AssertionError("Service destroy never queued behind Path publication");
            }
            destroyWriterObservedQueued.set(true);
            releasePublication.countDown();
        }, "test-release-path-publication-after-destroy-queues");
        releaser.start();

        // Robolectric requires ServiceController.destroy() to run on the test/main thread.
        controller.destroy();

        publisher.join(2000L);
        releaser.join(2000L);
        assertFalse("path publisher must terminate", publisher.isAlive());
        assertFalse("path releaser must terminate", releaser.isAlive());
        assertTrue("Service teardown must queue behind the in-flight Path publication",
                destroyWriterObservedQueued.get());
        assertTrue("Service teardown must publish destroyed state",
                booleanField(service, "serviceDestroyed"));

        assertTrue("Service teardown must close the Dispatch Gate", gate.isServiceClosed());
        gate.withPathWrite(path.identity(), () -> lateMutationRan.set(true));
        assertFalse("late Dispatch must be rejected after Service teardown",
                gate.dispatch(version, owner, lifecycle, () -> dispatchRan.set(true)));
        assertFalse("rejected Path mutation must not run", lateMutationRan.get());
        assertFalse("rejected Dispatch must not run", dispatchRan.get());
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
    public void destroyRejectsLateAuthenticatedPacketFromInFlightSecondaryReceiveLoop() throws Exception {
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

            Method getPeerId = TrackingService.class.getDeclaredMethod("getUniqueDeviceId");
            getPeerId.setAccessible(true);
            String localPeerId = (String) getPeerId.invoke(service);
            java.lang.reflect.Field secretField = TrackingService.class.getDeclaredField("RESCUE_SECRET");
            secretField.setAccessible(true);
            String secret = (String) secretField.get(null);
            JSONObject envelope = LanP2pProtocol.create(
                    "chat.message", "late-lifecycle-peer", "android", "android-main");
            envelope.put("target_peer_id", localPeerId);
            envelope.put("message_id", "late-destroy-" + System.nanoTime());
            envelope.put("body", "must-not-be-accepted-after-destroy");
            envelope.put("display_name", "Late Lifecycle Test");
            envelope.put("created_at_ms", System.currentTimeMillis());
            byte[] payload = LanP2pProtocol.encode(envelope, secret);

            sender = new DatagramSocket();
            sender.setSoTimeout(350);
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

            java.util.concurrent.ExecutorService ioExecutor =
                    (java.util.concurrent.ExecutorService) field(service, "lanChatIoExecutor");
            assertTrue("Destroy must shut down the LAN IO executor before the held packet resumes",
                    ioExecutor.isShutdown());
            java.util.concurrent.ConcurrentHashMap<?, ?> pendingReceives =
                    (java.util.concurrent.ConcurrentHashMap<?, ?>)
                            field(service, "pendingLanChatV2Receives");
            assertTrue("late authenticated packet must remove its receive reservation after rejection",
                    pendingReceives.isEmpty());
            try {
                DatagramPacket ack = new DatagramPacket(new byte[LanP2pProtocol.MAX_DATAGRAM_BYTES],
                        LanP2pProtocol.MAX_DATAGRAM_BYTES);
                sender.receive(ack);
                assertTrue("late authenticated packet must not receive a stored ACK after executor shutdown",
                        false);
            } catch (SocketTimeoutException expectedNoAckAfterDestroy) {
                // The authenticated packet reached the real handler only after its executor was shut down.
            }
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
    public void destroyDrainsAcceptedAuthenticatedMessageBeforeClosingStoreAndSuppressesAck()
            throws Exception {
        CountDownLatch persistEntered = new CountDownLatch(1);
        CountDownLatch allowPersist = new CountDownLatch(1);
        CountDownLatch persistCompleted = new CountDownLatch(1);
        BlockingPersistSecondaryListenerService.persistEntered = persistEntered;
        BlockingPersistSecondaryListenerService.allowPersist = allowPersist;
        BlockingPersistSecondaryListenerService.persistCompleted = persistCompleted;
        BlockingPersistSecondaryListenerService.persisted = false;

        ServiceController<BlockingPersistSecondaryListenerService> controller =
                Robolectric.buildService(BlockingPersistSecondaryListenerService.class).create();
        DatagramSocket sender = null;
        boolean destroyed = false;
        try {
            BlockingPersistSecondaryListenerService service = controller.get();
            Thread startup = (Thread) field(service, "startupThread");
            if (startup != null) {
                startup.interrupt();
                startup.join(1000L);
            }

            LanPathLifecycle lifecycle = (LanPathLifecycle) field(service, "lanPathLifecycle");
            LanChatListenerRuntime runtime =
                    (LanChatListenerRuntime) field(service, "lanChatListenerRuntime");
            LanNetworkPath secondaryPath = LanNetworkPath.localInterfaceCandidate(
                    "test-authenticated-destroy", (Inet4Address) InetAddress.getByName("127.0.0.1"),
                    8, null);
            List<LanNetworkPath> completePlan = new ArrayList<>();
            LanPathLifecycle.Snapshot current = lifecycle.currentSnapshot();
            if (current != null) completePlan.addAll(current.paths());
            completePlan.add(secondaryPath);
            lifecycle.reconcileCompletePlan(completePlan);
            LanPathVersion version = lifecycle.versionFor(secondaryPath.identity());
            assertNotNull("authenticated test path must have a current generation", version);

            Constructor<LanChatListenerPathPlan> planConstructor =
                    LanChatListenerPathPlan.class.getDeclaredConstructor(
                            LanNetworkPath.class, List.class);
            planConstructor.setAccessible(true);
            setField(service, "lanChatListenerPathPlan", planConstructor.newInstance(
                    secondaryPath, Collections.singletonList(secondaryPath)));

            Method startListener = TrackingService.class.getDeclaredMethod(
                    "startSecondaryLanChatListener", LanNetworkPath.class, LanPathVersion.class);
            startListener.setAccessible(true);
            startListener.invoke(service, secondaryPath, version);

            String fingerprint = secondaryPath.diagnosticFingerprint();
            LanChatListenerInstance instance = null;
            long listenerDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3L);
            while (System.nanoTime() < listenerDeadline) {
                instance = runtime.getInstance(fingerprint);
                if (instance != null && instance.socket() != null
                        && runtime.get(fingerprint) != null) break;
                Thread.sleep(10L);
            }
            assertNotNull("production secondary listener must be installed", instance);
            assertNotNull("production secondary listener socket must be published", instance.socket());
            assertNotNull("production secondary listener Lease must be published",
                    runtime.get(fingerprint));

            LanChatStore storeBeforeDestroy = (LanChatStore) field(service, "lanChatStore");
            java.util.concurrent.ExecutorService ioExecutor =
                    (java.util.concurrent.ExecutorService) field(service, "lanChatIoExecutor");
            assertNotNull("LAN Store must be initialized", storeBeforeDestroy);
            assertNotNull("LAN IO executor must be initialized", ioExecutor);

            Method getPeerId = TrackingService.class.getDeclaredMethod("getUniqueDeviceId");
            getPeerId.setAccessible(true);
            String localPeerId = (String) getPeerId.invoke(service);
            java.lang.reflect.Field secretField = TrackingService.class.getDeclaredField("RESCUE_SECRET");
            secretField.setAccessible(true);
            String secret = (String) secretField.get(null);

            JSONObject envelope = LanP2pProtocol.create(
                    "chat.message", "lifecycle-authenticated-peer", "android", "android-main");
            envelope.put("target_peer_id", localPeerId);
            envelope.put("message_id", "destroy-drain-" + System.nanoTime());
            envelope.put("body", "accepted-before-service-destroy");
            envelope.put("display_name", "Lifecycle Test");
            envelope.put("created_at_ms", System.currentTimeMillis());
            byte[] payload = LanP2pProtocol.encode(envelope, secret);

            sender = new DatagramSocket(8887, InetAddress.getByName("127.0.0.1"));
            sender.setSoTimeout(350);
            sender.send(new DatagramPacket(payload, payload.length,
                    InetAddress.getByName("127.0.0.1"), 8888));

            assertTrue("valid authenticated chat.message must enter the accepted IO task",
                    persistEntered.await(2L, TimeUnit.SECONDS));

            // The message task is now running inside the production IO executor and is
            // deliberately held immediately before its SQLite inbox commit.
            controller.destroy();
            destroyed = true;
            assertTrue("Service Destroy must publish the closed epoch",
                    booleanField(service, "serviceDestroyed"));
            assertSame("Store reference must remain available while accepted IO is draining",
                    storeBeforeDestroy, field(service, "lanChatStore"));
            assertTrue("the accepted IO task must still be running during teardown",
                    !ioExecutor.isTerminated());

            allowPersist.countDown();
            assertTrue("accepted message persistence must finish after Destroy",
                    persistCompleted.await(3L, TimeUnit.SECONDS));
            assertTrue("accepted message must commit successfully before Store close",
                    BlockingPersistSecondaryListenerService.persisted);

            long closeDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5L);
            while (System.nanoTime() < closeDeadline && field(service, "lanChatStore") != null) {
                Thread.sleep(10L);
            }
            assertNull("Store reference is cleared only after all communication executors drain",
                    field(service, "lanChatStore"));
            assertTrue("IO executor must be terminated before Store reference is cleared",
                    ioExecutor.isTerminated());

            try {
                DatagramPacket ack = new DatagramPacket(new byte[LanP2pProtocol.MAX_DATAGRAM_BYTES],
                        LanP2pProtocol.MAX_DATAGRAM_BYTES);
                sender.receive(ack);
                assertTrue("chat.ack must not be sent after the Service Epoch and ingress Lease close",
                        false);
            } catch (SocketTimeoutException expectedNoAckAfterDestroy) {
                // Durable storage completed, but the revoked ingress context cannot ACK.
            }
        } finally {
            allowPersist.countDown();
            if (sender != null) sender.close();
            if (!destroyed) controller.destroy();
            BlockingPersistSecondaryListenerService.persistEntered = null;
            BlockingPersistSecondaryListenerService.allowPersist = null;
            BlockingPersistSecondaryListenerService.persistCompleted = null;
        }
    }

    @Test
    public void destroyDrainsAcceptedAuthenticatedFragmentBeforeClosingStoreAndSuppressesFinalAck()
            throws Exception {
        CountDownLatch persistEntered = new CountDownLatch(1);
        CountDownLatch allowPersist = new CountDownLatch(1);
        CountDownLatch persistCompleted = new CountDownLatch(1);
        BlockingPersistSecondaryListenerService.persistEntered = persistEntered;
        BlockingPersistSecondaryListenerService.allowPersist = allowPersist;
        BlockingPersistSecondaryListenerService.persistCompleted = persistCompleted;
        BlockingPersistSecondaryListenerService.persisted = false;

        ServiceController<BlockingPersistSecondaryListenerService> controller =
                Robolectric.buildService(BlockingPersistSecondaryListenerService.class).create();
        DatagramSocket sender = null;
        boolean destroyed = false;
        try {
            BlockingPersistSecondaryListenerService service = controller.get();
            Thread startup = (Thread) field(service, "startupThread");
            if (startup != null) {
                startup.interrupt();
                startup.join(1000L);
            }

            LanPathLifecycle lifecycle = (LanPathLifecycle) field(service, "lanPathLifecycle");
            LanChatListenerRuntime runtime = (LanChatListenerRuntime) field(service, "lanChatListenerRuntime");
            LanNetworkPath secondaryPath = LanNetworkPath.localInterfaceCandidate(
                    "test-fragment-authenticated-destroy",
                    (Inet4Address) InetAddress.getByName("127.0.0.1"), 8, null);
            List<LanNetworkPath> completePlan = new ArrayList<>();
            LanPathLifecycle.Snapshot current = lifecycle.currentSnapshot();
            if (current != null) completePlan.addAll(current.paths());
            completePlan.add(secondaryPath);
            lifecycle.reconcileCompletePlan(completePlan);
            LanPathVersion version = lifecycle.versionFor(secondaryPath.identity());
            assertNotNull("fragment test path must have a current generation", version);

            Constructor<LanChatListenerPathPlan> planConstructor =
                    LanChatListenerPathPlan.class.getDeclaredConstructor(LanNetworkPath.class, List.class);
            planConstructor.setAccessible(true);
            setField(service, "lanChatListenerPathPlan",
                    planConstructor.newInstance(secondaryPath, Collections.singletonList(secondaryPath)));
            Method startListener = TrackingService.class.getDeclaredMethod(
                    "startSecondaryLanChatListener", LanNetworkPath.class, LanPathVersion.class);
            startListener.setAccessible(true);
            startListener.invoke(service, secondaryPath, version);

            String fingerprint = secondaryPath.diagnosticFingerprint();
            LanChatListenerInstance instance = null;
            long listenerDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3L);
            while (System.nanoTime() < listenerDeadline) {
                instance = runtime.getInstance(fingerprint);
                if (instance != null && instance.socket() != null
                        && runtime.get(fingerprint) != null) break;
                Thread.sleep(10L);
            }
            assertNotNull("production secondary fragment listener must be installed", instance);
            assertNotNull("production secondary fragment listener socket must be published", instance.socket());
            assertNotNull("production secondary fragment listener Lease must be published",
                    runtime.get(fingerprint));

            LanChatStore storeBeforeDestroy = (LanChatStore) field(service, "lanChatStore");
            java.util.concurrent.ExecutorService ioExecutor =
                    (java.util.concurrent.ExecutorService) field(service, "lanChatIoExecutor");
            assertNotNull("LAN Store must be initialized", storeBeforeDestroy);
            assertNotNull("LAN IO executor must be initialized", ioExecutor);

            Method getPeerId = TrackingService.class.getDeclaredMethod("getUniqueDeviceId");
            getPeerId.setAccessible(true);
            String localPeerId = (String) getPeerId.invoke(service);
            Field secretField = TrackingService.class.getDeclaredField("RESCUE_SECRET");
            secretField.setAccessible(true);
            String secret = (String) secretField.get(null);
            String senderId = "fragment-lifecycle-peer";
            String messageId = "fragment-destroy-" + System.nanoTime();
            long createdAtMs = System.currentTimeMillis();
            String body = new String(new char[601]).replace('\0', 'f');
            List<LanP2pFragments.Fragment> fragments = LanP2pFragments.split(body);
            assertTrue("test body must exercise multi-fragment receive", fragments.size() > 1);

            sender = new DatagramSocket(8887, InetAddress.getByName("127.0.0.1"));
            sender.setSoTimeout(2000);
            for (int i = 0; i < fragments.size() - 1; i++) {
                LanP2pFragments.Fragment fragment = fragments.get(i);
                JSONObject envelope = LanP2pProtocol.create(
                        "chat.fragment", senderId, "android", "android-main");
                envelope.put("target_peer_id", localPeerId);
                envelope.put("message_id", messageId);
                envelope.put("fragment_index", fragment.index);
                envelope.put("fragment_count", fragment.count);
                envelope.put("total_bytes", fragment.totalBytes);
                envelope.put("sha256", fragment.sha256);
                envelope.put("created_at_ms", createdAtMs);
                envelope.put("fragment_data", fragment.base64Data);
                envelope.put("display_name", "Fragment Lifecycle Test");
                byte[] payload = LanP2pProtocol.encode(envelope, secret);
                sender.send(new DatagramPacket(payload, payload.length,
                        InetAddress.getByName("127.0.0.1"), 8888));

                DatagramPacket fragmentAck = new DatagramPacket(
                        new byte[LanP2pProtocol.MAX_DATAGRAM_BYTES],
                        LanP2pProtocol.MAX_DATAGRAM_BYTES);
                sender.receive(fragmentAck);
                JSONObject ack = new JSONObject(new String(fragmentAck.getData(),
                        fragmentAck.getOffset(), fragmentAck.getLength(), StandardCharsets.UTF_8));
                assertTrue("each durably cached fragment must receive only its fragment ACK",
                        "chat.fragment.ack".equals(ack.optString("type", "")));
                assertTrue("fragment ACK must identify the acknowledged index",
                        ack.optInt("fragment_index", -1) == fragment.index);
            }

            LanP2pFragments.Fragment finalFragment = fragments.get(fragments.size() - 1);
            JSONObject finalEnvelope = LanP2pProtocol.create(
                    "chat.fragment", senderId, "android", "android-main");
            finalEnvelope.put("target_peer_id", localPeerId);
            finalEnvelope.put("message_id", messageId);
            finalEnvelope.put("fragment_index", finalFragment.index);
            finalEnvelope.put("fragment_count", finalFragment.count);
            finalEnvelope.put("total_bytes", finalFragment.totalBytes);
            finalEnvelope.put("sha256", finalFragment.sha256);
            finalEnvelope.put("created_at_ms", createdAtMs);
            finalEnvelope.put("fragment_data", finalFragment.base64Data);
            finalEnvelope.put("display_name", "Fragment Lifecycle Test");
            byte[] finalPayload = LanP2pProtocol.encode(finalEnvelope, secret);
            sender.send(new DatagramPacket(finalPayload, finalPayload.length,
                    InetAddress.getByName("127.0.0.1"), 8888));

            DatagramPacket finalFragmentAck = new DatagramPacket(
                    new byte[LanP2pProtocol.MAX_DATAGRAM_BYTES],
                    LanP2pProtocol.MAX_DATAGRAM_BYTES);
            sender.receive(finalFragmentAck);
            JSONObject fragmentAckEnvelope = new JSONObject(new String(finalFragmentAck.getData(),
                    finalFragmentAck.getOffset(), finalFragmentAck.getLength(), StandardCharsets.UTF_8));
            assertTrue("final fragment cache admission must be ACKed before inbox assembly completes",
                    "chat.fragment.ack".equals(fragmentAckEnvelope.optString("type", "")));
            assertTrue("final fragment ACK must identify the final fragment",
                    fragmentAckEnvelope.optInt("fragment_index", -1) == finalFragment.index);

            assertTrue("complete authenticated fragment set must enter the accepted Inbox commit",
                    persistEntered.await(2L, TimeUnit.SECONDS));

            // The accepted fragment task is held inside the production IO executor,
            // after fragment ACK but before the durable whole-message Inbox commit.
            controller.destroy();
            destroyed = true;
            assertTrue("Destroy must publish the closed Service Epoch",
                    booleanField(service, "serviceDestroyed"));
            assertSame("Store must remain available while accepted fragment IO drains",
                    storeBeforeDestroy, field(service, "lanChatStore"));
            assertTrue("accepted fragment IO must still be running during teardown",
                    !ioExecutor.isTerminated());

            allowPersist.countDown();
            assertTrue("accepted fragment Inbox commit must finish after Destroy",
                    persistCompleted.await(3L, TimeUnit.SECONDS));
            assertTrue("complete message must commit before Store close",
                    BlockingPersistSecondaryListenerService.persisted);

            long closeDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5L);
            while (System.nanoTime() < closeDeadline && field(service, "lanChatStore") != null) {
                Thread.sleep(10L);
            }
            assertNull("Store reference clears only after accepted fragment IO drains",
                    field(service, "lanChatStore"));
            assertTrue("IO executor must terminate before Store reference is cleared",
                    ioExecutor.isTerminated());

            sender.setSoTimeout(350);
            try {
                DatagramPacket finalAck = new DatagramPacket(
                        new byte[LanP2pProtocol.MAX_DATAGRAM_BYTES],
                        LanP2pProtocol.MAX_DATAGRAM_BYTES);
                sender.receive(finalAck);
                assertTrue("final chat.ack must be suppressed after the Service Epoch and ingress Lease close",
                        false);
            } catch (SocketTimeoutException expectedNoFinalAckAfterDestroy) {
                // The fragments and Inbox are durable, but the revoked ingress cannot send final delivery ACK.
            }
        } finally {
            allowPersist.countDown();
            if (sender != null) sender.close();
            if (!destroyed) controller.destroy();
            BlockingPersistSecondaryListenerService.persistEntered = null;
            BlockingPersistSecondaryListenerService.allowPersist = null;
            BlockingPersistSecondaryListenerService.persistCompleted = null;
        }
    }

    @Test
    public void destroyRejectsFragmentWindowContinuationAfterPersistingAuthenticatedAckBitmap()
            throws Exception {
        CountDownLatch continuationExecuteEntered = new CountDownLatch(1);
        CountDownLatch allowContinuationExecute = new CountDownLatch(1);
        CountDownLatch continuationRejected = new CountDownLatch(1);
        BlockingFragmentAdvanceService.continuationExecuteEntered = continuationExecuteEntered;
        BlockingFragmentAdvanceService.allowContinuationExecute = allowContinuationExecute;
        BlockingFragmentAdvanceService.continuationRejected = continuationRejected;

        ServiceController<BlockingFragmentAdvanceService> controller =
                Robolectric.buildService(BlockingFragmentAdvanceService.class).create();
        DatagramSocket sender = null;
        boolean destroyed = false;
        try {
            BlockingFragmentAdvanceService service = controller.get();
            Thread startup = (Thread) field(service, "startupThread");
            if (startup != null) {
                startup.interrupt();
                startup.join(1000L);
            }

            LanPathLifecycle lifecycle = (LanPathLifecycle) field(service, "lanPathLifecycle");
            LanChatListenerRuntime runtime = (LanChatListenerRuntime) field(service, "lanChatListenerRuntime");
            LanNetworkPath secondaryPath = LanNetworkPath.localInterfaceCandidate(
                    "test-fragment-ack-destroy",
                    (Inet4Address) InetAddress.getByName("127.0.0.1"), 8, null);
            List<LanNetworkPath> completePlan = new ArrayList<>();
            LanPathLifecycle.Snapshot current = lifecycle.currentSnapshot();
            if (current != null) completePlan.addAll(current.paths());
            completePlan.add(secondaryPath);
            lifecycle.reconcileCompletePlan(completePlan);
            LanPathVersion version = lifecycle.versionFor(secondaryPath.identity());
            assertNotNull("fragment ACK test path must receive a current generation", version);

            Constructor<LanChatListenerPathPlan> planConstructor =
                    LanChatListenerPathPlan.class.getDeclaredConstructor(LanNetworkPath.class, List.class);
            planConstructor.setAccessible(true);
            setField(service, "lanChatListenerPathPlan",
                    planConstructor.newInstance(secondaryPath, Collections.singletonList(secondaryPath)));
            Method startListener = TrackingService.class.getDeclaredMethod(
                    "startSecondaryLanChatListener", LanNetworkPath.class, LanPathVersion.class);
            startListener.setAccessible(true);
            startListener.invoke(service, secondaryPath, version);

            String fingerprint = secondaryPath.diagnosticFingerprint();
            LanChatListenerInstance instance = null;
            long listenerDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3L);
            while (System.nanoTime() < listenerDeadline) {
                instance = runtime.getInstance(fingerprint);
                if (instance != null && instance.socket() != null
                        && runtime.get(fingerprint) != null) break;
                Thread.sleep(10L);
            }
            assertNotNull("production secondary ACK listener must be installed", instance);
            assertNotNull("production secondary ACK listener socket must be published", instance.socket());
            assertNotNull("production secondary ACK listener Lease must be published",
                    runtime.get(fingerprint));

            LanChatStore store = (LanChatStore) field(service, "lanChatStore");
            assertNotNull("LAN Store must be initialized", store);
            Method getPeerId = TrackingService.class.getDeclaredMethod("getUniqueDeviceId");
            getPeerId.setAccessible(true);
            String localPeerId = (String) getPeerId.invoke(service);
            Field secretField = TrackingService.class.getDeclaredField("RESCUE_SECRET");
            secretField.setAccessible(true);
            String secret = (String) secretField.get(null);
            String senderId = "fragment-ack-peer";
            String messageId = "fragment-ack-destroy-" + System.nanoTime();
            long createdAtMs = System.currentTimeMillis();
            String body = new String(new char[601]).replace('\0', 'a');
            List<LanP2pFragments.Fragment> fragments = LanP2pFragments.split(body);
            assertTrue("ACK test message must exercise multiple fragments", fragments.size() > 1);
            assertTrue("empty recipient snapshot must create the discovery-pending Outbox row",
                    store.enqueueWithRecipientSnapshot(messageId, localPeerId, body,
                            createdAtMs, Collections.emptyMap()));

            android.content.ContentValues deadline = new android.content.ContentValues();
            deadline.put("delivery_deadline_ms", System.currentTimeMillis() + 60000L);
            assertTrue("test must open the bounded discovery ACK window",
                    store.getWritableDatabase().update("lan_outbox", deadline,
                            "message_id=?", new String[]{messageId}) == 1);

            sender = new DatagramSocket(8887, InetAddress.getByName("127.0.0.1"));
            JSONObject ack = LanP2pProtocol.create(
                    "chat.fragment.ack", senderId, "android", "android-main");
            ack.put("target_peer_id", localPeerId);
            ack.put("message_id", messageId);
            ack.put("fragment_index", 0);
            ack.put("status", "received");
            byte[] payload = LanP2pProtocol.encode(ack, secret);
            sender.send(new DatagramPacket(payload, payload.length,
                    InetAddress.getByName("127.0.0.1"), 8888));

            assertTrue("authenticated fragment ACK must persist and reach continuation submission",
                    continuationExecuteEntered.await(3L, TimeUnit.SECONDS));
            String persistedBitmap = store.loadTargetFragmentAckBitmap(messageId, senderId);
            assertNotNull("authenticated broadcast fragment ACK must create a durable target bitmap",
                    persistedBitmap);
            assertTrue("first ACK bit must be durable before continuation submission",
                    persistedBitmap.charAt(0) == '1');
            assertTrue("all remaining fragment bits must remain pending",
                    persistedBitmap.substring(1).matches("0+"));

            // The ACK executor has committed the bitmap and passed the schedule guard,
            // but the Fragment Send executor submission has not happened yet.
            controller.destroy();
            destroyed = true;
            assertTrue("Destroy must close the Service Epoch before continuation submission",
                    booleanField(service, "serviceDestroyed"));
            allowContinuationExecute.countDown();
            assertTrue("closed Fragment Send executor must reject the late continuation",
                    continuationRejected.await(2L, TimeUnit.SECONDS));

            long cleanupDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2L);
            java.util.Set<?> active = (java.util.Set<?>) field(service, "activeLanChatFragmentAdvances");
            java.util.Set<?> pending = (java.util.Set<?>) field(service, "pendingLanChatFragmentAdvances");
            while (System.nanoTime() < cleanupDeadline && (!active.isEmpty() || !pending.isEmpty())) {
                Thread.sleep(10L);
            }
            assertTrue("rejected continuation must release its active coalescing key", active.isEmpty());
            assertTrue("rejected continuation must clear its pending coalescing key", pending.isEmpty());
            // The durable bitmap was verified above before teardown. onDestroy() closes the
            // Store asynchronously only after executor drain, so reading it through this
            // handle after destroy would race the intentional close rather than test durability.
        } finally {
            allowContinuationExecute.countDown();
            if (sender != null) sender.close();
            if (!destroyed) controller.destroy();
            BlockingFragmentAdvanceService.continuationExecuteEntered = null;
            BlockingFragmentAdvanceService.allowContinuationExecute = null;
            BlockingFragmentAdvanceService.continuationRejected = null;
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


    @Test
    public void ordinaryChatAckUsesProductionSecondaryListenerAndRespectsDiscoveryWindow()
            throws Exception {
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        DatagramSocket sender = null;
        try {
            TrackingService service = controller.get();
            Thread startup = (Thread) field(service, "startupThread");
            if (startup != null) {
                startup.interrupt();
                startup.join(1000L);
            }

            LanPathLifecycle lifecycle = (LanPathLifecycle) field(service, "lanPathLifecycle");
            LanChatListenerRuntime runtime =
                    (LanChatListenerRuntime) field(service, "lanChatListenerRuntime");
            LanNetworkPath secondaryPath = LanNetworkPath.localInterfaceCandidate(
                    "test-ordinary-chat-ack",
                    (Inet4Address) InetAddress.getByName("127.0.0.1"), 8, null);
            List<LanNetworkPath> completePlan = new ArrayList<>();
            LanPathLifecycle.Snapshot current = lifecycle.currentSnapshot();
            if (current != null) completePlan.addAll(current.paths());
            completePlan.add(secondaryPath);
            lifecycle.reconcileCompletePlan(completePlan);
            LanPathVersion version = lifecycle.versionFor(secondaryPath.identity());
            assertNotNull("ordinary ACK test path must receive a current generation", version);

            Constructor<LanChatListenerPathPlan> planConstructor =
                    LanChatListenerPathPlan.class.getDeclaredConstructor(LanNetworkPath.class, List.class);
            planConstructor.setAccessible(true);
            setField(service, "lanChatListenerPathPlan",
                    planConstructor.newInstance(secondaryPath, Collections.singletonList(secondaryPath)));
            Method startListener = TrackingService.class.getDeclaredMethod(
                    "startSecondaryLanChatListener", LanNetworkPath.class, LanPathVersion.class);
            startListener.setAccessible(true);
            startListener.invoke(service, secondaryPath, version);

            String fingerprint = secondaryPath.diagnosticFingerprint();
            LanChatListenerInstance instance = null;
            long listenerDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3L);
            while (System.nanoTime() < listenerDeadline) {
                instance = runtime.getInstance(fingerprint);
                if (instance != null && instance.socket() != null
                        && runtime.get(fingerprint) != null) break;
                Thread.sleep(10L);
            }
            assertNotNull("production secondary listener must be installed", instance);
            assertNotNull("production secondary listener socket must be published", instance.socket());
            assertNotNull("production secondary listener Lease must be published",
                    runtime.get(fingerprint));

            LanChatStore store = (LanChatStore) field(service, "lanChatStore");
            assertNotNull("LAN Store must be initialized", store);
            Method getPeerId = TrackingService.class.getDeclaredMethod("getUniqueDeviceId");
            getPeerId.setAccessible(true);
            String localPeerId = (String) getPeerId.invoke(service);
            Field secretField = TrackingService.class.getDeclaredField("RESCUE_SECRET");
            secretField.setAccessible(true);
            String secret = (String) secretField.get(null);
            String senderId = "ordinary-chat-ack-peer";
            sender = new DatagramSocket(8887, InetAddress.getByName("127.0.0.1"));

            String openMessageId = "ordinary-chat-ack-open-" + System.nanoTime();
            assertTrue("empty recipient snapshot must enqueue a discovery-pending message",
                    store.enqueueWithRecipientSnapshot(openMessageId, localPeerId, "open-window",
                            System.currentTimeMillis(), Collections.emptyMap()));
            assertTrue("test must open the first-discovery window",
                    store.beginOrReadDiscoveryWindow(openMessageId)
                            == LanChatStore.DISCOVERY_WINDOW_STARTED);

            JSONObject openAck = LanP2pProtocol.create(
                    "chat.ack", senderId, "android", "android-main");
            openAck.put("target_peer_id", localPeerId);
            openAck.put("message_id", openMessageId);
            openAck.put("status", "stored");
            byte[] openPayload = LanP2pProtocol.encode(openAck, secret);
            sender.send(new DatagramPacket(openPayload, openPayload.length,
                    InetAddress.getByName("127.0.0.1"), 8888));

            long ackDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3L);
            List<LanChatStore.Target> openTargets = Collections.emptyList();
            while (System.nanoTime() < ackDeadline) {
                openTargets = store.loadTargets(openMessageId);
                if (!openTargets.isEmpty()) break;
                Thread.sleep(10L);
            }
            assertTrue("authenticated ordinary chat.ack must create a message-scoped target",
                    openTargets.size() == 1);
            assertTrue("the newly admitted target must be durably ACKed",
                    "acked".equals(openTargets.get(0).status));
            assertTrue("ordinary chat.ack must not promote a reusable peer route",
                    !((java.util.Map<?, ?>) field(service, "verifiedChatPeers")).containsKey(senderId));

            String fixedMessageId = "ordinary-chat-ack-fixed-" + System.nanoTime();
            assertTrue("known-recipient snapshot must enqueue its frozen target set",
                    store.enqueueWithRecipientSnapshot(fixedMessageId, localPeerId, "fixed-window",
                            System.currentTimeMillis(), Collections.singletonMap(
                                    "ordinary-chat-fixed-peer",
                                    new java.net.InetSocketAddress("192.0.2.12", 8888))));
            List<LanChatStore.Target> fixedBefore = store.loadTargets(fixedMessageId);
            assertTrue("fixed snapshot must contain exactly its original recipient",
                    fixedBefore.size() == 1
                            && "ordinary-chat-fixed-peer".equals(fixedBefore.get(0).peerId));

            JSONObject outsiderAck = LanP2pProtocol.create(
                    "chat.ack", senderId, "android", "android-main");
            outsiderAck.put("target_peer_id", localPeerId);
            outsiderAck.put("message_id", fixedMessageId);
            outsiderAck.put("status", "stored");
            byte[] outsiderPayload = LanP2pProtocol.encode(outsiderAck, secret);
            sender.send(new DatagramPacket(outsiderPayload, outsiderPayload.length,
                    InetAddress.getByName("127.0.0.1"), 8888));

            Thread.sleep(500L);
            List<LanChatStore.Target> fixedAfter = store.loadTargets(fixedMessageId);
            assertTrue("an authenticated ACK from an unknown peer must not expand a fixed snapshot",
                    fixedAfter.size() == 1
                            && "ordinary-chat-fixed-peer".equals(fixedAfter.get(0).peerId)
                            && "pending".equals(fixedAfter.get(0).status));

            String closedMessageId = "ordinary-chat-ack-closed-" + System.nanoTime();
            assertTrue("second empty recipient snapshot must enqueue",
                    store.enqueueWithRecipientSnapshot(closedMessageId, localPeerId, "closed-window",
                            System.currentTimeMillis(), Collections.emptyMap()));
            assertTrue("second message must open its own discovery window",
                    store.beginOrReadDiscoveryWindow(closedMessageId)
                            == LanChatStore.DISCOVERY_WINDOW_STARTED);
            store.getWritableDatabase().execSQL(
                    "UPDATE lan_outbox SET delivery_deadline_ms=1 WHERE message_id=?",
                    new Object[]{closedMessageId});

            JSONObject lateAck = LanP2pProtocol.create(
                    "chat.ack", senderId, "android", "android-main");
            lateAck.put("target_peer_id", localPeerId);
            lateAck.put("message_id", closedMessageId);
            lateAck.put("status", "stored");
            byte[] latePayload = LanP2pProtocol.encode(lateAck, secret);
            sender.send(new DatagramPacket(latePayload, latePayload.length,
                    InetAddress.getByName("127.0.0.1"), 8888));

            Thread.sleep(500L);
            assertTrue("late authenticated chat.ack must not create a target after window close",
                    store.loadTargets(closedMessageId).isEmpty());
        } finally {
            if (sender != null) sender.close();
            controller.destroy();
        }
    }


    private static void invokePrivate(Object target, String name) throws Exception {
        Method method = target.getClass().getDeclaredMethod(name);
        method.setAccessible(true);
        method.invoke(target);
    }

    @Test
    public void destroyWaitsForAnInFlightRegistrationCriticalSection() throws Exception {
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService service = controller.get();
        ServiceRegistrationGate registrationGate = (ServiceRegistrationGate) field(service, "registrationGate");
        CountDownLatch registrationEntered = new CountDownLatch(1);
        CountDownLatch allowRegistrationToFinish = new CountDownLatch(1);
        AtomicBoolean registrationExited = new AtomicBoolean(false);

        Thread registration = new Thread(() -> {
            registrationGate.runIfOpen(() -> {
                registrationEntered.countDown();
                try {
                    if (!allowRegistrationToFinish.await(5, TimeUnit.SECONDS)) {
                        throw new AssertionError("registration release timed out");
                    }
                    registrationExited.set(true);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new AssertionError("registration critical section interrupted", e);
                }
            });
        }, "test-registration-critical-section");
        registration.start();
        assertTrue(registrationEntered.await(5, TimeUnit.SECONDS));

        Thread release = new Thread(() -> {
            try {
                allowRegistrationToFinish.await(100, TimeUnit.MILLISECONDS);
                allowRegistrationToFinish.countDown();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }, "test-registration-release");
        release.start();
        controller.destroy();

        assertTrue(registrationExited.get());
        assertTrue(booleanField(service, "serviceDestroyed"));
        registration.join(5000);
        release.join(5000);
    }

    @Test
    public void destroyClearsOneShotLocationListenerAndCallbackOwnership() throws Exception {
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService service = controller.get();
        LocationListener listener = new LocationListener() {
            @Override public void onLocationChanged(android.location.Location location) {}
            @Override public void onStatusChanged(String provider, int status, Bundle extras) {}
            @Override public void onProviderEnabled(String provider) {}
            @Override public void onProviderDisabled(String provider) {}
        };
        setField(service, "singleLocationListener", listener);
        setField(service, "singleLocationTimeoutHandler", new Handler(Looper.getMainLooper()));
        setField(service, "singleLocationTimeoutRunnable", (Runnable) () -> {});
        controller.destroy();

        assertNull(field(service, "singleLocationListener"));
        assertNull(field(service, "singleLocationTimeoutHandler"));
        assertNull(field(service, "singleLocationTimeoutRunnable"));
        assertNull(field(service, "batteryMonitor"));
        assertNull(field(service, "networkCallback"));
        assertNull(field(service, "wifiLanNetworkCallback"));
    }

    @Test
    public void registrationEntryPointsCannotRegisterAfterDestroy() throws Exception {
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService service = controller.get();
        controller.destroy();
        invokePrivate(service, "registerBatteryMonitor");
        invokePrivate(service, "registerNetworkCallback");
        invokePrivate(service, "startLocationUpdates");
        invokePrivate(service, "requestSingleLocationAndReport");

        assertTrue(booleanField(service, "serviceDestroyed"));
        assertNull(field(service, "batteryMonitor"));
        assertNull(field(service, "networkCallback"));
        assertNull(field(service, "wifiLanNetworkCallback"));
        assertNull(field(service, "singleLocationListener"));
        assertNull(field(service, "singleLocationTimeoutHandler"));
        assertNull(field(service, "singleLocationTimeoutRunnable"));
    }

    @Test
    public void liveRescueListenerDoesNotSchedulePeriodicNoOpRetry() throws Exception {
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService service = controller.get();
        setField(service, "isListeningForRescue", true);
        invokePrivate(service, "triggerRescueListener");
        assertFalse(((AtomicBoolean) field(service, "rescueListenerRetryScheduled")).get());
        controller.destroy();
    }


    @Test
    public void registrationEntrypointsAreRejectedAfterServiceDestroy() throws Exception {
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService service = controller.get();

        controller.destroy();

        ServiceRegistrationGate gate =
                (ServiceRegistrationGate) field(service, "registrationGate");
        assertTrue("destroy must close the registration gate", gate.isClosed());

        invokePrivate(service, "registerBatteryMonitor");
        invokePrivate(service, "registerNetworkCallback");
        invokePrivate(service, "startLocationUpdates");
        invokePrivate(service, "requestSingleLocationAndReport");

        assertNull(field(service, "batteryMonitor"));
        assertNull(field(service, "networkCallback"));
        assertNull(field(service, "wifiLanNetworkCallback"));
        assertNull(field(service, "singleLocationListener"));
    }
    @Test
    public void hotspotPathRefreshBurstCoalescesToOneFreshSnapshotRerun() throws Exception {
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService service = controller.get();
        java.util.concurrent.ThreadPoolExecutor maintenance =
                (java.util.concurrent.ThreadPoolExecutor) field(service, "maintenanceExecutor");
        CountDownLatch blockerEntered = new CountDownLatch(1);
        CountDownLatch releaseBlocker = new CountDownLatch(1);
        try {
            maintenance.execute(() -> {
                blockerEntered.countDown();
                try {
                    releaseBlocker.await();
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                }
            });
            assertTrue("maintenance worker must reach the deterministic queue barrier",
                    blockerEntered.await(2, TimeUnit.SECONDS));

            java.util.concurrent.atomic.AtomicInteger refreshRuns =
                    new java.util.concurrent.atomic.AtomicInteger();
            CountDownLatch twoRefreshPasses = new CountDownLatch(2);
            Runnable refreshCurrentSnapshot = () -> {
                refreshRuns.incrementAndGet();
                twoRefreshPasses.countDown();
            };
            Method executeMaintenance = TrackingService.class.getDeclaredMethod(
                    "executeMaintenance", String.class, Runnable.class);
            executeMaintenance.setAccessible(true);
            int queuedBeforeBurst = maintenance.getQueue().size();
            executeMaintenance.invoke(service, "hotspot-path-refresh", refreshCurrentSnapshot);
            executeMaintenance.invoke(service, "hotspot-path-refresh", refreshCurrentSnapshot);
            executeMaintenance.invoke(service, "hotspot-path-refresh", refreshCurrentSnapshot);

            assertEquals("three AP/tether events must add only one queued maintenance worker",
                    1, maintenance.getQueue().size() - queuedBeforeBurst);
            releaseBlocker.countDown();
            assertTrue("coalescer must run the latest snapshot pass plus one rerun",
                    twoRefreshPasses.await(2, TimeUnit.SECONDS));
            assertEquals("additional burst events must collapse into one fresh-snapshot rerun",
                    2, refreshRuns.get());
            java.util.concurrent.atomic.AtomicInteger hotspotState =
                    (java.util.concurrent.atomic.AtomicInteger)
                            ((java.util.concurrent.ConcurrentHashMap<?, ?>)
                                    field(service, "coalescedMaintenanceStates"))
                                    .get("hotspot-path-refresh");
            assertNotNull("hotspot coalescing state must be retained for diagnostics", hotspotState);
            long idleDeadlineNanos = System.nanoTime() + TimeUnit.SECONDS.toNanos(1);
            while (hotspotState.get() != 0 && System.nanoTime() < idleDeadlineNanos) {
                Thread.yield();
            }
            assertEquals("hotspot coalescing state must return to idle", 0, hotspotState.get());
        } finally {
            releaseBlocker.countDown();
            controller.destroy();
        }
    }


    @Test
    public void coalescedNetworkRefreshRetriesAfterMaintenanceQueueRejection() throws Exception {
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService service = controller.get();
        java.util.concurrent.ThreadPoolExecutor maintenance =
                (java.util.concurrent.ThreadPoolExecutor) field(service, "maintenanceExecutor");
        CountDownLatch blockerEntered = new CountDownLatch(1);
        CountDownLatch releaseBlocker = new CountDownLatch(1);
        CountDownLatch refreshExecuted = new CountDownLatch(1);
        java.util.concurrent.atomic.AtomicInteger refreshRuns =
                new java.util.concurrent.atomic.AtomicInteger();
        try {
            maintenance.execute(() -> {
                blockerEntered.countDown();
                try {
                    releaseBlocker.await();
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                }
            });
            assertTrue("maintenance worker must reach the deterministic queue barrier",
                    blockerEntered.await(2, TimeUnit.SECONDS));
            // Service creation may already have queued startup maintenance work.
            // Fill only the capacity that remains, and tolerate a concurrent producer
            // winning the final slot; the blocked worker makes queue occupancy stable.
            while (maintenance.getQueue().remainingCapacity() > 0) {
                try {
                    maintenance.execute(() -> { /* fill the bounded maintenance queue */ });
                } catch (java.util.concurrent.RejectedExecutionException saturated) {
                    break;
                }
            }
            assertEquals("test must saturate the bounded maintenance queue",
                    8, maintenance.getQueue().size());

            Method executeMaintenance = TrackingService.class.getDeclaredMethod(
                    "executeMaintenance", String.class, Runnable.class);
            executeMaintenance.setAccessible(true);
            executeMaintenance.invoke(service, "hotspot-path-refresh", (Runnable) () -> {
                refreshRuns.incrementAndGet();
                refreshExecuted.countDown();
            });
            assertEquals("rejected network refresh must not create an unbounded queue entry",
                    8, maintenance.getQueue().size());
            assertEquals("rejected refresh must be retained as one pending retry",
                    3, ((java.util.concurrent.atomic.AtomicInteger)
                            ((java.util.concurrent.ConcurrentHashMap<?, ?>)
                                    field(service, "coalescedMaintenanceStates"))
                                    .get("hotspot-path-refresh")).get());

            releaseBlocker.countDown();
            assertTrue("rejected network refresh must run after queue capacity returns",
                    refreshExecuted.await(3, TimeUnit.SECONDS));
            assertEquals("one rejected burst must produce one fresh-snapshot refresh",
                    1, refreshRuns.get());
        } finally {
            releaseBlocker.countDown();
            controller.destroy();
        }
    }



    private static void startLoopbackSecondaryListener(TrackingService service, String iface)
            throws Exception {
        LanPathLifecycle lifecycle = (LanPathLifecycle) field(service, "lanPathLifecycle");
        LanChatListenerRuntime runtime =
                (LanChatListenerRuntime) field(service, "lanChatListenerRuntime");
        LanNetworkPath path = LanNetworkPath.localInterfaceCandidate(iface,
                (Inet4Address) InetAddress.getByName("127.0.0.1"), 8, null);
        List<LanNetworkPath> completePlan = new ArrayList<>();
        LanPathLifecycle.Snapshot current = lifecycle.currentSnapshot();
        if (current != null) completePlan.addAll(current.paths());
        completePlan.add(path);
        lifecycle.reconcileCompletePlan(completePlan);
        LanPathVersion version = lifecycle.versionFor(path.identity());
        assertNotNull("loopback test path must have a current generation", version);
        Constructor<LanChatListenerPathPlan> planConstructor =
                LanChatListenerPathPlan.class.getDeclaredConstructor(LanNetworkPath.class, List.class);
        planConstructor.setAccessible(true);
        setField(service, "lanChatListenerPathPlan",
                planConstructor.newInstance(path, Collections.singletonList(path)));
        Method startListener = TrackingService.class.getDeclaredMethod(
                "startSecondaryLanChatListener", LanNetworkPath.class, LanPathVersion.class);
        startListener.setAccessible(true);
        startListener.invoke(service, path, version);
        String fingerprint = path.diagnosticFingerprint();
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3L);
        while (System.nanoTime() < deadline) {
            LanChatListenerInstance instance = runtime.getInstance(fingerprint);
            if (instance != null && instance.socket() != null && runtime.get(fingerprint) != null) {
                assertEquals("test must have exactly one unicast ingress path",
                        1, ((LanChatPathRegistry) field(service, "lanChatPathRegistry"))
                                .unicastListenerCount());
                return;
            }
            Thread.sleep(10L);
        }
        throw new AssertionError("loopback production listener did not become ready");
    }

    @Test
    public void chatMessageLostAckSurvivesServiceRestartAndRemainsIdempotent() throws Exception {
        final String senderId = "chat-e2e-restart-peer";
        final String messageId = "chat-e2e-lost-ack-" + System.nanoTime();
        final String body = "durable message survives receiver restart";
        DatagramSocket sender = new DatagramSocket(8887, InetAddress.getByName("127.0.0.1"));
        sender.setSoTimeout(3500);
        ServiceController<TrackingService> firstController =
                Robolectric.buildService(TrackingService.class).create();
        ServiceController<TrackingService> secondController = null;
        try {
            TrackingService first = firstController.get();
            Thread startup = (Thread) field(first, "startupThread");
            if (startup != null) {
                startup.interrupt();
                startup.join(1000L);
            }
            startLoopbackSecondaryListener(first, "test-chat-e2e-first");
            Method getPeerId = TrackingService.class.getDeclaredMethod("getUniqueDeviceId");
            getPeerId.setAccessible(true);
            String localPeerId = (String) getPeerId.invoke(first);
            Field secretField = TrackingService.class.getDeclaredField("RESCUE_SECRET");
            secretField.setAccessible(true);
            String secret = (String) secretField.get(null);
            // The first durable delivery succeeds, but the test deliberately discards its ACK.
            JSONObject message = LanP2pProtocol.create(
                    "chat.message", senderId, "android", "android-main");
            message.put("target_peer_id", localPeerId);
            message.put("message_id", messageId);
            message.put("body", body);
            message.put("display_name", "E2E Peer");
            message.put("created_at_ms", System.currentTimeMillis());
            byte[] messageBytes = LanP2pProtocol.encode(message, secret);
            sender.send(new DatagramPacket(messageBytes, messageBytes.length,
                    InetAddress.getByName("127.0.0.1"), 8888));
            DatagramPacket lostAck = new DatagramPacket(new byte[LanP2pProtocol.MAX_DATAGRAM_BYTES],
                    LanP2pProtocol.MAX_DATAGRAM_BYTES);
            sender.receive(lostAck);
            JSONObject firstAck = LanP2pProtocol.decode(
                    lostAck.getData(), lostAck.getOffset(), lostAck.getLength(),
                    secret);
            assertEquals("first attempt must produce a stored ACK", "chat.ack",
                    firstAck.optString("type"));

            LanChatStore firstStore = (LanChatStore) field(first, "lanChatStore");
            android.database.Cursor firstCount = firstStore.getReadableDatabase().rawQuery(
                    "SELECT COUNT(*) FROM lan_inbox WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?",
                    new String[]{"android:" + localPeerId, senderId, messageId});
            try {
                assertTrue(firstCount.moveToFirst());
                assertEquals("first receive must commit one durable Inbox row", 1, firstCount.getInt(0));
            } finally {
                firstCount.close();
            }

            // Simulate process/service loss after Inbox commit but before the sender records ACK.
            firstController.destroy();
            firstController = null;
            secondController = Robolectric.buildService(TrackingService.class).create();
            TrackingService second = secondController.get();
            Thread secondStartup = (Thread) field(second, "startupThread");
            if (secondStartup != null) {
                secondStartup.interrupt();
                secondStartup.join(1000L);
            }
            startLoopbackSecondaryListener(second, "test-chat-e2e-second");

            // Same message_id is retransmitted after restart. SQLite, not the in-memory
            // pending-receive map, must provide idempotency and allow the ACK to be repeated.
            sender.send(new DatagramPacket(messageBytes, messageBytes.length,
                    InetAddress.getByName("127.0.0.1"), 8888));
            DatagramPacket recoveredAck = new DatagramPacket(
                    new byte[LanP2pProtocol.MAX_DATAGRAM_BYTES],
                    LanP2pProtocol.MAX_DATAGRAM_BYTES);
            sender.receive(recoveredAck);
            JSONObject secondAck = LanP2pProtocol.decode(
                    recoveredAck.getData(), recoveredAck.getOffset(), recoveredAck.getLength(),
                    secret);
            assertEquals("retransmission after restart must receive another stored ACK",
                    "chat.ack", secondAck.optString("type"));
            assertEquals(messageId, secondAck.optString("message_id"));
            assertEquals(senderId, secondAck.optString("target_peer_id"));

            LanChatStore store = (LanChatStore) field(second, "lanChatStore");
            android.database.Cursor count = store.getReadableDatabase().rawQuery(
                    "SELECT COUNT(*) FROM lan_inbox WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?",
                    new String[]{"android:" + localPeerId, senderId, messageId});
            try {
                assertTrue(count.moveToFirst());
                assertEquals("duplicate delivery after service restart must not insert a second row",
                        1, count.getInt(0));
            } finally {
                count.close();
            }

            // Exercise the production ACK ingress handler against a fixed recipient row.
            // The endpoint is recorded as successfully sent evidence; an unrelated peer
            // cannot be added because the recipient snapshot is already frozen.
            String outgoingId = "chat-e2e-outgoing-" + System.nanoTime();
            java.util.Map<String, java.net.InetSocketAddress> fixedRecipients =
                    Collections.singletonMap(senderId,
                            new java.net.InetSocketAddress("127.0.0.1", 8887));
            assertTrue(store.enqueueWithRecipientSnapshot(outgoingId, localPeerId,
                    "outgoing fixed-recipient message", System.currentTimeMillis(), fixedRecipients));
            assertTrue(store.markAttempt(outgoingId, senderId, "127.0.0.1:8887", ""));
            assertTrue(store.recordSuccessfulSendEndpoint(
                    outgoingId, senderId, "127.0.0.1:8887"));
            JSONObject ack = LanP2pProtocol.create(
                    "chat.ack", senderId, "android", "android-main");
            ack.put("target_peer_id", localPeerId);
            ack.put("message_id", outgoingId);
            ack.put("status", "stored");
            byte[] ackBytes = LanP2pProtocol.encode(ack, secret);
            sender.send(new DatagramPacket(ackBytes, ackBytes.length,
                    InetAddress.getByName("127.0.0.1"), 8888));

            long ackDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3L);
            List<LanChatStore.Target> targets = Collections.emptyList();
            while (System.nanoTime() < ackDeadline) {
                targets = store.loadTargets(outgoingId);
                if (!targets.isEmpty() && "acked".equals(targets.get(0).status)) break;
                Thread.sleep(10L);
            }
            assertEquals("ACK must update the existing fixed target, not create another Peer",
                    1, targets.size());
            assertEquals(senderId, targets.get(0).peerId);
            assertEquals("acked", targets.get(0).status);
        } finally {
            sender.close();
            if (secondController != null) secondController.destroy();
            if (firstController != null) firstController.destroy();
        }
    }


    private static final class IsolatedLanChatDatabaseContext extends android.content.ContextWrapper {
        private final java.io.File databaseDirectory;
        IsolatedLanChatDatabaseContext(android.content.Context base, String namespace) {
            super(base);
            databaseDirectory = new java.io.File(base.getCacheDir(), "lan-chat-e2e-" + namespace);
            if (!databaseDirectory.exists() && !databaseDirectory.mkdirs()) {
                throw new IllegalStateException("Unable to create isolated SQLite directory");
            }
        }
        @Override public android.content.Context getApplicationContext() { return this; }
        @Override public java.io.File getDatabasePath(String name) {
            return new java.io.File(databaseDirectory, name);
        }
        @Override public android.database.sqlite.SQLiteDatabase openOrCreateDatabase(
                String name, int mode, android.database.sqlite.SQLiteDatabase.CursorFactory factory) {
            return android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(
                    getDatabasePath(name).getAbsolutePath(), factory);
        }
        @Override public android.database.sqlite.SQLiteDatabase openOrCreateDatabase(
                String name, int mode, android.database.sqlite.SQLiteDatabase.CursorFactory factory,
                android.database.DatabaseErrorHandler errorHandler) {
            return android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(
                    getDatabasePath(name).getAbsolutePath(), factory, errorHandler);
        }
        @Override public boolean deleteDatabase(String name) {
            java.io.File file = getDatabasePath(name);
            boolean deleted = !file.exists() || file.delete();
            new java.io.File(file.getPath() + "-wal").delete();
            new java.io.File(file.getPath() + "-shm").delete();
            return deleted;
        }
    }

    private static final class ServiceDatagramEndpoint {
        final TrackingService service;
        final LanNetworkPath path;
        final LanPathLifecycle lifecycle;
        final LanChatListenerRuntime runtime;
        final LanPathResourceOwner owner;
        final LanChatListenerRuntime.Lease lease;
        final LanChatDispatchContext context;
        final DatagramSocket socket;
        final LanChatStore store;

        ServiceDatagramEndpoint(TrackingService service, LanNetworkPath path,
                LanPathLifecycle lifecycle, LanChatListenerRuntime runtime,
                LanPathResourceOwner owner, LanChatListenerRuntime.Lease lease,
                LanChatDispatchContext context, DatagramSocket socket, LanChatStore store) {
            this.service = service;
            this.path = path;
            this.lifecycle = lifecycle;
            this.runtime = runtime;
            this.owner = owner;
            this.lease = lease;
            this.context = context;
            this.socket = socket;
            this.store = store;
        }

        void retire() {
            owner.revoke();
            runtime.remove(lease);
            if (!socket.isClosed()) socket.close();
        }
    }

    private static String getUniqueDeviceIdForTest(TrackingService service) throws Exception {
        Method method = TrackingService.class.getDeclaredMethod("getUniqueDeviceId");
        method.setAccessible(true);
        return (String) method.invoke(service);
    }

    private static void setTestDeviceId(TrackingService service, String peerId) {
        service.getSharedPreferences("device_finder_prefs", android.content.Context.MODE_PRIVATE)
                .edit().putString("saved_device_id", peerId).commit();
    }

    private static ServiceDatagramEndpoint installServiceDatagramEndpoint(
            TrackingService service, String iface, int port, String databaseNamespace)
            throws Exception {
        return installServiceDatagramEndpoint(service, iface,
                (Inet4Address) InetAddress.getByName("127.0.0.1"), 8, port, databaseNamespace);
    }

    private static ServiceDatagramEndpoint installServiceDatagramEndpoint(
            TrackingService service, String iface, Inet4Address localAddress,
            int prefixLength, int port, String databaseNamespace) throws Exception {
        Thread startup = (Thread) field(service, "startupThread");
        if (startup != null) {
            startup.interrupt();
            startup.join(1000L);
        }
        LanChatStore previousStore = (LanChatStore) field(service, "lanChatStore");
        if (previousStore != null) previousStore.close();
        LanChatStore isolatedStore = new LanChatStore(
                new IsolatedLanChatDatabaseContext(service, databaseNamespace));
        setField(service, "lanChatStore", isolatedStore);

        LanPathLifecycle lifecycle = (LanPathLifecycle) field(service, "lanPathLifecycle");
        LanChatListenerRuntime runtime =
                (LanChatListenerRuntime) field(service, "lanChatListenerRuntime");
        LanNetworkPath path = LanNetworkPath.localInterfaceCandidate(
                iface, localAddress, prefixLength, null);
        lifecycle.reconcileCompletePlan(Collections.singletonList(path));
        LanPathVersion version = lifecycle.versionFor(path.identity());
        assertNotNull("isolated service endpoint must have a current Path Version", version);
        LanPathResourceOwner owner = new LanPathResourceOwner(version, lifecycle);
        DatagramSocket socket = new DatagramSocket(port, localAddress);
        socket.setSoTimeout(3500);
        LanChatListenerRuntime.Lease lease = runtime.register(
                path.snapshotFingerprint(), socket, version, owner);
        LanChatDispatchContext context = LanChatDispatchContext.capture(
                runtime, socket, path.snapshotFingerprint(), lease.generation);
        assertNotNull("isolated service endpoint must capture its production Dispatch Context", context);
        return new ServiceDatagramEndpoint(service, path, lifecycle, runtime,
                owner, lease, context, socket, isolatedStore);
    }

    private static final class SiteLocalAddressInfo {
        final Inet4Address address;
        final int prefixLength;
        final String interfaceName;
        SiteLocalAddressInfo(Inet4Address address, int prefixLength, String interfaceName) {
            this.address = address;
            this.prefixLength = prefixLength;
            this.interfaceName = interfaceName;
        }
    }

    private static LanTransferPathSet singlePathPlanForLifecycleTest(LanNetworkPath path)
            throws Exception {
        Constructor<LanTransferPathSet> constructor =
                LanTransferPathSet.class.getDeclaredConstructor(List.class);
        constructor.setAccessible(true);
        return constructor.newInstance(Collections.singletonList(path));
    }

    private static Inet4Address broadcastForPrefix(Inet4Address address, int prefix)
            throws Exception {
        if (address == null || prefix < 1 || prefix > 30)
            throw new IllegalArgumentException("Test LAN prefix must be between /1 and /30");
        byte[] raw = address.getAddress();
        long value = ((raw[0] & 255L) << 24) | ((raw[1] & 255L) << 16)
                | ((raw[2] & 255L) << 8) | (raw[3] & 255L);
        long mask = (0xffffffffL << (32 - prefix)) & 0xffffffffL;
        long broadcast = (value & mask) | (~mask & 0xffffffffL);
        byte[] bytes = new byte[] {
                (byte) (broadcast >>> 24), (byte) (broadcast >>> 16),
                (byte) (broadcast >>> 8), (byte) broadcast };
        return (Inet4Address) InetAddress.getByAddress(bytes);
    }

    private static SiteLocalAddressInfo findSiteLocalAddressInfo() throws Exception {
        java.util.Enumeration<java.net.NetworkInterface> interfaces =
                java.net.NetworkInterface.getNetworkInterfaces();
        while (interfaces != null && interfaces.hasMoreElements()) {
            java.net.NetworkInterface networkInterface = interfaces.nextElement();
            if (!networkInterface.isUp() || networkInterface.isLoopback()) continue;
            for (java.net.InterfaceAddress candidate : networkInterface.getInterfaceAddresses()) {
                InetAddress address = candidate.getAddress();
                if (address instanceof Inet4Address && address.isSiteLocalAddress()
                        && !address.isLoopbackAddress() && !address.isAnyLocalAddress()) {
                    int prefix = candidate.getNetworkPrefixLength();
                    if (prefix < 1 || prefix > 32) prefix = 16;
                    return new SiteLocalAddressInfo((Inet4Address) address, prefix,
                            networkInterface.getName());
                }
            }
        }
        throw new AssertionError("CI host must expose one bindable site-local IPv4 interface");
    }

    private static void attachEndpointAsPrimarySender(ServiceDatagramEndpoint endpoint)
            throws Exception {
        LanChatListenerInstance instance = new LanChatListenerInstance(
                endpoint.path.snapshotFingerprint(), endpoint.lease.pathVersion, endpoint.owner);
        assertTrue(instance.attachSocket(endpoint.socket));
        setField(endpoint.service, "rescueSocketRef", endpoint.socket);
        setField(endpoint.service, "rescueSocketBoundPath", endpoint.path);
        setField(endpoint.service, "rescueSocketPathFingerprint", endpoint.path.snapshotFingerprint());
        setField(endpoint.service, "activeLanChatListenerInstance", instance);
        Constructor<LanChatListenerPathPlan> constructor =
                LanChatListenerPathPlan.class.getDeclaredConstructor(LanNetworkPath.class, List.class);
        constructor.setAccessible(true);
        setField(endpoint.service, "lanChatListenerPathPlan",
                constructor.newInstance(endpoint.path, Collections.singletonList(endpoint.path)));
    }

    private static DatagramPacket receiveDatagram(DatagramSocket socket) throws Exception {
        DatagramPacket packet = new DatagramPacket(new byte[4096], 4096);
        socket.receive(packet);
        return packet;
    }

    private static void awaitTargetStatus(LanChatStore store, String messageId,
            String peerId, String expectedStatus) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3L);
        while (System.nanoTime() < deadline) {
            List<LanChatStore.Target> targets = store.loadTargets(messageId);
            for (LanChatStore.Target target : targets) {
                if (peerId.equals(target.peerId) && expectedStatus.equals(target.status)) return;
            }
            Thread.sleep(10L);
        }
        throw new AssertionError("Outbox target did not reach status " + expectedStatus
                + " for " + messageId + " / " + peerId);
    }

    @Test
    public void twoServiceEndpointsCompleteChatMessageAckOverRealUdpAndIndependentSqlite()
            throws Exception {
        final String peerA = "android-e2e-peer-a";
        final String peerB = "android-e2e-peer-b";
        final String messageId = "two-service-chat-e2e-" + System.nanoTime();
        final String body = "two independent services over real loopback UDP";
        ServiceController<TrackingService> controllerA =
                Robolectric.buildService(TrackingService.class).create();
        ServiceController<TrackingService> controllerB =
                Robolectric.buildService(TrackingService.class).create();
        ServiceDatagramEndpoint endpointA = null;
        ServiceDatagramEndpoint endpointB = null;
        try {
            TrackingService serviceA = controllerA.get();
            TrackingService serviceB = controllerB.get();
            endpointA = installServiceDatagramEndpoint(
                    serviceA, "two-service-e2e-a", 8889, "sender-a");
            endpointB = installServiceDatagramEndpoint(
                    serviceB, "two-service-e2e-b", 8888, "receiver-b");
            assertFalse("sender and receiver must own independent SQLite helpers",
                    endpointA.store == endpointB.store);

            setTestDeviceId(serviceA, peerA);
            java.util.Map<String, java.net.InetSocketAddress> fixedRecipients =
                    Collections.singletonMap(peerB,
                            new java.net.InetSocketAddress("127.0.0.1", 8888));
            assertTrue(endpointA.store.enqueueWithRecipientSnapshot(messageId, peerA,
                    body, System.currentTimeMillis(), fixedRecipients));
            assertTrue(endpointA.store.markAttempt(messageId, peerB, "127.0.0.1:8888", ""));
            assertTrue(endpointA.store.recordSuccessfulSendEndpoint(
                    messageId, peerB, "127.0.0.1:8888"));
            Method packetBuilder = TrackingService.class.getDeclaredMethod(
                    "buildAuthenticatedLanChatPacket",
                    String.class, String.class, String.class, String.class);
            packetBuilder.setAccessible(true);
            byte[] messageBytes = (byte[]) packetBuilder.invoke(
                    serviceA, peerA, peerB, messageId, body);

            // The production receive handler authenticates target_peer_id against the
            // receiver's local identity, so establish B's test identity before ingress.
            setTestDeviceId(serviceB, peerB);

            // A -> B: the real production packet builder emits a UDP datagram from A's
            // bound socket; B's production authenticated receive handler commits its own DB.
            endpointA.socket.send(new DatagramPacket(messageBytes, messageBytes.length,
                    InetAddress.getByName("127.0.0.1"), 8888));
            assertTrue(endpointA.store.recordSuccessfulSendEndpoint(
                    messageId, peerB, "127.0.0.1:8888"));
            DatagramPacket firstMessage = receiveDatagram(endpointB.socket);
            assertEquals(8889, firstMessage.getPort());
            serviceB.handleSecondaryLanRealtimePacket(
                    endpointB.socket, firstMessage, android.os.SystemClock.elapsedRealtime(),
                    endpointB.context);

            // B -> A: receive and deliberately discard the first stored ACK to simulate loss.
            DatagramPacket lostAck = receiveDatagram(endpointA.socket);
            JSONObject lostAckEnvelope = LanP2pProtocol.decode(
                    lostAck.getData(), lostAck.getOffset(), lostAck.getLength(),
                    "your_private_secret_key");
            assertEquals("chat.ack", lostAckEnvelope.optString("type"));
            assertEquals(messageId, lostAckEnvelope.optString("message_id"));

            android.database.Cursor inboxAfterFirstDelivery =
                    endpointB.store.getReadableDatabase().rawQuery(
                            "SELECT COUNT(*) FROM lan_inbox WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?",
                            new String[]{"android:" + peerB, peerA, messageId});
            try {
                assertTrue(inboxAfterFirstDelivery.moveToFirst());
                assertEquals("receiver must commit before the first ACK is emitted",
                        1, inboxAfterFirstDelivery.getInt(0));
            } finally {
                inboxAfterFirstDelivery.close();
            }

            // Retransmit the same immutable message ID. B must not create another Inbox row,
            // but must repeat chat.ack so A can finish its own durable Outbox target.
            endpointA.socket.send(new DatagramPacket(messageBytes, messageBytes.length,
                    InetAddress.getByName("127.0.0.1"), 8888));
            DatagramPacket repeatedMessage = receiveDatagram(endpointB.socket);
            serviceB.handleSecondaryLanRealtimePacket(
                    endpointB.socket, repeatedMessage, android.os.SystemClock.elapsedRealtime(),
                    endpointB.context);
            DatagramPacket finalAck = receiveDatagram(endpointA.socket);
            JSONObject finalAckEnvelope = LanP2pProtocol.decode(
                    finalAck.getData(), finalAck.getOffset(), finalAck.getLength(),
                    "your_private_secret_key");
            assertEquals("chat.ack", finalAckEnvelope.optString("type"));
            assertEquals(messageId, finalAckEnvelope.optString("message_id"));
            setTestDeviceId(serviceA, peerA);
            serviceA.handleSecondaryLanRealtimePacket(
                    endpointA.socket, finalAck, android.os.SystemClock.elapsedRealtime(),
                    endpointA.context);
            awaitTargetStatus(endpointA.store, messageId, peerB, "acked");

            android.database.Cursor finalInboxCount = endpointB.store.getReadableDatabase().rawQuery(
                    "SELECT COUNT(*) FROM lan_inbox WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?",
                    new String[]{"android:" + peerB, peerA, messageId});
            try {
                assertTrue(finalInboxCount.moveToFirst());
                assertEquals("lost ACK retransmission must remain exactly-once in receiver SQLite",
                        1, finalInboxCount.getInt(0));
            } finally {
                finalInboxCount.close();
            }
            android.database.Cursor senderMustNotSeeReceiverInbox =
                    endpointA.store.getReadableDatabase().rawQuery(
                            "SELECT COUNT(*) FROM lan_inbox WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?",
                            new String[]{"android:" + peerB, peerA, messageId});
            try {
                assertTrue(senderMustNotSeeReceiverInbox.moveToFirst());
                assertEquals("independent sender DB must not contain receiver Inbox rows",
                        0, senderMustNotSeeReceiverInbox.getInt(0));
            } finally {
                senderMustNotSeeReceiverInbox.close();
            }
            List<LanChatStore.Target> finalTargets = endpointA.store.loadTargets(messageId);
            assertEquals("sender's fixed recipient snapshot must remain unchanged", 1, finalTargets.size());
            assertEquals(peerB, finalTargets.get(0).peerId);
            assertEquals("acked", finalTargets.get(0).status);
        } finally {
            if (endpointA != null) endpointA.retire();
            if (endpointB != null) endpointB.retire();
            controllerA.destroy();
            controllerB.destroy();
        }
    }

    @Test
    public void inboxCommitFailureDoesNotAckAndRetryAfterReceiverRestartRecovers()
            throws Exception {
        final String peerA = "android-precommit-peer-a";
        final String peerB = "android-precommit-peer-b";
        final String messageId = "precommit-recovery-" + System.nanoTime();
        final String body = "message must remain pending when receiver commit fails";
        final String receiverDatabaseNamespace = "precommit-receiver-" + System.nanoTime();
        FailFirstPersistSecondaryListenerService.failFirst =
                new java.util.concurrent.atomic.AtomicBoolean(true);
        CountDownLatch firstPersistAttempt = new CountDownLatch(1);
        FailFirstPersistSecondaryListenerService.persistAttempted = firstPersistAttempt;

        ServiceController<TrackingService> controllerA =
                Robolectric.buildService(TrackingService.class).create();
        ServiceController<FailFirstPersistSecondaryListenerService> controllerB1 =
                Robolectric.buildService(FailFirstPersistSecondaryListenerService.class).create();
        ServiceDatagramEndpoint endpointA = null;
        ServiceDatagramEndpoint endpointB1 = null;
        ServiceDatagramEndpoint endpointB2 = null;
        ServiceController<TrackingService> controllerB2 = null;
        try {
            TrackingService serviceA = controllerA.get();
            FailFirstPersistSecondaryListenerService serviceB1 = controllerB1.get();
            endpointA = installServiceDatagramEndpoint(
                    serviceA, "precommit-sender", 8889, "precommit-sender-" + System.nanoTime());
            endpointB1 = installServiceDatagramEndpoint(
                    serviceB1, "precommit-receiver-b1", 8888, receiverDatabaseNamespace);
            setTestDeviceId(serviceA, peerA);
            setTestDeviceId(serviceB1, peerB);

            java.util.Map<String, java.net.InetSocketAddress> fixedRecipients =
                    Collections.singletonMap(peerB,
                            new java.net.InetSocketAddress("127.0.0.1", 8888));
            assertTrue(endpointA.store.enqueueWithRecipientSnapshot(messageId, peerA,
                    body, System.currentTimeMillis(), fixedRecipients));
            assertTrue(endpointA.store.markAttempt(messageId, peerB, "127.0.0.1:8888", ""));
            Method packetBuilder = TrackingService.class.getDeclaredMethod(
                    "buildAuthenticatedLanChatPacket",
                    String.class, String.class, String.class, String.class);
            packetBuilder.setAccessible(true);
            byte[] immutablePacket = (byte[]) packetBuilder.invoke(
                    serviceA, peerA, peerB, messageId, body);

            endpointA.socket.send(new DatagramPacket(immutablePacket, immutablePacket.length,
                    InetAddress.getByName("127.0.0.1"), 8888));
            assertTrue("sender must persist the successful endpoint before accepting its ACK",
                    endpointA.store.recordSuccessfulSendEndpoint(
                            messageId, peerB, "127.0.0.1:8888"));
            DatagramPacket firstAttempt = receiveDatagram(endpointB1.socket);
            serviceB1.handleSecondaryLanRealtimePacket(endpointB1.socket, firstAttempt,
                    android.os.SystemClock.elapsedRealtime(), endpointB1.context);
            assertTrue("first persistence attempt must reach the injected pre-commit failure",
                    firstPersistAttempt.await(3L, TimeUnit.SECONDS));

            android.database.Cursor emptyInbox = endpointB1.store.getReadableDatabase().rawQuery(
                    "SELECT COUNT(*) FROM lan_inbox WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?",
                    new String[]{"android:" + peerB, peerA, messageId});
            try {
                assertTrue(emptyInbox.moveToFirst());
                assertEquals("failed Inbox commit must leave no durable row", 0, emptyInbox.getInt(0));
            } finally {
                emptyInbox.close();
            }

            endpointA.socket.setSoTimeout(450);
            try {
                receiveDatagram(endpointA.socket);
                throw new AssertionError("receiver must not ACK a message whose Inbox commit failed");
            } catch (SocketTimeoutException expectedNoAck) {
                // No durable Inbox commit means no stored ACK.
            }

            // Recreate the receiver against the same durable database and resend the
            // exact immutable packet. The fixed recipient is not expanded or rewritten.
            endpointB1.retire();
            endpointB1 = null;
            controllerB1.destroy();
            controllerB2 = Robolectric.buildService(TrackingService.class).create();
            TrackingService serviceB2 = controllerB2.get();
            endpointB2 = installServiceDatagramEndpoint(
                    serviceB2, "precommit-receiver-b2", 8888, receiverDatabaseNamespace);
            setTestDeviceId(serviceB2, peerB);
            endpointA.socket.setSoTimeout(3500);
            endpointA.socket.send(new DatagramPacket(immutablePacket, immutablePacket.length,
                    InetAddress.getByName("127.0.0.1"), 8888));
            DatagramPacket retriedMessage = receiveDatagram(endpointB2.socket);
            serviceB2.handleSecondaryLanRealtimePacket(endpointB2.socket, retriedMessage,
                    android.os.SystemClock.elapsedRealtime(), endpointB2.context);
            DatagramPacket storedAck = receiveDatagram(endpointA.socket);
            JSONObject ackEnvelope = LanP2pProtocol.decode(
                    storedAck.getData(), storedAck.getOffset(), storedAck.getLength(),
                    "your_private_secret_key");
            assertEquals("chat.ack", ackEnvelope.optString("type"));
            assertEquals(messageId, ackEnvelope.optString("message_id"));
            setTestDeviceId(serviceA, peerA);
            serviceA.handleSecondaryLanRealtimePacket(endpointA.socket, storedAck,
                    android.os.SystemClock.elapsedRealtime(), endpointA.context);
            awaitTargetStatus(endpointA.store, messageId, peerB, "acked");

            android.database.Cursor recoveredInbox = endpointB2.store.getReadableDatabase().rawQuery(
                    "SELECT COUNT(*),MAX(body) FROM lan_inbox WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?",
                    new String[]{"android:" + peerB, peerA, messageId});
            try {
                assertTrue(recoveredInbox.moveToFirst());
                assertEquals("successful retry must create exactly one Inbox row",
                        1, recoveredInbox.getInt(0));
                assertEquals(body, recoveredInbox.getString(1));
            } finally {
                recoveredInbox.close();
            }
            List<LanChatStore.Target> targets = endpointA.store.loadTargets(messageId);
            assertEquals("retry must preserve the original fixed recipient set", 1, targets.size());
            assertEquals(peerB, targets.get(0).peerId);
            assertEquals("acked", targets.get(0).status);
        } finally {
            if (endpointA != null) endpointA.retire();
            if (endpointB1 != null) endpointB1.retire();
            if (endpointB2 != null) endpointB2.retire();
            if (controllerB2 != null) controllerB2.destroy();
            controllerB1.destroy();
            controllerA.destroy();
            FailFirstPersistSecondaryListenerService.failFirst = null;
            FailFirstPersistSecondaryListenerService.persistAttempted = null;
        }
    }

    @Test
    public void receiverProcessRestartReplaysDuplicateMessageFromDurableInboxAndReacks()
            throws Exception {
        final String peerA = "android-restart-peer-a";
        final String peerB = "android-restart-peer-b";
        final String messageId = "receiver-restart-dedupe-" + System.nanoTime();
        final String body = "same immutable message survives receiver process restart";
        final String receiverDatabaseNamespace = "restart-receiver-" + System.nanoTime();
        ServiceController<TrackingService> controllerA =
                Robolectric.buildService(TrackingService.class).create();
        ServiceController<TrackingService> controllerB1 =
                Robolectric.buildService(TrackingService.class).create();
        ServiceDatagramEndpoint endpointA = null;
        ServiceDatagramEndpoint endpointB1 = null;
        ServiceDatagramEndpoint endpointB2 = null;
        ServiceController<TrackingService> controllerB2 = null;
        try {
            TrackingService serviceA = controllerA.get();
            TrackingService serviceB1 = controllerB1.get();
            endpointA = installServiceDatagramEndpoint(
                    serviceA, "receiver-restart-a", 8889, "restart-sender-" + System.nanoTime());
            endpointB1 = installServiceDatagramEndpoint(
                    serviceB1, "receiver-restart-b1", 8888, receiverDatabaseNamespace);
            setTestDeviceId(serviceA, peerA);
            setTestDeviceId(serviceB1, peerB);

            java.util.Map<String, java.net.InetSocketAddress> fixedRecipients =
                    Collections.singletonMap(peerB,
                            new java.net.InetSocketAddress("127.0.0.1", 8888));
            assertTrue(endpointA.store.enqueueWithRecipientSnapshot(messageId, peerA,
                    body, System.currentTimeMillis(), fixedRecipients));
            assertTrue(endpointA.store.markAttempt(messageId, peerB, "127.0.0.1:8888", ""));
            Method packetBuilder = TrackingService.class.getDeclaredMethod(
                    "buildAuthenticatedLanChatPacket",
                    String.class, String.class, String.class, String.class);
            packetBuilder.setAccessible(true);
            byte[] messageBytes = (byte[]) packetBuilder.invoke(
                    serviceA, peerA, peerB, messageId, body);

            // First receiver process commits Inbox and emits ACK; deliberately lose that ACK.
            endpointA.socket.send(new DatagramPacket(messageBytes, messageBytes.length,
                    InetAddress.getByName("127.0.0.1"), 8888));
            assertTrue(endpointA.store.recordSuccessfulSendEndpoint(
                    messageId, peerB, "127.0.0.1:8888"));
            DatagramPacket firstMessage = receiveDatagram(endpointB1.socket);
            serviceB1.handleSecondaryLanRealtimePacket(endpointB1.socket, firstMessage,
                    android.os.SystemClock.elapsedRealtime(), endpointB1.context);
            DatagramPacket lostAck = receiveDatagram(endpointA.socket);
            JSONObject firstAck = LanP2pProtocol.decode(
                    lostAck.getData(), lostAck.getOffset(), lostAck.getLength(),
                    "your_private_secret_key");
            assertEquals("chat.ack", firstAck.optString("type"));
            assertEquals(messageId, firstAck.optString("message_id"));

            android.database.Cursor firstInbox = endpointB1.store.getReadableDatabase().rawQuery(
                    "SELECT COUNT(*),MAX(body) FROM lan_inbox "
                            + "WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?",
                    new String[]{"android:" + peerB, peerA, messageId});
            try {
                assertTrue(firstInbox.moveToFirst());
                assertEquals(1, firstInbox.getInt(0));
                assertEquals(body, firstInbox.getString(1));
            } finally {
                firstInbox.close();
            }

            // Destroy the actual receiver Service and its SQLite helper. The next Service
            // opens the same isolated database namespace, modeling process/service restart.
            endpointB1.retire();
            endpointB1 = null;
            controllerB1.destroy();

            controllerB2 = Robolectric.buildService(TrackingService.class).create();
            TrackingService serviceB2 = controllerB2.get();
            endpointB2 = installServiceDatagramEndpoint(
                    serviceB2, "receiver-restart-b2", 8888, receiverDatabaseNamespace);
            setTestDeviceId(serviceB2, peerB);

            // A retries the exact packet/message ID after restart. Durable Inbox uniqueness,
            // not the in-memory pendingReceive map, must suppress duplicate storage and re-ACK.
            endpointA.socket.send(new DatagramPacket(messageBytes, messageBytes.length,
                    InetAddress.getByName("127.0.0.1"), 8888));
            DatagramPacket repeatedMessage = receiveDatagram(endpointB2.socket);
            serviceB2.handleSecondaryLanRealtimePacket(endpointB2.socket, repeatedMessage,
                    android.os.SystemClock.elapsedRealtime(), endpointB2.context);
            DatagramPacket recoveryAck = receiveDatagram(endpointA.socket);
            JSONObject recoveryEnvelope = LanP2pProtocol.decode(
                    recoveryAck.getData(), recoveryAck.getOffset(), recoveryAck.getLength(),
                    "your_private_secret_key");
            assertEquals("restarted receiver must re-ACK the durable duplicate",
                    "chat.ack", recoveryEnvelope.optString("type"));
            assertEquals(messageId, recoveryEnvelope.optString("message_id"));
            setTestDeviceId(serviceA, peerA);
            serviceA.handleSecondaryLanRealtimePacket(endpointA.socket, recoveryAck,
                    android.os.SystemClock.elapsedRealtime(), endpointA.context);
            awaitTargetStatus(endpointA.store, messageId, peerB, "acked");

            android.database.Cursor finalInbox = endpointB2.store.getReadableDatabase().rawQuery(
                    "SELECT COUNT(*),MAX(body) FROM lan_inbox "
                            + "WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?",
                    new String[]{"android:" + peerB, peerA, messageId});
            try {
                assertTrue(finalInbox.moveToFirst());
                assertEquals("receiver restart must not duplicate the durable Inbox row",
                        1, finalInbox.getInt(0));
                assertEquals(body, finalInbox.getString(1));
            } finally {
                finalInbox.close();
            }
            List<LanChatStore.Target> targets = endpointA.store.loadTargets(messageId);
            assertEquals(1, targets.size());
            assertEquals("fixed recipient remains the original peer", peerB, targets.get(0).peerId);
            assertEquals("acked", targets.get(0).status);

            // Recover the legacy UI projection after the durable ACK boundary.
            setTestDeviceId(serviceB2, peerB);
            Method projection = TrackingService.class.getDeclaredMethod("projectUndisplayedLanChatInbox");
            projection.setAccessible(true);
            projection.invoke(serviceB2);
            android.content.SharedPreferences prefs = serviceB2.getSharedPreferences(
                    "device_finder_prefs", android.content.Context.MODE_PRIVATE);
            String historyAfterRecovery = prefs.getString("chat_history", "");
            assertTrue("restart projection must restore the durable message into chat history",
                    historyAfterRecovery.contains(body));
            assertTrue("projection must persist the stable message ID",
                    prefs.getString("lan_chat_received_message_ids", "").contains(peerA + ":" + messageId));
            projection.invoke(serviceB2);
            assertEquals("replayed projection must not duplicate the visible message",
                    1, countOccurrences(prefs.getString("chat_history", ""), body));
            android.database.Cursor displayed = endpointB2.store.getReadableDatabase().rawQuery(
                    "SELECT displayed FROM lan_inbox WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?",
                    new String[]{"android:" + peerB, peerA, messageId});
            try {
                assertTrue(displayed.moveToFirst());
                assertEquals("successful recovery projection must mark the Inbox row displayed",
                        1, displayed.getInt(0));
            } finally {
                displayed.close();
            }
        } finally {
            if (endpointA != null) endpointA.retire();
            if (endpointB1 != null) endpointB1.retire();
            if (endpointB2 != null) endpointB2.retire();
            if (controllerB2 != null) controllerB2.destroy();
            controllerB1.destroy();
            controllerA.destroy();
        }
    }


    @Test
    public void senderRestartAfterAckLedgerFailureReplaysAckWithoutDuplicateInbox()
            throws Exception {
        final String peerA = "android-ack-restart-a";
        final String peerB = "android-ack-restart-b";
        final String messageId = "sender-ack-restart-" + System.nanoTime();
        final String body = "sender must recover a stored ACK after its ledger commit fails";
        final String senderDatabaseNamespace = "ack-restart-sender-" + System.nanoTime();
        ServiceController<TrackingService> controllerA1 =
                Robolectric.buildService(TrackingService.class).create();
        ServiceController<TrackingService> controllerA2 = null;
        ServiceController<TrackingService> controllerB =
                Robolectric.buildService(TrackingService.class).create();
        ServiceDatagramEndpoint endpointA1 = null;
        ServiceDatagramEndpoint endpointA2 = null;
        ServiceDatagramEndpoint endpointB = null;
        try {
            TrackingService serviceA1 = controllerA1.get();
            TrackingService serviceB = controllerB.get();
            endpointA1 = installServiceDatagramEndpoint(
                    serviceA1, "ack-restart-a1", 8889, senderDatabaseNamespace);
            endpointB = installServiceDatagramEndpoint(
                    serviceB, "ack-restart-b", 8888, "ack-restart-receiver");
            setTestDeviceId(serviceA1, peerA);
            setTestDeviceId(serviceB, peerB);

            java.util.Map<String, java.net.InetSocketAddress> fixedRecipients = Collections.singletonMap(peerB,
                    new java.net.InetSocketAddress("127.0.0.1", 8888));
            assertTrue(endpointA1.store.enqueueWithRecipientSnapshot(messageId, peerA,
                    body, System.currentTimeMillis(), fixedRecipients));
            assertTrue(endpointA1.store.markAttempt(messageId, peerB, "127.0.0.1:8888", ""));
            Method packetBuilder = TrackingService.class.getDeclaredMethod(
                    "buildAuthenticatedLanChatPacket",
                    String.class, String.class, String.class, String.class);
            packetBuilder.setAccessible(true);
            byte[] immutablePacket = (byte[]) packetBuilder.invoke(
                    serviceA1, peerA, peerB, messageId, body);

            endpointA1.socket.send(new DatagramPacket(immutablePacket, immutablePacket.length,
                    InetAddress.getByName("127.0.0.1"), 8888));
            assertTrue(endpointA1.store.recordSuccessfulSendEndpoint(
                    messageId, peerB, "127.0.0.1:8888"));
            DatagramPacket firstMessage = receiveDatagram(endpointB.socket);
            serviceB.handleSecondaryLanRealtimePacket(endpointB.socket, firstMessage,
                    android.os.SystemClock.elapsedRealtime(), endpointB.context);
            DatagramPacket firstAck = receiveDatagram(endpointA1.socket);
            JSONObject firstAckEnvelope = LanP2pProtocol.decode(
                    firstAck.getData(), firstAck.getOffset(), firstAck.getLength(),
                    "your_private_secret_key");
            assertEquals("chat.ack", firstAckEnvelope.optString("type"));
            assertEquals(messageId, firstAckEnvelope.optString("message_id"));

            // Force the durable target update to fail after the ACK has reached A1.
            // The production handler must fail closed and leave the fixed target pending.
            endpointA1.store.getWritableDatabase().execSQL(
                    "CREATE TRIGGER fail_ack_ledger_commit BEFORE UPDATE OF status ON lan_outbox_targets "
                    + "WHEN OLD.message_id='" + messageId + "' "
                    + "BEGIN SELECT RAISE(ABORT, 'injected ACK ledger failure'); END");
            setTestDeviceId(serviceA1, peerA);
            serviceA1.handleSecondaryLanRealtimePacket(endpointA1.socket, firstAck,
                    android.os.SystemClock.elapsedRealtime(), endpointA1.context);
            Thread.sleep(300L);
            List<LanChatStore.Target> beforeRestart = endpointA1.store.loadTargets(messageId);
            assertEquals(1, beforeRestart.size());
            assertFalse("failed ACK ledger transaction must not confirm the target",
                    "acked".equals(beforeRestart.get(0).status));

            // Destroy sender Service and reopen the same durable Outbox namespace.
            endpointA1.retire();
            endpointA1 = null;
            controllerA1.destroy();
            controllerA1 = null;
            controllerA2 = Robolectric.buildService(TrackingService.class).create();
            TrackingService serviceA2 = controllerA2.get();
            endpointA2 = installServiceDatagramEndpoint(
                    serviceA2, "ack-restart-a2", 8889, senderDatabaseNamespace);
            setTestDeviceId(serviceA2, peerA);
            List<LanChatStore.Target> reopened = endpointA2.store.loadTargets(messageId);
            assertEquals("sender restart must preserve the exact fixed recipient", 1, reopened.size());
            assertEquals(peerB, reopened.get(0).peerId);
            assertFalse("sender restart must not invent an ACK after failed commit",
                    "acked".equals(reopened.get(0).status));

            // Retransmit identical bytes/message_id. B's durable Inbox deduplicates and re-ACKs.
            setTestDeviceId(serviceB, peerB);
            endpointA2.socket.send(new DatagramPacket(immutablePacket, immutablePacket.length,
                    InetAddress.getByName("127.0.0.1"), 8888));
            DatagramPacket duplicateMessage = receiveDatagram(endpointB.socket);
            serviceB.handleSecondaryLanRealtimePacket(endpointB.socket, duplicateMessage,
                    android.os.SystemClock.elapsedRealtime(), endpointB.context);
            DatagramPacket replayedAck = receiveDatagram(endpointA2.socket);
            JSONObject replayedEnvelope = LanP2pProtocol.decode(
                    replayedAck.getData(), replayedAck.getOffset(), replayedAck.getLength(),
                    "your_private_secret_key");
            assertEquals("receiver must re-ACK the durable duplicate", "chat.ack",
                    replayedEnvelope.optString("type"));
            assertEquals(messageId, replayedEnvelope.optString("message_id"));

            // Remove the injected failure only after the ACK is received, then run the
            // real authenticated ACK ingress and SQLite target mutation on the new sender.
            endpointA2.store.getWritableDatabase().execSQL("DROP TRIGGER IF EXISTS fail_ack_ledger_commit");
            setTestDeviceId(serviceA2, peerA);
            serviceA2.handleSecondaryLanRealtimePacket(endpointA2.socket, replayedAck,
                    android.os.SystemClock.elapsedRealtime(), endpointA2.context);
            awaitTargetStatus(endpointA2.store, messageId, peerB, "acked");

            android.database.Cursor inbox = endpointB.store.getReadableDatabase().rawQuery(
                    "SELECT COUNT(*),MAX(body) FROM lan_inbox "
                            + "WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?",
                    new String[]{"android:" + peerB, peerA, messageId});
            try {
                assertTrue(inbox.moveToFirst());
                assertEquals("ACK replay must not duplicate the receiver Inbox", 1, inbox.getInt(0));
                assertEquals(body, inbox.getString(1));
            } finally {
                inbox.close();
            }
            List<LanChatStore.Target> finalTargets = endpointA2.store.loadTargets(messageId);
            assertEquals(1, finalTargets.size());
            assertEquals(peerB, finalTargets.get(0).peerId);
            assertEquals("acked", finalTargets.get(0).status);
        } finally {
            if (endpointA1 != null) endpointA1.retire();
            if (endpointA2 != null) endpointA2.retire();
            if (endpointB != null) endpointB.retire();
            if (controllerA2 != null) controllerA2.destroy();
            if (controllerA1 != null) controllerA1.destroy();
            controllerB.destroy();
        }
    }

    @Test
    public void inboxProjectionCommitBeforeDisplayedMarkerSurvivesRestartIdempotently()
            throws Exception {
        final String peerA = "android-projection-restart-peer";
        final String peerB = "android-projection-restart-local";
        final String messageId = "projection-commit-gap-" + System.nanoTime();
        final String body = "history commit must not duplicate after marker failure";
        final String receiverDatabaseNamespace = "projection-restart-" + System.nanoTime();
        ServiceController<TrackingService> controllerB1 =
                Robolectric.buildService(TrackingService.class).create();
        ServiceController<TrackingService> controllerB2 = null;
        ServiceDatagramEndpoint endpointB1 = null;
        ServiceDatagramEndpoint endpointB2 = null;
        try {
            TrackingService serviceB1 = controllerB1.get();
            endpointB1 = installServiceDatagramEndpoint(
                    serviceB1, "projection-restart-b1", 8888, receiverDatabaseNamespace);
            setTestDeviceId(serviceB1, peerB);
            assertTrue(endpointB1.store.storeIncoming("android:" + peerB, peerA, messageId,
                    body, "Projection Peer", System.currentTimeMillis(), "12:34"));

            // The trigger aborts only the SQLite displayed marker, after the production
            // projection has successfully committed chat history and the stable-ID index.
            endpointB1.store.getWritableDatabase().execSQL(
                    "CREATE TRIGGER fail_inbox_display_marker BEFORE UPDATE OF displayed ON lan_inbox "
                    + "WHEN OLD.message_id='" + messageId + "' "
                    + "BEGIN SELECT RAISE(ABORT, 'injected displayed marker failure'); END");
            Method projection = TrackingService.class.getDeclaredMethod("projectUndisplayedLanChatInbox");
            projection.setAccessible(true);
            projection.invoke(serviceB1);

            android.content.SharedPreferences prefsB1 = serviceB1.getSharedPreferences(
                    "device_finder_prefs", android.content.Context.MODE_PRIVATE);
            String firstHistory = prefsB1.getString("chat_history", "");
            String firstIds = prefsB1.getString("lan_chat_received_message_ids", "");
            assertTrue("history must commit before the displayed marker update", firstHistory.contains(body));
            assertTrue("stable ID must commit with history", firstIds.contains(peerA + ":" + messageId));
            android.database.Cursor beforeRestart = endpointB1.store.getReadableDatabase().rawQuery(
                    "SELECT displayed FROM lan_inbox WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?",
                    new String[]{"android:" + peerB, peerA, messageId});
            try {
                assertTrue(beforeRestart.moveToFirst());
                assertEquals("injected failure must leave the durable row replayable",
                        0, beforeRestart.getInt(0));
            } finally {
                beforeRestart.close();
            }

            endpointB1.retire();
            endpointB1 = null;
            controllerB1.destroy();
            controllerB1 = null;
            controllerB2 = Robolectric.buildService(TrackingService.class).create();
            TrackingService serviceB2 = controllerB2.get();
            endpointB2 = installServiceDatagramEndpoint(
                    serviceB2, "projection-restart-b2", 8888, receiverDatabaseNamespace);
            setTestDeviceId(serviceB2, peerB);
            endpointB2.store.getWritableDatabase().execSQL(
                    "DROP TRIGGER IF EXISTS fail_inbox_display_marker");

            Method replayProjection = TrackingService.class.getDeclaredMethod(
                    "projectUndisplayedLanChatInbox");
            replayProjection.setAccessible(true);
            replayProjection.invoke(serviceB2);
            android.content.SharedPreferences prefsB2 = serviceB2.getSharedPreferences(
                    "device_finder_prefs", android.content.Context.MODE_PRIVATE);
            assertEquals("restart must not append the already-committed history a second time",
                    1, countOccurrences(prefsB2.getString("chat_history", ""), body));
            assertTrue("stable message ID must survive service restart",
                    prefsB2.getString("lan_chat_received_message_ids", "")
                            .contains(peerA + ":" + messageId));
            android.database.Cursor afterRestart = endpointB2.store.getReadableDatabase().rawQuery(
                    "SELECT COUNT(*),MIN(displayed),MAX(body) FROM lan_inbox "
                            + "WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?",
                    new String[]{"android:" + peerB, peerA, messageId});
            try {
                assertTrue(afterRestart.moveToFirst());
                assertEquals(1, afterRestart.getInt(0));
                assertEquals("replayed projection must finally commit displayed=1",
                        1, afterRestart.getInt(1));
                assertEquals(body, afterRestart.getString(2));
            } finally {
                afterRestart.close();
            }
        } finally {
            if (endpointB1 != null) endpointB1.retire();
            if (endpointB2 != null) endpointB2.retire();
            if (controllerB2 != null) controllerB2.destroy();
            if (controllerB1 != null) controllerB1.destroy();
        }
    }

    @Test
    public void delayedAckFromRetiredPathCannotConfirmFixedOutboxTarget() throws Exception {
        final String localPeer = "android-stale-ack-local";
        final String remotePeer = "android-stale-ack-remote";
        final String messageId = "retired-path-ack-" + System.nanoTime();
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        ServiceDatagramEndpoint endpoint = null;
        DatagramSocket remote = null;
        try {
            TrackingService service = controller.get();
            endpoint = installServiceDatagramEndpoint(
                    service, "retired-path-ack-test", 8888, "retired-path");
            setTestDeviceId(service, localPeer);
            java.util.Map<String, java.net.InetSocketAddress> fixedRecipients =
                    Collections.singletonMap(remotePeer,
                            new java.net.InetSocketAddress("127.0.0.1", 8887));
            assertTrue(endpoint.store.enqueueWithRecipientSnapshot(messageId, localPeer,
                    "must remain pending after stale ACK", System.currentTimeMillis(), fixedRecipients));
            assertTrue(endpoint.store.markAttempt(messageId, remotePeer, "127.0.0.1:8887", ""));
            assertTrue(endpoint.store.recordSuccessfulSendEndpoint(
                    messageId, remotePeer, "127.0.0.1:8887"));

            remote = new DatagramSocket(8887, InetAddress.getByName("127.0.0.1"));
            JSONObject ack = LanP2pProtocol.create(
                    "chat.ack", remotePeer, "android", "android-main");
            ack.put("target_peer_id", localPeer);
            ack.put("message_id", messageId);
            ack.put("status", "stored");
            byte[] ackBytes = LanP2pProtocol.encode(ack, "your_private_secret_key");
            remote.send(new DatagramPacket(ackBytes, ackBytes.length,
                    InetAddress.getByName("127.0.0.1"), 8888));
            DatagramPacket delayedAck = receiveDatagram(endpoint.socket);

            // The UDP packet was already received, but its handler is delayed until after
            // the old Path Owner/Lease is retired. No ingress receipt may be minted now.
            endpoint.owner.revoke();
            endpoint.runtime.remove(endpoint.lease);
            endpoint.lifecycle.reconcileCompletePlan(Collections.emptyList());
            assertFalse("retired Path context must no longer authorize ACK persistence",
                    endpoint.context.isCurrent());
            endpoint.socket.close();
            Method captureReceipt = TrackingService.class.getDeclaredMethod(
                    "captureLanChatAckIngressReceipt", String.class, String.class,
                    InetAddress.class, int.class, LanChatDispatchContext.class,
                    String.class, int.class);
            captureReceipt.setAccessible(true);
            Object staleReceipt = captureReceipt.invoke(service, messageId, remotePeer,
                    InetAddress.getByName("127.0.0.1"), 8887, endpoint.context, "chat.ack", -1);
            assertNull("retired ingress must not mint an ACK persistence receipt", staleReceipt);

            service.handleSecondaryLanRealtimePacket(
                    endpoint.socket, delayedAck, android.os.SystemClock.elapsedRealtime(),
                    endpoint.context);
            Method processAck = TrackingService.class.getDeclaredMethod(
                    "processAuthenticatedLanChatAck", String.class, String.class,
                    InetAddress.class, int.class, LanChatStore.class,
                    LanChatDispatchContext.class, long.class, boolean.class,
                    LanChatAckIngressReceipt.class);
            processAck.setAccessible(true);
            processAck.invoke(service, messageId, remotePeer, InetAddress.getByName("127.0.0.1"),
                    8887, endpoint.store, endpoint.context,
                    android.os.SystemClock.elapsedRealtime(), false, null);

            Object ackExecutorValue = field(service, "lanChatAckExecutor");
            assertTrue("ACK worker must be a ThreadPoolExecutor",
                    ackExecutorValue instanceof java.util.concurrent.ThreadPoolExecutor);
            java.util.concurrent.ThreadPoolExecutor ackExecutor =
                    (java.util.concurrent.ThreadPoolExecutor) ackExecutorValue;
            long idleDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2L);
            while (System.nanoTime() < idleDeadline
                    && (ackExecutor.getActiveCount() != 0 || !ackExecutor.getQueue().isEmpty())) {
                Thread.sleep(10L);
            }
            assertEquals("stale ACK worker must finish before state is inspected",
                    0, ackExecutor.getActiveCount());
            assertTrue(ackExecutor.getQueue().isEmpty());

            List<LanChatStore.Target> targets = endpoint.store.loadTargets(messageId);
            assertEquals(1, targets.size());
            assertEquals(remotePeer, targets.get(0).peerId);
            assertEquals(LanChatDeliveryState.TARGET_ATTEMPT_RESERVED, targets.get(0).status);
        } finally {
            if (remote != null) remote.close();
            if (endpoint != null) endpoint.retire();
            controller.destroy();
        }
    }


    @Test
    public void pathRefreshListenerReadyAutomaticallyResumesProductionOutboxToRealAck()
            throws Exception {
        final String peerA = "android-path-resume-a";
        final String peerB = "android-path-resume-b";
        final String messageId = "path-resume-e2e-" + System.nanoTime();
        final String body = "path refresh resumes the original durable Outbox message";
        final String secret = "your_private_secret_key";
        final SiteLocalAddressInfo local = findSiteLocalAddressInfo();
        final Inet4Address localAddress = local.address;
        final int firstPrefix = Math.min(local.prefixLength, 24);
        final int currentPrefix = firstPrefix + 1;
        ServiceController<RealPrimaryListenerService> controllerA =
                Robolectric.buildService(RealPrimaryListenerService.class).create();
        ServiceController<TrackingService> controllerB =
                Robolectric.buildService(TrackingService.class).create();
        ServiceDatagramEndpoint endpointB = null;
        try {
            RealPrimaryListenerService serviceA = controllerA.get();
            TrackingService serviceB = controllerB.get();
            Thread startupA = (Thread) field(serviceA, "startupThread");
            if (startupA != null) {
                startupA.interrupt();
                startupA.join(1000L);
            }

            LanPathLifecycle lifecycleA =
                    (LanPathLifecycle) field(serviceA, "lanPathLifecycle");
            LanChatListenerRuntime runtimeA =
                    (LanChatListenerRuntime) field(serviceA, "lanChatListenerRuntime");
            Method refresh = TrackingService.class.getDeclaredMethod(
                    "refreshLanChatListenerPathPlan", String.class,
                    LanTransferPathSet.class, android.net.Network.class);
            refresh.setAccessible(true);

            setTestDeviceId(serviceA, peerA);
            LanChatStore storeA = (LanChatStore) field(serviceA, "lanChatStore");
            java.util.Map<String, java.net.InetSocketAddress> frozenRecipients =
                    Collections.singletonMap(peerB,
                            new java.net.InetSocketAddress(localAddress, 8889));
            assertTrue("message must be durably queued before Listener readiness",
                    storeA.enqueueWithRecipientSnapshot(messageId, peerA, body,
                            System.currentTimeMillis(), frozenRecipients));
            for (int attempt = 1; attempt <= LanChatStore.MAX_AUTOMATIC_RETRY_ATTEMPTS; attempt++) {
                assertTrue("precondition: exhaust original fixed target retry budget " + attempt,
                        storeA.markAttempt(messageId, peerB,
                                localAddress.getHostAddress() + ":" + (8889 + attempt), ""));
            }
            assertTrue("exhausted target must wait for a Listener-ready recovery event",
                    storeA.loadPending(10).isEmpty());

            LanNetworkPath firstPath = LanNetworkPath.localInterfaceCandidate(
                    local.interfaceName, localAddress, firstPrefix,
                    broadcastForPrefix(localAddress, firstPrefix));
            LanTransferPathSet firstPlan = LanTransferPathSet.select(
                    Collections.emptyList(), Collections.singletonList(firstPath),
                    Collections.emptySet());
            refresh.invoke(serviceA, "integrated E2E initial path", firstPlan, null);
            assertTrue("initial production primary listener socket must be created",
                    serviceA.firstSocketCreated.await(3, TimeUnit.SECONDS));
            awaitPrimaryLease(runtimeA, firstPath.snapshotFingerprint());
            long firstDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3L);
            while ((field(serviceA, "rescueSocketRef") == null
                    || !((DatagramSocket) field(serviceA, "rescueSocketRef")).isBound())
                    && System.nanoTime() < firstDeadline) Thread.sleep(10L);
            DatagramSocket firstSocket =
                    (DatagramSocket) field(serviceA, "rescueSocketRef");
            assertNotNull(firstSocket);
            assertTrue(firstSocket.isBound());

            // The same interface identity receives a new address snapshot. Production
            // reconciliation must retire the old receive-loop Lease/socket and publish
            // a replacement before the Outbox retry can use the current route.
            LanNetworkPath currentPath = LanNetworkPath.localInterfaceCandidate(
                    local.interfaceName, localAddress, currentPrefix,
                    broadcastForPrefix(localAddress, currentPrefix));
            LanTransferPathSet currentPlan = LanTransferPathSet.select(
                    Collections.emptyList(), Collections.singletonList(currentPath),
                    Collections.emptySet());
            refresh.invoke(serviceA, "integrated E2E path refresh", currentPlan, null);
            assertTrue("replacement production listener socket must be created",
                    serviceA.secondSocketCreated.await(3, TimeUnit.SECONDS));
            awaitPrimaryLease(runtimeA, currentPath.snapshotFingerprint());
            long replacementDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3L);
            DatagramSocket senderSocket = null;
            while (System.nanoTime() < replacementDeadline) {
                Object current = field(serviceA, "rescueSocketRef");
                if (current instanceof DatagramSocket
                        && current != firstSocket
                        && ((DatagramSocket) current).isBound()
                        && runtimeA.get(currentPath.snapshotFingerprint()) != null) {
                    senderSocket = (DatagramSocket) current;
                    break;
                }
                Thread.sleep(10L);
            }
            assertNotNull("new Listener Lease must publish the replacement bound socket",
                    senderSocket);
            assertTrue("old listener socket must be retired", firstSocket.isClosed());
            assertEquals("snapshot-only address refresh must retain logical Path Generation",
                    lifecycleA.versionFor(firstPath.identity()),
                    lifecycleA.versionFor(currentPath.identity()));
            LanChatListenerRuntime.Lease senderLease =
                    runtimeA.get(currentPath.snapshotFingerprint());
            assertNotNull(senderLease);
            LanChatDispatchContext senderContext = LanChatDispatchContext.capture(
                    runtimeA, senderSocket, currentPath.snapshotFingerprint(),
                    senderLease.generation);
            assertNotNull("replacement listener must have a current ingress context", senderContext);

            // The receiver binds a distinct UDP port on the same real site-local interface;
            // both endpoints remain independent kernel sockets with no packet fabrication.
            endpointB = installServiceDatagramEndpoint(
                    serviceB, local.interfaceName, localAddress, firstPrefix,
                    8889, "path-resume-peer-b");
            endpointB.socket.setSoTimeout(7000);
            LanChatPathRegistry registryA =
                    (LanChatPathRegistry) field(serviceA, "lanChatPathRegistry");
            long verifiedAt = android.os.SystemClock.elapsedRealtime();
            registryA.recordVerifiedPeer(peerB, currentPath.snapshotFingerprint(),
                    new java.net.InetSocketAddress(localAddress, 8889),
                    verifiedAt, verifiedAt + 60000L, senderSocket, senderLease.generation);
            Method hasUsablePath = TrackingService.class.getDeclaredMethod("hasUsableWifiLanPath");
            hasUsablePath.setAccessible(true);
            assertTrue("refreshed production path must be usable for LAN dispatch",
                    (Boolean) hasUsablePath.invoke(serviceA));
            assertNotNull("refreshed path must authorize an exact current Peer Route Binding",
                    registryA.getFreshPeerRouteBinding(peerB,
                            currentPath.snapshotFingerprint(),
                            android.os.SystemClock.elapsedRealtime()));

            // No direct retry call here: only the production Listener-ready callback may
            // reopen the exhausted target and schedule the production Outbox executor.
            DatagramPacket delivered = receiveDatagram(endpointB.socket);
            JSONObject message = LanP2pProtocol.decode(delivered.getData(),
                    delivered.getOffset(), delivered.getLength(), secret);
            assertEquals("chat.message", message.optString("type"));
            assertEquals(messageId, message.optString("message_id"));
            assertEquals(peerA, message.optString("sender_peer_id"));
            assertEquals(peerB, message.optString("target_peer_id"));
            assertEquals(body, message.optString("body"));

            // Robolectric services share application preferences: switch identity only
            // while B handles the inbound packet, then restore A before its ACK worker runs.
            setTestDeviceId(serviceB, peerB);
            serviceB.handleSecondaryLanRealtimePacket(
                    endpointB.socket, delivered, android.os.SystemClock.elapsedRealtime(),
                    endpointB.context);
            Object receiverIoValue = field(serviceB, "lanChatIoExecutor");
            assertTrue("receiver must use the production bounded chat IO executor",
                    receiverIoValue instanceof java.util.concurrent.ThreadPoolExecutor);
            java.util.concurrent.ThreadPoolExecutor receiverIo =
                    (java.util.concurrent.ThreadPoolExecutor) receiverIoValue;
            long receiverDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3L);
            while (System.nanoTime() < receiverDeadline
                    && (receiverIo.getActiveCount() != 0 || !receiverIo.getQueue().isEmpty())) {
                Thread.sleep(10L);
            }
            assertEquals("receiver must finish durable Inbox and synchronous ACK dispatch",
                    0, receiverIo.getActiveCount());
            assertTrue("receiver chat IO queue must be drained before restoring sender identity",
                    receiverIo.getQueue().isEmpty());
            String ackTxMarker = "P2P chat.ack TX message=" + messageId;
            long ackTxDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2L);
            while (!FileLogger.getMemoryLogs().contains(ackTxMarker)
                    && System.nanoTime() < ackTxDeadline) Thread.sleep(10L);
            assertTrue("receiver must log the successful production ACK send before identity restore",
                    FileLogger.getMemoryLogs().contains(ackTxMarker));
            assertEquals("receiver identity must remain B through production ACK construction",
                    peerB, getUniqueDeviceIdForTest(serviceB));
            assertTrue("real refreshed primary listener must receive the production ACK",
                    ((TracingDatagramSocket) senderSocket).ackIngressCaptured.await(
                            3L, TimeUnit.SECONDS));
            setTestDeviceId(serviceA, peerA);
            assertEquals("sender identity must be restored before ACK handler executes",
                    peerA, getUniqueDeviceIdForTest(serviceA));
            ((TracingDatagramSocket) senderSocket).allowAckIngress.countDown();
            // The receiver's production handler persists Inbox before sending stored ACK.
            // The sender's real replacement primary receive loop must ingest and persist it.
            long ackDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(4L);
            List<LanChatStore.Target> targets = Collections.emptyList();
            while (System.nanoTime() < ackDeadline) {
                targets = storeA.loadTargets(messageId);
                if (!targets.isEmpty() && "acked".equals(targets.get(0).status)) break;
                Thread.sleep(10L);
            }
            if (targets.isEmpty() || !"acked".equals(targets.get(0).status)) {
                Object ackValue = field(serviceA, "lanChatAckExecutor");
                StringBuilder diagnostic = new StringBuilder("sender ACK not committed");
                diagnostic.append(" targets=");
                for (LanChatStore.Target target : targets) {
                    diagnostic.append("{peer=").append(target.peerId)
                            .append(",status=").append(target.status)
                            .append(",attempts=").append(target.attemptCount)
                            .append(",endpoint=").append(target.endpointIp).append(':')
                            .append(target.endpointPort).append('}');
                }
                Thread senderListenerThread = (Thread) field(serviceA, "rescueListenerThread");
                diagnostic.append(" senderContextCurrent=").append(senderContext.isCurrent())
                        .append(" senderLeaseCurrent=").append(runtimeA.isCurrent(senderLease))
                        .append(" routeCurrent=").append(registryA.getFreshPeerRouteBinding(peerB,
                                currentPath.snapshotFingerprint(),
                                android.os.SystemClock.elapsedRealtime()) != null)
                        .append(" senderListenerAlive=")
                        .append(senderListenerThread != null && senderListenerThread.isAlive())
                        .append(" isListening=").append(booleanField(serviceA, "isListeningForRescue"))
                        .append(" senderDeviceId=").append(getUniqueDeviceIdForTest(serviceA))
                        .append(" firstSocketClosed=").append(firstSocket.isClosed())
                        .append(" senderSocket=").append(senderSocket.getLocalSocketAddress())
                        .append(" senderSocketClosed=").append(senderSocket.isClosed())
                        .append(" receiverSocket=").append(endpointB.socket.getLocalSocketAddress());
                if (senderSocket instanceof TracingDatagramSocket) {
                    TracingDatagramSocket traced = (TracingDatagramSocket) senderSocket;
                    diagnostic.append(" receiveTrace{count=").append(traced.receiveCount.get())
                            .append(",lastSource=").append(traced.lastSource).append(':')
                            .append(traced.lastSourcePort).append(",lastLength=")
                            .append(traced.lastLength).append('}');
                }
                if (ackValue instanceof java.util.concurrent.ThreadPoolExecutor) {
                    java.util.concurrent.ThreadPoolExecutor ackExecutor =
                            (java.util.concurrent.ThreadPoolExecutor) ackValue;
                    diagnostic.append(" ackExecutor{active=").append(ackExecutor.getActiveCount())
                            .append(",queued=").append(ackExecutor.getQueue().size())
                            .append(",completed=").append(ackExecutor.getCompletedTaskCount()).append('}');
                }
                android.database.Cursor receiverInbox = endpointB.store.getReadableDatabase().rawQuery(
                        "SELECT COUNT(*) FROM lan_inbox WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?",
                        new String[]{"android:" + peerB, peerA, messageId});
                try {
                    diagnostic.append(" receiverInboxRows=")
                            .append(receiverInbox.moveToFirst() ? receiverInbox.getInt(0) : -1);
                } finally {
                    receiverInbox.close();
                }
                String memoryLogs = FileLogger.getMemoryLogs();
                for (String logLine : memoryLogs.split("\\n")) {
                    if (logLine.contains(messageId)) diagnostic.append(" log{").append(logLine).append('}');
                }
                System.err.println("PATH_REFRESH_ACK_DIAGNOSTIC " + diagnostic);
                throw new AssertionError(diagnostic.toString());
            }

            // Preserve the single fixed target and inspect the durable receiver Inbox.
            targets = storeA.loadTargets(messageId);
            assertEquals("path recovery must not expand the frozen recipient set",
                    1, targets.size());
            assertEquals(peerB, targets.get(0).peerId);
            assertEquals("acked", targets.get(0).status);
            assertTrue("production retry executor must persist a real send attempt",
                    targets.get(0).attemptCount >= 1);
            android.database.Cursor inbox = endpointB.store.getReadableDatabase().rawQuery(
                    "SELECT COUNT(*),MAX(body) FROM lan_inbox "
                            + "WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?",
                    new String[]{"android:" + peerB, peerA, messageId});
            try {
                assertTrue(inbox.moveToFirst());
                assertEquals(1, inbox.getInt(0));
                assertEquals(body, inbox.getString(1));
            } finally {
                inbox.close();
            }
            assertTrue("the current listener ingress context must remain valid through ACK",
                    senderContext.isCurrent());
        } finally {
            if (endpointB != null) endpointB.retire();
            controllerA.destroy();
            controllerB.destroy();
        }
    }

    @Test
    public void productionFallbackDispatchUsesSecondVerifiedListenerAfterPrimarySendFailure()
            throws Exception {
        final String localPeer = "android-fallback-dispatch-local";
        final String remotePeer = "android-fallback-dispatch-remote";
        final String messageId = "fallback-dispatch-" + System.nanoTime();
        final String body = "same durable message must move to verified Path B";
        SiteLocalAddressInfo local = findSiteLocalAddressInfo();
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        LanChatStore isolatedStore = null;
        DatagramSocket primaryListener = null;
        DatagramSocket fallbackListener = null;
        DatagramSocket primaryRemote = null;
        DatagramSocket fallbackRemote = null;
        LanPathResourceOwner primaryOwner = null;
        LanPathResourceOwner fallbackOwner = null;
        LanChatListenerRuntime.Lease primaryLease = null;
        LanChatListenerRuntime.Lease fallbackLease = null;
        try {
            TrackingService service = controller.get();
            Thread startup = (Thread) field(service, "startupThread");
            if (startup != null) {
                startup.interrupt();
                startup.join(1000L);
            }
            LanChatStore previousStore = (LanChatStore) field(service, "lanChatStore");
            if (previousStore != null) previousStore.close();
            isolatedStore = new LanChatStore(
                    new IsolatedLanChatDatabaseContext(service, "path-fallback-dispatch"));
            setField(service, "lanChatStore", isolatedStore);
            setTestDeviceId(service, localPeer);

            LanPathLifecycle lifecycle =
                    (LanPathLifecycle) field(service, "lanPathLifecycle");
            LanChatListenerRuntime runtime =
                    (LanChatListenerRuntime) field(service, "lanChatListenerRuntime");
            LanChatPathRegistry registry =
                    (LanChatPathRegistry) field(service, "lanChatPathRegistry");
            LanNetworkPath primaryPath = LanNetworkPath.localInterfaceCandidate(
                    local.interfaceName + "-primary", local.address, local.prefixLength, null);
            LanNetworkPath fallbackPath = LanNetworkPath.localInterfaceCandidate(
                    local.interfaceName + "-fallback", local.address, local.prefixLength, null);
            lifecycle.reconcileCompletePlan(java.util.Arrays.asList(primaryPath, fallbackPath));
            LanPathVersion primaryVersion = lifecycle.versionFor(primaryPath.identity());
            LanPathVersion fallbackVersion = lifecycle.versionFor(fallbackPath.identity());
            assertNotNull(primaryVersion);
            assertNotNull(fallbackVersion);

            primaryOwner = new LanPathResourceOwner(primaryVersion, lifecycle);
            fallbackOwner = new LanPathResourceOwner(fallbackVersion, lifecycle);
            primaryListener = new DatagramSocket(0, local.address);
            fallbackListener = new DatagramSocket(0, local.address);
            // Durable recipient snapshots accept only the protocol's supported LAN ports.
            primaryRemote = new DatagramSocket(8887, local.address);
            fallbackRemote = new DatagramSocket(8888, local.address);
            primaryRemote.setSoTimeout(150);
            fallbackRemote.setSoTimeout(3000);

            primaryLease = runtime.register(primaryPath.snapshotFingerprint(),
                    primaryListener, primaryVersion, primaryOwner);
            fallbackLease = runtime.register(fallbackPath.snapshotFingerprint(),
                    fallbackListener, fallbackVersion, fallbackOwner);
            assertEquals("both independently owned unicast listeners must be live",
                    2, runtime.unicastListenerCount());
            LanChatDispatchContext primaryContext = LanChatDispatchContext.capture(
                    runtime, primaryListener, primaryPath.snapshotFingerprint(),
                    primaryLease.generation);
            LanChatDispatchContext fallbackContext = LanChatDispatchContext.capture(
                    runtime, fallbackListener, fallbackPath.snapshotFingerprint(),
                    fallbackLease.generation);
            assertNotNull(primaryContext);
            assertTrue(primaryContext.isCurrent());
            assertNotNull(fallbackContext);
            assertTrue(fallbackContext.isCurrent());

            long verifiedAt = android.os.SystemClock.elapsedRealtime();
            java.net.InetSocketAddress primaryEndpoint =
                    new java.net.InetSocketAddress(local.address, primaryRemote.getLocalPort());
            java.net.InetSocketAddress fallbackEndpoint =
                    new java.net.InetSocketAddress(local.address, fallbackRemote.getLocalPort());
            registry.recordVerifiedPeer(remotePeer, primaryPath.snapshotFingerprint(),
                    primaryEndpoint, verifiedAt, verifiedAt + 60000L,
                    primaryListener, primaryLease.generation);
            registry.recordVerifiedPeer(remotePeer, fallbackPath.snapshotFingerprint(),
                    fallbackEndpoint, verifiedAt, verifiedAt + 60000L,
                    fallbackListener, fallbackLease.generation);
            LanChatPathRegistry.RouteBinding primaryBinding =
                    registry.getFreshPeerRouteBinding(remotePeer,
                            primaryPath.snapshotFingerprint(), verifiedAt + 1L);
            assertNotNull("Path A must be the exact primary route that failed", primaryBinding);
            assertNotNull("Path B must remain an independently verified route",
                    registry.getFreshPeerRouteBinding(remotePeer,
                            fallbackPath.snapshotFingerprint(), verifiedAt + 1L));

            setField(service, "rescueSocketRef", primaryListener);
            setField(service, "rescueSocketPathFingerprint", primaryPath.snapshotFingerprint());
            java.util.Map<String, java.net.InetSocketAddress> recipients =
                    Collections.singletonMap(remotePeer, primaryEndpoint);
            assertTrue(isolatedStore.enqueueWithRecipientSnapshot(messageId, localPeer,
                    body, System.currentTimeMillis(), recipients));
            assertTrue("Path A failure must already have one durable endpoint reservation",
                    isolatedStore.markAttempt(messageId, remotePeer,
                            primaryEndpoint.getAddress().getHostAddress() + ":"
                                    + primaryEndpoint.getPort(), "primary-path-send-failed"));

            byte[] immutableMessage = body.getBytes(StandardCharsets.UTF_8);
            // Exercise the real primary datagram dispatch first. Closing its socket after
            // capturing the valid Lease context forces the production send boundary to fail.
            primaryListener.close();
            assertFalse("closed Path A socket must invalidate its captured Lease context",
                    primaryContext.isCurrent());
            assertFalse("closed Path A listener must no longer be a usable route binding",
                    primaryBinding.isCurrentAndUsable());
            Method primaryDispatch = TrackingService.class.getDeclaredMethod(
                    "dispatchLanChatPrimaryTargetWithFallback", String.class, String.class,
                    LanChatStore.class, LanChatDispatchContext.class, DatagramPacket.class,
                    String.class, LanChatPathRegistry.RouteBinding.class, byte[].class, List.class);
            primaryDispatch.setAccessible(true);
            boolean primaryPathSent = (Boolean) primaryDispatch.invoke(service,
                    messageId, remotePeer, isolatedStore, primaryContext,
                    new DatagramPacket(immutableMessage, immutableMessage.length,
                            primaryEndpoint.getAddress(), primaryEndpoint.getPort()),
                    "CHAT_UNICAST_VERIFIED", primaryBinding, immutableMessage, null);
            assertFalse("closed Path A must fail primary dispatch; fallback recovery is automatic",
                    primaryPathSent);

            DatagramPacket received = receiveDatagram(fallbackRemote);
            assertEquals(body, new String(received.getData(), received.getOffset(),
                    received.getLength(), StandardCharsets.UTF_8));
            assertEquals("fallback UDP source must be Path B's bound listener",
                    fallbackListener.getLocalPort(), received.getPort());
            try {
                receiveDatagram(primaryRemote);
                throw new AssertionError("Path A endpoint must not receive the fallback datagram");
            } catch (SocketTimeoutException expected) {
                // Only Path B is allowed to receive the fallback dispatch.
            }

            List<LanChatStore.Target> targets = isolatedStore.loadTargets(messageId);
            assertEquals(1, targets.size());
            assertEquals(remotePeer, targets.get(0).peerId);
            assertEquals("last successful endpoint must be Path B",
                    local.address.getHostAddress(), targets.get(0).endpointIp);
            assertEquals(fallbackRemote.getLocalPort(), targets.get(0).endpointPort);
            assertTrue("successful UDP send must persist Path B as the exact ACK endpoint",
                    isolatedStore.matchesExpectedAckEndpoint(messageId, remotePeer,
                            local.address.getHostAddress(), fallbackRemote.getLocalPort()));
            assertFalse("failed Path A attempt must never become ACK endpoint evidence",
                    isolatedStore.matchesExpectedAckEndpoint(messageId, remotePeer,
                            local.address.getHostAddress(), primaryRemote.getLocalPort()));
            assertTrue("Path B's exact ingress epoch must remain current after Path A is retired",
                    fallbackContext.isCurrent());

            primaryOwner.revoke();
            assertTrue(runtime.remove(primaryLease));
            primaryLease = null;
            primaryListener.close();
            primaryListener = null;
            assertEquals(1, runtime.unicastListenerCount());
            assertNotNull("retiring Path A must not revoke Path B's verified route",
                    registry.getFreshPeerRouteBinding(remotePeer,
                            fallbackPath.snapshotFingerprint(),
                            android.os.SystemClock.elapsedRealtime()));
            assertTrue(fallbackContext.isCurrent());
        } finally {
            if (primaryOwner != null) primaryOwner.revoke();
            if (fallbackOwner != null) fallbackOwner.revoke();
            if (primaryLease != null) {
                LanChatListenerRuntime runtime =
                        (LanChatListenerRuntime) field(controller.get(), "lanChatListenerRuntime");
                runtime.remove(primaryLease);
            }
            if (fallbackLease != null) {
                LanChatListenerRuntime runtime =
                        (LanChatListenerRuntime) field(controller.get(), "lanChatListenerRuntime");
                runtime.remove(fallbackLease);
            }
            if (primaryListener != null && !primaryListener.isClosed()) primaryListener.close();
            if (fallbackListener != null && !fallbackListener.isClosed()) fallbackListener.close();
            if (primaryRemote != null) primaryRemote.close();
            if (fallbackRemote != null) fallbackRemote.close();
            if (isolatedStore != null) isolatedStore.close();
            controller.destroy();
        }
    }

    @Test
    public void productionFragmentWindowFallsBackAfterPartialPrimarySend()
            throws Exception {
        final String localPeer = "android-fallback-fragment-dispatch-local";
        final String remotePeer = "android-fallback-dispatch-remote";
        final String messageId = "fallback-dispatch-" + System.nanoTime();
        final String body = "fragment window must continue on verified Path B";
        SiteLocalAddressInfo local = findSiteLocalAddressInfo();
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        LanChatStore isolatedStore = null;
        DatagramSocket primaryListener = null;
        DatagramSocket fallbackListener = null;
        DatagramSocket primaryRemote = null;
        DatagramSocket fallbackRemote = null;
        LanPathResourceOwner primaryOwner = null;
        LanPathResourceOwner fallbackOwner = null;
        LanChatListenerRuntime.Lease primaryLease = null;
        LanChatListenerRuntime.Lease fallbackLease = null;
        try {
            TrackingService service = controller.get();
            Thread startup = (Thread) field(service, "startupThread");
            if (startup != null) {
                startup.interrupt();
                startup.join(1000L);
            }
            LanChatStore previousStore = (LanChatStore) field(service, "lanChatStore");
            if (previousStore != null) previousStore.close();
            isolatedStore = new LanChatStore(
                    new IsolatedLanChatDatabaseContext(service, "path-fallback-dispatch"));
            setField(service, "lanChatStore", isolatedStore);
            setTestDeviceId(service, localPeer);

            LanPathLifecycle lifecycle =
                    (LanPathLifecycle) field(service, "lanPathLifecycle");
            LanChatListenerRuntime runtime =
                    (LanChatListenerRuntime) field(service, "lanChatListenerRuntime");
            LanChatPathRegistry registry =
                    (LanChatPathRegistry) field(service, "lanChatPathRegistry");
            LanNetworkPath primaryPath = LanNetworkPath.localInterfaceCandidate(
                    local.interfaceName + "-primary", local.address, local.prefixLength, null);
            LanNetworkPath fallbackPath = LanNetworkPath.localInterfaceCandidate(
                    local.interfaceName + "-fallback", local.address, local.prefixLength, null);
            lifecycle.reconcileCompletePlan(java.util.Arrays.asList(primaryPath, fallbackPath));
            LanPathVersion primaryVersion = lifecycle.versionFor(primaryPath.identity());
            LanPathVersion fallbackVersion = lifecycle.versionFor(fallbackPath.identity());
            assertNotNull(primaryVersion);
            assertNotNull(fallbackVersion);

            primaryOwner = new LanPathResourceOwner(primaryVersion, lifecycle);
            fallbackOwner = new LanPathResourceOwner(fallbackVersion, lifecycle);
            primaryListener = new DatagramSocket(0, local.address);
            fallbackListener = new DatagramSocket(0, local.address);
            // Durable recipient snapshots accept only the protocol's supported LAN ports.
            primaryRemote = new DatagramSocket(8887, local.address);
            fallbackRemote = new DatagramSocket(8888, local.address);
            primaryRemote.setSoTimeout(150);
            fallbackRemote.setSoTimeout(3000);

            primaryLease = runtime.register(primaryPath.snapshotFingerprint(),
                    primaryListener, primaryVersion, primaryOwner);
            fallbackLease = runtime.register(fallbackPath.snapshotFingerprint(),
                    fallbackListener, fallbackVersion, fallbackOwner);
            assertEquals("both independently owned unicast listeners must be live",
                    2, runtime.unicastListenerCount());
            LanChatDispatchContext primaryContext = LanChatDispatchContext.capture(
                    runtime, primaryListener, primaryPath.snapshotFingerprint(),
                    primaryLease.generation);
            LanChatDispatchContext fallbackContext = LanChatDispatchContext.capture(
                    runtime, fallbackListener, fallbackPath.snapshotFingerprint(),
                    fallbackLease.generation);
            assertNotNull(primaryContext);
            assertTrue(primaryContext.isCurrent());
            assertNotNull(fallbackContext);
            assertTrue(fallbackContext.isCurrent());

            long verifiedAt = android.os.SystemClock.elapsedRealtime();
            java.net.InetSocketAddress primaryEndpoint =
                    new java.net.InetSocketAddress(local.address, primaryRemote.getLocalPort());
            java.net.InetSocketAddress fallbackEndpoint =
                    new java.net.InetSocketAddress(local.address, fallbackRemote.getLocalPort());
            registry.recordVerifiedPeer(remotePeer, primaryPath.snapshotFingerprint(),
                    primaryEndpoint, verifiedAt, verifiedAt + 60000L,
                    primaryListener, primaryLease.generation);
            registry.recordVerifiedPeer(remotePeer, fallbackPath.snapshotFingerprint(),
                    fallbackEndpoint, verifiedAt, verifiedAt + 60000L,
                    fallbackListener, fallbackLease.generation);
            LanChatPathRegistry.RouteBinding primaryBinding =
                    registry.getFreshPeerRouteBinding(remotePeer,
                            primaryPath.snapshotFingerprint(), verifiedAt + 1L);
            assertNotNull("Path A must be the exact primary route that failed", primaryBinding);
            assertNotNull("Path B must remain an independently verified route",
                    registry.getFreshPeerRouteBinding(remotePeer,
                            fallbackPath.snapshotFingerprint(), verifiedAt + 1L));

            setField(service, "rescueSocketRef", primaryListener);
            setField(service, "rescueSocketPathFingerprint", primaryPath.snapshotFingerprint());
            java.util.Map<String, java.net.InetSocketAddress> recipients =
                    Collections.singletonMap(remotePeer, primaryEndpoint);
            assertTrue(isolatedStore.enqueueWithRecipientSnapshot(messageId, localPeer,
                    body, System.currentTimeMillis(), recipients));
            assertTrue("Path A failure must already have one durable endpoint reservation",
                    isolatedStore.markAttempt(messageId, remotePeer,
                            primaryEndpoint.getAddress().getHostAddress() + ":"
                                    + primaryEndpoint.getPort(), "primary-path-send-failed"));

            List<byte[]> fragments = Arrays.asList(
                    "fragment-0".getBytes(StandardCharsets.UTF_8),
                    "fragment-1".getBytes(StandardCharsets.UTF_8),
                    "fragment-2".getBytes(StandardCharsets.UTF_8));
            assertTrue(isolatedStore.initializeTargetFragmentProgress(
                    messageId, remotePeer, fragments.size()));
            Method fragmentDispatch = TrackingService.class.getDeclaredMethod(
                    "dispatchLanChatTargetPacket", String.class, String.class,
                    LanChatStore.class, LanChatDispatchContext.class, DatagramPacket.class,
                    String.class, int.class, boolean.class);
            fragmentDispatch.setAccessible(true);
            boolean firstFragmentSent = (Boolean) fragmentDispatch.invoke(service,
                    messageId, remotePeer, isolatedStore, primaryContext,
                    new DatagramPacket(fragments.get(0), fragments.get(0).length,
                            primaryEndpoint.getAddress(), primaryEndpoint.getPort()),
                    "CHAT_FRAGMENT_UNICAST_VERIFIED", 0, false);
            assertTrue("Path A must send the first fragment before the injected failure", firstFragmentSent);
            receiveDatagram(primaryRemote);
            primaryListener.close();
            assertFalse(primaryContext.isCurrent());
            assertFalse(primaryBinding.isCurrentAndUsable());
            Method recovery = TrackingService.class.getDeclaredMethod(
                    "handleLanChatPrimaryDispatchFailure", String.class, String.class,
                    LanChatPathRegistry.RouteBinding.class, byte[].class, List.class,
                    LanChatStore.class, Exception.class);
            recovery.setAccessible(true);
            boolean recovered = (Boolean) recovery.invoke(service, messageId, remotePeer,
                    primaryBinding, null, fragments, isolatedStore,
                    new java.net.SocketException("injected mid-window Path A failure"));
            assertTrue("production recovery must continue the fragment window on Path B", recovered);
            for (int i = 0; i < fragments.size(); i++) {
                DatagramPacket received = receiveDatagram(fallbackRemote);
                assertArrayEquals(fragments.get(i), Arrays.copyOfRange(received.getData(),
                        received.getOffset(), received.getOffset() + received.getLength()));
                assertEquals(fallbackListener.getLocalPort(), received.getPort());
            }
            try {
                receiveDatagram(primaryRemote);
                throw new AssertionError("Path A endpoint must not receive the fallback datagram");
            } catch (SocketTimeoutException expected) {
                // Only Path B is allowed to receive the fallback dispatch.
            }

            List<LanChatStore.Target> targets = isolatedStore.loadTargets(messageId);
            assertEquals(1, targets.size());
            assertEquals(remotePeer, targets.get(0).peerId);
            assertEquals("last successful endpoint must be Path B",
                    local.address.getHostAddress(), targets.get(0).endpointIp);
            assertEquals(fallbackRemote.getLocalPort(), targets.get(0).endpointPort);
            assertTrue("successful UDP send must persist Path B as the exact ACK endpoint",
                    isolatedStore.matchesExpectedAckEndpoint(messageId, remotePeer,
                            local.address.getHostAddress(), fallbackRemote.getLocalPort()));
            assertFalse("failed Path A attempt must never become ACK endpoint evidence",
                    isolatedStore.matchesExpectedAckEndpoint(messageId, remotePeer,
                            local.address.getHostAddress(), primaryRemote.getLocalPort()));
            assertTrue("Path B's exact ingress epoch must remain current after Path A is retired",
                    fallbackContext.isCurrent());

            primaryOwner.revoke();
            assertTrue(runtime.remove(primaryLease));
            primaryLease = null;
            primaryListener.close();
            primaryListener = null;
            assertEquals(1, runtime.unicastListenerCount());
            assertNotNull("retiring Path A must not revoke Path B's verified route",
                    registry.getFreshPeerRouteBinding(remotePeer,
                            fallbackPath.snapshotFingerprint(),
                            android.os.SystemClock.elapsedRealtime()));
            assertTrue(fallbackContext.isCurrent());
        } finally {
            if (primaryOwner != null) primaryOwner.revoke();
            if (fallbackOwner != null) fallbackOwner.revoke();
            if (primaryLease != null) {
                LanChatListenerRuntime runtime =
                        (LanChatListenerRuntime) field(controller.get(), "lanChatListenerRuntime");
                runtime.remove(primaryLease);
            }
            if (fallbackLease != null) {
                LanChatListenerRuntime runtime =
                        (LanChatListenerRuntime) field(controller.get(), "lanChatListenerRuntime");
                runtime.remove(fallbackLease);
            }
            if (primaryListener != null && !primaryListener.isClosed()) primaryListener.close();
            if (fallbackListener != null && !fallbackListener.isClosed()) fallbackListener.close();
            if (primaryRemote != null) primaryRemote.close();
            if (fallbackRemote != null) fallbackRemote.close();
            if (isolatedStore != null) isolatedStore.close();
            controller.destroy();
        }
    }

    @Test
    public void productionOutboxRetryExecutorSendsToVerifiedPeerAndPersistsRealAck()
            throws Exception {
        final String peerA = "android-outbox-executor-a";
        final String peerB = "android-outbox-executor-b";
        final String messageId = "production-outbox-udp-" + System.nanoTime();
        final String body = "message dispatched by the production SQLite Outbox retry executor";
        SiteLocalAddressInfo local = findSiteLocalAddressInfo();
        ServiceController<TrackingService> controllerA =
                Robolectric.buildService(TrackingService.class).create();
        ServiceController<TrackingService> controllerB =
                Robolectric.buildService(TrackingService.class).create();
        ServiceDatagramEndpoint endpointA = null;
        ServiceDatagramEndpoint endpointB = null;
        try {
            TrackingService serviceA = controllerA.get();
            TrackingService serviceB = controllerB.get();
            endpointA = installServiceDatagramEndpoint(serviceA,
                    local.interfaceName, local.address, local.prefixLength, 8889, "outbox-executor-a");
            endpointB = installServiceDatagramEndpoint(serviceB,
                    local.interfaceName, local.address, local.prefixLength, 8888, "outbox-executor-b");
            attachEndpointAsPrimarySender(endpointA);
            // Robolectric services share the application SharedPreferences namespace.
            // Set A before production packet construction; set B only after A's packet
            // has been emitted, then restore A before its ACK ingress.
            setTestDeviceId(serviceA, peerA);

            long now = System.currentTimeMillis();
            long routeVerifiedAt = android.os.SystemClock.elapsedRealtime();
            LanChatPathRegistry registry =
                    (LanChatPathRegistry) field(serviceA, "lanChatPathRegistry");
            registry.recordVerifiedPeer(peerB, endpointA.path.snapshotFingerprint(),
                    new java.net.InetSocketAddress(local.address, 8888),
                    routeVerifiedAt, routeVerifiedAt + 60000L,
                    endpointA.socket, endpointA.lease.generation);
            Method hasUsablePath = TrackingService.class.getDeclaredMethod("hasUsableWifiLanPath");
            hasUsablePath.setAccessible(true);
            assertTrue("test sender must expose a current primary Wi-Fi LAN path",
                    (Boolean) hasUsablePath.invoke(serviceA));
            assertNotNull("test sender must have an exact current route binding",
                    registry.getFreshPeerRouteBinding(peerB, endpointA.path.snapshotFingerprint(),
                            android.os.SystemClock.elapsedRealtime()));

            java.util.Map<String, java.net.InetSocketAddress> fixedRecipients =
                    Collections.singletonMap(peerB,
                            new java.net.InetSocketAddress(local.address, 8888));
            assertTrue(endpointA.store.enqueueWithRecipientSnapshot(messageId, peerA,
                    body, now, fixedRecipients));

            // This is the production Outbox retry/recovery entry point. It must perform
            // markAttempt, authenticated packet construction, exact route lookup, gated UDP
            // dispatch, endpoint evidence persistence and ACK-grace admission itself.
            Method retry = TrackingService.class.getDeclaredMethod(
                    "retryPendingLanChatMessages", boolean.class);
            retry.setAccessible(true);
            retry.invoke(serviceA, true);

            DatagramPacket delivered;
            try {
                delivered = receiveDatagram(endpointB.socket);
            } catch (SocketTimeoutException timeout) {
                List<LanChatStore.Target> diagnosticTargets = endpointA.store.loadTargets(messageId);
                StringBuilder diagnostic = new StringBuilder();
                for (LanChatStore.Target target : diagnosticTargets) {
                    diagnostic.append(" target{peer=").append(target.peerId)
                            .append(",status=").append(target.status)
                            .append(",attempts=").append(target.attemptCount)
                            .append(",endpoint=").append(target.endpointIp).append(':')
                            .append(target.endpointPort).append('}');
                }
                Object sendExecutorValue = field(serviceA, "lanChatSendExecutor");
                if (sendExecutorValue instanceof java.util.concurrent.ThreadPoolExecutor) {
                    java.util.concurrent.ThreadPoolExecutor executor =
                            (java.util.concurrent.ThreadPoolExecutor) sendExecutorValue;
                    diagnostic.append(" sendExecutor{active=").append(executor.getActiveCount())
                            .append(",queued=").append(executor.getQueue().size())
                            .append(",completed=").append(executor.getCompletedTaskCount()).append('}');
                }
                diagnostic.append(" senderSocket{closed=").append(endpointA.socket.isClosed())
                        .append(",bound=").append(endpointA.socket.isBound())
                        .append(",local=").append(endpointA.socket.getLocalSocketAddress()).append('}')
                        .append(" receiverSocket{closed=").append(endpointB.socket.isClosed())
                        .append(",bound=").append(endpointB.socket.isBound())
                        .append(",local=").append(endpointB.socket.getLocalSocketAddress()).append('}')
                        .append(" senderLeaseCurrent=").append(endpointA.runtime.isCurrent(endpointA.lease))
                        .append(" senderContextCurrent=").append(endpointA.context.isCurrent())
                        .append(" receiverLeaseCurrent=").append(endpointB.runtime.isCurrent(endpointB.lease));
                throw new AssertionError("Production Outbox UDP datagram was not received; "
                        + diagnostic, timeout);
            }
            assertEquals("sender must use its actual registered source port", 8889, delivered.getPort());
            JSONObject deliveredEnvelope = LanP2pProtocol.decode(
                    delivered.getData(), delivered.getOffset(), delivered.getLength(),
                    "your_private_secret_key");
            System.err.println("OUTBOX_FIRST_INGRESS type=" + deliveredEnvelope.optString("type")
                    + " sender=" + deliveredEnvelope.optString("sender_peer_id")
                    + " target=" + deliveredEnvelope.optString("target_peer_id")
                    + " message=" + deliveredEnvelope.optString("message_id"));
            assertEquals("production Outbox must deliver chat.message before receiver ACK",
                    "chat.message", deliveredEnvelope.optString("type"));
            setTestDeviceId(serviceB, peerB);
            serviceB.handleSecondaryLanRealtimePacket(
                    endpointB.socket, delivered, android.os.SystemClock.elapsedRealtime(),
                    endpointB.context);
            DatagramPacket ack;
            try {
                ack = receiveDatagram(endpointA.socket);
            } catch (SocketTimeoutException timeout) {
                StringBuilder diagnostic = new StringBuilder();
                diagnostic.append(" receiverDeviceId=").append(getUniqueDeviceIdForTest(serviceB))
                        .append(" expectedReceiverId=").append(peerB)
                        .append(" receiverContextCurrent=").append(endpointB.context.isCurrent())
                        .append(" receiverLeaseCurrent=").append(endpointB.runtime.isCurrent(endpointB.lease))
                        .append(" receiverSocketClosed=").append(endpointB.socket.isClosed());
                try {
                    android.database.Cursor inboxState = endpointB.store.getReadableDatabase().rawQuery(
                            "SELECT COUNT(*) FROM lan_inbox WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?",
                            new String[]{"android:" + peerB, peerA, messageId});
                    try {
                        diagnostic.append(" durableInboxRows=")
                                .append(inboxState.moveToFirst() ? inboxState.getInt(0) : -1);
                    } finally {
                        inboxState.close();
                    }
                } catch (Exception databaseFailure) {
                    diagnostic.append(" inboxQueryError=").append(databaseFailure.getClass().getSimpleName());
                }
                Object ioValue = field(serviceB, "lanChatIoExecutor");
                if (ioValue instanceof java.util.concurrent.ThreadPoolExecutor) {
                    java.util.concurrent.ThreadPoolExecutor io =
                            (java.util.concurrent.ThreadPoolExecutor) ioValue;
                    diagnostic.append(" receiverIo{active=").append(io.getActiveCount())
                            .append(",queued=").append(io.getQueue().size())
                            .append(",completed=").append(io.getCompletedTaskCount()).append('}');
                }
                System.err.println("OUTBOX_ACK_TIMEOUT_DIAGNOSTIC " + diagnostic);
                throw new AssertionError("Production receiver did not return chat.ack;"
                        + diagnostic, timeout);
            }
            JSONObject ackEnvelope = LanP2pProtocol.decode(
                    ack.getData(), ack.getOffset(), ack.getLength(),
                    "your_private_secret_key");
            assertEquals("chat.ack", ackEnvelope.optString("type"));
            assertEquals(messageId, ackEnvelope.optString("message_id"));
            setTestDeviceId(serviceA, peerA);
            serviceA.handleSecondaryLanRealtimePacket(
                    endpointA.socket, ack, android.os.SystemClock.elapsedRealtime(),
                    endpointA.context);
            awaitTargetStatus(endpointA.store, messageId, peerB, "acked");

            List<LanChatStore.Target> targets = endpointA.store.loadTargets(messageId);
            assertEquals("Outbox retry must preserve the one fixed recipient", 1, targets.size());
            assertEquals(peerB, targets.get(0).peerId);
            assertEquals("acked", targets.get(0).status);
            assertTrue("production retry path must consume exactly one send attempt",
                    targets.get(0).attemptCount >= 1);
            android.database.Cursor inbox = endpointB.store.getReadableDatabase().rawQuery(
                    "SELECT COUNT(*) FROM lan_inbox WHERE receiver_scope=? AND sender_peer_id=? AND message_id=?",
                    new String[]{"android:" + peerB, peerA, messageId});
            try {
                assertTrue(inbox.moveToFirst());
                assertEquals(1, inbox.getInt(0));
            } finally {
                inbox.close();
            }
        } finally {
            if (endpointA != null) endpointA.retire();
            if (endpointB != null) endpointB.retire();
            controllerA.destroy();
            controllerB.destroy();
        }
    }


    @Test
    public void wifiLanCallbackBurstUsesOneQueuedProductionRefreshWorker() throws Exception {
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService service = controller.get();
        java.util.concurrent.ThreadPoolExecutor maintenance =
                (java.util.concurrent.ThreadPoolExecutor) field(service, "maintenanceExecutor");
        CountDownLatch blockerEntered = new CountDownLatch(1);
        CountDownLatch releaseBlocker = new CountDownLatch(1);
        try {
            maintenance.execute(() -> {
                blockerEntered.countDown();
                try {
                    releaseBlocker.await();
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                }
            });
            assertTrue("maintenance worker must reach the deterministic queue barrier",
                    blockerEntered.await(2, TimeUnit.SECONDS));

            Class<?> callbackType = Class.forName(
                    "com.example.devicefinder.TrackingService$WifiLanNetworkCallback");
            Constructor<?> constructor = callbackType.getDeclaredConstructor(TrackingService.class);
            constructor.setAccessible(true);
            Object callback = constructor.newInstance(service);
            Method onAvailable = callbackType.getMethod("onAvailable", Network.class);
            Method onLinks = callbackType.getMethod(
                    "onLinkPropertiesChanged", Network.class, LinkProperties.class);
            Network network = ShadowNetwork.newInstance(109);
            LinkProperties links = new LinkProperties();
            links.setInterfaceName("wlan0");
            int queuedBefore = maintenance.getQueue().size();

            onAvailable.invoke(callback, network);
            onLinks.invoke(callback, network, links);
            onLinks.invoke(callback, network, links);

            assertEquals("actual Wi-Fi callback burst must queue one coalesced production refresh",
                    1, maintenance.getQueue().size() - queuedBefore);
            java.util.concurrent.atomic.AtomicInteger state =
                    (java.util.concurrent.atomic.AtomicInteger)
                            ((java.util.concurrent.ConcurrentHashMap<?, ?>)
                                    field(service, "coalescedMaintenanceStates"))
                                    .get("wifi-lan-refresh");
            assertNotNull("Wi-Fi callback must use the production coalescer key", state);
            assertTrue("callbacks arriving before execution must mark at most one rerun",
                    state.get() == 1 || state.get() == 2);
        } finally {
            releaseBlocker.countDown();
            controller.destroy();
        }
    }

    @Test
    public void wifiLanNetworkCallbackWiresOrderedEventsIntoPathFilter() throws Exception {
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService service = controller.get();
        try {
            Class<?> callbackType = Class.forName(
                    "com.example.devicefinder.TrackingService$WifiLanNetworkCallback");
            Constructor<?> constructor = callbackType.getDeclaredConstructor(TrackingService.class);
            constructor.setAccessible(true);
            Object callback = constructor.newInstance(service);
            Method onAvailable = callbackType.getMethod("onAvailable", Network.class);
            Method onLost = callbackType.getMethod("onLost", Network.class);
            Method onCapabilities = callbackType.getMethod(
                    "onCapabilitiesChanged", Network.class, NetworkCapabilities.class);
            Method onLinks = callbackType.getMethod(
                    "onLinkPropertiesChanged", Network.class, LinkProperties.class);
            LanNetworkEventFilter filter = (LanNetworkEventFilter) field(service, "lanNetworkEventFilter");
            Network oldSta = ShadowNetwork.newInstance(107);
            Network newSta = ShadowNetwork.newInstance(108);
            LanPathLifecycle lifecycle = (LanPathLifecycle) field(service, "lanPathLifecycle");
            LanNetworkPath oldPath = LanNetworkPath.fromAndroidNetwork(oldSta, "wlan0",
                    (Inet4Address) InetAddress.getByName("192.168.7.20"), 24,
                    (Inet4Address) InetAddress.getByName("192.168.7.255"));
            LanNetworkPath newPath = LanNetworkPath.fromAndroidNetwork(newSta, "wlan1",
                    (Inet4Address) InetAddress.getByName("192.168.8.20"), 24,
                    (Inet4Address) InetAddress.getByName("192.168.8.255"));

            onAvailable.invoke(callback, oldSta);
            assertFalse("callback onAvailable records the initial Wi-Fi membership",
                    filter.shouldRefreshForWifiLanMembership(oldSta, true));
            LinkProperties earlyLinks = new LinkProperties();
            earlyLinks.setInterfaceName("wlan0");
            onLinks.invoke(callback, oldSta, earlyLinks);
            assertFalse("callback stores the first complete link snapshot",
                    filter.shouldRefreshForLinkSnapshot(oldSta, "wlan0|[]|[]"));

            NetworkCapabilities excluded = new NetworkCapabilities();
            onCapabilities.invoke(callback, oldSta, excluded);
            assertFalse("callback capability event records non-Wi-Fi exclusion",
                    filter.shouldRefreshForWifiLanMembership(oldSta, false));
            LinkProperties vpnLinks = new LinkProperties();
            vpnLinks.setInterfaceName("tun0");
            onLinks.invoke(callback, oldSta, vpnLinks);
            assertFalse("callback ignores subsequent VPN LinkProperties",
                    filter.shouldRefreshForLinkSnapshot(oldSta, "tun0|[]|[]"));

            onAvailable.invoke(callback, newSta);
            LanPathVersion oldVersion = lifecycle.reconcileCompletePlan(
                    Collections.singletonList(oldPath)).current.versionFor(oldPath.identity());
            LanPathVersion newVersion = lifecycle.reconcileCompletePlan(
                    java.util.Arrays.asList(oldPath, newPath)).current.versionFor(newPath.identity());
            LinkProperties replacementLinks = new LinkProperties();
            replacementLinks.setInterfaceName("wlan1");
            onLinks.invoke(callback, newSta, replacementLinks);
            assertFalse("new STA snapshot is stored independently of the old STA",
                    filter.shouldRefreshForLinkSnapshot(newSta, "wlan1|[]|[]"));
            onLost.invoke(callback, oldSta);
            assertTrue("new STA address changes remain observable after old STA loss",
                    filter.shouldRefreshForLinkSnapshot(newSta, "wlan1|changed"));
            assertFalse("old STA loss must not erase the replacement Network membership",
                    filter.shouldRefreshForWifiLanMembership(newSta, true));
            LanPathLifecycle.Reconciliation afterOldLoss = lifecycle.reconcileCompletePlan(
                    Collections.singletonList(newPath));
            assertEquals("late old-STA loss retires only the old path", 1,
                    afterOldLoss.retiredVersions.size());
            assertEquals(oldVersion, afterOldLoss.retiredVersions.get(0));
            assertEquals("replacement STA generation must survive old-STA loss", newVersion,
                    afterOldLoss.current.versionFor(newPath.identity()));
            assertTrue("replacement path remains current", lifecycle.isCurrent(newVersion));
        } finally {
            controller.destroy();
        }
    }

    @Test
    public void serviceTransferMapsRetainReplacementOwnersAndTeardownAllPathResources() throws Exception {
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService service = controller.get();
        android.content.Context context = org.robolectric.RuntimeEnvironment.getApplication();
        LanTransferStore store = new LanTransferStore(context);
        LanTransferFilesystem filesystem = new LanTransferFilesystem(context, store,
                LanTransferFilesystem.DEFAULT_STAGING_QUOTA_BYTES,
                new LanTransferFilesystem.DurableFileOps() {
                    @Override public void syncDirectory(java.io.File directory) { }
                    @Override public void atomicRename(java.io.File source, java.io.File target)
                            throws java.io.IOException {
                        if (!source.renameTo(target)) throw new java.io.IOException("rename failed");
                    }
                });
        LanNetworkPath path = LanNetworkPath.localInterfaceCandidate("wlan0",
                (Inet4Address) InetAddress.getByName("192.168.50.2"), 24,
                (Inet4Address) InetAddress.getByName("192.168.50.255"));
        LanPathLifecycle lifecycle = (LanPathLifecycle) field(service, "lanPathLifecycle");
        LanPathVersion oldVersion = lifecycle.reconcileCompletePlan(
                Collections.singletonList(path)).current.versionFor(path.identity());
        lifecycle.reconcileCompletePlan(Collections.emptyList());
        LanPathVersion replacementVersion = lifecycle.reconcileCompletePlan(
                Collections.singletonList(path)).current.versionFor(path.identity());
        assertNotEquals("remove/re-add must create a distinct Path Generation",
                oldVersion, replacementVersion);

        LanPathResourceOwner tcpOwner = new LanPathResourceOwner(replacementVersion, lifecycle);
        LanPathResourceOwner pairingOwner = new LanPathResourceOwner(replacementVersion, lifecycle);
        LanPathResourceOwner discoveryOwner = new LanPathResourceOwner(replacementVersion, lifecycle);
        LanTransferTcpListener tcp = new LanTransferTcpListener(context, store, filesystem,
                "service-local", ignored -> "test-transfer-secret-0123456789",
                ignored -> true, null, tcpOwner);
        LanTransferPairingControlHost pairing = new LanTransferPairingControlHost(
                "service-local", new LanTransferPairingControlHost.Listener() {
                    @Override public void onPairingRequested(String sessionId, String remotePeerId,
                            String sas, long expiresAt) { }
                }, pairingOwner);
        LanTransferDiscovery discovery = new LanTransferDiscovery(context, path, "service-local",
                path.localAddress, path.broadcastAddress, path.snapshotFingerprint(),
                () -> 38471, discoveryOwner, (version, owner, socket, packet, guard) -> { });

        @SuppressWarnings("unchecked")
        java.util.concurrent.ConcurrentHashMap<LanPathIdentity, LanTransferTcpListener> tcpMap =
                (java.util.concurrent.ConcurrentHashMap<LanPathIdentity, LanTransferTcpListener>)
                        field(service, "lanTransferTcpListeners");
        @SuppressWarnings("unchecked")
        java.util.concurrent.ConcurrentHashMap<LanPathIdentity, LanTransferPairingControlHost> pairingMap =
                (java.util.concurrent.ConcurrentHashMap<LanPathIdentity, LanTransferPairingControlHost>)
                        field(service, "lanTransferPairingControlHosts");
        @SuppressWarnings("unchecked")
        java.util.concurrent.ConcurrentHashMap<LanPathIdentity, LanTransferDiscovery> discoveryMap =
                (java.util.concurrent.ConcurrentHashMap<LanPathIdentity, LanTransferDiscovery>)
                        field(service, "lanTransferDiscoveries");
        try {
            tcpMap.put(path.identity(), tcp);
            pairingMap.put(path.identity(), pairing);
            discoveryMap.put(path.identity(), discovery);

            Method cleanupRetired = TrackingService.class.getDeclaredMethod(
                    "cleanupRetiredLanPathResources", List.class);
            cleanupRetired.setAccessible(true);
            cleanupRetired.invoke(service, Collections.singletonList(oldVersion));

            assertSame("late retirement of an old generation must not remove replacement TCP",
                    tcp, tcpMap.get(path.identity()));
            assertSame("late retirement of an old generation must not remove replacement Pairing Host",
                    pairing, pairingMap.get(path.identity()));
            assertSame("late retirement of an old generation must not remove replacement Discovery",
                    discovery, discoveryMap.get(path.identity()));
            assertTrue(tcpOwner.isActive());
            assertTrue(pairingOwner.isActive());
            assertTrue(discoveryOwner.isActive());

            Method revokeAll = TrackingService.class.getDeclaredMethod(
                    "revokeAllLanPathResourceOwnersForService");
            revokeAll.setAccessible(true);
            revokeAll.invoke(service);
            assertFalse("Service teardown must revoke TCP Owner before physical close", tcpOwner.isActive());
            assertFalse("Service teardown must revoke Pairing Owner before physical close", pairingOwner.isActive());
            assertFalse("Service teardown must revoke Discovery Owner before physical close", discoveryOwner.isActive());

            Method closeResources = TrackingService.class.getDeclaredMethod("closeLanTransferResources");
            closeResources.setAccessible(true);
            closeResources.invoke(service);
            assertTrue(tcpMap.isEmpty());
            assertTrue(pairingMap.isEmpty());
            assertTrue(discoveryMap.isEmpty());
            assertFalse("TCP resource must be closed", tcp.isRunning());
            assertFalse("Pairing Control resource must be closed", pairing.isRunning());
        } finally {
            tcp.close();
            pairing.close();
            discovery.close();
            store.closeStore();
            controller.destroy();
        }
    }


    public static class LeasePublicationFailurePrimaryListenerService extends TrackingService {
        final java.util.concurrent.CopyOnWriteArrayList<ControlledDatagramSocket> sockets =
                new java.util.concurrent.CopyOnWriteArrayList<>();
        final CountDownLatch socketCreated = new CountDownLatch(1);
        final CountDownLatch allowSocketReturn = new CountDownLatch(1);
        final CountDownLatch cleanupComplete = new CountDownLatch(1);

        @Override
        DatagramSocket createPrimaryListenerSocket() throws java.net.SocketException {
            final LanChatListenerInstance active;
            try {
                active = (LanChatListenerInstance) field(this, "activeLanChatListenerInstance");
            } catch (Exception failure) {
                throw new java.net.SocketException("cannot inspect active listener test owner");
            }
            // onCreate may start a path-less compatibility listener before this test publishes
            // its explicit Path Plan. Let that real startup finish normally; only the target
            // PathVersion-bound incarnation participates in this test's latches/assertions.
            if (active == null || active.pathVersion == null) {
                return new ControlledDatagramSocket();
            }
            ControlledDatagramSocket socket = new ControlledDatagramSocket();
            sockets.add(socket);
            socketCreated.countDown();
            try {
                if (!allowSocketReturn.await(5, TimeUnit.SECONDS))
                    throw new java.net.SocketException("test did not release socket construction");
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new java.net.SocketException("socket construction interrupted");
            }
            return socket;
        }

        @Override
        void onPrimaryListenerAfterCleanupBeforeRetry(LanChatListenerInstance instance) {
            if (instance != null && instance.pathVersion != null) cleanupComplete.countDown();
        }
    }

    @Test
    public void primarySocketClosesAndOwnerRevokesWhenLeasePublicationFailsAfterBind()
            throws Exception {
        ServiceController<LeasePublicationFailurePrimaryListenerService> controller =
                Robolectric.buildService(LeasePublicationFailurePrimaryListenerService.class).create();
        LeasePublicationFailurePrimaryListenerService service = controller.get();
        try {
            LanChatListenerRuntime runtime =
                    (LanChatListenerRuntime) field(service, "lanChatListenerRuntime");
            setField(runtime, "nextResourceLeaseId", Long.MAX_VALUE);
            Method refresh = TrackingService.class.getDeclaredMethod(
                    "refreshLanChatListenerPathPlan", String.class,
                    LanTransferPathSet.class, Network.class);
            refresh.setAccessible(true);
            LanNetworkPath path = LanNetworkPath.localInterfaceCandidate("wlan0",
                    (Inet4Address) InetAddress.getByName("192.168.58.2"), 24,
                    (Inet4Address) InetAddress.getByName("192.168.58.255"));
            LanTransferPathSet completeSet = LanTransferPathSet.select(Collections.emptyList(),
                    Collections.singletonList(path), Collections.emptySet());

            refresh.invoke(service, "force Lease publication failure after successful bind",
                    completeSet, null);
            assertTrue("production primary listener must create its socket",
                    service.socketCreated.await(3, TimeUnit.SECONDS));
            ControlledDatagramSocket socket = service.sockets.get(0);
            List<LanChatListenerInstance> instances = runtime.instanceSnapshot();
            assertEquals("primary receive-loop reservation must exist before Lease publication",
                    1, instances.size());
            LanChatListenerInstance instance = instances.get(0);
            String fingerprint = (String) field(instance, "pathFingerprint");
            LanPathResourceOwner owner = (LanPathResourceOwner) field(instance, "resourceOwner");
            assertNotNull(owner);
            service.allowSocketReturn.countDown();

            assertTrue("Lease publication failure must run the production cleanup tail",
                    service.cleanupComplete.await(5, TimeUnit.SECONDS));
            assertTrue("the successfully bound socket must close when Lease publication fails",
                    socket.isClosed());
            assertFalse("failed Lease publication must revoke the exact Chat Owner", owner.isActive());
            assertNull("failed Lease publication must not leave a Runtime Lease",
                    runtime.get(fingerprint));
            assertNull("failed receive-loop reservation must be removed",
                    runtime.getInstance(fingerprint));
            assertEquals("failed publication must leave no active Chat Lease",
                    0, runtime.listenerCount());
            assertNull("failed socket must not remain published as the Service socket",
                    field(service, "rescueSocketRef"));
            assertFalse("failed publication must clear the Service running state",
                    (Boolean) field(service, "isListeningForRescue"));
        } finally {
            controller.destroy();
        }
    }


    @Test
    public void concurrentRetiredPathCleanupAndServiceDestroyRevokeAllResourceFamilies()
            throws Exception {
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        TrackingService service = controller.get();
        android.content.Context context = org.robolectric.RuntimeEnvironment.getApplication();
        LanTransferStore store = new LanTransferStore(context);
        LanTransferFilesystem filesystem = new LanTransferFilesystem(context, store,
                LanTransferFilesystem.DEFAULT_STAGING_QUOTA_BYTES,
                new LanTransferFilesystem.DurableFileOps() {
                    @Override public void syncDirectory(java.io.File directory) { }
                    @Override public void atomicRename(java.io.File source, java.io.File target)
                            throws java.io.IOException {
                        if (!source.renameTo(target)) throw new java.io.IOException("rename failed");
                    }
                });
        LanNetworkPath path = LanNetworkPath.localInterfaceCandidate("wlan0",
                (Inet4Address) InetAddress.getByName("192.168.61.2"), 24,
                (Inet4Address) InetAddress.getByName("192.168.61.255"));
        LanPathLifecycle lifecycle = (LanPathLifecycle) field(service, "lanPathLifecycle");
        LanPathVersion oldVersion = lifecycle.reconcileCompletePlan(
                Collections.singletonList(path)).current.versionFor(path.identity());
        lifecycle.reconcileCompletePlan(Collections.emptyList());
        LanPathVersion currentVersion = lifecycle.reconcileCompletePlan(
                Collections.singletonList(path)).current.versionFor(path.identity());

        LanPathResourceOwner chatOwner = new LanPathResourceOwner(currentVersion, lifecycle);
        LanChatListenerRuntime chatRuntime =
                (LanChatListenerRuntime) field(service, "lanChatListenerRuntime");
        DatagramSocket chatSocket = new DatagramSocket((java.net.SocketAddress) null);
        chatSocket.bind(new java.net.InetSocketAddress(
                InetAddress.getByName("127.0.0.1"), 0));
        String chatFingerprint = path.snapshotFingerprint();
        LanChatListenerInstance chatInstance =
                new LanChatListenerInstance(chatFingerprint, currentVersion, chatOwner);
        assertTrue(chatInstance.attachSocket(chatSocket));
        assertTrue(chatRuntime.installInstance(chatInstance));
        LanChatListenerRuntime.Lease chatLease =
                chatRuntime.register(chatFingerprint, chatSocket, currentVersion, chatOwner);
        setField(service, "activeLanChatListenerInstance", chatInstance);
        setField(service, "rescueSocketRef", chatSocket);

        LanPathResourceOwner tcpOwner = new LanPathResourceOwner(currentVersion, lifecycle);
        LanPathResourceOwner pairingOwner = new LanPathResourceOwner(currentVersion, lifecycle);
        LanPathResourceOwner discoveryOwner = new LanPathResourceOwner(currentVersion, lifecycle);
        LanTransferTcpListener tcp = new LanTransferTcpListener(context, store, filesystem,
                "service-local", ignored -> "test-transfer-secret-0123456789",
                ignored -> true, null, tcpOwner);
        LanTransferPairingControlHost pairing = new LanTransferPairingControlHost(
                "service-local", new LanTransferPairingControlHost.Listener() {
                    @Override public void onPairingRequested(String sessionId, String remotePeerId,
                            String sas, long expiresAt) { }
                }, pairingOwner);
        LanTransferDiscovery discovery = new LanTransferDiscovery(context, path, "service-local",
                path.localAddress, path.broadcastAddress, path.snapshotFingerprint(),
                () -> 38472, discoveryOwner, (version, owner, socket, packet, guard) -> { });

        @SuppressWarnings("unchecked")
        java.util.concurrent.ConcurrentHashMap<LanPathIdentity, LanTransferTcpListener> tcpMap =
                (java.util.concurrent.ConcurrentHashMap<LanPathIdentity, LanTransferTcpListener>)
                        field(service, "lanTransferTcpListeners");
        @SuppressWarnings("unchecked")
        java.util.concurrent.ConcurrentHashMap<LanPathIdentity, LanTransferPairingControlHost> pairingMap =
                (java.util.concurrent.ConcurrentHashMap<LanPathIdentity, LanTransferPairingControlHost>)
                        field(service, "lanTransferPairingControlHosts");
        @SuppressWarnings("unchecked")
        java.util.concurrent.ConcurrentHashMap<LanPathIdentity, LanTransferDiscovery> discoveryMap =
                (java.util.concurrent.ConcurrentHashMap<LanPathIdentity, LanTransferDiscovery>)
                        field(service, "lanTransferDiscoveries");
        Object transferLock = field(service, "lanTransferListenerLock");
        CountDownLatch lockHeld = new CountDownLatch(1);
        CountDownLatch releaseLock = new CountDownLatch(1);
        java.util.concurrent.atomic.AtomicReference<Throwable> cleanupFailure = new java.util.concurrent.atomic.AtomicReference<>();
        Thread lockHolder = new Thread(() -> {
            synchronized (transferLock) {
                lockHeld.countDown();
                try { releaseLock.await(); }
                catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                }
            }
        }, "test-transfer-map-lock-holder");
        Thread staleCleanup = new Thread(() -> {
            try {
                Method cleanup = TrackingService.class.getDeclaredMethod(
                        "cleanupRetiredLanPathResources", List.class);
                cleanup.setAccessible(true);
                cleanup.invoke(service, Collections.singletonList(oldVersion));
            } catch (Throwable failure) {
                cleanupFailure.set(failure);
            }
        }, "test-stale-path-cleanup");
        Thread destroyRelease = null;
        try {
            tcpMap.put(path.identity(), tcp);
            pairingMap.put(path.identity(), pairing);
            discoveryMap.put(path.identity(), discovery);
            assertNotNull(chatLease);
            assertTrue(chatOwner.isActive());
            assertTrue(tcpOwner.isActive());
            assertTrue(pairingOwner.isActive());
            assertTrue(discoveryOwner.isActive());

            lockHolder.start();
            assertTrue("test must hold the real Service Transfer map lock",
                    lockHeld.await(3, TimeUnit.SECONDS));
            staleCleanup.start();
            long waitDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            while (staleCleanup.getState() != Thread.State.BLOCKED
                    && System.nanoTime() < waitDeadline) Thread.yield();
            assertEquals("old-generation cleanup must be queued at the real map-lock boundary",
                    Thread.State.BLOCKED, staleCleanup.getState());

            final Thread destroyThread = Thread.currentThread();
            destroyRelease = new Thread(() -> {
                long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(8);
                while (destroyThread.getState() != Thread.State.BLOCKED
                        && System.nanoTime() < deadline) Thread.yield();
                if (destroyThread.getState() == Thread.State.BLOCKED) releaseLock.countDown();
            }, "test-release-transfer-map-lock-after-destroy-blocks");
            destroyRelease.start();
            controller.destroy();
            destroyRelease.join(3000L);
            staleCleanup.join(3000L);
            assertFalse("destroy-release helper must finish", destroyRelease.isAlive());
            assertFalse("stale cleanup must finish", staleCleanup.isAlive());
            assertNull("stale cleanup must not throw", cleanupFailure.get());

            assertFalse("Service teardown must revoke Chat Owner", chatOwner.isActive());
            assertFalse("Service teardown must revoke TCP Owner", tcpOwner.isActive());
            assertFalse("Service teardown must revoke Pairing Owner", pairingOwner.isActive());
            assertFalse("Service teardown must revoke Discovery Owner", discoveryOwner.isActive());
            assertNull("Service teardown must remove Chat Lease", chatRuntime.get(chatFingerprint));
            assertNull("Service teardown must remove Chat receive-loop reservation",
                    chatRuntime.getInstance(chatFingerprint));
            assertTrue("Service teardown must close the Chat UDP socket", chatSocket.isClosed());
            assertTrue("concurrent stale cleanup plus teardown must empty TCP map", tcpMap.isEmpty());
            assertTrue("concurrent stale cleanup plus teardown must empty Pairing map", pairingMap.isEmpty());
            assertTrue("concurrent stale cleanup plus teardown must empty Discovery map",
                    discoveryMap.isEmpty());
            assertFalse("Service teardown must close TCP listener", tcp.isRunning());
            assertFalse("Service teardown must close Pairing Host", pairing.isRunning());
            assertTrue("Service teardown must publish serviceDestroyed",
                    (Boolean) field(service, "serviceDestroyed"));
            assertTrue("Service Dispatch Gate must reject every later path publication",
                    ((LanDispatchGate) field(service, "lanDispatchGate")).isServiceClosed());
        } finally {
            releaseLock.countDown();
            if (destroyRelease != null) destroyRelease.join(1000L);
            if (staleCleanup.isAlive()) staleCleanup.join(1000L);
            if (lockHolder.isAlive()) lockHolder.join(1000L);
            chatSocket.close();
            tcp.close();
            pairing.close();
            discovery.close();
            store.closeStore();
            if (controller.get() != null && !((LanDispatchGate) field(service,
                    "lanDispatchGate")).isServiceClosed()) controller.destroy();
        }
    }


    @Test
    public void selfHealRetriesNetworkObserverPairWhenRegistrationFlagIsFalseEvenIfHandlesRemain()
            throws Exception {
        assertTrue("uncertain retained callback handles must not suppress registration retry",
                TrackingService.shouldRepairNetworkCallbacks(false, true, true));
        assertTrue("missing default observer must trigger pair repair",
                TrackingService.shouldRepairNetworkCallbacks(true, false, true));
        assertTrue("missing Wi-Fi observer must trigger pair repair",
                TrackingService.shouldRepairNetworkCallbacks(true, true, false));
        assertFalse("a fully registered observer pair must not be needlessly replaced",
                TrackingService.shouldRepairNetworkCallbacks(true, true, true));
    }

    @Test
    public void selfHealRepairsConcretePrimaryListenerOnlyWhenLanPathExists()
            throws Exception {
        assertTrue("a present LAN path with dead socket/thread/lease/generation must be repaired",
                TrackingService.shouldRepairPrimaryLanListener(true, false));
        assertFalse("a healthy primary listener must not be restarted",
                TrackingService.shouldRepairPrimaryLanListener(true, true));
        assertFalse("absence of LAN path is not a global Service failure",
                TrackingService.shouldRepairPrimaryLanListener(false, false));
    }



    @Test
    public void startupReadyRequiresBothRegisteredNetworkObservers() {
        assertTrue("READY requires successful registration of the complete observer pair",
                TrackingService.areNetworkObserversReady(true, true, true));
        assertFalse("a failed registration flag must block READY",
                TrackingService.areNetworkObserversReady(false, true, true));
        assertFalse("missing default-network observer must block READY",
                TrackingService.areNetworkObserversReady(true, false, true));
        assertFalse("missing Wi-Fi observer must block READY",
                TrackingService.areNetworkObserversReady(true, true, false));
    }



    @Test
    public void startupReadyNetworkObserverGateRejectsPartialOrUnregisteredPair() throws Exception {
        TrackingService service = new TrackingService();
        java.lang.reflect.Method requireNetwork = TrackingService.class.getDeclaredMethod(
                "requireNetworkObserversForStartupReady");
        requireNetwork.setAccessible(true);

        setField(service, "networkCallbacksRegistered", false);
        setField(service, "networkCallback", new ConnectivityManager.NetworkCallback());
        setField(service, "wifiLanNetworkCallback", new ConnectivityManager.NetworkCallback());
        try {
            requireNetwork.invoke(service);
            assertTrue("registration flag false must reject READY even when handles remain", false);
        } catch (java.lang.reflect.InvocationTargetException expected) {
            assertTrue(expected.getCause() instanceof IllegalStateException);
        }

        setField(service, "networkCallbacksRegistered", true);
        setField(service, "wifiLanNetworkCallback", null);
        try {
            requireNetwork.invoke(service);
            assertTrue("missing Wi-Fi observer must reject READY", false);
        } catch (java.lang.reflect.InvocationTargetException expected) {
            assertTrue(expected.getCause() instanceof IllegalStateException);
        }

        setField(service, "wifiLanNetworkCallback", new ConnectivityManager.NetworkCallback());
        requireNetwork.invoke(service);
        assertFalse("checking observer readiness must not itself publish READY",
                booleanField(service, "startupReady"));
    }



    @Test
    public void selfHealRecognizesPublishedListenerThatIsStillStarting() throws Exception {
        TrackingService service = new TrackingService();
        LanChatListenerInstance instance =
                new LanChatListenerInstance("sta|192.168.61.2/24", 0L);
        setField(service, "isListeningForRescue", true);
        setField(service, "activeLanChatListenerInstance", instance);
        Method starting = TrackingService.class.getDeclaredMethod("isPrimaryLanListenerStarting");
        starting.setAccessible(true);

        assertTrue("published owner without a socket/Lease must remain STARTING during grace",
                (Boolean) starting.invoke(service));
        assertTrue("the receive loop may publish READY only once its ingress Lease is valid",
                instance.markIngressReady());
        assertFalse("a READY Listener must be evaluated by concrete Socket/Thread/Lease health",
                (Boolean) starting.invoke(service));
        instance.requestStop();
        assertFalse("a stopped Listener must never suppress self-heal",
                (Boolean) starting.invoke(service));
    }

    @Test
    public void startupRecoveryRetriesOnlyTerminalIncompleteInitialization() {
        assertTrue("a failed startup with no live worker must retry the full initialization",
                TrackingService.shouldRetryStartupInitialization(
                        false, false, false, "FAILED"));
        assertTrue("an interrupted startup with no live worker must retry the full initialization",
                TrackingService.shouldRetryStartupInitialization(
                        false, false, false, "INTERRUPTED"));
        assertTrue("an early-exit startup must retry the full initialization",
                TrackingService.shouldRetryStartupInitialization(
                        false, false, false, "ABORTED"));
        assertFalse("a live startup worker must never be duplicated",
                TrackingService.shouldRetryStartupInitialization(
                        false, true, false, "FAILED"));
        assertFalse("READY must not start another initialization pass",
                TrackingService.shouldRetryStartupInitialization(
                        true, false, false, "READY"));
        assertFalse("a destroyed Service must never restart its initialization",
                TrackingService.shouldRetryStartupInitialization(
                        false, false, true, "FAILED"));
        assertFalse("a still-running startup is not a terminal recovery candidate",
                TrackingService.shouldRetryStartupInitialization(
                        false, false, false, "RUNNING"));
    }

    @Test
    public void startupDiagnosticsAreScopedToTheServiceInstance() throws Exception {
        java.lang.reflect.Field stage = TrackingService.class.getDeclaredField("startupStage");
        java.lang.reflect.Field outcome = TrackingService.class.getDeclaredField("startupOutcome");
        java.lang.reflect.Field failure = TrackingService.class.getDeclaredField("startupFailure");
        assertFalse("startup stage must not leak between Service instances",
                java.lang.reflect.Modifier.isStatic(stage.getModifiers()));
        assertFalse("startup outcome must not leak between Service instances",
                java.lang.reflect.Modifier.isStatic(outcome.getModifiers()));
        assertFalse("startup failure detail must not leak between Service instances",
                java.lang.reflect.Modifier.isStatic(failure.getModifiers()));

        TrackingService first = new TrackingService();
        TrackingService second = new TrackingService();
        stage.setAccessible(true);
        outcome.setAccessible(true);
        failure.setAccessible(true);
        stage.set(first, "NETWORK_OBSERVERS");
        outcome.set(first, "FAILED");
        failure.set(first, "registration rejected");
        assertEquals("NOT_STARTED", stage.get(second));
        assertEquals("NOT_STARTED", outcome.get(second));
        assertEquals("", failure.get(second));
    }


    @Test
    public void startupRecoveryDecisionMatrixCoversB01ThroughB11() {
        // B01-B04: only terminal incomplete startup outcomes are retryable.
        assertTrue(TrackingService.shouldRetryStartupInitialization(false, false, false, "FAILED"));
        assertTrue(TrackingService.shouldRetryStartupInitialization(false, false, false, "INTERRUPTED"));
        assertTrue(TrackingService.shouldRetryStartupInitialization(false, false, false, "ABORTED"));
        // B05-B11: no duplicate, premature, or invalid retry.
        assertFalse(TrackingService.shouldRetryStartupInitialization(true, false, false, "READY"));
        assertFalse(TrackingService.shouldRetryStartupInitialization(false, true, false, "FAILED"));
        assertFalse(TrackingService.shouldRetryStartupInitialization(false, false, true, "FAILED"));
        assertFalse(TrackingService.shouldRetryStartupInitialization(false, false, false, "RUNNING"));
        assertFalse(TrackingService.shouldRetryStartupInitialization(false, false, false, "NOT_STARTED"));
        assertFalse(TrackingService.shouldRetryStartupInitialization(false, false, false, "UNKNOWN"));
        assertFalse(TrackingService.shouldRetryStartupInitialization(false, false, false, ""));
        assertFalse(TrackingService.shouldRetryStartupInitialization(false, false, false, null));
    }

    @Test
    public void startupStateOwnershipRejectsLateOlderInstanceWrites() throws Exception {
        TrackingService oldService = new TrackingService();
        setField(oldService, "startupOutcome", "RUNNING");
        setField(oldService, "startupStage", "NETWORK_OBSERVERS");
        String previousOwner = (String) staticField(TrackingService.class, "activeStartupServiceInstanceId");
        try {
            setStaticField(TrackingService.class, "activeStartupServiceInstanceId", "replacement-instance");
            Method terminal = TrackingService.class.getDeclaredMethod(
                    "recordStartupTerminal", String.class, String.class);
            terminal.setAccessible(true);
            terminal.invoke(oldService, "FAILED", "late exception from old worker");
            Method stage = TrackingService.class.getDeclaredMethod("recordStartupStage", String.class);
            stage.setAccessible(true);
            stage.invoke(oldService, "READY");

            assertEquals("RUNNING", trackingField(oldService, "startupOutcome"));
            assertEquals("NETWORK_OBSERVERS", trackingField(oldService, "startupStage"));
            assertFalse("a stale instance must not own the active startup record",
                    TrackingService.isStartupStateOwner(
                            (String) trackingField(oldService, "serviceInstanceId"), "replacement-instance"));
        } finally {
            setStaticField(TrackingService.class, "activeStartupServiceInstanceId", previousOwner);
        }
    }

    @Test
    public void staleServiceCannotPublishReadyOrStartAnotherWorker() throws Exception {
        TrackingService oldService = new TrackingService();
        String previousOwner = (String) staticField(TrackingService.class, "activeStartupServiceInstanceId");
        try {
            setStaticField(TrackingService.class, "activeStartupServiceInstanceId", "replacement-instance");
            Method publish = TrackingService.class.getDeclaredMethod("publishStartupReady", boolean.class);
            publish.setAccessible(true);
            publish.invoke(oldService, true);
            assertFalse("a stale Service must not publish READY", booleanField(oldService, "startupReady"));

            Method start = TrackingService.class.getDeclaredMethod("startStartupInitializationWorker");
            start.setAccessible(true);
            start.invoke(oldService);
            assertNull("a stale Service must not create a replacement initialization worker",
                    trackingField(oldService, "startupThread"));
        } finally {
            setStaticField(TrackingService.class, "activeStartupServiceInstanceId", previousOwner);
        }
    }

    @Test
    public void startupStateOwnerMustBeExactNonEmptyInstanceId() {
        assertTrue(TrackingService.isStartupStateOwner("instance-A", "instance-A"));
        assertFalse(TrackingService.isStartupStateOwner("instance-A", "instance-B"));
        assertFalse(TrackingService.isStartupStateOwner("", ""));
        assertFalse(TrackingService.isStartupStateOwner(null, "instance-B"));
        assertFalse(TrackingService.isStartupStateOwner("instance-A", null));
    }


    @Test
    public void injectedStartupStageFailureIsPersistedAndRetryable() throws Exception {
        ServiceController<StartupStageFaultInjectionService> controller =
                Robolectric.buildService(StartupStageFaultInjectionService.class);
        StartupStageFaultInjectionService service = controller.get();
        service.failAtStage = "NETWORK_OBSERVERS";
        controller.create();

        assertTrue("the selected startup stage must be reached",
                service.injectedFailure.await(5L, TimeUnit.SECONDS));
        Thread worker = (Thread) field(service, "startupThread");
        if (worker != null) worker.join(5000L);

        assertEquals("NETWORK_OBSERVERS", field(service, "startupStage"));
        assertEquals("FAILED", field(service, "startupOutcome"));
        assertFalse("a failed initialization must not publish READY",
                booleanField(service, "startupReady"));
        assertTrue("a terminal failure with no live worker must be eligible for full retry",
                TrackingService.shouldRetryStartupInitialization(
                        false, worker != null && worker.isAlive(), false,
                        (String) field(service, "startupOutcome")));

        Method retry = TrackingService.class.getDeclaredMethod("retryFailedStartupInitialization");
        retry.setAccessible(true);
        assertTrue("the next self-heal wake must start the complete initialization again",
                (Boolean) retry.invoke(service));
        Thread retryWorker = (Thread) field(service, "startupThread");
        assertNotNull(retryWorker);
        assertTrue("recovery must create a new worker only after the failed worker exits",
                worker != retryWorker);
        if (retryWorker != null) retryWorker.join(10000L);
        controller.destroy();
    }

}
