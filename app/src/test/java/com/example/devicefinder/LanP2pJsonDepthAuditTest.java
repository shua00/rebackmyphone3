package com.example.devicefinder;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.nio.charset.StandardCharsets;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = {30, 34})
public class LanP2pJsonDepthAuditTest {
    private static byte[] nestedPacket(int depth) {
        StringBuilder raw = new StringBuilder();
        raw.append("{\"v\":2,\"type\":\"peer.hello\",")
                .append("\"sender_peer_id\":\"a\",")
                .append("\"sender_peer_type\":\"a\",")
                .append("\"service_id\":\"a\",")
                .append("\"nonce\":\"n\",\"x\":");
        for (int i = 0; i < depth; i++) raw.append('[');
        raw.append('0');
        for (int i = 0; i < depth; i++) raw.append(']');
        raw.append('}');
        return raw.toString().getBytes(StandardCharsets.UTF_8);
    }

    @Test public void deeplyNestedUnknownExtensionCanEscapeAsStackOverflowError()
            throws Exception {
        byte[] packet = nestedPacket(540);
        assertTrue("test input must remain inside the production datagram limit",
                packet.length <= LanP2pProtocol.MAX_DATAGRAM_BYTES);

        boolean overflowed = false;
        try {
            LanP2pProtocol.decode(packet, "u14-no-auth-needed-before-recursion");
        } catch (StackOverflowError expected) {
            overflowed = true;
        } catch (Exception controlledRejection) {
            fail("expected uncontrolled StackOverflowError, got "
                    + controlledRejection.getClass().getSimpleName());
        }
        assertTrue("540-level nested extension should overflow the recursive decoder",
                overflowed);
    }
}
