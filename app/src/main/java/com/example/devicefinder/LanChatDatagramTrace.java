package com.example.devicefinder;

import org.json.JSONObject;

import java.net.DatagramPacket;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** Builds payload-free correlation metadata for one exact outgoing LAN fragment datagram. */
final class LanChatDatagramTrace {
    private static final char[] HEX = "0123456789abcdef".toCharArray();

    private LanChatDatagramTrace() {}

    static String format(DatagramPacket packet, String kind) {
        if (packet == null || packet.getData() == null || packet.getLength() <= 0) return null;
        byte[] data = packet.getData();
        int offset = packet.getOffset();
        int length = packet.getLength();
        if (offset < 0 || length < 0 || offset > data.length - length) return null;
        try {
            JSONObject envelope = new JSONObject(
                    new String(data, offset, length, StandardCharsets.UTF_8));
            if (!"chat.fragment".equals(envelope.optString("type", ""))) return null;
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update(data, offset, length);
            StringBuilder hex = new StringBuilder(64);
            for (byte value : digest.digest()) {
                int unsigned = value & 0xff;
                hex.append(HEX[unsigned >>> 4]).append(HEX[unsigned & 0x0f]);
            }
            String endpoint = packet.getAddress() == null ? "unknown"
                    : packet.getAddress().getHostAddress();
            return "CHAT_FRAGMENT_DATAGRAM_TX message_id="
                    + envelope.optString("message_id", "")
                    + " fragment_index=" + envelope.optInt("fragment_index", -1)
                    + " target_peer_id=" + envelope.optString("target_peer_id", "")
                    + " bytes=" + length
                    + " datagram_sha256=" + hex
                    + " endpoint=" + endpoint + ":" + packet.getPort()
                    + " kind=" + (kind == null ? "unknown" : kind);
        } catch (Exception ignored) {
            return null;
        }
    }
}
