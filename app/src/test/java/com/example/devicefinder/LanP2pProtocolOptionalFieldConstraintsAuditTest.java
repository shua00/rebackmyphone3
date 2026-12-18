package com.example.devicefinder;

import static org.junit.Assert.*;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Paths;
import android.content.Context;
import org.robolectric.RuntimeEnvironment;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = {21, 25, 30, 34})
public class LanP2pProtocolOptionalFieldConstraintsAuditTest {
    private static final String SECRET = "u31-fixed-secret";
    private static final String[] VALID = {
            "controls-all-metadata", "controls-fragment-message-id",
            "long-message-id-chat", "long-message-id-chat-ack",
            "long-message-id-fragment-ack", "fragment-message-id-128",
            "long-display-name", "long-service-id",
            "long-sender-peer-type", "long-network-scope"
    };
    private static final String[] INVALID = {
            "invalid-peer-id-control", "invalid-target-peer-id-control",
            "invalid-peer-id-129", "fragment-message-id-129"
    };

    @Test public void pythonSignedControlAndLongOptionalFieldsDecodeAndReencodeForPython()
            throws Exception {
        String inputDir = System.getenv("U31_FIXTURE_DIR");
        String outputDir = System.getenv("U31_ANDROID_OUTPUT_DIR");
        assertNotNull(inputDir);
        assertNotNull(outputDir);
        File output = new File(outputDir);
        assertTrue(output.isDirectory() || output.mkdirs());

        for (String name : VALID) {
            byte[] raw = Files.readAllBytes(Paths.get(inputDir, name + ".json"));
            JSONObject decoded = LanP2pProtocol.decode(raw, SECRET);
            assertTrue(name, decoded.getString("type").startsWith("chat."));
            if ("controls-all-metadata".equals(name)) {
                assertTrue(decoded.getString("message_id").contains(String.valueOf((char) 1)));
                assertTrue(decoded.getString("display_name").contains(String.valueOf((char) 0x85)));
                assertTrue(decoded.getString("service_id").contains(String.valueOf((char) 0x1f)));
            }
            decoded.remove("auth");
            byte[] androidRaw = LanP2pProtocol.encode(decoded, SECRET);
            Files.write(Paths.get(outputDir, name + ".json"), androidRaw);
        }
    }

    @Test public void fileLoggerEscapesDiskLineButKeepsRawMemoryAndLogcatMessage()
            throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        String marker = "U31-LOG-" + java.util.UUID.randomUUID();
        String injected = "P2P message=" + marker + "\r\nforged=synthetic-log-entry";
        FileLogger.log(context, "CHAT", injected);
        assertTrue("memory snapshot retains raw CR/LF from interpolated message_id",
                FileLogger.getMemoryLogs().contains(marker + "\r\nforged=synthetic-log-entry"));
        assertTrue("disk line encoder escapes CR/LF before appending a file record",
                FileLogger.encodeLineRecord(injected).contains("\\r\\n"));
    }

    @Test public void peerIdentityControlsAndFragmentIdLengthBoundaryAreRejected()
            throws Exception {
        String inputDir = System.getenv("U31_FIXTURE_DIR");
        assertNotNull(inputDir);
        for (String name : INVALID) {
            try {
                LanP2pProtocol.decode(
                        Files.readAllBytes(Paths.get(inputDir, name + ".json")), SECRET);
                fail(name + " must be rejected by Android schema validation");
            } catch (Exception expected) { }
        }
    }
}
