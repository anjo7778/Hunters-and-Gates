package com.huntersandgates.evolution.time;

import com.huntersandgates.monster.MonsterDiplomacy;
import com.huntersandgates.monster.MonsterDifficultyPolicy;
import com.huntersandgates.monster.MonsterEssenceGrowth;
import com.huntersandgates.monster.MonsterDisasters;
import com.huntersandgates.monster.MonsterSocietyState;
import java.util.Objects;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/**
 * Detached planning for the existing monster ecology owner only. Its native
 * kernel owns finite supplies, population, practice receipts and the day cursor
 * in one snapshot. This class never edits SavedData, advances the calendar,
 * recovers a physical lease or enables an offline runtime.
 *
 * The transaction owner must bind the request to the admitted interval, retain
 * this wrapper while planning, and install only {@link Snapshot#nativeOwner()}
 * after every required domain and player protection has passed. Society,
 * hunters, guilds, economy and native gate owners need their own adapters.
 */
public final class OfflineCalendarMonsterPlanner {
    private static final int VERSION = 3;
    private static final Set<String> OWNER_KEYS = Set.of("schema", "state");
    private static final Set<String> SNAPSHOT_KEYS = Set.of("version", "mode", "ecologySelected",
            "baseEcologyDay", "targetEcologyDay", "growthEnabled", "totalWorkUnits", "nativeOwner");
    private static final Set<String> POLICY_SNAPSHOT_KEYS = Set.of("version", "mode", "ecologySelected",
            "baseEcologyDay", "targetEcologyDay", "growthEnabled", "totalWorkUnits", "nativeOwner",
            "difficultyRevision", "difficultyMode", "difficultyAfterDay");
    private static final Set<String> ESSENCE_SNAPSHOT_KEYS = Set.of("version", "mode", "ecologySelected",
            "baseEcologyDay", "targetEcologyDay", "growthEnabled", "totalWorkUnits", "nativeOwner",
            "difficultyRevision", "difficultyMode", "difficultyAfterDay", "essenceProfile", "essenceRevision",
            "essenceEnabled", "essenceAdoptedAfterDay", "essenceSelectedAfterDay");

    public enum Code {
        CLEAR, POLICY_DISABLED, PASSIVE_KERNEL_UNSUPPORTED, DOMAIN_NOT_SELECTED,
        INVALID_NATIVE_SNAPSHOT, BASE_DAY_MISMATCH, NATIVE_WORK_PENDING,
        PHYSICAL_LEASE, ACTIVE_NATIVE_OBJECTIVE, UNRESOLVED_NATIVE_CRISIS,
        COLONY_CAPACITY, RELATION_CAPACITY, IDENTITY_CAPACITY,
        SETTLEMENT_CAPACITY, COUNTER_CAPACITY, SNAPSHOT_CAPACITY, NATIVE_KERNEL_REJECTED, DIFFICULTY_CHANGED, ESSENCE_POLICY_CHANGED
    }

    public record Check(Code code, String reason) {
        public Check { Objects.requireNonNull(code); Objects.requireNonNull(reason); }
        public boolean clear() { return code == Code.CLEAR; }
    }

    /** An ecology day is explicit; a solar date is never guessed to be a native ecology day. */
    public record Request(OfflineProgressionPolicy.Mode mode, boolean ecologySelected,
            long baseEcologyDay, long targetEcologyDay, boolean growthEnabled, MonsterDifficultyPolicy difficulty,
            MonsterEssenceGrowth.Policy essence) {
        public Request(OfflineProgressionPolicy.Mode mode, boolean ecologySelected,
                long baseEcologyDay, long targetEcologyDay, boolean growthEnabled) {
            this(mode, ecologySelected, baseEcologyDay, targetEcologyDay, growthEnabled, MonsterDifficultyPolicy.legacy());
        }
        public Request(OfflineProgressionPolicy.Mode mode, boolean ecologySelected,
                long baseEcologyDay, long targetEcologyDay, boolean growthEnabled, MonsterDifficultyPolicy difficulty) {
            this(mode, ecologySelected, baseEcologyDay, targetEcologyDay, growthEnabled, difficulty, MonsterEssenceGrowth.Policy.absent());
        }
        public Request {
            Objects.requireNonNull(mode); Objects.requireNonNull(difficulty); Objects.requireNonNull(essence);
            if (baseEcologyDay < 0 || targetEcologyDay < baseEcologyDay || difficulty.selectedAfterDay() > baseEcologyDay
                    || essence.selectedAfterDay() > baseEcologyDay)
                throw new IllegalArgumentException("Invalid offline ecology interval");
        }
    }

    /** Metadata belongs to this planning wrapper, never to the native owner's schema. */
    public record Snapshot(Request request, long totalWorkUnits, CompoundTag nativeOwner) {
        public Snapshot {
            Objects.requireNonNull(request);
            if (totalWorkUnits < 0) throw new IllegalArgumentException("Negative ecology work receipt");
            nativeOwner = Objects.requireNonNull(nativeOwner).copy();
        }
        @Override public CompoundTag nativeOwner() { return nativeOwner.copy(); }

        public CompoundTag toTag() {
            var tag = new CompoundTag();
            tag.putInt("version", request.essence().adopted() ? VERSION : request.difficulty().adopted() ? 2 : 1);
            tag.putString("mode", request.mode().name());
            tag.putBoolean("ecologySelected", request.ecologySelected());
            tag.putLong("baseEcologyDay", request.baseEcologyDay());
            tag.putLong("targetEcologyDay", request.targetEcologyDay());
            tag.putBoolean("growthEnabled", request.growthEnabled());
            tag.putLong("totalWorkUnits", totalWorkUnits);
            tag.put("nativeOwner", nativeOwner.copy());
            if (request.difficulty().adopted() || request.essence().adopted()) {
                tag.putLong("difficultyRevision", request.difficulty().revision());
                tag.putString("difficultyMode", request.difficulty().mode().name());
                tag.putLong("difficultyAfterDay", request.difficulty().selectedAfterDay());
            }
            if (request.essence().adopted()) {
                tag.putString("essenceProfile", MonsterEssenceGrowth.PROFILE);
                tag.putLong("essenceRevision", request.essence().revision());
                tag.putBoolean("essenceEnabled", request.essence().enabled());
                tag.putLong("essenceAdoptedAfterDay", request.essence().adoptedAfterDay());
                tag.putLong("essenceSelectedAfterDay", request.essence().selectedAfterDay());
            }
            return tag;
        }

        public static Snapshot fromTag(CompoundTag tag) {
            Objects.requireNonNull(tag);
            if (!tag.contains("version", Tag.TAG_INT) || tag.getInt("version") < 1 || tag.getInt("version") > VERSION
                    || !tag.getAllKeys().equals(tag.getInt("version") == 1 ? SNAPSHOT_KEYS
                        : tag.getInt("version") == 2 ? POLICY_SNAPSHOT_KEYS : ESSENCE_SNAPSHOT_KEYS)
                    || !tag.contains("mode", Tag.TAG_STRING)
                    || !booleanField(tag, "ecologySelected") || !booleanField(tag, "growthEnabled")
                    || !tag.contains("baseEcologyDay", Tag.TAG_LONG)
                    || !tag.contains("targetEcologyDay", Tag.TAG_LONG)
                    || !tag.contains("totalWorkUnits", Tag.TAG_LONG)
                    || !tag.contains("nativeOwner", Tag.TAG_COMPOUND)
                    || tag.sizeInBytes() > MonsterSocietyState.MAX_BYTES + 4_096)
                throw new IllegalArgumentException("Unreadable offline ecology wrapper");
            var difficulty = MonsterDifficultyPolicy.legacy();
            if (tag.getInt("version") >= 2) {
                if (!tag.contains("difficultyRevision", Tag.TAG_LONG) || !tag.contains("difficultyAfterDay", Tag.TAG_LONG)
                        || !tag.contains("difficultyMode", Tag.TAG_STRING) || tag.getString("difficultyMode").length() > 16)
                    throw new IllegalArgumentException("Unreadable offline monster difficulty");
                difficulty = new MonsterDifficultyPolicy(tag.getLong("difficultyRevision"),
                        MonsterDifficultyPolicy.Mode.valueOf(tag.getString("difficultyMode")), tag.getLong("difficultyAfterDay"));
                if (tag.getInt("version") == 2 && !difficulty.adopted())
                    throw new IllegalArgumentException("Legacy difficulty requires the original version-one wrapper");
            }
            var essence = MonsterEssenceGrowth.Policy.absent();
            if (tag.getInt("version") == 3) {
                if (!tag.contains("essenceProfile", Tag.TAG_STRING) || !MonsterEssenceGrowth.PROFILE.equals(tag.getString("essenceProfile"))
                        || !tag.contains("essenceRevision", Tag.TAG_LONG) || !booleanField(tag, "essenceEnabled")
                        || !tag.contains("essenceAdoptedAfterDay", Tag.TAG_LONG) || !tag.contains("essenceSelectedAfterDay", Tag.TAG_LONG))
                    throw new IllegalArgumentException("Unreadable offline essence growth policy");
                essence = new MonsterEssenceGrowth.Policy(tag.getLong("essenceRevision"), tag.getBoolean("essenceEnabled"),
                        tag.getLong("essenceAdoptedAfterDay"), tag.getLong("essenceSelectedAfterDay"));
                if (!essence.adopted()) throw new IllegalArgumentException("Absent essence policy requires its original wrapper");
            }
            return new Snapshot(new Request(OfflineProgressionPolicy.Mode.valueOf(tag.getString("mode")),
                    tag.getBoolean("ecologySelected"), tag.getLong("baseEcologyDay"),
                    tag.getLong("targetEcologyDay"), tag.getBoolean("growthEnabled"), difficulty, essence),
                    tag.getLong("totalWorkUnits"), tag.getCompound("nativeOwner"));
        }
    }

    /** Blocked candidates retain the exact incoming snapshot, with no partially accepted work. */
    public record Work(Check check, boolean ready, int workUnits, long reachedEcologyDay, Snapshot snapshot) {
        public Work {
            Objects.requireNonNull(check); Objects.requireNonNull(snapshot);
            if (workUnits < 0 || workUnits > MonsterSocietyState.MAX_VISITS || reachedEcologyDay < -1
                    || ready && !check.clear()) throw new IllegalArgumentException("Invalid ecology planning result");
        }
    }

    public static Work stage(CompoundTag original, Request request, int maxVisits) {
        return stage(new Snapshot(request, 0, original), maxVisits);
    }

    public static Work stage(Snapshot original, int maxVisits) {
        Objects.requireNonNull(original);
        if (maxVisits < 0 || maxVisits > MonsterSocietyState.MAX_VISITS)
            throw new IllegalArgumentException("Invalid offline ecology work budget");
        Request request = original.request();
        if (request.mode() == OfflineProgressionPolicy.Mode.DISABLED)
            return blocked(Code.POLICY_DISABLED, "Offline progression is disabled", original, 0, -1);
        if (request.mode() == OfflineProgressionPolicy.Mode.PASSIVE)
            return blocked(Code.PASSIVE_KERNEL_UNSUPPORTED,
                    "The native ecology kernel includes conflict and cannot serve passive progression", original, 0, -1);
        if (!request.ecologySelected())
            return blocked(Code.DOMAIN_NOT_SELECTED, "The ecology domain was not explicitly selected", original, 0, -1);

        CompoundTag owner = original.nativeOwner();
        if (!owner.getAllKeys().equals(OWNER_KEYS) || !owner.contains("schema", Tag.TAG_INT)
                || owner.getInt("schema") != 1 || !owner.contains("state", Tag.TAG_BYTE_ARRAY))
            return blocked(Code.INVALID_NATIVE_SNAPSHOT, "Unknown native ecology owner schema", original, 0, -1);
        byte[] bytes = owner.getByteArray("state");
        if (bytes.length > MonsterSocietyState.MAX_BYTES)
            return blocked(Code.SNAPSHOT_CAPACITY, "Native ecology snapshot exceeds its storage capacity", original, 0, -1);
        MonsterSocietyState state;
        try { state = MonsterSocietyState.decode(bytes); }
        catch (RuntimeException invalid) {
            return blocked(Code.INVALID_NATIVE_SNAPSHOT, "Native ecology snapshot failed validation", original, 0, -1);
        }
        long reached = state.completedDay();
        if (!state.difficulty().equals(request.difficulty()))
            return blocked(Code.DIFFICULTY_CHANGED, "Native monster difficulty differs from its frozen offline request", original, 0, reached);
        if (!state.essenceGrowth().policy().equals(request.essence()))
            return blocked(Code.ESSENCE_POLICY_CHANGED, "Native essence growth differs from its frozen offline request", original, 0, reached);
        if (reached < request.baseEcologyDay() || reached > request.targetEcologyDay()
                || original.totalWorkUnits() == 0 && reached != request.baseEcologyDay()
                || state.summary().pending() && reached == request.targetEcologyDay())
            return blocked(Code.BASE_DAY_MISMATCH, "Native ecology progress does not match the frozen interval", original, 0, reached);
        if (original.totalWorkUnits() == 0 && state.summary().pending())
            return blocked(Code.NATIVE_WORK_PENDING, "The native owner must finish its existing partial day first", original, 0, reached);
        long delta = reached - request.baseEcologyDay();
        if (!state.colonies().isEmpty() && (delta > original.totalWorkUnits() / 2
                || state.summary().pending() && original.totalWorkUnits() - delta * 2 == 0))
            return blocked(Code.BASE_DAY_MISMATCH, "Ecology cursor exceeds its saved work receipt", original, 0, reached);

        Check protection = blocker(state);
        if (!protection.clear()) return new Work(protection, false, 0, reached, original);
        if (reached == request.targetEcologyDay()) return new Work(clear(), true, 0, reached, original);
        if (maxVisits == 0) return new Work(clear(), false, 0, reached, original);
        if (original.totalWorkUnits() > Long.MAX_VALUE - maxVisits)
            return blocked(Code.COUNTER_CAPACITY, "The ecology work receipt needs a larger counter", original, 0, reached);

        int used = 0;
        try {
            // A detached copy permits an all-or-nothing result for this update.
            // Check each native visit so a capacity boundary cannot silently turn
            // later visits into dropped work or a fabricated successful date.
            while (used < maxVisits && state.completedDay() < request.targetEcologyDay()) {
                int step = state.advance(request.targetEcologyDay(), 1, request.growthEnabled());
                if (step != 1)
                    return blocked(Code.NATIVE_KERNEL_REJECTED, "Native ecology did not make bounded progress", original, used, reached);
                used += step;
                protection = blocker(state);
                if (!protection.clear()) return new Work(protection, false, used, reached, original);
            }
        } catch (RuntimeException invalid) {
            return blocked(Code.NATIVE_KERNEL_REJECTED, "Native ecology rejected this candidate", original, used, reached);
        }
        byte[] next;
        try { next = state.encode(); }
        catch (IllegalStateException capacity) {
            return blocked(Code.SNAPSHOT_CAPACITY, "Native ecology cannot retain this candidate safely", original, used, reached);
        }
        // The original decoder must accept the entire native result, including
        // its own partial-day cursor and all resource/progression receipts.
        try { MonsterSocietyState.decode(next); }
        catch (RuntimeException invalid) {
            return blocked(Code.NATIVE_KERNEL_REJECTED, "Native ecology rejected its candidate checkpoint", original, used, reached);
        }
        var nativeOwner = new CompoundTag();
        nativeOwner.putInt("schema", 1);
        nativeOwner.putByteArray("state", next);
        var snapshot = new Snapshot(request, original.totalWorkUnits() + used, nativeOwner);
        return new Work(clear(), state.completedDay() == request.targetEcologyDay(),
                used, state.completedDay(), snapshot);
    }

    private static Check blocker(MonsterSocietyState state) {
        if (state.physicalGuards() != 0)
            return check(Code.PHYSICAL_LEASE, "A physical ecology actor still owns an outstanding lease");
        if (state.disasters().incidents().stream().anyMatch(i -> i.phase() != MonsterDisasters.Phase.RESOLVED))
            return check(Code.UNRESOLVED_NATIVE_CRISIS, "A native gate crisis still requires its original owners");
        if (state.colonies().size() >= MonsterSocietyState.MAX_COLONIES)
            return check(Code.COLONY_CAPACITY, "The ecology colony archive has no capacity for further history");
        if (state.factionRelations() >= MonsterDiplomacy.MAX_RELATIONS)
            return check(Code.RELATION_CAPACITY, "The ecology relation archive has no capacity for further history");
        for (var colony : state.colonies()) {
            var history = state.eliteHistory(colony.region());
            for (var elite : history) {
                var objective = state.objectives().current(elite.id()).orElse(null);
                if (objective != null && !objective.terminal())
                    return check(Code.ACTIVE_NATIVE_OBJECTIVE, "An ecology individual still owns a native objective");
            }
            if (history.size() >= MonsterSocietyState.MAX_ELITE_GENERATIONS)
                return check(Code.IDENTITY_CAPACITY, "An ecology lineage needs more durable identity capacity");
            var settlement = state.settlement(colony.region()).orElse(null);
            if (settlement != null && settlement.generation() >= 1_000_000)
                return check(Code.SETTLEMENT_CAPACITY, "A settlement needs more durable generation capacity");
            var strategy = state.strategy(colony.region()).orElseThrow();
            var campaign = state.campaign(colony.region()).orElse(null);
            var recruitment = state.campaigns().recruitment(colony.region());
            if (strategy.contacts() == Long.MAX_VALUE || strategy.losses() == Long.MAX_VALUE
                    || recruitment.gathered() == Long.MAX_VALUE || recruitment.recruited() == Long.MAX_VALUE
                    || campaign != null && campaign.victories() == Long.MAX_VALUE)
                return check(Code.COUNTER_CAPACITY, "An ecology receipt needs a larger durable counter");
        }
        return clear();
    }

    private static boolean booleanField(CompoundTag tag, String key) {
        return tag.contains(key, Tag.TAG_BYTE) && (tag.getByte(key) == 0 || tag.getByte(key) == 1);
    }
    private static Check clear() { return check(Code.CLEAR, ""); }
    private static Check check(Code code, String reason) { return new Check(code, reason); }
    private static Work blocked(Code code, String reason, Snapshot original, int work, long reached) {
        return new Work(check(code, reason), false, work, reached, original);
    }
    private OfflineCalendarMonsterPlanner() {}
}
