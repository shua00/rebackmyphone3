package com.example.devicefinder;

// TS 2026-12-27: BC-06F shared Python/Android v2 chat wire vectors.
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

@RunWith(RobolectricTestRunner.class)
public class LanP2pProtocolCrossLanguageVectorTest {
    private static JSONObject fixture() throws Exception {
        InputStream input = LanP2pProtocolCrossLanguageVectorTest.class.getClassLoader()
                .getResourceAsStream("lan_p2p_chat_vectors.json");
        if (input == null) throw new AssertionError("shared chat vector fixture is missing");
        try {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            return new JSONObject(new String(output.toByteArray(), StandardCharsets.UTF_8));
        } finally {
            input.close();
        }
    }

    private static byte[] fromHex(String value) {
        if (value == null || (value.length() & 1) != 0) throw new IllegalArgumentException("invalid hex");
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
    public void androidEncoderMatchesSharedPythonV2VectorsAndDecoderAcceptsThem() throws Exception {
        JSONObject root = fixture();
        String secret = root.getString("secret");
        JSONArray vectors = root.getJSONArray("vectors");
        assertEquals("all six v2 control/message frame kinds are represented", 6, vectors.length());
        for (int i = 0; i < vectors.length(); i++) {
            JSONObject vector = vectors.getJSONObject(i);
            String name = vector.getString("name");
            JSONObject fields = vector.getJSONObject("fields");
            byte[] expected = fromHex(vector.getString("wire_hex"));
            assertArrayEquals(name + " Android encoder must match the shared Python wire bytes",
                    expected, LanP2pProtocol.encode(fields, secret));
            JSONObject decoded = LanP2pProtocol.decode(expected, secret);
            assertEquals(name, 2, decoded.getInt("v"));
            Iterator<String> keys = fields.keys();
            while (keys.hasNext()) {
                String key = keys.next();
                Object expectedValue = fields.get(key);
                Object actualValue = decoded.get(key);
                if (expectedValue instanceof JSONArray || expectedValue instanceof JSONObject) {
                    assertEquals(name + " decoded field " + key,
                            expectedValue.toString(), actualValue.toString());
                } else {
                    assertEquals(name + " decoded field " + key, expectedValue, actualValue);
                }
            }
        }
    }

    @Test
    public void androidV2OnlyDecoderRejectsAuthenticatedV1ChatAndLegacyPlainText() throws Exception {
        JSONObject root = fixture();
        String secret = root.getString("secret");
        try {
            LanP2pProtocol.decode(fromHex(root.getString("version1_chat_message_wire_hex")), secret);
            fail("v1 chat packet must not enter the v2-only authenticated path");
        } catch (IllegalArgumentException expected) {
            assertEquals("Unsupported protocol version", expected.getMessage());
        }
        try {
            LanP2pProtocol.decode("legacy plain chat text".getBytes(StandardCharsets.UTF_8), secret);
            fail("legacy plain text must not be treated as an authenticated v2 envelope");
        } catch (Exception expected) {
            // Legacy management commands are handled by their separate compatibility path.
        }
    }
}
