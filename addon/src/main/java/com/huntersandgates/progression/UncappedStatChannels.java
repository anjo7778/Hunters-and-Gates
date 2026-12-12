package com.huntersandgates.progression;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.Optional;

/** Channel-specific candidate. Raw ownership never changes; no second stats or XP ledger.
 * Native item/effect contributions must be resolved before projecting a numerical channel. */
public final class UncappedStatChannels {
    public static final double KNEE = 1_000;
    public static final double SPRINT_STAT_LIMIT = 4;
    public static final int MAX_INVESTMENT = 10_000;
    private static final double MAX_EXACT = UncappedProgressionRules.MAX_EXACT_INTEGER_STAT;
    private static final BigInteger LONG_MAX = BigInteger.valueOf(Long.MAX_VALUE);
    private UncappedStatChannels() {}

    public static double linearChannel(double resolvedStat) {
        return UncappedProgressionRules.effectiveStat(resolvedStat, KNEE);
    }
    /** Native strength contribution, before weapon, Epic Fight and other modifiers. */
    public static double physicalBase(double resolvedStrength) {
        return 1 + .075 * linearChannel(resolvedStrength);
    }
    /** Preserve the native raw-vitality basis, not a new equipment-health stacking path. */
    public static double healthBase(double rawVitality) { return 20 + .5 * linearChannel(rawVitality); }
    public static double armorBase(double rawVitality) { return .06 * linearChannel(rawVitality); }
    /** Preserve the existing shared spell formula, already diminishing and bounded. */
    public static float legacyMagic(double base, double resolvedIntelligence) {
        if (!valid(base) || !valid(resolvedIntelligence)) throw new IllegalArgumentException("Invalid damage inputs");
        return (float)Math.min(1024, base + .65 * Math.sqrt(resolvedIntelligence));
    }
    public static double manaBasis(double resolvedIntelligence) {
        return UncappedProgressionRules.manaBasis(linearChannel(resolvedIntelligence));
    }
    /** Flat reservoirs are not cost basis and do not increase Intelligence recovery. */
    public static double manaMaximum(double resolvedIntelligence, double flatReservoir) {
        if (!valid(flatReservoir)) throw new IllegalArgumentException("Invalid reservoir");
        return manaBasis(resolvedIntelligence) + flatReservoir;
    }
    public static double regenPerSecond(double resolvedIntelligence, double nativeExtraPerTick) {
        return UncappedProgressionRules.potentialRegenPerSecond(linearChannel(resolvedIntelligence), nativeExtraPerTick);
    }
    public static double sprintMultiplier(double nativeDash, double resolvedAgility, double usagePercent, boolean sprinting) {
        if (!valid(nativeDash) || !valid(resolvedAgility) || !valid(usagePercent))
            throw new IllegalArgumentException("Invalid movement inputs");
        return sprinting ? nativeDash * UncappedProgressionRules.agilitySprintFactor(resolvedAgility, usagePercent, SPRINT_STAT_LIMIT) : nativeDash;
    }

    public enum InvestmentStatus { READY, NO_POINTS, INVALID, UNREPRESENTABLE }
    public record Investment(InvestmentStatus status, int spent, double remainingPoints, double newRawStat) {
        public boolean ready() { return status == InvestmentStatus.READY; }
    }
    /** At the original native allocation boundary. Keeps the 1:1 rate and 10k request
     * limit, removes only the Perception ceiling when adopted, and never narrows the bank to int.
     * Fractional balances remain banked; native near-integer drift is normalized only within 1e-6. */
    public static Investment invest(double rawStat, double available, int requested) {
        if (!valid(rawStat) || !valid(available) || requested <= 0)
            return new Investment(InvestmentStatus.INVALID, 0, available, rawStat);
        double nearest = Math.rint(available);
        double bank = Math.abs(nearest - available) <= 1e-6 ? nearest : available;
        int spend = (int)Math.min(Math.min(requested, MAX_INVESTMENT), Math.floor(bank));
        if (spend <= 0) return new Investment(InvestmentStatus.NO_POINTS, 0, available, rawStat);
        double next = rawStat + spend, remaining = bank - spend;
        if (!valid(next) || !valid(remaining) || next <= rawStat
                || new BigDecimal(next).subtract(new BigDecimal(rawStat)).subtract(BigDecimal.valueOf(spend)).abs().compareTo(new BigDecimal("0.000001")) > 0
                || new BigDecimal(bank).subtract(new BigDecimal(remaining)).subtract(BigDecimal.valueOf(spend)).abs().compareTo(new BigDecimal("0.000001")) > 0)
            return new Investment(InvestmentStatus.UNREPRESENTABLE, 0, available, rawStat);
        return new Investment(InvestmentStatus.READY, spend, remaining, next);
    }

    /** Exact integer form of the same continuous curve, floored only at the final level increment.
     * NPC owner level remains unchanged, and only authenticated sovereign projections may use it. */
    public static BigInteger npcEffectiveLevels(long gainedLevels) {
        if (gainedLevels < 0) throw new IllegalArgumentException("Negative level gain");
        BigInteger n = BigInteger.valueOf(gainedLevels), knee = BigInteger.valueOf((long)KNEE);
        if (n.compareTo(knee) <= 0) return n;
        return n.multiply(knee).shiftLeft(2).sqrt().subtract(knee);
    }
    /** Native 2% growth from each effective level, with explicit long representation boundary. */
    public static long npcProjection(long baseline, long earnedLevel) {
        if (baseline < 0 || earnedLevel < 1) throw new IllegalArgumentException("Invalid sovereign projection");
        BigInteger base = BigInteger.valueOf(baseline);
        BigInteger n = BigInteger.valueOf(earnedLevel - 1), knee = BigInteger.valueOf((long)KNEE);
        // Floor only after scaling the actual baseline, not before; otherwise a high-level
        // character would have long plateaus from integer effective-level rounding.
        BigInteger bonusNumerator = n.compareTo(knee) <= 0 ? base.multiply(n)
                : base.multiply(base).multiply(knee).multiply(n).shiftLeft(2).sqrt().subtract(base.multiply(knee));
        return base.add(bonusNumerator.divide(BigInteger.valueOf(50))).min(LONG_MAX).longValueExact();
    }
    public static long authenticatedNpcProjection(long baseline, long level, String savedIdentity, String authenticatedIdentity) {
        if (baseline < 0) throw new IllegalArgumentException("Invalid baseline");
        if (savedIdentity == null || savedIdentity.isBlank() || !savedIdentity.equals(authenticatedIdentity)) return baseline;
        return npcProjection(baseline, level);
    }
    private static boolean valid(double n) { return Double.isFinite(n) && n >= 0 && n <= MAX_EXACT; }
}
