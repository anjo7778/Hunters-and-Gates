package com.huntersandgates.society;

import java.math.BigInteger;
import java.util.Objects;

/**
 * Exact continuation of the native Hunter Society XP curve, owned by the same
 * actor's inline profile. It contains no clock, rank, family, System or player
 * input. Native primitive fields are compatibility projections, not another XP
 * balance, after the enclosing actor opts into this representation.
 */
public record EvolutionProgress(BigInteger level, BigInteger xp, int fractionalXp) {
    private static final BigInteger HUNDRED = BigInteger.valueOf(100);
    private static final BigInteger THIRTY_FIVE = BigInteger.valueOf(35);
    private static final BigInteger THOUSAND = BigInteger.valueOf(1_000);

    public EvolutionProgress {
        Objects.requireNonNull(level, "level");
        Objects.requireNonNull(xp, "xp");
        if (level.signum() <= 0 || xp.signum() < 0 || xp.compareTo(nextLevelCost(level)) >= 0
                || fractionalXp < 0 || fractionalXp >= 1_000) {
            throw new IllegalArgumentException("Invalid continued native progression");
        }
    }

    /** Import actual earned native state once; never reconstruct discarded XP. */
    public static EvolutionProgress fromNative(int level, long xp) {
        if (level < 1 || level > 100 || xp < 0) {
            throw new IllegalArgumentException("Unsupported native progression baseline");
        }
        return new EvolutionProgress(BigInteger.valueOf(level), BigInteger.valueOf(xp), 0);
    }

    /** Native formula, without its level-100 argument clamp. */
    public static BigInteger nextLevelCost(BigInteger level) {
        if (level == null || level.signum() <= 0) throw new IllegalArgumentException("Invalid level");
        return level.multiply(level).shiftLeft(1).add(level.multiply(THIRTY_FIVE)).add(HUNDRED);
    }

    /** Exact sum of all level costs before the supplied level. */
    public static BigInteger cumulativeCost(BigInteger level) {
        if (level == null || level.signum() <= 0) throw new IllegalArgumentException("Invalid level");
        BigInteger n = level.subtract(BigInteger.ONE);
        BigInteger triangular = n.multiply(level).divide(BigInteger.TWO);
        BigInteger twiceSquares = n.multiply(level).multiply(n.shiftLeft(1).add(BigInteger.ONE))
                .divide(BigInteger.valueOf(3));
        return n.multiply(HUNDRED).add(triangular.multiply(THIRTY_FIVE)).add(twiceSquares);
    }

    /**
     * Talent affects learning efficiency, never a maximum level. Fractional XP
     * survives small awards, so splitting the same evidence cannot round extra
     * experience into existence. The server must validate and consume evidence
     * before calling this arithmetic operation.
     */
    public EvolutionProgress award(long rawAmount, int efficiencyPermille) {
        if (rawAmount < 0 || efficiencyPermille < 1 || efficiencyPermille > 10_000) {
            throw new IllegalArgumentException("Invalid continued XP award");
        }
        if (rawAmount == 0) return this;
        BigInteger[] scaled = BigInteger.valueOf(rawAmount).multiply(BigInteger.valueOf(efficiencyPermille))
                .add(BigInteger.valueOf(fractionalXp)).divideAndRemainder(THOUSAND);
        BigInteger available = xp.add(scaled[0]);
        int remainder = scaled[1].intValueExact();
        BigInteger nextCost = nextLevelCost(level);
        if (available.compareTo(nextCost) < 0) return new EvolutionProgress(level, available, remainder);

        BigInteger total = cumulativeCost(level).add(available);
        BigInteger low = level;
        // Costs are increasing. This is a strict upper bound on affordable
        // levels and makes the search logarithmic even for a Long.MAX_VALUE award.
        BigInteger high = level.add(available.divide(nextCost)).add(BigInteger.ONE);
        while (high.subtract(low).compareTo(BigInteger.ONE) > 0) {
            BigInteger middle = low.add(high).shiftRight(1);
            if (cumulativeCost(middle).compareTo(total) <= 0) low = middle;
            else high = middle;
        }
        return new EvolutionProgress(low, total.subtract(cumulativeCost(low)), remainder);
    }

    /** Native APIs still expect the audited 1..100 mastery carrier. */
    public int nativeLevelCarrier() {
        return level.min(HUNDRED).intValueExact();
    }

    public long nativeXpCarrier() {
        return level.compareTo(HUNDRED) >= 0 ? 0 : xp.longValueExact();
    }
}
