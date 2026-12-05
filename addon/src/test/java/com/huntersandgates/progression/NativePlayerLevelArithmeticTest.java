package com.huntersandgates.progression;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Duration;
import java.util.Random;
import org.junit.jupiter.api.Test;

import static com.huntersandgates.progression.NativePlayerLevelArithmetic.Status.*;
import static org.junit.jupiter.api.Assertions.*;

final class NativePlayerLevelArithmeticTest {
    @Test void ordinaryEarnedCostsAndFractionalRemainderStayNative() {
        var result = NativePlayerLevelArithmetic.resolve(6, 367.25, 0);
        assertEquals(ADVANCED, result.status());
        assertEquals(9, result.level());
        assertEquals(3, result.gainedLevels());
        assertEquals(7.25, result.xp());
    }

    @Test void smallBalancesMatchAnIndependentWidePerLevelReference() {
        var random = new Random(0x4e41544956454cL);
        for (int i = 0; i < 1_000; i++) {
            int start = random.nextInt(500);
            double balance = random.nextInt(1_000_000) + random.nextInt(4) * .25;
            int cap = i % 3 == 0 ? 300 : 0;
            int expected = start;
            double remaining = balance;
            while ((cap == 0 || expected < cap) && remaining >= 16L * expected + 8) {
                remaining -= 16L * expected + 8;
                expected++;
            }
            var actual = NativePlayerLevelArithmetic.resolve(start, balance, cap);
            assertEquals(expected, actual.level());
            assertEquals(remaining, actual.xp());
            assertEquals(expected - start, actual.gainedLevels());
        }
    }

    @Test void zeroXpCannotExploitTheFirstNegativeIntCost() {
        assertTrue(16 * 134_217_728 + 8 < 0, "The actual old int expression demonstrates the defect");
        var result = NativePlayerLevelArithmetic.resolve(134_217_728, 0, 0);
        assertEquals(UNCHANGED, result.status());
        assertEquals(134_217_728, result.level());
        assertEquals(0, result.gainedLevels());
        assertEquals(0, result.xp());
    }

    @Test void theLastSafeCostCrossesTheFrontierExactlyOnce() {
        var result = NativePlayerLevelArithmetic.resolve(134_217_727, 2_147_483_640.0, 0);
        assertEquals(ADVANCED, result.status());
        assertEquals(134_217_728, result.level());
        assertEquals(1, result.gainedLevels());
        assertEquals(0, result.xp());
        assertEquals(UNCHANGED, NativePlayerLevelArithmetic.resolve(result.level(), result.xp(), 0).status());
    }

    @Test void theFirstWideCostMustBeFullyFunded() {
        double cost = 2_147_483_656.0;
        assertEquals(UNCHANGED, NativePlayerLevelArithmetic.resolve(134_217_728, Math.nextDown(cost), 0).status());
        var exact = NativePlayerLevelArithmetic.resolve(134_217_728, cost, 0);
        assertEquals(134_217_729, exact.level());
        assertEquals(0, exact.xp());
        var above = NativePlayerLevelArithmetic.resolve(134_217_728, Math.nextUp(cost), 0);
        assertEquals(134_217_729, above.level());
        assertEquals(Math.ulp(cost), above.xp());
    }

    @Test void oneUlpThresholdsKeepTheExactNativeFraction() {
        assertEquals(UNCHANGED, NativePlayerLevelArithmetic.resolve(6, Math.nextDown(104.0), 0).status());
        var exact = NativePlayerLevelArithmetic.resolve(6, 104, 0);
        assertEquals(7, exact.level());
        assertEquals(0, exact.xp());
        var above = NativePlayerLevelArithmetic.resolve(6, Math.nextUp(104.0), 0);
        assertEquals(7, above.level());
        assertEquals(Math.ulp(104.0), above.xp());
    }

    @Test void roundedCumulativeCostCannotBuyAnUnaffordableLevel() {
        // This exact stored double is eight XP below the integer cost from
        // level two to 134217729. A double cumulative-cost search misclassifies it.
        double below = Double.valueOf("0x1.0000003ffffffp+57");
        var result = NativePlayerLevelArithmetic.resolve(2, below, 0);
        assertEquals(134_217_728, result.level());
        assertEquals(2_147_483_648.0, result.xp());
        var above = NativePlayerLevelArithmetic.resolve(2, Math.nextUp(below), 0);
        assertEquals(134_217_729, above.level());
        assertEquals(24.0, above.xp());
    }

    @Test void aMillionLevelBacklogIsBoundedAndKeepsHalfAnXp() {
        var result = assertTimeout(Duration.ofSeconds(2),
                () -> NativePlayerLevelArithmetic.resolve(1, 8_000_016_000_000.5, 0));
        assertEquals(1_000_001, result.level());
        assertEquals(1_000_000, result.gainedLevels());
        assertEquals(.5, result.xp());
    }

    @Test void finiteCapsRetainExactlyRepresentableExcess() {
        var result = NativePlayerLevelArithmetic.resolve(299, 4_809.25, 300);
        assertEquals(300, result.level());
        assertEquals(17.25, result.xp());
        var repeated = NativePlayerLevelArithmetic.resolve(result.level(), result.xp(), 300);
        assertEquals(CAPPED, repeated.status());
        assertEquals(result.level(), repeated.level());
        assertEquals(result.xp(), repeated.xp());
        assertEquals(0, repeated.gainedLevels());
    }

    @Test void loweredCapsDoNotDemoteOrErasePendingXp() {
        var result = NativePlayerLevelArithmetic.resolve(500, 123_456.75, 150);
        assertEquals(CAPPED, result.status());
        assertEquals(500, result.level());
        assertEquals(123_456.75, result.xp());
        assertEquals(0, result.gainedLevels());
    }

    @Test void unrepresentableFiniteCapRemainderPreservesTheWholeAdvance() {
        double xp = 0x1.0p60;
        var result = NativePlayerLevelArithmetic.resolve(1, xp, 300);
        assertEquals(UNREPRESENTABLE_REMAINDER, result.status());
        assertEquals(1, result.level());
        assertEquals(Double.doubleToRawLongBits(xp), Double.doubleToRawLongBits(result.xp()));
        assertEquals(0, result.gainedLevels());
    }

    @Test void maximumFiniteXpCannotBuyLevelsWithAnUnrepresentableDebit() {
        var result = assertTimeout(Duration.ofSeconds(2),
                () -> NativePlayerLevelArithmetic.resolve(1, Double.MAX_VALUE, 0));
        assertEquals(UNREPRESENTABLE_REMAINDER, result.status());
        assertEquals(1, result.level());
        assertEquals(Double.doubleToRawLongBits(Double.MAX_VALUE), Double.doubleToRawLongBits(result.xp()));
        assertEquals(0, result.gainedLevels());
    }

    @Test void theExistingNativeCeilingCanBeReachedOnlyWithAnExactDebit() {
        int maximum = NativePlayerLevelArithmetic.MAX_NATIVE_LEVEL;
        BigInteger cost = new BigInteger("36893488078699626520");
        double available = Math.nextUp(cost.doubleValue());
        BigDecimal residual = new BigDecimal(available).subtract(new BigDecimal(cost));
        var result = NativePlayerLevelArithmetic.resolve(1, available, 0);
        assertEquals(ADVANCED, result.status());
        assertEquals(maximum, result.level());
        assertEquals(maximum - 1, result.gainedLevels());
        assertEquals(0, new BigDecimal(result.xp()).compareTo(residual));
        var repeated = NativePlayerLevelArithmetic.resolve(maximum, result.xp(), 0);
        assertEquals(NATIVE_LIMIT, repeated.status());
        assertEquals(maximum, repeated.level());
        assertEquals(result.xp(), repeated.xp());
        assertEquals(0, repeated.gainedLevels());
    }

    @Test void anExistingLevelOutsideTheNativeEnvelopeIsNotRewritten() {
        var result = NativePlayerLevelArithmetic.resolve(Integer.MAX_VALUE, 1_000_000, 0);
        assertEquals(NATIVE_LIMIT, result.status());
        assertEquals(Integer.MAX_VALUE, result.level());
        assertEquals(1_000_000, result.xp());
        assertEquals(0, result.gainedLevels());
    }

    @Test void invalidNativeInputsCannotBecomeRewardsOrReplacementBalances() {
        for (double xp : new double[] {-1, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY,
                Double.longBitsToDouble(0x7ff8000000000001L)}) {
            var result = NativePlayerLevelArithmetic.resolve(6, xp, 0);
            assertEquals(UNSUPPORTED_INPUT, result.status());
            assertEquals(0, result.gainedLevels());
            assertEquals(Double.doubleToRawLongBits(xp), Double.doubleToRawLongBits(result.xp()));
        }
        for (double level : new double[] {-1, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY, Double.NaN}) {
            var result = NativePlayerLevelArithmetic.resolve(level, 104, 0);
            assertEquals(UNSUPPORTED_INPUT, result.status());
            assertEquals(104, result.xp());
            assertEquals(0, result.gainedLevels());
        }
        assertEquals(UNSUPPORTED_INPUT, NativePlayerLevelArithmetic.resolve(6, 104, -1).status());
    }

    @Test void zeroAndFractionalNativeLevelsKeepTheirOriginalIntegerCostSemantics() {
        var zero = NativePlayerLevelArithmetic.resolve(0, 8, 0);
        assertEquals(1, zero.level());
        assertEquals(0, zero.xp());
        var fraction = NativePlayerLevelArithmetic.resolve(6.75, 104.5, 0);
        assertEquals(7, fraction.level());
        assertEquals(1, fraction.gainedLevels());
        assertEquals(.5, fraction.xp());
        var waiting = NativePlayerLevelArithmetic.resolve(6.75, 103.5, 0);
        assertEquals(UNCHANGED, waiting.status());
        assertFalse(waiting.advances(), "Only ADVANCED is permitted to replace the native raw level");
    }

    @Test void unchangedNegativeZeroXpKeepsItsOriginalBits() {
        var result = NativePlayerLevelArithmetic.resolve(6, -0.0, 0);
        assertEquals(UNCHANGED, result.status());
        assertEquals(Double.doubleToRawLongBits(-0.0), Double.doubleToRawLongBits(result.xp()));
    }

    @Test void wideSkillRewardsNeverWrapNegativeOrSilentlySaturate() {
        assertEquals(2_147_483_646.0, NativePlayerLevelArithmetic.skillPointsForLevels(715_827_882));
        assertEquals(2_147_483_649.0, NativePlayerLevelArithmetic.skillPointsForLevels(715_827_883));
        assertEquals(4_294_967_298.0, NativePlayerLevelArithmetic.skillPointsForLevels(1_431_655_766));
        assertEquals(6_442_450_938.0, NativePlayerLevelArithmetic.skillPointsForLevels(2_147_483_646));
        assertEquals(3, NativePlayerLevelArithmetic.skillPointsForLevels(1));
        assertEquals(0, NativePlayerLevelArithmetic.skillPointsForLevels(Integer.MIN_VALUE));
    }

    @Test void administratorIncreaseUsesTheOriginalPreviousLevelFloor() {
        assertEquals(2_147_483_649.0, NativePlayerLevelArithmetic.skillPointsForIncrease(715_827_893, 10));
        assertEquals(6_442_450_941.0, NativePlayerLevelArithmetic.skillPointsForIncrease(Integer.MAX_VALUE, 0));
        assertEquals(0, NativePlayerLevelArithmetic.skillPointsForIncrease(5, 10));
        assertEquals(0, NativePlayerLevelArithmetic.skillPointsForIncrease(Integer.MIN_VALUE, 0));
        assertEquals(3, NativePlayerLevelArithmetic.skillPointsForIncrease(11, 10));
    }

    @Test void nativeBalancePreflightRejectsInvalidAndNewlyNonfiniteSums() {
        assertTrue(NativePlayerLevelArithmetic.finiteAddition(-7, 3), "An existing finite balance is not silently reset");
        assertTrue(NativePlayerLevelArithmetic.finiteAddition(12.5, 2_147_483_649.0));
        assertFalse(NativePlayerLevelArithmetic.finiteAddition(Double.MAX_VALUE, Double.MAX_VALUE));
        assertFalse(NativePlayerLevelArithmetic.finiteAddition(Double.POSITIVE_INFINITY, 3));
        assertFalse(NativePlayerLevelArithmetic.finiteAddition(Double.NaN, 3));
        assertFalse(NativePlayerLevelArithmetic.finiteAddition(3, Double.POSITIVE_INFINITY));
    }
}
