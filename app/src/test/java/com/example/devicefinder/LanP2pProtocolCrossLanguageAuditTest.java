package com.example.devicefinder;

import static org.junit.Assert.*;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = {21, 25, 30, 34})
public class LanP2pProtocolCrossLanguageAuditTest {
    private static final String SECRET = "u30-fixed-secret";
    private static final String[] TYPES = {
            "peer.hello", "peer.ack", "chat.message", "chat.ack",
            "chat.fragment", "chat.fragment.ack"
    };
    private static final String[] INVALID = {
            "invalid-peer-hello-challenge", "invalid-peer-ack-nonce",
            "invalid-chat-ack-status", "invalid-chat-fragment-bounds",
            "invalid-fragment-ack-status", "invalid-created-at-float",
            "tampered-extension"
    };

    @Test public void pythonSignedAllSixPacketTypesDecodeAndMatchAndroidCanonicalBytes()
            throws Exception {
        String inputDir = System.getenv("U30_FIXTURE_DIR");
        String outputDir = System.getenv("U30_ANDROID_OUTPUT_DIR");
        assertNotNull(inputDir);
        assertNotNull(outputDir);
        File output = new File(outputDir);
        assertTrue(output.isDirectory() || output.mkdirs());

        Map<String, JSONObject> packets = androidPackets();
        for (String type : TYPES) {
            String name = type.replace('.', '-');
            byte[] pythonRaw = Files.readAllBytes(Paths.get(inputDir, name + ".json"));
            JSONObject decoded = LanP2pProtocol.decode(pythonRaw, SECRET);
            assertEquals(type, decoded.getString("type"));
            assertEquals("v", decoded.getJSONObject("x_audit").getString("k"));
            byte[] androidRaw = LanP2pProtocol.encode(packets.get(type), SECRET);
            assertArrayEquals(type + " canonical wire bytes", pythonRaw, androidRaw);
            Files.write(Paths.get(outputDir, name + ".json"), androidRaw);
        }
    }

    @Test public void pythonSignedInvalidSchemaAndTamperedExtensionAreRejected()
            throws Exception {
        String inputDir = System.getenv("U30_FIXTURE_DIR");
        assertNotNull(inputDir);
        for (String name : INVALID) {
            try {
                LanP2pProtocol.decode(
                        Files.readAllBytes(Paths.get(inputDir, name + ".json")), SECRET);
                fail(name + " must be rejected by Android");
            } catch (Exception expected) {
                // Invalid schema fixtures are signed correctly and fail before HMAC;
                // the tampered extension fixture must fail authentication.
                if ("tampered-extension".equals(name)) {
                    assertTrue(expected.getMessage() != null
                            && expected.getMessage().toLowerCase().contains("authentication"));
                }
            }
        }
    }

    private static Map<String, JSONObject> androidPackets() throws Exception {
        Map<String, JSONObject> packets = new LinkedHashMap<>();
        JSONObject hello = common("peer.hello");
        hello.put("nonce", "u30-nonce");
        hello.put("challenge_only", true);
        hello.put("listen_port", 8888);
        hello.put("capabilities", new JSONArray().put("chat.v2").put("fragment.v1"));
        packets.put("peer.hello", hello);

        JSONObject ack = common("peer.ack");
        ack.put("reply_nonce", "u30-nonce");
        ack.put("listen_port", 8888);
        packets.put("peer.ack", ack);

        JSONObject message = common("chat.message");
        message.put("message_id", "u30-message");
        message.put("body", "plain text");
        message.put("created_at_ms", 123456L);
        packets.put("chat.message", message);

        JSONObject stored = common("chat.ack");
        stored.put("message_id", "u30-message");
        stored.put("status", "stored");
        packets.put("chat.ack", stored);

        JSONObject fragment = common("chat.fragment");
        fragment.put("message_id", "u30-message");
        fragment.put("fragment_data", "YQ==");
        fragment.put("sha256", "ca978112ca1bbdcafac231b39a23dc4da786eff8147c4e72b9807785afee48bb");
        fragment.put("fragment_index", 0);
        fragment.put("fragment_count", 1);
        fragment.put("total_bytes", 1);
        fragment.put("created_at_ms", 123456L);
        packets.put("chat.fragment", fragment);

        JSONObject fragmentAck = common("chat.fragment.ack");
        fragmentAck.put("message_id", "u30-message");
        fragmentAck.put("fragment_index", 0);
        fragmentAck.put("status", "received");
        packets.put("chat.fragment.ack", fragmentAck);
        return packets;
    }

    private static JSONObject common(String type) throws Exception {
        JSONObject fields = new JSONObject();
        fields.put("type", type);
        fields.put("sender_peer_id", "android-a");
        fields.put("sender_peer_type", "android");
        fields.put("service_id", "devicefinder");
        fields.put("target_peer_id", "pc-b");
        fields.put("network_scope", "lan");
        fields.put("display_name", "Node A");
        JSONObject extension = new JSONObject();
        extension.put("arr", new JSONArray().put("x").put(true));
        extension.put("k", "v");
        extension.put("n", 1);
        fields.put("x_audit", extension);
        return fields;
    }
}
