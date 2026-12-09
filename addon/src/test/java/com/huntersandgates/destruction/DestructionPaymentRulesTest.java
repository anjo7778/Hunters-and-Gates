package com.huntersandgates.destruction;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class DestructionPaymentRulesTest {
    @Test void unfundedWorkCannotWriteAnyBlocks() {
        var writes = new AtomicInteger(); var refunds = new AtomicInteger();
        var receipt = DestructionPaymentRules.execute(1,() -> false,
                () -> { refunds.incrementAndGet(); return true; },() -> { writes.incrementAndGet(); return true; });
        assertFalse(receipt.restored()); assertEquals(0,receipt.charged());
        assertEquals(0,writes.get()); assertEquals(0,refunds.get());
    }
    @Test void successfulWriteRetainsExactlyTheReservedFee() {
        var balance = new AtomicLong(10); var refunds = new AtomicInteger();
        var receipt = DestructionPaymentRules.execute(3,() -> { balance.addAndGet(-3); return true; },
                () -> { refunds.incrementAndGet(); balance.addAndGet(3); return true; },() -> true);
        assertTrue(receipt.restored()); assertEquals(3,receipt.charged()); assertFalse(receipt.refundPending());
        assertEquals(7,balance.get()); assertEquals(0,refunds.get());
    }
    @Test void deniedWriteReturnsTheReservation() {
        var balance = new AtomicLong(10);
        var receipt = DestructionPaymentRules.execute(3,() -> { balance.addAndGet(-3); return true; },
                () -> { balance.addAndGet(3); return true; },() -> false);
        assertFalse(receipt.restored()); assertEquals(0,receipt.charged()); assertFalse(receipt.refundPending());
        assertEquals(10,balance.get());
    }
    @Test void writeExceptionAlsoReturnsTheReservation() {
        var balance = new AtomicLong(10);
        var receipt = DestructionPaymentRules.execute(3,() -> { balance.addAndGet(-3); return true; },
                () -> { balance.addAndGet(3); return true; },() -> { throw new IllegalStateException("Denied world write"); });
        assertFalse(receipt.restored()); assertEquals(0,receipt.charged()); assertEquals("write_failed",receipt.reason());
        assertEquals(10,balance.get());
    }
    @Test void failedRefundRetainsAnExplicitOutstandingDebtForTheSavedJournal() {
        var receipt = DestructionPaymentRules.execute(3,() -> true,() -> false,() -> false);
        assertFalse(receipt.restored()); assertEquals(3,receipt.charged()); assertTrue(receipt.refundPending());
        assertEquals("refund_pending",receipt.reason());
    }
    @Test void refundExceptionCannotBeReportedAsZeroCost() {
        var receipt = DestructionPaymentRules.execute(3,() -> true,
                () -> { throw new IllegalStateException("Wallet unavailable"); },() -> false);
        assertFalse(receipt.restored()); assertEquals(3,receipt.charged()); assertTrue(receipt.refundPending());
    }
    @Test void unsafeRollbackRetainsDebitWithoutInvokingTheNativeRefund() {
        var balance = new AtomicLong(10); var refunds = new AtomicInteger();
        var originalStillPresent = new AtomicBoolean(false);
        var receipt = DestructionPaymentRules.execute(3,() -> { balance.addAndGet(-3); return true; },
                () -> {
                    if (originalStillPresent.get()) return false;
                    refunds.incrementAndGet(); balance.addAndGet(3); return true;
                },() -> {
                    originalStillPresent.set(true);
                    throw new IllegalStateException("World callback failed after restoration; rollback unavailable");
                });
        assertFalse(receipt.restored()); assertEquals(3,receipt.charged()); assertTrue(receipt.refundPending());
        assertEquals(7,balance.get()); assertEquals(0,refunds.get()); assertTrue(originalStillPresent.get());
    }
    @Test void invalidPaymentCannotExecuteCallbacks() {
        assertThrows(IllegalArgumentException.class,() -> DestructionPaymentRules.execute(0,
                () -> fail("Must not debit"),() -> fail("Must not refund"),() -> fail("Must not write")));
    }
}
