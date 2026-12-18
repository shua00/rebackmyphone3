package com.example.devicefinder;

import static org.junit.Assert.*;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.Map;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = {30, 34})
public class LanP2pProtocolDuplicateKeyAuditTest {
    private static final String SECRET = "u29-fixed-secret";
    private static final String[] ACCEPTED = {
            "duplicate-type", "escaped-duplicate-type", "duplicate-body", "duplicate-auth"
    };
    private static final String[] REJECTED = {"tampered-body", "tampered-auth"};

    @Test public void pythonSignedDuplicateKeyFixturesMatchAndroidLastWinsSemantics()
            throws Exception {
        String directory = System.getenv("U29_FIXTURE_DIR");
        assertNotNull("workflow must provide Python fixture directory", directory);
        Path root = Paths.get(directory);
        for (String name : ACCEPTED) {
            JSONObject packet = LanP2pProtocol.decode(
                    Files.readAllBytes(root.resolve(name + ".json")), SECRET);
            assertEquals(name, "chat.message", packet.getString("type"));
            assertEquals(name, "payload", packet.getString("body"));
        }
        for (String name : REJECTED) {
            try {
                LanP2pProtocol.decode(Files.readAllBytes(root.resolve(name + ".json")), SECRET);
                fail(name + " must fail HMAC after the effective last value is changed");
            } catch (Exception expected) {
                assertTrue(name + " must fail specifically at HMAC verification",
                        expected.getMessage() != null
                                && expected.getMessage().toLowerCase().contains("authentication"));
            }
        }
    }

    @Test public void androidSignedDuplicateKeyFixturesRoundTripAndAreExportedForPython()
            throws Exception {
        String directory = System.getenv("U29_ANDROID_OUTPUT_DIR");
        assertNotNull("workflow must provide Android output directory", directory);
        File output = new File(directory);
        assertTrue(output.isDirectory() || output.mkdirs());

        Map<String, String> fixtures = androidFixtures();
        for (Map.Entry<String, String> fixture : fixtures.entrySet()) {
            byte[] raw = fixture.getValue().getBytes(StandardCharsets.UTF_8);
            Files.write(Paths.get(directory, fixture.getKey() + ".json"), raw);
            if (isAccepted(fixture.getKey())) {
                JSONObject packet = LanP2pProtocol.decode(raw, SECRET);
                assertEquals(fixture.getKey(), "chat.message", packet.getString("type"));
                assertEquals(fixture.getKey(), "payload", packet.getString("body"));
            } else {
                try {
                    LanP2pProtocol.decode(raw, SECRET);
                    fail(fixture.getKey() + " must fail HMAC");
                } catch (Exception expected) {
                    assertTrue(fixture.getKey() + " must fail specifically at HMAC verification",
                            expected.getMessage() != null
                                    && expected.getMessage().toLowerCase().contains("authentication"));
                }
            }
        }
    }

    private static JSONObject basePacket() throws Exception {
        JSONObject fields = new JSONObject();
        fields.put("type", "chat.message");
        fields.put("sender_peer_id", "android-a");
        fields.put("sender_peer_type", "android");
        fields.put("service_id", "devicefinder");
        fields.put("target_peer_id", "pc-b");
        fields.put("message_id", "u29-message");
        fields.put("created_at_ms", 123456L);
        fields.put("body", "payload");
        return fields;
    }

    private static Map<String, String> androidFixtures() throws Exception {
        String base = new String(LanP2pProtocol.encode(basePacket(), SECRET), StandardCharsets.UTF_8);
        Map<String, String> result = new LinkedHashMap<>();
        result.put("duplicate-type", replaceOnce(base, "\"type\":\"chat.message\"",
                "\"type\":\"peer.hello\",\"type\":\"chat.message\""));
        String slash = Character.toString((char) 92);
        result.put("escaped-duplicate-type", replaceOnce(base, "\"type\":\"chat.message\"",
                "\"type\":\"peer.hello\",\"t" + slash + "u0079pe\":\"chat.message\""));
        result.put("duplicate-body", replaceOnce(base, "\"body\":\"payload\"",
                "\"body\":\"attacker\",\"body\":\"payload\""));
        String authKey = "\"auth\":\"";
        int authStart = base.indexOf(authKey);
        if (authStart < 0) throw new AssertionError("encoded auth field missing");
        int valueStart = authStart + authKey.length();
        int valueEnd = base.indexOf('"', valueStart);
        String auth = base.substring(valueStart, valueEnd);
        String zeroAuth = repeat('0', 64);
        result.put("duplicate-auth", replaceOnce(base, authKey + auth + "\"",
                authKey + zeroAuth + "\"," + authKey + auth + "\""));
        result.put("tampered-body", replaceOnce(base, "\"body\":\"payload\"",
                "\"body\":\"payload\",\"body\":\"tampered\""));
        result.put("tampered-auth", replaceOnce(base, authKey + auth + "\"",
                authKey + auth + "\"," + authKey + zeroAuth + "\""));
        return result;
    }

    private static boolean isAccepted(String name) {
        for (String accepted : ACCEPTED) if (accepted.equals(name)) return true;
        return false;
    }

    private static String replaceOnce(String source, String before, String after) {
        int index = source.indexOf(before);
        if (index < 0) throw new AssertionError("Expected canonical JSON field missing: " + before);
        return source.substring(0, index) + after + source.substring(index + before.length());
    }

    private static String repeat(char value, int count) {
        StringBuilder result = new StringBuilder(count);
        for (int i = 0; i < count; i++) result.append(value);
        return result.toString();
    }
}
