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
        tag.putInt("schema", 3);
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
        tag.put("shadow_army", writeArmy(state.army()));
        return tag;
    }

    public static NativeMonarchState read(CompoundTag tag) {
        int schema = integer(tag, "schema");
        if (schema < 1 || schema > 3) throw new IllegalArgumentException("Unknown native Monarch schema");
        UUID hunter = uuid(tag, "hunter_id");
        var retainers = new ArrayList<NativeMonarchState.Retainer>();
        var waypoints = new ArrayList<NativeMonarchState.Waypoint>();
        if (schema >= 2) {
            for (var item : compounds(tag, "retainers", schema == 2 ? NativeMonarchState.LEGACY_MAX_RETAINERS : NativeMonarchState.MAX_RETAINERS))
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
                retainers, waypoints, schema == 3 ? readArmy(compound(tag, "shadow_army")) : NativeShadowArmy.EMPTY);
    }

    private static CompoundTag writeArmy(NativeShadowArmy state) {
        var tag = new CompoundTag();
        tag.putBoolean("command", state.commandLearned()); tag.putBoolean("legion", state.legionLearned());
        if (state.general() != null) tag.putString("general", state.general().toString());
        tag.putString("doctrine", state.doctrine().name());
        tag.putLong("encounter", state.encounter()); tag.putLong("last_activity", state.lastActivity());
        var battles = new ListTag();
        for (var battle : state.battles()) {
            var entry = new CompoundTag();
            entry.putString("retainer", battle.retainer().toString()); entry.putString("target", battle.target().toString());
            entry.putString("cast", battle.cast().toString()); entry.putLong("encounter", battle.encounter());
            entry.putLong("tick", battle.tick()); battles.add(entry);
        }
        tag.put("battles", battles);
        var targets = new ListTag();
        for (var target : state.encounterTargets()) { var entry = new CompoundTag(); entry.putString("id", target.toString()); targets.add(entry); }
        tag.put("encounter_targets", targets);
        var recovery = new ListTag();
        for (var record : state.recovery()) {
            var entry = new CompoundTag(); entry.putString("retainer", record.retainer().toString());
            entry.putLong("until", record.until()); recovery.add(entry);
        }
        tag.put("recovery", recovery);
        return tag;
    }

    private static NativeShadowArmy readArmy(CompoundTag tag) {
        var battles = new ArrayList<NativeShadowArmy.Battle>();
        for (var entry : compounds(tag, "battles", NativeShadowArmy.MAX_BATTLES))
            battles.add(new NativeShadowArmy.Battle(uuid(entry, "retainer"), uuid(entry, "target"), uuid(entry, "cast"),
                    number(entry, "encounter"), number(entry, "tick")));
        var targets = new ArrayList<UUID>();
        for (var entry : compounds(tag, "encounter_targets", NativeShadowArmy.MAX_BATTLES)) targets.add(uuid(entry, "id"));
        var recovery = new ArrayList<NativeShadowArmy.Recovery>();
        for (var entry : compounds(tag, "recovery", NativeShadowArmy.MAX_RETAINERS))
            recovery.add(new NativeShadowArmy.Recovery(uuid(entry, "retainer"), number(entry, "until")));
        return new NativeShadowArmy(bool(tag, "command"), bool(tag, "legion"), tag.contains("general") ? uuid(tag, "general") : null,
                NativeShadowArmy.Doctrine.valueOf(string(tag, "doctrine")), number(tag, "encounter"), number(tag, "last_activity"),
                battles, targets, recovery);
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
    private static CompoundTag compound(CompoundTag tag, String key) { require(tag, key, Tag.TAG_COMPOUND); return tag.getCompound(key); }
    private static boolean bool(CompoundTag tag, String key) {
        require(tag, key, Tag.TAG_BYTE);
        byte value = tag.getByte(key);
        if (value != 0 && value != 1) throw new IllegalArgumentException("Invalid Monarch flag: " + key);
        return value == 1;
    }
    private static void require(CompoundTag tag, String key, int type) {
        if (!tag.contains(key, type)) throw new IllegalArgumentException("Invalid native Monarch field: " + key);
    }
}
