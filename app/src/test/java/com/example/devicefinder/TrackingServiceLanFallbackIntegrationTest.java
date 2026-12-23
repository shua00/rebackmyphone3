package com.example.devicefinder;

import android.content.Context;
import android.net.Network;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ServiceController;
import org.robolectric.annotation.Config;

import java.lang.reflect.Constructor;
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
        primarySocket = new FailingDatagramSocket();
        fallbackSocket = new RedirectingDatagramSocket(receiver.getLocalPort());

        InetAddress primaryPeerAddress = InetAddress.getByName("192.168.50.11");
        InetSocketAddress primaryEndpoint =
                new InetSocketAddress(primaryPeerAddress, 8887);
        assertTrue(store.enqueueWithRecipientSnapshot(MESSAGE_ID, "desktop-peer",
                "service fallback integration", System.currentTimeMillis(),
                Collections.singletonMap(PEER_ID, primaryEndpoint)));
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
    public void realTrackingServiceSendEntryAutomaticallyFallsBackFromPathAToPathB()
            throws Exception {
        Method send = TrackingService.class.getDeclaredMethod(
                "sendLocalUdpMessage", String.class, String.class);
        send.setAccessible(true);
        send.invoke(service, "service fallback integration", MESSAGE_ID);

        DatagramPacket received = new DatagramPacket(new byte[4096], 4096);
        receiver.receive(received);
        String payload = new String(received.getData(), received.getOffset(),
                received.getLength(), StandardCharsets.UTF_8);
        assertTrue("Path B must receive the authenticated production chat packet",
                payload.contains("chat.message"));
        assertTrue("Path B packet must contain the fixed message id",
                payload.contains(MESSAGE_ID));

        LanChatStore.Target target = store.loadTargets(MESSAGE_ID).get(0);
        assertEquals("primary failure and fallback each charge one endpoint attempt",
                2, target.attemptCount);
        assertEquals("fallback attempt must be durably bound to Path B",
                "192.168.51.12:8887", target.lastAttemptEndpoint);
        assertFalse("UDP transport success is not final authenticated chat.ack",
                store.isTargetAcked(MESSAGE_ID, PEER_ID));
        assertTrue("Path A test socket remains bound but its send operation failed",
                primarySocket.isBound() && !primarySocket.isClosed());
        LanChatListenerRuntime runtime =
                (LanChatListenerRuntime) getField(service, "lanChatListenerRuntime");
        LanChatListenerRuntime.Lease fallbackLease = null;
        String primaryFingerprint = (String) getField(service, "rescueSocketPathFingerprint");
        for (LanChatListenerRuntime.Lease lease : runtime.snapshot()) {
            if (!primaryFingerprint.equals(lease.pathFingerprint)) fallbackLease = lease;
        }
        assertNotNull("Path B lease remains registered", fallbackLease);
        assertTrue("Path B lease remains current", runtime.isCurrent(fallbackLease));
    }

    /** Path A remains a valid bound lease but deterministically fails only at send(). */
    private static final class FailingDatagramSocket extends DatagramSocket {
        FailingDatagramSocket() throws Exception {
            super(0, InetAddress.getLoopbackAddress());
        }
        @Override public void send(DatagramPacket packet) throws IOException {
            throw new SocketException("injected Path A send failure");
        }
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

    private static void setField(Object target, String name, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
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
            // Android hides Network construction from application code. Robolectric can
            // instantiate the SDK stub reflectively; distinct interface names keep path identities
            // independent while sharing the same synthetic Network object.
            Constructor<Network> networkConstructor = Network.class.getDeclaredConstructor();
            networkConstructor.setAccessible(true);
            Network networkA = networkConstructor.newInstance();
            Network networkB = networkA;
            LanNetworkPath pathA = LanNetworkPath.fromAndroidNetwork(networkA, "wlan0",
                    (Inet4Address) InetAddress.getByName("192.168.50.2"), 24,
                    (Inet4Address) InetAddress.getByName("192.168.50.255"));
            LanNetworkPath pathB = LanNetworkPath.fromAndroidNetwork(networkB, "wlan1",
                    (Inet4Address) InetAddress.getByName("192.168.51.2"), 24,
                    (Inet4Address) InetAddress.getByName("192.168.51.255"));
            LanTransferPathSet pathSet = LanTransferPathSet.select(
                    Arrays.asList(pathA, pathB), Collections.<LanNetworkPath>emptyList(),
                    Collections.<String>emptySet());
            LanChatListenerPathPlan listenerPlan =
                    LanChatListenerPathPlan.from(pathSet, networkA);
            LanPathLifecycle.Reconciliation plan = lifecycle.reconcileCompletePlan(Arrays.asList(pathA, pathB));
            LanPathVersion versionA = plan.current.versionFor(pathA.identity());
            LanPathVersion versionB = plan.current.versionFor(pathB.identity());
            LanPathResourceOwner ownerA = new LanPathResourceOwner(versionA, lifecycle);
            LanPathResourceOwner ownerB = new LanPathResourceOwner(versionB, lifecycle);
            String fingerprintA = pathA.diagnosticFingerprint();
            String fingerprintB = pathB.diagnosticFingerprint();
            runtime.register(fingerprintA, socketA, versionA, ownerA);
            runtime.register(fingerprintB, socketB, versionB, ownerB);
            LanChatListenerInstance primaryInstance =
                    new LanChatListenerInstance(fingerprintA, versionA, ownerA);
            assertTrue(primaryInstance.attachSocket(socketA));
            assertTrue(runtime.installInstance(primaryInstance));
            setField(service, "activeLanChatListenerInstance", primaryInstance);
            setField(service, "lanChatListenerPathPlan", listenerPlan);
            setField(service, "rescueSocketBoundPath", pathA);
            setField(service, "lanChatBoundWifiNetwork", networkA);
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
