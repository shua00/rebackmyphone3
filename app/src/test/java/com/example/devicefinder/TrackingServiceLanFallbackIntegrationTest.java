package com.example.devicefinder;

import android.content.Context;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.annotation.Config;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TrackingServiceLanFallbackIntegrationTest {
    private static final String MESSAGE_ID = "tracking-service-path-a-to-b";
    private static final String PEER_ID = "service-fallback-peer";
    private ServiceController<TrackingService> controller;
    private TrackingService service;
    private LanChatStore store;
    private DatagramSocket receiver;
    private DatagramSocket primarySocket;
    private DatagramSocket fallbackSocket;

    @Before
    public void setUp() throws Exception {
        // Each service test owns a clean durable Outbox; stale rows must not consume its retry budget.
        RuntimeEnvironment.getApplication().deleteDatabase("lan_p2p_delivery.db");
        controller = Robolectric.buildService(TrackingService.class).create();
        service = controller.get();
        store = (LanChatStore) getField(service, "lanChatStore");
        assertNotNull("TrackingService must initialize its durable Outbox", store);
        Context context = service.getApplicationContext();
        // Fixed recipient snapshots intentionally admit only protocol listener ports.
        receiver = new DatagramSocket(0, InetAddress.getByName("127.0.0.1"));
        receiver.setSoTimeout(2500);
        primarySocket = new DatagramSocket(0, InetAddress.getLoopbackAddress());
        fallbackSocket = new RedirectingDatagramSocket(receiver.getLocalPort());

        InetAddress primaryPeerAddress = InetAddress.getByName("192.168.50.11");
        InetSocketAddress primaryEndpoint =
                new InetSocketAddress(primaryPeerAddress, 8887);
        assertTrue(store.enqueueWithRecipientSnapshot(MESSAGE_ID, "desktop-peer",
                "service fallback integration", System.currentTimeMillis(),
                Collections.singletonMap(PEER_ID, primaryEndpoint)));
        assertTrue("primary attempt is durably charged before send",
                store.markAttempt(MESSAGE_ID, PEER_ID,
                        primaryPeerAddress.getHostAddress() + ":8887", ""));

        LanChatPathLifecycleAccess.install(service, primarySocket, fallbackSocket,
                primaryPeerAddress, 8887);
    }

    @After
    public void tearDown() {
        if (primarySocket != null) primarySocket.close();
        if (fallbackSocket != null) fallbackSocket.close();
        if (receiver != null) receiver.close();
        if (controller != null) controller.destroy();
    }

    @Test
    public void realTrackingServicePrimarySendFailureRunsFallbackHandlerAndSendsOnPathB()
            throws Exception {
        LanChatPathRegistry registry = (LanChatPathRegistry) getField(service, "lanChatPathRegistry");
        LanChatListenerRuntime runtime = (LanChatListenerRuntime) getField(service, "lanChatListenerRuntime");
        String pathA = (String) getField(service, "rescueSocketPathFingerprint");
        LanChatListenerRuntime.Lease primaryLease = runtime.get(pathA);
        assertNotNull(primaryLease);
        LanChatDispatchContext primaryContext = LanChatDispatchContext.capture(
                runtime, primarySocket, pathA, primaryLease.generation);
        assertNotNull(primaryContext);
        // Capture the primary binding before inducing failure. The production send path
        // already owns this exact binding when its UDP send throws; after socket closure,
        // the registry correctly stops advertising Path A as a fresh usable route.
        LanChatPathRegistry.RouteBinding primaryBinding =
                LanAdaptiveRouteSelector.selectPrimaryBinding(registry, PEER_ID, pathA,
                        android.os.SystemClock.elapsedRealtime());
        assertNotNull("capture Path A binding before socket failure", primaryBinding);

        // Force the actual production send boundary to fail on Path A.
        primarySocket.close();
        byte[] primaryBytes = "primary-path-a".getBytes(StandardCharsets.UTF_8);
        DatagramPacket primaryPacket = new DatagramPacket(primaryBytes, primaryBytes.length,
                InetAddress.getLoopbackAddress(), receiver.getLocalPort());
        Method dispatch = TrackingService.class.getDeclaredMethod("dispatchLanChatTargetPacket",
                String.class, String.class, LanChatStore.class, LanChatDispatchContext.class,
                DatagramPacket.class, String.class, int.class, boolean.class);
        dispatch.setAccessible(true);
        try {
            dispatch.invoke(service, MESSAGE_ID, PEER_ID, store, primaryContext,
                    primaryPacket, "CHAT_UNICAST_VERIFIED", -1, false);
            fail("closed Path A socket must fail at the real production datagram sender");
        } catch (InvocationTargetException expected) {
            assertTrue("Path A failure must be a SocketException",
                    expected.getCause() instanceof SocketException);
        }
        assertFalse("Path A lease must be unusable after the real send failure",
                primaryLease.isSocketUsable());

        java.util.List<LanChatPathRegistry.RouteBinding> fallbackCandidates =
                LanAdaptiveRouteSelector.selectFallbackBindings(registry, PEER_ID, primaryBinding,
                        pathA, android.os.SystemClock.elapsedRealtime(),
                        LanAdaptiveRouteSelector.MAX_FALLBACK_ROUTES);
        LanNetworkPath debugPathB = LanNetworkPath.localInterfaceCandidate("wlan1",
                (Inet4Address) InetAddress.getByName("192.168.51.2"), 24,
                (Inet4Address) InetAddress.getByName("192.168.51.255"));
        String debugFingerprintB = debugPathB.diagnosticFingerprint();
        LanChatListenerRuntime.Lease debugLeaseB = runtime.get(debugFingerprintB);
        LanChatPathRegistry.RouteBinding debugBindingB =
                registry.getFreshPeerRouteBinding(PEER_ID, debugFingerprintB,
                        android.os.SystemClock.elapsedRealtime());
        System.out.println("ZL-05B-6 fallback diagnostics"
                + " runtimeListeners=" + runtime.unicastListenerCount()
                + " registryListeners=" + registry.unicastListenerCount()
                + " pathA=" + pathA + " pathB=" + debugFingerprintB
                + " leaseB=" + (debugLeaseB != null)
                + " socketUsableB=" + (debugLeaseB != null && debugLeaseB.isSocketUsable())
                + " leaseCurrentB=" + (debugLeaseB != null && runtime.isCurrent(debugLeaseB))
                + " ownerActiveB=" + (debugLeaseB != null && debugLeaseB.resourceOwner != null
                        && debugLeaseB.resourceOwner.isActive())
                + " registryListenerB=" + (registry.getListener(
                        LanChatListenerKey.unicast(debugFingerprintB)) != null)
                + " routeBindingB=" + (debugBindingB != null)
                + " fallbackCount=" + fallbackCandidates.size());
        assertEquals("Path B must be the one eligible fallback; see diagnostics above",
                1, fallbackCandidates.size());
        LanChatPathRegistry.RouteBinding expectedFallback = fallbackCandidates.get(0);
        assertTrue("alternate RouteBinding must still be current", registry.isCurrentBinding(expectedFallback));
        assertTrue("alternate RouteBinding and listener must be jointly usable",
                expectedFallback.isCurrentAndUsable());
        LanChatListenerRuntime.Lease expectedFallbackLease =
                runtime.get(expectedFallback.route.pathFingerprint);
        assertNotNull(expectedFallbackLease);
        assertTrue("alternate Listener Lease must still be current", runtime.isCurrent(expectedFallbackLease));
        assertTrue("alternate resource owner must still be active",
                expectedFallbackLease.resourceOwner != null
                        && expectedFallbackLease.resourceOwner.isActive());
        assertEquals("both path leases must remain registered for bounded fallback",
                2, runtime.unicastListenerCount());
        LanChatStore.Target beforeFallback = store.loadTargets(MESSAGE_ID).get(0);
        assertEquals(1, beforeFallback.attemptCount);
        assertEquals("192.168.50.11:8887", beforeFallback.lastAttemptEndpoint);
        LanChatDispatchContext expectedFallbackContext = LanChatDispatchContext.capture(
                runtime, expectedFallbackLease.socket, expectedFallback.route.pathFingerprint,
                expectedFallbackLease.generation);
        assertNotNull("alternate dispatch context must be capturable", expectedFallbackContext);
        assertTrue(expectedFallbackContext.isCurrent());

        byte[] fallbackPayload = "tracking-service-path-b-real-udp".getBytes(StandardCharsets.UTF_8);
        boolean fallbackDispatched = service.handleLanChatPrimaryDispatchFailure(
                MESSAGE_ID, PEER_ID, primaryBinding, fallbackPayload, null, store,
                new SocketException("simulated Path A send failure"));
        LanChatStore.Target afterFallback = store.loadTargets(MESSAGE_ID).get(0);
        assertEquals("Path B must reserve the second attempt before sending",
                2, afterFallback.attemptCount);
        assertEquals("Path B attempt must bind to its authenticated endpoint",
                "192.168.51.12:8887", afterFallback.lastAttemptEndpoint);
        assertTrue("production primary-failure handler must dispatch through verified Path B",
                fallbackDispatched);

        DatagramPacket received = new DatagramPacket(new byte[256], 256);
        receiver.receive(received);
        assertEquals("tracking-service-path-b-real-udp",
                new String(received.getData(), received.getOffset(), received.getLength(),
                        StandardCharsets.UTF_8));

        LanChatPathRegistry.RouteBinding fallbackBinding =
                LanAdaptiveRouteSelector.selectFallbackBindings(registry, PEER_ID, primaryBinding,
                        pathA, android.os.SystemClock.elapsedRealtime(),
                        LanAdaptiveRouteSelector.MAX_FALLBACK_ROUTES).get(0);
        LanChatListenerRuntime.Lease fallbackLease = runtime.get(fallbackBinding.route.pathFingerprint);
        assertNotNull("Path B must retain its own listener lease", fallbackLease);
        assertTrue("fallback endpoint attempt must be durably recorded",
                "192.168.51.12:8887".equals(store.loadTargets(MESSAGE_ID).get(0).lastAttemptEndpoint));
        assertFalse("Path A must remain closed", primaryLease.isSocketUsable());
        assertTrue("Path B lease must remain current", runtime.isCurrent(fallbackLease));
        assertFalse("a transport send is not a final authenticated chat.ack",
                store.isTargetAcked(MESSAGE_ID, PEER_ID));
    }

    /** Real UDP socket that redirects only the test's synthetic LAN destination to loopback. */
    private static final class RedirectingDatagramSocket extends DatagramSocket {
        private final int receiverPort;
        RedirectingDatagramSocket(int receiverPort) throws Exception {
            super(0, InetAddress.getByName("127.0.0.1"));
            this.receiverPort = receiverPort;
        }
        @Override public void send(DatagramPacket packet) throws IOException {
            byte[] payload = new byte[packet.getLength()];
            System.arraycopy(packet.getData(), packet.getOffset(), payload, 0, packet.getLength());
            super.send(new DatagramPacket(payload, payload.length,
                    InetAddress.getByName("127.0.0.1"), receiverPort));
        }
    }

    private static Object getField(Object target, String name) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(target);
    }

    /**
     * Installs two independently versioned real socket leases into the Service-owned
     * registries. No fake dispatcher or alternate fallback implementation is used.
     */
    private static final class LanChatPathLifecycleAccess {
        static void install(TrackingService service, DatagramSocket socketA, DatagramSocket socketB,
                InetAddress peerAddress, int peerPort) throws Exception {
            LanPathLifecycle lifecycle = (LanPathLifecycle) getField(service, "lanPathLifecycle");
            LanChatPathRegistry registry = (LanChatPathRegistry) getField(service, "lanChatPathRegistry");
            LanChatListenerRuntime runtime = (LanChatListenerRuntime) getField(service, "lanChatListenerRuntime");
            LanNetworkPath pathA = LanNetworkPath.localInterfaceCandidate("wlan0",
                    (Inet4Address) InetAddress.getByName("192.168.50.2"), 24,
                    (Inet4Address) InetAddress.getByName("192.168.50.255"));
            LanNetworkPath pathB = LanNetworkPath.localInterfaceCandidate("wlan1",
                    (Inet4Address) InetAddress.getByName("192.168.51.2"), 24,
                    (Inet4Address) InetAddress.getByName("192.168.51.255"));
            LanPathLifecycle.Reconciliation plan = lifecycle.reconcileCompletePlan(Arrays.asList(pathA, pathB));
            LanPathVersion versionA = plan.current.versionFor(pathA.identity());
            LanPathVersion versionB = plan.current.versionFor(pathB.identity());
            LanPathResourceOwner ownerA = new LanPathResourceOwner(versionA, lifecycle);
            LanPathResourceOwner ownerB = new LanPathResourceOwner(versionB, lifecycle);
            String fingerprintA = pathA.diagnosticFingerprint();
            String fingerprintB = pathB.diagnosticFingerprint();
            runtime.register(fingerprintA, socketA, versionA, ownerA);
            runtime.register(fingerprintB, socketB, versionB, ownerB);
            // Runtime.register atomically publishes its exact Listener into PathRegistry.
            // Do not register a second Listener here: replacing that object would invalidate
            // the Runtime Lease's identity-based currentness check.
            long now = android.os.SystemClock.elapsedRealtime();
            registry.recordVerifiedPeer(PEER_ID, fingerprintA,
                    new InetSocketAddress(peerAddress, peerPort), now, now + 120_000L);
            registry.recordVerifiedPeer(PEER_ID, fingerprintB,
                    new InetSocketAddress(InetAddress.getByName("192.168.51.12"), peerPort),
                    now, now + 120_000L);
            Field primaryPath = service.getClass().getDeclaredField("rescueSocketPathFingerprint");
            primaryPath.setAccessible(true);
            primaryPath.set(service, fingerprintA);
            Field primarySocket = service.getClass().getDeclaredField("rescueSocketRef");
            primarySocket.setAccessible(true);
            primarySocket.set(service, socketA);
            ((AtomicLong) getField(service, "lanSocketGeneration")).set(0L);
        }
    }
}
