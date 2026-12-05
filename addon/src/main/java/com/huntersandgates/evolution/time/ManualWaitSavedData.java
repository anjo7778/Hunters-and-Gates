package com.huntersandgates.evolution.time;

import java.util.Set;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.saveddata.SavedData;

/** One durable native-wait receipt; unknown input remains verbatim and read-only. */
public final class ManualWaitSavedData extends SavedData {
    public static final String NAME = "huntersgates_manual_wait";
    private ManualWaitState state;
    private final CompoundTag quarantined;
    private final boolean unreadable;
    private ManualWaitSavedData(ManualWaitState state, CompoundTag quarantined, boolean unreadable) {
        this.state = state; this.quarantined = quarantined; this.unreadable = unreadable;
    }
    public static ManualWaitSavedData create(ManualWaitState state) {
        var result = new ManualWaitSavedData(java.util.Objects.requireNonNull(state), null, false); result.setDirty(); return result;
    }
    public static ManualWaitSavedData unreadableFile() { return new ManualWaitSavedData(null, null, true); }
    public boolean healthy(long seed) { return healthy() && state.worldSeed() == seed; }
    public boolean healthy() { return state != null && quarantined == null && !unreadable; }
    public ManualWaitState state() {
        if (!healthy()) throw new IllegalStateException("Native wait receipt is read-only");
        return state;
    }
    public void replace(ManualWaitState expected, ManualWaitState next) {
        if (!healthy() || state != expected || next == null || next.worldSeed() != state.worldSeed())
            throw new IllegalStateException("Native wait receipt changed or is read-only");
        if (!state.equals(next)) { state = next; setDirty(); }
    }
    public static ManualWaitSavedData load(CompoundTag root, HolderLookup.Provider registries) {
        try {
            int schema = integer(root, "schema");
            var fields = new java.util.HashSet<>(Set.of("schema", "seed", "id", "owner", "epoch", "settings_revision",
                    "started_game_time", "requested_ticks", "reached_ticks", "status", "reason"));
            ManualWaitActivity activity = ManualWaitActivity.waiting();
            if (schema == 2) {
                fields.add("activity");
                var kind = ManualWaitActivity.Kind.valueOf(string(root, "activity"));
                if (kind == ManualWaitActivity.Kind.SLEEP) {
                    fields.add("bed"); activity = ManualWaitActivity.sleeping(number(root, "bed"));
                } else if (kind == ManualWaitActivity.Kind.REST) {
                    fields.addAll(Set.of("health_target", "native_food_healing"));
                    activity = new ManualWaitActivity(kind, 0, decimal(root, "health_target"), decimal(root, "native_food_healing"));
                } else throw new IllegalArgumentException("Ordinary waits retain their original schema");
            } else if (schema != 1) throw new IllegalArgumentException("Unknown native wait schema");
            if (!root.getAllKeys().equals(fields))
                throw new IllegalArgumentException("Unknown native wait fields");
            var state = new ManualWaitState(number(root, "seed"), uuid(root, "id"), uuid(root, "owner"), uuid(root, "epoch"),
                    number(root, "settings_revision"), number(root, "started_game_time"), integer(root, "requested_ticks"),
                    integer(root, "reached_ticks"), ManualWaitState.Status.valueOf(string(root, "status")),
                    ManualWaitState.Reason.valueOf(string(root, "reason")), activity);
            return new ManualWaitSavedData(state, null, false);
        } catch (IllegalArgumentException | ArithmeticException invalid) {
            return new ManualWaitSavedData(null, root.copy(), false);
        }
    }
    @Override public CompoundTag save(CompoundTag ignored, HolderLookup.Provider registries) {
        if (unreadable) throw new IllegalStateException("Cannot replace unreadable native wait data");
        if (quarantined != null) return quarantined.copy();
        var tag = new CompoundTag(); tag.putInt("schema", state.activity().kind() == ManualWaitActivity.Kind.WAIT ? 1 : 2);
        tag.putLong("seed", state.worldSeed());
        tag.putString("id", state.id().toString()); tag.putString("owner", state.owner().toString());
        tag.putString("epoch", state.calendarEpoch().toString()); tag.putLong("settings_revision", state.settingsRevision());
        tag.putLong("started_game_time", state.startedGameTime()); tag.putInt("requested_ticks", state.requestedTicks());
        tag.putInt("reached_ticks", state.reachedTicks()); tag.putString("status", state.status().name());
        tag.putString("reason", state.reason().name());
        var activity = state.activity();
        if (activity.kind() != ManualWaitActivity.Kind.WAIT) {
            tag.putString("activity", activity.kind().name());
            if (activity.kind() == ManualWaitActivity.Kind.SLEEP) tag.putLong("bed", activity.bedPosition());
            else {
                tag.putFloat("health_target", activity.healthTarget());
                tag.putFloat("native_food_healing", activity.nativeFoodHealing());
            }
        }
        return tag;
    }
    private static int integer(CompoundTag tag, String key) {
        require(tag, key, Tag.TAG_INT); return tag.getInt(key);
    }
    private static long number(CompoundTag tag, String key) {
        require(tag, key, Tag.TAG_LONG); return tag.getLong(key);
    }
    private static float decimal(CompoundTag tag, String key) {
        require(tag, key, Tag.TAG_FLOAT); return tag.getFloat(key);
    }
    private static String string(CompoundTag tag, String key) {
        require(tag, key, Tag.TAG_STRING); String value = tag.getString(key);
        if (value.length() > 64) throw new IllegalArgumentException("Oversized native wait value"); return value;
    }
    private static UUID uuid(CompoundTag tag, String key) {
        String text = string(tag, key); UUID value = UUID.fromString(text);
        if (!value.toString().equals(text)) throw new IllegalArgumentException("Noncanonical native wait identity"); return value;
    }
    private static void require(CompoundTag tag, String key, int type) {
        if (!tag.contains(key, type)) throw new IllegalArgumentException("Missing native wait value " + key);
    }
}
