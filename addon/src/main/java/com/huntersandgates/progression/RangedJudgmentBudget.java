package com.huntersandgates.progression;

import java.util.Optional;

/** Pure, immutable admission quote for the redesigned kit. NOT a payment, spawn, or authority grant.
 * One snapshot drives output, price and capacity; native ownership must commit before activation. */
public final class RangedJudgmentBudget {
    private RangedJudgmentBudget() {}
    public static final int STANDARD_WEIGHT = 1, TITAN_WEIGHT = 3;
    public record Snapshot(double rawIntelligence, double availableMana, double dodgeReserve,
                           int capacity, int occupied, double regenPerSecond) {
        public Snapshot {
            if (!Double.isFinite(rawIntelligence) || rawIntelligence < 0 || rawIntelligence > UncappedProgressionRules.MAX_EXACT_INTEGER_STAT
                    || !Double.isFinite(availableMana) || availableMana < 0 || !Double.isFinite(dodgeReserve) || dodgeReserve < 0
                    || !Double.isFinite(regenPerSecond) || regenPerSecond < 0 || capacity < 0 || occupied < 0 || occupied > capacity)
                throw new IllegalArgumentException("Invalid combat snapshot");
        }
    }
    public record Plan(int standard, int titan, int capacityUsed, double outputRawIntelligence, int nativeManaCost) {}
    /** No promise of a specific cast rate: the native cooldown, charge and live owner limits still apply. */
    public static Optional<Plan> quoteBlasters(Snapshot s, int standard, int titan, double outputRawIntelligence,
                                                double firingLoad, UncappedProgressionRules.Band band) {
        if (s == null || standard < 0 || titan < 0 || standard + (long)titan == 0
                || !Double.isFinite(outputRawIntelligence) || outputRawIntelligence < 0 || outputRawIntelligence > s.rawIntelligence()
                || !Double.isFinite(firingLoad) || firingLoad < 1) return Optional.empty();
        long weight = standard + TITAN_WEIGHT * (long)titan;
        if (weight > s.capacity() - s.occupied()) return Optional.empty();
        // Price the actual selected numerical output and structural workload once.
        double availableOutput = UncappedStatChannels.linearChannel(s.rawIntelligence());
        double actualOutput = UncappedStatChannels.linearChannel(outputRawIntelligence);
        var cost = UncappedProgressionRules.quote(band, availableOutput, actualOutput, weight * firingLoad);
        if (cost.isEmpty() || cost.getAsInt() > s.availableMana()) return Optional.empty();
        double remaining = s.availableMana() - cost.getAsInt();
        if (remaining < s.dodgeReserve() || !(remaining < s.availableMana())
                || Math.abs((s.availableMana() - remaining) - cost.getAsInt()) > 1e-6) return Optional.empty();
        return Optional.of(new Plan(standard, titan, (int)weight, outputRawIntelligence, cost.getAsInt()));
    }
    /** New source output may not use full caster Intelligence after a lower-output quote.
     * Retain the legacy numerical curve in this illustrative adapter until actual damage tuning. */
    public static float beamDamage(Plan plan, double base, boolean titan) {
        if (plan == null || (titan ? plan.titan() : plan.standard()) <= 0) throw new IllegalArgumentException("No such paid planned node");
        return UncappedStatChannels.legacyMagic(base, plan.outputRawIntelligence()) * (titan ? 2.5f : 1f);
    }
    public enum Spending { EMERGENCY, CONSERVATIVE, BALANCED, AGGRESSIVE, OVERWHELMING }
    /** Read-only recommendation using actual permitted rolling regeneration and existing commitments.
     * High regeneration is not future cash: a new cast still needs an immediate native payment. */
    public static Spending strategy(Snapshot s, double committedPerSecond) {
        if (s == null || !Double.isFinite(committedPerSecond) || committedPerSecond < 0) throw new IllegalArgumentException("Invalid load");
        if (s.availableMana() <= s.dodgeReserve()) return Spending.EMERGENCY;
        if (committedPerSecond == 0) return s.regenPerSecond() == 0 ? Spending.BALANCED : Spending.AGGRESSIVE;
        double ratio = s.regenPerSecond() / committedPerSecond;
        if (ratio < .4) return Spending.CONSERVATIVE;
        if (ratio < 1) return Spending.BALANCED;
        return ratio >= 1.5 ? Spending.OVERWHELMING : Spending.AGGRESSIVE;
    }
}
