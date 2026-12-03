package com.huntersandgates.transport.service;

import static org.junit.jupiter.api.Assertions.*;
import com.huntersandgates.transport.service.TransportState.Actor;
import com.huntersandgates.transport.service.TransportState.ActorKind;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class TransportPaymentSettlementTest {
    private static Actor payer() { return new Actor(ActorKind.PLAYER, UUID.randomUUID()); }

    @Test void recipientRejectionRetainsEveryDebitedUnitUntilOneExactRefundClaim() {
        var state = new TransportState(); var payer = payer(); var balance = new AtomicLong(100);
        assertFalse(TransportPaymentSettlement.settle(state, payer, 37,
                () -> { balance.addAndGet(-37); return true; }, () -> false, () -> {}));
        assertEquals(63, balance.get()); assertEquals(37, state.refund(payer));
        assertEquals(100, balance.get() + state.refund(payer));
        assertFalse(state.claimRefund(payer, 36)); assertEquals(37, state.refund(payer));
        assertTrue(state.canClaimRefund(payer, 37)); balance.addAndGet(37);
        assertTrue(state.claimRefund(payer, 37)); assertFalse(state.canClaimRefund(payer, 37));
        assertFalse(state.claimRefund(payer, 37)); assertEquals(100, balance.get());
    }

    @Test void successfulTransferHasNoRefundAndDoesNotMintMoney() {
        var state = new TransportState(); var payer = payer(); var debit = new AtomicLong(100); var credit = new AtomicLong(50);
        assertTrue(TransportPaymentSettlement.settle(state, payer, 37,
                () -> { debit.addAndGet(-37); return true; }, () -> { credit.addAndGet(37); return true; }, () -> fail("No refund on success")));
        assertEquals(63, debit.get()); assertEquals(87, credit.get()); assertEquals(0, state.refund(payer));
        assertEquals(150, debit.get() + credit.get());
    }

    @Test void rejectedDebitNeverCreatesUnfundedRefundOrCallsRecipient() {
        var state = new TransportState(); var payer = payer(); var calls = new AtomicInteger();
        assertFalse(TransportPaymentSettlement.settle(state, payer, 37, () -> false,
                () -> { calls.incrementAndGet(); return true; }, () -> fail("Nothing to refund")));
        assertEquals(0, calls.get()); assertEquals(0, state.refund(payer)); assertEquals(0, state.changes());
    }

    @Test void unavailableRefundDestinationLeavesFundedClaimWhenRetryThrows() {
        var state = new TransportState(); var payer = payer(); var balance = new AtomicLong(100);
        assertFalse(TransportPaymentSettlement.settle(state, payer, 37,
                () -> { balance.addAndGet(-37); return true; }, () -> false,
                () -> { throw new IllegalStateException("fixture destination unavailable"); }));
        assertEquals(100, balance.get() + state.refund(payer)); assertEquals(37, state.refund(payer));
    }

    @Test void refundCapacityAndRevisionBudgetAreCheckedBeforeDebiting() {
        var state = new TransportState(); var payer = payer(); var calls = new AtomicInteger();
        state.changes = Long.MAX_VALUE - 1;
        assertFalse(TransportPaymentSettlement.settle(state, payer, 7,
                () -> { calls.incrementAndGet(); return true; }, () -> false, () -> {}));
        assertEquals(0, calls.get());
        state.changes = 0; state.refunds.put(payer, TransportState.MAX_MONEY - 3);
        assertFalse(TransportPaymentSettlement.settle(state, payer, 7,
                () -> { calls.incrementAndGet(); return true; }, () -> false, () -> {}));
        assertEquals(0, calls.get()); assertEquals(TransportState.MAX_MONEY - 3, state.refund(payer));
    }

    @Test void lastTwoRevisionsCanRetainAndClaimWithoutCreditingTwice() {
        var state = new TransportState(); var payer = payer(); var balance = new AtomicLong(100);
        state.changes = Long.MAX_VALUE - 2;
        assertFalse(TransportPaymentSettlement.settle(state, payer, 7,
                () -> { balance.addAndGet(-7); return true; }, () -> false,
                () -> { long due = state.refund(payer); assertTrue(state.canClaimRefund(payer, due));
                    balance.addAndGet(due); assertTrue(state.claimRefund(payer, due)); }));
        assertEquals(100, balance.get()); assertEquals(0, state.refund(payer)); assertEquals(Long.MAX_VALUE, state.changes());
        assertFalse(state.canClaimRefund(payer, 7));
    }

    @Test void exhaustedRevisionCannotBookOrCancelMoneyBeforePersistence() {
        var state = new TransportState(); var payer = payer();
        var route = new TransportState.Route("test/paid", "from", "to", TransportState.Mode.BUS, 0, 50, 7, 4, 1,
                TransportState.ServiceStatus.READY, "fixture", java.util.List.of());
        state.register(route); var id = UUID.randomUUID();
        state.book(id, payer, TransportState.Purpose.PERSONAL, java.util.List.of(route), 0, "");
        state.changes = Long.MAX_VALUE;
        assertFalse(state.canBook(payer(), java.util.List.of(route), 0));
        assertFalse(state.cancel(payer, id, 0)); assertEquals(0, state.refund(payer));
        assertEquals(7, state.trip(id).refundable());
    }
}
