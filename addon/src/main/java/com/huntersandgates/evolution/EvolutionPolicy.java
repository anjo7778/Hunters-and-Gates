package com.huntersandgates.evolution;

import java.util.Objects;

/** Saved, explicit adoption of independently verified expansion components. */
public record EvolutionPolicy(long revision, boolean npcGrowth, boolean monsterGrowth, boolean factions,
                              boolean supernaturalCombat, boolean npcPartialAuthority, boolean npcCompleteAuthority,
                              boolean npcDivineProgression) {
    public enum Feature { NPC_GROWTH, MONSTER_GROWTH, FACTIONS, SUPERNATURAL_COMBAT, NPC_PARTIAL_AUTHORITY, NPC_COMPLETE_AUTHORITY, NPC_DIVINE_PROGRESSION }

    /** Earlier saves and callers never acquire new options during migration. */
    public EvolutionPolicy(long revision, boolean npcGrowth, boolean monsterGrowth, boolean factions) {
        this(revision,npcGrowth,monsterGrowth,factions,false,false,false,false);
    }

    public EvolutionPolicy(long revision, boolean npcGrowth, boolean monsterGrowth, boolean factions,
                           boolean supernaturalCombat, boolean npcPartialAuthority, boolean npcCompleteAuthority) {
        this(revision,npcGrowth,monsterGrowth,factions,supernaturalCombat,npcPartialAuthority,npcCompleteAuthority,false);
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
            case NPC_DIVINE_PROGRESSION -> npcDivineProgression;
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
                feature == Feature.NPC_DIVINE_PROGRESSION ? enabled : npcDivineProgression);
    }
}
