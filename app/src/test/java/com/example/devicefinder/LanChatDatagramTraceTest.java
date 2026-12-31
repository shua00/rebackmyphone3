package com.example.devicefinder;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.net.DatagramPacket;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

public class LanChatDatagramTraceTest {
    @Test
    public void hashesOnlyTheExactDatagramRangeAndDoesNotLogPayload() throws Exception {
        String secretPayload = "private-fragment-data";
        byte[] datagram = ("{"
                + "\"type\":\"chat.fragment\","
                + "\"message_id\":\"trace-message-1\","
                + "\"fragment_index\":7,"
                + "\"target_peer_id\":\"peer-7\","
                + "\"fragment_data\":\"" + secretPayload + "\"}")
                .getBytes(StandardCharsets.UTF_8);
        byte[] framed = new byte[datagram.length + 4];
        framed[0] = 0x55;
        framed[1] = 0x66;
        System.arraycopy(datagram, 0, framed, 2, datagram.length);
        framed[framed.length - 2] = 0x33;
        framed[framed.length - 1] = 0x44;
        DatagramPacket packet = new DatagramPacket(framed, 2, datagram.length,
                InetAddress.getByName("127.0.0.1"), 8888);

        String event = LanChatDatagramTrace.format(packet, "CHAT_FRAGMENT_UNICAST",
                "trace-message-1", "peer-7", 7);
        assertNotNull(event);
        assertTrue(event.contains("message_id=trace-message-1"));
        assertTrue(event.contains("fragment_index=7"));
        assertTrue(event.contains("target_peer_id=peer-7"));
        assertTrue(event.contains("bytes=" + datagram.length));
        assertTrue(event.contains("datagram_sha256=" + sha256(datagram)));
        assertFalse(event.contains(secretPayload));
    }

    @Test
    public void ignoresNonFragmentDatagrams() throws Exception {
        byte[] datagram = "{\"type\":\"chat.fragment.ack\"}"
                .getBytes(StandardCharsets.UTF_8);
        DatagramPacket packet = new DatagramPacket(datagram, datagram.length,
                InetAddress.getByName("127.0.0.1"), 8888);
        assertNull(LanChatDatagramTrace.format(packet, "CHAT_FRAGMENT_ACK_V2",
                "trace-message-1", "peer-7", 7));
    }

    private static String sha256(byte[] bytes) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes);
        StringBuilder out = new StringBuilder(64);
        for (byte value : digest) out.append(String.format("%02x", value & 0xff));
        return out.toString();
    }
}
