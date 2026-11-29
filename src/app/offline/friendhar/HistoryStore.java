package app.offline.friendhar;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.channels.Channels;
import java.nio.channels.FileChannel;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Collection;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.RandomAccess;
import java.util.Set;
import java.util.UUID;
import java.util.zip.CRC32;
import java.util.zip.CheckedInputStream;
import java.util.zip.CheckedOutputStream;

/**
 * Android-independent GID history for a caller-owned private directory (Java 8 / Android API 26+).
 * Only a UUID, creation time, HAR/HEX tag and numeric GIDs are serialized. No source paths,
 * credentials, nicknames, links, HAR documents or HEX payloads are accepted or retained.
 *
 * The committed history-v1.bin snapshot is at most 8 MiB. A same-directory temporary snapshot
 * exists during a commit; its bytes are excluded from that committed-data budget. Its contents
 * are forced to disk before ATOMIC_MOVE; there is deliberately no non-atomic fallback. Normal
 * failures clean up this call's temporary file. A process killed mid-write may leave an ignored
 * history-v1-*.tmp file; it is never treated as committed history or automatically read.
 *
 * Corrupt, oversized, unsupported or non-regular history is preserved in place and reported as
 * IOException, including from add/delete/deleteAll/clear. Callers must report that error instead of treating
 * it as empty history. This class never silently resets corruption or automatically restores an
 * older snapshot. Methods synchronize one store instance; applications should share that instance
 * for all writers. Independent readers see a complete old or new snapshot during atomic commits.
 */
public final class HistoryStore {
    public static final int MAX_RECORDS = 20;
    public static final int MAX_IDS_PER_RECORD = 200000;
    public static final long MAX_DISK_BYTES = 8L * 1024 * 1024;

    private static final String FILE_NAME = "history-v1.bin";
    private static final int MAGIC = 0x46484831; // FHH1
    private static final int VERSION = 1;
    private static final int HEADER_BYTES = 12;
    private static final int CHECKSUM_BYTES = 8;
    private static final int RECORD_BYTES = 16 + 8 + 1 + 4;
    private static final long MIN_GID = 10000;
    private static final long MAX_GID = 4000000000L;
    private final Path directory;

    /** Immutable record. ids preserves input order and duplicates, without keeping input objects. */
    public static final class Record {
        public final String id;
        public final long createdAt;
        public final String source;
        public final List<String> ids;
        private final int[] gids;

        private Record(UUID id, long createdAt, String source, int[] gids) {
            this.id = id.toString();
            this.createdAt = createdAt;
            this.source = source;
            this.gids = gids;
            this.ids = Collections.unmodifiableList(new PackedIds(gids));
        }
    }

    /** Does not perform I/O. The selected directory is created by the first operation if absent. */
    public HistoryStore(File directory) {
        if (directory == null) throw new IllegalArgumentException("History directory is required");
        this.directory = directory.toPath().toAbsolutePath().normalize();
    }

    /** Returns an immutable newest-first snapshot, or an empty snapshot when no history exists. */
    public synchronized List<Record> load() throws IOException {
        ensureDirectory();
        Path file = directory.resolve(FILE_NAME);
        BasicFileAttributes attributes;
        try {
            attributes = Files.readAttributes(file, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
        } catch (NoSuchFileException absent) {
            return Collections.emptyList();
        }
        if (!attributes.isRegularFile()) {
            throw new IOException("History must be a regular file; preserved unchanged");
        }
        // Opening with NOFOLLOW_LINKS also rejects a symlink substituted after the attribute check.
        try (FileChannel channel = FileChannel.open(file, StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS)) {
            long length = channel.size();
            if (length < HEADER_BYTES + CHECKSUM_BYTES || length > MAX_DISK_BYTES) {
                throw corrupt("invalid file size");
            }
            CRC32 checksum = new CRC32();
            // A fixed bound prevents an externally growing file from creating an unbounded read.
            InputStream bounded = new BoundedInputStream(Channels.newInputStream(channel), length);
            try (DataInputStream in = new DataInputStream(new CheckedInputStream(
                    new BufferedInputStream(bounded, 8192), checksum))) {
                if (in.readInt() != MAGIC || in.readInt() != VERSION) {
                    throw corrupt("unsupported header");
                }
                int count = in.readInt();
                if (count < 0 || count > MAX_RECORDS) throw corrupt("invalid record count");
                long remaining = length - HEADER_BYTES - CHECKSUM_BYTES;
                if (remaining < (long) count * RECORD_BYTES) throw corrupt("truncated records");
                ArrayList<Record> records = new ArrayList<Record>(count);
                Set<String> seen = new HashSet<String>();
                for (int index = 0; index < count; index++) {
                    UUID uuid = new UUID(in.readLong(), in.readLong());
                    long createdAt = in.readLong();
                    int tag = in.readUnsignedByte();
                    int size = in.readInt();
                    remaining -= RECORD_BYTES;
                    long reserved = (long) (count - index - 1) * RECORD_BYTES;
                    if (createdAt < 0 || uuid.version() != 4 || uuid.variant() != 2
                            || !seen.add(uuid.toString())) throw corrupt("invalid record metadata");
                    if (tag != 1 && tag != 2) throw corrupt("invalid source tag");
                    if (size < 0 || size > MAX_IDS_PER_RECORD
                            || (long) size * 4 > remaining - reserved) {
                        throw corrupt("invalid GID count");
                    }
                    // At most 200000 ints per record, and at most 8 MiB over the entire snapshot.
                    // Strings are generated on demand; attacker-supplied lengths never allocate text.
                    int[] gids = new int[size];
                    for (int i = 0; i < size; i++) {
                        int packed = in.readInt();
                        long gid = packed & 0xffffffffL;
                        if (gid < MIN_GID || gid > MAX_GID) throw corrupt("invalid GID");
                        gids[i] = packed;
                    }
                    remaining -= (long) size * 4;
                    records.add(new Record(uuid, createdAt, tag == 1 ? "HAR" : "HEX", gids));
                }
                if (remaining != 0) throw corrupt("trailing data");
                long actual = checksum.getValue();
                long stored = in.readLong();
                if (actual != stored || in.read() != -1 || channel.size() != length) {
                    throw corrupt("checksum or length mismatch");
                }
                return Collections.unmodifiableList(records);
            }
        } catch (IOException failure) {
            throw new IOException("History could not be read; existing file preserved unchanged", failure);
        }
    }

    /**
     * Adds all supplied GIDs or throws, never truncating the newest result. Invalid caller input
     * throws IllegalArgumentException. Oldest complete records are evicted to fit both limits.
     * GIDs must be canonical ASCII decimal strings (no signs, whitespace or leading zeroes).
     */
    public synchronized Record add(String source, List<String> ids) throws IOException {
        if (!"HAR".equals(source) && !"HEX".equals(source)) {
            throw new IllegalArgumentException("Source must be HAR or HEX");
        }
        int[] gids = copyIds(ids);
        List<Record> previous = load();
        long now = Math.max(0L, System.currentTimeMillis());
        if (!previous.isEmpty()) now = Math.max(now, previous.get(0).createdAt);
        UUID uuid;
        do { uuid = UUID.randomUUID(); } while (contains(previous, uuid.toString()));
        Record newest = new Record(uuid, now, "HAR".equals(source) ? "HAR" : "HEX", gids);
        ArrayList<Record> next = new ArrayList<Record>(previous.size() + 1);
        next.add(newest);
        next.addAll(previous);
        long bytes = encodedSize(next);
        while (next.size() > MAX_RECORDS || bytes > MAX_DISK_BYTES) {
            if (next.size() == 1) throw new IOException("Newest history result exceeds disk budget");
            Record removed = next.remove(next.size() - 1);
            bytes -= RECORD_BYTES + (long) removed.gids.length * 4;
        }
        commit(next);
        return newest;
    }

    /** Removes an exact canonical record UUID. Unknown UUIDs are a no-op; paths are never accepted. */
    public synchronized void delete(String id) throws IOException {
        validateRecordId(id);
        List<Record> previous = load();
        ArrayList<Record> next = new ArrayList<Record>(previous.size());
        for (Record record : previous) if (!record.id.equals(id)) next.add(record);
        if (next.size() != previous.size()) commit(next);
    }

    /** Removes a bounded set of exact canonical record UUIDs in one atomic snapshot commit. */
    public synchronized int deleteAll(Collection<String> ids) throws IOException {
        if (ids == null) throw new IllegalArgumentException("Record IDs are required");
        HashSet<String> selected = new HashSet<String>();
        int supplied = 0;
        for (String id : ids) {
            if (++supplied > MAX_RECORDS) throw new IllegalArgumentException("At most 20 record IDs are allowed");
            validateRecordId(id);
            selected.add(id);
        }
        if (selected.isEmpty()) return 0;
        List<Record> previous = load();
        ArrayList<Record> next = new ArrayList<Record>(previous.size());
        int removed = 0;
        for (Record record : previous) {
            if (selected.contains(record.id)) removed++;
            else next.add(record);
        }
        if (removed > 0) commit(next);
        return removed;
    }

    /** Atomically clears valid history. Corruption is reported and is never silently erased. */
    public synchronized void clear() throws IOException {
        if (!load().isEmpty()) commit(Collections.<Record>emptyList());
    }

    private void ensureDirectory() throws IOException {
        Files.createDirectories(directory);
        if (!Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("History directory must be a real directory");
        }
    }

    private static IOException corrupt(String reason) {
        return new IOException("History is corrupt (" + reason + "); file preserved unchanged");
    }

    private static int[] copyIds(List<String> ids) {
        if (ids == null) throw new IllegalArgumentException("GID list is required");
        int size = ids.size();
        if (size < 0 || size > MAX_IDS_PER_RECORD) {
            throw new IllegalArgumentException("At most 200000 GIDs are allowed per record");
        }
        int[] result = new int[size];
        Iterator<?> iterator = ids.iterator();
        int index = 0;
        while (iterator.hasNext()) {
            if (index >= size) throw new IllegalArgumentException("GID list changed while copying");
            Object value = iterator.next();
            if (!(value instanceof String)) throw new IllegalArgumentException("Every GID must be a string");
            String text = (String) value;
            if (text.length() < 5 || text.length() > 10 || text.charAt(0) == '0') {
                throw new IllegalArgumentException("GID must be canonical decimal 10000..4000000000");
            }
            long gid = 0;
            for (int i = 0; i < text.length(); i++) {
                char c = text.charAt(i);
                if (c < '0' || c > '9') throw new IllegalArgumentException("GID must contain ASCII digits only");
                gid = gid * 10 + c - '0';
            }
            if (gid < MIN_GID || gid > MAX_GID) {
                throw new IllegalArgumentException("GID must be in 10000..4000000000");
            }
            result[index++] = (int) gid;
        }
        if (index != size) throw new IllegalArgumentException("GID list changed while copying");
        return result;
    }

    private static void validateRecordId(String id) {
        if (id == null || id.length() != 36) throw new IllegalArgumentException("Record UUID is required");
        try {
            if (!UUID.fromString(id).toString().equals(id)) throw new IllegalArgumentException("Invalid record UUID");
        } catch (IllegalArgumentException invalid) {
            throw new IllegalArgumentException("Invalid record UUID", invalid);
        }
    }

    private static boolean contains(List<Record> records, String id) {
        for (Record record : records) if (record.id.equals(id)) return true;
        return false;
    }

    private static long encodedSize(List<Record> records) {
        long bytes = HEADER_BYTES + CHECKSUM_BYTES;
        for (Record record : records) bytes += RECORD_BYTES + (long) record.gids.length * 4;
        return bytes;
    }

    private void commit(List<Record> records) throws IOException {
        if (records.size() > MAX_RECORDS || encodedSize(records) > MAX_DISK_BYTES) {
            throw new IOException("History exceeds storage limits");
        }
        Path temporary = Files.createTempFile(directory, "history-v1-", ".tmp");
        try {
            CRC32 checksum = new CRC32();
            try (FileChannel channel = FileChannel.open(temporary, StandardOpenOption.WRITE,
                    StandardOpenOption.TRUNCATE_EXISTING, LinkOption.NOFOLLOW_LINKS);
                    DataOutputStream out = new DataOutputStream(new CheckedOutputStream(
                            new BufferedOutputStream(Channels.newOutputStream(channel), 8192), checksum))) {
                out.writeInt(MAGIC);
                out.writeInt(VERSION);
                out.writeInt(records.size());
                for (Record record : records) {
                    UUID uuid = UUID.fromString(record.id);
                    out.writeLong(uuid.getMostSignificantBits());
                    out.writeLong(uuid.getLeastSignificantBits());
                    out.writeLong(record.createdAt);
                    out.writeByte("HAR".equals(record.source) ? 1 : 2);
                    out.writeInt(record.gids.length);
                    for (int gid : record.gids) out.writeInt(gid);
                }
                long value = checksum.getValue();
                out.writeLong(value);
                out.flush();
                channel.force(true);
            }
            try {
                Files.move(temporary, directory.resolve(FILE_NAME),
                        StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException unsupported) {
                throw new IOException("History requires atomic file replacement; previous history preserved", unsupported);
            }
        } catch (IOException failure) {
            try { Files.deleteIfExists(temporary); }
            catch (IOException cleanup) { failure.addSuppressed(cleanup); }
            throw failure;
        } catch (RuntimeException failure) {
            try { Files.deleteIfExists(temporary); }
            catch (IOException cleanup) { failure.addSuppressed(cleanup); }
            throw failure;
        }
    }

    /** Packed unsigned uint32 GIDs avoid retaining millions of separate String/character arrays. */
    private static final class PackedIds extends AbstractList<String> implements RandomAccess {
        private final int[] values;
        PackedIds(int[] values) { this.values = values; }
        @Override public int size() { return values.length; }
        @Override public String get(int index) {
            if (index < 0 || index >= values.length) throw new IndexOutOfBoundsException("GID index: " + index);
            return Long.toString(values[index] & 0xffffffffL);
        }
    }

    private static final class BoundedInputStream extends FilterInputStream {
        private long remaining;
        BoundedInputStream(InputStream input, long limit) { super(input); remaining = limit; }
        @Override public int read() throws IOException {
            if (remaining == 0) return -1;
            int value = in.read();
            if (value != -1) remaining--;
            return value;
        }
        @Override public int read(byte[] bytes, int offset, int length) throws IOException {
            if (length == 0) return 0;
            if (remaining == 0) return -1;
            int count = in.read(bytes, offset, (int) Math.min(remaining, length));
            if (count > 0) remaining -= count;
            return count;
        }
    }
}
