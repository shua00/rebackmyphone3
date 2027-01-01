package com.example.devicefinder;

// TS 2026-12-27: U01 protocol vectors on real Android ART runtimes (API 30/API 35).
import android.content.Context;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

@RunWith(AndroidJUnit4.class)
public class U01ArtProtocolVectorTest {
    private static JSONObject fixture() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getContext();
        try (InputStream input = context.getAssets().open("lan_p2p_chat_vectors.json");
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            return new JSONObject(new String(output.toByteArray(), StandardCharsets.UTF_8));
        }
    }

    private static byte[] fromHex(String value) {
        if (value == null || (value.length() & 1) != 0) {
            throw new IllegalArgumentException("invalid hex");
        }
        byte[] result = new byte[value.length() / 2];
        for (int i = 0; i < result.length; i++) {
            int high = Character.digit(value.charAt(i * 2), 16);
            int low = Character.digit(value.charAt(i * 2 + 1), 16);
            if (high < 0 || low < 0) throw new IllegalArgumentException("invalid hex");
            result[i] = (byte) ((high << 4) | low);
        }
        return result;
    }

    @Test
    public void artEncoderAndDecoderMatchAllSharedPythonVectors() throws Exception {
        JSONObject root = fixture();
        String secret = root.getString("secret");
        JSONArray vectors = root.getJSONArray("vectors");
        assertEquals("all v2 packet types must be exercised", 6, vectors.length());
        for (int i = 0; i < vectors.length(); i++) {
            JSONObject vector = vectors.getJSONObject(i);
            String name = vector.getString("name");
            JSONObject fields = vector.getJSONObject("fields");
            byte[] expectedWire = fromHex(vector.getString("wire_hex"));

            // ART output must be byte-identical to the Python-produced golden wire.
            byte[] artWire = LanP2pProtocol.encode(fields, secret);
            assertArrayEquals(name + " ART encoder bytes", expectedWire, artWire);

            // ART must independently authenticate and parse the Python-produced bytes.
            JSONObject decoded = LanP2pProtocol.decode(expectedWire, secret);
            assertEquals(name, 2, decoded.getInt("v"));
            Iterator<String> keys = fields.keys();
            while (keys.hasNext()) {
                String key = keys.next();
                Object expected = fields.get(key);
                Object actual = decoded.get(key);
                if (expected instanceof JSONObject || expected instanceof JSONArray) {
                    assertEquals(name + "." + key, expected.toString(), actual.toString());
                } else {
                    assertEquals(name + "." + key, expected, actual);
                }
            }
        }
    }

    @Test
    public void artV2OnlyDecoderRejectsV1AndLegacyPlainText() throws Exception {
        JSONObject root = fixture();
        String secret = root.getString("secret");
        try {
            LanP2pProtocol.decode(fromHex(root.getString("version1_chat_message_wire_hex")), secret);
            fail("v1 authenticated packet must be rejected by v2-only decoder");
        } catch (IllegalArgumentException expected) {
            assertEquals("Unsupported protocol version", expected.getMessage());
        }
        try {
            LanP2pProtocol.decode("legacy plain chat text".getBytes(StandardCharsets.UTF_8), secret);
            fail("legacy plaintext must not enter v2 decoder");
        } catch (Exception expected) {
            // Expected: it is not a v2 authenticated JSON envelope.
        }
    }

    private static void assertDecodeRejected(String raw, String secret) throws Exception {
        try {
            LanP2pProtocol.decode(raw.getBytes(StandardCharsets.UTF_8), secret);
            fail("strict JSON preflight should reject: " + raw);
        } catch (IllegalArgumentException expected) {
            // Expected before packet authentication.
        }
    }

    @Test
    public void artDecoderRejectsDuplicateAndNonStandardJson() throws Exception {
        String secret = fixture().getString("secret");
        assertDecodeRejected("{\"v\":2,\"v\":2}", secret);
        assertDecodeRejected("{\"v\":2,\"\\u0076\":2}", secret);
        assertDecodeRejected("{'v':2}", secret);
        assertDecodeRejected("{\"v\":2} trailing", secret);
        assertDecodeRejected("{\"v\":NaN}", secret);

        // A rejected input must not leave parser state that affects the next valid packet.
        JSONObject root = fixture();
        JSONObject vector = root.getJSONArray("vectors").getJSONObject(0);
        assertEquals(2, LanP2pProtocol.decode(
                fromHex(vector.getString("wire_hex")), secret).getInt("v"));
    }

    @Test
    public void artDecoderEnforcesSixteenContainerLevels() throws Exception {
        JSONObject fields = LanP2pProtocol.create(
                "peer.hello", "depth-peer", "android", "android-main");
        fields.put("nonce", "depth-check");

        Object accepted = "leaf";
        for (int i = 0; i < 15; i++) accepted = new JSONArray().put(accepted);
        fields.put("nested", accepted);
        byte[] validAtLimit = LanP2pProtocol.encode(fields, fixture().getString("secret"));
        assertEquals(2, LanP2pProtocol.decode(validAtLimit,
                fixture().getString("secret")).getInt("v"));

        Object rejected = "leaf";
        for (int i = 0; i < 16; i++) rejected = new JSONArray().put(rejected);
        fields.put("nested", rejected);
        try {
            LanP2pProtocol.encode(fields, fixture().getString("secret"));
            fail("seventeen container levels must be rejected");
        } catch (IllegalArgumentException expected) {
            assertEquals("JSON nesting depth exceeds limit", expected.getMessage());
        }
    }

    @Test
    public void artDecoderRejectsMalformedUtf8BeforeJsonOrHmac() throws Exception {
        byte[] malformed = new byte[]{(byte) 0xC3, (byte) 0x28};
        try {
            LanP2pProtocol.decode(malformed, fixture().getString("secret"));
            fail("malformed UTF-8 must be rejected");
        } catch (IllegalArgumentException expected) {
            assertEquals("Invalid LAN P2P UTF-8", expected.getMessage());
        }
    }
}
