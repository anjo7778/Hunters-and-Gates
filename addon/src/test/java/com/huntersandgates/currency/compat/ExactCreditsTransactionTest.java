package com.huntersandgates.currency.compat;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class ExactCreditsTransactionTest {
    private static final class Account implements ExactCreditsTransaction.Account {
        long balance = 100;
        long representableMaximum = ExactCreditsTransaction.MAX_BALANCE;
        int writes;
        boolean shortChange;
        boolean throwsAfterChange;
        @Override public long balance() { return balance; }
        @Override public boolean represents(long value) { return value >= 0 && value <= representableMaximum; }
        @Override public boolean change(long amount, boolean credit, boolean simulate) {
            if (simulate) return true;
            writes++;
            long actual = shortChange ? amount / 2 : amount;
            balance += credit ? actual : -actual;
            if (throwsAfterChange) throw new IllegalArgumentException("native failure after mutation");
            return !shortChange;
        }
        @Override public Object checkpoint() { return balance; }
        @Override public void restore(Object checkpoint) { balance = (Long) checkpoint; }
    }

    @Test void fixedPriceRequiresWholeBalanceAndPreservesFailedPurchase() {
        var a = new Account();
        assertFalse(ExactCreditsTransaction.apply(a, 101, false));
        assertEquals(100, a.balance); assertEquals(0, a.writes);
        assertTrue(ExactCreditsTransaction.apply(a, 37, false));
        assertEquals(63, a.balance);
    }

    @Test void partialDebitAndPartialDepositRestoreOriginalBalance() {
        for (boolean credit : new boolean[]{true, false}) {
            var a = new Account(); a.shortChange = true;
            assertFalse(ExactCreditsTransaction.apply(a, 40, credit));
            assertEquals(100, a.balance); assertEquals(1, a.writes);
        }
    }

    @Test void exceptionAfterMutationRestoresOriginalBalance() {
        var a = new Account(); a.throwsAfterChange = true;
        assertFalse(ExactCreditsTransaction.apply(a, 40, false));
        assertEquals(100, a.balance);
    }

    @Test void capOverflowAndUnrepresentableFinalValueNeverWrite() {
        var a = new Account(); a.balance = ExactCreditsTransaction.MAX_BALANCE;
        assertFalse(ExactCreditsTransaction.apply(a, 1, true));
        assertFalse(ExactCreditsTransaction.apply(a, Long.MAX_VALUE, true));
        a.balance = 100; a.representableMaximum = 110;
        assertFalse(ExactCreditsTransaction.canApply(a, 11, true));
        assertFalse(ExactCreditsTransaction.apply(a, 11, true));
        assertEquals(100, a.balance); assertEquals(0, a.writes);
    }

    @Test void preflightIsReadOnlyAndZeroNeedsAValidAccount() {
        var a = new Account();
        assertTrue(ExactCreditsTransaction.canApply(a, 20, true));
        assertTrue(ExactCreditsTransaction.canApply(a, 20, false));
        assertEquals(0, a.writes); assertEquals(100, a.balance);
        assertTrue(ExactCreditsTransaction.apply(a, 0, true));
        assertEquals(0, a.writes);
        assertFalse(ExactCreditsTransaction.apply(null, 0, true));
        assertFalse(ExactCreditsTransaction.apply(a, -1, true));
        a.balance = -1;
        assertFalse(ExactCreditsTransaction.apply(a, 0, false));
    }
}
