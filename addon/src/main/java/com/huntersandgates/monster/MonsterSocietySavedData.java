package com.huntersandgates.monster;

import com.mojang.logging.LogUtils;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.saveddata.SavedData;

/** Store the simulation and unfinished day cursor in the same Minecraft save record. */
public final class MonsterSocietySavedData extends SavedData {
    public static final String NAME = "huntersgates_monster_society";
    private final MonsterSocietyState state;
    private final CompoundTag quarantine;
    public MonsterSocietySavedData(MonsterSocietyState state) { this(state, null); setDirty(); }
    private MonsterSocietySavedData(MonsterSocietyState state, CompoundTag quarantine) {
        this.state = state; this.quarantine = quarantine;
    }
    public static MonsterSocietySavedData unreadable() { return new MonsterSocietySavedData(null, null); }
    public boolean healthy(long seed) { return state != null && state.seed() == seed; }
    public MonsterSocietyState state() {
        if (state == null) throw new IllegalStateException("Monster society data is read-only");
        return state;
    }
    public static MonsterSocietySavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        try {
            if (!tag.contains("schema", Tag.TAG_INT) || tag.getInt("schema") != 1 || !tag.contains("state", Tag.TAG_BYTE_ARRAY))
                throw new IllegalArgumentException("Unknown monster society schema");
            return new MonsterSocietySavedData(MonsterSocietyState.decode(tag.getByteArray("state")), null);
        } catch (RuntimeException invalid) {
            LogUtils.getLogger().error("Hunters & Gates preserved invalid monster society data: {}", invalid.getMessage());
            return new MonsterSocietySavedData(null, tag.copy());
        }
    }
    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        if (quarantine != null) return quarantine.copy();
        if (state == null) throw new IllegalStateException("Cannot overwrite unreadable monster society file");
        tag.putInt("schema", 1); tag.putByteArray("state", state.encode()); return tag;
    }
}
