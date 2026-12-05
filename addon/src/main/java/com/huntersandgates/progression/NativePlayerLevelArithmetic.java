package com.huntersandgates.progression;

import java.math.BigDecimal;
import java.math.BigInteger;

/** Arithmetic for the pinned native player's 16L + 8 XP curve; owns no saved balance or reward. */
public final class NativePlayerLevelArithmetic {
    public static final int MAX_NATIVE_LEVEL = Integer.MAX_VALUE - 1;

    public enum Status {
        UNCHANGED, ADVANCED, CAPPED,
        UNSUPPORTED_INPUT, NATIVE_LIMIT, UNREPRESENTABLE_REMAINDER, UNSUPPORTED_BALANCE;

        public boolean unsupported() {
            return this == UNSUPPORTED_INPUT || this == NATIVE_LIMIT
                    || this == UNREPRESENTABLE_REMAINDER || this == UNSUPPORTED_BALANCE;
        }
    }

    /** Only ADVANCED supplies replacement native locals. Every other result leaves the raw owner untouched. */
    public record Result(Status status, int level, double xp, int gainedLevels) {
        public boolean advances() { return status == Status.ADVANCED; }
    }

    /**
     * The caller supplies the original LevelCapRules.resolveCap result. The
     * original native cast of a finite fractional level is retained; a result
     * with no advancement never replaces the owner's raw double level.
     */
    public static Result resolve(double rawLevel, double xp, int resolvedCap) {
        int start = (int) rawLevel;
        if (!Double.isFinite(rawLevel) || rawLevel < 0 || !Double.isFinite(xp) || xp < 0 || resolvedCap < 0)
            return unchanged(Status.UNSUPPORTED_INPUT, start, xp);
        if (resolvedCap > 0 && start >= resolvedCap) return unchanged(Status.CAPPED, start, xp);
        if (rawLevel >= MAX_NATIVE_LEVEL) return unchanged(Status.NATIVE_LIMIT, start, xp);

        // Each individual cost is exactly representable in double throughout
        // the existing int-level envelope. Most native ticks stop here.
        long nextCost = 16L * start + 8;
        if (xp < nextCost) return unchanged(Status.UNCHANGED, start, xp);

        BigDecimal exactXp = new BigDecimal(xp); // Exact stored binary value, not its shortest decimal spelling.
        BigInteger wholeXp = exactXp.toBigInteger();
        int low = start;
        int high = resolvedCap > 0 ? Math.min(resolvedCap, MAX_NATIVE_LEVEL) : MAX_NATIVE_LEVEL;
        // The inclusive native int interval requires at most 31 comparisons.
        while (low < high) {
            int middle = low + ((high - low + 1) >>> 1);
            if (cost(start, middle).compareTo(wholeXp) <= 0) low = middle;
            else high = middle - 1;
        }
        if (low == start) return unchanged(Status.UNCHANGED, start, xp);

        BigDecimal exactRemainder = exactXp.subtract(new BigDecimal(cost(start, low)));
        double remainder = exactRemainder.doubleValue();
        if (!Double.isFinite(remainder) || remainder < 0
                || new BigDecimal(remainder).compareTo(exactRemainder) != 0)
            return unchanged(Status.UNREPRESENTABLE_REMAINDER, start, xp);

        return new Result(Status.ADVANCED, low, remainder, low - start);
    }

    /** Native SkillPoints is a double; all original int-sized level rewards fit exactly in it. */
    public static double skillPointsForLevels(int gainedLevels) {
        return 3.0 * Math.max(0, gainedLevels);
    }

    /** The original administrative path uses its previous nonnegative integer level floor. */
    public static double skillPointsForIncrease(int requestedLevel, int previousLevelFloor) {
        return 3.0 * Math.max(0L, (long) requestedLevel - Math.max(0, previousLevelFloor));
    }

    /** Preserve ordinary native addition, while refusing an invalid input or newly nonfinite result. */
    public static boolean finiteAddition(double previous, double increment) {
        return Double.isFinite(previous) && Double.isFinite(increment) && Double.isFinite(previous + increment);
    }

    private static Result unchanged(Status status, int level, double xp) {
        return new Result(status, level, xp, 0);
    }

    private static BigInteger cost(int start, int end) {
        // Both squares fit signed long; their nonnegative difference does too.
        // Only the final factor eight needs the wider temporary representation.
        long difference = (long) end * end - (long) start * start;
        return BigInteger.valueOf(difference).shiftLeft(3);
    }

    private NativePlayerLevelArithmetic() {}
}
