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
    private boolean talentsConfigured;
    private boolean divineConfigured;
    private boolean playerPhysicalConfigured;
    private boolean logisticsConfigured;
    private boolean scoutingConfigured;
    private boolean researchConfigured;

    public EvolutionPolicyData() { this(EvolutionPolicy.disabled(), null, false); }
    private EvolutionPolicyData(EvolutionPolicy policy, CompoundTag quarantined, boolean unreadable) {
        this.policy = policy; this.quarantined = quarantined; this.unreadable = unreadable;
    }
    public boolean healthy() { return !unreadable && quarantined == null && policy != null; }
    public EvolutionPolicy policy() {
        if (!healthy()) throw new IllegalStateException("Evolution policy is preserved read-only");
        return policy;
    }
    /** Explicit past adoption survives pause; this read never creates an owner. */
    public boolean logisticsConfigured() { return healthy() && logisticsConfigured; }
    public boolean scoutingConfigured() { return healthy() && scoutingConfigured; }
    public boolean researchConfigured() { return healthy() && researchConfigured; }
    public boolean change(long expectedRevision, EvolutionPolicy.Feature feature, boolean enabled) {
        EvolutionPolicy next = policy().change(expectedRevision, feature, enabled);
        if (next == policy) return false;
        policy = next;
        if (feature == EvolutionPolicy.Feature.NPC_SYSTEMS && enabled) systemConfigured = true;
        if (feature == EvolutionPolicy.Feature.NPC_TALENTS && enabled) talentsConfigured = true;
        if (feature == EvolutionPolicy.Feature.NPC_DIVINE_EVOLUTION && enabled) divineConfigured = true;
        if (feature == EvolutionPolicy.Feature.PLAYER_PHYSICAL && enabled) playerPhysicalConfigured = true;
        if (feature == EvolutionPolicy.Feature.NPC_LOGISTICS && enabled) logisticsConfigured = true;
        if (feature == EvolutionPolicy.Feature.NPC_SCOUTING && enabled) scoutingConfigured = true;
        if (feature == EvolutionPolicy.Feature.NPC_RESEARCH && enabled) researchConfigured = true;
        setDirty(); return true;
    }
    public static EvolutionPolicyData unreadable() { return new EvolutionPolicyData(null, null, true); }
    public static EvolutionPolicyData load(CompoundTag root, HolderLookup.Provider registries) {
        try {
            if (!root.contains("schema", Tag.TAG_INT) || root.getInt("schema") < 1 || root.getInt("schema") > 9
                    || !root.contains("revision", Tag.TAG_LONG))
                throw new IllegalArgumentException("Unsupported evolution policy schema");
            if (root.getInt("schema") < 3 && root.contains("npc_systems"))
                throw new IllegalArgumentException("NPC Systems require their explicit policy schema");
            if (root.getInt("schema") < 4 && root.contains("npc_talents"))
                throw new IllegalArgumentException("NPC talents require their explicit policy schema");
            if (root.getInt("schema") < 5 && root.contains("npc_divine_evolution"))
                throw new IllegalArgumentException("NPC Divine evolution requires its explicit policy schema");
            if (root.getInt("schema") < 6 && root.contains("player_physical"))
                throw new IllegalArgumentException("Player physical continuation requires its explicit policy schema");
            if (root.getInt("schema") < 7 && root.contains("npc_logistics"))
                throw new IllegalArgumentException("Local porter learning requires its explicit policy schema");
            if (root.getInt("schema") < 8 && root.contains("npc_scouting"))
                throw new IllegalArgumentException("Gate survey learning requires its explicit policy schema");
            if (root.getInt("schema") < 9 && root.contains("npc_research"))
                throw new IllegalArgumentException("NPC field research requires its explicit policy schema");
            if (root.getInt("schema") == 3 && !root.getAllKeys().equals(java.util.Set.of("schema", "revision", "npc_growth",
                    "monster_growth", "factions", "supernatural_combat", "npc_partial_authority", "npc_complete_authority", "npc_systems")))
                throw new IllegalArgumentException("Unknown or missing adopted NPC System policy fields");
            if (root.getInt("schema") == 4) {
                var fields = new java.util.HashSet<>(java.util.Set.of("schema", "revision", "npc_growth", "monster_growth",
                        "factions", "supernatural_combat", "npc_partial_authority", "npc_complete_authority", "npc_talents"));
                if (root.contains("npc_systems")) fields.add("npc_systems");
                if (!root.getAllKeys().equals(fields)) throw new IllegalArgumentException("Unknown or missing adopted talent policy fields");
            }
            if (root.getInt("schema") == 5) {
                var fields = new java.util.HashSet<>(java.util.Set.of("schema", "revision", "npc_growth", "monster_growth",
                        "factions", "supernatural_combat", "npc_partial_authority", "npc_complete_authority", "npc_divine_evolution"));
                if (root.contains("npc_systems")) fields.add("npc_systems");
                if (root.contains("npc_talents")) fields.add("npc_talents");
                if (!root.getAllKeys().equals(fields)) throw new IllegalArgumentException("Unknown or missing adopted Divine policy fields");
            }
            if (root.getInt("schema") == 6) {
                var fields = new java.util.HashSet<>(java.util.Set.of("schema", "revision", "npc_growth", "monster_growth",
                        "factions", "supernatural_combat", "npc_partial_authority", "npc_complete_authority", "player_physical"));
                if (root.contains("npc_systems")) fields.add("npc_systems");
                if (root.contains("npc_talents")) fields.add("npc_talents");
                if (root.contains("npc_divine_evolution")) fields.add("npc_divine_evolution");
                if (!root.getAllKeys().equals(fields)) throw new IllegalArgumentException("Unknown or missing adopted player physical policy fields");
            }
            if (root.getInt("schema") == 7) {
                var fields = new java.util.HashSet<>(java.util.Set.of("schema", "revision", "npc_growth", "monster_growth",
                        "factions", "supernatural_combat", "npc_partial_authority", "npc_complete_authority", "npc_logistics"));
                if (root.contains("npc_systems")) fields.add("npc_systems");
                if (root.contains("npc_talents")) fields.add("npc_talents");
                if (root.contains("npc_divine_evolution")) fields.add("npc_divine_evolution");
                if (root.contains("player_physical")) fields.add("player_physical");
                if (!root.getAllKeys().equals(fields)) throw new IllegalArgumentException("Unknown or missing adopted local porter policy fields");
            }
            if (root.getInt("schema") == 8) {
                var fields = new java.util.HashSet<>(java.util.Set.of("schema", "revision", "npc_growth", "monster_growth",
                        "factions", "supernatural_combat", "npc_partial_authority", "npc_complete_authority", "npc_scouting"));
                for (String key : java.util.Set.of("npc_systems", "npc_talents", "npc_divine_evolution", "player_physical", "npc_logistics"))
                    if (root.contains(key)) fields.add(key);
                if (!root.getAllKeys().equals(fields)) throw new IllegalArgumentException("Unknown or missing adopted Gate survey policy fields");
            }
            if (root.getInt("schema") == 9) {
                var fields = new java.util.HashSet<>(java.util.Set.of("schema", "revision", "npc_growth", "monster_growth",
                        "factions", "supernatural_combat", "npc_partial_authority", "npc_complete_authority", "npc_research"));
                for (String key : java.util.Set.of("npc_systems", "npc_talents", "npc_divine_evolution", "player_physical", "npc_logistics", "npc_scouting"))
                    if (root.contains(key)) fields.add(key);
                if (!root.getAllKeys().equals(fields)) throw new IllegalArgumentException("Unknown or missing adopted NPC research policy fields");
            }
            EvolutionPolicy policy = new EvolutionPolicy(root.getLong("revision"), flag(root, "npc_growth"),
                    flag(root, "monster_growth"), flag(root, "factions"),
                    root.getInt("schema") >= 2 && flag(root,"supernatural_combat"),
                    root.getInt("schema") >= 2 && flag(root,"npc_partial_authority"),
                    root.getInt("schema") >= 2 && flag(root,"npc_complete_authority"),
                    root.getInt("schema") >= 3 && root.contains("npc_systems") && flag(root,"npc_systems"),
                    root.getInt("schema") >= 4 && root.contains("npc_talents") && flag(root,"npc_talents"),
                    root.getInt("schema") >= 5 && root.contains("npc_divine_evolution") && flag(root,"npc_divine_evolution"),
                    root.getInt("schema") >= 6 && root.contains("player_physical") && flag(root,"player_physical"),
                    root.getInt("schema") >= 7 && root.contains("npc_logistics") && flag(root,"npc_logistics"),
                    root.getInt("schema") >= 8 && root.contains("npc_scouting") && flag(root,"npc_scouting"),
                    root.getInt("schema") == 9 && flag(root,"npc_research"));
            var loaded = new EvolutionPolicyData(policy, null, false);
            loaded.systemConfigured = root.getInt("schema") >= 3 && root.contains("npc_systems");
            loaded.talentsConfigured = root.getInt("schema") >= 4 && root.contains("npc_talents");
            loaded.divineConfigured = root.getInt("schema") >= 5 && root.contains("npc_divine_evolution");
            loaded.playerPhysicalConfigured = root.getInt("schema") >= 6 && root.contains("player_physical");
            loaded.logisticsConfigured = root.getInt("schema") >= 7 && root.contains("npc_logistics");
            loaded.scoutingConfigured = root.getInt("schema") >= 8 && root.contains("npc_scouting");
            loaded.researchConfigured = root.getInt("schema") == 9;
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
        root.putInt("schema", researchConfigured ? 9 : scoutingConfigured ? 8 : logisticsConfigured ? 7 : playerPhysicalConfigured ? 6 : divineConfigured ? 5 : talentsConfigured ? 4 : systemConfigured ? 3 : 2); root.putLong("revision", value.revision());
        root.putBoolean("npc_growth", value.npcGrowth()); root.putBoolean("monster_growth", value.monsterGrowth());
        root.putBoolean("factions", value.factions());
        root.putBoolean("supernatural_combat",value.supernaturalCombat());
        root.putBoolean("npc_partial_authority",value.npcPartialAuthority());
        root.putBoolean("npc_complete_authority",value.npcCompleteAuthority());
        if (systemConfigured) root.putBoolean("npc_systems", value.npcSystems()); else root.remove("npc_systems");
        if (talentsConfigured) root.putBoolean("npc_talents", value.npcTalents()); else root.remove("npc_talents");
        if (divineConfigured) root.putBoolean("npc_divine_evolution", value.npcDivineEvolution()); else root.remove("npc_divine_evolution");
        if (playerPhysicalConfigured) root.putBoolean("player_physical", value.playerPhysical()); else root.remove("player_physical");
        if (logisticsConfigured) root.putBoolean("npc_logistics", value.npcLogistics()); else root.remove("npc_logistics");
        if (scoutingConfigured) root.putBoolean("npc_scouting", value.npcScouting()); else root.remove("npc_scouting");
        if (researchConfigured) root.putBoolean("npc_research", value.npcResearch()); else root.remove("npc_research");
        return root;
    }
}
