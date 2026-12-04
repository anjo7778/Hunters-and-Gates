package com.huntersandgates.evolution.time;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.DateTimeException;
import java.time.Instant;
import java.util.Objects;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Strict, bounded SavedData codec for the offline admission journal.
 * No server lifecycle hook, disk durability guarantee or reward owner
 * is installed by this class. Unknown data is preserved, not reset.
 */
public final class OfflineCalendarJournalSavedData extends SavedData {
    public static final String NAME = "huntersgates_offline_calendar";
    public static final int SCHEMA = 1;
    private static final int RESOLVED_SCHEMA = 2;
    private OfflineCalendarJournal state;
    private final CompoundTag original;

    private OfflineCalendarJournalSavedData(OfflineCalendarJournal state, CompoundTag original) {
        this.state = state;
        this.original = original == null ? null : original.copy();
    }

    public static OfflineCalendarJournalSavedData create(OfflineCalendarJournal state) {
        var data = new OfflineCalendarJournalSavedData(Objects.requireNonNull(state), null);
        data.setDirty(); return data;
    }

    public static OfflineCalendarJournalSavedData unreadableFile() {
        return new OfflineCalendarJournalSavedData(null, null);
    }

    public boolean healthy() { return state != null && original == null; }
    public boolean healthy(long seed) { return healthy() && state.worldSeed() == seed; }

    public OfflineCalendarJournal state() {
        if (!healthy()) throw new IllegalStateException("Offline journal is read-only");
        return state;
    }

    public void begin(OfflineCalendarJournal expected, Instant stoppedAt, UUID epoch, long revision,
            CalendarPosition point, LivingTimeSettings settings, OfflineProgressionPolicy policy) {
        requireCurrent(expected);
        update(expected.begin(stoppedAt, epoch, revision, point, settings, policy));
    }

    public void observe(OfflineCalendarJournal expected, UUID operation, Instant observedAt) {
        requireCurrent(expected);
        update(expected.observe(operation, observedAt));
    }

    public void discard(OfflineCalendarJournal expected, UUID operation) {
        requireCurrent(expected);
        update(expected.discard(operation));
    }

    public void resolve(OfflineCalendarJournal expected, OfflineCalendarBatch terminal) {
        requireCurrent(expected);
        update(expected.resolve(terminal));
    }

    private void requireCurrent(OfflineCalendarJournal expected) {
        if (!healthy() || state != expected) throw new IllegalStateException("Stale or read-only offline journal");
    }

    private void update(OfflineCalendarJournal next) {
        if (!state.equals(next)) { state = next; setDirty(); }
    }

    public static OfflineCalendarJournalSavedData load(CompoundTag root, HolderLookup.Provider registries) {
        try {
            int schema = integer(root, "schema");
            if (schema != SCHEMA && schema != RESOLVED_SCHEMA) throw new IllegalArgumentException("Unknown offline journal schema");
            var state = new OfflineCalendarJournal(number(root, "seed"), uuid(root, "journal"), number(root, "sequence"),
                    optionalInstant(root, "prior_through"),
                    has(root, "departure") ? readDeparture(compound(root, "departure")) : null,
                    optionalInstant(root, "first_return"), OfflineCalendarJournal.Status.valueOf(string(root, "status", 32)),
                    has(root, "resolution") ? readResolution(compound(root, "resolution")) : null);
            // Recompute the original admitted interval from its frozen inputs.
            // Exact tag equality also rejects unknown fields, wrong numeric types,
            // noncanonical fractions/identities, and tampered proposal totals.
            if (!root.equals(encode(state))) throw new IllegalArgumentException("Noncanonical offline journal");
            return new OfflineCalendarJournalSavedData(state, null);
        } catch (IllegalArgumentException | ArithmeticException | IllegalStateException | DateTimeException invalid) {
            return new OfflineCalendarJournalSavedData(null, root);
        }
    }

    @Override public CompoundTag save(CompoundTag ignored, HolderLookup.Provider registries) {
        if (original != null) return original.copy();
        if (!healthy()) throw new IllegalStateException("Cannot overwrite unreadable offline journal");
        return encode(state);
    }

    private static CompoundTag encode(OfflineCalendarJournal journal) {
        var root = new CompoundTag();
        root.putInt("schema", journal.resolution() == null ? SCHEMA : RESOLVED_SCHEMA); root.putLong("seed", journal.worldSeed());
        root.putString("journal", journal.journalId().toString());
        root.putLong("sequence", journal.sequence()); root.putString("status", journal.status().name());
        if (journal.priorSealedThrough() != null) root.putString("prior_through", journal.priorSealedThrough().toString());
        if (journal.departure() != null) root.put("departure", writeDeparture(journal.departure()));
        if (journal.firstReturn() != null) root.putString("first_return", journal.firstReturn().toString());
        if (journal.resolution() != null) root.put("resolution", writeResolution(journal.resolution()));
        var proposal = journal.proposal();
        if (proposal != null) {
            var tag = new CompoundTag();
            tag.putLong("observed_ticks", proposal.observedNativeTicks());
            tag.putLong("admitted_ticks", proposal.admittedNativeTicks());
            tag.putLong("excluded_ticks", proposal.excludedNativeTicks());
            tag.putLong("excluded_subtick_ns", proposal.excludedSubTickNanos());
            tag.put("end", writePosition(proposal.proposedEnd()));
            root.put("proposal", tag);
        }
        return root;
    }

    private static CompoundTag writeResolution(OfflineCalendarResolution receipt) {
        var tag = new CompoundTag();
        tag.putString("disposition", receipt.disposition().name()); tag.putLong("batch_revision", receipt.batchRevision());
        tag.putLong("committed_ticks", receipt.committedNativeTicks()); tag.putLong("cancelled_ticks", receipt.cancelledNativeTicks());
        tag.putLong("excluded_ticks", receipt.excludedNativeTicks()); tag.putLong("excluded_subtick_ns", receipt.excludedSubTickNanos());
        tag.putString("reason", receipt.reason());
        var owners = new ListTag(); receipt.requiredOwners().forEach(id -> owners.add(StringTag.valueOf(id)));
        tag.put("required_owners", owners);
        var digests = new CompoundTag(); receipt.committedOwnerDigests().forEach(digests::putString);
        tag.put("committed_owner_sha256", digests);
        return tag;
    }

    private static OfflineCalendarResolution readResolution(CompoundTag tag) {
        require(tag, "required_owners", Tag.TAG_LIST); require(tag, "reason", Tag.TAG_STRING);
        String reason = tag.getString("reason");
        if (reason.length() > 256) throw new IllegalArgumentException("Offline resolution reason exceeds capacity");
        var list = tag.getList("required_owners", Tag.TAG_STRING);
        if (list.isEmpty() || list.size() > OfflineCalendarBatch.MAX_OWNERS)
            throw new IllegalArgumentException("Offline resolution owner capacity exceeded");
        var owners = new ArrayList<String>();
        for (Tag owner : list) owners.add(owner.getAsString());
        var digestTag = compound(tag, "committed_owner_sha256"); var digests = new LinkedHashMap<String, String>();
        if (digestTag.size() > OfflineCalendarBatch.MAX_OWNERS) throw new IllegalArgumentException("Offline terminal fingerprint capacity exceeded");
        for (String key : digestTag.getAllKeys()) digests.put(key, string(digestTag, key, 64));
        return new OfflineCalendarResolution(OfflineCalendarBatch.Disposition.valueOf(string(tag, "disposition", 16)),
                number(tag, "batch_revision"), owners, number(tag, "committed_ticks"), number(tag, "cancelled_ticks"),
                number(tag, "excluded_ticks"), number(tag, "excluded_subtick_ns"), reason, digests);
    }

    private static CompoundTag writeDeparture(OfflineCalendarAdmission.Departure stop) {
        var tag = new CompoundTag();
        tag.putString("operation", stop.operationId().toString());
        tag.putString("stopped_at", stop.stoppedAt().toString());
        if (stop.clockEpoch() != null) tag.putString("epoch", stop.clockEpoch().toString());
        tag.putLong("revision", stop.settingsRevision());
        tag.put("position", writePosition(stop.position()));
        var settings = stop.settings(); var clock = new CompoundTag();
        clock.putBoolean("enabled", settings.enabled());
        clock.putInt("daylight", settings.daylightMinutes()); clock.putInt("night", settings.nightMinutes());
        clock.putInt("sunrise", settings.sunriseMinutes()); clock.putInt("sunset", settings.sunsetMinutes());
        tag.put("settings", clock);
        tag.putString("mode", stop.policy().mode().name());
        if (stop.policy().maximumCalendarDays() != null)
            tag.putString("cap", stop.policy().maximumCalendarDays().toString());
        return tag;
    }

    private static OfflineCalendarAdmission.Departure readDeparture(CompoundTag tag) {
        var clock = compound(tag, "settings");
        var settings = new LivingTimeSettings(bool(clock, "enabled"), integer(clock, "daylight"),
                integer(clock, "night"), integer(clock, "sunrise"), integer(clock, "sunset"));
        var policy = new OfflineProgressionPolicy(OfflineProgressionPolicy.Mode.valueOf(string(tag, "mode", 16)),
                has(tag, "cap") ? new BigDecimal(string(tag, "cap", 64)) : null);
        return new OfflineCalendarAdmission.Departure(uuid(tag, "operation"), Instant.parse(string(tag, "stopped_at", 48)),
                has(tag, "epoch") ? uuid(tag, "epoch") : null, number(tag, "revision"),
                readPosition(compound(tag, "position")), settings, policy);
    }

    private static CompoundTag writePosition(CalendarPosition position) {
        var tag = new CompoundTag();
        tag.putLong("day", position.solarDay()); tag.putString("phase", position.phase().name());
        tag.putString("numerator", position.numerator().toString());
        tag.putString("denominator", position.denominator().toString());
        return tag;
    }

    private static CalendarPosition readPosition(CompoundTag tag) {
        return new CalendarPosition(number(tag, "day"), CalendarPhase.valueOf(string(tag, "phase", 16)),
                new BigInteger(string(tag, "numerator", 78)), new BigInteger(string(tag, "denominator", 78)));
    }

    private static boolean has(CompoundTag tag, String key) { return tag.getAllKeys().contains(key); }
    private static void require(CompoundTag tag, String key, int type) {
        if (!tag.contains(key, type)) throw new IllegalArgumentException("Invalid offline journal field " + key);
    }
    private static CompoundTag compound(CompoundTag tag, String key) {
        require(tag, key, Tag.TAG_COMPOUND); return tag.getCompound(key);
    }
    private static int integer(CompoundTag tag, String key) {
        require(tag, key, Tag.TAG_INT); return tag.getInt(key);
    }
    private static long number(CompoundTag tag, String key) {
        require(tag, key, Tag.TAG_LONG); return tag.getLong(key);
    }
    private static boolean bool(CompoundTag tag, String key) {
        require(tag, key, Tag.TAG_BYTE);
        if (tag.getByte(key) != 0 && tag.getByte(key) != 1) throw new IllegalArgumentException("Invalid boolean " + key);
        return tag.getBoolean(key);
    }
    private static String string(CompoundTag tag, String key, int max) {
        require(tag, key, Tag.TAG_STRING); String value = tag.getString(key);
        if (value.isEmpty() || value.length() > max) throw new IllegalArgumentException("Invalid offline journal string " + key);
        return value;
    }
    private static UUID uuid(CompoundTag tag, String key) { return UUID.fromString(string(tag, key, 36)); }
    private static Instant optionalInstant(CompoundTag tag, String key) {
        return has(tag, key) ? Instant.parse(string(tag, key, 48)) : null;
    }
}
