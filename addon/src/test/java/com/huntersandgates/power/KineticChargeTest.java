package com.huntersandgates.power;

import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class KineticChargeTest {
    private static final double EPSILON = 1.0e-9;

    @Test
    void unblockedDamageNeverGeneratesCharge() {
        KineticCharge charge = KineticCharge.standard(100);
        assertEquals(0.0, charge.absorb(100.0, false, 100));
        assertEquals(0.0, charge.amount(100));
        assertEquals(5.0, charge.absorb(10.0, true, 100));
        assertEquals(5.0, charge.amount(100));
    }

    @Test
    void largeBlockedHitsCannotOverflowOrExceedCapacity() {
        KineticCharge charge = KineticCharge.standard(100);
        assertEquals(40.0, charge.absorb(Double.MAX_VALUE, true, 100));
        assertEquals(0.0, charge.absorb(Double.MAX_VALUE, true, 100));
        assertEquals(charge.capacity(), charge.amount(100));
        assertTrue(Double.isFinite(charge.amount(100)));
    }

    @Test
    void decayUsesElapsedServerTicksOnceAndCannotBeRewound() {
        KineticCharge charge = KineticCharge.standard(100);
        charge.absorb(20.0, true, 100);
        assertEquals(9.0, charge.amount(120), EPSILON);
        assertEquals(9.0, charge.amount(120), EPSILON);
        assertEquals(9.0, charge.amount(110), EPSILON);
        assertEquals(8.95, charge.amount(121), EPSILON);
        assertEquals(8.95, charge.amount(120), EPSILON);
    }

    @Test
    void absorbingAfterIdleDecaysTheOldBalanceBeforeAddingNewCharge() {
        KineticCharge charge = KineticCharge.standard(100);
        charge.absorb(80.0, true, 100);
        assertEquals(5.0, charge.absorb(10.0, true, 300), EPSILON);
        assertEquals(35.0, charge.amount(300), EPSILON);
    }

    @Test
    void failedSpendingDoesNotConsumeAndSuccessfulSpendingCannotBeRepeated() {
        KineticCharge charge = KineticCharge.standard(100);
        charge.absorb(20.0, true, 100);
        assertFalse(charge.spend(11.0, 100));
        assertEquals(10.0, charge.amount(100));
        assertTrue(charge.spend(10.0, 100));
        assertFalse(charge.spend(10.0, 100));
        assertEquals(0.0, charge.amount(100));
    }

    @Test
    void dischargeConsumesExactlyTheRemainingBalance() {
        KineticCharge charge = KineticCharge.standard(100);
        charge.absorb(40.0, true, 100);
        assertEquals(15.0, charge.discharge(200), EPSILON);
        assertEquals(0.0, charge.discharge(200));
        assertEquals(0.0, charge.amount(500));
    }

    @Test
    void concurrentSpendsCannotConsumeTheSameBalanceTwice() throws Exception {
        KineticCharge charge = KineticCharge.standard(100);
        charge.absorb(80.0, true, 100);
        CountDownLatch start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> {
                assertTrue(start.await(5, TimeUnit.SECONDS));
                return charge.spend(40.0, 100);
            });
            var second = executor.submit(() -> {
                assertTrue(start.await(5, TimeUnit.SECONDS));
                return charge.spend(40.0, 100);
            });
            start.countDown();
            assertNotEquals(first.get(5, TimeUnit.SECONDS), second.get(5, TimeUnit.SECONDS));
            assertEquals(0.0, charge.amount(100));
        }
    }

    @Test
    void extremeFutureTickEmptiesChargeWithoutProducingInvalidNumbers() {
        KineticCharge charge = KineticCharge.standard(0);
        charge.absorb(80.0, true, 0);
        assertEquals(0.0, charge.amount(Long.MAX_VALUE));
        assertEquals(0.0, charge.amount(1));
        assertTrue(Double.isFinite(charge.amount(Long.MAX_VALUE)));
    }

    @Test
    void nonfiniteOrNegativeInputsAreRejectedBeforeTheyCanChangeCharge() {
        KineticCharge charge = KineticCharge.standard(100);
        charge.absorb(20.0, true, 100);
        for (double invalid : new double[] {-1.0, Double.NaN, Double.POSITIVE_INFINITY,
                Double.NEGATIVE_INFINITY}) {
            assertThrows(IllegalArgumentException.class, () -> charge.absorb(invalid, true, 200));
            assertThrows(IllegalArgumentException.class, () -> charge.spend(invalid, 200));
        }
        assertThrows(IllegalArgumentException.class, () -> charge.spend(0.0, 200));
        assertThrows(IllegalArgumentException.class, () -> charge.amount(-1));
        assertThrows(IllegalArgumentException.class, () -> charge.absorb(10.0, true, -1));
        assertThrows(IllegalArgumentException.class, () -> charge.discharge(-1));
        assertEquals(10.0, charge.amount(100));
    }

    @Test
    void invalidConfigurationCannotCreateAnUnboundedChargeStore() {
        for (double invalid : new double[] {-1.0, Double.NaN, Double.POSITIVE_INFINITY}) {
            assertThrows(IllegalArgumentException.class, () -> new KineticCharge(invalid, 0.5, 0.05, 0));
            assertThrows(IllegalArgumentException.class, () -> new KineticCharge(40, invalid, 0.05, 0));
            assertThrows(IllegalArgumentException.class, () -> new KineticCharge(40, 0.5, invalid, 0));
        }
        assertThrows(IllegalArgumentException.class, () -> new KineticCharge(0, 0.5, 0.05, 0));
        assertThrows(IllegalArgumentException.class, () -> new KineticCharge(40, 1.01, 0.05, 0));
        assertThrows(IllegalArgumentException.class, () -> KineticCharge.standard(-1));
    }
}
