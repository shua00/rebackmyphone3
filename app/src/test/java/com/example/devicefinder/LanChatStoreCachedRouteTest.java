package com.example.devicefinder;

import android.content.Context;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class LanChatStoreCachedRouteTest {
    @Test public void cachedRouteRequiresExactUnexpiredListenerEpochAndEndpoint() {
        Context context = RuntimeEnvironment.getApplication();
        LanChatStore store = new LanChatStore(context);
        try {
            store.getWritableDatabase();
            assertTrue(store.upsertPeer("peer-1", "android", "android-main", "remote-scope",
                    "192.168.1.55", 8888, 1_000L, 3_000L, "wifi-path-a", 7L, "service-instance-1"));

            assertFalse(store.hasFreshVerifiedPeerRoute("peer-1", "192.168.1.55",
                    8888, 2_000L, "wifi-path-a", 7L, "service-instance-1"));
            assertFalse(store.markPeerRouteRegistryAdmitted("peer-1", "192.168.1.55",
                    8888, 2_000L, "wifi-path-a", 8L, "service-instance-1"));
            assertFalse(store.markPeerRouteRegistryAdmitted("peer-1", "192.168.1.56",
                    8888, 2_000L, "wifi-path-a", 7L, "service-instance-1"));
            assertFalse(store.markPeerRouteRegistryAdmitted("peer-1", "192.168.1.55",
                    8888, 2_000L, "wifi-path-a", 7L, "service-instance-2"));
            assertTrue(store.markPeerRouteRegistryAdmitted("peer-1", "192.168.1.55",
                    8888, 2_000L, "wifi-path-a", 7L, "service-instance-1"));
            assertTrue(store.hasFreshVerifiedPeerRoute("peer-1", "192.168.1.55",
                    8888, 2_000L, "wifi-path-a", 7L, "service-instance-1"));
            assertFalse(store.hasFreshVerifiedPeerRoute("peer-1", "192.168.1.55",
                    8888, 2_000L, "wifi-path-a", 7L, "service-instance-2"));
            assertFalse(store.hasFreshVerifiedPeerRoute("peer-1", "192.168.1.55",
                    8888, 3_000L, "wifi-path-a", 7L, "service-instance-1"));
            assertFalse(store.hasFreshVerifiedPeerRoute("peer-1", "192.168.1.55",
                    8888, 2_000L, "wifi-path-a", 8L, "service-instance-1"));
            assertFalse("a route verified on another path cannot authorize this path",
                    store.hasFreshVerifiedPeerRoute("peer-1", "192.168.1.55",
                            8888, 2_000L, "wifi-path-b", 7L, "service-instance-1"));
            assertFalse(store.hasFreshVerifiedPeerRoute("peer-1", "192.168.1.56",
                    8888, 2_000L, "wifi-path-a", 7L, "service-instance-1"));
            assertFalse(store.hasFreshVerifiedPeerRoute("peer-1", "192.168.1.55",
                    8889, 2_000L, "wifi-path-a", 7L, "service-instance-1"));

            assertTrue(store.upsertPeer("peer-2", "android", "android-main", "scope-a",
                    "192.168.1.56", 8888, 1_000L, 3_000L, "wifi-path-a", 7L, "service-instance-1"));
            assertTrue(store.markPeerRouteRegistryAdmitted("peer-2", "192.168.1.56",
                    8888, 2_000L, "wifi-path-a", 7L, "service-instance-1"));
            assertTrue(store.observePeer("peer-2", "android", "android-main", "scope-b",
                    "192.168.1.56", 8888, 2_000L, 4_000L));
            assertFalse(store.hasFreshVerifiedPeerRoute("peer-2", "192.168.1.56",
                    8888, 2_500L, "wifi-path-a", 7L, "service-instance-1"));
        } finally {
            store.closeStore();
        }
    }

    @Test public void observePeerCanSupersedeDurableMarkerWithoutRevokingPathScopedRoute()
            throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        LanChatStore store = new LanChatStore(context);
        java.net.DatagramSocket socket = new java.net.DatagramSocket(
                0, java.net.InetAddress.getByName("127.0.0.1"));
        LanChatPathRegistry registry = new LanChatPathRegistry();
        String path = "sta|wlan0|192.168.1.20/24";
        try {
            registry.registerListener(path, socket, 7L);
            java.net.InetSocketAddress endpoint =
                    new java.net.InetSocketAddress("192.168.1.55", 8888);
            registry.recordVerifiedPeer("peer-race", path, endpoint,
                    1_000L, 3_000L, socket, 7L);
            assertTrue(store.upsertPeer("peer-race", "android", "android-main", "scope-a",
                    "192.168.1.55", 8888, 1_000L, 3_000L, path, 7L, "service-instance"));

            // Deterministically interleave the separate peer.hello observer between
            // upsertPeer() and the subsequent Registry-admission marker CAS.
            assertTrue(store.observePeer("peer-race", "android", "android-main", "scope-b",
                    "192.168.43.2", 8888, 1_100L, 4_000L));
            assertFalse(store.markPeerRouteRegistryAdmitted("peer-race", "192.168.1.55",
                    8888, 1_200L, path, 7L, "service-instance"));

            LanChatPathRegistry.RouteBinding binding =
                    registry.getFreshPeerRouteBinding("peer-race", path, 1_300L);
            assertNotNull("the durable one-row hint race must not revoke the exact path route", binding);
            assertTrue(registry.isCurrentBinding(binding));
            assertEquals(endpoint, binding.route.endpoint);
        } finally {
            socket.close();
            registry.invalidatePath(path);
            store.closeStore();
        }
    }
    @Test public void onePeerCompatibilityRowCannotRepresentThePeerPathRegistry() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        String database = "lan_peer_compatibility_boundary.db";
        context.deleteDatabase(database);
        LanChatStore store = new LanChatStore(context, database);
        java.net.DatagramSocket sta = new java.net.DatagramSocket(
                0, java.net.InetAddress.getByName("127.0.0.1"));
        java.net.DatagramSocket ap = new java.net.DatagramSocket(
                0, java.net.InetAddress.getByName("127.0.0.1"));
        LanChatPathRegistry registry = new LanChatPathRegistry();
        String staPath = "sta|wlan0|192.168.1.20/24";
        String apPath = "ap|ap0|192.168.43.1/24";
        try {
            store.getWritableDatabase();
            registry.registerListener(staPath, sta, 31L);
            registry.registerListener(apPath, ap, 32L);
            assertTrue(registry.recordVerifiedPeer("peer-multipath", staPath,
                    new java.net.InetSocketAddress("192.168.1.31", 8888),
                    1_000L, 121_000L, sta, 31L) != null);
            assertTrue(registry.recordVerifiedPeer("peer-multipath", apPath,
                    new java.net.InetSocketAddress("192.168.43.32", 8889),
                    1_001L, 121_001L, ap, 32L) != null);

            assertTrue(store.upsertPeer("peer-multipath", "android", "android-main", "sta",
                    "192.168.1.31", 8888, 1_000L, 121_000L, staPath, 31L, "service-a"));
            assertTrue(store.markPeerRouteRegistryAdmitted("peer-multipath", "192.168.1.31",
                    8888, 1_001L, staPath, 31L, "service-a"));
            assertTrue(store.upsertPeer("peer-multipath", "android", "android-main", "ap",
                    "192.168.43.32", 8889, 1_002L, 121_002L, apPath, 32L, "service-a"));

            android.database.Cursor cursor = store.getReadableDatabase().rawQuery(
                    "SELECT COUNT(*),verified_path_fingerprint FROM lan_peers WHERE peer_id=?",
                    new String[]{"peer-multipath"});
            try {
                assertTrue(cursor.moveToFirst());
                assertEquals("SQLite remains one compatibility row per Peer", 1, cursor.getInt(0));
                assertEquals("the row is only the most recently written path hint", apPath,
                        cursor.getString(1));
            } finally {
                cursor.close();
            }
            assertEquals("the live registry independently retains STA and AP routes", 2,
                    registry.getFreshPeerRoutes("peer-multipath", 1_010L).size());
            assertNotNull(registry.getFreshPeerRouteBinding("peer-multipath", staPath, 1_010L));
            assertNotNull(registry.getFreshPeerRouteBinding("peer-multipath", apPath, 1_010L));
        } finally {
            registry.invalidatePath(staPath);
            registry.invalidatePath(apPath);
            sta.close();
            ap.close();
            store.closeStore();
            context.deleteDatabase(database);
        }
    }

}
