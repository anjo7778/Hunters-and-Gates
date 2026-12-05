package com.huntersandgates.evolution;

import com.mojang.logging.LogUtils;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.saveddata.SavedData;

/** No live default is enabled by installing the development source. */
public final class EvolutionPolicyData extends SavedData {
    public static final String NAME = "huntersgates_evolution_policy";
    private EvolutionPolicy policy;
    private final CompoundTag quarantined;
    private final boolean unreadable;
    private boolean systemConfigured;

    public EvolutionPolicyData() { this(EvolutionPolicy.disabled(), null, false); }
    private EvolutionPolicyData(EvolutionPolicy policy, CompoundTag quarantined, boolean unreadable) {
        this.policy = policy; this.quarantined = quarantined; this.unreadable = unreadable;
    }
    public boolean healthy() { return !unreadable && quarantined == null && policy != null; }
    public EvolutionPolicy policy() {
        if (!healthy()) throw new IllegalStateException("Evolution policy is preserved read-only");
        return policy;
    }
    public boolean change(long expectedRevision, EvolutionPolicy.Feature feature, boolean enabled) {
        EvolutionPolicy next = policy().change(expectedRevision, feature, enabled);
        if (next == policy) return false;
        policy = next;
        if (feature == EvolutionPolicy.Feature.NPC_SYSTEMS && enabled) systemConfigured = true;
        setDirty(); return true;
    }
    public static EvolutionPolicyData unreadable() { return new EvolutionPolicyData(null, null, true); }
    public static EvolutionPolicyData load(CompoundTag root, HolderLookup.Provider registries) {
        try {
            if (!root.contains("schema", Tag.TAG_INT) || root.getInt("schema") < 1 || root.getInt("schema") > 3
                    || !root.contains("revision", Tag.TAG_LONG))
                throw new IllegalArgumentException("Unsupported evolution policy schema");
            if (root.getInt("schema") < 3 && root.contains("npc_systems"))
                throw new IllegalArgumentException("NPC Systems require their explicit policy schema");
            if (root.getInt("schema") == 3 && !root.getAllKeys().equals(java.util.Set.of("schema", "revision", "npc_growth",
                    "monster_growth", "factions", "supernatural_combat", "npc_partial_authority", "npc_complete_authority", "npc_systems")))
                throw new IllegalArgumentException("Unknown or missing adopted NPC System policy fields");
            EvolutionPolicy policy = new EvolutionPolicy(root.getLong("revision"), flag(root, "npc_growth"),
                    flag(root, "monster_growth"), flag(root, "factions"),
                    root.getInt("schema") >= 2 && flag(root,"supernatural_combat"),
                    root.getInt("schema") >= 2 && flag(root,"npc_partial_authority"),
                    root.getInt("schema") >= 2 && flag(root,"npc_complete_authority"),
                    root.getInt("schema") >= 3 && flag(root,"npc_systems"));
            var loaded = new EvolutionPolicyData(policy, null, false);
            loaded.systemConfigured = root.getInt("schema") >= 3;
            return loaded;
        } catch (RuntimeException invalid) {
            LogUtils.getLogger().error("Hunters & Gates preserved invalid evolution policy: {}", invalid.getMessage());
            return new EvolutionPolicyData(null, root.copy(), false);
        }
    }
    private static boolean flag(CompoundTag root, String key) {
        if (!root.contains(key, Tag.TAG_BYTE) || root.getByte(key) < 0 || root.getByte(key) > 1)
            throw new IllegalArgumentException("Invalid evolution flag: " + key);
        return root.getBoolean(key);
    }
    @Override public CompoundTag save(CompoundTag root, HolderLookup.Provider registries) {
        if (quarantined != null) return quarantined.copy();
        EvolutionPolicy value = policy();
        root.putInt("schema", systemConfigured ? 3 : 2); root.putLong("revision", value.revision());
        root.putBoolean("npc_growth", value.npcGrowth()); root.putBoolean("monster_growth", value.monsterGrowth());
        root.putBoolean("factions", value.factions());
        root.putBoolean("supernatural_combat",value.supernaturalCombat());
        root.putBoolean("npc_partial_authority",value.npcPartialAuthority());
        root.putBoolean("npc_complete_authority",value.npcCompleteAuthority());
        if (systemConfigured) root.putBoolean("npc_systems", value.npcSystems()); else root.remove("npc_systems");
        return root;
    }
}
