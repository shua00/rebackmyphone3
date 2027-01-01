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
                    "192.168.1.55", 8888, 1_000L, 3_000L, "wifi-path-a", 7L,
                    "service-instance-1", 100L, 0L, "test-boot"));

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
            assertFalse(store.hasFreshVerifiedPeerRoute("peer-1", "192.168.1.56",
                    8888, 2_000L, "wifi-path-a", 7L, "service-instance-1"));
            assertFalse(store.hasFreshVerifiedPeerRoute("peer-1", "192.168.1.55",
                    8889, 2_000L, "wifi-path-a", 7L, "service-instance-1"));

            assertTrue(store.upsertPeer("peer-2", "android", "android-main", "scope-a",
                    "192.168.1.56", 8888, 1_000L, 3_000L, "wifi-path-a", 7L,
                    "service-instance-1", 100L, 0L, "test-boot"));
            assertTrue(store.markPeerRouteRegistryAdmitted("peer-2", "192.168.1.56",
                    8888, 2_000L, "wifi-path-a", 7L, "service-instance-1"));
            assertTrue(store.observePeer("peer-2", "android", "android-main", "scope-b",
                    "192.168.1.56", 8888, 2_000L, 4_000L, 101L, "test-boot"));
            assertFalse(store.hasFreshVerifiedPeerRoute("peer-2", "192.168.1.56",
                    8888, 2_500L, "wifi-path-a", 7L, "service-instance-1"));
        } finally {
            store.closeStore();
        }
    }

    @Test public void sameRouteHelloAfterChallengeDoesNotBlockNewerAuthenticatedAck() {
        Context context = RuntimeEnvironment.getApplication();
        LanChatStore store = new LanChatStore(context);
        try {
            store.getWritableDatabase();
            assertTrue(store.observePeer("peer-same-route", "android", "android-main", "scope-a",
                    "192.168.1.70", 8888, 1_100L, 121_100L, 101L, "test-boot"));

            // The ACK is newer than the HELLO observation, but the HELLO arrived
            // after the challenge baseline. Same endpoint evidence must not poison
            // the valid nonce-bound ACK for that unchanged route.
            assertTrue(store.upsertPeer("peer-same-route", "android", "android-main", "scope-a",
                    "192.168.1.70", 8888, 1_200L, 121_200L, "wifi-path-a", 7L,
                    "service-instance-1", 102L, 100L, "test-boot"));
            assertTrue(store.markPeerRouteRegistryAdmitted("peer-same-route", "192.168.1.70",
                    8888, 1_300L, "wifi-path-a", 7L, "service-instance-1"));
            assertTrue(store.hasFreshVerifiedPeerRoute("peer-same-route", "192.168.1.70",
                    8888, 1_300L, "wifi-path-a", 7L, "service-instance-1"));
        } finally {
            store.closeStore();
        }
    }

    @Test public void newerObservationOnDifferentEndpointStillRejectsOldChallengeAck() {
        Context context = RuntimeEnvironment.getApplication();
        LanChatStore store = new LanChatStore(context);
        try {
            store.getWritableDatabase();
            assertTrue(store.observePeer("peer-moved", "android", "android-main", "scope-a",
                    "192.168.1.71", 8888, 1_100L, 121_100L, 101L, "test-boot"));

            // A challenge sent for the previous endpoint must not verify a route
            // after discovery has moved this stable peer identity elsewhere.
            assertFalse(store.upsertPeer("peer-moved", "android", "android-main", "scope-a",
                    "192.168.1.70", 8888, 1_200L, 121_200L, "wifi-path-a", 7L,
                    "service-instance-1", 102L, 100L, "test-boot"));
            assertFalse(store.markPeerRouteRegistryAdmitted("peer-moved", "192.168.1.70",
                    8888, 1_300L, "wifi-path-a", 7L, "service-instance-1"));
            assertFalse(store.hasFreshVerifiedPeerRoute("peer-moved", "192.168.1.70",
                    8888, 1_300L, "wifi-path-a", 7L, "service-instance-1"));
            assertFalse(store.hasFreshVerifiedPeerRoute("peer-moved", "192.168.1.71",
                    8888, 1_300L, "wifi-path-a", 7L, "service-instance-1"));
        } finally {
            store.closeStore();
        }
    }

}
