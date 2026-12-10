package com.huntersandgates.integration;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class DiagnosticRequestBudgetTest {
    @Test void burstAndRefillBoundObservationsWithoutAdvancingDeniedSequence() {
        var budget = new DiagnosticRequestBudget(0);
        for (long request = 1; request <= 4; request++) assertTrue(budget.take(request, false, 0));
        assertFalse(budget.take(5, false, 499_999_999));
        assertTrue(budget.take(5, false, 500_000_000));
        assertFalse(budget.take(6, false, 500_000_000));
        for (long request = 6; request <= 9; request++) assertTrue(budget.take(request, false, 10_000_000_000L));
        assertFalse(budget.take(10, false, 10_000_000_000L));
    }
    @Test void replayInvalidIdentityAndClockRegressionCannotMintTokens() {
        var budget = new DiagnosticRequestBudget(1_000_000_000);
        assertFalse(budget.take(0, false, Long.MAX_VALUE));
        assertFalse(budget.take(-1, false, Long.MAX_VALUE));
        assertFalse(budget.take(7, true, Long.MAX_VALUE));
        assertTrue(budget.take(8, false, 1_000_000_000));
        assertFalse(budget.take(8, false, Long.MAX_VALUE));
        assertFalse(budget.take(7, false, Long.MAX_VALUE));
        assertTrue(budget.take(9, false, 0));
        assertTrue(budget.take(10, false, -1));
        assertTrue(budget.take(11, false, 1_000_000_000));
        assertFalse(budget.take(12, false, 1_499_999_999));
        assertTrue(budget.take(12, false, 1_500_000_000));
    }
    @Test void CommandOpenSharesBudgetWithoutConsumingClientIdentity() {
        var budget = new DiagnosticRequestBudget(0);
        assertTrue(budget.take(0, true, 0));
        assertTrue(budget.take(0, true, 0));
        assertTrue(budget.take(Long.MAX_VALUE, false, 0));
        assertTrue(budget.take(0, true, 0));
        assertFalse(budget.take(0, true, 0));
        assertFalse(budget.take(Long.MAX_VALUE, false, 500_000_000));
        assertTrue(budget.take(0, true, 500_000_000));
    }
}
