package com.example.devicefinder;

import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Builds only the target-specific authenticated datagrams needed by one fragment window.
 *
 * <p>This class is deliberately independent of TrackingService and persistence. Callers remain
 * responsible for route/ACK admission and the final dispatch gates. It never retains packet
 * bytes between calls.</p>
 */
// TS 2026-12-23 B3.1-A: bounded on-demand fragment-window JSON/HMAC builder.
final class LanChatFragmentWindowBuilder {
    static final int WINDOW_SIZE = 8;

    interface PacketEncoder {
        byte[] encode(JSONObject packet, String secret) throws Exception;
    }

    static final class EncodedFragment {
        final int index;
        private final byte[] packet;

        EncodedFragment(int index, byte[] packet) {
            if (index < 0 || packet == null || packet.length == 0
                    || packet.length > LanP2pProtocol.MAX_DATAGRAM_BYTES) {
                throw new IllegalArgumentException("Invalid encoded fragment packet");
            }
            this.index = index;
            this.packet = packet.clone();
        }

        byte[] copyPacket() {
            return packet.clone();
        }
    }

    static final class Window {
        final int startInclusive;
        final int endExclusive;
        final boolean completionProbe;
        final int totalFragmentCount;
        final List<EncodedFragment> fragments;

        Window(int startInclusive, int endExclusive, boolean completionProbe,
               int totalFragmentCount, List<EncodedFragment> fragments) {
            this.startInclusive = startInclusive;
            this.endExclusive = endExclusive;
            this.completionProbe = completionProbe;
            this.totalFragmentCount = totalFragmentCount;
            this.fragments = Collections.unmodifiableList(new ArrayList<>(fragments));
        }

        int encodedCount() {
            return fragments.size();
        }
    }

    private static final PacketEncoder PROTOCOL_ENCODER = LanP2pProtocol::encode;

    private LanChatFragmentWindowBuilder() {}

    /** Build the first window for a newly admitted target or the initial wildcard broadcast. */
    static Window buildInitialWindow(String senderPeerId, String targetPeerId, String messageId,
            long createdAtMs, LanP2pFragments.PreparedMessage prepared, String secret)
            throws Exception {
        return buildInitialWindow(senderPeerId, targetPeerId, messageId, createdAtMs,
                prepared, secret, PROTOCOL_ENCODER);
    }

    static Window buildInitialWindow(String senderPeerId, String targetPeerId, String messageId,
            long createdAtMs, LanP2pFragments.PreparedMessage prepared, String secret,
            PacketEncoder encoder) throws Exception {
        validateRequest(senderPeerId, targetPeerId, messageId, createdAtMs, prepared, secret, encoder);
        int end = Math.min(prepared.fragmentCount, WINDOW_SIZE);
        return encodeRange(senderPeerId, targetPeerId, messageId, createdAtMs,
                prepared, 0, end, null, secret, encoder, false);
    }

    /**
     * Build the current aligned ACK window. The supplied start must equal the first missing
     * bitmap bit; already-ACKed fragments in that window are skipped without JSON/HMAC work.
     */
    static Window buildAckWindow(String senderPeerId, String targetPeerId, String messageId,
            long createdAtMs, LanP2pFragments.PreparedMessage prepared, String ackBitmap,
            int windowStart, String secret) throws Exception {
        return buildAckWindow(senderPeerId, targetPeerId, messageId, createdAtMs,
                prepared, ackBitmap, windowStart, secret, PROTOCOL_ENCODER);
    }

    static Window buildAckWindow(String senderPeerId, String targetPeerId, String messageId,
            long createdAtMs, LanP2pFragments.PreparedMessage prepared, String ackBitmap,
            int windowStart, String secret, PacketEncoder encoder) throws Exception {
        validateRequest(senderPeerId, targetPeerId, messageId, createdAtMs, prepared, secret, encoder);
        validateBitmap(ackBitmap, prepared.fragmentCount);
        if (ackBitmap.indexOf('0') < 0) {
            throw new IllegalArgumentException("All fragments ACKed; use completion probe");
        }
        int firstMissing = ackBitmap.indexOf('0');
        int expectedWindowStart = (firstMissing / WINDOW_SIZE) * WINDOW_SIZE;
        if (windowStart < 0 || windowStart >= prepared.fragmentCount
                || windowStart % WINDOW_SIZE != 0
                || windowStart != expectedWindowStart) {
            throw new IllegalArgumentException("Window start does not contain the first missing fragment");
        }
        int end = Math.min(prepared.fragmentCount, windowStart + WINDOW_SIZE);
        return encodeRange(senderPeerId, targetPeerId, messageId, createdAtMs,
                prepared, windowStart, end, ackBitmap, secret, encoder, false);
    }

    /** Build only the final fragment after every fragment bit is durably ACKed. */
    static Window buildCompletionProbe(String senderPeerId, String targetPeerId, String messageId,
            long createdAtMs, LanP2pFragments.PreparedMessage prepared, String ackBitmap,
            String secret) throws Exception {
        return buildCompletionProbe(senderPeerId, targetPeerId, messageId, createdAtMs,
                prepared, ackBitmap, secret, PROTOCOL_ENCODER);
    }

    static Window buildCompletionProbe(String senderPeerId, String targetPeerId, String messageId,
            long createdAtMs, LanP2pFragments.PreparedMessage prepared, String ackBitmap,
            String secret, PacketEncoder encoder) throws Exception {
        validateRequest(senderPeerId, targetPeerId, messageId, createdAtMs, prepared, secret, encoder);
        validateBitmap(ackBitmap, prepared.fragmentCount);
        if (ackBitmap.indexOf('0') >= 0) {
            throw new IllegalArgumentException("Completion probe requires all fragment ACKs");
        }
        int last = prepared.fragmentCount - 1;
        return encodeRange(senderPeerId, targetPeerId, messageId, createdAtMs,
                prepared, last, prepared.fragmentCount, null, secret, encoder, true);
    }

    private static Window encodeRange(String senderPeerId, String targetPeerId, String messageId,
            long createdAtMs, LanP2pFragments.PreparedMessage prepared, int start, int end,
            String ackBitmap, String secret, PacketEncoder encoder, boolean completionProbe)
            throws Exception {
        ArrayList<EncodedFragment> encoded = new ArrayList<>(Math.min(WINDOW_SIZE, end - start));
        for (int index = start; index < end; index++) {
            if (ackBitmap != null && ackBitmap.charAt(index) == '1') continue;
            LanP2pFragments.Fragment fragment = prepared.fragments.get(index);
            validateFragment(fragment, index, prepared);
            JSONObject packet = LanP2pProtocol.create(
                    "chat.fragment", senderPeerId, "android", "android-main");
            packet.put("message_id", messageId);
            packet.put("target_peer_id", targetPeerId);
            packet.put("created_at_ms", createdAtMs);
            packet.put("fragment_index", fragment.index);
            packet.put("fragment_count", fragment.count);
            packet.put("total_bytes", fragment.totalBytes);
            packet.put("sha256", fragment.sha256);
            packet.put("fragment_data", fragment.base64Data);
            byte[] bytes = encoder.encode(packet, secret);
            if (bytes == null || bytes.length == 0
                    || bytes.length > LanP2pProtocol.MAX_DATAGRAM_BYTES) {
                throw new LanP2pProtocol.DatagramTooLargeException();
            }
            encoded.add(new EncodedFragment(index, bytes));
        }
        return new Window(start, end, completionProbe, prepared.fragmentCount, encoded);
    }

    private static void validateRequest(String senderPeerId, String targetPeerId, String messageId,
            long createdAtMs, LanP2pFragments.PreparedMessage prepared, String secret,
            PacketEncoder encoder) {
        if (senderPeerId == null || senderPeerId.isEmpty()
                || targetPeerId == null || targetPeerId.isEmpty()
                || messageId == null || messageId.isEmpty()
                || messageId.getBytes(StandardCharsets.UTF_8).length > 128
                || createdAtMs <= 0L || secret == null || secret.isEmpty()
                || encoder == null || prepared == null
                || prepared.fragments == null || prepared.fragments.isEmpty()
                || prepared.totalBytes < 1
                || prepared.fragmentCount != prepared.fragments.size()
                || prepared.fragmentCount > LanP2pFragments.MAX_FRAGMENTS
                || prepared.sha256 == null || !prepared.sha256.matches("[0-9a-f]{64}")) {
            throw new IllegalArgumentException("Invalid fragment window build request");
        }
    }

    private static void validateBitmap(String bitmap, int fragmentCount) {
        if (bitmap == null || bitmap.length() != fragmentCount) {
            throw new IllegalArgumentException("Fragment ACK bitmap length mismatch");
        }
        for (int i = 0; i < bitmap.length(); i++) {
            char bit = bitmap.charAt(i);
            if (bit != '0' && bit != '1') {
                throw new IllegalArgumentException("Invalid fragment ACK bitmap");
            }
        }
    }

    private static void validateFragment(LanP2pFragments.Fragment fragment, int index,
            LanP2pFragments.PreparedMessage prepared) {
        if (fragment == null || fragment.index != index
                || fragment.count != prepared.fragmentCount
                || fragment.totalBytes != prepared.totalBytes
                || !prepared.sha256.equals(fragment.sha256)
                || fragment.base64Data == null || fragment.base64Data.isEmpty()
                || fragment.base64Data.length() > 400) {
            throw new IllegalArgumentException("Prepared fragment metadata mismatch");
        }
    }
}
