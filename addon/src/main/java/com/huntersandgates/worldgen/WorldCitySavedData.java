package com.huntersandgates.worldgen;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.saveddata.SavedData;

/** Frozen activation and geometry identity; unreadable data is retained without enabling generation. */
public final class WorldCitySavedData extends SavedData {
    public static final String NAME = "huntersgates_physical_cities";
    private final boolean enabled;
    private final String fingerprint;
    private CompoundTag quarantined;
    private boolean unreadableFile;

    private WorldCitySavedData(boolean enabled, String fingerprint) {
        this.enabled = enabled; this.fingerprint = fingerprint;
    }
    public static WorldCitySavedData create(boolean enabled, CitySitePlan plan) {
        WorldCitySavedData value = new WorldCitySavedData(enabled, enabled ? plan.fingerprint() : "");
        value.setDirty(); return value;
    }
    public boolean healthy() { return quarantined == null && !unreadableFile; }
    public boolean enabled() { return healthy() && enabled; }
    public boolean matches(CitySitePlan plan) { return enabled() && fingerprint.equals(plan.fingerprint()); }
    public String fingerprint() { return fingerprint; }
    public static WorldCitySavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        if (tag.contains("schema", Tag.TAG_INT) && tag.getInt("schema") == 1
                && tag.contains("enabled", Tag.TAG_BYTE) && (tag.getByte("enabled") == 0 || tag.getByte("enabled") == 1)
                && tag.contains("geometry", Tag.TAG_STRING)) {
            boolean enabled = tag.getBoolean("enabled"); String geometry = tag.getString("geometry");
            if (enabled ? geometry.matches("[0-9a-f]{64}") : geometry.isEmpty())
                return new WorldCitySavedData(enabled, geometry);
        }
        WorldCitySavedData value = new WorldCitySavedData(false, ""); value.quarantined = tag.copy(); return value;
    }
    public static WorldCitySavedData unreadableFile() {
        WorldCitySavedData value = new WorldCitySavedData(false, ""); value.unreadableFile = true; return value;
    }
    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        if (quarantined != null) return quarantined.copy();
        if (unreadableFile) throw new IllegalStateException("Cannot overwrite an unreadable physical-city checkpoint");
        tag.putInt("schema", 1); tag.putBoolean("enabled", enabled); tag.putString("geometry", fingerprint); return tag;
    }
}
