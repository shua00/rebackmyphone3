package com.example.devicefinder;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

@RunWith(RobolectricTestRunner.class)
public class LanP2pProtocolDatagramLimitTest {
    @Test public void oversizedValidMessageHasDedicatedExceptionType() throws Exception {
        JSONObject packet = LanP2pProtocol.create(
                "chat.message", "sender", "android", "android-main");
        packet.put("target_peer_id", "receiver");
        packet.put("message_id", "message-1");
        packet.put("created_at_ms", 1L);
        packet.put("body", repeat('x', LanP2pProtocol.MAX_DATAGRAM_BYTES * 2));
        try {
            LanP2pProtocol.encode(packet, "test-secret");
            fail("Expected datagram-too-large exception");
        } catch (LanP2pProtocol.DatagramTooLargeException expected) {
            assertTrue(expected.getMessage().contains("exceeds size limit"));
        }
    }

    @Test public void invalidPacketDoesNotUseDatagramTooLargeException() throws Exception {
        JSONObject packet = new JSONObject();
        packet.put("type", "not-a-supported-type");
        try {
            LanP2pProtocol.encode(packet, "test-secret");
            fail("Expected schema validation failure");
        } catch (LanP2pProtocol.DatagramTooLargeException wrongFailure) {
            fail("Schema failure must not be classified as oversize");
        } catch (IllegalArgumentException expected) {
            assertTrue(!(expected instanceof LanP2pProtocol.DatagramTooLargeException));
        }
    }

    private static String repeat(char value, int count) {
        StringBuilder out = new StringBuilder(count);
        for (int i = 0; i < count; i++) out.append(value);
        return out.toString();
    }
}
