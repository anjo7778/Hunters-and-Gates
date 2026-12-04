package com.huntersandgates.evolution.time;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

/**
 * Durable opt-in configuration, frozen clean departure and terminal consumption.
 * The first supported gameplay scope explicitly selects ecology and its civil
 * calendar. Other policy modes are rejected until their original owners exist.
 * This store never performs simulation or adopts a world on a read.
 */
public final class OfflineCalendarGameplayStore {
    public static final String FILE_NAME = "huntersgates_offline_calendar_gameplay.nbt";
    public static final String BATCH_FILE_NAME = "huntersgates_offline_calendar_batch.nbt";
    private static final int SCHEMA = 1;
    private static final long MAX_BYTES = 64L * 1024L;
    private static final List<String> ECOLOGY_DOMAINS = List.of("calendar", "monster_ecology");
    private final Path file;
    private final long seed;

    public record Configuration(OfflineProgressionPolicy policy, List<String> domains) {
        public Configuration {
            Objects.requireNonNull(policy); domains = List.copyOf(domains);
            if (policy.mode() == OfflineProgressionPolicy.Mode.DISABLED
                    ? policy.maximumCalendarDays() != null || !domains.isEmpty()
                    : policy.mode() != OfflineProgressionPolicy.Mode.LIMITED || !domains.equals(ECOLOGY_DOMAINS))
                throw new IllegalArgumentException("Only disabled or explicitly selected Limited ecology is supported");
        }
        public static Configuration disabled() { return new Configuration(OfflineProgressionPolicy.disabled(), List.of()); }
        public static Configuration limited(BigDecimal cap) {
            return new Configuration(new OfflineProgressionPolicy(OfflineProgressionPolicy.Mode.LIMITED, cap), ECOLOGY_DOMAINS);
        }
        public boolean enabled() { return policy.mode() != OfflineProgressionPolicy.Mode.DISABLED; }
    }

    /** These original-owner choices belong to departure, never to a later config edit or login. */
    public record Frozen(long configurationRevision, List<String> domains, boolean monsterGrowthEnabled,
            long growthSettingsRevision, long departureEcologyDay, long nativeGameTime,
            String ecologySnapshotSha256, String livingTimeSnapshotSha256, String nativeSolarSnapshotSha256,
            String protectionSnapshotSha256) {
        public Frozen {
            domains = List.copyOf(domains);
            if (configurationRevision < 0 || !domains.equals(ECOLOGY_DOMAINS) || growthSettingsRevision < 0
                    || departureEcologyDay < 0 || departureEcologyDay > CalendarPosition.MAX_SOLAR_DAY || nativeGameTime < 0
                    || !digest(ecologySnapshotSha256) || !digest(livingTimeSnapshotSha256) || !digest(nativeSolarSnapshotSha256)
                    || !digest(protectionSnapshotSha256))
                throw new IllegalArgumentException("Unsupported frozen offline departure");
        }
        private static boolean digest(String value) { return value != null && value.matches("[a-f0-9]{64}"); }
    }

    public record Checkpoint(long revision, long configurationRevision, Configuration configuration,
            OfflineCalendarJournal journal, Frozen departure) {
        public Checkpoint {
            Objects.requireNonNull(configuration); Objects.requireNonNull(journal);
            if (revision < 0 || configurationRevision < 0 || configurationRevision > revision
                    || (journal.status() == OfflineCalendarJournal.Status.EMPTY) != (departure == null)
                    || journal.status() == OfflineCalendarJournal.Status.DISCARDED)
                throw new IllegalArgumentException("Inconsistent offline gameplay checkpoint");
            if (departure != null) {
                if (departure.configurationRevision() > configurationRevision
                        || journal.departure().policy().mode() != OfflineProgressionPolicy.Mode.LIMITED)
                    throw new IllegalArgumentException("Offline departure is not a supported frozen policy");
                if (journal.status() == OfflineCalendarJournal.Status.STOPPED || journal.pending()) {
                    if (departure.configurationRevision() != configurationRevision
                            || !configuration.policy().equals(journal.departure().policy())
                            || !configuration.domains().equals(departure.domains()))
                        throw new IllegalArgumentException("Unresolved offline choices cannot change");
                }
            }
        }

        public static Checkpoint create(long seed, UUID journalId, Configuration configuration) {
            return new Checkpoint(0, 0, configuration, OfflineCalendarJournal.empty(seed, journalId), null);
        }

        public Checkpoint configure(Configuration next) {
            Objects.requireNonNull(next);
            if (configuration.equals(next)) return this;
            if (journal.status() == OfflineCalendarJournal.Status.STOPPED || journal.pending())
                throw new IllegalStateException("Resolve the original offline interval before changing its configuration");
            return new Checkpoint(Math.addExact(revision, 1), Math.addExact(configurationRevision, 1), next, journal, departure);
        }

        /** Call only after the original native shutdown snapshots have durably completed. */
        public Checkpoint stopped(Instant now, UUID epoch, long clockRevision, CalendarPosition position,
                LivingTimeSettings clockSettings, boolean growthEnabled, long growthRevision, long ecologyDay, long nativeGameTime,
                String ecologySnapshotSha256, String livingTimeSnapshotSha256, String nativeSolarSnapshotSha256,
                String protectionSnapshotSha256) {
            if (!configuration.enabled()) return this;
            var frozen = new Frozen(configurationRevision, configuration.domains(), growthEnabled, growthRevision, ecologyDay, nativeGameTime,
                    ecologySnapshotSha256, livingTimeSnapshotSha256, nativeSolarSnapshotSha256, protectionSnapshotSha256);
            var stopped = journal.begin(now, epoch, clockRevision, position, clockSettings, configuration.policy());
            return new Checkpoint(Math.addExact(revision, 1), configurationRevision, configuration, stopped, frozen);
        }

        /** The sealed first observation owns the entire absent interval, including its excluded tail. */
        public Checkpoint opened(Instant now) {
            if (journal.status() != OfflineCalendarJournal.Status.STOPPED) return this;
            var observed = journal.observe(journal.departure().operationId(), now);
            return new Checkpoint(Math.addExact(revision, 1), configurationRevision, configuration, observed, departure);
        }

        public Checkpoint resolved(OfflineCalendarBatch terminal) {
            var consumed = journal.resolve(terminal);
            if (consumed == journal) return this;
            return new Checkpoint(Math.addExact(revision, 1), configurationRevision, configuration, consumed, departure);
        }
    }

    public OfflineCalendarGameplayStore(Path file, long seed) {
        this.file = Objects.requireNonNull(file).toAbsolutePath().normalize(); this.seed = seed;
    }
    public Path batchPath() { return file.resolveSibling(BATCH_FILE_NAME); }
    public OfflineCalendarBatchStore batches() { return new OfflineCalendarBatchStore(batchPath(), seed); }
    public Checkpoint read() throws IOException { return read(file); }

    private Checkpoint read(Path path) throws IOException {
        if (Files.notExists(path, LinkOption.NOFOLLOW_LINKS)) return null;
        if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS) || Files.size(path) > MAX_BYTES)
            throw new IOException("Unsupported offline gameplay checkpoint");
        try {
            var root = NbtIo.readCompressed(path, NbtAccounter.create(MAX_BYTES));
            var result = decode(root);
            if (result.journal().worldSeed() != seed || !root.equals(encode(result)))
                throw new IllegalArgumentException("Foreign or noncanonical offline gameplay checkpoint");
            return result;
        } catch (RuntimeException invalid) {
            throw new IOException("Offline gameplay checkpoint preserved read-only", invalid);
        }
    }

    /** Atomic forced compare-and-swap; no in-place or non-atomic fallback is accepted. */
    public void commit(Checkpoint expected, Checkpoint next) throws IOException {
        Objects.requireNonNull(next);
        if (next.journal().worldSeed() != seed || !Objects.equals(expected, read()))
            throw new IOException("Stale or foreign offline gameplay checkpoint");
        if (next.equals(expected)) return;
        try { verifyTransition(expected, next); }
        catch (RuntimeException invalid) { throw new IOException("Invalid offline gameplay transition", invalid); }
        Files.createDirectories(file.getParent());
        Path temporary = Files.createTempFile(file.getParent(), "hg-offline-gameplay-", ".tmp");
        try {
            var encoded = encode(next);
            if (encoded.sizeInBytes() > MAX_BYTES) throw new IOException("Offline gameplay checkpoint capacity exceeded");
            NbtIo.writeCompressed(encoded, temporary);
            try (var channel = FileChannel.open(temporary, StandardOpenOption.WRITE)) { channel.force(true); }
            if (!next.equals(read(temporary))) throw new IOException("Offline temporary gameplay checkpoint differs");
            if (!Objects.equals(expected, read())) throw new IOException("Offline gameplay checkpoint changed before replace");
            Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            if (!next.equals(read())) throw new IOException("Offline durable gameplay checkpoint differs");
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    /**
     * Call after the terminal journal seal. A process interruption before or
     * after unlink leaves either the same proved terminal file or no file. The
     * durable consumed journal prevents re-admission in either case.
     */
    public void retireTerminal(Checkpoint expected) throws IOException {
        if (!Objects.equals(expected, read())) throw new IOException("Offline terminal seal changed before retirement");
        var batch = batches().read();
        if (batch == null) return;
        if (expected == null || expected.journal().resolution() == null)
            throw new IOException("Offline terminal batch has not been durably consumed");
        batches().retire(batch, expected.journal());
    }

    private void requireNoBatch() throws IOException {
        if (batches().read() != null) throw new IOException("Retire the consumed offline batch before editing configuration or recording another stop");
    }

    private void verifyTransition(Checkpoint before, Checkpoint after) throws IOException {
        if (before == null) {
            requireNoBatch();
            if (!after.equals(Checkpoint.create(seed, after.journal().journalId(), after.configuration())))
                throw new IOException("Initial offline gameplay configuration cannot invent a departure or receipt");
            return;
        }
        if (after.revision() != Math.addExact(before.revision(), 1))
            throw new IOException("Offline gameplay checkpoint revision did not advance exactly once");
        Checkpoint expected;
        if (before.journal().equals(after.journal())) {
            requireNoBatch();
            expected = before.configure(after.configuration());
        } else if (before.journal().status() == OfflineCalendarJournal.Status.STOPPED) {
            if (after.journal().firstReturn() == null) throw new IOException("Offline first return is missing");
            expected = before.opened(after.journal().firstReturn());
        } else if (after.journal().status() == OfflineCalendarJournal.Status.STOPPED) {
            requireNoBatch();
            var stop = Objects.requireNonNull(after.journal().departure()); var frozen = Objects.requireNonNull(after.departure());
            expected = before.stopped(stop.stoppedAt(), stop.clockEpoch(), stop.settingsRevision(), stop.position(), stop.settings(),
                    frozen.monsterGrowthEnabled(), frozen.growthSettingsRevision(), frozen.departureEcologyDay(), frozen.nativeGameTime(),
                    frozen.ecologySnapshotSha256(), frozen.livingTimeSnapshotSha256(), frozen.nativeSolarSnapshotSha256(), frozen.protectionSnapshotSha256());
        } else if (before.journal().pending() && after.journal().resolution() != null) {
            var batch = batches().read();
            if (batch == null) throw new IOException("Offline terminal proof is absent from its original durable batch path");
            expected = before.resolved(batch);
        } else {
            throw new IOException("Unsupported offline gameplay transition");
        }
        if (!expected.equals(after)) throw new IOException("Offline gameplay transition changed frozen admission or terminal proof");
    }

    private static CompoundTag encode(Checkpoint state) {
        var root = new CompoundTag(); root.putInt("schema", SCHEMA); root.putLong("revision", state.revision());
        root.putLong("configuration_revision", state.configurationRevision());
        var config = new CompoundTag(); config.putString("mode", state.configuration().policy().mode().name());
        if (state.configuration().policy().maximumCalendarDays() != null)
            config.putString("cap", state.configuration().policy().maximumCalendarDays().toString());
        config.put("domains", strings(state.configuration().domains())); root.put("configuration", config);
        root.put("journal", OfflineCalendarJournalSavedData.create(state.journal()).save(new CompoundTag(), null));
        if (state.departure() != null) {
            var frozen = state.departure(); var tag = new CompoundTag();
            tag.putLong("configuration_revision", frozen.configurationRevision()); tag.put("domains", strings(frozen.domains()));
            tag.putBoolean("monster_growth", frozen.monsterGrowthEnabled()); tag.putLong("growth_revision", frozen.growthSettingsRevision());
            tag.putLong("ecology_day", frozen.departureEcologyDay()); tag.putLong("native_game_time", frozen.nativeGameTime());
            tag.putString("ecology_sha256", frozen.ecologySnapshotSha256()); tag.putString("living_time_sha256", frozen.livingTimeSnapshotSha256());
            tag.putString("native_solar_sha256", frozen.nativeSolarSnapshotSha256());
            tag.putString("protection_sha256", frozen.protectionSnapshotSha256());
            root.put("departure", tag);
        }
        return root;
    }

    private static Checkpoint decode(CompoundTag root) {
        if (integer(root, "schema") != SCHEMA) throw new IllegalArgumentException("Unsupported offline gameplay schema");
        var config = compound(root, "configuration");
        var policy = new OfflineProgressionPolicy(OfflineProgressionPolicy.Mode.valueOf(string(config, "mode", 16)),
                config.contains("cap") ? new BigDecimal(string(config, "cap", 64)) : null);
        var configuration = new Configuration(policy, readStrings(config, "domains"));
        var journal = OfflineCalendarJournalSavedData.load(compound(root, "journal"), null);
        if (!journal.healthy()) throw new IllegalArgumentException("Offline gameplay journal is unreadable");
        Frozen frozen = null;
        if (root.contains("departure")) {
            var tag = compound(root, "departure");
            frozen = new Frozen(number(tag, "configuration_revision"), readStrings(tag, "domains"), bool(tag, "monster_growth"),
                    number(tag, "growth_revision"), number(tag, "ecology_day"), number(tag, "native_game_time"),
                    string(tag, "ecology_sha256", 64), string(tag, "living_time_sha256", 64), string(tag, "native_solar_sha256", 64),
                    string(tag, "protection_sha256", 64));
        }
        return new Checkpoint(number(root, "revision"), number(root, "configuration_revision"), configuration, journal.state(), frozen);
    }

    private static ListTag strings(List<String> values) {
        var list = new ListTag(); values.forEach(value -> list.add(StringTag.valueOf(value))); return list;
    }
    private static List<String> readStrings(CompoundTag tag, String key) {
        require(tag, key, Tag.TAG_LIST); var list = tag.getList(key, Tag.TAG_STRING);
        if (list.size() > OfflineCalendarBatch.MAX_OWNERS) throw new IllegalArgumentException("Offline owner capacity exceeded");
        return list.stream().map(Tag::getAsString).toList();
    }
    private static void require(CompoundTag tag, String key, int type) {
        if (tag == null || !tag.contains(key, type)) throw new IllegalArgumentException("Invalid offline gameplay field " + key);
    }
    private static CompoundTag compound(CompoundTag tag, String key) { require(tag, key, Tag.TAG_COMPOUND); return tag.getCompound(key); }
    private static int integer(CompoundTag tag, String key) { require(tag, key, Tag.TAG_INT); return tag.getInt(key); }
    private static long number(CompoundTag tag, String key) { require(tag, key, Tag.TAG_LONG); return tag.getLong(key); }
    private static boolean bool(CompoundTag tag, String key) {
        require(tag, key, Tag.TAG_BYTE);
        if (tag.getByte(key) != 0 && tag.getByte(key) != 1) throw new IllegalArgumentException("Invalid offline gameplay boolean");
        return tag.getBoolean(key);
    }
    private static String string(CompoundTag tag, String key, int max) {
        require(tag, key, Tag.TAG_STRING); String value = tag.getString(key);
        if (value.isEmpty() || value.length() > max) throw new IllegalArgumentException("Invalid offline gameplay string");
        return value;
    }
}
