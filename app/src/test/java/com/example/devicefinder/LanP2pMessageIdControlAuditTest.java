package com.example.devicefinder;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = {30, 34})
public class LanP2pMessageIdControlAuditTest {
    private static final String SECRET = "u18-message-id-control-secret";

    private static JSONObject messageFields(String messageId) throws Exception {
        JSONObject fields = new JSONObject();
        fields.put("type", "chat.message");
        fields.put("sender_peer_id", "android-u18");
        fields.put("sender_peer_type", "android");
        fields.put("service_id", "devicefinder");
        fields.put("target_peer_id", "desktop-u18");
        fields.put("message_id", messageId);
        fields.put("created_at_ms", 123456L);
        fields.put("body", "message id control audit");
        return fields;
    }

    @Test public void chatMessageAcceptsC0AndC1ControlsInMessageId() throws Exception {
        String messageId = "u18-" + '\u0001' + '\u001f' + '\u007f' + '\u0085' + "-end";
        byte[] encoded = LanP2pProtocol.encode(messageFields(messageId), SECRET);
        JSONObject decoded = LanP2pProtocol.decode(encoded, SECRET);
        assertEquals(messageId, decoded.getString("message_id"));
    }

    @Test public void peerIdentityStillRejectsTheSameControlCharacters() {
        assertFalse(LanP2pProtocol.isValidPeerId("peer-" + '\u0001'));
        assertFalse(LanP2pProtocol.isValidPeerId("peer-" + '\u0085'));
    }
}
