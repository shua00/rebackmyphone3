package com.example.devicefinder;

import android.util.Base64;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;

/** Bounded UTF-8 fragmentation primitives for a single logical LAN chat message. */
public final class LanP2pFragments {
    public static final int MAX_MESSAGE_BYTES = 256 * 1024;
    public static final int RAW_FRAGMENT_BYTES = 300;
    public static final int MAX_FRAGMENTS = 1024;

    private LanP2pFragments() {}

    public static final class Fragment {
        public final int index;
        public final int count;
        public final int totalBytes;
        public final String sha256;
        public final String base64Data;

        Fragment(int index, int count, int totalBytes, String sha256, String base64Data) {
            this.index = index;
            this.count = count;
            this.totalBytes = totalBytes;
            this.sha256 = sha256;
            this.base64Data = base64Data;
        }
    }

    /** Cheap protocol preflight: scalar-valid UTF-8 size and bounded fragment count only. */
    public static final class Preflight {
        public final int totalBytes;
        public final int fragmentCount;
        public final boolean fragmented;

        private Preflight(int totalBytes, int fragmentCount) {
            this.totalBytes = totalBytes;
            this.fragmentCount = fragmentCount;
            this.fragmented = fragmentCount > 1;
        }
    }

    /** Immutable message-scoped payload shared by all target-specific authenticated packets. */
    public static final class PreparedMessage {
        public final int totalBytes;
        public final int fragmentCount;
        public final String sha256;
        public final List<Fragment> fragments;

        private PreparedMessage(int totalBytes, String sha256, List<Fragment> fragments) {
            this.totalBytes = totalBytes;
            this.fragmentCount = fragments.size();
            this.sha256 = sha256;
            this.fragments = java.util.Collections.unmodifiableList(
                    new ArrayList<>(fragments));
        }
    }

    /**
     * TS 2026-12-23 B3: bounded preflight counts UTF-8 bytes and validates Unicode scalars
     * without allocating encoded bytes, fragment objects, Base64 strings, digests or JSON.
     */
    public static Preflight preflightMessageBody(String body) {
        if (body == null) throw new IllegalArgumentException("Missing chat body");
        if (body.isEmpty()) throw new IllegalArgumentException("Empty chat body");
        int utf8Bytes = 0;
        for (int i = 0; i < body.length(); i++) {
            char ch = body.charAt(i);
            if (Character.isHighSurrogate(ch)) {
                if (i + 1 >= body.length() || !Character.isLowSurrogate(body.charAt(i + 1))) {
                    throw new IllegalArgumentException("Chat body contains an unpaired surrogate");
                }
                i++;
                utf8Bytes += 4;
            } else if (Character.isLowSurrogate(ch)) {
                throw new IllegalArgumentException("Chat body contains an unpaired surrogate");
            } else if (ch <= 0x7f) {
                utf8Bytes++;
            } else if (ch <= 0x7ff) {
                utf8Bytes += 2;
            } else {
                utf8Bytes += 3;
            }
            if (utf8Bytes > MAX_MESSAGE_BYTES) {
                throw new IllegalArgumentException("Long chat message size is outside supported range");
            }
        }
        int fragments = (utf8Bytes + RAW_FRAGMENT_BYTES - 1) / RAW_FRAGMENT_BYTES;
        if (fragments < 1 || fragments > MAX_FRAGMENTS) {
            throw new IllegalArgumentException("Too many chat fragments");
        }
        return new Preflight(utf8Bytes, fragments);
    }

    /** Compatibility API used by the Outbox admission path. */
    public static int validateMessageBody(String body) {
        return preflightMessageBody(body).totalBytes;
    }

    /**
     * Build the immutable message-scoped fragment payload once. Target identity is deliberately
     * absent here; each recipient still gets its own authenticated JSON/HMAC datagrams.
     */
    public static PreparedMessage prepare(String body) throws Exception {
        Preflight preflight = preflightMessageBody(body);
        byte[] raw = body.getBytes(StandardCharsets.UTF_8);
        if (raw.length != preflight.totalBytes) {
            throw new IllegalArgumentException("UTF-8 preflight/encoding length mismatch");
        }
        int count = preflight.fragmentCount;
        String digest = sha256(raw);
        ArrayList<Fragment> result = new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            int start = index * RAW_FRAGMENT_BYTES;
            int length = Math.min(RAW_FRAGMENT_BYTES, raw.length - start);
            byte[] chunk = new byte[length];
            System.arraycopy(raw, start, chunk, 0, length);
            result.add(new Fragment(index, count, raw.length, digest,
                    Base64.encodeToString(chunk, Base64.NO_WRAP)));
        }
        return new PreparedMessage(raw.length, digest, result);
    }

    public static List<Fragment> split(String body) throws Exception {
        // Preserve the historical mutable-list contract for callers of split().
        return new ArrayList<>(prepare(body).fragments);
    }

    public static String assemble(List<Fragment> fragments) throws Exception {
        if (fragments == null || fragments.isEmpty()) throw new IllegalArgumentException("No fragments");
        Fragment first = fragments.get(0);
        if (first == null || first.count < 1 || first.count > MAX_FRAGMENTS
                || first.totalBytes < 1 || first.totalBytes > MAX_MESSAGE_BYTES
                || first.count != (first.totalBytes + RAW_FRAGMENT_BYTES - 1) / RAW_FRAGMENT_BYTES
                || fragments.size() != first.count || !isDigest(first.sha256)) {
            throw new IllegalArgumentException("Invalid fragment set");
        }
        Fragment[] ordered = new Fragment[first.count];
        for (Fragment fragment : fragments) {
            if (fragment == null || fragment.count != first.count
                    || fragment.totalBytes != first.totalBytes
                    || !first.sha256.equals(fragment.sha256)
                    || !isDigest(fragment.sha256)
                    || fragment.index < 0 || fragment.index >= first.count
                    || ordered[fragment.index] != null) {
                throw new IllegalArgumentException("Inconsistent or duplicate fragment");
            }
            ordered[fragment.index] = fragment;
        }
        ByteArrayOutputStream output = new ByteArrayOutputStream(first.totalBytes);
        for (int index = 0; index < ordered.length; index++) {
            Fragment fragment = ordered[index];
            if (fragment == null || fragment.base64Data == null
                    || fragment.base64Data.length() > 400) {
                throw new IllegalArgumentException("Missing or oversized fragment");
            }
            byte[] chunk;
            try {
                chunk = Base64.decode(fragment.base64Data, Base64.NO_WRAP);
            } catch (IllegalArgumentException malformed) {
                throw new IllegalArgumentException("Invalid fragment Base64", malformed);
            }
            String canonical = Base64.encodeToString(chunk, Base64.NO_WRAP);
            int expectedLength = index < first.count - 1 ? RAW_FRAGMENT_BYTES
                    : first.totalBytes - RAW_FRAGMENT_BYTES * (first.count - 1);
            if (!canonical.equals(fragment.base64Data) || chunk.length != expectedLength) {
                throw new IllegalArgumentException("Non-canonical or invalid fragment length");
            }
            output.write(chunk);
        }
        byte[] raw = output.toByteArray();
        if (raw.length != first.totalBytes || !sha256(raw).equals(first.sha256)) {
            throw new SecurityException("Chat fragment digest mismatch");
        }
        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(raw)).toString();
        } catch (CharacterCodingException malformed) {
            throw new IllegalArgumentException("Reassembled chat message is not valid UTF-8", malformed);
        }
    }

    /** Match a durable Inbox body against authenticated fragment-session metadata. */
    public static boolean matchesBodyDigest(String body, int expectedBytes, String expectedSha256) {
        if (body == null || expectedBytes < 1 || expectedBytes > MAX_MESSAGE_BYTES
                || expectedSha256 == null || !isDigest(expectedSha256)) return false;
        try {
            byte[] raw = body.getBytes(StandardCharsets.UTF_8);
            return raw.length == expectedBytes && sha256(raw).equals(expectedSha256);
        } catch (Exception failure) {
            return false;
        }
    }

    private static boolean isDigest(String value) {
        return value != null && value.matches("[0-9a-f]{64}");
    }

    private static String sha256(byte[] value) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(value);
        StringBuilder out = new StringBuilder(64);
        for (byte b : digest) out.append(String.format(java.util.Locale.US, "%02x", b & 0xff));
        return out.toString();
    }
}
