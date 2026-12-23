package com.example.devicefinder;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class LanChatFragmentWindowBuilderTest {
    private static final String SECRET = "window-builder-test-secret";
    private static final String SENDER = "sender-device";
    private static final String MESSAGE = "window-message";
    private static final long CREATED_AT = 1766500000000L;

    private static final class CountingEncoder implements LanChatFragmentWindowBuilder.PacketEncoder {
        int calls;

        @Override public byte[] encode(JSONObject packet, String secret) throws Exception {
            calls++;
            return LanP2pProtocol.encode(packet, secret);
        }
    }

    private static String repeat(char value, int count) {
        StringBuilder out = new StringBuilder(count);
        for (int i = 0; i < count; i++) out.append(value);
        return out.toString();
    }

    private static LanP2pFragments.PreparedMessage prepare378() throws Exception {
        return LanP2pFragments.prepare(repeat('x',
                378 * LanP2pFragments.RAW_FRAGMENT_BYTES));
    }

    private static String bitmap(int count, char bit) {
        char[] bits = new char[count];
        Arrays.fill(bits, bit);
        return new String(bits);
    }

    private static int[] indexes(LanChatFragmentWindowBuilder.Window window) {
        int[] result = new int[window.fragments.size()];
        for (int i = 0; i < result.length; i++) result[i] = window.fragments.get(i).index;
        return result;
    }

    @Test public void threeHundredSeventyEightFragmentInitialWindowEncodesExactlyEightRealAuthenticatedPackets()
            throws Exception {
        LanP2pFragments.PreparedMessage prepared = prepare378();
        CountingEncoder encoder = new CountingEncoder();

        LanChatFragmentWindowBuilder.Window window =
                LanChatFragmentWindowBuilder.buildInitialWindow(
                        SENDER, "peer-a", MESSAGE, CREATED_AT, prepared, SECRET, encoder);

        assertEquals(8, encoder.calls);
        assertEquals(8, window.encodedCount());
        assertEquals(0, window.startInclusive);
        assertEquals(8, window.endExclusive);
        assertFalse(window.completionProbe);
        assertArrayEquals(new int[]{0, 1, 2, 3, 4, 5, 6, 7}, indexes(window));

        for (LanChatFragmentWindowBuilder.EncodedFragment frame : window.fragments) {
            JSONObject decoded = LanP2pProtocol.decode(frame.copyPacket(), SECRET);
            assertEquals("chat.fragment", decoded.getString("type"));
            assertEquals("peer-a", decoded.getString("target_peer_id"));
            assertEquals(frame.index, decoded.getInt("fragment_index"));
            assertEquals(378, decoded.getInt("fragment_count"));
            assertEquals(prepared.sha256, decoded.getString("sha256"));
            assertTrue(frame.copyPacket().length <= LanP2pProtocol.MAX_DATAGRAM_BYTES);
        }
    }

    @Test public void ackWindowSkipsAlreadyAckedIndexesAndEncodesOnlyMissingPackets()
            throws Exception {
        LanP2pFragments.PreparedMessage prepared = prepare378();
        char[] bits = bitmap(prepared.fragmentCount, '0').toCharArray();
        bits[1] = '1';
        bits[3] = '1';
        bits[7] = '1';
        CountingEncoder encoder = new CountingEncoder();

        LanChatFragmentWindowBuilder.Window window =
                LanChatFragmentWindowBuilder.buildAckWindow(SENDER, "peer-a", MESSAGE,
                        CREATED_AT, prepared, new String(bits), 0, SECRET, encoder);

        assertEquals(5, encoder.calls);
        assertEquals(5, window.encodedCount());
        assertArrayEquals(new int[]{0, 2, 4, 5, 6}, indexes(window));
        assertEquals(0, window.startInclusive);
        assertEquals(8, window.endExclusive);
    }

    @Test public void partialAckInsideCurrentWindowKeepsAlignedWindowStart()
            throws Exception {
        LanP2pFragments.PreparedMessage prepared = prepare378();
        char[] bits = bitmap(prepared.fragmentCount, '0').toCharArray();
        bits[0] = '1';
        bits[1] = '1';
        bits[2] = '1';
        CountingEncoder encoder = new CountingEncoder();

        LanChatFragmentWindowBuilder.Window window =
                LanChatFragmentWindowBuilder.buildAckWindow(SENDER, "peer-a", MESSAGE,
                        CREATED_AT, prepared, new String(bits), 0, SECRET, encoder);

        assertEquals(5, encoder.calls);
        assertEquals(378, window.totalFragmentCount);
        assertEquals(0, window.startInclusive);
        assertArrayEquals(new int[]{3, 4, 5, 6, 7}, indexes(window));
    }

    @Test public void advancedAckBitmapBuildsOnlyMissingIndexesInTheCurrentWindow()
            throws Exception {
        LanP2pFragments.PreparedMessage prepared = prepare378();
        char[] bits = bitmap(prepared.fragmentCount, '1').toCharArray();
        bits[8] = '0';
        bits[10] = '0';
        bits[15] = '0';
        CountingEncoder encoder = new CountingEncoder();

        LanChatFragmentWindowBuilder.Window window =
                LanChatFragmentWindowBuilder.buildAckWindow(SENDER, "peer-a", MESSAGE,
                        CREATED_AT, prepared, new String(bits), 8, SECRET, encoder);

        assertEquals(3, encoder.calls);
        assertArrayEquals(new int[]{8, 10, 15}, indexes(window));
        assertEquals(8, window.startInclusive);
        assertEquals(16, window.endExclusive);
    }

    @Test public void completionProbeEncodesOnlyLastFragmentAfterAllBitsAreAcked()
            throws Exception {
        LanP2pFragments.PreparedMessage prepared = prepare378();
        CountingEncoder encoder = new CountingEncoder();

        LanChatFragmentWindowBuilder.Window probe =
                LanChatFragmentWindowBuilder.buildCompletionProbe(SENDER, "peer-a", MESSAGE,
                        CREATED_AT, prepared, bitmap(prepared.fragmentCount, '1'),
                        SECRET, encoder);

        assertEquals(1, encoder.calls);
        assertEquals(1, probe.encodedCount());
        assertTrue(probe.completionProbe);
        assertEquals(377, probe.fragments.get(0).index);
        JSONObject decoded = LanP2pProtocol.decode(probe.fragments.get(0).copyPacket(), SECRET);
        assertEquals(377, decoded.getInt("fragment_index"));
    }

    @Test public void peerSpecificPacketsAreNotReusedAcrossRecipients() throws Exception {
        LanP2pFragments.PreparedMessage prepared = prepare378();
        LanChatFragmentWindowBuilder.Window first =
                LanChatFragmentWindowBuilder.buildInitialWindow(
                        SENDER, "peer-a", MESSAGE, CREATED_AT, prepared, SECRET);
        LanChatFragmentWindowBuilder.Window second =
                LanChatFragmentWindowBuilder.buildInitialWindow(
                        SENDER, "peer-b", MESSAGE, CREATED_AT, prepared, SECRET);

        assertFalse(Arrays.equals(first.fragments.get(0).copyPacket(),
                second.fragments.get(0).copyPacket()));
        assertEquals("peer-a", LanP2pProtocol.decode(
                first.fragments.get(0).copyPacket(), SECRET).getString("target_peer_id"));
        assertEquals("peer-b", LanP2pProtocol.decode(
                second.fragments.get(0).copyPacket(), SECRET).getString("target_peer_id"));
    }

    @Test public void wildcardBroadcastInitialWindowIsOnlyEightWildcardPackets()
            throws Exception {
        LanP2pFragments.PreparedMessage prepared = prepare378();
        CountingEncoder encoder = new CountingEncoder();

        LanChatFragmentWindowBuilder.Window window =
                LanChatFragmentWindowBuilder.buildInitialWindow(
                        SENDER, "*", MESSAGE, CREATED_AT, prepared, SECRET, encoder);

        assertEquals(8, encoder.calls);
        assertEquals(8, window.encodedCount());
        for (LanChatFragmentWindowBuilder.EncodedFragment frame : window.fragments) {
            assertEquals("*", LanP2pProtocol.decode(frame.copyPacket(), SECRET)
                    .getString("target_peer_id"));
        }
    }

    @Test public void bitmapAndWindowBoundariesAreRejectedBeforeEncoding() throws Exception {
        LanP2pFragments.PreparedMessage prepared = prepare378();
        CountingEncoder encoder = new CountingEncoder();
        String allMissing = bitmap(prepared.fragmentCount, '0');

        assertThrows(IllegalArgumentException.class, () ->
                LanChatFragmentWindowBuilder.buildAckWindow(SENDER, "peer-a", MESSAGE,
                        CREATED_AT, prepared, null, 0, SECRET, encoder));
        assertThrows(IllegalArgumentException.class, () ->
                LanChatFragmentWindowBuilder.buildAckWindow(SENDER, "peer-a", MESSAGE,
                        CREATED_AT, prepared, allMissing, 1, SECRET, encoder));
        assertThrows(IllegalArgumentException.class, () ->
                LanChatFragmentWindowBuilder.buildAckWindow(SENDER, "peer-a", MESSAGE,
                        CREATED_AT, prepared, allMissing, 8, SECRET, encoder));
        assertThrows(IllegalArgumentException.class, () ->
                LanChatFragmentWindowBuilder.buildAckWindow(SENDER, "peer-a", MESSAGE,
                        CREATED_AT, prepared, allMissing.substring(1), 0, SECRET, encoder));
        assertThrows(IllegalArgumentException.class, () ->
                LanChatFragmentWindowBuilder.buildAckWindow(SENDER, "peer-a", MESSAGE,
                        CREATED_AT, prepared, allMissing.replace('0', 'x'), 0, SECRET, encoder));
        assertThrows(IllegalArgumentException.class, () ->
                LanChatFragmentWindowBuilder.buildCompletionProbe(SENDER, "peer-a", MESSAGE,
                        CREATED_AT, prepared, allMissing, SECRET, encoder));
        assertThrows(IllegalArgumentException.class, () ->
                LanChatFragmentWindowBuilder.buildAckWindow(SENDER, "peer-a", MESSAGE,
                        CREATED_AT, prepared, bitmap(prepared.fragmentCount, '1'), 0,
                        SECRET, encoder));
        assertEquals(0, encoder.calls);
    }

    @Test public void encodedPacketLimitIsEnforcedAndPacketBytesAreDefensivelyCopied()
            throws Exception {
        LanP2pFragments.PreparedMessage prepared = prepare378();
        LanChatFragmentWindowBuilder.PacketEncoder oversized =
                (packet, secret) -> new byte[LanP2pProtocol.MAX_DATAGRAM_BYTES + 1];
        assertThrows(LanP2pProtocol.DatagramTooLargeException.class, () ->
                LanChatFragmentWindowBuilder.buildInitialWindow(
                        SENDER, "peer-a", MESSAGE, CREATED_AT, prepared, SECRET, oversized));

        LanChatFragmentWindowBuilder.Window window =
                LanChatFragmentWindowBuilder.buildInitialWindow(
                        SENDER, "peer-a", MESSAGE, CREATED_AT, prepared, SECRET);
        byte[] exposed = window.fragments.get(0).copyPacket();
        byte original = exposed[0];
        exposed[0] = (byte) (original ^ 0x7f);
        assertEquals(original, window.fragments.get(0).copyPacket()[0]);
        try {
            window.fragments.clear();
            fail("window packet list must be immutable");
        } catch (UnsupportedOperationException expected) {
            // expected
        }
    }
}
