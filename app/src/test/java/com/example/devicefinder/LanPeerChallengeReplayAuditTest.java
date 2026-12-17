package com.example.devicefinder;

import android.content.Context;
import android.database.Cursor;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.net.InetAddress;
import java.net.InetSocketAddress;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LanPeerChallengeReplayAuditTest {
    private static final String DB_NAME = "lan_peer_challenge_replay_audit.db";
    private static final String RECEIVER = "local-u15";
    private static final String PATH = "audit-path-u15";
    private static final long GENERATION = 7L;
    private static final String INSTANCE = "audit-instance-u15";
    private Context context;
    private LanChatStore store;

    @Before public void setUp() {
        context = RuntimeEnvironment.getApplication();
        context.deleteDatabase(DB_NAME);
        store = new LanChatStore(context);
    }

    @After public void tearDown() {
        if (store != null) {
            store.closeStore();
            store = null;
        }
        context.deleteDatabase(DB_NAME);
    }

    private LanPeerChallengeAckPolicy.Rejection broadcastAck(
            String peerId, String address) throws Exception {
        return LanPeerChallengeAckPolicy.evaluate(
                true, true, true, true, true,
                peerId, RECEIVER, 8888, null, null, InetAddress.getByName(address));
    }

    private boolean persist(String peerId, String address, long now) {
        return store.upsertPeer(peerId, "android", "devicefinder", "lan",
                address, 8888, now, now + 120_000L,
                PATH, GENERATION, INSTANCE);
    }

    private String[] storedEndpoint(String peerId) {
        Cursor cursor = store.getReadableDatabase().rawQuery(
                "SELECT endpoint_ip,endpoint_port FROM lan_peers WHERE peer_id=?",
                new String[]{peerId});
        try {
            if (!cursor.moveToFirst()) return null;
            return new String[]{cursor.getString(0), String.valueOf(cursor.getInt(1))};
        } finally {
            cursor.close();
        }
    }

    @Test public void sameLiveBroadcastChallengeCanBeReusedBySamePeerFromAnotherEndpoint()
            throws Exception {
        String peerId = "peer-u15-same";
        String firstAddress = "192.168.50.10";
        String secondAddress = "192.168.50.11";

        assertEquals(LanPeerChallengeAckPolicy.Rejection.ACCEPT,
                broadcastAck(peerId, firstAddress));
        assertTrue(persist(peerId, firstAddress, 10_000L));
        assertArrayEquals(new String[]{firstAddress, "8888"}, storedEndpoint(peerId));

        // The same broadcast nonce remains pending when expectedPeerId is null.
        // A second ACK with that same nonce but a new source endpoint is accepted too.
        assertEquals(LanPeerChallengeAckPolicy.Rejection.ACCEPT,
                broadcastAck(peerId, secondAddress));
        assertTrue(persist(peerId, secondAddress, 10_001L));
        assertArrayEquals(new String[]{secondAddress, "8888"}, storedEndpoint(peerId));
    }

    @Test public void oneBroadcastChallengeCanCollectDistinctPeers() throws Exception {
        assertEquals(LanPeerChallengeAckPolicy.Rejection.ACCEPT,
                broadcastAck("peer-u15-a", "192.168.50.20"));
        assertEquals(LanPeerChallengeAckPolicy.Rejection.ACCEPT,
                broadcastAck("peer-u15-b", "192.168.50.21"));
        assertTrue(persist("peer-u15-a", "192.168.50.20", 20_000L));
        assertTrue(persist("peer-u15-b", "192.168.50.21", 20_001L));
        assertArrayEquals(new String[]{"192.168.50.20", "8888"},
                storedEndpoint("peer-u15-a"));
        assertArrayEquals(new String[]{"192.168.50.21", "8888"},
                storedEndpoint("peer-u15-b"));
    }

    @Test public void directedChallengeRemainsBoundToExactPeerAndEndpoint() throws Exception {
        InetSocketAddress expected = new InetSocketAddress(
                InetAddress.getByName("192.168.50.30"), 8888);
        assertEquals(LanPeerChallengeAckPolicy.Rejection.ACCEPT,
                LanPeerChallengeAckPolicy.evaluate(true, true, true, true, true,
                        "peer-u15-directed", RECEIVER, 8888,
                        "peer-u15-directed", expected, expected.getAddress()));
        assertEquals(LanPeerChallengeAckPolicy.Rejection.DIRECTED_ENDPOINT_MISMATCH,
                LanPeerChallengeAckPolicy.evaluate(true, true, true, true, true,
                        "peer-u15-directed", RECEIVER, 8888,
                        "peer-u15-directed", expected,
                        InetAddress.getByName("192.168.50.31")));
    }
}
