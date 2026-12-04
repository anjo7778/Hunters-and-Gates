package com.huntersandgates.society;

import java.math.BigInteger;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class EvolutionProgressTest {
    @Test void nativeCostAndEarnedRemainderContinueAcrossFormerLevelCap() {
        assertEquals(BigInteger.valueOf(137), EvolutionProgress.nextLevelCost(BigInteger.ONE));
        assertEquals(BigInteger.valueOf(23_600), EvolutionProgress.nextLevelCost(BigInteger.valueOf(100)));
        var start = EvolutionProgress.fromNative(100, 0);
        var partial = start.award(23_599, 1_000);
        assertEquals(BigInteger.valueOf(100), partial.level());
        var next = partial.award(2, 1_000);
        assertEquals(BigInteger.valueOf(101), next.level());
        assertEquals(BigInteger.ONE, next.xp());
        assertEquals(100, next.nativeLevelCarrier());
        assertEquals(0, next.nativeXpCarrier());
        assertEquals(BigInteger.valueOf(24_037), EvolutionProgress.nextLevelCost(next.level()));
    }

    @Test void exactNativeXpAtMigrationIsNotRerankedOrReset() {
        var migrated = EvolutionProgress.fromNative(17, 42);
        assertEquals(BigInteger.valueOf(17), migrated.level());
        assertEquals(42, migrated.nativeXpCarrier());
        assertEquals(migrated, migrated.award(0, 1_000));
        assertThrows(IllegalArgumentException.class, () -> EvolutionProgress.fromNative(1, 137));
        assertThrows(IllegalArgumentException.class, () -> EvolutionProgress.fromNative(101, 0));
    }

    @Test void splittingAwardsCannotMintRoundingXpOrLoseFractionalTalent() {
        var initial = EvolutionProgress.fromNative(1, 0);
        var combined = initial.award(100, 854);
        var split = initial;
        for (int i = 0; i < 100; i++) split = split.award(1, 854);
        assertEquals(combined, split);
        assertEquals(BigInteger.valueOf(85), split.xp());
        assertEquals(400, split.fractionalXp());
    }

    @Test void singleVeryLargeNativeAwardIsBoundedAndContinuesPastMillion() {
        var result = EvolutionProgress.fromNative(100, 0).award(Long.MAX_VALUE, 1_250);
        assertTrue(result.level().compareTo(BigInteger.valueOf(1_000_000)) > 0);
        assertTrue(result.xp().signum() >= 0);
        assertTrue(result.xp().compareTo(EvolutionProgress.nextLevelCost(result.level())) < 0);
        BigInteger expectedTotal = EvolutionProgress.cumulativeCost(BigInteger.valueOf(100))
                .add(BigInteger.valueOf(Long.MAX_VALUE).multiply(BigInteger.valueOf(1_250))
                        .divide(BigInteger.valueOf(1_000)));
        assertEquals(expectedTotal, EvolutionProgress.cumulativeCost(result.level()).add(result.xp()));
    }

    @Test void ArbitraryPrecisionLevelKeepsAcceptingEarnedProgress() {
        BigInteger enormous = BigInteger.TEN.pow(100);
        var initial = new EvolutionProgress(enormous, BigInteger.ZERO, 0);
        var next = initial.award(Long.MAX_VALUE, 1_000);
        assertEquals(enormous, next.level());
        assertEquals(BigInteger.valueOf(Long.MAX_VALUE), next.xp());
        assertTrue(EvolutionProgress.nextLevelCost(enormous.add(BigInteger.ONE))
                .compareTo(EvolutionProgress.nextLevelCost(enormous)) > 0);
    }

    @Test void cumulativeCostHasNoTerminalBandAndTalentHasNoCap() {
        BigInteger level = BigInteger.valueOf(10_000_000);
        assertEquals(EvolutionProgress.nextLevelCost(level),
                EvolutionProgress.cumulativeCost(level.add(BigInteger.ONE))
                        .subtract(EvolutionProgress.cumulativeCost(level)));
        var ordinary = EvolutionProgress.fromNative(100, 0).award(100_000_000, 854);
        var talented = EvolutionProgress.fromNative(100, 0).award(100_000_000, 1_250);
        assertTrue(ordinary.level().compareTo(BigInteger.valueOf(100)) > 0);
        assertTrue(talented.level().compareTo(ordinary.level()) > 0);
    }

    @Test void invalidNumbersCannotEnterTheProgressionOwner() {
        assertThrows(IllegalArgumentException.class, () -> new EvolutionProgress(BigInteger.ZERO, BigInteger.ZERO, 0));
        assertThrows(IllegalArgumentException.class, () -> EvolutionProgress.fromNative(1, -1));
        assertThrows(IllegalArgumentException.class, () -> EvolutionProgress.fromNative(1, 0).award(-1, 1_000));
        assertThrows(IllegalArgumentException.class, () -> EvolutionProgress.fromNative(1, 0).award(1, 0));
        assertThrows(IllegalArgumentException.class, () -> new EvolutionProgress(BigInteger.ONE, BigInteger.ZERO, 1_000));
    }
}
