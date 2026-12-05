package com.huntersandgates.society;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class DivineWardBudgetTest {
    @Test void severalRecipientsShareOneFiniteEightHpBudget() {
        var budget = new DivineWardBudget(8);
        var first = budget.debit(3, 0); var second = first.next().debit(4, 0); var third = second.next().debit(9, 0);
        assertEquals(0, first.after()); assertEquals(0, second.after()); assertEquals(8, third.after());
        assertEquals(8, first.blocked() + second.blocked() + third.blocked()); assertEquals(0, third.next().remaining());
        assertEquals(9, third.next().debit(9, 0).after());
    }
    @Test void originalAbsorptionKeepsItsWholeShareAndFullyAbsorbedHitsSpendNothing() {
        var budget = new DivineWardBudget(8); var full = budget.debit(3, 5);
        assertSame(budget, full.next()); assertEquals(3, full.after()); assertEquals(0, full.blocked());
        var partial = budget.debit(10, 6);
        assertEquals(6, partial.after()); assertEquals(4, partial.blocked()); assertEquals(4, partial.next().remaining());
        assertEquals(Math.min(10, 6), Math.min(partial.after(), 6));
        assertSame(budget, budget.debit(0, 0).next());
    }
    @Test void nativeFloatRoundoffNeverBorrowsUnownedShieldOrAbsorption() {
        for (float hit : new float[] {0.00001f, 0.1f, 1, 7, 8, 9, 100, 10_000_000, Float.MAX_VALUE})
            for (float absorption : new float[] {0, 0.1f, 5, 10_000_000})
                for (double available : new double[] {0, 0.000001, 0.1, 3.3, 8}) {
                    var debit = new DivineWardBudget(available).debit(hit, absorption);
                    assertEquals((double) hit, (double) debit.after() + debit.blocked());
                    assertTrue(debit.blocked() >= 0 && debit.blocked() <= available);
                    assertEquals(Math.min(hit, absorption), Math.min(debit.after(), absorption));
                    assertEquals(available, debit.next().remaining() + debit.blocked(), 1e-12);
                }
    }
    @Test void malformedCapacityAndDamageCannotBecomeInfiniteDefense() {
        for (double amount : new double[] {-1, 8.01, Double.NaN, Double.POSITIVE_INFINITY})
            assertThrows(IllegalArgumentException.class, () -> new DivineWardBudget(amount));
        var budget = new DivineWardBudget(8);
        for (float amount : new float[] {-1, Float.NaN, Float.POSITIVE_INFINITY}) {
            assertThrows(IllegalArgumentException.class, () -> budget.debit(amount, 0));
            assertThrows(IllegalArgumentException.class, () -> budget.debit(10, amount));
        }
    }
}
