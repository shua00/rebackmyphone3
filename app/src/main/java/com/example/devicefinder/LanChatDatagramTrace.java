package com.example.devicefinder;

import java.net.DatagramPacket;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** Builds payload-free correlation metadata for one exact outgoing LAN fragment datagram. */
final class LanChatDatagramTrace {
    private static final char[] HEX = "0123456789abcdef".toCharArray();

    private LanChatDatagramTrace() {}

    static String format(DatagramPacket packet, String kind, String messageId,
            String targetPeerId, int fragmentIndex) {
        if (packet == null || packet.getData() == null || packet.getLength() <= 0
                || kind == null || !kind.startsWith("CHAT_FRAGMENT")) return null;
        byte[] data = packet.getData();
        int offset = packet.getOffset();
        int length = packet.getLength();
        if (offset < 0 || length < 0 || offset > data.length - length) return null;
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update(data, offset, length);
            StringBuilder hex = new StringBuilder(64);
            for (byte value : digest.digest()) {
                int unsigned = value & 0xff;
                hex.append(HEX[unsigned >>> 4]).append(HEX[unsigned & 0x0f]);
            }
            String endpoint = packet.getAddress() == null ? "unknown"
                    : packet.getAddress().getHostAddress();
            return "CHAT_FRAGMENT_DATAGRAM_TX message_id=" + (messageId == null ? "" : messageId)
                    + " fragment_index=" + fragmentIndex
                    + " target_peer_id=" + (targetPeerId == null ? "" : targetPeerId)
                    + " bytes=" + length
                    + " datagram_sha256=" + hex
                    + " endpoint=" + endpoint + ":" + packet.getPort()
                    + " kind=" + (kind == null ? "unknown" : kind);
        } catch (Exception ignored) {
            return null;
        }
    }
}
