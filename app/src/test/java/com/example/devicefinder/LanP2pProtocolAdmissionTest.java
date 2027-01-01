package com.example.devicefinder;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LanP2pProtocolAdmissionTest {
    @Test
    public void worstCaseFragmentEnvelopeFitsUdpLimitWithoutPacketAuthentication() {
        int encodedBytes = LanP2pProtocol.validateWorstCaseChatFragmentEnvelope(
                "device-peer-123", "550e8400-e29b-41d4-a716-446655440000");
        assertTrue(encodedBytes > 0);
        assertTrue(encodedBytes <= LanP2pProtocol.MAX_DATAGRAM_BYTES);
    }

    @Test
    public void maximumSenderIdentityAndTargetIdentityAreBudgeted() throws Exception {
        String identity = LanP2pProtocol.maxPeerIdBudgetProbe();
        int encodedBytes = LanP2pProtocol.validateWorstCaseChatFragmentEnvelope(
                identity, "message-id");
        assertEquals(1197, encodedBytes);

        // Verify the preflight count against the actual authenticated canonical wire packet.
        JSONObject packet = LanP2pProtocol.create("chat.fragment", identity, "android", "android-main");
        packet.put("target_peer_id", identity);
        packet.put("message_id", "message-id");
        packet.put("fragment_data", repeat('A', 400));
        packet.put("sha256", repeat('a', 64));
        packet.put("fragment_index", 873);
        packet.put("fragment_count", 874);
        packet.put("total_bytes", LanP2pFragments.MAX_MESSAGE_BYTES);
        packet.put("created_at_ms", Long.MAX_VALUE);
        byte[] actual = LanP2pProtocol.encode(packet, "protocol-admission-test-secret");
        assertEquals("preflight must match the actual worst-case authenticated envelope",
                encodedBytes, actual.length);
        assertTrue(actual.length <= LanP2pProtocol.MAX_DATAGRAM_BYTES);
        assertThrows(IllegalArgumentException.class, () ->
                LanP2pProtocol.validateWorstCaseChatFragmentEnvelope(
                        repeat('"', 96), "message-id"));
    }

    @Test
    public void maximumRawAsciiPeerIdentityRemainsValid() {
        String identity = repeat('p', LanP2pProtocol.MAX_PEER_ID_BYTES);
        assertTrue(LanP2pProtocol.isValidPeerId(identity));
        assertTrue(LanP2pProtocol.validateWorstCaseChatFragmentEnvelope(
                identity, "message-id") <= LanP2pProtocol.MAX_DATAGRAM_BYTES);
    }

    @Test
    public void messageIdsRejectC0AndC1ControlCharactersAcrossAllMessagePacketTypes() throws Exception {
        String[] packetTypes = {
                "chat.message", "chat.ack", "chat.fragment", "chat.fragment.ack"
        };
        String[] invalidIds = {
                "bad" + ((char) 0) + "id",
                "bad" + '\t' + "id",
                "bad" + ((char) 0x1b) + "id",
                "bad" + ((char) 0x7f) + "id",
                "bad" + ((char) 0x85) + "id"
        };
        for (String type : packetTypes) {
            for (String messageId : invalidIds) {
                JSONObject packet = LanP2pProtocol.create(
                        type, "sender-peer", "android", "android-main");
                packet.put("target_peer_id", "target-peer");
                packet.put("message_id", messageId);
                if ("chat.message".equals(type)) {
                    packet.put("body", "body");
                } else if ("chat.ack".equals(type)) {
                    packet.put("status", "stored");
                } else if ("chat.fragment".equals(type)) {
                    packet.put("fragment_data", "AA");
                    packet.put("sha256", repeat('a', 64));
                    packet.put("fragment_index", 0);
                    packet.put("fragment_count", 1);
                    packet.put("total_bytes", 1);
                } else {
                    packet.put("fragment_index", 0);
                    packet.put("status", "received");
                }
                assertThrows(type + " must reject control characters in message_id",
                        IllegalArgumentException.class,
                        () -> LanP2pProtocol.encode(packet, "r6-message-id-test-secret"));
            }
        }
        assertTrue(LanP2pProtocol.validateWorstCaseChatFragmentEnvelope(
                "sender-peer", "message-id-你好") > 0);
        assertThrows(IllegalArgumentException.class, () ->
                LanP2pProtocol.validateWorstCaseChatFragmentEnvelope(
                        "sender-peer", "bad" + ((char) 0x1b) + "id"));
    }

    private static String repeat(char value, int count) {
        StringBuilder result = new StringBuilder(count);
        for (int i = 0; i < count; i++) result.append(value);
        return result.toString();
    }

    @Test
    public void oversizedMessageIdentifierCannotPassFragmentEnvelopeAdmission() {
        StringBuilder oversizedId = new StringBuilder();
        for (int i = 0; i < 2000; i++) oversizedId.append('m');
        assertThrows(IllegalArgumentException.class, () ->
                LanP2pProtocol.validateWorstCaseChatFragmentEnvelope(
                        "device-peer-123", oversizedId.toString()));
    }

    @Test
    public void invalidUnicodeMessageIdentifierCannotPassFragmentEnvelopeAdmission() {
        assertThrows(IllegalArgumentException.class, () ->
                LanP2pProtocol.validateWorstCaseChatFragmentEnvelope(
                        "device-peer-123", String.valueOf((char) 0xD800)));
    }

    @Test
    public void invalidSenderIdentityCannotPassFragmentEnvelopeAdmission() {
        assertThrows(IllegalArgumentException.class, () ->
                LanP2pProtocol.validateWorstCaseChatFragmentEnvelope(
                        "invalid\npeer", "message-id"));
    }
}
