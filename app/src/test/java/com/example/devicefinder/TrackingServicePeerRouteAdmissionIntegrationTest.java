package com.example.devicefinder;

import static org.junit.Assert.*;

import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * Service-level A3 coverage for the production peer.challenge -> Peer×Path route commit
 * boundary and the route resolver used by LAN chat dispatch. These tests intentionally
 * avoid SQLite compatibility rows: only the live path registry can authorize multi-path TX.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class TrackingServicePeerRouteAdmissionIntegrationTest {
    private static final long NOW = 1_000_000L;

    private static DatagramSocket socket() throws Exception {
        return new DatagramSocket(0, InetAddress.getByName("127.0.0.1"));
    }

    private static InetSocketAddress endpoint(String ip, int port) throws Exception {
        return new InetSocketAddress(InetAddress.getByName(ip), port);
    }

    private static LanChatPathRegistry registry(TrackingService service) throws Exception {
        java.lang.reflect.Field field = TrackingService.class.getDeclaredField("lanChatPathRegistry");
        field.setAccessible(true);
        return (LanChatPathRegistry) field.get(service);
    }

    @Test
    public void secondaryOnlyChallengeAdmissionBecomesAChatDispatchRoute() throws Exception {
        TrackingService service = new TrackingService();
        LanChatPathRegistry registry = registry(service);
        DatagramSocket secondary = socket();
        String secondaryPath = "ap|ap0|192.168.43.1/24";
        try {
            registry.registerListener(secondaryPath, secondary, 41L);
            InetSocketAddress peer = endpoint("192.168.43.22", 8888);

            assertNull("an observed or unknown peer has no send authority before challenge admission",
                    service.resolveCurrentPeerRouteForDispatch(
                            "peer-secondary", "primary-not-present", NOW));
            assertTrue(service.admitVerifiedPeerRouteForCurrentIngress(
                    "peer-secondary", secondaryPath, peer, secondary, 41L,
                    NOW, NOW + 120_000L));
            assertEquals("secondary-only authentication creates exactly one path route", 1,
                    registry.getFreshPeerRoutes("peer-secondary", NOW + 1L).size());

            LanChatPathRegistry.RouteBinding target =
                    service.resolveCurrentPeerRouteForDispatch(
                            "peer-secondary", "primary-not-present", NOW + 1L);
            assertNotNull("a secondary-only authenticated peer is eligible for group dispatch", target);
            assertEquals(secondaryPath, target.route.pathFingerprint);
            assertSame(secondary, target.listener.socket);
            assertTrue(target.isCurrentAndUsable());
            assertTrue(registry.isCurrentBinding(target));
        } finally {
            secondary.close();
        }
    }

    @Test
    public void samePeerAuthenticationOnStaAndApRetainsBothIndependentRoutes() throws Exception {
        TrackingService service = new TrackingService();
        LanChatPathRegistry registry = registry(service);
        DatagramSocket sta = socket();
        DatagramSocket ap = socket();
        String staPath = "sta|wlan0|192.168.1.20/24";
        String apPath = "ap|ap0|192.168.43.1/24";
        try {
            registry.registerListener(staPath, sta, 51L);
            registry.registerListener(apPath, ap, 52L);
            assertTrue(service.admitVerifiedPeerRouteForCurrentIngress(
                    "same-peer", staPath, endpoint("192.168.1.31", 8888),
                    sta, 51L, NOW, NOW + 120_000L));
            assertTrue(service.admitVerifiedPeerRouteForCurrentIngress(
                    "same-peer", apPath, endpoint("192.168.43.32", 8889),
                    ap, 52L, NOW + 1L, NOW + 120_001L));

            assertEquals("one Peer owns two independent path routes", 2,
                    registry.getFreshPeerRoutes("same-peer", NOW + 2L).size());
            LanChatPathRegistry.RouteBinding preferredAp =
                    service.resolveCurrentPeerRouteForDispatch("same-peer", apPath, NOW + 2L);
            assertNotNull(preferredAp);
            assertEquals(apPath, preferredAp.route.pathFingerprint);
            LanChatPathRegistry.RouteBinding preferredSta =
                    service.resolveCurrentPeerRouteForDispatch("same-peer", staPath, NOW + 2L);
            assertNotNull(preferredSta);
            assertEquals("freshest authenticated path outranks an older preference",
                    apPath, preferredSta.route.pathFingerprint);
        } finally {
            sta.close();
            ap.close();
        }
    }

    @Test
    public void revokingOneAuthenticatedPathDoesNotRemoveTheOtherPathOrItsDispatchAuthority()
            throws Exception {
        TrackingService service = new TrackingService();
        LanChatPathRegistry registry = registry(service);
        DatagramSocket sta = socket();
        DatagramSocket ap = socket();
        String staPath = "sta|wlan0|192.168.1.20/24";
        String apPath = "ap|ap0|192.168.43.1/24";
        try {
            registry.registerListener(staPath, sta, 61L);
            registry.registerListener(apPath, ap, 62L);
            assertTrue(service.admitVerifiedPeerRouteForCurrentIngress(
                    "peer", staPath, endpoint("192.168.1.31", 8888),
                    sta, 61L, NOW, NOW + 120_000L));
            assertTrue(service.admitVerifiedPeerRouteForCurrentIngress(
                    "peer", apPath, endpoint("192.168.43.32", 8888),
                    ap, 62L, NOW, NOW + 120_000L));

            assertTrue(registry.removeListener(apPath, ap, 62L));
            assertNull(registry.getFreshPeerRouteBinding("peer", apPath, NOW + 1L));
            LanChatPathRegistry.RouteBinding surviving =
                    service.resolveCurrentPeerRouteForDispatch("peer", apPath, NOW + 1L);
            assertNotNull(surviving);
            assertEquals(staPath, surviving.route.pathFingerprint);
            assertSame(sta, surviving.listener.socket);
        } finally {
            sta.close();
            ap.close();
        }
    }

    @Test
    public void delayedAckFromOldListenerGenerationCannotOverwriteCurrentRoute() throws Exception {
        TrackingService service = new TrackingService();
        LanChatPathRegistry registry = registry(service);
        DatagramSocket oldSocket = socket();
        DatagramSocket currentSocket = socket();
        String path = "sta|wlan0|192.168.1.20/24";
        try {
            registry.registerListener(path, oldSocket, 70L);
            registry.registerListener(path, currentSocket, 71L);

            assertFalse("old ACK ingress must fail exact socket/generation admission",
                    service.admitVerifiedPeerRouteForCurrentIngress(
                            "peer", path, endpoint("192.168.1.31", 8888),
                            oldSocket, 70L, NOW, NOW + 120_000L));
            assertTrue(registry.getFreshPeerRoutes("peer", NOW + 1L).isEmpty());

            assertTrue(service.admitVerifiedPeerRouteForCurrentIngress(
                    "peer", path, endpoint("192.168.1.32", 8888),
                    currentSocket, 71L, NOW + 2L, NOW + 120_002L));
            LanChatPathRegistry.RouteBinding current =
                    service.resolveCurrentPeerRouteForDispatch("peer", path, NOW + 3L);
            assertNotNull(current);
            assertSame(currentSocket, current.listener.socket);
            assertEquals(71L, current.route.listenerGeneration);
            assertEquals("192.168.1.32",
                    current.route.endpoint.getAddress().getHostAddress());
        } finally {
            oldSocket.close();
            currentSocket.close();
        }
    }

    @Test
    public void ackWithoutMatchingOutstandingChallengeCannotCreateARegistryRoute()
            throws Exception {
        TrackingService service = new TrackingService();
        LanChatPathRegistry registry = registry(service);
        DatagramSocket listener = socket();
        String path = "sta|wlan0|192.168.1.20/24";
        try {
            registry.registerListener(path, listener, 81L);
            LanPeerChallengeAckPolicy.Rejection rejection =
                    LanPeerChallengeAckPolicy.evaluate(true, false, true, true, true,
                            "peer", "local", 8888, null, null,
                            InetAddress.getByName("192.168.1.31"));
            assertEquals(LanPeerChallengeAckPolicy.Rejection.UNKNOWN_OR_EXPIRED_NONCE, rejection);
            assertTrue("rejected ACK has no route-admission path",
                    registry.getFreshPeerRoutes("peer", NOW + 1L).isEmpty());
        } finally {
            listener.close();
        }
    }
    @Test
    public void persistedRouteMarkerFromPreviousServiceCannotRestoreDispatchAfterRestart()
            throws Exception {
        android.content.Context context = org.robolectric.RuntimeEnvironment.getApplication();
        String database = "lan_service_restart_route.db";
        context.deleteDatabase(database);
        LanChatStore store = new LanChatStore(context, database);
        TrackingService previousService = new TrackingService();
        TrackingService replacementService = new TrackingService();
        java.lang.reflect.Field epochField = TrackingService.class.getDeclaredField("serviceInstanceId");
        epochField.setAccessible(true);
        String previousEpoch = (String) epochField.get(previousService);
        String replacementEpoch = (String) epochField.get(replacementService);
        assertNotEquals("each Service lifetime owns a distinct epoch", previousEpoch, replacementEpoch);

        String path = "sta|wlan0|192.168.1.20/24";
        try {
            store.getWritableDatabase();
            assertTrue(store.upsertPeer("peer-after-restart", "android", "android-main", "scope",
                    "192.168.1.31", 8888, 1_000L, 121_000L, path, 71L, previousEpoch));
            assertTrue(store.markPeerRouteRegistryAdmitted("peer-after-restart", "192.168.1.31",
                    8888, 1_001L, path, 71L, previousEpoch));
            store.closeStore();

            // Reopen the durable database exactly as a new Service process would.
            store = new LanChatStore(context, database);
            assertTrue("the old compatibility marker may remain on disk",
                    store.hasFreshVerifiedPeerRoute("peer-after-restart", "192.168.1.31",
                            8888, 2_000L, path, 71L, previousEpoch));
            assertFalse("a new Service epoch cannot inherit the old listener admission",
                    store.hasFreshVerifiedPeerRoute("peer-after-restart", "192.168.1.31",
                            8888, 2_000L, path, 71L, replacementEpoch));
            assertNull("a persisted marker cannot repopulate the new in-memory Peer×Path Registry",
                    replacementService.resolveCurrentPeerRouteForDispatch(
                            "peer-after-restart", path, 2_000L));

            DatagramSocket current = socket();
            try {
                registry(replacementService).registerListener(path, current, 71L);
                assertTrue("fresh challenge admission on the new listener epoch restores the route",
                        replacementService.admitVerifiedPeerRouteForCurrentIngress(
                                "peer-after-restart", path, endpoint("192.168.1.31", 8888),
                                current, 71L, NOW, NOW + 120_000L));
                assertNotNull(replacementService.resolveCurrentPeerRouteForDispatch(
                        "peer-after-restart", path, NOW + 1L));
            } finally {
                current.close();
            }
        } finally {
            store.closeStore();
            context.deleteDatabase(database);
        }
    }

}
