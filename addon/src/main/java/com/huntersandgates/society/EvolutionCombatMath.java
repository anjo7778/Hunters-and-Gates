package com.huntersandgates.society;

import java.math.BigInteger;

/** Pure finite projection of relative earned combat capability onto native health. */
public final class EvolutionCombatMath {
    private static final double LOG_TWO = Math.log(2);
    private static final double MAX_DAMAGE_LOG = log2(Float.MAX_VALUE / 4D);
    private static final double MIN_DAMAGE_LOG = log2(Float.MIN_VALUE);

    public record Scale(double outputLog2, double durabilityLog2) {
        public static final Scale IDENTITY = new Scale(0, 0);

        public Scale {
            if (!Double.isFinite(outputLog2) || !Double.isFinite(durabilityLog2)
                    || outputLog2 < 0 || durabilityLog2 < 0) {
                throw new IllegalArgumentException("Invalid combat projection scale");
            }
        }

        public static Scale multipliers(double output, double durability) {
            if (!Double.isFinite(output) || !Double.isFinite(durability) || output < 1 || durability < 1) {
                throw new IllegalArgumentException("Invalid combat projection multiplier");
            }
            return new Scale(log2(output), log2(durability));
        }
    }

    /** Equal scales cancel before exponentiation, including astronomical values. */
    public static float damage(float nativeDamage, Scale attacker, Scale defender) {
        if (!Float.isFinite(nativeDamage) || nativeDamage <= 0) return nativeDamage;
        double exponent = attacker.outputLog2 - defender.durabilityLog2;
        if (exponent == 0) return nativeDamage;
        double resultLog = log2(nativeDamage) + exponent;
        if (resultLog >= MAX_DAMAGE_LOG) return Float.MAX_VALUE / 4F;
        if (resultLog < MIN_DAMAGE_LOG) return 0;
        return (float) Math.pow(2, resultLog);
    }

    public static double log2(double positive) {
        if (!Double.isFinite(positive) || positive <= 0) throw new IllegalArgumentException("Nonpositive value");
        return Math.log(positive) / LOG_TWO;
    }

    /** No lossy conversion of the entire integer into an infinite double. */
    public static double log2(BigInteger positive) {
        if (positive == null || positive.signum() <= 0) throw new IllegalArgumentException("Nonpositive integer");
        int shift = Math.max(0, positive.bitLength() - 53);
        return log2(positive.shiftRight(shift).doubleValue()) + shift;
    }

    public static double log2Sum(double positiveConstant, double otherLog2) {
        double constantLog = log2(positiveConstant);
        double maximum = Math.max(constantLog, otherLog2);
        return maximum + log2(1 + Math.pow(2, -Math.abs(constantLog - otherLog2)));
    }

    private EvolutionCombatMath() {}
}
