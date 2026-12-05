package com.huntersandgates.evolution;

import java.util.Objects;

/** Saved, explicit adoption of independently verified expansion components. */
public record EvolutionPolicy(long revision, boolean npcGrowth, boolean monsterGrowth, boolean factions,
                              boolean supernaturalCombat, boolean npcPartialAuthority, boolean npcCompleteAuthority,
                              boolean npcSystems, boolean npcTalents, boolean npcDivineEvolution,
                              boolean playerPhysical, boolean npcLogistics, boolean npcScouting, boolean npcResearch) {
    public enum Feature { NPC_GROWTH, MONSTER_GROWTH, FACTIONS, SUPERNATURAL_COMBAT, NPC_PARTIAL_AUTHORITY, NPC_COMPLETE_AUTHORITY, NPC_SYSTEMS, NPC_TALENTS, NPC_DIVINE_EVOLUTION, PLAYER_PHYSICAL, NPC_LOGISTICS, NPC_SCOUTING, NPC_RESEARCH }

    /** Previous choices never adopt prospective research by loading a new component. */
    public EvolutionPolicy(long revision, boolean npcGrowth, boolean monsterGrowth, boolean factions,
                           boolean supernaturalCombat, boolean npcPartialAuthority, boolean npcCompleteAuthority,
                           boolean npcSystems, boolean npcTalents, boolean npcDivineEvolution,
                           boolean playerPhysical, boolean npcLogistics, boolean npcScouting) {
        this(revision, npcGrowth, monsterGrowth, factions, supernaturalCombat, npcPartialAuthority, npcCompleteAuthority,
                npcSystems, npcTalents, npcDivineEvolution, playerPhysical, npcLogistics, npcScouting, false);
    }

    /** Existing saved choices and callers acquire no survey option. */
    public EvolutionPolicy(long revision, boolean npcGrowth, boolean monsterGrowth, boolean factions,
                           boolean supernaturalCombat, boolean npcPartialAuthority, boolean npcCompleteAuthority,
                           boolean npcSystems, boolean npcTalents, boolean npcDivineEvolution,
                           boolean playerPhysical, boolean npcLogistics) {
        this(revision, npcGrowth, monsterGrowth, factions, supernaturalCombat, npcPartialAuthority, npcCompleteAuthority,
                npcSystems, npcTalents, npcDivineEvolution, playerPhysical, npcLogistics, false);
    }

    /** Physical-only callers preserve the absent logistics option. */
    public EvolutionPolicy(long revision, boolean npcGrowth, boolean monsterGrowth, boolean factions,
                           boolean supernaturalCombat, boolean npcPartialAuthority, boolean npcCompleteAuthority,
                           boolean npcSystems, boolean npcTalents, boolean npcDivineEvolution,
                           boolean playerPhysical) {
        this(revision, npcGrowth, monsterGrowth, factions, supernaturalCombat, npcPartialAuthority, npcCompleteAuthority,
                npcSystems, npcTalents, npcDivineEvolution, playerPhysical, false);
    }

    public EvolutionPolicy(long revision, boolean npcGrowth, boolean monsterGrowth, boolean factions,
                           boolean supernaturalCombat, boolean npcPartialAuthority, boolean npcCompleteAuthority,
                           boolean npcSystems, boolean npcTalents, boolean npcDivineEvolution) {
        this(revision, npcGrowth, monsterGrowth, factions, supernaturalCombat, npcPartialAuthority, npcCompleteAuthority,
                npcSystems, npcTalents, npcDivineEvolution, false);
    }

    public EvolutionPolicy(long revision, boolean npcGrowth, boolean monsterGrowth, boolean factions,
                           boolean supernaturalCombat, boolean npcPartialAuthority, boolean npcCompleteAuthority,
                           boolean npcSystems, boolean npcTalents) {
        this(revision, npcGrowth, monsterGrowth, factions, supernaturalCombat, npcPartialAuthority, npcCompleteAuthority,
                npcSystems, npcTalents, false);
    }

    public EvolutionPolicy(long revision, boolean npcGrowth, boolean monsterGrowth, boolean factions,
                           boolean supernaturalCombat, boolean npcPartialAuthority, boolean npcCompleteAuthority, boolean npcSystems) {
        this(revision, npcGrowth, monsterGrowth, factions, supernaturalCombat, npcPartialAuthority, npcCompleteAuthority, npcSystems, false);
    }

    public EvolutionPolicy(long revision, boolean npcGrowth, boolean monsterGrowth, boolean factions,
                           boolean supernaturalCombat, boolean npcPartialAuthority, boolean npcCompleteAuthority) {
        this(revision, npcGrowth, monsterGrowth, factions, supernaturalCombat, npcPartialAuthority, npcCompleteAuthority, false);
    }

    /** Earlier saves and callers never acquire new options during migration. */
    public EvolutionPolicy(long revision, boolean npcGrowth, boolean monsterGrowth, boolean factions) {
        this(revision,npcGrowth,monsterGrowth,factions,false,false,false);
    }

    public EvolutionPolicy {
        if (revision < 0) throw new IllegalArgumentException("Negative evolution settings revision");
    }

    public static EvolutionPolicy disabled() { return new EvolutionPolicy(0, false, false, false); }

    public boolean enabled(Feature feature) {
        return switch (Objects.requireNonNull(feature, "feature")) {
            case NPC_GROWTH -> npcGrowth;
            case MONSTER_GROWTH -> monsterGrowth;
            case FACTIONS -> factions;
            case SUPERNATURAL_COMBAT -> supernaturalCombat;
            case NPC_PARTIAL_AUTHORITY -> npcPartialAuthority;
            case NPC_COMPLETE_AUTHORITY -> npcCompleteAuthority;
            case NPC_SYSTEMS -> npcSystems;
            case NPC_TALENTS -> npcTalents;
            case NPC_DIVINE_EVOLUTION -> npcDivineEvolution;
            case PLAYER_PHYSICAL -> playerPhysical;
            case NPC_LOGISTICS -> npcLogistics;
            case NPC_SCOUTING -> npcScouting;
            case NPC_RESEARCH -> npcResearch;
        };
    }

    /** Rejected or repeated edits cannot consume a revision or reset earned state. */
    public EvolutionPolicy change(long expectedRevision, Feature feature, boolean enabled) {
        if (expectedRevision != revision) throw new IllegalStateException("Evolution settings changed; refresh first");
        if (enabled(feature) == enabled) return this;
        if (revision == Long.MAX_VALUE) throw new IllegalStateException("Evolution settings revision exhausted");
        return new EvolutionPolicy(revision + 1,
                feature == Feature.NPC_GROWTH ? enabled : npcGrowth,
                feature == Feature.MONSTER_GROWTH ? enabled : monsterGrowth,
                feature == Feature.FACTIONS ? enabled : factions,
                feature == Feature.SUPERNATURAL_COMBAT ? enabled : supernaturalCombat,
                feature == Feature.NPC_PARTIAL_AUTHORITY ? enabled : npcPartialAuthority,
                feature == Feature.NPC_COMPLETE_AUTHORITY ? enabled : npcCompleteAuthority,
                feature == Feature.NPC_SYSTEMS ? enabled : npcSystems,
                feature == Feature.NPC_TALENTS ? enabled : npcTalents,
                feature == Feature.NPC_DIVINE_EVOLUTION ? enabled : npcDivineEvolution,
                feature == Feature.PLAYER_PHYSICAL ? enabled : playerPhysical,
                feature == Feature.NPC_LOGISTICS ? enabled : npcLogistics,
                feature == Feature.NPC_SCOUTING ? enabled : npcScouting,
                feature == Feature.NPC_RESEARCH ? enabled : npcResearch);
    }
}
