import app.offline.friendhar.Core;
import app.offline.friendhar.SecurityDisplay;
import java.io.ByteArrayOutputStream;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.InterruptedIOException;
import java.io.Reader;
import java.io.StringReader;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.List;

/** Standalone JVM tests. Only synthetic values appear in source or test output. */
public final class CoreTest {
    private static int assertions;
    private static final BigInteger U64 = new BigInteger("18446744073709551615");
    private static final String SERVICE = "example.v9.friendpb.Friends";

    private interface Checked { void run() throws Exception; }

    public static void main(String[] args) throws Exception {
        testHex();
        testProtobuf();
        testExtraction();
        testCollections();
        testHar();
        testLatestWssCode();
        testDiagnosticsAndBom();
        testDiagnosticCounters();
        testDiagnosticAggregation();
        testHarFormatErrors();
        testBomBoundaries();
        testJsonFailures();
        testStreamingSkip();
        testFrameLimit();
        testCancellation();
        if (args.length > 0) testPrivateSample(args[0]);
        System.out.println("PASS: " + assertions + " assertions; "
                + (args.length > 0 ? "private HAR verified (counts only)." : "synthetic tests; private HAR not supplied."));
    }

    private static void check(boolean condition, String label) {
        assertions++;
        if (!condition) throw new AssertionError(label);
    }

    private static void eq(int expected, int actual, String label) { check(expected == actual, label); }
    private static void equal(Object expected, Object actual, String label) { check(expected.equals(actual), label); }
    private static void bytes(byte[] expected, byte[] actual, String label) { check(Arrays.equals(expected, actual), label); }

    private static void rejects(Checked action, String label) throws Exception {
        boolean rejected = false;
        try { action.run(); }
        catch (IOException expected) { rejected = true; }
        catch (IllegalArgumentException expected) { rejected = true; }
        check(rejected, label);
    }

    private static void testHex() throws Exception {
        byte[] all = new byte[256];
        for (int i = 0; i < all.length; i++) all[i] = (byte) i;
        String hex = Core.hex(all);
        eq(512, hex.length(), "full HEX length");
        equal(hex.toUpperCase(java.util.Locale.ROOT), hex, "uppercase HEX");
        bytes(all, Core.decodeHex(hex), "full HEX roundtrip");
        bytes(new byte[] {8, 1, (byte) 255, 0}, Core.decodeHex(" 0x08\t0X01 ff\n00 "), "mixed prefixed HEX");
        bytes(new byte[] {8, 1}, Core.decodeHex("0x0801"), "continuous prefixed HEX");
        for (final String value : new String[] {"", " \n", "0", "ABC", "0x", "0x 01", "GG", "08-01", "08:01", "0x08x1", "0x080x01"}) {
            rejects(new Checked() { public void run() { Core.decodeHex(value); } }, "invalid HEX rejected");
        }
        equal("", Core.hex(new byte[0]), "empty raw HEX");
        rejects(new Checked() { public void run() { Core.decodeHex(null); } }, "null HEX rejected");
    }

    private static void testProtobuf() throws Exception {
        final byte[] generic = cat(v(1, U64), field(9, 5, new byte[] {1, 2, 3, 4}),
                field(10, 1, new byte[] {(byte) 255, (byte) 255, (byte) 255, (byte) 255,
                        (byte) 255, (byte) 255, (byte) 255, (byte) 255}), b(11, new byte[0]));
        Core.Result genericResult = Core.readHex(Core.hex(generic));
        eq(1, genericResult.messages.size(), "generic message retained");
        eq(0, genericResult.friends.size(), "generic message has no friends");
        bytes(generic, genericResult.messages.get(0).raw, "generic raw retained");
        String description = Core.describe(generic, false);
        check(description.contains(U64.toString()), "uint64 precise in description");
        check(description.contains("wire 5") && description.contains("wire 1"), "fixed wire types described");
        check(description.contains("@0 field 1 wire 0"), "field offset described");
        String tree = Core.describe(b(5, v(8, BigInteger.ONE)), true);
        check(tree.contains("unconfirmed heuristic nesting"), "heuristic nesting labelled");
        check(!Core.describe(b(5, new byte[] {(byte) 255}), false).contains("utf8="), "invalid UTF8 not guessed");
        equal("(empty protobuf)\n", Core.describe(new byte[0], true), "empty protobuf valid");
        byte[][] invalid = {
            {0}, {7}, {11}, {12}, {14}, {8}, {10, 3, 1},
            {10, (byte) 255, (byte) 255, (byte) 255, (byte) 255, 15},
            {9, 0}, {13, 0},
            {8, (byte) 128, (byte) 128, (byte) 128, (byte) 128, (byte) 128,
                    (byte) 128, (byte) 128, (byte) 128, (byte) 128, 2},
            {(byte) 128, (byte) 128, (byte) 128, (byte) 128, 16, 0}
        };
        for (final byte[] raw : invalid) {
            rejects(new Checked() { public void run() throws Exception { Core.describe(raw, true); } }, "strict wire bounds");
            rejects(new Checked() { public void run() throws Exception { Core.readHex(Core.hex(raw)); } }, "bad complete protobuf rejected");
        }
        byte[] many = new byte[200002];
        for (int i = 0; i < many.length; i += 2) { many[i] = 8; many[i + 1] = 0; }
        final byte[] tooMany = many;
        rejects(new Checked() { public void run() throws Exception { Core.describe(tooMany, false); } }, "field count bound");
        bytes(generic, Core.readHex(Core.hex(generic)).messages.get(0).raw, "numeric field1 generic input");
    }

    private static void testExtraction() throws Exception {
        byte[] one = record(12001, "Synthetic A", U64);
        byte[] two = record(12002, "测试角色", BigInteger.valueOf(23));
        byte[] response = envelope(SERVICE, "SyncAll", 2, U64, cat(b(1, one), b(1, two)), true);
        Core.Result result = Core.readHex(Core.hex(response));
        eq(2, result.friends.size(), "verified friend response");
        equal("12001", result.friends.get(0).id, "verified synthetic ID");
        equal("测试角色", result.friends.get(1).nickname, "strict UTF8 nickname");
        equal(U64, result.friends.get(0).level, "uint64 friend level precise");
        equal(U64.toString(), result.messages.get(0).sequence, "uint64 sequence precise");
        equal("SyncAll", result.friends.get(0).method, "friend provenance method");
        bytes(response, Core.decodeHex(Core.hex(result.messages.get(0).raw)), "optional outer3 preserved");
        eq(2, Core.readHex(Core.hex(envelope("friendpb", "GetGameFriends", 2, BigInteger.ZERO,
                cat(b(1, one), b(1, one)), false))).friends.size(), "repeated friend occurrences retained");
        String[] lookalikes = {"friendpb2", "notfriendpb", "friendpbFake.Service", "Friendpb", "foo.friendpb2.Bar", "foo/friendpb/Bar"};
        for (String service : lookalikes) {
            eq(0, Core.readHex(Core.hex(envelope(service, "SyncAll", 2, BigInteger.ONE,
                    b(1, one), false))).friends.size(), "lookalike service rejected");
        }
        for (int type : new int[] {0, 1, 3, 4}) {
            eq(0, Core.readHex(Core.hex(envelope(SERVICE, "SyncAll", type, BigInteger.ONE,
                    b(1, one), false))).friends.size(), "non-response never extracts");
        }
        eq(0, Core.readHex(Core.hex(envelope(SERVICE, "Other", 2, BigInteger.ONE,
                b(1, one), false))).friends.size(), "unknown method never extracts");
        eq(0, Core.readHex(Core.hex(envelope(SERVICE, "SyncAll", 2, BigInteger.ONE,
                b(9, b(1, one)), false))).friends.size(), "no recursive number hunting");
        eq(0, Core.readHex(Core.hex(envelope(SERVICE, "SyncAll", 2, BigInteger.ONE,
                new byte[0], false))).friends.size(), "empty response body valid");
        byte[] invalidUtf8 = cat(v(1, BigInteger.valueOf(12003)), b(3, new byte[] {(byte) 0xC0, (byte) 0x80}), v(6, BigInteger.ONE));
        byte[] missingLevel = cat(v(1, BigInteger.valueOf(12004)), s(3, "Synthetic"));
        byte[] invalidLow = record(9999, "Synthetic", BigInteger.ONE);
        byte[] invalidHigh = record(4000000001L, "Synthetic", BigInteger.ONE);
        byte[] duplicateId = cat(one, v(1, BigInteger.valueOf(12005)));
        byte[] records = cat(b(1, invalidUtf8), b(1, missingLevel), b(1, invalidLow), b(1, invalidHigh),
                b(1, duplicateId), b(1, new byte[] {8}), b(1, one));
        result = Core.readHex(Core.hex(envelope(SERVICE, "SyncAll", 2, BigInteger.ONE, records, false)));
        eq(1, result.friends.size(), "bad records do not lose valid neighbor");
        check(result.malformed > 0, "bad records reported");
        eq(1, result.messages.size(), "malformed target still retained");
        byte[] malformedBody = envelope(SERVICE, "SyncAll", 2, BigInteger.ONE, new byte[] {10, 50}, false);
        result = Core.readHex(Core.hex(malformedBody));
        eq(0, result.friends.size(), "malformed response not extracted");
        check(result.malformed > 0, "malformed body reported");
        result = Core.readHex(Core.hex(envelope("example.otherpb.Service", "Generic", 3, U64, new byte[0], false)));
        equal("Generic", result.messages.get(0).method, "generic envelope method retained");
        eq(3, result.messages.get(0).type, "generic envelope type retained");
        equal(U64.toString(), result.messages.get(0).sequence, "generic envelope sequence retained");
        char[] longService = new char[1025];
        Arrays.fill(longService, 's');
        final byte[] oversizedService = envelope(new String(longService), "SyncAll", 2, BigInteger.ONE, new byte[0], false);
        rejects(new Checked() { public void run() throws Exception { Core.readHex(Core.hex(oversizedService)); } }, "service metadata bounded");
        char[] longMethod = new char[257];
        Arrays.fill(longMethod, 'm');
        final byte[] oversizedMethod = envelope(SERVICE, new String(longMethod), 2, BigInteger.ONE, new byte[0], false);
        rejects(new Checked() { public void run() throws Exception { Core.readHex(Core.hex(oversizedMethod)); } }, "method metadata bounded");
    }

    private static void testCollections() {
        Core.Friend older = friend("12001", 99);
        Core.Friend other = friend("12002", 30);
        Core.Friend latest = friend("12001", 20);
        Core.Friend tie = friend("12003", 30);
        List<Core.Friend> source = new ArrayList<Core.Friend>(Arrays.asList(older, other, latest, tie));
        List<Core.Friend> original = new ArrayList<Core.Friend>(source);
        List<Core.Friend> unique = Core.uniqueFriends(source);
        eq(3, unique.size(), "ID dedup");
        check(unique.get(2) == latest, "latest occurrence wins");
        check(unique.get(0) == other && unique.get(1) == tie, "descending level and ID tie break");
        equal(original, source, "source order untouched");
        equal("12001,12002,12001,12003", Core.friendIds(source, ",", 0), "provided occurrence order");
        equal("12001\n12002", Core.friendIds(source, "\n", 2), "top limit without extra separator");
        equal("12001", Core.friendIds(source, ",", 1), "one ID");
        equal(Core.friendIds(source, ",", 0), Core.friendIds(source, ",", -1), "negative limit means all");
        equal("", Core.friendIds(Collections.<Core.Friend>emptyList(), ",", 500), "empty ID list");
    }

    private static void testHar() throws Exception {
        byte[] response = envelope(SERVICE, "SyncAll", 2, U64,
                b(1, record(12001, "Synthetic HAR", BigInteger.valueOf(19))), true);
        byte[] request = envelope(SERVICE, "SyncAll", 1, BigInteger.valueOf(2), new byte[0], false);
        byte[] unknown = envelope("example.otherpb.Service", "Other", 2, BigInteger.ONE, new byte[0], false);
        String first = frame(response, 1, "9007199254740993");
        String second = "{\"payload\":{\"buffer\":\"" + Base64.getEncoder().encodeToString(request)
                + "\",\"type\":3},\"timestamp\":\"2026-01-01T00:00:00Z\",\"flow\":0}";
        String malformedBase64 = "{\"flow\":1,\"payload\":{\"type\":3,\"buffer\":\"???=\"}}";
        String malformedProto = frame(new byte[] {8}, 1, "2");
        String noncanonicalBase64 = "{\"payload\":{\"type\":3,\"buffer\":\"AB==\"}}";
        String missingPadding = "{\"payload\":{\"type\":3,\"buffer\":\"CA\"}}";
        String nonbinary = "{\"payload\":{\"type\":2,\"buffer\":\"CA==\"}}";
        String extra = "{\"response\":{\"content\":{\"text\":\"ignored body\"}},\"request\":{\"url\":\"https://synthetic.invalid/?secret=not-retained\"}}";
        String entries = extra + "," + entry(first + "," + malformedBase64 + "," + malformedProto + ","
                + frame(unknown, 1, "3") + "," + second + "," + noncanonicalBase64 + "," + missingPadding
                + "," + nonbinary, true) + "," + entry(first, false);
        Core.Result result = Core.readHar(new StringReader("{\"extra\":true,\"log\":{\"entries\":[" + entries + "]}}"));
        eq(2, result.connections, "WSS connections only");
        eq(9, result.scanned, "all WSS frames scanned");
        eq(5, result.decoded, "all successfully base64 decoded frames counted");
        eq(5, result.malformed, "bad frames isolated");
        eq(3, result.messages.size(), "only target HAR messages retained");
        eq(2, result.friends.size(), "duplicate capture friend occurrences retained");
        Core.Message a = result.messages.get(0), b = result.messages.get(1), c = result.messages.get(2);
        eq(1, a.connection, "1-based connection");
        eq(1, a.entryIndex, "absolute 0-based HAR entry index");
        eq(0, a.messageIndex, "raw frame index 0");
        eq(4, b.messageIndex, "invalid frames preserve following indices");
        eq(2, c.connection, "capture order connection");
        eq(1, a.flow, "response raw flow");
        eq(0, b.flow, "request raw flow");
        equal("9007199254740993", a.timestamp, "numeric timestamp preserved beyond JS precision");
        equal("2026-01-01T00:00:00Z", b.timestamp, "ISO timestamp unchanged");
        equal(a.timestamp, result.friends.get(0).timestamp, "friend timestamp provenance");
        eq(1, result.friends.get(0).connection, "friend connection provenance");
        bytes(response, a.raw, "HAR raw unchanged");
        for (String warning : result.warnings) check(!warning.contains("synthetic.invalid") && !warning.contains("not-retained"), "warnings never expose URL");
        String emptyAndScalar = "{\"payload\":{\"type\":3,\"buffer\":\"\"}},null,"
                + "{\"payload\":{\"type\":3,\"buffer\":\"CAAB\"}}";
        result = Core.readHar(new StringReader(har(entry(emptyAndScalar, false))));
        eq(3, result.scanned, "non-object frame still counted");
        eq(2, result.decoded, "empty base64 valid");
        eq(2, result.malformed, "invalid scalar frame and invalid protobuf reported");
        result = Core.readHar(new StringReader(har("{\"request\":{\"url\":\"https://synthetic.invalid/\"},\"_webSocketMessages\":["
                + frame(response, 1, "0") + "]}")));
        eq(0, result.connections, "HTTPS socket-shaped values ignored");
        eq(0, result.scanned, "HTTPS values not counted");
        result = Core.readHar(new StringReader(har(entry("", true))));
        eq(1, result.connections, "empty WSS connection counted");
        eq(0, result.scanned, "empty messages array valid");
        result = Core.readHar(new StringReader(har("")));
        check(!result.warnings.isEmpty(), "empty capture actionable warning");
        StringBuilder badFrames = new StringBuilder();
        for (int i = 0; i < 100; i++) { if (i != 0) badFrames.append(','); badFrames.append(malformedBase64); }
        result = Core.readHar(new StringReader(har(entry(badFrames.toString(), true))));
        eq(100, result.malformed, "all malformed frames counted");
        check(result.warnings.size() <= 64, "warnings bounded");
    }

    private static void testLatestWssCode() throws Exception {
        String ordered = har(codeEntry("wss://synthetic.invalid/?code=first", "2026-01-01T10:00:00+02:00", true, false)
                + "," + codeEntry("ws://synthetic.invalid/?code=ignored", "2026-01-01T12:00:00Z", true, false)
                + "," + codeEntry("wss://synthetic.invalid/?code=second", "2026-01-01T09:00:00Z", false, true)
                + "," + codeEntry("WSS://synthetic.invalid/?code=third", "2026-01-01T09:00:00+00:00", true, false));
        Core.Result result = Core.readHar(new StringReader(ordered));
        eq(3, result.connections, "WSS code entries without frames count as connections");
        equal("third", result.latestWssCode, "absolute newest timestamp and later same-instant entry win");
        equal("2026-01-01T09:00:00+00:00", result.latestWssTimestamp, "selected timestamp preserved");
        eq(3, result.latestWssEntryIndex, "selected absolute HAR entry index");
        eq(3, result.latestWssConnection, "selected 1-based WSS connection");
        check(result.latestWssTimeOrdered, "all valid timezone timestamps use time ordering");
        eq(0, result.scanned, "code extraction does not require WebSocket frames");

        result = Core.readHar(new StringReader(har(codeEntry("wss://synthetic.invalid/?code=old", "2026-01-01T12:00:00Z", true, false)
                + "," + codeEntry("wss://synthetic.invalid/?code=latest%ZZ", "2026-01-01T13:00:00Z", false, false))));
        equal("", result.latestWssCode, "invalid latest code never falls back to an older credential");
        eq(1, result.latestWssEntryIndex, "invalid latest code still selects its connection");
        check(result.latestWssTimeOrdered, "invalid code does not invalidate timestamp ordering");

        result = Core.readHar(new StringReader(har(codeEntry("wss://synthetic.invalid/?code=older", "2026-01-01T13:00:00Z", true, false)
                + "," + codeEntry("wss://synthetic.invalid/?code=last", "not-a-time", false, false))));
        equal("last", result.latestWssCode, "invalid time selects final WSS by capture order");
        equal("not-a-time", result.latestWssTimestamp, "fallback retains bounded original time text");
        eq(1, result.latestWssEntryIndex, "capture-order fallback selects last WSS entry");
        check(!result.latestWssTimeOrdered, "one invalid time disables time ordering for every connection");
        result = Core.readHar(new StringReader(har(codeEntry("wss://synthetic.invalid/?code=first", "2026-01-01T13:00:00Z", true, false)
                + "," + codeEntry("wss://synthetic.invalid/?code=missing-time", null, false, false))));
        equal("missing-time", result.latestWssCode, "missing time uses common capture-order fallback");
        check(!result.latestWssTimeOrdered, "missing time disables time ordering");
        result = Core.readHar(new StringReader(har(codeEntry("wss://synthetic.invalid/?code=long-time",
                repeat('t', 129), false, false))));
        check(!result.latestWssTimeOrdered, "timestamp above 128 characters is invalid");
        equal("", result.latestWssTimestamp, "overlong timestamp is not retained partially");

        result = Core.readHar(new StringReader(har(codeEntry(
                "wss://synthetic.invalid/path?other=ignore&code=a+b%2Bc%26d%3De%E4%B8%AD", "2026-01-01T00:00:00Z", false, true))));
        equal("a+b+c&d=e中", result.latestWssCode, "strict percent UTF-8 decode preserves plus and encoded separators");
        result = Core.readHar(new StringReader(har(codeEntry(
                "wss://synthetic.invalid/path?c%6Fde=decoded-key", "2026-01-01T00:00:00Z", false, false))));
        equal("decoded-key", result.latestWssCode, "query key percent decoding is strict and case-sensitive");
        result = Core.readHar(new StringReader(har("{\"startedDateTime\":\"2026-01-01T00:00:00Z\",\"request\":{\"url\":\"wss://synthetic.invalid/?co\\u0064e=x%2By\"}}")));
        equal("x+y", result.latestWssCode, "escaped JSON URL is decoded before query parsing");
        String[][] queryPositions = {
            {"wss://synthetic.invalid/?code=first&other=value", "first"},
            {"wss://synthetic.invalid/?before=value&code=middle&after=value", "middle"},
            {"wss://synthetic.invalid/?before=value&code=last", "last"},
            {"wss://synthetic.invalid/?&code=empty-params&&other=value", "empty-params"}
        };
        for (String[] sample : queryPositions) {
            result = Core.readHar(new StringReader(har(codeEntry(sample[0], "2026-01-01T00:00:00Z", false, false))));
            equal(sample[1], result.latestWssCode, "unrelated query equals and empty parameters preserve code");
            eq(1, result.connections, "WSS connection counter increments");
        }

        String[] badUrls = {
            "wss://synthetic.invalid/?code=",
            "wss://synthetic.invalid/?code=a&code=b",
            "wss://synthetic.invalid/?code=%",
            "wss://synthetic.invalid/?code=%ZZ",
            "wss://synthetic.invalid/?code=%C0%AF",
            "wss://synthetic.invalid/?code=%E4%B8",
            "wss://synthetic.invalid/?code=" + repeat('x', 8193),
            "wss://synthetic.invalid/?" + repeat('x', 129) + "=not-code",
            "wss://synthetic.invalid/code=path?other=value#code=fragment",
            "wss://synthetic.invalid/?other=code#code=fragment"
        };
        for (String url : badUrls) {
            result = Core.readHar(new StringReader(har(codeEntry("wss://synthetic.invalid/?code=stale", "2026-01-01T00:00:00Z", true, false)
                    + "," + codeEntry(url, "2026-01-01T00:01:00Z", false, false))));
            equal("", result.latestWssCode, "latest empty, duplicate, invalid, oversized or absent code never falls back");
            eq(2, result.connections, "invalid latest code does not disrupt WSS parsing");
            eq(1, result.latestWssEntryIndex, "invalid latest code remains selected");
            check(result.latestWssTimeOrdered, "invalid code does not affect valid time");
        }
        result = Core.readHar(new StringReader(har(codeEntry("https://synthetic.invalid/?code=http", "2026-01-01T00:00:00Z", true, false)
                + "," + codeEntry("ws://synthetic.invalid/?code=ws", "2026-01-01T00:01:00Z", false, false))));
        eq(0, result.connections, "HTTP and WS request credentials are ignored");
        equal("", result.latestWssCode, "non-WSS inputs leave credential empty");
        eq(-1, result.latestWssEntryIndex, "no WSS entry has no source index");
        check(!result.latestWssTimeOrdered, "no WSS entry has no time ordering");
        result = Core.readHex("08 01");
        equal("", result.latestWssCode, "HEX result has no WSS credential");
        equal("", result.latestWssTimestamp, "HEX result has no WSS timestamp");
        eq(-1, result.latestWssEntryIndex, "HEX result source index default");
        eq(0, result.latestWssConnection, "HEX result connection default");
        check(!result.latestWssTimeOrdered, "HEX result ordering default");

        rejects(new Checked() { public void run() throws Exception {
            Core.readHar(new StringReader(har("{\"request\":{\"url\":\"wss://one/\"},\"request\":{\"url\":\"wss://two/\"}}")));
        } }, "duplicate request remains structurally invalid");
        rejects(new Checked() { public void run() throws Exception {
            Core.readHar(new StringReader(har("{\"request\":{\"url\":\"wss://one/\",\"url\":\"wss://two/\"}}")));
        } }, "duplicate request url remains structurally invalid");
        rejects(new Checked() { public void run() throws Exception {
            Core.readHar(new StringReader(har("{\"request\":{\"url\":\"wss://one/\"},\"startedDateTime\":\"2026-01-01T00:00:00Z\",\"startedDateTime\":\"2026-01-02T00:00:00Z\"}")));
        } }, "duplicate startedDateTime remains structurally invalid");
    }

    private static void testDiagnosticsAndBom() throws Exception {
        Core.Result result = Core.readHar(new StringReader(har("{\"request\":{\"url\":\"https://synthetic.invalid/\"}}")));
        equal(Core.Result.Diagnosis.NO_WSS_CONNECTION, result.diagnosis(), "diagnosis distinguishes no WSS");
        result = Core.readHar(new StringReader(har(codeEntry("wss://synthetic.invalid/", null, true, false))));
        equal(Core.Result.Diagnosis.NO_WEBSOCKET_FRAMES, result.diagnosis(), "diagnosis distinguishes WSS without frames");

        StringBuilder invalidFrames = new StringBuilder();
        for (int i = 0; i < 80; i++) {
            if (i != 0) invalidFrames.append(',');
            invalidFrames.append("{\"payload\":{\"type\":3,\"buffer\":\"!\"}}");
        }
        result = Core.readHar(new StringReader(har(entry(invalidFrames.toString(), false))));
        equal(Core.Result.Diagnosis.NO_VALID_BINARY_FRAMES, result.diagnosis(), "diagnosis distinguishes invalid binary payloads");
        eq(80, result.malformed, "diagnostic counters do not depend on warning cap");
        check(result.warnings.size() <= 64, "warning cap remains bounded");

        result = Core.readHar(new StringReader(har(entry(frame(new byte[] {8, 1}, 1, "1"), false))));
        equal(Core.Result.Diagnosis.NO_FRIENDPB_MESSAGES, result.diagnosis(), "diagnosis distinguishes generic protobuf");

        byte[] unsupported = envelope(SERVICE, "Other", 2, BigInteger.ONE, new byte[0], false);
        result = Core.readHar(new StringReader(har(entry(frame(unsupported, 1, "1"), false))));
        equal(Core.Result.Diagnosis.NO_SUPPORTED_FRIEND_RESPONSE, result.diagnosis(), "unsupported friend method identified");
        eq(1, result.unsupportedFriendMessages, "unsupported friend response counted");

        byte[] empty = envelope(SERVICE, "SyncAll", 2, BigInteger.ONE, new byte[0], false);
        result = Core.readHar(new StringReader(har(entry(frame(empty, 1, "1"), false))));
        equal(Core.Result.Diagnosis.EMPTY_FRIEND_RESPONSE, result.diagnosis(), "empty supported response distinguished");
        eq(1, result.supportedFriendResponses, "supported friend response counted");

        byte[] invalidRecord = b(1, new byte[] {8, 1});
        byte[] mixed = cat(invalidRecord, b(1, record(12009, "Synthetic", BigInteger.ONE)));
        byte[] response = envelope(SERVICE, "SyncAll", 2, BigInteger.ONE, mixed, false);
        result = Core.readHar(new StringReader(har(entry(frame(response, 1, "1"), false))));
        equal(Core.Result.Diagnosis.FRIENDS_FOUND_WITH_SKIPS, result.diagnosis(), "valid friend survives rejected neighbor with partial diagnosis");
        eq(1, result.malformedFriendRecords, "invalid verified record counted");
        eq(1, result.friends.size(), "valid neighbor preserved with invalid record");

        String validHar = har(entry(frame(empty, 1, "1"), false));
        result = Core.readHar(new StringReader("\ufeff" + validHar));
        equal(Core.Result.Diagnosis.EMPTY_FRIEND_RESPONSE, result.diagnosis(), "single leading UTF-8 BOM accepted");
        rejects(new Checked() { public void run() throws Exception {
            Core.readHar(new StringReader(" " + "\ufeff" + validHar));
        } }, "BOM after leading whitespace rejected");
        result = Core.readHex("08 01");
        equal(Core.Result.Diagnosis.NO_FRIENDPB_MESSAGES, result.diagnosis(), "HEX diagnostic never claims missing WSS");

        for (String code : new String[] {"x", "1234", "12345678", repeat('z', 8192), "中\ud83d\ude00\n"}) {
            String masked = SecurityDisplay.maskedCode(code);
            check(!masked.contains(code) && masked.equals("••••••••"), "credential preview is fixed mask");
        }
        equal("", SecurityDisplay.maskedCode(""), "empty credential stays empty");
        equal("", SecurityDisplay.maskedCode(null), "null credential stays empty");
    }

    private static void testDiagnosticCounters() throws Exception {
        byte[] good = envelope(SERVICE, "SyncAll", 2, BigInteger.ONE,
                b(1, record(12011, "Synthetic", BigInteger.ONE)), false);
        byte[] empty = envelope(SERVICE, "GetGameFriends", 2, BigInteger.ONE, new byte[0], false);
        byte[] badBody = envelope(SERVICE, "SyncAll", 2, BigInteger.ONE, new byte[] {10, 50}, false);
        byte[] badHeader = cat(b(1, cat(s(1, SERVICE), s(2, "SyncAll"), v(2, BigInteger.ONE))), b(2, new byte[0]));
        String badBinary = "{\"payload\":{\"type\":3,\"buffer\":\"!\"}}";
        String badProto = frame(new byte[] {8}, 1, "1");

        Core.Result result = Core.readHar(new StringReader(har(entry(badProto, true))));
        eq(1, result.decoded, "invalid Protobuf can still be valid Base64");
        eq(0, result.protobufMessages, "invalid Protobuf is not counted as a parsed message");
        eq(1, result.invalidProtobufFrames, "invalid Protobuf has a separate counter");
        eq(0, result.invalidBinaryFrames, "invalid Protobuf does not imply invalid binary payload");
        equal(Core.Result.Diagnosis.NO_VALID_PROTOBUF_FRAMES, result.diagnosis(), "invalid Protobuf is not misdiagnosed as no friend service");
        checkDiagnosticInvariants(result);

        for (int type : new int[] {0, 1, 2, 3}) {
            byte[] unsupported = envelope(SERVICE, type == 2 ? "Other" : "SyncAll", type,
                    BigInteger.ONE, new byte[0], false);
            result = Core.readHex(Core.hex(unsupported));
            eq(1, result.friendServiceMessages, "unsupported friend envelope is recognized");
            eq(1, result.unsupportedFriendMessages, "request, push, unknown type or method is counted separately");
            eq(0, result.supportedFriendResponses, "unsupported friend envelope never counts as a supported response");
            eq(0, result.validFriendResponses, "unsupported friend envelope never counts as a valid response body");
            equal(Core.Result.Diagnosis.NO_SUPPORTED_FRIEND_RESPONSE, result.diagnosis(), "unsupported envelope does not imply an empty friend response");
            checkDiagnosticInvariants(result);
        }

        result = Core.readHex(Core.hex(badHeader));
        eq(1, result.friendServiceMessages, "friend service is known despite malformed remaining header");
        eq(1, result.malformedFriendHeaders, "malformed header counted separately");
        eq(0, result.malformedFriendResponses, "malformed header cannot claim a supported response body");
        equal(Core.Result.Diagnosis.MALFORMED_FRIEND_MESSAGES, result.diagnosis(), "malformed header is not misdiagnosed as missing a response");
        checkDiagnosticInvariants(result);

        byte[] missingBody = b(1, cat(s(1, SERVICE), s(2, "SyncAll"), v(3, BigInteger.valueOf(2))));
        for (byte[] response : new byte[][] {badBody, missingBody}) {
            result = Core.readHex(Core.hex(response));
            eq(1, result.supportedFriendResponses, "supported header counted before body validation");
            eq(0, result.validFriendResponses, "invalid or missing body is not counted as parsed");
            eq(1, result.malformedFriendResponses, "body failure is distinct from a record failure");
            eq(0, result.malformedFriendRecords, "invalid body does not invent a rejected friend record");
            equal(Core.Result.Diagnosis.MALFORMED_FRIEND_MESSAGES, result.diagnosis(), "invalid body is not an empty response");
            bytes(response, result.messages.get(0).raw, "invalid friend's outer raw message remains intact");
            checkDiagnosticInvariants(result);
        }

        result = Core.readHex(Core.hex(empty));
        eq(1, result.validFriendResponses, "empty but valid supported response is counted");
        eq(0, result.candidateFriendRecords, "empty body has no friend candidates");
        equal(Core.Result.Diagnosis.EMPTY_FRIEND_RESPONSE, result.diagnosis(), "empty supported body is distinguished precisely");
        checkDiagnosticInvariants(result);

        byte[] invalidUtf8 = cat(v(1, BigInteger.valueOf(12012)), b(3, new byte[] {(byte) 0xC0}), v(6, BigInteger.ONE));
        byte[] rejectedRecords = cat(v(1, BigInteger.ONE), b(1, new byte[] {8}), b(1, new byte[0]),
                b(1, record(9999, "Synthetic", BigInteger.ONE)), b(1, invalidUtf8));
        byte[] rejected = envelope(SERVICE, "SyncAll", 2, BigInteger.ONE, rejectedRecords, false);
        result = Core.readHex(Core.hex(rejected));
        eq(5, result.candidateFriendRecords, "all top-level candidate fields counted, including wrong wire type");
        eq(5, result.malformedFriendRecords, "every rejected candidate counted independently");
        eq(1, result.validFriendResponses, "valid body with rejected records remains structurally valid");
        eq(0, result.malformedFriendResponses, "record failures are not response-structure failures");
        eq(1, result.malformed, "legacy grouped malformed count remains compatible");
        equal(Core.Result.Diagnosis.MALFORMED_FRIEND_RECORDS, result.diagnosis(), "rejected records are not an empty response");
        checkDiagnosticInvariants(result);

        result = Core.readHar(new StringReader(har(entry(frame(good, 1, "1"), false))));
        equal(Core.Result.Diagnosis.FRIENDS_FOUND, result.diagnosis(), "clean successful capture diagnosed");
        eq(1, result.candidateFriendRecords, "successful candidate is counted");
        checkDiagnosticInvariants(result);
        for (String skipped : new String[] {badBinary, badProto, frame(badBody, 1, "1"), frame(badHeader, 1, "1"), frame(rejected, 1, "1")}) {
            result = Core.readHar(new StringReader(har(entry(skipped + "," + frame(good, 1, "2"), true))));
            equal(Core.Result.Diagnosis.FRIENDS_FOUND_WITH_SKIPS, result.diagnosis(), "valid neighbors survive every supported skip category");
            eq(1, result.friends.size(), "skipped data does not fabricate friends");
            bytes(good, result.messages.get(result.messages.size() - 1).raw, "successful neighbor raw message remains intact");
            checkDiagnosticInvariants(result);
        }

        StringBuilder repeated = new StringBuilder();
        for (int i = 0; i < 80; i++) {
            if (i != 0) repeated.append(',');
            repeated.append(frame(rejected, 1, "1"));
        }
        result = Core.readHar(new StringReader(har(entry(repeated.toString(), false))));
        eq(80, result.supportedFriendResponses, "supported response counters exceed warning limit");
        eq(400, result.malformedFriendRecords, "rejected-record counters exceed warning limit");
        eq(400, result.candidateFriendRecords, "candidate counters exceed warning limit");
        eq(64, result.warnings.size(), "warning cap does not truncate typed counters");
        equal(Core.Result.Diagnosis.MALFORMED_FRIEND_RECORDS, result.diagnosis(), "capped warnings do not change diagnosis");
        checkDiagnosticInvariants(result);

        result = Core.readHar(new StringReader(har(entry(frame(empty, 1, "1") + "," + frame(badBody, 1, "2"), false))));
        equal(Core.Result.Diagnosis.MALFORMED_FRIEND_MESSAGES, result.diagnosis(), "empty response cannot mask malformed neighbor");
        result = Core.readHar(new StringReader(har(codeEntry("wss://synthetic.invalid/?code=synthetic-only", null, true, false))));
        equal("synthetic-only", result.latestWssCode, "code remains independent from GID diagnosis");
        equal(Core.Result.Diagnosis.NO_WEBSOCKET_FRAMES, result.diagnosis(), "code-only result retains actionable GID diagnosis");
    }

    private static void checkDiagnosticInvariants(Core.Result result) {
        eq(result.scanned, result.decoded + result.invalidBinaryFrames, "payload counters partition scanned frames");
        eq(result.decoded, result.protobufMessages + result.invalidProtobufFrames, "Protobuf counters partition accepted binary frames");
        eq(result.friendServiceMessages, result.supportedFriendResponses + result.unsupportedFriendMessages
                + result.malformedFriendHeaders, "header counters partition recognized friend messages");
        eq(result.supportedFriendResponses, result.validFriendResponses + result.malformedFriendResponses,
                "body counters partition supported responses");
        eq(result.candidateFriendRecords, result.friends.size() + result.malformedFriendRecords,
                "candidate counters partition accepted and rejected friend records");
        check(result.friendServiceMessages <= result.protobufMessages, "friend-service messages require valid outer Protobuf");
    }

    private static void testDiagnosticAggregation() throws Exception {
        byte[] good = envelope(SERVICE, "SyncAll", 2, BigInteger.ONE,
                b(1, record(12013, "Synthetic", BigInteger.ONE)), false);
        byte[] badBody = envelope(SERVICE, "SyncAll", 2, BigInteger.ONE, new byte[] {10, 50}, false);
        byte[] rejected = envelope(SERVICE, "SyncAll", 2, BigInteger.ONE, b(1, new byte[] {8}), false);
        byte[] badHeader = cat(b(1, cat(s(1, SERVICE), s(2, "SyncAll"), v(3, BigInteger.ONE),
                v(3, BigInteger.valueOf(2)))), b(2, new byte[0]));
        byte[] unsupported = envelope(SERVICE, "Other", 2, BigInteger.ONE, new byte[0], false);
        String frames = frame(good, 1, "1") + "," + frame(badBody, 1, "2") + "," + frame(rejected, 1, "3")
                + "," + frame(badHeader, 1, "4") + "," + frame(unsupported, 1, "5") + ","
                + frame(new byte[] {8}, 1, "6") + ",{\"payload\":{\"type\":3,\"buffer\":\"!\"}}";
        Core.Result reference = Core.readHar(new StringReader(har(entry(frames, false))));
        eq(7, reference.scanned, "mixed WSS frames scanned");
        eq(6, reference.decoded, "mixed WSS binary payloads decoded");
        eq(5, reference.protobufMessages, "mixed WSS valid outer Protobuf counted");
        eq(5, reference.friendServiceMessages, "mixed WSS friend envelopes counted");
        eq(3, reference.supportedFriendResponses, "mixed WSS supported response headers counted");
        eq(2, reference.validFriendResponses, "mixed WSS parseable friend bodies counted");
        eq(1, reference.malformedFriendHeaders, "mixed WSS invalid headers counted");
        eq(1, reference.malformedFriendResponses, "mixed WSS invalid bodies counted");
        eq(1, reference.malformedFriendRecords, "mixed WSS rejected records counted");
        eq(1, reference.invalidProtobufFrames, "mixed WSS invalid Protobuf counted");
        eq(1, reference.invalidBinaryFrames, "mixed WSS invalid binary counted");
        checkDiagnosticInvariants(reference);
        for (boolean messagesFirst : new boolean[] {false, true}) {
            Core.Result reordered = Core.readHar(new StringReader(har(entry(frames, messagesFirst))));
            sameDiagnosticCounters(reference, reordered);
            for (String scheme : new String[] {"https", "http", "ws"}) {
                String ignored = entry(frames, messagesFirst).replace("wss://synthetic.invalid/", scheme + "://synthetic.invalid/");
                Core.Result ignoredOnly = Core.readHar(new StringReader(har(ignored)));
                eq(0, ignoredOnly.scanned, "non-WSS frame-shaped values never enter counters");
                eq(0, ignoredOnly.friendServiceMessages, "non-WSS temporary friend counters discarded");
                eq(0, ignoredOnly.malformedFriendRecords, "non-WSS temporary rejected-record counters discarded");
                eq(0, ignoredOnly.warnings.size() - 1, "non-WSS warnings discarded except no-WSS notice");
                Core.Result mixed = Core.readHar(new StringReader(har(ignored + "," + entry(frames, !messagesFirst))));
                sameDiagnosticCounters(reference, mixed);
                checkDiagnosticInvariants(mixed);
            }
        }
        Core.Result missingRequest = Core.readHar(new StringReader(har("{\"_webSocketMessages\":[" + frames + "]},"
                + entry(frames, true))));
        sameDiagnosticCounters(reference, missingRequest);
        checkDiagnosticInvariants(missingRequest);
    }

    private static void sameDiagnosticCounters(Core.Result expected, Core.Result actual) {
        eq(expected.connections, actual.connections, "connection count independent of irrelevant entries or field order");
        eq(expected.scanned, actual.scanned, "scanned counter only includes WSS");
        eq(expected.decoded, actual.decoded, "decoded counter only includes WSS");
        eq(expected.malformed, actual.malformed, "legacy malformed counter only includes WSS");
        eq(expected.invalidBinaryFrames, actual.invalidBinaryFrames, "binary error counter only includes WSS");
        eq(expected.protobufMessages, actual.protobufMessages, "Protobuf message counter only includes WSS");
        eq(expected.invalidProtobufFrames, actual.invalidProtobufFrames, "Protobuf error counter only includes WSS");
        eq(expected.friendServiceMessages, actual.friendServiceMessages, "friend service counter only includes WSS");
        eq(expected.supportedFriendResponses, actual.supportedFriendResponses, "supported response counter only includes WSS");
        eq(expected.unsupportedFriendMessages, actual.unsupportedFriendMessages, "unsupported envelope counter only includes WSS");
        eq(expected.validFriendResponses, actual.validFriendResponses, "parsed response counter only includes WSS");
        eq(expected.candidateFriendRecords, actual.candidateFriendRecords, "candidate counter only includes WSS");
        eq(expected.malformedFriendHeaders, actual.malformedFriendHeaders, "header error counter only includes WSS");
        eq(expected.malformedFriendResponses, actual.malformedFriendResponses, "body error counter only includes WSS");
        eq(expected.malformedFriendRecords, actual.malformedFriendRecords, "record error counter only includes WSS");
        eq(expected.friends.size(), actual.friends.size(), "friend result independent of irrelevant entries or field order");
        eq(expected.warnings.size(), actual.warnings.size(), "warnings only include WSS");
        equal(expected.diagnosis(), actual.diagnosis(), "diagnosis independent of irrelevant entries or field order");
    }

    private static void testHarFormatErrors() throws Exception {
        for (String input : new String[] {"{}", "{\"note\":\"synthetic-secret\"}", "{\"entries\":[]}",
                "{\"outer\":{\"log\":{\"entries\":[]}}}"})
            harFormat(input, Core.HarFormatReason.MISSING_LOG, "missing top-level log diagnosed");
        for (String input : new String[] {"{\"log\":{}}", "{\"log\":{\"note\":\"synthetic-secret\"}}",
                "{\"log\":{\"nested\":{\"entries\":[]}}}"})
            harFormat(input, Core.HarFormatReason.MISSING_ENTRIES, "missing direct entries diagnosed");
        for (String input : new String[] {"[]", "null", "0", "\"synthetic-secret\"", "{\"log\":null}",
                "{\"log\":[]}", "{\"log\":{\"entries\":null}}", "{\"log\":{\"entries\":{}}}",
                "{\"log\":{\"entries\":[]},\"log\":{\"entries\":[]}}", "{\"log\":{\"entries\":[],\"entries\":[]}}"})
            harFormat(input, Core.HarFormatReason.INVALID_STRUCTURE, "valid JSON with invalid HAR structure distinguished");
        for (String input : new String[] {"", "{", "{} trailing", "{\"log\":{}} trailing",
                "{\"note\":\"synthetic-secret", "{\"log\":{\"entries\":[]}", "{\"log\":nxx}",
                "{\"log\":{\"entries\":[],}}"})
            harFormat(input, Core.HarFormatReason.JSON_SYNTAX, "JSON syntax validated before missing-field classification");
        Reader failing = new Reader() {
            @Override public int read(char[] out, int offset, int length) throws IOException { throw new IOException("synthetic provider unavailable"); }
            @Override public void close() { }
        };
        boolean ioPreserved = false;
        try { Core.readHar(failing); }
        catch (IOException expected) { ioPreserved = !(expected instanceof Core.HarFormatException); }
        check(ioPreserved, "provider I/O is not mislabeled as malformed HAR");
    }

    private static void harFormat(String input, Core.HarFormatReason reason, String label) throws Exception {
        try { Core.readHar(new StringReader(input)); }
        catch (Core.HarFormatException expected) {
            equal(reason, expected.reason, label);
            check(!expected.getMessage().contains("synthetic-secret") && !expected.toString().contains("synthetic-secret"),
                    "typed HAR errors never include input text");
            check(expected.getCause() == null, "typed HAR errors do not retain input in cause");
            return;
        }
        throw new AssertionError("Expected typed HAR format error: " + label);
    }

    private static void testBomBoundaries() throws Exception {
        String source = har(codeEntry("wss://synthetic.invalid/?code=a+b%2Bc", "2026-01-01T00:00:00Z", true, false));
        Core.Result plain = Core.readHar(new StringReader(source));
        for (String prefix : new String[] {"", " \t\r\n", "\ufeff", "\ufeff \t\r\n"}) {
            Core.Result result = Core.readHar(new StringReader(prefix + source));
            equal(plain.latestWssCode, result.latestWssCode, "leading BOM and legal whitespace preserve credential decoding");
            equal(plain.diagnosis(), result.diagnosis(), "leading BOM and legal whitespace preserve diagnosis");
            equal(plain.latestWssTimestamp, result.latestWssTimestamp, "leading BOM preserves time selection");
            checkDiagnosticInvariants(result);
        }
        for (String input : new String[] {"\ufeff\ufeff" + source, " \ufeff" + source,
                "\n\ufeff" + source, source + "\ufeff", "\ufeff"})
            harFormat(input, Core.HarFormatReason.JSON_SYNTAX, "only one BOM at stream start is accepted");
        Core.Result embedded = Core.readHar(new StringReader("{\"note\":\"\ufeff\",\"log\":{\"entries\":[]}}"));
        equal(Core.Result.Diagnosis.NO_WSS_CONNECTION, embedded.diagnosis(), "BOM character inside JSON string is ordinary data");
        final StringReader input = new StringReader("\ufeff" + source);
        Reader chunked = new Reader() {
            @Override public int read(char[] out, int offset, int length) throws IOException { return input.read(out, offset, Math.min(1, length)); }
            @Override public void close() { input.close(); }
        };
        Core.Result chunkedResult = Core.readHar(chunked);
        equal("a+b+c", chunkedResult.latestWssCode, "BOM handling works across single-character read boundaries");
        checkDiagnosticInvariants(chunkedResult);
    }

    private static void testJsonFailures() throws Exception {
        String[] inputs = {"", "[]", "{}", "{\"log\":{}}", "{\"log\":{\"entries\":null}}",
                "{\"log\":{\"entries\":[]}} trailing", "{\"log\":{\"entries\":[],}}",
                "{\"log\":{\"entries\":[]}\"x\":0}", "{\"log\":{\"entries\":[]},\"x\":01}",
                "{\"log\":{\"entries\":[]},\"x\":1.}", "{\"log\":{\"entries\":[]},\"x\":1e}",
                "{\"log\":{\"entries\":[]},\"x\":\"\\q\"}", "{\"log\":{\"entries\":[]},\"x\":\"\\uZZZZ\"}",
                "{\"log\":{\"entries\":[]},\"x\":\"line\nfeed\"}", "{\"log\":{\"entries\":[],\"entries\":[]}}"};
        for (final String input : inputs) {
            rejects(new Checked() { public void run() throws Exception { Core.readHar(new StringReader(input)); } }, "invalid JSON rejected");
        }
        String nested = "0";
        for (int i = 0; i < 70; i++) nested = "[" + nested + "]";
        final String deep = "{\"x\":" + nested + ",\"log\":{\"entries\":[]}}";
        rejects(new Checked() { public void run() throws Exception { Core.readHar(new StringReader(deep)); } }, "JSON depth bounded");
        byte[] response = envelope(SERVICE, "SyncAll", 2, BigInteger.ONE, new byte[0], false);
        String escaped = har(entry(frame(response, 1, "123"), false)).replace("friendpb", "friendpb");
        Core.readHar(new StringReader(escaped.replace("request", "requ\\u0065st")));
        assertions++;
    }

    private static void testStreamingSkip() throws Exception {
        byte[] response = envelope(SERVICE, "SyncAll", 2, BigInteger.ONE,
                b(1, record(12001, "Synthetic", BigInteger.ONE)), false);
        String prefix = "{\"log\":{\"entries\":[{\"response\":{\"content\":{\"text\":\"";
        String suffix = "\"}},\"request\":{\"url\":\"https://synthetic.invalid/\"}},"
                + entry(frame(response, 1, "1"), true) + "]}}";
        RepeatingReader reader = new RepeatingReader(prefix, 'x', 24 * 1024 * 1024, suffix);
        Core.Result result = Core.readHar(reader);
        eq(1, result.messages.size(), "huge unrelated HTTPS body skipped");
        eq(1, result.friends.size(), "valid WSS after huge body retained");
        check(reader.maxRead <= 8192, "bounded reader buffer");
        check(reader.repeated == 24 * 1024 * 1024, "huge body fully consumed");
        String urlPrefix = "{\"log\":{\"entries\":[{\"request\":{\"url\":\"wss://synthetic.invalid/";
        String urlSuffix = "?code=tail\"}}]}}";
        RepeatingReader longUrl = new RepeatingReader(urlPrefix, 'x', 4 * 1024 * 1024, urlSuffix);
        result = Core.readHar(longUrl);
        equal("tail", result.latestWssCode, "query after very long URL path extracted without URL retention");
        check(longUrl.maxRead <= 8192, "long URL stays within bounded reader buffer");
    }

    private static void testFrameLimit() throws Exception {
        String prefix = "{\"log\":{\"entries\":[{\"request\":{\"url\":\"wss://synthetic.invalid/\"},"
                + "\"_webSocketMessages\":[{\"payload\":{\"type\":3,\"buffer\":\"";
        byte[] response = envelope(SERVICE, "SyncAll", 2, BigInteger.ONE, new byte[0], false);
        String suffix = "\"}}," + frame(response, 1, "1") + "]}]}}";
        int encoded = ((Core.MAX_FRAME_BYTES + 3) / 3) * 4;
        Core.Result result = Core.readHar(new RepeatingReader(prefix, 'A', encoded, suffix));
        eq(2, result.scanned, "oversized frame and valid neighbor scanned");
        eq(1, result.decoded, "oversized frame not retained or decoded");
        eq(1, result.malformed, "oversized frame reported");
        eq(1, result.messages.size(), "valid neighbor survives oversized frame");
    }

    private static void testCancellation() throws Exception {
        Thread.currentThread().interrupt();
        try {
            boolean interrupted = false;
            try { Core.readHar(new StringReader(har(""))); }
            catch (InterruptedIOException expected) { interrupted = true; }
            check(interrupted, "already interrupted import cancelled");
        } finally { Thread.interrupted(); }
        Reader cancelling = new Reader() {
            boolean sent;
            public int read(char[] out, int offset, int length) {
                if (sent) return -1;
                String source = har("");
                source.getChars(0, source.length(), out, offset);
                sent = true;
                Thread.currentThread().interrupt();
                return source.length();
            }
            public void close() { }
        };
        try {
            boolean interrupted = false;
            try { Core.readHar(cancelling); }
            catch (InterruptedIOException expected) { interrupted = true; }
            check(interrupted, "interrupt during reader import cancelled");
        } finally { Thread.interrupted(); }
        final String longUrlHar = har(codeEntry("wss://synthetic.invalid/" + repeat('x', 20000)
                + "?code=tail", "2026-01-01T00:00:00Z", false, false));
        Reader cancellingUrl = new Reader() {
            int position;
            boolean interrupted;
            public int read(char[] out, int offset, int length) {
                if (position >= longUrlHar.length()) return -1;
                int count = Math.min(length, longUrlHar.length() - position);
                longUrlHar.getChars(position, position + count, out, offset);
                position += count;
                if (!interrupted) { interrupted = true; Thread.currentThread().interrupt(); }
                return count;
            }
            public void close() { }
        };
        try {
            boolean interrupted = false;
            try { Core.readHar(cancellingUrl); }
            catch (InterruptedIOException expected) { interrupted = true; }
            check(interrupted, "interrupt during long URL scanning cancels promptly");
        } finally { Thread.interrupted(); }
    }

    private static void testPrivateSample(String path) throws Exception {
        Core.Result result;
        try (Reader reader = new InputStreamReader(new FileInputStream(path), StandardCharsets.UTF_8)) {
            result = Core.readHar(reader);
        }
        eq(2, result.connections, "private sample connection count");
        eq(268, result.scanned, "private sample scanned count");
        eq(268, result.decoded, "private sample decoded count");
        eq(0, result.malformed, "private sample malformed count");
        eq(14, result.messages.size(), "private sample target count");
        eq(41, result.friends.size(), "private sample friend occurrence count");
        eq(10, Core.uniqueFriends(result.friends).size(), "private sample unique friend count");
        int requests = 0, responses = 0, rawBytes = 0, share = 0, sync = 0, game = 0;
        int lastEntry = -1, lastMessage = -1;
        for (Core.Message message : result.messages) {
            if (message.type == 1) requests++;
            if (message.type == 2) responses++;
            if (message.method.equals("GetShareKey")) share++;
            if (message.method.equals("SyncAll")) sync++;
            if (message.method.equals("GetGameFriends")) game++;
            rawBytes += message.raw.length;
            bytes(message.raw, Core.decodeHex(Core.hex(message.raw)), "private sample exact HEX roundtrip");
            check(message.entryIndex > lastEntry || (message.entryIndex == lastEntry && message.messageIndex > lastMessage),
                    "private sample capture order preserved");
            lastEntry = message.entryIndex;
            lastMessage = message.messageIndex;
            check(Core.describe(message.raw, false).length() > 0, "private sample text inspection");
            check(Core.describe(message.raw, true).length() > 0, "private sample tree inspection");
            for (Core.Friend friend : message.friends) {
                eq(message.connection, friend.connection, "private sample source connection");
                eq(message.entryIndex, friend.entryIndex, "private sample source entry");
                eq(message.messageIndex, friend.messageIndex, "private sample source message");
            }
        }
        eq(7, requests, "private sample request count");
        eq(7, responses, "private sample response count");
        eq(11138, rawBytes, "private sample full target raw byte count");
        eq(4, share, "private sample share method count");
        eq(4, sync, "private sample sync method count");
        eq(6, game, "private sample game method count");
        System.out.println("Private HAR: connections=2 scanned=268 decoded=268 target=14 requests=7 responses=7 occurrences=41 unique=10 bytes=11138.");
    }

    private static Core.Friend friend(String id, int level) {
        Core.Friend friend = new Core.Friend(); friend.id = id; friend.level = BigInteger.valueOf(level); return friend;
    }

    private static byte[] record(long id, String nickname, BigInteger level) {
        return cat(v(1, BigInteger.valueOf(id)), s(3, nickname), v(6, level), v(19, BigInteger.ONE));
    }

    private static byte[] envelope(String service, String method, int type, BigInteger sequence, byte[] body, boolean outer3) {
        byte[] header = cat(s(1, service), s(2, method), v(3, BigInteger.valueOf(type)), v(4, sequence));
        return outer3 ? cat(b(1, header), b(2, body), b(3, new byte[] {1, 2, 3})) : cat(b(1, header), b(2, body));
    }

    private static byte[] v(int field, BigInteger value) { return cat(varint(BigInteger.valueOf((long) field << 3)), varint(value)); }
    private static byte[] s(int field, String value) { return b(field, value.getBytes(StandardCharsets.UTF_8)); }
    private static byte[] b(int field, byte[] value) {
        return cat(varint(BigInteger.valueOf(((long) field << 3) | 2)), varint(BigInteger.valueOf(value.length)), value);
    }
    private static byte[] field(int number, int wire, byte[] value) {
        return cat(varint(BigInteger.valueOf(((long) number << 3) | wire)), value);
    }
    private static byte[] varint(BigInteger value) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        do {
            int b = value.and(BigInteger.valueOf(127)).intValue();
            value = value.shiftRight(7);
            out.write(value.signum() == 0 ? b : b | 128);
        } while (value.signum() != 0);
        return out.toByteArray();
    }
    private static byte[] cat(byte[]... chunks) {
        int count = 0;
        for (byte[] chunk : chunks) count += chunk.length;
        byte[] out = new byte[count]; int offset = 0;
        for (byte[] chunk : chunks) { System.arraycopy(chunk, 0, out, offset, chunk.length); offset += chunk.length; }
        return out;
    }
    private static String frame(byte[] raw, int flow, String timestamp) {
        return "{\"flow\":" + flow + ",\"timestamp\":" + timestamp
                + ",\"payload\":{\"type\":3,\"buffer\":\"" + Base64.getEncoder().encodeToString(raw) + "\"}}";
    }
    private static String entry(String frames, boolean messagesFirst) {
        String request = "\"request\":{\"url\":\"wss://synthetic.invalid/?secret=not-retained\"}";
        String messages = "\"_webSocketMessages\":[" + frames + "]";
        return messagesFirst ? "{" + messages + "," + request + "}" : "{" + request + "," + messages + "}";
    }
    private static String codeEntry(String url, String timestamp, boolean requestFirst, boolean withFrames) {
        String request = "\"request\":{\"method\":\"GET\",\"headers\":[],\"url\":" + jsonString(url) + "}";
        String date = timestamp == null ? null : "\"startedDateTime\":" + jsonString(timestamp);
        String frames = withFrames ? "\"_webSocketMessages\":[]" : null;
        List<String> fields = new ArrayList<String>();
        if (requestFirst) {
            fields.add(request);
            if (frames != null) fields.add(frames);
            if (date != null) fields.add(date);
        } else {
            if (frames != null) fields.add(frames);
            if (date != null) fields.add(date);
            fields.add(request);
        }
        StringBuilder out = new StringBuilder("{");
        for (int i = 0; i < fields.size(); i++) {
            if (i != 0) out.append(',');
            out.append(fields.get(i));
        }
        return out.append('}').toString();
    }
    private static String jsonString(String text) {
        StringBuilder out = new StringBuilder(text.length() + 2).append('"');
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '"' || c == '\\') out.append('\\').append(c);
            else if (c == '\n') out.append("\\n");
            else if (c == '\r') out.append("\\r");
            else if (c == '\t') out.append("\\t");
            else if (c < 32) out.append(String.format(java.util.Locale.ROOT, "\\u%04x", (int) c));
            else out.append(c);
        }
        return out.append('"').toString();
    }
    private static String repeat(char c, int count) {
        char[] chars = new char[count];
        Arrays.fill(chars, c);
        return new String(chars);
    }
    private static String har(String entries) { return "{\"log\":{\"entries\":[" + entries + "]}}"; }

    private static final class RepeatingReader extends Reader {
        final String prefix, suffix;
        final char repeatedChar;
        final int repeatCount;
        int prefixPos, repeated, suffixPos, maxRead;
        RepeatingReader(String prefix, char repeatedChar, int repeatCount, String suffix) {
            this.prefix = prefix; this.repeatedChar = repeatedChar; this.repeatCount = repeatCount; this.suffix = suffix;
        }
        @Override public int read(char[] out, int offset, int length) {
            maxRead = Math.max(maxRead, length);
            if (length == 0) return 0;
            int count = 0;
            while (count < length) {
                if (prefixPos < prefix.length()) out[offset + count++] = prefix.charAt(prefixPos++);
                else if (repeated < repeatCount) { out[offset + count++] = repeatedChar; repeated++; }
                else if (suffixPos < suffix.length()) out[offset + count++] = suffix.charAt(suffixPos++);
                else break;
            }
            return count == 0 ? -1 : count;
        }
        @Override public void close() { }
    }
}
