package com.huntersandgates.dungeon.suppression;

/** Explicit prospective admission only. Existing native rooms own their rules. */
public record SuppressionGatePolicy(long worldSeed, long revision, boolean enabled) {
    public SuppressionGatePolicy {
        if (revision < 1) throw new IllegalArgumentException("Suppression policy has no explicit adoption");
    }
    public static SuppressionGatePolicy adopt(long seed) { return new SuppressionGatePolicy(seed, 1, true); }
    public SuppressionGatePolicy withEnabled(boolean value) {
        if (value == enabled) return this;
        if (revision == Long.MAX_VALUE) throw new IllegalStateException("Suppression policy revision is exhausted");
        return new SuppressionGatePolicy(worldSeed, revision + 1, value);
    }
}
