import app.offline.friendhar.ImportFingerprint;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;

/** Independent behavior tests for streaming import fingerprints and safe names. */
public final class ImportFingerprintTest {
    private static int assertions;

    private interface Checked { void run() throws Exception; }

    private static void check(boolean value, String label) {
        assertions++;
        if (!value) throw new AssertionError(label);
    }

    private static void rejects(Checked work, String label) throws Exception {
        try {
            work.run();
        } catch (IllegalArgumentException expected) {
            check(true, label);
            return;
        }
        throw new AssertionError(label);
    }

    private static void testBasicHashAndKey() throws Exception {
        TrackingInputStream empty = new TrackingInputStream(new byte[0], 4);
        byte[] digest = ImportFingerprint.read(empty);
        check(!empty.closed, "read does not close caller stream");
        check(ImportFingerprint.key(digest).equals(
                "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855"),
                "empty SHA-256 key is lower-case hex");

        byte[] bytes = "分块输入-synthetic".getBytes(StandardCharsets.UTF_8);
        byte[] actual = ImportFingerprint.read(new TrackingInputStream(bytes, 3));
        MessageDigest expected = MessageDigest.getInstance("SHA-256");
        expected.update(bytes);
        check(ImportFingerprint.same(actual, expected.digest()), "chunked stream hashes correctly");
        check(ImportFingerprint.same(null, null), "same is null-safe for two nulls");
        check(!ImportFingerprint.same(null, actual), "same rejects one null");
        check(ImportFingerprint.same(new byte[0], new byte[0]), "same handles empty arrays");
    }

    private static void testZeroReadProgress() throws Exception {
        byte[] source = "zero-read-must-not-spin".getBytes(StandardCharsets.UTF_8);
        ZeroThenDataInputStream input = new ZeroThenDataInputStream(source);
        byte[] actual = ImportFingerprint.read(input);
        MessageDigest expected = MessageDigest.getInstance("SHA-256");
        expected.update(source);
        check(ImportFingerprint.same(actual, expected.digest()), "zero bulk reads still make progress");
        check(input.zeroReads == 2, "zero-read stream was advanced without spinning");
        check(input.singleByteReads == 2, "zero bulk read falls back to one byte");
        check(!input.closed, "zero-read input remains caller-owned");
    }

    private static void testLargeLazyStream() throws Exception {
        final long total = 5L * 1024L * 1024L + 123L;
        GeneratedInputStream input = new GeneratedInputStream(total);
        byte[] actual = ImportFingerprint.read(input);
        MessageDigest expected = MessageDigest.getInstance("SHA-256");
        byte[] block = new byte[8192];
        long position = 0;
        while (position < total) {
            int count = (int) Math.min(block.length, total - position);
            fill(block, count, position);
            expected.update(block, 0, count);
            position += count;
        }
        check(ImportFingerprint.same(actual, expected.digest()), "large generated stream hashes correctly");
        check(input.maxRequested <= 64 * 1024, "read buffer request never exceeds 64 KiB");
        check(input.readCalls > 1, "large input is consumed in chunks");
        check(!input.closed, "large input remains caller-owned");
    }

    private static void testFailuresAndCancellation() throws Exception {
        try {
            ImportFingerprint.read(new ThrowingInputStream());
            throw new AssertionError("IOException should propagate");
        } catch (IOException expected) {
            check(expected.getMessage().equals("synthetic read failure"), "IOException is not swallowed");
        }

        Thread.currentThread().interrupt();
        try {
            try {
                ImportFingerprint.read(new ByteArrayInputStream(new byte[] {1}));
                throw new AssertionError("pre-existing interruption should cancel");
            } catch (InterruptedIOException expected) {
                check(true, "pre-existing interruption cancels hashing");
            }
        } finally {
            Thread.interrupted();
        }

        InterruptAfterFirstReadInputStream interrupting = new InterruptAfterFirstReadInputStream();
        try {
            try {
                ImportFingerprint.read(interrupting);
                throw new AssertionError("mid-stream interruption should cancel");
            } catch (InterruptedIOException expected) {
                check(true, "mid-stream interruption cancels hashing");
            }
        } finally {
            Thread.interrupted();
        }
        check(!interrupting.closed, "canceled input remains caller-owned");
    }

    private static void testSourceIndependentFingerprints() throws Exception {
        byte[] sameContent = "same-content-synthetic".getBytes(StandardCharsets.UTF_8);
        byte[] first = ImportFingerprint.read(new ByteArrayInputStream(sameContent));
        byte[] second = ImportFingerprint.read(new ByteArrayInputStream(sameContent));
        String firstName = "capture-a.har";
        String secondName = "capture-b.har";
        check(!firstName.equals(secondName) && ImportFingerprint.same(first, second),
                "same content has same fingerprint across different source names");
        byte[] different = ImportFingerprint.read(new ByteArrayInputStream(
                "different-content".getBytes(StandardCharsets.UTF_8)));
        String sameName = "capture-a.har";
        check(firstName.equals(sameName) && !ImportFingerprint.same(first, different),
                "same source name with different content has different fingerprint");
        check(!ImportFingerprint.same(new byte[] {1}, new byte[] {1, 0}), "different digest lengths differ");
    }

    private static void testSafeNames() {
        check(ImportFingerprint.safeDisplayName(null).equals("所选文件"), "null name uses fixed fallback");
        check(ImportFingerprint.safeDisplayName("").equals("所选文件"), "empty name uses fixed fallback");
        check(ImportFingerprint.safeDisplayName(" \t\n\u202e").equals("所选文件"), "blank/control name uses fixed fallback");

        String chinese = "好友农场-第1份.har";
        check(ImportFingerprint.safeDisplayName(chinese).equals(chinese), "ordinary Chinese filename is preserved");
        check(ImportFingerprint.safeDisplayName("a\u0000b\n\u202Ec\u2028d\u2029") .equals("abcd"),
                "controls, line breaks, and bidi controls are removed");
        check(ImportFingerprint.safeDisplayName("content://not-a-fallback").equals("content://not-a-fallback"),
                "supplied display name is used without URI fallback logic");

        StringBuilder longName = new StringBuilder();
        for (int i = 0; i < 200; i++) longName.append("中");
        String bounded = ImportFingerprint.safeDisplayName(longName.toString());
        check(bounded.codePointCount(0, bounded.length()) == 160, "name is capped at 160 code points");
        check(ImportFingerprint.safeDisplayName("\ud800a\udc00").equals("a"),
                "unpaired surrogates are not displayed");
    }

    private static void testKeyValidation() throws Exception {
        byte[] digest = new byte[32];
        Arrays.fill(digest, (byte) 0xab);
        check(ImportFingerprint.key(digest).equals(
                "abababababababababababababababababababababababababababababababab"),
                "key preserves leading zero-width hex semantics");
        rejects(() -> ImportFingerprint.key(null), "null digest rejected");
        rejects(() -> ImportFingerprint.key(new byte[31]), "short digest rejected");
        rejects(() -> ImportFingerprint.key(new byte[33]), "long digest rejected");
    }

    public static void main(String[] args) throws Exception {
        testBasicHashAndKey();
        testZeroReadProgress();
        testLargeLazyStream();
        testFailuresAndCancellation();
        testSourceIndependentFingerprints();
        testSafeNames();
        testKeyValidation();
        System.out.println("PASS: " + assertions + " import fingerprint assertions; synthetic inputs only.");
    }

    private static void fill(byte[] target, int length, long position) {
        for (int i = 0; i < length; i++) {
            target[i] = (byte) ((position + i) * 31L + 7L);
        }
    }

    private static final class TrackingInputStream extends InputStream {
        private final byte[] data;
        private final int chunk;
        private int position;
        private boolean closed;

        TrackingInputStream(byte[] data, int chunk) {
            this.data = data;
            this.chunk = chunk;
        }

        @Override public int read(byte[] target, int offset, int length) {
            if (position == data.length) return -1;
            int count = Math.min(Math.min(length, chunk), data.length - position);
            System.arraycopy(data, position, target, offset, count);
            position += count;
            return count;
        }

        @Override public int read() {
            if (position == data.length) return -1;
            return data[position++] & 0xff;
        }

        @Override public void close() { closed = true; }
    }

    private static final class ZeroThenDataInputStream extends InputStream {
        private final byte[] data;
        private int position;
        private int zeroReads;
        private int singleByteReads;
        private boolean closed;

        ZeroThenDataInputStream(byte[] data) { this.data = data; }

        @Override public int read(byte[] target, int offset, int length) {
            if (zeroReads < 2) {
                zeroReads++;
                return 0;
            }
            if (position == data.length) return -1;
            int count = Math.min(Math.min(length, 4), data.length - position);
            System.arraycopy(data, position, target, offset, count);
            position += count;
            return count;
        }

        @Override public int read() {
            singleByteReads++;
            if (position == data.length) return -1;
            return data[position++] & 0xff;
        }

        @Override public void close() { closed = true; }
    }

    private static final class GeneratedInputStream extends InputStream {
        private final long total;
        private long position;
        private int maxRequested;
        private int readCalls;
        private boolean closed;

        GeneratedInputStream(long total) { this.total = total; }

        @Override public int read(byte[] target, int offset, int length) {
            readCalls++;
            maxRequested = Math.max(maxRequested, length);
            if (position == total) return -1;
            int count = (int) Math.min(Math.min((long) length, 8191L), total - position);
            fill(target, count, position);
            position += count;
            return count;
        }

        @Override public int read() {
            if (position == total) return -1;
            int value = (int) (((position * 31L) + 7L) & 0xff);
            position++;
            return value;
        }

        @Override public void close() { closed = true; }
    }

    private static final class ThrowingInputStream extends InputStream {
        @Override public int read(byte[] target, int offset, int length) throws IOException {
            throw new IOException("synthetic read failure");
        }

        @Override public int read() throws IOException {
            throw new IOException("synthetic read failure");
        }
    }

    private static final class InterruptAfterFirstReadInputStream extends InputStream {
        private boolean first = true;
        private boolean closed;

        @Override public int read(byte[] target, int offset, int length) {
            if (!first) return -1;
            first = false;
            target[offset] = 7;
            Thread.currentThread().interrupt();
            return 1;
        }

        @Override public int read() {
            if (!first) return -1;
            first = false;
            Thread.currentThread().interrupt();
            return 7;
        }

        @Override public void close() { closed = true; }
    }
}
