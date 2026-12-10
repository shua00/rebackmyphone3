package com.example.devicefinder;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DirectedChallengeAdmissionServiceTest {
    private static Object field(Object target, String name) throws Exception {
        Class<?> type = target.getClass();
        while (type != null) {
            try {
                Field field = type.getDeclaredField(name);
                field.setAccessible(true);
                return field.get(target);
            } catch (NoSuchFieldException missing) {
                type = type.getSuperclass();
            }
        }
        throw new NoSuchFieldException(name);
    }

    private static void invoke(Object target, String name, Class<?>[] types, Object... args)
            throws Exception {
        Method method = TrackingService.class.getDeclaredMethod(name, types);
        method.setAccessible(true);
        method.invoke(target, args);
    }

    @Test
    public void concurrentServiceEntryPointsCreateOnlyOneDirectedNonceForSamePeerAndLease()
            throws Exception {
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        DatagramSocket socket = null;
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
            LanNetworkPath path = LanNetworkPath.localInterfaceCandidate(
                    "test-directed-admission-loopback",
                    (Inet4Address) InetAddress.getByName("127.0.0.1"), 8, null);
            List<LanNetworkPath> plan = new ArrayList<>();
            LanPathLifecycle.Snapshot current = lifecycle.currentSnapshot();
            if (current != null) plan.addAll(current.paths());
            plan.add(path);
            lifecycle.reconcileCompletePlan(plan);
            LanPathVersion version = lifecycle.versionFor(path.identity());
            assertNotNull("synthetic loopback path must have a current generation", version);

            LanPathResourceOwner owner = new LanPathResourceOwner(version, lifecycle);
            LanChatListenerInstance instance =
                    new LanChatListenerInstance(path.diagnosticFingerprint(), version, owner);
            socket = new DatagramSocket(null);
            socket.bind(new java.net.InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0));
            assertTrue(instance.attachSocket(socket));
            assertTrue(runtime.installInstance(instance));
            runtime.register(instance.pathFingerprint, socket, version, owner);
            LanChatListenerRuntime.Lease lease = runtime.getBySocket(socket);
            assertNotNull("registered socket must have a live Listener Lease", lease);
            LanChatDispatchContext context = LanChatDispatchContext.capture(
                    runtime, socket, instance.pathFingerprint, lease.generation);
            assertNotNull("dispatch context must capture the installed lease", context);

            CountDownLatch ready = new CountDownLatch(2);
            CountDownLatch start = new CountDownLatch(1);
            AtomicReference<Throwable> failure = new AtomicReference<>();
            final DatagramSocket dispatchSocket = socket;
            final LanChatDispatchContext dispatchContext = context;
            final InetAddress peerAddress = InetAddress.getByName("127.0.0.1");
            Thread socketEntry = new Thread(() -> {
                ready.countDown();
                try {
                    start.await();
                    invoke(service, "sendDirectedPeerChallenge",
                            new Class<?>[]{DatagramSocket.class, String.class,
                                    InetAddress.class, int.class},
                            dispatchSocket, "peer-race-01", peerAddress, 8888);
                } catch (Throwable error) {
                    failure.compareAndSet(null, error);
                }
            }, "test-directed-challenge-socket-entry");
            Thread contextEntry = new Thread(() -> {
                ready.countDown();
                try {
                    start.await();
                    invoke(service, "sendDirectedPeerChallenge",
                            new Class<?>[]{LanChatDispatchContext.class, DatagramSocket.class,
                                    String.class, InetAddress.class, int.class},
                            dispatchContext, dispatchSocket, "peer-race-01", peerAddress, 8888);
                } catch (Throwable error) {
                    failure.compareAndSet(null, error);
                }
            }, "test-directed-challenge-context-entry");
            socketEntry.start();
            contextEntry.start();
            assertTrue("both independent Service entry points must be ready",
                    ready.await(2L, TimeUnit.SECONDS));
            start.countDown();
            socketEntry.join(3000L);
            contextEntry.join(3000L);

            assertTrue("both Service entry points must terminate",
                    !socketEntry.isAlive() && !contextEntry.isAlive());
            if (failure.get() != null) throw new AssertionError("Service challenge entry failed", failure.get());

            java.util.concurrent.ConcurrentHashMap<?, ?> pending =
                    (java.util.concurrent.ConcurrentHashMap<?, ?>) field(service, "pendingPeerChallenges");
            java.util.concurrent.ConcurrentHashMap<?, ?> admissions =
                    (java.util.concurrent.ConcurrentHashMap<?, ?>) field(service, "pendingPeerChallengeAdmissions");
            assertEquals("same Peer + same Path Lease must create exactly one nonce", 1, pending.size());
            assertEquals("the single nonce must own exactly one Admission token", 1, admissions.size());
        } finally {
            if (socket != null) socket.close();
            controller.destroy();
        }
    }
    @Test
    public void clearingOlderNonceDoesNotRemoveNewerPendingChallenge() throws Exception {
        ServiceController<TrackingService> controller =
                Robolectric.buildService(TrackingService.class).create();
        try {
            TrackingService service = controller.get();
            Thread startup = (Thread) field(service, "startupThread");
            if (startup != null) {
                startup.interrupt();
                startup.join(1000L);
            }

            @SuppressWarnings("unchecked")
            java.util.concurrent.ConcurrentHashMap<String, CountDownLatch> pending =
                    (java.util.concurrent.ConcurrentHashMap<String, CountDownLatch>)
                            field(service, "pendingPeerChallenges");
            @SuppressWarnings("unchecked")
            java.util.concurrent.ConcurrentHashMap<String, String> expectedPeers =
                    (java.util.concurrent.ConcurrentHashMap<String, String>)
                            field(service, "pendingPeerChallengeExpectedIds");
            CountDownLatch older = new CountDownLatch(1);
            CountDownLatch newer = new CountDownLatch(1);
            pending.put("nonce-older", older);
            pending.put("nonce-newer", newer);
            expectedPeers.put("nonce-older", "peer-older");
            expectedPeers.put("nonce-newer", "peer-newer");

            invoke(service, "clearPendingPeerChallenge",
                    new Class<?>[]{String.class}, "nonce-older");

            assertEquals("older nonce must be cleared by its exact key", false,
                    pending.containsKey("nonce-older"));
            assertEquals("newer in-flight nonce must remain pending", true,
                    pending.get("nonce-newer") == newer);
            assertEquals("newer peer expectation must remain intact", "peer-newer",
                    expectedPeers.get("nonce-newer"));
        } finally {
            controller.destroy();
        }
    }
}
