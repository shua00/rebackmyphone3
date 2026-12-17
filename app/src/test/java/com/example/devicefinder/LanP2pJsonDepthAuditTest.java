package com.example.devicefinder;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = {30, 34})
public class LanP2pJsonDepthAuditTest {
    private static final String SECRET = "u14-depth-audit-secret";

    private static String nestedArray(int depth) {
        StringBuilder value = new StringBuilder(depth * 2 + 1);
        for (int i = 0; i < depth; i++) value.append('[');
        value.append('0');
        for (int i = 0; i < depth; i++) value.append(']');
        return value.toString();
    }

    private static byte[] signedNestedPacket(int depth) throws Exception {
        String nested = nestedArray(depth);
        // Sorted-key canonical representation excluding auth.
        String canonical = "{\"nonce\":\"n\",\"sender_peer_id\":\"a\","
                + "\"type\":\"peer.hello\",\"v\":2,\"x\":" + nested + "}";
        byte[] key = MessageDigest.getInstance("SHA-256").digest(
                ("lan-p2p-v2" + ((char) 0) + SECRET).getBytes(StandardCharsets.UTF_8));
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key, "HmacSHA256"));
        byte[] digest = mac.doFinal(canonical.getBytes(StandardCharsets.UTF_8));
        StringBuilder auth = new StringBuilder(64);
        for (byte b : digest) auth.append(String.format(java.util.Locale.US, "%02x", b & 0xff));
        String raw = "{\"v\":2,\"type\":\"peer.hello\",\"sender_peer_id\":\"a\","
                + "\"nonce\":\"n\",\"x\":" + nested + ",\"auth\":\"" + auth + "\"}";
        return raw.getBytes(StandardCharsets.UTF_8);
    }

    private static String nestedObject(int depth) {
        StringBuilder value = new StringBuilder(depth * 6 + 1);
        for (int i = 0; i < depth; i++) value.append("{\"a\":");
        value.append('0');
        for (int i = 0; i < depth; i++) value.append('}');
        return value.toString();
    }

    private static byte[] signedNestedObjectPacket(int depth) throws Exception {
        String nested = nestedObject(depth);
        String canonical = "{\"nonce\":\"n\",\"sender_peer_id\":\"a\","
                + "\"type\":\"peer.hello\",\"v\":2,\"x\":" + nested + "}";
        byte[] key = MessageDigest.getInstance("SHA-256").digest(
                ("lan-p2p-v2" + ((char) 0) + SECRET).getBytes(StandardCharsets.UTF_8));
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key, "HmacSHA256"));
        byte[] digest = mac.doFinal(canonical.getBytes(StandardCharsets.UTF_8));
        StringBuilder auth = new StringBuilder(64);
        for (byte b : digest) auth.append(String.format(java.util.Locale.US, "%02x", b & 0xff));
        String raw = "{\"v\":2,\"type\":\"peer.hello\",\"sender_peer_id\":\"a\","
                + "\"nonce\":\"n\",\"x\":" + nested + ",\"auth\":\"" + auth + "\"}";
        return raw.getBytes(StandardCharsets.UTF_8);
    }


    @Test public void maximumDepthSignedObjectWithinDatagramLimitDoesNotOverflow()
            throws Exception {
        byte[] packet = signedNestedObjectPacket(175);
        assertTrue(packet.length <= LanP2pProtocol.MAX_DATAGRAM_BYTES);
        JSONObject decoded = LanP2pProtocol.decode(packet, SECRET);
        assertEquals("peer.hello", decoded.getString("type"));
    }

    @Test public void maximumDepthSignedPacketWithinDatagramLimitDoesNotOverflow()
            throws Exception {
        byte[] packet = signedNestedPacket(530);
        assertTrue("test input must remain inside the production datagram limit",
                packet.length <= LanP2pProtocol.MAX_DATAGRAM_BYTES);
        JSONObject decoded = LanP2pProtocol.decode(packet, SECRET);
        assertEquals("peer.hello", decoded.getString("type"));
        assertEquals("a", decoded.getString("sender_peer_id"));
    }
}
