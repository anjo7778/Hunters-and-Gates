package com.huntersandgates.society;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/** Inline native-profile extension; unfamiliar or malformed data is preserved by the caller. */
public final class NativeMonarchCodec {
    public static final String TAG_KEY = "huntersgates_monarch";
    private NativeMonarchCodec() {}

    public static CompoundTag write(NativeMonarchState state) {
        var tag = new CompoundTag();
        tag.putInt("schema", 2);
        tag.putString("hunter_id", state.hunterId().toString());
        tag.putString("monarch_id", state.monarchId());
        tag.putString("stage", state.stage().name());
        tag.putLong("training_checkpoint", state.trainingCheckpoint());
        tag.putLong("raid_checkpoint", state.raidCheckpoint());
        tag.putLong("win_checkpoint", state.winCheckpoint());
        tag.putInt("training_earned", state.trainingEarned());
        tag.putInt("raids_earned", state.raidsEarned());
        tag.putInt("wins_earned", state.winsEarned());
        tag.putLong("revision", state.revision());
        var retainers = new ListTag();
        for (var retainer : state.retainers()) {
            var item = new CompoundTag();
            item.putString("id", retainer.id().toString()); item.putString("source_type", retainer.sourceType());
            item.putString("name", retainer.name()); item.putString("kind", retainer.kind().name());
            item.putLong("earned_tick", retainer.earnedTick()); retainers.add(item);
        }
        tag.put("retainers", retainers);
        var waypoints = new ListTag();
        for (var waypoint : state.waypoints()) {
            var item = new CompoundTag();
            item.putInt("slot", waypoint.slot()); item.putString("dimension", waypoint.dimension());
            item.putDouble("x", waypoint.x()); item.putDouble("y", waypoint.y()); item.putDouble("z", waypoint.z());
            item.putLong("recorded_tick", waypoint.recordedTick()); waypoints.add(item);
        }
        tag.put("waypoints", waypoints);
        return tag;
    }

    public static NativeMonarchState read(CompoundTag tag) {
        int schema = integer(tag, "schema");
        if (schema != 1 && schema != 2) throw new IllegalArgumentException("Unknown native Monarch schema");
        UUID hunter = uuid(tag, "hunter_id");
        var retainers = new ArrayList<NativeMonarchState.Retainer>();
        var waypoints = new ArrayList<NativeMonarchState.Waypoint>();
        if (schema == 2) {
            for (var item : compounds(tag, "retainers", NativeMonarchState.MAX_RETAINERS))
                retainers.add(new NativeMonarchState.Retainer(uuid(item, "id"), string(item, "source_type"),
                        string(item, "name"), NativeMonarchState.RetainerKind.valueOf(string(item, "kind")), number(item, "earned_tick")));
            for (var item : compounds(tag, "waypoints", NativeMonarchState.MAX_WAYPOINTS))
                waypoints.add(new NativeMonarchState.Waypoint(integer(item, "slot"), string(item, "dimension"),
                        decimal(item, "x"), decimal(item, "y"), decimal(item, "z"), number(item, "recorded_tick")));
        }
        return new NativeMonarchState(hunter, string(tag, "monarch_id"),
                NativeMonarchState.Stage.valueOf(string(tag, "stage")),
                number(tag, "training_checkpoint"), number(tag, "raid_checkpoint"), number(tag, "win_checkpoint"),
                integer(tag, "training_earned"), integer(tag, "raids_earned"), integer(tag, "wins_earned"), number(tag, "revision"),
                retainers, waypoints);
    }

    private static UUID uuid(CompoundTag tag, String key) {
        String raw = string(tag, key); UUID value = UUID.fromString(raw);
        if (!value.toString().equals(raw)) throw new IllegalArgumentException("Noncanonical Monarch UUID");
        return value;
    }
    private static List<CompoundTag> compounds(CompoundTag tag, String key, int maximum) {
        require(tag, key, Tag.TAG_LIST);
        var list = (ListTag) tag.get(key);
        if (list.size() > maximum || !list.isEmpty() && list.getElementType() != Tag.TAG_COMPOUND)
            throw new IllegalArgumentException("Invalid bounded Monarch list: " + key);
        var values = new ArrayList<CompoundTag>(list.size());
        for (int i = 0; i < list.size(); i++) values.add(list.getCompound(i));
        return List.copyOf(values);
    }

    private static String string(CompoundTag tag, String key) { require(tag, key, Tag.TAG_STRING); return tag.getString(key); }
    private static int integer(CompoundTag tag, String key) { require(tag, key, Tag.TAG_INT); return tag.getInt(key); }
    private static long number(CompoundTag tag, String key) { require(tag, key, Tag.TAG_LONG); return tag.getLong(key); }
    private static double decimal(CompoundTag tag, String key) { require(tag, key, Tag.TAG_DOUBLE); return tag.getDouble(key); }
    private static void require(CompoundTag tag, String key, int type) {
        if (!tag.contains(key, type)) throw new IllegalArgumentException("Invalid native Monarch field: " + key);
    }
}
