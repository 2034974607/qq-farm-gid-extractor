package app.offline.friendhar;

import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** Streaming identity helpers for imported files; no source data is retained. */
public final class ImportFingerprint {
    private static final int BUFFER_SIZE = 64 * 1024;
    private static final String FALLBACK_NAME = "所选文件";
    private static final char[] HEX = "0123456789abcdef".toCharArray();

    private ImportFingerprint() { }

    /**
     * Hashes input to SHA-256 without taking ownership of, or closing, the stream.
     * A broken stream that reports a zero-length bulk read is advanced with a
     * single-byte read so that it cannot make this loop spin forever.
     */
    public static byte[] read(InputStream input) throws IOException {
        if (input == null) throw new NullPointerException("input");
        final MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 unavailable", impossible);
        }
        byte[] buffer = new byte[BUFFER_SIZE];
        for (;;) {
            checkInterrupted();
            int count = input.read(buffer, 0, buffer.length);
            if (count < 0) break;
            if (count == 0) {
                // InputStream implementations should not do this for a non-zero
                // length, but handling it avoids an unbounded zero-read loop.
                checkInterrupted();
                int one = input.read();
                if (one < 0) break;
                digest.update((byte) one);
            } else {
                digest.update(buffer, 0, count);
            }
        }
        checkInterrupted();
        return digest.digest();
    }

    /** Converts exactly one SHA-256 digest to lower-case hexadecimal. */
    public static String key(byte[] digest) {
        if (digest == null || digest.length != 32) {
            throw new IllegalArgumentException("SHA-256 digest must be 32 bytes");
        }
        char[] result = new char[digest.length * 2];
        for (int i = 0; i < digest.length; i++) {
            int value = digest[i] & 0xff;
            result[i * 2] = HEX[value >>> 4];
            result[i * 2 + 1] = HEX[value & 0x0f];
        }
        return new String(result);
    }

    /** Null-safe comparison that examines all positions up to the longer input. */
    public static boolean same(byte[] first, byte[] second) {
        if (first == null || second == null) return first == null && second == null;
        int difference = first.length ^ second.length;
        int length = Math.max(first.length, second.length);
        for (int i = 0; i < length; i++) {
            int left = i < first.length ? first[i] & 0xff : 0;
            int right = i < second.length ? second[i] & 0xff : 0;
            difference |= left ^ right;
        }
        return difference == 0;
    }

    /**
     * Returns a bounded, human-readable source name. It never derives a name
     * from a URI or path when the supplied display name is unusable.
     */
    public static String safeDisplayName(String name) {
        if (name == null || name.isEmpty()) return FALLBACK_NAME;
        StringBuilder result = new StringBuilder(Math.min(name.length(), 160));
        int codePoints = 0;
        boolean nonBlank = false;
        for (int index = 0; index < name.length() && codePoints < 160;) {
            char first = name.charAt(index);
            final int codePoint;
            final int width;
            if (Character.isHighSurrogate(first)) {
                if (index + 1 >= name.length() || !Character.isLowSurrogate(name.charAt(index + 1))) {
                    index++;
                    continue;
                }
                codePoint = Character.toCodePoint(first, name.charAt(index + 1));
                width = 2;
            } else if (Character.isLowSurrogate(first)) {
                index++;
                continue;
            } else {
                codePoint = first;
                width = 1;
            }
            index += width;
            if (isForbidden(codePoint)) continue;
            result.appendCodePoint(codePoint);
            codePoints++;
            if (!Character.isWhitespace(codePoint) && !Character.isSpaceChar(codePoint)) {
                nonBlank = true;
            }
        }
        return nonBlank ? result.toString() : FALLBACK_NAME;
    }

    private static void checkInterrupted() throws InterruptedIOException {
        if (Thread.currentThread().isInterrupted()) {
            throw new InterruptedIOException("import fingerprint interrupted");
        }
    }

    private static boolean isForbidden(int codePoint) {
        if (Character.isISOControl(codePoint) || codePoint == 0x2028 || codePoint == 0x2029) {
            return true;
        }
        // Unicode bidirectional marks, embeddings, overrides, isolates, and
        // the deprecated directional controls are not safe in a display name.
        return codePoint == 0x061c || codePoint == 0x200e || codePoint == 0x200f
                || (codePoint >= 0x202a && codePoint <= 0x202e)
                || (codePoint >= 0x2066 && codePoint <= 0x206f);
    }
}
