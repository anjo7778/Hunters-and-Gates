package com.huntersandgates.evolution.time;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;

/**
 * Sole disk owner of the opt-in stopped-world audit. This separate file uses
 * the existing journal codec, but is not registered in native SavedData's
 * asynchronous/ordinary save lifecycle. Seal the first return before the
 * running session is permitted to record another departure.
 */
public final class OfflineCalendarAuditStore {
    public static final String FILE_NAME = "huntersgates_offline_calendar_audit.nbt";
    private static final long READ_LIMIT = 64L * 1024L;
    private static final int SCHEMA = 1;

    /** Only disabled-policy receipts are accepted by this runtime adapter. */
    public record Checkpoint(boolean capturing, OfflineCalendarJournal journal) {
        public Checkpoint {
            Objects.requireNonNull(journal);
            if (journal.departure() != null && journal.departure().policy().mode() != OfflineProgressionPolicy.Mode.DISABLED
                    || journal.pending() || !capturing && journal.status() == OfflineCalendarJournal.Status.STOPPED)
                throw new IllegalArgumentException("The audit cannot activate or replace pending offline gameplay");
        }
        public static Checkpoint create(long seed, UUID journalId) {
            return new Checkpoint(true, OfflineCalendarJournal.empty(seed, journalId));
        }
        public Checkpoint opened(Instant now) {
            if (journal.status() != OfflineCalendarJournal.Status.STOPPED) return this;
            return new Checkpoint(capturing, journal.observe(journal.departure().operationId(), now));
        }
        public Checkpoint withCapture(boolean enabled) {
            if (journal.status() == OfflineCalendarJournal.Status.STOPPED)
                throw new IllegalStateException("Seal the original return before changing audit capture");
            return new Checkpoint(enabled, journal);
        }
        public Checkpoint stopped(Instant now, UUID epoch, long revision,
                CalendarPosition position, LivingTimeSettings settings) {
            if (!capturing) return this;
            return new Checkpoint(true, journal.begin(now, epoch, revision, position,
                    settings, OfflineProgressionPolicy.disabled()));
        }
    }

    /** Missing is distinct from invalid/unreadable. Never overwrite the latter. */
    public static Checkpoint read(Path path, long seed) throws IOException {
        if (Files.notExists(path, LinkOption.NOFOLLOW_LINKS)) return null;
        if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS) || Files.size(path) > READ_LIMIT)
            throw new IOException("Unsupported offline audit file");
        var root = NbtIo.readCompressed(path, NbtAccounter.create(READ_LIMIT));
        try {
            if (root == null || !root.contains("schema", Tag.TAG_INT) || root.getInt("schema") != SCHEMA
                    || !root.contains("capturing", Tag.TAG_BYTE) || !root.contains("journal", Tag.TAG_COMPOUND))
                throw new IllegalArgumentException("Invalid offline audit schema");
            var saved = OfflineCalendarJournalSavedData.load(root.getCompound("journal"), null);
            if (!saved.healthy(seed)) throw new IllegalArgumentException("Unreadable or foreign offline journal");
            var checkpoint = new Checkpoint(root.getBoolean("capturing"), saved.state());
            if (!root.equals(encode(checkpoint))) throw new IllegalArgumentException("Noncanonical offline audit");
            return checkpoint;
        } catch (RuntimeException invalid) {
            throw new IOException("Offline audit preserved read-only", invalid);
        }
    }

    /**
     * Compare the exact old record, write a sibling temporary file, force it,
     * then atomically replace and verify. No fallback to in-place replacement.
     * Native world locking and the owning server thread serialize writers.
     * This is not a multi-domain transaction or a power-loss guarantee.
     */
    public static void commit(Path path, long seed, Checkpoint expected, Checkpoint next) throws IOException {
        Objects.requireNonNull(next);
        if (next.journal().worldSeed() != seed || expected != null && expected.journal().worldSeed() != seed)
            throw new IOException("Offline audit belongs to a different world");
        if (!Objects.equals(expected, read(path, seed))) throw new IOException("Offline audit changed on disk");
        if (next.equals(expected)) return;
        Files.createDirectories(path.getParent());
        Path temp = Files.createTempFile(path.getParent(), "hg-offline-audit-", ".tmp");
        try {
            NbtIo.writeCompressed(encode(next), temp);
            try (var channel = FileChannel.open(temp, StandardOpenOption.WRITE)) { channel.force(true); }
            if (!next.equals(read(temp, seed))) throw new IOException("Offline audit temporary checkpoint differs");
            if (!Objects.equals(expected, read(path, seed))) throw new IOException("Offline audit changed before replace");
            Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            if (!next.equals(read(path, seed))) throw new IOException("Offline audit committed checkpoint differs");
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private static CompoundTag encode(Checkpoint checkpoint) {
        var root = new CompoundTag();
        root.putInt("schema", SCHEMA); root.putBoolean("capturing", checkpoint.capturing());
        root.put("journal", OfflineCalendarJournalSavedData.create(checkpoint.journal()).save(new CompoundTag(), null));
        return root;
    }

    private OfflineCalendarAuditStore() {}
}
