package com.huntersandgates.society;

import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Optional independent inline field. Future or malformed records must be preserved by the carrier. */
public final class NativeNpcSystemCodec {
    public static final String KEY = "huntersgates_npc_system";
    private static final Set<String> ACTIVE = Set.of("schema", "template", "hunter", "world_seed", "acquisition", "observed", "settlement");
    private static final Set<String> TERMINAL = Set.of("schema", "template", "hunter", "world_seed", "acquisition", "observed", "settlement", "completion");
    private static final Set<String> RECEIPT = Set.of("rule", "event", "hunter", "wound", "patient", "aggressor", "cycle", "restored_milli_health");
    private NativeNpcSystemCodec() {}

    public static CompoundTag write(NativeNpcSystemState state) {
        var tag = new CompoundTag();
        tag.putInt("schema", 1); tag.putString("template", NativeNpcSystemState.TEMPLATE);
        tag.putString("hunter", state.hunter().toString()); tag.putLong("world_seed", state.worldSeed());
        tag.put("acquisition", receipt(state.acquisition())); tag.put("observed", receipt(state.observed()));
        tag.putString("settlement", state.settlement().name());
        if (state.completion() != null) tag.put("completion", receipt(state.completion()));
        return tag;
    }
    public static NativeNpcSystemState read(CompoundTag tag) {
        require(tag, "schema", Tag.TAG_INT);
        if (tag.getInt("schema") != 1 || !text(tag, "template").equals(NativeNpcSystemState.TEMPLATE))
            throw new IllegalArgumentException("Unknown NPC System template or schema");
        var settlement = NativeNpcSystemState.Settlement.valueOf(text(tag, "settlement"));
        if (!tag.getAllKeys().equals(settlement == NativeNpcSystemState.Settlement.ACTIVE ? ACTIVE : TERMINAL))
            throw new IllegalArgumentException("Unknown or missing NPC System fields");
        return new NativeNpcSystemState(id(tag, "hunter"), number(tag, "world_seed"), receipt(tag, "acquisition"),
                receipt(tag, "observed"), settlement == NativeNpcSystemState.Settlement.ACTIVE ? null : receipt(tag, "completion"), settlement);
    }
    private static CompoundTag receipt(NativeMedicalSupportReceipt source) {
        var tag = new CompoundTag(); tag.putString("rule", NativeMedicalSupportReceipt.RULE);
        tag.putString("event", source.event().toString()); tag.putString("hunter", source.hunter().toString());
        tag.putString("wound", source.wound().toString()); tag.putString("patient", source.patient().toString());
        tag.putString("aggressor", source.aggressor().toString()); tag.putLong("cycle", source.cycle());
        tag.putInt("restored_milli_health", source.restoredMilliHealth()); return tag;
    }
    private static NativeMedicalSupportReceipt receipt(CompoundTag parent, String key) {
        require(parent, key, Tag.TAG_COMPOUND); var tag = parent.getCompound(key);
        if (!tag.getAllKeys().equals(RECEIPT) || !text(tag, "rule").equals(NativeMedicalSupportReceipt.RULE))
            throw new IllegalArgumentException("Unknown or missing clinical source fields");
        require(tag, "restored_milli_health", Tag.TAG_INT);
        var source = new NativeMedicalSupportReceipt(id(tag, "hunter"), id(tag, "wound"), id(tag, "patient"),
                id(tag, "aggressor"), number(tag, "cycle"), tag.getInt("restored_milli_health"));
        if (!source.event().equals(id(tag, "event"))) throw new IllegalArgumentException("Clinical source identity mismatch");
        return source;
    }
    private static UUID id(CompoundTag tag, String key) {
        String value = text(tag, key); UUID id = UUID.fromString(value);
        if (!id.toString().equals(value)) throw new IllegalArgumentException("Noncanonical NPC System identity");
        return id;
    }
    private static long number(CompoundTag tag, String key) { require(tag, key, Tag.TAG_LONG); return tag.getLong(key); }
    private static String text(CompoundTag tag, String key) {
        require(tag, key, Tag.TAG_STRING); String value = tag.getString(key);
        if (value.isEmpty() || value.length() > 64) throw new IllegalArgumentException("Invalid NPC System text");
        return value;
    }
    private static void require(CompoundTag tag, String key, int type) {
        if (!tag.contains(key, type)) throw new IllegalArgumentException("Invalid NPC System field: " + key);
    }
}
