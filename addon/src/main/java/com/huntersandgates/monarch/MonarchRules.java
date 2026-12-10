package com.huntersandgates.monarch;

import java.util.Objects;

/** Saved world rules only; native claims and character records own actual identity. */
public record MonarchRules(Mode mode, boolean exceptionalAwakenings, int candidateChancePerMillion) {
    public enum Mode {
        LEGACY("Existing progression", false, false, false),
        PLAYER_EXCLUSIVE("Player exclusive", false, false, true),
        UNIQUE("Unique Monarchs", true, false, true),
        LIVING_WORLD("Living world", true, true, true),
        UNRESTRICTED("Unrestricted", true, true, false);

        private final String label;
        private final boolean npcs, autonomous, unique;
        Mode(String label, boolean npcs, boolean autonomous, boolean unique) {
            this.label = label; this.npcs = npcs; this.autonomous = autonomous; this.unique = unique;
        }
        public String label() { return label; }
        public boolean allowsNpcs() { return npcs; }
        public boolean autonomousNpcs() { return autonomous; }
        public boolean unique() { return unique; }
    }

    public MonarchRules {
        Objects.requireNonNull(mode, "Monarch mode");
        if (candidateChancePerMillion < 0 || candidateChancePerMillion > 1_000_000)
            throw new IllegalArgumentException("Candidate chance must be 0 to 1000000 per million");
    }

    public static MonarchRules legacy() { return new MonarchRules(Mode.LEGACY, false, 1_000); }
    public static MonarchRules recommended() { return new MonarchRules(Mode.LIVING_WORLD, false, 1_000); }
    public boolean active() { return mode != Mode.LEGACY; }
    public MonarchRules withMode(Mode next) { return new MonarchRules(next, exceptionalAwakenings, candidateChancePerMillion); }
    public MonarchRules withExceptionalAwakenings(boolean value) { return new MonarchRules(mode, value, candidateChancePerMillion); }
    public MonarchRules withCandidateChance(int value) { return new MonarchRules(mode, exceptionalAwakenings, value); }
    public boolean permitsNewFamily(String family) { return !active() || MonarchRoster.permitsNewFamily(family); }
}
