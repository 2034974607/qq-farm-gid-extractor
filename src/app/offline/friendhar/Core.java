package app.offline.friendhar;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.io.Reader;
import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Offline, Android-independent parsing. No logging or network operations. */
public final class Core {
    private Core() { }

    public static final int MAX_FRAME_BYTES = 16 * 1024 * 1024;
    public static final int MAX_RETAINED_BYTES = 64 * 1024 * 1024;
    private static final int MAX_MESSAGES = 200000;
    private static final int MAX_TARGETS = 100000;
    private static final int MAX_FRIENDS = 200000;
    private static final int MAX_FIELDS = 100000;
    private static final int MAX_JSON_DEPTH = 64;
    private static final int MAX_TREE_DEPTH = 16;
    private static final int MAX_WARNINGS = 64;
    private static final int MAX_DESCRIPTION = 8 * 1024 * 1024;
    private static final int MAX_SERVICE_BYTES = 1024;
    private static final int MAX_METHOD_BYTES = 256;
    private static final int MAX_WSS_CODE_CHARS = 8192;
    private static final int MAX_QUERY_KEY_CHARS = 128;
    private static final int MAX_CODE_RAW_CHARS = MAX_WSS_CODE_CHARS * 9;
    private static final int MAX_QUERY_KEY_RAW_CHARS = MAX_QUERY_KEY_CHARS * 3;
    private static final int MAX_HAR_TIMESTAMP_CHARS = 128;
    private static final BigInteger MIN_ID = BigInteger.valueOf(10000);
    private static final BigInteger MAX_ID = new BigInteger("4000000000");

    /** Parser-generated format errors use fixed messages and never retain input text. */
    public enum HarFormatReason {
        JSON_SYNTAX, MISSING_LOG, MISSING_ENTRIES, INVALID_STRUCTURE
    }

    public static final class HarFormatException extends IOException {
        public final HarFormatReason reason;
        private HarFormatException(HarFormatReason reason) {
            super(reason == HarFormatReason.MISSING_LOG ? "HAR log object is missing"
                    : reason == HarFormatReason.MISSING_ENTRIES ? "HAR entries array is missing"
                    : reason == HarFormatReason.INVALID_STRUCTURE ? "Invalid HAR structure"
                    : "Invalid HAR JSON; check that the complete file was selected");
            this.reason = reason;
        }
    }

    public static final class Result {
        public enum Diagnosis {
            NO_WSS_CONNECTION,
            NO_WEBSOCKET_FRAMES,
            NO_VALID_BINARY_FRAMES,
            NO_VALID_PROTOBUF_FRAMES,
            NO_FRIENDPB_MESSAGES,
            NO_SUPPORTED_FRIEND_RESPONSE,
            MALFORMED_FRIEND_MESSAGES,
            MALFORMED_FRIEND_RECORDS,
            EMPTY_FRIEND_RESPONSE,
            FRIENDS_FOUND,
            FRIENDS_FOUND_WITH_SKIPS
        }

        // For HAR these count WSS entries only. For HEX they describe the one manual message.
        // decoded means an accepted binary payload decoded from Base64, not valid Protobuf.
        // malformed is the legacy combined count of bad frames and bad friend-message groups.
        public int connections, scanned, decoded, malformed;
        public int invalidBinaryFrames, protobufMessages, invalidProtobufFrames;
        public int friendServiceMessages, supportedFriendResponses, unsupportedFriendMessages;
        // validFriendResponses counts supported envelopes with a parseable body, even if records fail.
        public int validFriendResponses, candidateFriendRecords;
        public int malformedFriendHeaders, malformedFriendResponses, malformedFriendRecords;
        public List<Message> messages = new ArrayList<Message>();
        public List<Friend> friends = new ArrayList<Friend>();
        public List<String> warnings = new ArrayList<String>();
        public String latestWssCode = "", latestWssTimestamp = "";
        public int latestWssEntryIndex = -1, latestWssConnection = 0;
        public boolean latestWssTimeOrdered = false;

        public Diagnosis diagnosis() {
            if (connections == 0) return Diagnosis.NO_WSS_CONNECTION;
            if (scanned == 0) return Diagnosis.NO_WEBSOCKET_FRAMES;
            if (decoded == 0) return Diagnosis.NO_VALID_BINARY_FRAMES;
            if (protobufMessages == 0) return Diagnosis.NO_VALID_PROTOBUF_FRAMES;
            if (friendServiceMessages == 0) return Diagnosis.NO_FRIENDPB_MESSAGES;
            if (!friends.isEmpty()) {
                return invalidBinaryFrames > 0 || invalidProtobufFrames > 0 || malformedFriendHeaders > 0
                        || malformedFriendResponses > 0 || malformedFriendRecords > 0
                        ? Diagnosis.FRIENDS_FOUND_WITH_SKIPS : Diagnosis.FRIENDS_FOUND;
            }
            if (malformedFriendHeaders > 0 || malformedFriendResponses > 0)
                return Diagnosis.MALFORMED_FRIEND_MESSAGES;
            if (malformedFriendRecords > 0) return Diagnosis.MALFORMED_FRIEND_RECORDS;
            if (supportedFriendResponses == 0) return Diagnosis.NO_SUPPORTED_FRIEND_RESPONSE;
            return Diagnosis.EMPTY_FRIEND_RESPONSE;
        }
    }

    public static final class Message {
        public int connection, entryIndex, messageIndex, flow = -1, type;
        public String timestamp = "", service = "", method = "", sequence = "";
        public byte[] raw = new byte[0];
        public List<Friend> friends = new ArrayList<Friend>();
    }

    public static final class Friend {
        public String id = "", nickname = "";
        public BigInteger level = BigInteger.ZERO;
        public int connection, entryIndex, messageIndex;
        public String method = "", timestamp = "";
    }

    public static Result readHar(Reader reader) throws IOException {
        if (reader == null) throw new IllegalArgumentException("Reader is required");
        cancelled();
        return new Har(reader).read();
    }

    public static Result readHex(String input) throws IOException {
        cancelled();
        byte[] raw = decodeHex(input);
        Result result = new Result();
        Message message = new Message();
        message.connection = 1;
        message.raw = raw;
        Budget budget = new Budget();
        List<Field> fields = parse(raw, 0, raw.length, budget);
        inspect(message, fields, budget, result);
        result.connections = 1;
        result.scanned = 1;
        result.decoded = 1;
        result.protobufMessages = 1;
        result.messages.add(message);
        result.friends.addAll(message.friends);
        if (!friendService(message.service)) {
            warning(result, "通用 Protobuf 消息：未匹配已验证的好友服务。");
        }
        return result;
    }

    public static byte[] decodeHex(String text) {
        if (text == null) throw new IllegalArgumentException("HEX text is required");
        // Count actual hexadecimal digits before allocating; arbitrarily long whitespace is harmless.
        int digits = 0;
        boolean tokenStart = true;
        for (int i = 0; i < text.length(); i++) {
            if ((i & 4095) == 0 && Thread.currentThread().isInterrupted()) {
                throw new IllegalArgumentException("HEX parsing cancelled");
            }
            char c = text.charAt(i);
            if (hexSpace(c)) { tokenStart = true; continue; }
            if (tokenStart && c == '0' && i + 1 < text.length()
                    && (text.charAt(i + 1) == 'x' || text.charAt(i + 1) == 'X')) {
                i++;
                if (i + 1 >= text.length() || nibble(text.charAt(i + 1)) < 0) {
                    throw new IllegalArgumentException("HEX prefix must be followed by digits");
                }
                tokenStart = false;
                continue;
            }
            if (nibble(c) < 0) throw new IllegalArgumentException("Invalid HEX character");
            tokenStart = false;
            if (++digits > MAX_FRAME_BYTES * 2) throw new IllegalArgumentException("HEX exceeds 16 MiB; split the input");
        }
        if ((digits & 1) != 0) throw new IllegalArgumentException("HEX requires an even digit count");
        if (digits == 0) throw new IllegalArgumentException("HEX input is empty");
        byte[] result = new byte[digits / 2];
        int high = -1, out = 0;
        tokenStart = true;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (hexSpace(c)) { tokenStart = true; continue; }
            if (tokenStart && c == '0' && i + 1 < text.length()
                    && (text.charAt(i + 1) == 'x' || text.charAt(i + 1) == 'X')) {
                i++; tokenStart = false; continue;
            }
            int n = nibble(c);
            if (high < 0) high = n;
            else { result[out++] = (byte) ((high << 4) | n); high = -1; }
            tokenStart = false;
        }
        return result;
    }

    public static String hex(byte[] raw) {
        if (raw == null) throw new IllegalArgumentException("Bytes are required");
        if (raw.length > MAX_FRAME_BYTES) throw new IllegalArgumentException("Frame exceeds 16 MiB");
        char[] out = new char[raw.length * 2];
        final char[] alphabet = "0123456789ABCDEF".toCharArray();
        for (int i = 0; i < raw.length; i++) {
            int b = raw[i] & 255;
            out[i * 2] = alphabet[b >>> 4];
            out[i * 2 + 1] = alphabet[b & 15];
        }
        return new String(out);
    }

    public static String describe(byte[] raw, boolean tree) throws IOException {
        if (raw == null) throw new IllegalArgumentException("Bytes are required");
        if (raw.length > MAX_FRAME_BYTES) throw new IOException("Frame exceeds 16 MiB");
        cancelled();
        StringBuilder out = new StringBuilder();
        List<Field> fields = parse(raw, 0, raw.length, new Budget());
        if (fields.isEmpty()) return "(empty protobuf)\n";
        describeFields(raw, fields, tree, 0, new Budget(), out);
        return out.toString();
    }

    public static List<Friend> uniqueFriends(List<Friend> source) {
        if (source == null) throw new IllegalArgumentException("Friend list is required");
        Map<String, Friend> latest = new LinkedHashMap<String, Friend>();
        for (Friend friend : source) {
            if (friend == null) throw new IllegalArgumentException("Null friend");
            latest.put(friend.id, friend);
        }
        List<Friend> result = new ArrayList<Friend>(latest.values());
        Collections.sort(result, new Comparator<Friend>() {
            @Override public int compare(Friend a, Friend b) {
                int level = b.level.compareTo(a.level);
                return level != 0 ? level : a.id.compareTo(b.id);
            }
        });
        return result;
    }

    public static String friendIds(List<Friend> source, String separator, int limit) {
        if (source == null || separator == null) throw new IllegalArgumentException("List and separator are required");
        StringBuilder out = new StringBuilder();
        int count = limit <= 0 ? source.size() : Math.min(limit, source.size());
        for (int i = 0; i < count; i++) {
            if (i > 0) out.append(separator);
            out.append(source.get(i).id);
        }
        return out.toString();
    }

    private static boolean hexSpace(char c) {
        return c == ' ' || c == '\t' || c == '\r' || c == '\n' || c == '\f';
    }

    private static int nibble(char c) {
        if (c >= '0' && c <= '9') return c - '0';
        if (c >= 'A' && c <= 'F') return c - 'A' + 10;
        if (c >= 'a' && c <= 'f') return c - 'a' + 10;
        return -1;
    }

    private static void cancelled() throws InterruptedIOException {
        if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException("Import cancelled");
    }

    private static void warning(Result result, String text) {
        if (result.warnings.size() < MAX_WARNINGS) result.warnings.add(text);
    }

    private static boolean friendService(String service) {
        // Scan in place: split() on an adversarial dotted string allocates many objects.
        int start = 0;
        for (int end = 0; end <= service.length(); end++) {
            if (end == service.length() || service.charAt(end) == '.') {
                if (end - start == 8 && service.regionMatches(start, "friendpb", 0, 8)) return true;
                start = end + 1;
            }
        }
        return false;
    }

    private static final class Budget {
        int fields;
        void field() throws IOException {
            if ((++fields & 1023) == 0) cancelled();
            if (fields > MAX_FIELDS) throw new LimitException("Protobuf field limit exceeded; split the message");
        }
    }

    private static final class Field {
        int number, wire, offset, start, length;
        BigInteger value;
    }

    private static final class Cursor {
        final byte[] bytes;
        final int end;
        int pos;
        Cursor(byte[] bytes, int start, int end) { this.bytes = bytes; this.pos = start; this.end = end; }
        BigInteger varint() throws IOException {
            BigInteger value = BigInteger.ZERO;
            for (int i = 0; i < 10; i++) {
                if (pos >= end) throw new IOException("Truncated Protobuf varint");
                int b = bytes[pos++] & 255;
                if (i == 9 && (b & 254) != 0) throw new IOException("Protobuf varint exceeds uint64");
                value = value.or(BigInteger.valueOf(b & 127).shiftLeft(i * 7));
                if ((b & 128) == 0) return value;
            }
            throw new IOException("Unterminated Protobuf varint");
        }
        void require(int count) throws IOException {
            if (count < 0 || count > end - pos) throw new IOException("Truncated Protobuf field");
        }
    }

    private static List<Field> parse(byte[] raw, int start, int end, Budget budget) throws IOException {
        if (start < 0 || end < start || end > raw.length) throw new IOException("Invalid Protobuf bounds");
        Cursor c = new Cursor(raw, start, end);
        List<Field> fields = new ArrayList<Field>();
        while (c.pos < end) {
            budget.field();
            Field f = new Field();
            f.offset = c.pos;
            BigInteger tag = c.varint();
            if (tag.bitLength() > 32) throw new IOException("Invalid Protobuf tag");
            long key = tag.longValue();
            long number = key >>> 3;
            if (number == 0 || number > 536870911L) throw new IOException("Invalid Protobuf field number");
            f.number = (int) number;
            f.wire = (int) (key & 7);
            if (f.wire == 0) f.value = c.varint();
            else if (f.wire == 1 || f.wire == 5) {
                f.length = f.wire == 1 ? 8 : 4;
                c.require(f.length);
                f.start = c.pos;
                c.pos += f.length;
            } else if (f.wire == 2) {
                BigInteger length = c.varint();
                if (length.bitLength() > 31) throw new IOException("Protobuf length exceeds bounds");
                f.length = length.intValue();
                c.require(f.length);
                f.start = c.pos;
                c.pos += f.length;
            } else throw new IOException("Unsupported Protobuf wire type");
            fields.add(f);
        }
        return fields;
    }

    private static String utf8(byte[] raw, Field field) throws IOException {
        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(raw, field.start, field.length)).toString();
        } catch (CharacterCodingException e) {
            throw new IOException("Invalid UTF-8 in verified field");
        }
    }

    private static Field singular(List<Field> fields, int number, int wire) throws IOException {
        Field result = null;
        for (Field f : fields) if (f.number == number) {
            if (f.wire != wire || result != null) throw new IOException("Ambiguous or mistyped envelope field");
            result = f;
        }
        return result;
    }

    private static void inspect(Message message, List<Field> outer, Budget budget, Result result) throws IOException {
        Field header = null;
        // Generic protobuf is not required to follow the friend envelope schema.
        for (Field f : outer) if (f.number == 1) {
            if (f.wire != 2 || header != null) return;
            header = f;
        }
        if (header == null) return;
        List<Field> h;
        try {
            h = parse(message.raw, header.start, header.start + header.length, budget);
            Field service = singular(h, 1, 2);
            if (service == null) return;
            if (service.length > MAX_SERVICE_BYTES) throw new LimitException("Service metadata exceeds 1024 bytes; check the input message");
            message.service = utf8(message.raw, service);
        } catch (LimitException e) { throw e; }
        catch (InterruptedIOException e) { throw e; }
        catch (IOException e) {
            // A generic field1 byte string need not be a message header.
            return;
        }
        boolean targetService = friendService(message.service);
        boolean supportedResponse = false;
        if (targetService) result.friendServiceMessages++;
        try {
            Field method = singular(h, 2, 2);
            Field type = singular(h, 3, 0);
            Field sequence = singular(h, 4, 0);
            if (method != null) {
                if (method.length > MAX_METHOD_BYTES) throw new LimitException("Method metadata exceeds 256 bytes; check the input message");
                message.method = utf8(message.raw, method);
            }
            if (type != null && type.value.bitLength() < 31) {
                int t = type.value.intValue();
                message.type = t >= 1 && t <= 3 ? t : 0;
            }
            if (sequence != null) message.sequence = sequence.value.toString();
            if (!targetService) return;
            if (message.type != 2 || !(message.method.equals("SyncAll") || message.method.equals("GetGameFriends"))) {
                result.unsupportedFriendMessages++;
                if (message.type == 2) warning(result, "好友服务包含未支持的方法；已保留原始消息。");
                return;
            }
            supportedResponse = true;
            result.supportedFriendResponses++;
            Field body = singular(outer, 2, 2);
            if (body == null) throw new IOException("Missing friend response body");
            List<Field> bodyFields = parse(message.raw, body.start, body.start + body.length, budget);
            result.validFriendResponses++;
            int badRecords = 0;
            for (Field record : bodyFields) {
                if (record.number != 1) continue;
                result.candidateFriendRecords++;
                if (record.wire != 2) { badRecords++; continue; }
                try {
                    List<Field> fields = parse(message.raw, record.start, record.start + record.length, budget);
                    Field id = singular(fields, 1, 0);
                    Field nickname = singular(fields, 3, 2);
                    Field level = singular(fields, 6, 0);
                    if (id == null || nickname == null || level == null || id.value.compareTo(MIN_ID) < 0
                            || id.value.compareTo(MAX_ID) > 0) {
                        badRecords++; continue;
                    }
                    Friend friend = new Friend();
                    friend.id = id.value.toString();
                    friend.nickname = utf8(message.raw, nickname);
                    friend.level = level.value;
                    friend.connection = message.connection;
                    friend.entryIndex = message.entryIndex;
                    friend.messageIndex = message.messageIndex;
                    friend.method = message.method;
                    friend.timestamp = message.timestamp;
                    if (message.friends.size() >= MAX_FRIENDS) throw new LimitException("Friend limit exceeded; split the HAR");
                    message.friends.add(friend);
                } catch (LimitException e) { throw e; }
                catch (InterruptedIOException e) { throw e; }
                catch (IOException e) { badRecords++; }
            }
            if (badRecords > 0) {
                result.malformedFriendRecords += badRecords;
                result.malformed++;
                warning(result, "已跳过不符合已验证规则的好友记录；其他有效记录已保留。");
            }
        } catch (LimitException e) { throw e; }
        catch (InterruptedIOException e) { throw e; }
        catch (IOException e) {
            if (targetService) {
                if (supportedResponse) result.malformedFriendResponses++;
                else result.malformedFriendHeaders++;
                result.malformed++;
                warning(result, "好友消息结构无效；原始消息已保留。");
            }
        }
    }

    private static final class LimitException extends IOException {
        LimitException(String message) { super(message); }
    }

    private static void describeFields(byte[] raw, List<Field> fields, boolean tree, int depth,
                                      Budget budget, StringBuilder out) throws IOException {
        for (Field f : fields) {
            budget.field();
            for (int i = 0; i < depth; i++) out.append("  ");
            out.append('@').append(f.offset).append(" field ").append(f.number).append(" wire ").append(f.wire);
            if (f.wire == 0) out.append(" uint64=").append(f.value);
            else if (f.wire == 1 || f.wire == 5) {
                BigInteger n = BigInteger.ZERO;
                for (int i = f.length - 1; i >= 0; i--) n = n.shiftLeft(8).or(BigInteger.valueOf(raw[f.start + i] & 255));
                out.append(" fixed").append(f.length * 8).append('=').append(n);
            } else {
                out.append(" length=").append(f.length).append(" bytes=");
                int preview = Math.min(f.length, 64);
                for (int i = 0; i < preview; i++) {
                    int n = raw[f.start + i] & 255;
                    out.append("0123456789ABCDEF".charAt(n >>> 4));
                    out.append("0123456789ABCDEF".charAt(n & 15));
                }
                if (preview < f.length) out.append("… [preview; use full HEX for all bytes]");
                // Decode only bounded strings, so a single opaque field cannot create a huge preview.
                if (f.length <= 2048) {
                    try {
                        String text = utf8(raw, f);
                        out.append(" utf8=\"");
                        appendEscaped(out, text, 256);
                        out.append('"');
                    } catch (IOException ignored) { /* binary bytes */ }
                }
            }
            out.append('\n');
            if (tree && f.wire == 2 && f.length > 0) {
                if (depth >= MAX_TREE_DEPTH) {
                    for (int i = 0; i <= depth; i++) out.append("  ");
                    out.append("[unconfirmed nesting: depth limit reached]\n");
                } else {
                    List<Field> nested = null;
                    try { nested = parse(raw, f.start, f.start + f.length, budget); }
                    catch (LimitException e) { throw e; }
                    catch (InterruptedIOException e) { throw e; }
                    catch (IOException ignored) { /* opaque bytes, not a nested message */ }
                    if (nested != null && !nested.isEmpty()) {
                        for (int i = 0; i <= depth; i++) out.append("  ");
                        out.append("[unconfirmed heuristic nesting]\n");
                        describeFields(raw, nested, true, depth + 1, budget, out);
                    }
                }
            }
            if (out.length() > MAX_DESCRIPTION) throw new IOException("Description limit exceeded; inspect a smaller message or use full HEX");
        }
    }

    private static void appendEscaped(StringBuilder out, String text, int limit) {
        int count = Math.min(text.length(), limit);
        for (int i = 0; i < count; i++) {
            char c = text.charAt(i);
            if (c == '\\' || c == '"') out.append('\\').append(c);
            else if (c == '\n') out.append("\\n");
            else if (c == '\r') out.append("\\r");
            else if (c == '\t') out.append("\\t");
            else if (c < 32 || c == 127) out.append('?');
            else out.append(c);
        }
        if (count < text.length()) out.append("…");
    }

    private interface StringSink { void accept(char c) throws IOException; }

    /** Strict JSON lexer; skipped strings are validated without being retained. */
    private static final class Json {
        final Reader reader;
        int look = -2, consumed;
        boolean bomConsumed;
        Json(Reader reader) { this.reader = reader instanceof BufferedReader ? reader : new BufferedReader(reader, 8192); }
        int peek() throws IOException { if (look == -2) look = reader.read(); return look; }
        int take() throws IOException {
            int c = peek(); look = -2;
            if ((++consumed & 4095) == 0) cancelled();
            return c;
        }
        void ws() throws IOException {
            if (!bomConsumed && consumed == 0) {
                bomConsumed = true;
                if (peek() == '\ufeff') take();
            }
            while (peek() == ' ' || peek() == '\n' || peek() == '\r' || peek() == '\t') take();
        }
        void expect(char c) throws IOException { ws(); if (take() != c) throw error(); }
        boolean end(char c) throws IOException { ws(); if (peek() == c) { take(); return true; } return false; }
        HarFormatException error() { return new HarFormatException(HarFormatReason.JSON_SYNTAX); }
        String string(final int cap) throws IOException {
            final StringBuilder out = new StringBuilder();
            string(new StringSink() {
                @Override public void accept(char c) throws IOException {
                    if (out.length() >= cap) throw new LimitException("HAR metadata too long; check the input file");
                    out.append(c);
                }
            });
            return out.toString();
        }
        void string(StringSink sink) throws IOException {
            expect('"');
            while (true) {
                int c = take();
                if (c == '"') return;
                if (c < 32) throw error();
                if (c == '\\') {
                    c = take();
                    switch (c) {
                        case '"': case '\\': case '/': break;
                        case 'b': c = '\b'; break;
                        case 'f': c = '\f'; break;
                        case 'n': c = '\n'; break;
                        case 'r': c = '\r'; break;
                        case 't': c = '\t'; break;
                        case 'u':
                            c = 0;
                            for (int i = 0; i < 4; i++) {
                                int h = nibble((char) take());
                                if (h < 0) throw error();
                                c = (c << 4) | h;
                            }
                            break;
                        default: throw error();
                    }
                }
                if (sink != null) sink.accept((char) c);
            }
        }
        String number() throws IOException {
            ws();
            StringBuilder out = new StringBuilder();
            if (peek() == '-') out.append((char) take());
            if (peek() == '0') out.append((char) take());
            else {
                if (peek() < '1' || peek() > '9') throw error();
                while (peek() >= '0' && peek() <= '9') appendNumber(out);
            }
            if (peek() == '.') {
                out.append((char) take());
                if (peek() < '0' || peek() > '9') throw error();
                while (peek() >= '0' && peek() <= '9') appendNumber(out);
            }
            if (peek() == 'e' || peek() == 'E') {
                out.append((char) take());
                if (peek() == '+' || peek() == '-') out.append((char) take());
                if (peek() < '0' || peek() > '9') throw error();
                while (peek() >= '0' && peek() <= '9') appendNumber(out);
            }
            return out.toString();
        }
        void appendNumber(StringBuilder out) throws IOException {
            if (out.length() >= 256) throw new LimitException("JSON number too long");
            out.append((char) take());
        }
        String scalar(int cap) throws IOException {
            ws();
            if (peek() == '"') return string(cap);
            if (peek() == '-' || (peek() >= '0' && peek() <= '9')) return number();
            skip(0); return "";
        }
        void skip(int depth) throws IOException {
            if (depth > MAX_JSON_DEPTH) throw new LimitException("JSON nesting limit exceeded");
            ws(); int c = peek();
            if (c == '"') { string((StringSink) null); return; }
            if (c == '{') {
                take(); if (end('}')) return;
                do { string((StringSink) null); expect(':'); skip(depth + 1); if (end('}')) return; expect(','); } while (true);
            }
            if (c == '[') {
                take(); if (end(']')) return;
                do { skip(depth + 1); if (end(']')) return; expect(','); } while (true);
            }
            if (c == 't') { literal("true"); return; }
            if (c == 'f') { literal("false"); return; }
            if (c == 'n') { literal("null"); return; }
            if (c == '-' || (c >= '0' && c <= '9')) { number(); return; }
            throw error();
        }
        void literal(String text) throws IOException { for (int i = 0; i < text.length(); i++) if (take() != text.charAt(i)) throw error(); }
        String key() throws IOException { String key = string(1024); expect(':'); return key; }
        boolean next() throws IOException { if (end('}')) return false; expect(','); return true; }
    }

    /** Base64 decoding consumes JSON string characters directly, never an encoded-body String. */
    private static final class Base64Sink implements StringSink {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        final int[] q = new int[4];
        int count;
        boolean finished, invalid;
        @Override public void accept(char c) {
            if (invalid) return;
            if (finished) { fail(); return; }
            int n = base64(c);
            if (n < 0 && c != '=') { fail(); return; }
            q[count++] = c == '=' ? -1 : n;
            if (count != 4) return;
            count = 0;
            if (q[0] < 0 || q[1] < 0 || (q[2] < 0 && q[3] >= 0)) { fail(); return; }
            if (q[2] < 0 && (q[1] & 15) != 0) { fail(); return; }
            if (q[3] < 0 && q[2] >= 0 && (q[2] & 3) != 0) { fail(); return; }
            put((q[0] << 2) | (q[1] >>> 4));
            if (q[2] >= 0) put((q[1] << 4) | (q[2] >>> 2));
            if (q[3] >= 0) put((q[2] << 6) | q[3]);
            if (q[2] < 0 || q[3] < 0) finished = true;
        }
        void put(int b) {
            if (invalid) return;
            if (out.size() >= MAX_FRAME_BYTES) { fail(); return; }
            out.write(b);
        }
        void fail() { invalid = true; out = null; }
        byte[] bytes() { return invalid || count != 0 ? null : out.toByteArray(); }
        static int base64(char c) {
            if (c >= 'A' && c <= 'Z') return c - 'A';
            if (c >= 'a' && c <= 'z') return c - 'a' + 26;
            if (c >= '0' && c <= '9') return c - '0' + 52;
            if (c == '+') return 62;
            if (c == '/') return 63;
            return -1;
        }
    }

    private static String decodeQueryComponent(String raw, int maxChars) {
        if (raw.length() > maxChars * 9) return null;
        StringBuilder out = new StringBuilder(Math.min(raw.length(), maxChars));
        for (int i = 0; i < raw.length();) {
            char c = raw.charAt(i);
            if (c == '%') {
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                while (i < raw.length() && raw.charAt(i) == '%') {
                    if (i + 2 >= raw.length()) return null;
                    int hi = nibble(raw.charAt(i + 1)), lo = nibble(raw.charAt(i + 2));
                    if (hi < 0 || lo < 0) return null;
                    bytes.write((hi << 4) | lo);
                    i += 3;
                }
                String decoded;
                try {
                    decoded = StandardCharsets.UTF_8.newDecoder()
                            .onMalformedInput(CodingErrorAction.REPORT)
                            .onUnmappableCharacter(CodingErrorAction.REPORT)
                            .decode(ByteBuffer.wrap(bytes.toByteArray())).toString();
                } catch (CharacterCodingException e) { return null; }
                if (out.length() + decoded.length() > maxChars) return null;
                out.append(decoded);
            } else {
                if (Character.isHighSurrogate(c)) {
                    if (i + 1 >= raw.length() || !Character.isLowSurrogate(raw.charAt(i + 1))) return null;
                    if (out.length() + 2 > maxChars) return null;
                    out.append(c).append(raw.charAt(i + 1));
                    i += 2;
                } else {
                    if (Character.isLowSurrogate(c) || out.length() >= maxChars) return null;
                    out.append(c);
                    i++;
                }
            }
        }
        return out.toString();
    }

    /** Consumes a URL once and retains only a bounded candidate code, never the URL or other parameters. */
    private static final class UrlQuery implements StringSink {
        final StringBuilder prefix = new StringBuilder(6);
        final StringBuilder name = new StringBuilder();
        final StringBuilder value = new StringBuilder();
        boolean query, fragment, valuePart, keyOverflow, valueOverflow;
        boolean codeSeen, duplicateCode, codeValid;
        boolean wss;
        String code = "";

        @Override public void accept(char c) {
            if (prefix.length() < 6) prefix.append(c);
            if (fragment) return;
            if (!query) {
                if (c == '#') fragment = true;
                else if (c == '?') query = true;
                return;
            }
            if (c == '#') {
                finishParameter();
                query = false;
                fragment = true;
            } else if (c == '&') finishParameter();
            else if (c == '=' && !valuePart) {
                valuePart = true;
                String decoded = keyOverflow ? null : decodeQueryComponent(name.toString(), MAX_QUERY_KEY_CHARS);
                codeSeenForCurrent = decoded != null && decoded.equals("code");
            } else if (valuePart) {
                if (codeSeenForCurrent) {
                    if (value.length() < MAX_CODE_RAW_CHARS) value.append(c);
                    else valueOverflow = true;
                }
            } else {
                if (name.length() < MAX_QUERY_KEY_RAW_CHARS) name.append(c);
                else keyOverflow = true;
            }
        }

        boolean codeSeenForCurrent;

        void finish() {
            if (query) finishParameter();
            wss = prefix.toString().equalsIgnoreCase("wss://");
        }

        void finishParameter() {
            String decoded = keyOverflow ? null : decodeQueryComponent(name.toString(), MAX_QUERY_KEY_CHARS);
            boolean isCode = valuePart ? codeSeenForCurrent : decoded != null && decoded.equals("code");
            if (isCode) {
                if (codeSeen) {
                    duplicateCode = true;
                    codeValid = false;
                    code = "";
                } else {
                    codeSeen = true;
                    String decodedValue = valuePart && !valueOverflow
                            ? decodeQueryComponent(value.toString(), MAX_WSS_CODE_CHARS) : null;
                    codeValid = decodedValue != null && !decodedValue.isEmpty();
                    code = codeValid ? decodedValue : "";
                }
            }
            name.setLength(0);
            value.setLength(0);
            valuePart = false;
            keyOverflow = false;
            valueOverflow = false;
            codeSeenForCurrent = false;
        }

        String code() { return wss && codeSeen && !duplicateCode && codeValid ? code : ""; }
    }

    private static final class Frame {
        int flow = -1;
        String timestamp = "";
        boolean payloadType, bufferSeen, duplicate;
        byte[] raw;
    }

    private static final class Entry {
        Boolean wss;
        String code = "", startedDateTime = "";
        boolean timestampTooLong;
        int count, decoded, malformed, retained, friends;
        int invalidBinaryFrames, protobufMessages, invalidProtobufFrames;
        int friendServiceMessages, supportedFriendResponses, unsupportedFriendMessages;
        int validFriendResponses, candidateFriendRecords;
        int malformedFriendHeaders, malformedFriendResponses, malformedFriendRecords;
        List<Message> messages = new ArrayList<Message>();
        List<String> warnings = new ArrayList<String>();
    }

    private static final class Har {
        final Json j;
        final Result result = new Result();
        int entries, framesVisited, retained;
        int wssConnections, fallbackEntry = -1, fallbackConnection;
        String fallbackCode = "", fallbackTimestamp = "";
        boolean logSeen, entriesSeen, invalidStructure, allWssTimesValid = true;
        Instant latestWssInstant;
        int timedEntry = -1, timedConnection;
        String timedCode = "", timedTimestamp = "";
        Har(Reader reader) { j = new Json(reader); }
        Result read() throws IOException {
            j.ws();
            if (j.peek() != '{') {
                j.skip(0);
                j.ws();
                if (j.peek() != -1) throw j.error();
                throw new HarFormatException(HarFormatReason.INVALID_STRUCTURE);
            }
            j.expect('{');
            if (!j.end('}')) do {
                String key = j.key();
                if (key.equals("log")) {
                    if (logSeen) throw new HarFormatException(HarFormatReason.INVALID_STRUCTURE);
                    logSeen = true; readLog();
                } else j.skip(1);
            } while (j.next());
            j.ws();
            // Validate JSON through the end before reporting absent schema fields.
            if (j.peek() != -1) throw j.error();
            if (invalidStructure) throw new HarFormatException(HarFormatReason.INVALID_STRUCTURE);
            if (!logSeen) throw new HarFormatException(HarFormatReason.MISSING_LOG);
            if (!entriesSeen) throw new HarFormatException(HarFormatReason.MISSING_ENTRIES);
            cancelled();
            selectLatestWss();
            if (result.connections == 0) warning(result, "未找到 WSS 连接；请选择包含 WebSocket 消息的 HAR。");
            else if (result.messages.isEmpty()) warning(result, "未找到 friendpb 目标消息；请检查抓包范围。");
            return result;
        }
        void recordWss(Entry e, int entryIndex) {
            int connection = ++result.connections;
            wssConnections++;
            String timestamp = e.timestampTooLong ? "" : e.startedDateTime;
            fallbackEntry = entryIndex;
            fallbackConnection = connection;
            fallbackCode = e.code;
            fallbackTimestamp = timestamp;
            Instant instant = null;
            if (!e.timestampTooLong && !timestamp.isEmpty()) {
                try { instant = OffsetDateTime.parse(timestamp).toInstant(); }
                catch (DateTimeParseException ignored) { /* invalid time triggers capture-order fallback */ }
            }
            if (instant == null) {
                allWssTimesValid = false;
            } else if (latestWssInstant == null || !instant.isBefore(latestWssInstant)) {
                latestWssInstant = instant;
                timedEntry = entryIndex;
                timedConnection = connection;
                timedCode = e.code;
                timedTimestamp = timestamp;
            }
        }
        void selectLatestWss() {
            if (wssConnections == 0) return;
            if (allWssTimesValid) {
                result.latestWssTimeOrdered = true;
                result.latestWssEntryIndex = timedEntry;
                result.latestWssConnection = timedConnection;
                result.latestWssCode = timedCode;
                result.latestWssTimestamp = timedTimestamp;
            } else {
                result.latestWssTimeOrdered = false;
                result.latestWssEntryIndex = fallbackEntry;
                result.latestWssConnection = fallbackConnection;
                result.latestWssCode = fallbackCode;
                result.latestWssTimestamp = fallbackTimestamp;
            }
        }
        void readLog() throws IOException {
            j.ws();
            if (j.peek() != '{') { invalidStructure = true; j.skip(1); return; }
            j.expect('{'); if (j.end('}')) return;
            do {
                String key = j.key();
                if (key.equals("entries")) {
                    if (entriesSeen) throw new HarFormatException(HarFormatReason.INVALID_STRUCTURE);
                    entriesSeen = true; readEntries();
                } else j.skip(2);
            } while (j.next());
        }
        void readEntries() throws IOException {
            j.ws();
            if (j.peek() != '[') { invalidStructure = true; j.skip(2); return; }
            j.expect('['); if (j.end(']')) return;
            do {
                if (entries >= MAX_MESSAGES) throw new LimitException("HAR entry limit exceeded; split the capture");
                readEntry(entries++);
                if (j.end(']')) return;
                j.expect(',');
            } while (true);
        }
        void readEntry(int index) throws IOException {
            cancelled();
            j.expect('{'); Entry e = new Entry();
            boolean requestSeen = false, messagesSeen = false, startedDateTimeSeen = false;
            if (!j.end('}')) do {
                String key = j.key();
                if (key.equals("request")) {
                    if (requestSeen) throw j.error();
                    requestSeen = true; readRequest(e);
                } else if (key.equals("startedDateTime")) {
                    if (startedDateTimeSeen) throw j.error();
                    startedDateTimeSeen = true;
                    j.ws();
                    if (j.peek() == '"') {
                        final StringBuilder timestamp = new StringBuilder(MAX_HAR_TIMESTAMP_CHARS);
                        final boolean[] tooLong = new boolean[1];
                        j.string(new StringSink() {
                            @Override public void accept(char c) {
                                if (timestamp.length() < MAX_HAR_TIMESTAMP_CHARS) timestamp.append(c);
                                else tooLong[0] = true;
                            }
                        });
                        e.startedDateTime = tooLong[0] ? "" : timestamp.toString();
                        e.timestampTooLong = tooLong[0];
                    } else j.skip(4);
                } else if (key.equals("_webSocketMessages")) {
                    if (messagesSeen) throw j.error();
                    messagesSeen = true;
                    if (Boolean.FALSE.equals(e.wss)) j.skip(4);
                    else readFrames(e, index);
                } else j.skip(4);
            } while (j.next());
            if (!Boolean.TRUE.equals(e.wss)) return;
            recordWss(e, index);
            result.invalidBinaryFrames += e.invalidBinaryFrames;
            result.protobufMessages += e.protobufMessages;
            result.invalidProtobufFrames += e.invalidProtobufFrames;
            result.friendServiceMessages += e.friendServiceMessages;
            result.supportedFriendResponses += e.supportedFriendResponses;
            result.unsupportedFriendMessages += e.unsupportedFriendMessages;
            result.validFriendResponses += e.validFriendResponses;
            result.candidateFriendRecords += e.candidateFriendRecords;
            result.malformedFriendHeaders += e.malformedFriendHeaders;
            result.malformedFriendResponses += e.malformedFriendResponses;
            result.malformedFriendRecords += e.malformedFriendRecords;
            if ((long) result.scanned + e.count > MAX_MESSAGES) throw new LimitException("Message limit exceeded; split the HAR");
            result.scanned += e.count;
            result.decoded += e.decoded;
            result.malformed += e.malformed;
            for (String text : e.warnings) warning(result, text);
            for (Message message : e.messages) {
                message.connection = result.connections;
                for (Friend friend : message.friends) friend.connection = result.connections;
                if (result.messages.size() >= MAX_TARGETS) throw new LimitException("Target message limit exceeded; split the HAR");
                if ((long) result.friends.size() + message.friends.size() > MAX_FRIENDS) throw new LimitException("Friend limit exceeded; split the HAR");
                if ((long) retained + message.raw.length > MAX_RETAINED_BYTES) throw new LimitException("Retained messages exceed 64 MiB; split the HAR");
                retained += message.raw.length;
                result.messages.add(message);
                result.friends.addAll(message.friends);
            }
        }
        void readRequest(Entry entry) throws IOException {
            j.expect('{'); boolean urlSeen = false;
            if (j.end('}')) { entry.wss = false; return; }
            do {
                String key = j.key();
                if (key.equals("url")) {
                    if (urlSeen) throw j.error();
                    urlSeen = true;
                    UrlQuery url = new UrlQuery();
                    j.string(url);
                    url.finish();
                    entry.wss = url.wss;
                    entry.code = url.code();
                } else j.skip(5);
            } while (j.next());
            if (!urlSeen) entry.wss = false;
        }
        void readFrames(Entry e, int entryIndex) throws IOException {
            j.expect('['); if (j.end(']')) return;
            do {
                if (++framesVisited > MAX_MESSAGES) throw new LimitException("Message limit exceeded; split the HAR");
                int messageIndex = e.count++;
                Frame frame = new Frame();
                readFrame(frame);
                if (frame.duplicate || !frame.payloadType || !frame.bufferSeen || frame.raw == null) {
                    e.invalidBinaryFrames++;
                    e.malformed++;
                    entryWarning(e, "已跳过无效、非二进制或超过 16 MiB 的 WebSocket 帧。");
                } else {
                    e.decoded++;
                    Message message = new Message();
                    message.entryIndex = entryIndex;
                    message.messageIndex = messageIndex;
                    message.flow = frame.flow;
                    message.timestamp = frame.timestamp;
                    message.raw = frame.raw;
                    Result local = new Result();
                    try {
                        Budget budget = new Budget();
                        List<Field> outer = parse(message.raw, 0, message.raw.length, budget);
                        e.protobufMessages++;
                        inspect(message, outer, budget, local);
                        e.malformed += local.malformed;
                        e.friendServiceMessages += local.friendServiceMessages;
                        e.supportedFriendResponses += local.supportedFriendResponses;
                        e.unsupportedFriendMessages += local.unsupportedFriendMessages;
                        e.validFriendResponses += local.validFriendResponses;
                        e.candidateFriendRecords += local.candidateFriendRecords;
                        e.malformedFriendHeaders += local.malformedFriendHeaders;
                        e.malformedFriendResponses += local.malformedFriendResponses;
                        e.malformedFriendRecords += local.malformedFriendRecords;
                        for (String text : local.warnings) entryWarning(e, text);
                        if (friendService(message.service)) {
                            if ((long) retained + e.retained + frame.raw.length > MAX_RETAINED_BYTES) throw new LimitException("Retained messages exceed 64 MiB; split the HAR");
                            if ((long) result.messages.size() + e.messages.size() >= MAX_TARGETS) throw new LimitException("Target message limit exceeded; split the HAR");
                            if ((long) result.friends.size() + e.friends + message.friends.size() > MAX_FRIENDS) throw new LimitException("Friend limit exceeded; split the HAR");
                            e.retained += frame.raw.length;
                            e.friends += message.friends.size();
                            e.messages.add(message);
                        }
                    } catch (LimitException ex) { throw ex; }
                    catch (InterruptedIOException ex) { throw ex; }
                    catch (IOException ex) {
                        e.invalidProtobufFrames++;
                        e.malformed++;
                        entryWarning(e, "已跳过结构无效的 Protobuf 帧；其他消息继续导入。");
                    }
                }
                if (j.end(']')) return;
                j.expect(',');
            } while (true);
        }
        void entryWarning(Entry e, String text) { if (e.warnings.size() < MAX_WARNINGS) e.warnings.add(text); }
        void readFrame(Frame frame) throws IOException {
            j.ws();
            if (j.peek() != '{') { j.skip(5); return; }
            j.expect('{');
            boolean flowSeen = false, timeSeen = false, payloadSeen = false;
            if (j.end('}')) return;
            do {
                String key = j.key();
                if (key.equals("flow")) {
                    if (flowSeen) frame.duplicate = true;
                    flowSeen = true;
                    j.ws();
                    if (j.peek() == '-' || (j.peek() >= '0' && j.peek() <= '9')) {
                        String flow = j.number();
                        frame.flow = flow.equals("0") ? 0 : flow.equals("1") ? 1 : -1;
                    } else j.skip(6);
                } else if (key.equals("timestamp")) {
                    if (timeSeen) frame.duplicate = true;
                    timeSeen = true; frame.timestamp = j.scalar(4096);
                } else if (key.equals("payload")) {
                    if (payloadSeen) frame.duplicate = true;
                    payloadSeen = true; readPayload(frame);
                } else j.skip(6);
            } while (j.next());
        }
        void readPayload(Frame frame) throws IOException {
            j.ws(); if (j.peek() != '{') { j.skip(6); return; }
            j.expect('{'); boolean typeSeen = false;
            if (j.end('}')) return;
            do {
                String key = j.key();
                if (key.equals("type")) {
                    if (typeSeen) frame.duplicate = true;
                    typeSeen = true;
                    j.ws();
                    if (j.peek() == '-' || (j.peek() >= '0' && j.peek() <= '9')) frame.payloadType = j.number().equals("3");
                    else j.skip(7);
                } else if (key.equals("buffer")) {
                    if (frame.bufferSeen) frame.duplicate = true;
                    frame.bufferSeen = true;
                    j.ws();
                    if (j.peek() == '"') {
                        Base64Sink sink = new Base64Sink();
                        j.string(sink); frame.raw = sink.bytes();
                    } else j.skip(7);
                } else j.skip(7);
            } while (j.next());
        }
    }
}
