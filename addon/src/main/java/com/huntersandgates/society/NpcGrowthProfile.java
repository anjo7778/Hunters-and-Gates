package com.huntersandgates.society;

import java.util.Objects;
import java.util.function.ToLongFunction;

/**
 * Server-domain rules for human NPC growth. This is not a second player System.
 * Persist this profile once per stable hunter identity when the society adapter
 * is implemented. Never send the private potential or training state to a client.
 */
public record NpcGrowthProfile(HumanRank awakeningRank, HumanRank currentRank,
                               HumanRank unlockedCeiling, HumanRank potentialCeiling,
                               HumanRank registeredRank, long trainingProgress) {

    /** X is the highest human rank. Player transcendence is outside this model. */
    public enum HumanRank {
        E, D, C, B, A, S, SS, SSS, EX, X;

        private HumanRank next() {
            if (this == X) throw new IllegalStateException("Already at human maximum");
            return values()[ordinal() + 1];
        }

        private boolean above(HumanRank other) {
            return ordinal() > other.ordinal();
        }
    }

    /** The only rank information intended for public guild/registration records. */
    public record PublicStatus(HumanRank registeredRank) {}

    public NpcGrowthProfile {
        Objects.requireNonNull(awakeningRank, "awakeningRank");
        Objects.requireNonNull(currentRank, "currentRank");
        Objects.requireNonNull(unlockedCeiling, "unlockedCeiling");
        Objects.requireNonNull(potentialCeiling, "potentialCeiling");
        Objects.requireNonNull(registeredRank, "registeredRank");
        if (awakeningRank.above(registeredRank) || registeredRank.above(currentRank)
                || currentRank.above(unlockedCeiling) || unlockedCeiling.above(potentialCeiling)) {
            throw new IllegalArgumentException("Inconsistent NPC rank or potential");
        }
        if (trainingProgress < 0 || (currentRank == unlockedCeiling && trainingProgress != 0)) {
            throw new IllegalArgumentException("Invalid stored training progress");
        }
    }

    /**
     * Called only on initial awakening by the future authoritative society adapter.
     * Power family, rarity, player strength and native System levels are not inputs.
     */
    public static NpcGrowthProfile awaken(HumanRank start, HumanRank unlocked, HumanRank potential) {
        return new NpcGrowthProfile(start, start, unlocked, potential, start, 0);
    }

    /**
     * Apply already-validated earned training units. The curve maps the current
     * rank to a strictly positive threshold for the next rank and must remain
     * stable for a stored profile (version/migrate it before changing thresholds).
     * Excess at a locked ceiling is discarded, not banked for future awakening.
     */
    public NpcGrowthProfile train(long units, ToLongFunction<HumanRank> curve) {
        Objects.requireNonNull(curve, "curve");
        if (units < 0) throw new IllegalArgumentException("Negative training");
        HumanRank rank = currentRank;
        long progress = trainingProgress;
        while (rank != unlockedCeiling) {
            long threshold = curve.applyAsLong(rank);
            if (threshold <= 0 || progress >= threshold) {
                throw new IllegalArgumentException("Invalid training curve or stored progress");
            }
            long needed = threshold - progress;
            if (units < needed) {
                // This addition cannot overflow: the result is below threshold.
                progress += units;
                return withGrowth(rank, unlockedCeiling, progress);
            }
            units -= needed;
            rank = rank.next();
            progress = 0;
        }
        return withGrowth(rank, unlockedCeiling, 0);
    }

    /**
     * One approved reawakening unlocks one additional rank band, not strength.
     * The caller must validate rarity, eligibility and event identity first.
     * This operation never rerolls the original potential ceiling.
     */
    public NpcGrowthProfile unlockCapacity() {
        if (unlockedCeiling == potentialCeiling) return this;
        return withGrowth(currentRank, unlockedCeiling.next(), trainingProgress);
    }

    /** An authoritative evaluator refreshes the registered rank, not potential. */
    public NpcGrowthProfile reassess() {
        return new NpcGrowthProfile(awakeningRank, currentRank, unlockedCeiling,
                potentialCeiling, currentRank, trainingProgress);
    }

    public PublicStatus publicStatus() {
        return new PublicStatus(registeredRank);
    }

    private NpcGrowthProfile withGrowth(HumanRank rank, HumanRank unlocked, long progress) {
        return new NpcGrowthProfile(awakeningRank, rank, unlocked, potentialCeiling,
                registeredRank, progress);
    }
}
