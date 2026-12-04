package com.huntersandgates.society.generation;

import java.util.Objects;

/** Preflight only: native template sizes are estimates until actual bootstrap is measured. */
public record FoundingPopulationBudget(int requested, int initialGuildSlots, int maintainedGuildSlots,
                                      int nativeIndependentTarget, int recordCapacity) {
    public enum Decision { CAPACITY_EXCEEDED, GUILD_QUOTA_EXCEEDS_TARGET, NATIVE_QUOTA_MISMATCH, CANDIDATE }

    public FoundingPopulationBudget {
        if (requested <= 0 || initialGuildSlots < 0 || maintainedGuildSlots < initialGuildSlots
                || nativeIndependentTarget < 0 || recordCapacity <= 0)
            throw new IllegalArgumentException("Invalid founding population budget");
    }

    public static FoundingPopulationBudget of(SocietyGenerationPlan plan, int initialGuildSlots,
            int maintainedGuildSlots, int nativeIndependentTarget, int recordCapacity) {
        Objects.requireNonNull(plan);
        if (plan.mode() != SocietyGenerationPlan.Mode.ORIGINAL)
            throw new IllegalArgumentException("Original founding plan required");
        return new FoundingPopulationBudget(plan.population().target(), initialGuildSlots,
                maintainedGuildSlots, nativeIndependentTarget, recordCapacity);
    }

    public int requestedIndependentSlots() { return Math.max(0, requested - initialGuildSlots); }
    public long initialNativeSlots() { return (long) initialGuildSlots + nativeIndependentTarget; }
    public long maintainedNativeSlots() { return (long) maintainedGuildSlots + nativeIndependentTarget; }

    /** A candidate is not an acceptance result; native member counting and runtime caps still require verification. */
    public Decision decision() {
        if (requested > recordCapacity || maintainedNativeSlots() > recordCapacity) return Decision.CAPACITY_EXCEEDED;
        if (initialGuildSlots > requested || maintainedGuildSlots > requested) return Decision.GUILD_QUOTA_EXCEEDS_TARGET;
        if (initialNativeSlots() != requested || maintainedNativeSlots() > requested) return Decision.NATIVE_QUOTA_MISMATCH;
        return Decision.CANDIDATE;
    }
}
