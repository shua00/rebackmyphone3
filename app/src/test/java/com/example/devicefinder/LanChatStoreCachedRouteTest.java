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
}
