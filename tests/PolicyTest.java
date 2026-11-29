import app.offline.friendhar.Core;
import app.offline.friendhar.ImportText;
import app.offline.friendhar.ResultText;
import app.offline.friendhar.SecurityDisplay;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.io.Reader;
import java.io.StringReader;
import java.util.Arrays;

/** Behavior tests for share parsing, safe display and clipboard replacement ownership. */
public final class PolicyTest {
    private static int assertions;
    private interface Checked { void run() throws Exception; }
    private static void check(boolean value, String label) {
        assertions++;
        if (!value) throw new AssertionError(label);
    }
    private static void rejects(Checked work, String label) throws Exception {
        try { work.run(); } catch (IOException | IllegalArgumentException expected) { check(true, label); return; }
        throw new AssertionError(label);
    }
    private static void failure(ImportText.Failure reason, String value) throws Exception {
        try { ImportText.readSharedFile(new StringReader(value)); }
        catch (ImportText.InputException expected) { check(expected.reason == reason, "typed share failure"); return; }
        throw new AssertionError("expected typed share failure");
    }
    public static void main(String[] args) throws Exception {
        check(ImportText.normalize(null).isEmpty(), "null input safe");
        check(ImportText.normalize("").isEmpty(), "empty input safe");
        check(ImportText.normalize("\ufeff \n0801 ").equals("0801"), "leading BOM normalization");
        check(ImportText.classify(ImportText.normalize(" \ufeff{}")) != ImportText.Kind.HAR_JSON,
                "BOM after whitespace is not accepted");
        check(ImportText.classify("HTTPS://invalid.example/") == ImportText.Kind.URL, "case insensitive URL rejection");
        check(ImportText.classify("0x0801") == ImportText.Kind.HEX, "HEX recognized");
        ImportText.Parsed hex = ImportText.readSharedFile(new StringReader("\ufeff \n 0x08 01\n"));
        check(!hex.har && hex.result.messages.size() == 1, "shared HEX parsed with correct source");
        check(hex.result.diagnosis() == Core.Result.Diagnosis.NO_FRIENDPB_MESSAGES, "generic HEX diagnosis");
        check(!ResultText.explanation(hex.result, false).contains("没有 WSS"), "HEX not described as missing WSS");
        check(ResultText.title(hex.result, 0).equals("本次未提取到 GID"), "zero result is not called success");
        ImportText.Parsed har = ImportText.readSharedFile(new StringReader("\ufeff \n {\"log\":{\"entries\":[]}}"));
        check(har.har && har.result.connections == 0, "shared HAR parsed with correct source");
        check(har.result.diagnosis() == Core.Result.Diagnosis.NO_WSS_CONNECTION, "HAR diagnostic distinct");
        String credentialHar = "{\"log\":{\"entries\":[{\"request\":{\"url\":\"wss://invalid.example/?code=x\"}}]}}";
        byte[] invalidUtf8 = credentialHar.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        invalidUtf8[credentialHar.indexOf("code=x") + 5] = (byte) 0xff;
        rejects(() -> Core.readHar(ImportText.utf8Reader(new java.io.ByteArrayInputStream(invalidUtf8))),
                "file picker rejects invalid UTF-8 instead of changing credentials");
        rejects(() -> ImportText.readSharedFile(ImportText.utf8Reader(new java.io.ByteArrayInputStream(invalidUtf8))),
                "share rejects the same invalid UTF-8");
        check(ImportText.readSharedFile(ImportText.utf8Reader(new java.io.ByteArrayInputStream(
                "\ufeff{\"log\":{\"entries\":[]}}".getBytes(java.nio.charset.StandardCharsets.UTF_8)))).har,
                "valid UTF-8 BOM file accepted");
        failure(ImportText.Failure.EMPTY, "\ufeff \n\t");
        failure(ImportText.Failure.URL, "HTTPS://invalid.example/synthetic-only");
        rejects(() -> ImportText.readSharedFile(new StringReader(" \ufeff{\"log\":{\"entries\":[]}}")), "misplaced BOM rejected");
        rejects(() -> ImportText.readSharedFile(new StringReader("\ufeff\ufeff{\"log\":{\"entries\":[]}}")), "double BOM rejected");
        rejects(() -> ImportText.readSharedFile(new StringReader("080")), "odd HEX file rejected");
        rejects(() -> ImportText.readSharedFile(new StringReader("arbitrary text")), "plain text is never guessed as GID");
        int limit = ImportText.MAX_SHARED_TEXT_CHARS;
        char[] exact = new char[limit];
        Arrays.fill(exact, ' '); exact[0] = '0'; exact[1] = '8'; exact[2] = '0'; exact[3] = '1';
        check(ImportText.readSharedFile(new StringReader(new String(exact))).result.messages.size() == 1, "exact shared text bound accepted");
        failure(ImportText.Failure.TEXT_TOO_LARGE, new String(exact) + " ");
        char[] leading = new char[limit]; Arrays.fill(leading, ' ');
        failure(ImportText.Failure.TEXT_TOO_LARGE, new String(leading) + "0801");
        // Generate large irrelevant HTTP metadata lazily: HAR must remain streaming and bypass HEX text cap.
        Reader streaming = new Reader() {
            final String prefix = "{\"log\":{\"entries\":[],\"comment\":\"";
            final String suffix = "\"}}";
            final long total = prefix.length() + (long) limit + 4096 + suffix.length();
            long position;
            public int read(char[] target, int start, int length) {
                if (position == total) return -1;
                int count = (int) Math.min(length, total - position);
                for (int i = 0; i < count; i++, position++) {
                    target[start + i] = position < prefix.length() ? prefix.charAt((int) position)
                            : position < total - suffix.length() ? 'x'
                            : suffix.charAt((int) (position - total + suffix.length()));
                }
                return count;
            }
            public void close() { }
        };
        check(ImportText.readSharedFile(streaming).har, "large HAR stays streaming");
        Thread.currentThread().interrupt();
        try {
            try { ImportText.readSharedFile(new StringReader("0801")); throw new AssertionError("cancel expected"); }
            catch (InterruptedIOException expected) { check(true, "shared parse honors cancellation"); }
        } finally { Thread.interrupted(); }
        String marker = "synthetic-marker";
        byte[] digest = SecurityDisplay.fingerprint("demo+凭证");
        check(SecurityDisplay.ownsClipboard(marker, digest, marker, "demo+凭证"), "original clipboard owned");
        check(!SecurityDisplay.ownsClipboard(marker, digest, "another-marker", "demo+凭证"), "new clipboard marker protected");
        check(!SecurityDisplay.ownsClipboard(marker, digest, marker, "replacement"), "replacement retaining label protected");
        check(!SecurityDisplay.ownsClipboard(marker, digest, null, "demo+凭证"), "null clipboard label protected");
        check(!SecurityDisplay.ownsClipboard(marker, digest, marker, null), "URI-only clipboard protected");
        check(!SecurityDisplay.ownsClipboard(marker, digest, marker, new String(new char[8193])), "oversized replacement protected");
        check(SecurityDisplay.maskedCode("a").equals(SecurityDisplay.maskedCode("long-synthetic-secret")), "mask has no credential length");
        check(!ResultText.codeStatus(har.result, true).contains("synthetic-only"), "safe aggregate code status");
        System.out.println("PASS: " + assertions + " share/display/clipboard policy assertions; synthetic inputs only.");
    }
}
