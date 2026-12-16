package com.huntersandgates.evolution.time;

import com.huntersandgates.integration.SaveCheckpointGuard;
import java.math.BigInteger;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;

/** Strict solar-clock checkpoint. Unknown/corrupt records are preserved read-only. */
public final class LivingTimeSavedData extends SavedData {
    public static final String NAME = "huntersgates_living_time";
    public static final int SCHEMA = 1;
    private LivingTimeState state;
    private final CompoundTag original;
    private final boolean unreadable;

    private LivingTimeSavedData(LivingTimeState state, CompoundTag original, boolean unreadable) {
        this.state = state; this.original = original == null ? null : original.copy(); this.unreadable = unreadable;
    }

    public static LivingTimeSavedData create(LivingTimeState state) {
        var result = new LivingTimeSavedData(Objects.requireNonNull(state), null, false);
        result.setDirty(); return result;
    }

    public static LivingTimeSavedData unreadableFile() { return new LivingTimeSavedData(null, null, true); }

    /**
     * Read the existing owner only. A recovery file or unreadable primary is
     * recovery evidence, never permission to create a new calendar epoch.
     * The owning server thread supplies its native storage and data directory.
     */
    public static LivingTimeSavedData readExisting(DimensionDataStorage storage, Path dataDirectory) {
        Objects.requireNonNull(storage); Objects.requireNonNull(dataDirectory);
        var factory = new SavedData.Factory<LivingTimeSavedData>(LivingTimeSavedData::unreadableFile, LivingTimeSavedData::load, null);
        var saved = storage.get(factory, NAME);
        return saved != null ? saved : SaveCheckpointGuard.mayHaveCheckpoint(dataDirectory, NAME) ? unreadableFile() : null;
    }
    public boolean healthy() { return state != null && !unreadable; }
    public boolean healthy(long worldSeed) { return healthy() && state.worldSeed() == worldSeed; }
    public LivingTimeState state() {
        if (!healthy()) throw new IllegalStateException("Living Time checkpoint is preserved read-only");
        return state;
    }

    public void replace(LivingTimeState expected, LivingTimeState next) {
        Objects.requireNonNull(next, "next");
        if (!healthy() || state != expected) throw new IllegalStateException("Living Time state changed before commit");
        if (state.worldSeed() != next.worldSeed()) throw new IllegalArgumentException("Clock belongs to another world");
        if (!state.equals(next)) { state = next; setDirty(); }
    }

    public static LivingTimeSavedData load(CompoundTag root, HolderLookup.Provider registries) {
        try {
            keys(root, "schema", "world_seed", "epoch", "settings_revision", "settings", "position", "last_game_time", "last_day_time", "pause_reason", "ecology", "native_baseline");
            int schema=integer(root,"schema");
            CompoundTag policy=compound(root,"settings");
            LivingTimeSettings settings;
            if(schema==SCHEMA) {
                keys(policy,"enabled","daylight_minutes","night_minutes","sunrise_minutes","sunset_minutes");
                settings=new LivingTimeSettings(bool(policy,"enabled"),integer(policy,"daylight_minutes"),
                        integer(policy,"night_minutes"),integer(policy,"sunrise_minutes"),integer(policy,"sunset_minutes"));
            } else if(schema==2) {
                keys(policy,"enabled","uniform_minutes");
                settings=LivingTimeSettings.uniform(bool(policy,"enabled"),integer(policy,"uniform_minutes"));
            } else throw new IllegalArgumentException("Unknown clock schema");
            CompoundTag point = compound(root, "position");
            keys(point, "solar_day", "phase", "numerator", "denominator");
            BigInteger numerator = decimal(point, "numerator"), denominator = decimal(point, "denominator");
            var position = new CalendarPosition(longNumber(point, "solar_day"), CalendarPhase.valueOf(string(point, "phase", 16)), numerator, denominator);
            if (!position.numerator().equals(numerator) || !position.denominator().equals(denominator))
                throw new IllegalArgumentException("Noncanonical calendar fraction");
            String epochText = string(root, "epoch", 36);
            UUID epoch = UUID.fromString(epochText);
            if (!epoch.toString().equals(epochText)) throw new IllegalArgumentException("Noncanonical calendar epoch");
            CompoundTag anchor = compound(root, "ecology");
            keys(anchor, "day", "game_time", "civil_day", "calendar_driven");
            var ecology = new EcologyDayAnchor(longNumber(anchor, "day"), longNumber(anchor, "game_time"),
                    longNumber(anchor, "civil_day"), bool(anchor, "calendar_driven"));
            CompoundTag baseline = compound(root, "native_baseline");
            keys(baseline, "rate", "fraction");
            var nativeBaseline = new NativeTimeBaseline(decimalFloat(baseline, "rate"), decimalFloat(baseline, "fraction"));
            var state = new LivingTimeState(longNumber(root, "world_seed"), epoch,
                    longNumber(root, "settings_revision"), settings, position,
                    longNumber(root, "last_game_time"), longNumber(root, "last_day_time"),
                    LivingTimeState.PauseReason.valueOf(string(root, "pause_reason", 48)), ecology, nativeBaseline);
            return new LivingTimeSavedData(state, null, false);
        } catch (IllegalArgumentException | IllegalStateException | ArithmeticException invalid) {
            return new LivingTimeSavedData(null, root, false);
        }
    }

    @Override public CompoundTag save(CompoundTag root, HolderLookup.Provider registries) {
        if (original != null) return original.copy();
        if (!healthy()) throw new IllegalStateException("Cannot replace unreadable Living Time file");
        // Use a new tag: stale fields from a caller must not be carried into a checkpoint.
        CompoundTag result = new CompoundTag();
        result.putInt("schema", state.settings().uniform() ? 2 : SCHEMA); result.putLong("world_seed", state.worldSeed());
        result.putString("epoch", state.epoch().toString()); result.putLong("settings_revision", state.settingsRevision());
        CompoundTag policy = new CompoundTag();
        policy.putBoolean("enabled", state.settings().enabled());
        if(state.settings().uniform()) {
            policy.putInt("uniform_minutes",state.settings().uniformMinutes());
        } else {
            policy.putInt("daylight_minutes", state.settings().daylightMinutes());
            policy.putInt("night_minutes", state.settings().nightMinutes());
            policy.putInt("sunrise_minutes", state.settings().sunriseMinutes());
            policy.putInt("sunset_minutes", state.settings().sunsetMinutes());
        }
        result.put("settings", policy);
        CompoundTag point = new CompoundTag();
        point.putLong("solar_day", state.position().solarDay()); point.putString("phase", state.position().phase().name());
        point.putString("numerator", state.position().numerator().toString());
        point.putString("denominator", state.position().denominator().toString()); result.put("position", point);
        result.putLong("last_game_time", state.lastGameTime()); result.putLong("last_day_time", state.lastDayTime());
        result.putString("pause_reason", state.pauseReason().name());
        CompoundTag anchor = new CompoundTag();
        anchor.putLong("day", state.ecology().dayAtAnchor()); anchor.putLong("game_time", state.ecology().gameTimeAnchor());
        anchor.putLong("civil_day", state.ecology().civilDayAnchor()); anchor.putBoolean("calendar_driven", state.ecology().calendarDriven());
        result.put("ecology", anchor);
        CompoundTag baseline = new CompoundTag();
        baseline.putFloat("rate", state.nativeBaseline().rate()); baseline.putFloat("fraction", state.nativeBaseline().fraction());
        result.put("native_baseline", baseline); return result;
    }

    private static void keys(CompoundTag tag, String... fields) {
        if (!tag.getAllKeys().equals(Set.of(fields))) throw new IllegalArgumentException("Unknown or missing clock fields");
    }
    private static CompoundTag compound(CompoundTag tag, String field) {
        if (!tag.contains(field, Tag.TAG_COMPOUND)) throw new IllegalArgumentException("Expected compound " + field);
        return tag.getCompound(field);
    }
    private static int integer(CompoundTag tag, String field) {
        if (!tag.contains(field, Tag.TAG_INT)) throw new IllegalArgumentException("Expected int " + field);
        return tag.getInt(field);
    }
    private static long longNumber(CompoundTag tag, String field) {
        if (!tag.contains(field, Tag.TAG_LONG)) throw new IllegalArgumentException("Expected long " + field);
        return tag.getLong(field);
    }
    private static boolean bool(CompoundTag tag, String field) {
        if (!tag.contains(field, Tag.TAG_BYTE) || (tag.getByte(field) != 0 && tag.getByte(field) != 1))
            throw new IllegalArgumentException("Expected boolean " + field);
        return tag.getBoolean(field);
    }
    private static float decimalFloat(CompoundTag tag, String field) {
        if (!tag.contains(field, Tag.TAG_FLOAT)) throw new IllegalArgumentException("Expected float " + field);
        return tag.getFloat(field);
    }
    private static String string(CompoundTag tag, String field, int maximum) {
        if (!tag.contains(field, Tag.TAG_STRING)) throw new IllegalArgumentException("Expected string " + field);
        String value = tag.getString(field);
        if (value.isEmpty() || value.length() > maximum) throw new IllegalArgumentException("Unsupported string " + field);
        return value;
    }
    private static BigInteger decimal(CompoundTag tag, String field) {
        String text = string(tag, field, 78);
        BigInteger value = new BigInteger(text);
        if (!value.toString().equals(text) || value.signum() < 0 || value.bitLength() > CalendarPosition.MAX_FRACTION_BITS)
            throw new IllegalArgumentException("Unsupported calendar fraction");
        return value;
    }
}
