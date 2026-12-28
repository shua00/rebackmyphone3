package com.example.devicefinder;

import static org.junit.Assert.*;

import android.content.Context;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LanPeerRouteAdmissionPolicyTest {
    private static final long NOW = 1_000_000L;
    private static final String SERVICE_EPOCH = "service-epoch-current";

    private static DatagramSocket socket() throws Exception {
        return new DatagramSocket(0, InetAddress.getByName("127.0.0.1"));
    }

    private static InetSocketAddress endpoint(String ip, int port) throws Exception {
        return new InetSocketAddress(InetAddress.getByName(ip), port);
    }

    @Test
    public void supersededPeerWideRowDoesNotInvalidateCurrentPeerPathRoute() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        String database = "lan_p2p_delivery.db";
        context.deleteDatabase(database);
        LanChatStore store = new LanChatStore(context);
        LanChatPathRegistry registry = new LanChatPathRegistry();
        DatagramSocket sta = socket();
        DatagramSocket ap = socket();
        String staPath = "sta|wlan0|192.168.1.20/24";
        String apPath = "ap|ap0|192.168.43.1/24";
        InetSocketAddress staEndpoint = endpoint("192.168.1.31", 8888);
        InetSocketAddress apEndpoint = endpoint("192.168.43.32", 8888);
        try {
            registry.registerListener(staPath, sta, 41L);
            registry.registerListener(apPath, ap, 42L);

            assertTrue(store.upsertPeer("peer", "android", "android-main", "sta",
                    staEndpoint.getAddress().getHostAddress(), staEndpoint.getPort(),
                    NOW, NOW + 120_000L, staPath, 41L, SERVICE_EPOCH,
                    100L, 0L, SERVICE_EPOCH));
            registry.recordVerifiedPeer("peer", staPath, staEndpoint,
                    NOW, NOW + 120_000L, sta, 41L);
            LanChatPathRegistry.RouteBinding staBinding =
                    registry.findCurrentPeerRouteBinding("peer", staPath, sta, 41L,
                            staEndpoint, NOW + 1L);
            assertNotNull(staBinding);
            assertTrue(registry.isCurrentBinding(staBinding));

            // A concurrent peer.hello through AP replaces the single peer-wide SQLite row.
            assertTrue(store.upsertPeer("peer", "android", "android-main", "ap",
                    apEndpoint.getAddress().getHostAddress(), apEndpoint.getPort(),
                    NOW + 1L, NOW + 120_001L, apPath, 42L, SERVICE_EPOCH,
                    200L, 100L, SERVICE_EPOCH));
            registry.recordVerifiedPeer("peer", apPath, apEndpoint,
                    NOW + 1L, NOW + 120_001L, ap, 42L);

            // The STA marker CAS loses to the AP row, but the authenticated STA route is current.
            assertFalse(store.markPeerRouteRegistryAdmitted("peer",
                    staEndpoint.getAddress().getHostAddress(), staEndpoint.getPort(),
                    NOW + 2L, staPath, 41L, SERVICE_EPOCH));
            assertTrue(registry.isCurrentBinding(staBinding));
            assertTrue(LanPeerRouteAdmissionPolicy.shouldReleaseChallengeWaiter(
                    true, registry.isCurrentBinding(staBinding)));
            assertFalse(LanPeerRouteAdmissionPolicy.shouldPromoteCompatibilityCache(false));

            assertTrue(store.markPeerRouteRegistryAdmitted("peer",
                    apEndpoint.getAddress().getHostAddress(), apEndpoint.getPort(),
                    NOW + 2L, apPath, 42L, SERVICE_EPOCH));
            assertTrue(LanPeerRouteAdmissionPolicy.shouldPromoteCompatibilityCache(true));
        } finally {
            sta.close();
            ap.close();
            store.closeStore();
            context.deleteDatabase(database);
        }
    }

    @Test
    public void retiredPathOrStaleIngressCannotReleaseChallengeWaiter() throws Exception {
        LanChatPathRegistry registry = new LanChatPathRegistry();
        DatagramSocket listener = socket();
        String path = "sta|wlan0|192.168.1.20/24";
        InetSocketAddress peer = endpoint("192.168.1.31", 8888);
        try {
            registry.registerListener(path, listener, 51L);
            registry.recordVerifiedPeer("peer", path, peer,
                    NOW, NOW + 120_000L, listener, 51L);
            LanChatPathRegistry.RouteBinding binding =
                    registry.findCurrentPeerRouteBinding("peer", path, listener, 51L,
                            peer, NOW + 1L);
            assertNotNull(binding);
            assertTrue(registry.isCurrentBinding(binding));

            assertFalse(LanPeerRouteAdmissionPolicy.shouldReleaseChallengeWaiter(false, true));
            assertTrue(registry.removeListener(path, listener, 51L));
            assertFalse(registry.isCurrentBinding(binding));
            assertFalse(LanPeerRouteAdmissionPolicy.shouldReleaseChallengeWaiter(
                    true, registry.isCurrentBinding(binding)));
            assertFalse(LanPeerRouteAdmissionPolicy.shouldPromoteCompatibilityCache(false));
        } finally {
            listener.close();
        }
    }
}
