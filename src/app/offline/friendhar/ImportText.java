package app.offline.friendhar;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.io.PushbackReader;
import java.io.Reader;

/** Shared text policy. HAR stays streaming; shared HEX/text has a bounded buffer. */
public final class ImportText {
    public static final int MAX_SHARED_TEXT_CHARS = 2 * 1024 * 1024;
    public enum Kind { EMPTY, HAR_JSON, HEX, URL }
    public enum Failure { EMPTY, URL, TEXT_TOO_LARGE }

    public static final class InputException extends IOException {
        public final Failure reason;
        InputException(Failure reason) { super("Shared input: " + reason.name()); this.reason = reason; }
    }

    public static final class Parsed {
        public final Core.Result result;
        public final boolean har;
        Parsed(Core.Result result, boolean har) { this.result = result; this.har = har; }
    }

    private ImportText() { }

    public static String normalize(String value) {
        if (value == null || value.isEmpty()) return "";
        String normalized = value.charAt(0) == '\ufeff' ? value.substring(1) : value;
        return normalized.trim();
    }

    public static Kind classify(String normalized) {
        if (normalized == null || normalized.isEmpty()) return Kind.EMPTY;
        if (normalized.startsWith("{")) return Kind.HAR_JSON;
        if (normalized.regionMatches(true, 0, "http://", 0, 7)
                || normalized.regionMatches(true, 0, "https://", 0, 8)) return Kind.URL;
        return Kind.HEX;
    }

    public static Reader utf8Reader(java.io.InputStream input) {
        return new java.io.InputStreamReader(input, java.nio.charset.StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
                .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT));
    }

    /** The caller owns the reader and its URI grant. No URL fetching or metadata lookup. */
    public static Parsed readSharedFile(Reader source) throws IOException {
        PushbackReader reader = new PushbackReader(source, 1);
        int c = reader.read();
        if (c == '\ufeff') c = reader.read();
        long prefix = 0;
        while (c == ' ' || c == '\n' || c == '\r' || c == '\t') {
            if ((++prefix & 4095) == 0) checkCancelled();
            c = reader.read();
        }
        if (c < 0) throw new InputException(Failure.EMPTY);
        reader.unread(c);
        if (c == '{') return new Parsed(Core.readHar(reader), true);
        if (prefix > MAX_SHARED_TEXT_CHARS) throw new InputException(Failure.TEXT_TOO_LARGE);
        StringBuilder text = new StringBuilder();
        char[] buffer = new char[8192];
        int count;
        while ((count = reader.read(buffer)) != -1) {
            checkCancelled();
            if (prefix + text.length() + count > MAX_SHARED_TEXT_CHARS)
                throw new InputException(Failure.TEXT_TOO_LARGE);
            text.append(buffer, 0, count);
        }
        String normalized = text.toString().trim();
        Kind kind = classify(normalized);
        if (kind == Kind.EMPTY) throw new InputException(Failure.EMPTY);
        if (kind == Kind.URL) throw new InputException(Failure.URL);
        return new Parsed(Core.readHex(normalized), false);
    }

    private static void checkCancelled() throws InterruptedIOException {
        if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException("Import cancelled");
    }
}
