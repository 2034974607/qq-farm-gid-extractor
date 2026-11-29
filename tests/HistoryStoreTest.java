import app.offline.friendhar.HistoryStore;
import app.offline.friendhar.HistoryStore.Record;
import java.io.File;
import java.io.FilePermission;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.Permission;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;
import java.util.zip.CRC32;

/**
 * Standalone Java 8/17 JVM tests; synthetic GIDs only. No Android, Core or third-party dependencies.
 * Compile HistoryStore.java and this file together, then run HistoryStoreTest on Java 8 or run
 * java -Djava.security.manager=allow -cp <classes> HistoryStoreTest on Java 17.
 * A narrowly scoped SecurityManager injects deterministic failures before atomic replacement;
 * runtimes that have removed SecurityManager are not supported by that fault-injection test.
 */
@SuppressWarnings("removal")
public final class HistoryStoreTest {
    private static final String FILE_NAME = "history-v1.bin";
    private static int assertions;
    private interface Checked { void run() throws Exception; }

    public static void main(String[] args) throws Exception {
        Path root = Files.createTempDirectory("friendhar-history-test-").toAbsolutePath().normalize();
        try {
            testRoundTrip(root.resolve("roundtrip"));
            testInputValidation(root.resolve("inputs"));
            testDeleteAndClear(root.resolve("delete"));
            testDeleteAll(root.resolve("delete-all"));
            testRecordLimit(root.resolve("record-limit"));
            testDiskLimitAndLargestRecord(root.resolve("disk-limit"));
            testCorruptionPreserved(root.resolve("corruption"));
            testMalformedSnapshots(root.resolve("malformed"));
            testPathSafety(root.resolve("paths"));
            testAbandonedStagingFile(root.resolve("staging"));
            testFailedCommits(root.resolve("failures"));
            testAtomicReaders(root.resolve("atomic"));
            System.out.println("PASS: " + assertions + " HistoryStore assertions; synthetic data only.");
        } finally {
            deleteTestTree(root);
        }
    }

    private static void check(boolean condition, String label) {
        assertions++;
        if (!condition) throw new AssertionError(label);
    }

    private static void equal(Object expected, Object actual, String label) {
        check(expected.equals(actual), label);
    }

    private static void inputFailure(Checked action, String label) throws Exception {
        boolean failed = false;
        try { action.run(); } catch (IllegalArgumentException expected) { failed = true; }
        check(failed, label);
    }

    private static void ioFailure(Checked action, String label) throws Exception {
        boolean failed = false;
        try { action.run(); } catch (IOException expected) { failed = true; }
        check(failed, label);
    }

    private static void immutable(Checked action, String label) throws Exception {
        boolean failed = false;
        try { action.run(); } catch (UnsupportedOperationException expected) { failed = true; }
        check(failed, label);
    }

    private static void sameBytes(byte[] expected, Path file, String label) throws IOException {
        check(Arrays.equals(expected, Files.readAllBytes(file)), label);
    }

    private static HistoryStore store(Path directory) { return new HistoryStore(directory.toFile()); }
    private static List<String> ids(String... values) { return Arrays.asList(values); }
    private static long expectedBytes(int recordCount, long gidCount) { return 20 + recordCount * 29L + gidCount * 4; }

    private static void testRoundTrip(Path directory) throws Exception {
        HistoryStore store = store(directory);
        equal(0, store.load().size(), "absent history is empty");
        check(!Files.exists(directory.resolve(FILE_NAME)), "load does not create an empty snapshot");
        ArrayList<String> input = new ArrayList<String>(ids("10000", "4000000000", "12345", "12345"));
        long before = System.currentTimeMillis();
        final Record first = store.add("HAR", input);
        long after = System.currentTimeMillis();
        check(first.createdAt >= before && first.createdAt <= after, "creation timestamp in milliseconds");
        equal(UUID.fromString(first.id).toString(), first.id, "canonical stable UUID");
        equal(4, UUID.fromString(first.id).version(), "random record UUID");
        input.set(0, "99999");
        input.clear();
        equal(ids("10000", "4000000000", "12345", "12345"), first.ids, "defensive copy and input order");
        immutable(() -> first.ids.set(0, "20000"), "record IDs cannot be replaced");
        immutable(() -> first.ids.add("20000"), "record IDs cannot be appended");
        immutable(() -> first.ids.clear(), "record IDs cannot be cleared");
        immutable(() -> first.ids.subList(0, 1).clear(), "sublist immutable");
        final List<Record> snapshot = store.load();
        immutable(() -> snapshot.clear(), "loaded snapshot immutable");
        final Record second = store.add("HEX", Collections.<String>emptyList());
        check(!first.id.equals(second.id), "new records have distinct IDs");
        equal(1, snapshot.size(), "earlier snapshots are stable");
        List<Record> reloaded = store(directory).load();
        equal(2, reloaded.size(), "all records survive a new instance");
        equal(second.id, reloaded.get(0).id, "newest first");
        equal("HEX", reloaded.get(0).source, "HEX source roundtrip");
        equal(first.id, reloaded.get(1).id, "first record stable ID");
        equal(first.createdAt, reloaded.get(1).createdAt, "timestamp roundtrip");
        equal("HAR", reloaded.get(1).source, "HAR source roundtrip");
        equal(first.ids, reloaded.get(1).ids, "all IDs roundtrip including uint32 maximum and duplicates");
        check(reloaded.get(0).createdAt >= reloaded.get(1).createdAt, "newest timestamps do not regress");
        immutable(() -> second.ids.clear(), "empty GID list also immutable");
        equal(expectedBytes(2, 4), Files.size(directory.resolve(FILE_NAME)), "compact exact disk bytes");
    }

    private static void testInputValidation(Path directory) throws Exception {
        final HistoryStore store = store(directory);
        Record initial = store.add("HAR", ids("12345"));
        Path file = directory.resolve(FILE_NAME);
        byte[] original = Files.readAllBytes(file);
        inputFailure(() -> new HistoryStore((File) null), "null directory rejected");
        for (final String source : new String[] {null, "", "har", "hex", "HAR ", "https://secret.invalid/token", "HEX:0801"}) {
            inputFailure(() -> store.add(source, ids("12345")), "source is strictly a label");
        }
        inputFailure(() -> store.add("HAR", null), "null IDs rejected");
        for (final String invalid : new String[] {null, "", "9999", "4000000001", "9999999999", "010000", "00000010000",
                "+10000", "-10000", " 10000", "10000\n", "1e5", "１２３４５", "12a45", "https://secret.invalid/", "AABBCC"}) {
            inputFailure(() -> store.add("HAR", ids(invalid)), "invalid GID rejected");
        }
        inputFailure(() -> store.add("HEX", Collections.nCopies(HistoryStore.MAX_IDS_PER_RECORD + 1, "12345")),
                "oversized result rejected instead of truncated");
        List<String> liesAboutLength = new AbstractList<String>() {
            @Override public int size() { return 1; }
            @Override public String get(int index) { return "12345"; }
            @Override public java.util.Iterator<String> iterator() { return ids("12345", "12346").iterator(); }
        };
        inputFailure(() -> store.add("HAR", liesAboutLength), "changing or dishonest list cannot overrun allocation");
        List<String> tooShort = new AbstractList<String>() {
            @Override public int size() { return 2; }
            @Override public String get(int index) { return "12345"; }
            @Override public java.util.Iterator<String> iterator() { return ids("12345").iterator(); }
        };
        inputFailure(() -> store.add("HAR", tooShort), "inconsistent list cannot inject uninitialized GIDs");
        for (final String invalid : new String[] {null, "", "../outside", "/etc/passwd", initial.id + "/..", "1-1-1-1-1"}) {
            inputFailure(() -> store.delete(invalid), "delete only accepts a canonical UUID");
        }
        sameBytes(original, file, "all input failures leave committed data byte-identical");
        equal(1, store.load().size(), "invalid input never adds a record");
        equal(1L, entryCount(directory), "invalid input creates no extra files");
    }

    private static void testDeleteAndClear(Path directory) throws Exception {
        HistoryStore store = store(directory);
        Record first = store.add("HAR", ids("10000"));
        Record middle = store.add("HEX", ids("20000"));
        Record newest = store.add("HAR", ids("30000"));
        store.delete(middle.id);
        List<Record> remaining = store(directory).load();
        equal(2, remaining.size(), "delete persists");
        equal(newest.id, remaining.get(0).id, "delete preserves newest order");
        equal(first.id, remaining.get(1).id, "delete preserves older stable ID");
        byte[] beforeMissing = Files.readAllBytes(directory.resolve(FILE_NAME));
        store.delete(middle.id);
        store.delete(UUID.randomUUID().toString());
        sameBytes(beforeMissing, directory.resolve(FILE_NAME), "unknown ID is a no-op");
        store.clear();
        equal(0, store(directory).load().size(), "clear survives a new instance");
        equal(expectedBytes(0, 0), Files.size(directory.resolve(FILE_NAME)), "clear commits a valid empty snapshot");
        store.clear();
        Record after = store.add("HEX", ids("4000000000"));
        equal(after.id, store(directory).load().get(0).id, "add after clear works");
    }

    private static void testDeleteAll(Path directory) throws Exception {
        final HistoryStore store = store(directory);
        Record oldest = store.add("HAR", ids("10000"));
        Record second = store.add("HEX", ids("20000"));
        Record third = store.add("HAR", ids("30000"));
        Record newest = store.add("HEX", ids("40000"));
        Path file = directory.resolve(FILE_NAME);
        byte[] original = Files.readAllBytes(file);
        equal(0, store.deleteAll(Collections.<String>emptyList()), "empty batch is a no-op");
        sameBytes(original, file, "empty batch preserves exact snapshot");
        inputFailure(() -> store.deleteAll(null), "null batch rejected");
        inputFailure(() -> store.deleteAll(Collections.nCopies(HistoryStore.MAX_RECORDS + 1, oldest.id)),
                "oversized batch rejected before storage access");
        inputFailure(() -> store.deleteAll(ids(oldest.id, "not-a-record-id")), "invalid batch ID rejected");
        sameBytes(original, file, "invalid batch leaves snapshot unchanged");
        String unknown = UUID.randomUUID().toString();
        equal(2, store.deleteAll(ids(newest.id, second.id, newest.id, unknown)), "batch deletes only distinct matching records");
        List<Record> remaining = store(directory).load();
        equal(2, remaining.size(), "batch deletion persists");
        equal(third.id, remaining.get(0).id, "batch keeps remaining newest-first order");
        equal(oldest.id, remaining.get(1).id, "batch keeps remaining older record");
        byte[] afterBatch = Files.readAllBytes(file);
        equal(0, store.deleteAll(Collections.singletonList(unknown)), "unknown-only batch is a no-op");
        sameBytes(afterBatch, file, "unknown-only batch preserves exact snapshot");
        equal(2, store.deleteAll(ids(third.id, oldest.id)), "remaining selected rows deleted");
        equal(0, store(directory).load().size(), "all selected history removed in one persisted snapshot");
    }

    private static void testRecordLimit(Path directory) throws Exception {
        HistoryStore store = store(directory);
        ArrayList<String> added = new ArrayList<String>();
        for (int i = 0; i < 25; i++) added.add(store.add(i % 2 == 0 ? "HAR" : "HEX", ids(Integer.toString(10000 + i))).id);
        List<Record> loaded = store(directory).load();
        equal(HistoryStore.MAX_RECORDS, loaded.size(), "maximum twenty records");
        for (int i = 0; i < loaded.size(); i++) equal(added.get(24 - i), loaded.get(i).id, "only oldest records evicted");
        equal(expectedBytes(20, 20), Files.size(directory.resolve(FILE_NAME)), "record limit exact serialized size");
    }

    private static void testDiskLimitAndLargestRecord(Path directory) throws Exception {
        HistoryStore store = store(directory);
        List<String> largest = Collections.nCopies(HistoryStore.MAX_IDS_PER_RECORD, "4000000000");
        ArrayList<String> added = new ArrayList<String>();
        for (int i = 0; i < 12; i++) {
            Record record = store.add(i % 2 == 0 ? "HAR" : "HEX", largest);
            added.add(record.id);
            equal(200000, record.ids.size(), "latest full 200000 GID result is not truncated");
            equal("4000000000", record.ids.get(199999), "last GID remains present");
            check(Files.size(directory.resolve(FILE_NAME)) <= HistoryStore.MAX_DISK_BYTES, "committed file within 8 MiB");
        }
        List<Record> loaded = store(directory).load();
        int fits = (int) ((HistoryStore.MAX_DISK_BYTES - 20) / (29 + 4L * HistoryStore.MAX_IDS_PER_RECORD));
        equal(10, fits, "fixture forces byte eviction before record limit");
        equal(fits, loaded.size(), "actual serialized byte budget controls eviction");
        for (int i = 0; i < loaded.size(); i++) {
            equal(added.get(11 - i), loaded.get(i).id, "byte eviction removes whole oldest records");
            equal(200000, loaded.get(i).ids.size(), "every retained record complete");
        }
        equal(expectedBytes(fits, (long) fits * 200000), Files.size(directory.resolve(FILE_NAME)), "budget uses exact disk bytes");
    }

    private static void testCorruptionPreserved(Path directory) throws Exception {
        final HistoryStore store = store(directory);
        Record initial = store.add("HAR", ids("12345", "4000000000"));
        Path file = directory.resolve(FILE_NAME);
        byte[] valid = Files.readAllBytes(file);
        byte[] badChecksum = valid.clone();
        badChecksum[badChecksum.length - 1] ^= 1;
        Files.write(file, badChecksum);
        assertCorruptPreserved(store, file, badChecksum, initial.id, "checksum corruption");
        byte[] truncated = Arrays.copyOf(valid, valid.length - 3);
        Files.write(file, truncated);
        assertCorruptPreserved(store, file, truncated, initial.id, "truncation");
        byte[] empty = new byte[0];
        Files.write(file, empty);
        assertCorruptPreserved(store, file, empty, initial.id, "zero-byte history");
        Files.write(file, valid);
        try (RandomAccessFile oversized = new RandomAccessFile(file.toFile(), "rw")) {
            oversized.setLength(HistoryStore.MAX_DISK_BYTES + 1);
        }
        ioFailure(() -> store.load(), "oversized disk file rejected before allocation");
        ioFailure(() -> store.clear(), "oversized file cannot be silently cleared");
        equal(HistoryStore.MAX_DISK_BYTES + 1, Files.size(file), "oversized file preserved");
        Files.write(file, valid);
        equal(initial.id, store.load().get(0).id, "explicit fixture repair restores normal reading");
    }

    private static void assertCorruptPreserved(final HistoryStore store, Path file, byte[] expected,
            final String recordId, String label) throws Exception {
        ioFailure(() -> store.load(), label + " reported on load");
        ioFailure(() -> store.add("HEX", ids("20000")), label + " blocks add");
        ioFailure(() -> store.delete(recordId), label + " blocks delete");
        ioFailure(() -> store.deleteAll(Collections.singletonList(recordId)), label + " blocks batch delete");
        ioFailure(() -> store.clear(), label + " blocks clear");
        sameBytes(expected, file, label + " preserved byte-for-byte");
        equal(1L, entryCount(file.getParent()), label + " creates no staging files");
    }

    private static void testMalformedSnapshots(Path directory) throws Exception {
        final HistoryStore store = store(directory);
        store.add("HAR", ids("12345"));
        Path file = directory.resolve(FILE_NAME);
        byte[] valid = Files.readAllBytes(file);
        int[][] intMutations = {{0, 0}, {4, 2}, {8, -1}, {8, 21}, {8, Integer.MAX_VALUE},
                {37, -1}, {37, 200001}, {37, Integer.MAX_VALUE}, {41, 9999}, {41, (int) 4000000001L}};
        for (int[] mutation : intMutations) {
            byte[] malformed = valid.clone();
            ByteBuffer.wrap(malformed).putInt(mutation[0], mutation[1]);
            checksum(malformed);
            Files.write(file, malformed);
            ioFailure(() -> store.load(), "malformed bounded numeric field rejected even with valid checksum");
            sameBytes(malformed, file, "malformed field preserved");
        }
        byte[] badTimestamp = valid.clone();
        ByteBuffer.wrap(badTimestamp).putLong(28, -1L);
        checksum(badTimestamp);
        Files.write(file, badTimestamp);
        ioFailure(() -> store.load(), "negative timestamp rejected");
        byte[] badTag = valid.clone();
        badTag[36] = 3;
        checksum(badTag);
        Files.write(file, badTag);
        ioFailure(() -> store.load(), "unknown source tag rejected");
        byte[] badUuid = valid.clone();
        badUuid[18] = 0; // UUID version byte must identify a generated version-4 ID.
        checksum(badUuid);
        Files.write(file, badUuid);
        ioFailure(() -> store.load(), "invalid record identity rejected");
        byte[] trailing = Arrays.copyOf(valid, valid.length + 1);
        checksum(trailing);
        Files.write(file, trailing);
        ioFailure(() -> store.load(), "unaccounted trailing bytes rejected");
        Files.write(file, valid);
        store.add("HEX", ids("20000"));
        byte[] duplicateUuid = Files.readAllBytes(file);
        System.arraycopy(duplicateUuid, 12, duplicateUuid, 12 + 29 + 4, 16);
        checksum(duplicateUuid);
        Files.write(file, duplicateUuid);
        ioFailure(() -> store.load(), "duplicate stable UUID rejected");
    }

    private static void checksum(byte[] snapshot) {
        CRC32 checksum = new CRC32();
        checksum.update(snapshot, 0, snapshot.length - 8);
        ByteBuffer.wrap(snapshot).putLong(snapshot.length - 8, checksum.getValue());
    }

    private static void testPathSafety(Path directory) throws Exception {
        Files.createDirectories(directory);
        Path outside = directory.resolve("outside.bin");
        byte[] sentinel = new byte[] {9, 8, 7, 6};
        Files.write(outside, sentinel);
        Path storeDirectory = directory.resolve("history");
        Files.createDirectory(storeDirectory);
        Path target = storeDirectory.resolve(FILE_NAME);
        Files.createSymbolicLink(target, outside);
        final HistoryStore linked = store(storeDirectory);
        ioFailure(() -> linked.load(), "symlink history is not followed");
        ioFailure(() -> linked.add("HAR", ids("12345")), "symlink history is not replaced");
        ioFailure(() -> linked.clear(), "clear cannot follow symlink");
        sameBytes(sentinel, outside, "outside symlink target unchanged");
        check(Files.isSymbolicLink(target), "symlink itself preserved");
        Path directoryLink = directory.resolve("directory-link");
        Files.createSymbolicLink(directoryLink, storeDirectory);
        ioFailure(() -> store(directoryLink).load(), "directory symlink rejected");
        ioFailure(() -> store(outside).load(), "regular file cannot be the history directory");
        Path notRegular = directory.resolve("not-regular");
        Files.createDirectories(notRegular.resolve(FILE_NAME));
        ioFailure(() -> store(notRegular).clear(), "directory at history filename preserved");
        check(Files.isDirectory(notRegular.resolve(FILE_NAME)), "non-regular history never removed");
    }

    private static void testAbandonedStagingFile(Path directory) throws Exception {
        HistoryStore store = store(directory);
        Record first = store.add("HAR", ids("12345"));
        Path abandoned = directory.resolve("history-v1-interrupted.tmp");
        byte[] incomplete = new byte[] {1, 2, 3};
        Files.write(abandoned, incomplete);
        equal(first.id, store(directory).load().get(0).id, "uncommitted staging is never loaded");
        Record newest = store.add("HEX", ids("23456"));
        equal(newest.id, store(directory).load().get(0).id, "interrupted staging cannot block a new atomic commit");
        sameBytes(incomplete, abandoned, "unknown staging file is not overwritten or deleted");
        store.clear();
        equal(0, store(directory).load().size(), "clear commits only the managed snapshot");
        sameBytes(incomplete, abandoned, "clear preserves unrelated or interrupted files");
    }

    private static void testFailedCommits(Path directory) throws Exception {
        final HistoryStore store = store(directory);
        Record record = store.add("HAR", ids("12345"));
        final Path file = directory.resolve(FILE_NAME).toAbsolutePath().normalize();
        byte[] original = Files.readAllBytes(file);
        for (final boolean denyMove : new boolean[] {false, true}) {
            final SecurityManager previous = System.getSecurityManager();
            SecurityManager deny = new SecurityManager() {
                @Override public void checkPermission(Permission permission) {
                    if (previous != null) previous.checkPermission(permission);
                    if (!(permission instanceof FilePermission) || !permission.getActions().contains("write")) return;
                    String name = permission.getName();
                    boolean reject = denyMove ? name.equals(file.toString())
                            : name.startsWith(directory.toAbsolutePath().normalize().resolve("history-v1-").toString())
                                    && name.endsWith(".tmp");
                    if (reject) throw new SecurityException("Synthetic commit failure");
                }
                @Override public void checkPermission(Permission permission, Object context) { checkPermission(permission); }
            };
            System.setSecurityManager(deny);
            try {
                deniedCommit(() -> store.add("HEX", ids("20000")), "failed add reported");
                deniedCommit(() -> store.delete(record.id), "failed delete reported");
                deniedCommit(() -> store.deleteAll(Collections.singletonList(record.id)), "failed batch delete reported");
                deniedCommit(() -> store.clear(), "failed clear reported");
            } finally {
                System.setSecurityManager(previous);
            }
            sameBytes(original, file, "failed commit preserves previous bytes");
            equal(record.id, store(directory).load().get(0).id, "failed commit preserves readable previous result");
            equal(1L, entryCount(directory), "failed commit cleans only its own staging file");
        }
        Record success = store.add("HEX", ids("20000"));
        equal(success.id, store(directory).load().get(0).id, "successful commit after injected failures");
    }

    private static void deniedCommit(Checked action, String label) throws Exception {
        boolean failed = false;
        try { action.run(); } catch (SecurityException expected) { failed = true; }
        check(failed, label);
    }

    private static void testAtomicReaders(Path directory) throws Exception {
        final HistoryStore writer = store(directory);
        final HistoryStore reader = store(directory); // independent monitor: reads may overlap disk writes.
        writer.add("HAR", Collections.nCopies(5000, "12345"));
        final CountDownLatch start = new CountDownLatch(1);
        final AtomicReference<Throwable> failure = new AtomicReference<Throwable>();
        Thread writing = new Thread(() -> {
            try {
                start.await();
                for (int i = 0; i < 40; i++) {
                    if (i % 4 == 0) writer.clear();
                    else writer.add(i % 2 == 0 ? "HAR" : "HEX", Collections.nCopies(i % 2 == 0 ? 5000 : 1, "12345"));
                }
            } catch (Throwable problem) { failure.compareAndSet(null, problem); }
        }, "history-atomic-test");
        writing.setDaemon(true);
        writing.start();
        start.countDown();
        int reads = 0;
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(30);
        while ((writing.isAlive() || reads < 100) && System.nanoTime() < deadline) {
            List<Record> snapshot = reader.load();
            check(snapshot.size() <= HistoryStore.MAX_RECORDS, "concurrent complete snapshot count");
            for (Record record : snapshot) {
                check(record.ids.size() == 1 || record.ids.size() == 5000, "concurrent record never truncated");
                equal("12345", record.ids.get(record.ids.size() - 1), "concurrent last GID complete");
            }
            reads++;
        }
        writing.join(1000);
        check(!writing.isAlive(), "atomic writer finished");
        if (failure.get() != null) throw new AssertionError("Atomic writer failed", failure.get());
        check(reads >= 100, "multiple independent reads overlap commits");
        equal(1L, entryCount(directory), "successful commits leave no staging files");
        check(reader.load().size() > 0, "final committed result readable after concurrent writes");
    }

    private static long entryCount(Path directory) throws IOException {
        try (Stream<Path> entries = Files.list(directory)) { return entries.count(); }
    }

    /** Only the temporary root created by this test is traversed; symbolic links are never followed. */
    private static void deleteTestTree(final Path root) throws IOException {
        Files.walkFileTree(root, new SimpleFileVisitor<Path>() {
            private void owned(Path path) throws IOException {
                Path absolute = path.toAbsolutePath().normalize();
                if (!absolute.equals(root) && !absolute.startsWith(root)) throw new IOException("Unsafe test cleanup path");
            }
            @Override public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) throws IOException {
                owned(file);
                Files.delete(file);
                return FileVisitResult.CONTINUE;
            }
            @Override public FileVisitResult postVisitDirectory(Path directory, IOException failure) throws IOException {
                if (failure != null) throw failure;
                owned(directory);
                Files.delete(directory);
                return FileVisitResult.CONTINUE;
            }
        });
    }
}
