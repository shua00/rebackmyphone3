package com.example.devicefinder;

import org.junit.Test;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.List;
import static org.junit.Assert.*;

public class LanAdaptiveRouteSelectorTest {
    private static final long NOW = 2_000_000L;
    private static DatagramSocket socket() throws Exception {
        return new DatagramSocket(0, InetAddress.getByName("127.0.0.1"));
    }
    private static InetSocketAddress endpoint(String ip) throws Exception {
        return new InetSocketAddress(InetAddress.getByName(ip), 8888);
    }

    @Test public void singleListenerUsesOnlyPreferredPathAndHasNoFallbackPlan() throws Exception {
        LanChatPathRegistry registry = new LanChatPathRegistry();
        DatagramSocket sta = socket();
        try {
            String path = "sta|wlan0|192.168.1.20/24";
            registry.registerListener(path, sta, 1);
            registry.recordVerifiedPeer("peer", path, endpoint("192.168.1.31"), NOW, NOW + 1000);

            LanChatPathRegistry.RouteBinding selected =
                    LanAdaptiveRouteSelector.selectPrimaryBinding(registry, "peer", path, NOW + 1);
            assertNotNull(selected);
            assertSame(sta, selected.listener.socket);
            assertTrue(registry.isCurrentBinding(selected));
            LanChatPathRegistry.RouteBinding soleLivePath =
                    LanAdaptiveRouteSelector.selectPrimaryBinding(
                            registry, "peer", "unrelated-path", NOW + 1);
            assertNotNull(soleLivePath);
            assertEquals(path, soleLivePath.route.pathFingerprint);
            assertSame(sta, soleLivePath.listener.socket);
            assertTrue(LanAdaptiveRouteSelector.selectFallbackBindings(
                    registry, "peer", selected, path, NOW + 1, 2).isEmpty());
        } finally { sta.close(); }
    }

    @Test public void soleSecondaryPathRemainsSelectableAfterPrimaryRetires() throws Exception {
        LanChatPathRegistry registry = new LanChatPathRegistry();
        DatagramSocket sta = socket(), ap = socket();
        String staPath = "sta|wlan0|192.168.1.20/24";
        String apPath = "ap|ap0|192.168.43.1/24";
        try {
            registry.registerListener(staPath, sta, 11L);
            registry.registerListener(apPath, ap, 12L);
            registry.recordVerifiedPeer("peer", staPath,
                    endpoint("192.168.1.31"), NOW, NOW + 1000L);
            registry.recordVerifiedPeer("peer", apPath,
                    endpoint("192.168.43.2"), NOW + 1L, NOW + 1001L);

            assertTrue(registry.removeListener(staPath, sta, 11L));
            assertEquals(1, registry.unicastListenerCount());
            LanChatPathRegistry.RouteBinding selected =
                    LanAdaptiveRouteSelector.selectPrimaryBinding(
                            registry, "peer", staPath, NOW + 2L);
            assertNotNull(selected);
            assertEquals(apPath, selected.route.pathFingerprint);
            assertSame(ap, selected.listener.socket);
            assertTrue(registry.isCurrentBinding(selected));
        } finally { sta.close(); ap.close(); }
    }

    @Test public void multiPathPrefersNewestVerifiedPathAndBuildsFallbackOnlyOnDemand()
            throws Exception {
        LanChatPathRegistry registry = new LanChatPathRegistry();
        DatagramSocket sta = socket(), ap = socket(), usb = socket();
        try {
            String s = "sta|wlan0|192.168.1.20/24";
            String a = "ap|ap0|192.168.43.1/24";
            String u = "usb|rndis0|192.168.42.1/24";
            registry.registerListener(s, sta, 11);
            registry.registerListener(a, ap, 12);
            registry.registerListener(u, usb, 13);
            registry.recordVerifiedPeer("peer", s, endpoint("192.168.1.31"), NOW + 30, NOW + 1000);
            registry.recordVerifiedPeer("peer", a, endpoint("192.168.43.2"), NOW + 10, NOW + 1000);
            registry.recordVerifiedPeer("peer", u, endpoint("192.168.42.2"), NOW + 20, NOW + 1000);

            LanChatPathRegistry.RouteBinding primary =
                    LanAdaptiveRouteSelector.selectPrimaryBinding(registry, "peer", a, NOW + 40);
            assertNotNull(primary);
            assertEquals(s, primary.route.pathFingerprint);
            assertSame(sta, primary.listener.socket);

            List<LanChatPathRegistry.RouteBinding> fallback =
                    LanAdaptiveRouteSelector.selectFallbackBindings(
                            registry, "peer", primary, s, NOW + 40, 9);
            assertEquals(2, fallback.size());
            assertEquals(u, fallback.get(0).route.pathFingerprint);
            assertEquals(a, fallback.get(1).route.pathFingerprint);
            assertTrue(registry.isCurrentBinding(fallback.get(0)));
            assertTrue(registry.isCurrentBinding(fallback.get(1)));
        } finally { sta.close(); ap.close(); usb.close(); }
    }

    @Test public void multiPathWithoutPreferredPathUsesNewestAuthenticatedRoute()
            throws Exception {
        LanChatPathRegistry registry = new LanChatPathRegistry();
        DatagramSocket sta = socket(), ap = socket();
        try {
            String s = "sta|wlan0|192.168.1.20/24", a = "ap|ap0|192.168.43.1/24";
            registry.registerListener(s, sta, 21);
            registry.registerListener(a, ap, 22);
            registry.recordVerifiedPeer("peer", s, endpoint("192.168.1.31"), NOW + 10, NOW + 1000);
            registry.recordVerifiedPeer("peer", a, endpoint("192.168.43.2"), NOW + 20, NOW + 1000);

            LanChatPathRegistry.RouteBinding primary =
                    LanAdaptiveRouteSelector.selectPrimaryBinding(registry, "peer", null, NOW + 30);
            assertNotNull(primary);
            assertEquals(a, primary.route.pathFingerprint);
        } finally { sta.close(); ap.close(); }
    }
    @Test public void ingressOnlyListenerDoesNotDisableSingleUnicastFastPath() throws Exception {
        LanChatPathRegistry registry = new LanChatPathRegistry();
        DatagramSocket unicast = socket(), broadcast = socket();
        try {
            registry.registerListener("one-logical-path", LanChatListenerKey.Role.UNICAST, unicast, 1L);
            registry.registerListener("one-logical-path", LanChatListenerKey.Role.BROADCAST_INGRESS, broadcast, 2L);
            assertEquals(2, registry.listenerCount());
            assertEquals(1, registry.unicastListenerCount());
        } finally { unicast.close(); broadcast.close(); }
    }


    @Test public void preferredPathBreaksOnlyAnEqualVerificationRecencyTie() throws Exception {
        LanChatPathRegistry registry = new LanChatPathRegistry();
        DatagramSocket sta = socket(), ap = socket();
        try {
            String s = "sta|wlan0|192.168.1.20/24", a = "ap|ap0|192.168.43.1/24";
            registry.registerListener(s, sta, 31L);
            registry.registerListener(a, ap, 32L);
            registry.recordVerifiedPeer("peer", s, endpoint("192.168.1.31"), NOW + 20L, NOW + 1000L);
            registry.recordVerifiedPeer("peer", a, endpoint("192.168.43.2"), NOW + 20L, NOW + 1000L);
            LanChatPathRegistry.RouteBinding selected =
                    LanAdaptiveRouteSelector.selectPrimaryBinding(registry, "peer", s, NOW + 30L);
            assertNotNull(selected);
            assertEquals(s, selected.route.pathFingerprint);
        } finally { sta.close(); ap.close(); }
    }

}
