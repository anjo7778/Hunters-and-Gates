package com.huntersandgates.evolution;

import java.util.Objects;

/** Saved, explicit adoption of independently verified expansion components. */
public record EvolutionPolicy(long revision, boolean npcGrowth, boolean monsterGrowth, boolean factions) {
    public enum Feature { NPC_GROWTH, MONSTER_GROWTH, FACTIONS }

    public EvolutionPolicy {
        if (revision < 0) throw new IllegalArgumentException("Negative evolution settings revision");
    }

    public static EvolutionPolicy disabled() { return new EvolutionPolicy(0, false, false, false); }

    public boolean enabled(Feature feature) {
        return switch (Objects.requireNonNull(feature, "feature")) {
            case NPC_GROWTH -> npcGrowth;
            case MONSTER_GROWTH -> monsterGrowth;
            case FACTIONS -> factions;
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
                feature == Feature.FACTIONS ? enabled : factions);
    }
}
