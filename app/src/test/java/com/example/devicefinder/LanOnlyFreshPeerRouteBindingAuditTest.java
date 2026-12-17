package com.example.devicefinder;

import static org.junit.Assert.*;

import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import org.junit.Test;

public class LanOnlyFreshPeerRouteBindingAuditTest {
    private static final long NOW = 1_000_000L;

    private static DatagramSocket socket() throws Exception {
        return new DatagramSocket(0, InetAddress.getByName("127.0.0.1"));
    }

    private static InetSocketAddress endpoint(String address) throws Exception {
        return new InetSocketAddress(InetAddress.getByName(address), 8888);
    }

    @Test public void returnsExactBindingWhenExactlyOneFreshUnicastPathExists()
            throws Exception {
        LanChatPathRegistry registry = new LanChatPathRegistry();
        DatagramSocket unicast = socket();
        DatagramSocket broadcast = socket();
        try {
            String path = "only|wlan0|192.168.1.2/24";
            LanChatPathRegistry.Listener listener =
                    registry.registerListener(path, unicast, 41L);
            // A broadcast-ingress listener is a second role on the same path, not a
            // second unicast route and must not make the fast-path lookup ambiguous.
            registry.registerListener(path, LanChatListenerKey.Role.BROADCAST_INGRESS,
                    broadcast, 42L);
            registry.recordVerifiedPeer("peer", path, endpoint("192.168.1.31"),
                    NOW, NOW + 100L, unicast, 41L);

            LanChatPathRegistry.RouteBinding binding =
                    registry.getOnlyFreshPeerRouteBinding("peer", NOW + 1L);
            assertNotNull(binding);
            assertSame(listener, binding.listener);
            assertEquals(path, binding.route.pathFingerprint);
            assertEquals(41L, binding.route.listenerGeneration);
            assertTrue(registry.isCurrentBinding(binding));
        } finally {
            unicast.close();
            broadcast.close();
        }
    }

    @Test public void returnsNullWhenThereAreZeroOrMultipleUnicastPaths()
            throws Exception {
        LanChatPathRegistry registry = new LanChatPathRegistry();
        DatagramSocket first = socket();
        DatagramSocket second = socket();
        try {
            assertNull(registry.getOnlyFreshPeerRouteBinding("peer", NOW));
            assertNull(registry.getOnlyFreshPeerRouteBinding(null, NOW));
            assertNull(registry.getOnlyFreshPeerRouteBinding("  ", NOW));

            String a = "sta|wlan0|192.168.1.2/24";
            String b = "ap|ap0|192.168.43.1/24";
            registry.registerListener(a, first, 51L);
            registry.recordVerifiedPeer("peer", a, endpoint("192.168.1.31"),
                    NOW, NOW + 100L, first, 51L);
            assertNotNull(registry.getOnlyFreshPeerRouteBinding("peer", NOW + 1L));

            registry.registerListener(b, second, 52L);
            assertNull("two unicast listeners make the single-path shortcut ambiguous",
                    registry.getOnlyFreshPeerRouteBinding("peer", NOW + 2L));
            assertNotNull("the explicitly keyed route remains independently available",
                    registry.getFreshPeerRouteBinding("peer", a, NOW + 2L));
        } finally {
            first.close();
            second.close();
        }
    }

    @Test public void expiredOnlyRouteIsNotReturned() throws Exception {
        LanChatPathRegistry registry = new LanChatPathRegistry();
        DatagramSocket listener = socket();
        try {
            String path = "only|wlan0|192.168.1.2/24";
            registry.registerListener(path, listener, 61L);
            registry.recordVerifiedPeer("peer", path, endpoint("192.168.1.31"),
                    NOW, NOW + 10L, listener, 61L);

            assertNull(registry.getOnlyFreshPeerRouteBinding("peer", NOW + 10L));
            assertTrue(registry.getFreshPeerRoutes("peer", NOW + 10L).isEmpty());
        } finally {
            listener.close();
        }
    }

    @Test public void broadcastOnlyListenerDoesNotQualifyAsUnicastPath() throws Exception {
        LanChatPathRegistry registry = new LanChatPathRegistry();
        DatagramSocket broadcast = socket();
        try {
            registry.registerListener("broadcast-only", LanChatListenerKey.Role.BROADCAST_INGRESS,
                    broadcast, 71L);
            assertNull(registry.getOnlyFreshPeerRouteBinding("peer", NOW));
        } finally {
            broadcast.close();
        }
    }
}
