package com.example.devicefinder;

import org.json.JSONArray;
import org.json.JSONObject;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.HashSet;
import java.util.Set;
import java.util.List;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** Shared v2 LAN P2P JSON envelope codec. No third-party dependencies. */
public final class LanP2pProtocol {
    public static final int VERSION = 2;
    public static final int MAX_DATAGRAM_BYTES = 1200;
    // Bound identity size so first-discovery packets can reserve worst-case target-ID space.
    public static final int MAX_PEER_ID_BYTES = 128;
    public static final int MAX_JSON_DEPTH = 16;

    private LanP2pProtocol() {}

    /** Explicit signal that a valid packet exceeded the UDP datagram budget. */
    public static final class DatagramTooLargeException extends IllegalArgumentException {
        public DatagramTooLargeException() {
            super("LAN P2P datagram exceeds size limit");
        }
    }

    public static JSONObject create(String type, String senderPeerId,
                                    String senderPeerType, String serviceId) throws Exception {
        if (!("peer.hello".equals(type) || "peer.ack".equals(type)
                || "chat.message".equals(type) || "chat.ack".equals(type)
                || "chat.fragment".equals(type) || "chat.fragment.ack".equals(type))) {
            throw new IllegalArgumentException("Unsupported LAN P2P packet type");
        }
        JSONObject packet = new JSONObject();
        packet.put("v", VERSION);
        packet.put("type", type);
        packet.put("sender_peer_id", senderPeerId);
        packet.put("sender_peer_type", senderPeerType);
        packet.put("service_id", serviceId);
        return packet;
    }

    public static byte[] encode(JSONObject fields, String secret) throws Exception {
        JSONObject packet = copyWithoutAuth(fields);
        validateJsonDepth(packet);
        validateUnicodeScalars(packet);
        packet.put("v", VERSION);
        validateCanonicalNumbers(packet);
        String type = packet.optString("type", "");
        if (!isSupportedType(type)) throw new IllegalArgumentException("Unsupported LAN P2P packet type");
        validatePeerId(packet, "sender_peer_id");
        if (packet.has("target_peer_id")) validatePeerId(packet, "target_peer_id");
        validatePacketSchema(packet);
        packet.put("auth", hmac(canonical(packet), secret));
        byte[] bytes = canonical(packet).getBytes(StandardCharsets.UTF_8);
        if (bytes.length == 0 || bytes.length > MAX_DATAGRAM_BYTES) {
            throw new DatagramTooLargeException();
        }
        return bytes;
    }

    public static JSONObject decode(byte[] bytes, String secret) throws Exception {
        if (bytes == null) throw new IllegalArgumentException("Invalid LAN P2P datagram size");
        return decode(bytes, 0, bytes.length, secret);
    }

    /**
     * Decode only the original datagram slice. Callers must not round-trip through String:
     * replacement decoding upstream would hide malformed UTF-8 before this strict boundary.
     */
    public static JSONObject decode(byte[] bytes, int offset, int length, String secret) throws Exception {
        if (bytes == null || offset < 0 || length <= 0
                || length > MAX_DATAGRAM_BYTES || offset > bytes.length - length) {
            throw new IllegalArgumentException("Invalid LAN P2P datagram size");
        }
        final String raw;
        try {
            raw = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes, offset, length)).toString();
        } catch (CharacterCodingException malformedUtf8) {
            throw new IllegalArgumentException("Invalid LAN P2P UTF-8", malformedUtf8);
        }
        StrictJsonPreflight.validate(raw);
        JSONObject packet = new JSONObject(raw);
        validateJsonDepth(packet);
        validateUnicodeScalars(packet);
        validateCanonicalNumbers(packet);
        Object version = packet.opt("v");
        if (!(version instanceof Integer || version instanceof Long)
                || ((Number) version).longValue() != VERSION) {
            throw new IllegalArgumentException("Unsupported protocol version");
        }
        if (!isSupportedType(packet.optString("type", ""))) {
            throw new IllegalArgumentException("Unsupported LAN P2P packet type");
        }
        validatePeerId(packet, "sender_peer_id");
        if (packet.has("target_peer_id")) validatePeerId(packet, "target_peer_id");
        validatePacketSchema(packet);
        String supplied = packet.optString("auth", "");
        if (supplied.isEmpty()) throw new IllegalArgumentException("Missing packet authentication");
        JSONObject unsigned = copyWithoutAuth(packet);
        String expected = hmac(canonical(unsigned), secret);
        if (!MessageDigest.isEqual(supplied.getBytes(StandardCharsets.US_ASCII),
                expected.getBytes(StandardCharsets.US_ASCII))) {
            throw new SecurityException("Invalid LAN P2P authentication");
        }
        return packet;
    }

    /**
     * Strict, bounded JSON lexical preflight. org.json is used only after this scan,
     * because its parser accepts a wider grammar and discards duplicate object members.
     */
    private static final class StrictJsonPreflight {
        private final String input;
        private int offset;

        private StrictJsonPreflight(String input) { this.input = input; }

        static void validate(String input) {
            StrictJsonPreflight parser = new StrictJsonPreflight(input);
            parser.skipWhitespace();
            if (parser.offset >= input.length() || input.charAt(parser.offset) != '{') {
                throw parser.invalid();
            }
            parser.parseValue(1);
            parser.skipWhitespace();
            if (parser.offset != input.length()) throw parser.invalid();
        }

        private IllegalArgumentException invalid() {
            return new IllegalArgumentException("Invalid strict LAN P2P JSON");
        }

        private void skipWhitespace() {
            while (offset < input.length()) {
                char c = input.charAt(offset);
                if (c == ' ' || c == '\t' || c == '\r' || c == '\n') offset++;
                else break;
            }
        }

        private void parseValue(int depth) {
            if (offset >= input.length()) throw invalid();
            char c = input.charAt(offset);
            if (c == '{') parseObject(depth);
            else if (c == '[') parseArray(depth);
            else if (c == '"') parseString();
            else if (c == 't') parseLiteral("true");
            else if (c == 'f') parseLiteral("false");
            else if (c == 'n') parseLiteral("null");
            else if (c == '-' || (c >= '0' && c <= '9')) parseNumber();
            else throw invalid();
        }

        private void requireDepth(int depth) {
            if (depth > MAX_JSON_DEPTH) {
                throw new IllegalArgumentException("JSON nesting depth exceeds limit");
            }
        }

        private void parseObject(int depth) {
            requireDepth(depth);
            offset++;
            skipWhitespace();
            if (consume('}')) return;
            Set<String> keys = new HashSet<>();
            while (true) {
                skipWhitespace();
                if (offset >= input.length() || input.charAt(offset) != '"') throw invalid();
                String key = parseString();
                if (!keys.add(key)) {
                    throw new IllegalArgumentException("Duplicate JSON object key");
                }
                skipWhitespace();
                if (!consume(':')) throw invalid();
                skipWhitespace();
                parseValue(depth + 1);
                skipWhitespace();
                if (consume('}')) return;
                if (!consume(',')) throw invalid();
            }
        }

        private void parseArray(int depth) {
            requireDepth(depth);
            offset++;
            skipWhitespace();
            if (consume(']')) return;
            while (true) {
                skipWhitespace();
                parseValue(depth + 1);
                skipWhitespace();
                if (consume(']')) return;
                if (!consume(',')) throw invalid();
            }
        }

        private String parseString() {
            int start = offset;
            if (!consume('"')) throw invalid();
            while (offset < input.length()) {
                char c = input.charAt(offset++);
                if (c == '"') {
                    String token = input.substring(start, offset);
                    try {
                        return new JSONArray("[" + token + "]").getString(0);
                    } catch (Exception malformed) {
                        throw invalid();
                    }
                }
                if (c < 0x20) throw invalid();
                if (c == '\\') {
                    if (offset >= input.length()) throw invalid();
                    char escape = input.charAt(offset++);
                    if (escape == 'u') {
                        for (int i = 0; i < 4; i++) {
                            if (offset >= input.length()
                                    || !isHexDigit(input.charAt(offset++))) throw invalid();
                        }
                    } else if (escape != '"' && escape != '\\' && escape != '/'
                            && escape != 'b' && escape != 'f' && escape != 'n'
                            && escape != 'r' && escape != 't') {
                        throw invalid();
                    }
                }
            }
            throw invalid();
        }

        private void parseNumber() {
            if (consume('-') && offset >= input.length()) throw invalid();
            if (consume('0')) {
                if (offset < input.length() && isDigit(input.charAt(offset))) throw invalid();
            } else {
                if (offset >= input.length() || input.charAt(offset) < '1'
                        || input.charAt(offset) > '9') throw invalid();
                while (offset < input.length() && isDigit(input.charAt(offset))) offset++;
            }
            if (consume('.')) {
                if (offset >= input.length() || !isDigit(input.charAt(offset))) throw invalid();
                while (offset < input.length() && isDigit(input.charAt(offset))) offset++;
            }
            if (offset < input.length() && (input.charAt(offset) == 'e'
                    || input.charAt(offset) == 'E')) {
                offset++;
                if (offset < input.length() && (input.charAt(offset) == '+'
                        || input.charAt(offset) == '-')) offset++;
                if (offset >= input.length() || !isDigit(input.charAt(offset))) throw invalid();
                while (offset < input.length() && isDigit(input.charAt(offset))) offset++;
            }
        }

        private void parseLiteral(String literal) {
            if (!input.regionMatches(offset, literal, 0, literal.length())) throw invalid();
            offset += literal.length();
        }

        private boolean consume(char expected) {
            if (offset < input.length() && input.charAt(offset) == expected) {
                offset++;
                return true;
            }
            return false;
        }

        private static boolean isDigit(char c) { return c >= '0' && c <= '9'; }
        private static boolean isHexDigit(char c) {
            return isDigit(c) || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F');
        }
    }

    /** Iterative guard so the guard itself cannot overflow on hostile object graphs. */
    private static void validateJsonDepth(Object root) {
        ArrayList<Object> values = new ArrayList<>();
        ArrayList<Integer> depths = new ArrayList<>();
        values.add(root);
        depths.add(1);
        while (!values.isEmpty()) {
            int last = values.size() - 1;
            Object value = values.remove(last);
            int depth = depths.remove(last);
            if (value instanceof JSONObject || value instanceof JSONArray) {
                if (depth > MAX_JSON_DEPTH) {
                    throw new IllegalArgumentException("JSON nesting depth exceeds limit");
                }
                if (value instanceof JSONObject) {
                    JSONObject object = (JSONObject) value;
                    Iterator<String> keys = object.keys();
                    while (keys.hasNext()) {
                        Object child = object.opt(keys.next());
                        if (child instanceof JSONObject || child instanceof JSONArray) {
                            values.add(child);
                            depths.add(depth + 1);
                        }
                    }
                } else {
                    JSONArray array = (JSONArray) value;
                    for (int i = 0; i < array.length(); i++) {
                        Object child = array.opt(i);
                        if (child instanceof JSONObject || child instanceof JSONArray) {
                            values.add(child);
                            depths.add(depth + 1);
                        }
                    }
                }
            }
        }
    }

    /**
     * JSON floating-point and out-of-range integers do not have a guaranteed identical
     * canonical text representation across org.json and Python's json module.
     * The v2 wire schema uses integer timestamps only, so reject all fractional numbers.
     */
    private static void validateCanonicalNumbers(Object value) throws Exception {
        if (value == null || value == JSONObject.NULL || value instanceof String
                || value instanceof Boolean) return;
        if (value instanceof Number) {
            if (!(value instanceof Byte || value instanceof Short
                    || value instanceof Integer || value instanceof Long)) {
                throw new IllegalArgumentException("Non-integer JSON numbers are unsupported");
            }
            return;
        }
        if (value instanceof JSONObject) {
            JSONObject object = (JSONObject) value;
            Iterator<String> keys = object.keys();
            while (keys.hasNext()) validateCanonicalNumbers(object.get(keys.next()));
            return;
        }
        if (value instanceof JSONArray) {
            JSONArray array = (JSONArray) value;
            for (int i = 0; i < array.length(); i++) validateCanonicalNumbers(array.get(i));
        }
    }

    private static void validatePeerId(JSONObject packet, String field) throws Exception {
        if (!packet.has(field) || !(packet.get(field) instanceof String)) {
            throw new IllegalArgumentException("Missing or invalid " + field);
        }
        String peerId = packet.getString(field);
        if (!isValidPeerId(peerId)) {
            throw new IllegalArgumentException("Invalid " + field);
        }
    }

    /** Shared validation for wire packets and durable recipient snapshots. */
    private static boolean isValidUnicodeScalarString(String value) {
        if (value == null) return false;
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            if (Character.isHighSurrogate(ch)) {
                if (i + 1 >= value.length()
                        || !Character.isLowSurrogate(value.charAt(i + 1))) return false;
                i++;
            } else if (Character.isLowSurrogate(ch)) {
                return false;
            }
        }
        return true;
    }

    /** Recursively enforce the same strict UTF-8 string boundary as Python before HMAC. */
    private static void validateUnicodeScalars(Object value) throws Exception {
        if (value instanceof String) {
            if (!isValidUnicodeScalarString((String) value)) {
                throw new IllegalArgumentException("JSON string contains an unpaired surrogate");
            }
            return;
        }
        if (value instanceof JSONObject) {
            JSONObject object = (JSONObject) value;
            Iterator<String> keys = object.keys();
            while (keys.hasNext()) {
                String key = keys.next();
                if (!isValidUnicodeScalarString(key)) {
                    throw new IllegalArgumentException("JSON key contains an unpaired surrogate");
                }
                validateUnicodeScalars(object.get(key));
            }
            return;
        }
        if (value instanceof JSONArray) {
            JSONArray array = (JSONArray) value;
            for (int i = 0; i < array.length(); i++) validateUnicodeScalars(array.get(i));
        }
    }

    public static boolean isValidPeerId(String peerId) {
        if (peerId == null || peerId.isEmpty()
                || !isValidUnicodeScalarString(peerId)) return false;
        for (int i = 0; i < peerId.length(); i++) {
            if (Character.isISOControl(peerId.charAt(i))) return false;
        }
        return peerId.getBytes(StandardCharsets.UTF_8).length <= MAX_PEER_ID_BYTES;
    }

    private static boolean isValidMessageId(String messageId) {
        if (messageId == null || messageId.isEmpty()
                || !isValidUnicodeScalarString(messageId)) return false;
        for (int i = 0; i < messageId.length(); i++) {
            if (Character.isISOControl(messageId.charAt(i))) return false;
        }
        return true;
    }

    /**
     * TS 2026-12-24 ZL03-A: cheap upper bound for the largest authenticated fragment envelope.
     * Counts canonical JSON UTF-8 bytes without splitting, hashing, Base64, JSON or HMAC work.
     */
    public static int validateWorstCaseChatFragmentEnvelope(String senderPeerId, String messageId) {
        if (!isValidMessageId(messageId)) {
            throw new IllegalArgumentException("Missing or invalid message ID");
        }
        if (!isValidPeerId(senderPeerId)) {
            throw new IllegalArgumentException("Invalid sender peer ID");
        }
        int maximumFragmentCount = (LanP2pFragments.MAX_MESSAGE_BYTES
                + LanP2pFragments.RAW_FRAGMENT_BYTES - 1)
                / LanP2pFragments.RAW_FRAGMENT_BYTES;
        long bytes = 2L + 13L;
        bytes += jsonFieldSize("auth", 66L);
        bytes += jsonFieldSize("created_at_ms", Long.toString(Long.MAX_VALUE).length());
        bytes += jsonFieldSize("fragment_count", Integer.toString(maximumFragmentCount).length());
        int maximumBase64Bytes = 4 * ((LanP2pFragments.RAW_FRAGMENT_BYTES + 2) / 3);
        bytes += jsonFieldSize("fragment_data", maximumBase64Bytes + 2L);
        bytes += jsonFieldSize("fragment_index", Integer.toString(maximumFragmentCount - 1).length());
        bytes += jsonFieldSize("message_id", jsonQuotedUtf8Length(messageId));
        bytes += jsonFieldSize("sender_peer_id", jsonQuotedUtf8Length(senderPeerId));
        bytes += jsonFieldSize("sender_peer_type", jsonQuotedUtf8Length("android"));
        bytes += jsonFieldSize("service_id", jsonQuotedUtf8Length("android-main"));
        bytes += jsonFieldSize("sha256", 66L);
        bytes += jsonFieldSize("target_peer_id", jsonQuotedUtf8Length(maxPeerIdBudgetProbe()));
        bytes += jsonFieldSize("total_bytes",
                Integer.toString(LanP2pFragments.MAX_MESSAGE_BYTES).length());
        bytes += jsonFieldSize("type", jsonQuotedUtf8Length("chat.fragment"));
        bytes += jsonFieldSize("v", Integer.toString(VERSION).length());
        if (bytes <= 0L || bytes > MAX_DATAGRAM_BYTES) {
            throw new IllegalArgumentException(
                    "Worst-case authenticated fragment envelope exceeds UDP limit");
        }
        return (int) bytes;
    }

    /** valueBytes is the already-encoded JSON value, including quotes for strings. */
    private static long jsonFieldSize(String key, long valueBytes) {
        return key.length() + 3L + valueBytes;
    }

    /** Conservative JSON string byte count; escaped non-ASCII never underestimates UTF-8. */
    private static long jsonQuotedUtf8Length(String value) {
        long bytes = 2L;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '"' || c == '\\') {
                bytes += 2L;
            } else if (Character.isISOControl(c)) {
                bytes += 6L;
            } else if (c <= 0x7f) {
                bytes++;
            } else if (Character.isHighSurrogate(c) && i + 1 < value.length()
                    && Character.isLowSurrogate(value.charAt(i + 1))) {
                bytes += 12L;
                i++;
            } else {
                bytes += 6L;
            }
        }
        return bytes;
    }

    /**
     * Worst-case escaped identity that fits the maximum authenticated fragment envelope
     * when both sender_peer_id and target_peer_id use this value (1197 bytes).
     * The general peer-ID schema remains independently bounded at MAX_PEER_ID_BYTES.
     */
    public static String maxPeerIdBudgetProbe() {
        final int fragmentEnvelopeIdentityBytes = 94;
        StringBuilder probe = new StringBuilder(fragmentEnvelopeIdentityBytes);
        for (int i = 0; i < fragmentEnvelopeIdentityBytes; i++) probe.append('"');
        return probe.toString();
    }


    private static void requirePacketString(JSONObject packet, String field,
                                            boolean allowEmpty) throws Exception {
        if (!packet.has(field) || !(packet.get(field) instanceof String)
                || (!allowEmpty && ((String) packet.get(field)).isEmpty())) {
            throw new IllegalArgumentException("Missing or invalid " + field);
        }
        if ("message_id".equals(field) && !isValidMessageId(packet.getString(field))) {
            throw new IllegalArgumentException("Invalid message_id");
        }
    }

    private static long requirePacketInteger(JSONObject packet, String field,
                                             long minimum, long maximum) throws Exception {
        if (!packet.has(field)) throw new IllegalArgumentException("Missing " + field);
        Object value = packet.get(field);
        if (!(value instanceof Byte || value instanceof Short
                || value instanceof Integer || value instanceof Long)) {
            throw new IllegalArgumentException("Invalid " + field);
        }
        long number = ((Number) value).longValue();
        if (number < minimum || number > maximum) {
            throw new IllegalArgumentException("Invalid " + field);
        }
        return number;
    }

    /** Type-specific v2 fields are validated identically by the Python codec. */
    private static void validatePacketSchema(JSONObject packet) throws Exception {
        for (String field : new String[]{"sender_peer_type", "service_id", "network_scope", "display_name"}) {
            if (packet.has(field) && !(packet.get(field) instanceof String)) {
                throw new IllegalArgumentException("Invalid " + field);
            }
        }
        String type = packet.getString("type");
        if ("peer.hello".equals(type)) {
            requirePacketString(packet, "nonce", false);
            if (packet.has("challenge_only") && !(packet.get("challenge_only") instanceof Boolean)) {
                throw new IllegalArgumentException("Invalid challenge_only");
            }
            if (packet.has("listen_port")) requirePacketInteger(packet, "listen_port", 1, 65535);
            if (packet.has("capabilities")) {
                Object value = packet.get("capabilities");
                if (!(value instanceof JSONArray)) throw new IllegalArgumentException("Invalid capabilities");
                JSONArray capabilities = (JSONArray) value;
                for (int i = 0; i < capabilities.length(); i++) {
                    if (!(capabilities.get(i) instanceof String)) {
                        throw new IllegalArgumentException("Invalid capabilities");
                    }
                }
            }
        } else if ("peer.ack".equals(type)) {
            requirePacketString(packet, "reply_nonce", false);
            if (packet.has("listen_port")) requirePacketInteger(packet, "listen_port", 1, 65535);
        } else if ("chat.message".equals(type)) {
            requirePacketString(packet, "message_id", false);
            requirePacketString(packet, "target_peer_id", false);
            requirePacketString(packet, "body", true);
            if (packet.has("created_at_ms")) requirePacketInteger(packet, "created_at_ms", 0, Long.MAX_VALUE);
        } else if ("chat.ack".equals(type)) {
            requirePacketString(packet, "message_id", false);
            requirePacketString(packet, "target_peer_id", false);
            if (!packet.has("status") || !(packet.get("status") instanceof String)
                    || !"stored".equals(packet.getString("status"))) {
                throw new IllegalArgumentException("Invalid chat ACK status");
            }
        } else if ("chat.fragment".equals(type)) {
            requirePacketString(packet, "message_id", false);
            requirePacketString(packet, "target_peer_id", false);
            requirePacketString(packet, "fragment_data", false);
            requirePacketString(packet, "sha256", false);
            if (packet.getString("message_id").getBytes(StandardCharsets.UTF_8).length > 128) {
                throw new IllegalArgumentException("Invalid message_id");
            }
            long index = requirePacketInteger(packet, "fragment_index", 0, 1023);
            long count = requirePacketInteger(packet, "fragment_count", 1, 1024);
            requirePacketInteger(packet, "total_bytes", 1, 262144);
            if (index >= count || packet.getString("fragment_data").length() > 400) {
                throw new IllegalArgumentException("Invalid fragment bounds");
            }
            String digest = packet.getString("sha256");
            if (digest.length() != 64 || !digest.matches("[0-9a-f]{64}")) {
                throw new IllegalArgumentException("Invalid fragment digest");
            }
            if (packet.has("created_at_ms")) requirePacketInteger(packet, "created_at_ms", 0, Long.MAX_VALUE);
        } else if ("chat.fragment.ack".equals(type)) {
            requirePacketString(packet, "message_id", false);
            requirePacketString(packet, "target_peer_id", false);
            requirePacketInteger(packet, "fragment_index", 0, 1023);
            if (!packet.has("status") || !(packet.get("status") instanceof String)
                    || !"received".equals(packet.getString("status"))) {
                throw new IllegalArgumentException("Invalid fragment ACK status");
            }
        } else {
            throw new IllegalArgumentException("Unsupported LAN P2P packet type");
        }
    }

    private static boolean isSupportedType(String type) {
        return "peer.hello".equals(type) || "peer.ack".equals(type)
                || "chat.message".equals(type) || "chat.ack".equals(type)
                || "chat.fragment".equals(type) || "chat.fragment.ack".equals(type);
    }

    private static JSONObject copyWithoutAuth(JSONObject source) throws Exception {
        JSONObject copy = new JSONObject();
        Iterator<String> keys = source.keys();
        while (keys.hasNext()) {
            String key = keys.next();
            if (!"auth".equals(key)) copy.put(key, source.get(key));
        }
        return copy;
    }

    private static String hmac(String canonical, String secret) throws Exception {
        if (secret == null || secret.isEmpty()) throw new IllegalArgumentException("Missing shared secret");
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] key = digest.digest(("lan-p2p-v2" + ((char) 0) + secret).getBytes(StandardCharsets.UTF_8));
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key, "HmacSHA256"));
        byte[] result = mac.doFinal(canonical.getBytes(StandardCharsets.UTF_8));
        StringBuilder out = new StringBuilder(result.length * 2);
        for (byte b : result) out.append(String.format(java.util.Locale.US, "%02x", b & 0xff));
        return out.toString();
    }

    private static String canonical(JSONObject object) throws Exception {
        List<String> keys = new ArrayList<>();
        Iterator<String> it = object.keys();
        while (it.hasNext()) keys.add(it.next());
        // Python json.dumps(sort_keys=True) orders Unicode code points; Java String.compareTo
        // orders UTF-16 code units. Match Python explicitly for supplementary-plane keys.
        Collections.sort(keys, LanP2pProtocol::compareUnicodeCodePoints);
        StringBuilder out = new StringBuilder("{");
        boolean first = true;
        for (String key : keys) {
            if (!first) out.append(',');
            first = false;
            out.append(quoteCanonicalString(key)).append(':').append(canonicalValue(object.get(key)));
        }
        return out.append('}').toString();
    }

    private static int compareUnicodeCodePoints(String left, String right) {
        int leftOffset = 0;
        int rightOffset = 0;
        while (leftOffset < left.length() && rightOffset < right.length()) {
            int leftCodePoint = left.codePointAt(leftOffset);
            int rightCodePoint = right.codePointAt(rightOffset);
            if (leftCodePoint != rightCodePoint) {
                return Integer.compare(leftCodePoint, rightCodePoint);
            }
            leftOffset += Character.charCount(leftCodePoint);
            rightOffset += Character.charCount(rightCodePoint);
        }
        if (leftOffset == left.length() && rightOffset == right.length()) return 0;
        return leftOffset == left.length() ? -1 : 1;
    }

    private static String quoteCanonicalString(String value) {
        // Python json.dumps(ensure_ascii=False) leaves forward slashes unescaped.
        // org.json may emit \/, which changes HMAC bytes despite equivalent JSON values.
        return JSONObject.quote(value).replace("\\/", "/");
    }

    private static String canonicalValue(Object value) throws Exception {
        if (value == null || value == JSONObject.NULL) return "null";
        if (value instanceof JSONObject) return canonical((JSONObject) value);
        if (value instanceof JSONArray) {
            JSONArray array = (JSONArray) value;
            StringBuilder out = new StringBuilder("[");
            for (int i = 0; i < array.length(); i++) {
                if (i > 0) out.append(',');
                out.append(canonicalValue(array.get(i)));
            }
            return out.append(']').toString();
        }
        if (value instanceof String) return quoteCanonicalString((String) value);
        if (value instanceof Number || value instanceof Boolean) return value.toString();
        throw new IllegalArgumentException("Unsupported JSON value");
    }
}
