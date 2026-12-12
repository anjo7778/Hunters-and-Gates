package com.huntersandgates.progression;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.OptionalInt;

/** Candidate mathematical foundation only. Native SLR still owns all live state and payments. */
public final class UncappedProgressionRules {
    public static final int NATIVE_TECHNICAL_LEVEL_LIMIT = Integer.MAX_VALUE - 1;
    public static final int NATIVE_CONFIGURED_CAP_MAX = 300;
    public static final double CANDIDATE_STAT_KNEE = 1_000.0;
    public static final double MAX_EXACT_INTEGER_STAT = 9_007_199_254_740_991.0;
    private UncappedProgressionRules() {}

    /** Keep the native curve and fractional banked XP; never loop once per gained level. */
    public static LevelAdvance advance(int level, BigDecimal xp, int configuredCap) {
        return advanceLimited(level, xp, configuredCap, NATIVE_TECHNICAL_LEVEL_LIMIT);
    }

    /** Batch boundary for the native int-valued skill-point award. Excess XP stays banked. */
    public static LevelAdvance advanceLimited(int level, BigDecimal xp, int configuredCap, int maximumGain) {
        if (level < 0 || level > NATIVE_TECHNICAL_LEVEL_LIMIT || xp == null || xp.signum() < 0 || maximumGain < 0)
            throw new IllegalArgumentException("Invalid native progression input");
        int ceiling = configuredCap <= 0 ? NATIVE_TECHNICAL_LEVEL_LIMIT
                : Math.min(configuredCap, NATIVE_CONFIGURED_CAP_MAX);
        // Lowering a world cap does not erase a previously earned level or banked XP.
        int low = level, high = (int) Math.min(Math.max(level, ceiling), (long) level + maximumGain);
        while (low < high) {
            int middle = low + (int) (((long) high - low + 1L) / 2L);
            if (xp.compareTo(requiredBetween(level, middle)) >= 0) low = middle;
            else high = middle - 1;
        }
        long gained = (long) low - level;
        return new LevelAdvance(low, xp.subtract(requiredBetween(level, low)), gained, 3L * gained);
    }

    public record LevelAdvance(int level, BigDecimal remainingXp, long levelsGained, long skillPointsGained) {}

    public static BigDecimal requiredBetween(int from, int to) {
        if (from < 0 || to < from || to > NATIVE_TECHNICAL_LEVEL_LIMIT)
            throw new IllegalArgumentException("Invalid level range");
        // 8 * (to^2 - from^2), evaluated without int/long multiplication overflow.
        return new BigDecimal(BigInteger.valueOf((long) to - from)
                .multiply(BigInteger.valueOf((long) to + from)).shiftLeft(3));
    }

    public static long requiredNext(int level) {
        if (level < 0 || level >= NATIVE_TECHNICAL_LEVEL_LIMIT)
            throw new IllegalArgumentException("No next representable native level");
        return 16L * level + 8L;
    }

    /** C1-continuous, monotonic, unbounded mathematical curve within the declared numeric domain.
     * Input is one resolved stat snapshot; callers must not soften the same stat twice. */
    public static double effectiveStat(double raw, double knee) {
        if (!Double.isFinite(raw) || raw < 0 || raw > MAX_EXACT_INTEGER_STAT
                || !Double.isFinite(knee) || knee < 1 || knee > MAX_EXACT_INTEGER_STAT)
            throw new IllegalArgumentException("Invalid stat or knee");
        if (raw <= knee) return raw;
        // Rationalized form avoids cancellation near the knee and overflow in raw*knee.
        double increment = 2.0 * (raw - knee) / (Math.sqrt(raw / knee) + 1.0);
        return knee + increment;
    }

    /** Mirrors the reviewed native Intelligence cost basis, not a flat reservoir grant. */
    public static double manaBasis(double effectiveIntelligence) {
        return finiteResult(1_000.0 + 100.0 * nonnegative(effectiveIntelligence));
    }

    /** Potential native regeneration at 20 TPS, before suppression/ceiling and addon bonuses. */
    public static double potentialRegenPerSecond(double effectiveIntelligence, double extraPerTick) {
        if (!Double.isFinite(extraPerTick)) throw new IllegalArgumentException("Invalid regen modifier");
        return Math.max(0.0, finiteResult(2.0 * nonnegative(effectiveIntelligence) + 20.0 * extraPerTick));
    }

    public enum Band {
        NOMINAL(20, .0035), LOW(80, .02), MEDIUM(200, .04), HIGH(600, .09), APEX(1500, .18);
        final int floor; final double fraction;
        Band(int floor, double fraction) { this.floor = floor; this.fraction = fraction; }
    }

    /** Quote a candidate committed cast. Output uses a selected stat strength, never an inflated reservoir.
     * Structural work (count, duration, size) is supplied once; no second output multiplier.
     * Reject non-representable native int costs rather than saturating to an underpriced cast.
     * This is not a debit or entitlement and must be coupled to the native cast transaction. */
    public static OptionalInt quote(Band band, double effectiveIntelligence, double outputIntelligence,
                                    double structuralLoad) {
        if (band == null || !Double.isFinite(effectiveIntelligence) || effectiveIntelligence < 0
                || effectiveIntelligence > MAX_EXACT_INTEGER_STAT || !Double.isFinite(outputIntelligence)
                || outputIntelligence < 0 || outputIntelligence > effectiveIntelligence
                || !Double.isFinite(structuralLoad) || structuralLoad < 1) return OptionalInt.empty();
        double cost = Math.ceil(Math.max(band.floor, band.fraction * manaBasis(outputIntelligence)) * structuralLoad);
        if (!Double.isFinite(cost) || cost < 1 || cost > Integer.MAX_VALUE) return OptionalInt.empty();
        return OptionalInt.of((int) cost);
    }

    /** Manifestation may recoup no more than half its own upkeep, never create mana from suppression. */
    public static double manifestationBonus(double permittedRegen, double upkeep, double requestedFraction) {
        nonnegative(permittedRegen); nonnegative(upkeep); nonnegative(requestedFraction);
        double boundedFraction = Math.min(.5, requestedFraction);
        return Math.min(permittedRegen * boundedFraction, upkeep * .5);
    }

    /** Limits only the Agility-derived sprint factor, leaving native dash, other mods and sprint modifiers separate. */
    public static double agilitySprintFactor(double effectiveAgility, double usagePercent, double factorLimit) {
        nonnegative(effectiveAgility); nonnegative(usagePercent);
        if (!Double.isFinite(factorLimit) || factorLimit < 1) throw new IllegalArgumentException("Invalid speed limit");
        return Math.min(factorLimit, 1.0 + .005 * effectiveAgility * (Math.min(100, usagePercent) / 100.0));
    }

    private static double nonnegative(double value) {
        if (!Double.isFinite(value) || value < 0) throw new IllegalArgumentException("Invalid numeric input");
        return value;
    }
    private static double finiteResult(double value) {
        if (!Double.isFinite(value)) throw new IllegalArgumentException("Non-finite derived value");
        return value;
    }
}
