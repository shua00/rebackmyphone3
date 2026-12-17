package com.example.devicefinder;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = {30, 34})
public class LanP2pJsonStrictnessAuditTest {
    private static final String SECRET = "u13-json-audit-secret";

    private static JSONObject signedFields() throws Exception {
        JSONObject fields = new JSONObject();
        fields.put("type", "chat.message");
        fields.put("sender_peer_id", "android-u13");
        fields.put("sender_peer_type", "android");
        fields.put("service_id", "devicefinder");
        fields.put("target_peer_id", "desktop-u13");
        fields.put("message_id", "u13-message");
        fields.put("created_at_ms", 123456L);
        fields.put("body", "strict parser comparison");
        return fields;
    }

    @Test public void validSignedPacketIsAccepted() throws Exception {
        byte[] encoded = LanP2pProtocol.encode(signedFields(), SECRET);
        JSONObject decoded = LanP2pProtocol.decode(encoded, SECRET);
        assertEquals("u13-message", decoded.getString("message_id"));
    }

    @Test public void authenticatedPacketWithTrailingGarbageIsAcceptedByAndroid() throws Exception {
        byte[] valid = LanP2pProtocol.encode(signedFields(), SECRET);
        byte[] suffix = " trailing-garbage".getBytes(StandardCharsets.UTF_8);
        byte[] mutated = Arrays.copyOf(valid, valid.length + suffix.length);
        System.arraycopy(suffix, 0, mutated, valid.length, suffix.length);

        JSONObject decoded = LanP2pProtocol.decode(mutated, SECRET);
        assertEquals("u13-message", decoded.getString("message_id"));
    }

    @Test public void authenticatedPacketUsingSingleQuotedJsonIsAcceptedByAndroid() throws Exception {
        String valid = new String(LanP2pProtocol.encode(signedFields(), SECRET),
                StandardCharsets.UTF_8);
        String lenient = valid.replace('"', '\'');
        JSONObject decoded = LanP2pProtocol.decode(
                lenient.getBytes(StandardCharsets.UTF_8), SECRET);
        assertEquals("u13-message", decoded.getString("message_id"));
    }
}
