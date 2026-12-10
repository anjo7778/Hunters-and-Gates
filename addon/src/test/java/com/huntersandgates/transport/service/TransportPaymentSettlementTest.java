package com.huntersandgates.transport.service;

import static org.junit.jupiter.api.Assertions.*;
import com.huntersandgates.transport.service.TransportState.Actor;
import com.huntersandgates.transport.service.TransportState.ActorKind;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TransportPaymentSettlementTest {
    private static Actor payer() { return new Actor(ActorKind.PLAYER, UUID.randomUUID()); }

    @Test void successfulWholePriceTransferConservesFundsForEveryActorKind() {
        for (var kind : ActorKind.values()) {
            var state=new TransportState();var payer=new Actor(kind,UUID.randomUUID());
            var debit=new AtomicLong(100);var credit=new AtomicLong(50);
            assertTrue(TransportPaymentSettlement.settle(state,payer,37,
                    ()->{debit.addAndGet(-37);return true;},
                    ()->{credit.addAndGet(37);return true;},
                    ()->fail("Successful payment creates no refund mutation")));
            assertEquals(63,debit.get());assertEquals(87,credit.get());
            assertEquals(150,debit.get()+credit.get());assertEquals(0,state.refund(payer));
            assertEquals(0,state.changes());
        }
    }

    @Test void recipientRefusalRetainsFundedRefundAndMarksItsOriginalOwnerBeforeRetry() {
        var state=new TransportState();var payer=payer();var balance=new AtomicLong(100);
        var dirty=new AtomicInteger();
        assertFalse(TransportPaymentSettlement.settle(state,payer,37,
                ()->{balance.addAndGet(-37);return true;},()->false,
                ()->{assertEquals(37,state.refund(payer));dirty.incrementAndGet();}));
        assertEquals(63,balance.get());assertEquals(37,state.refund(payer));
        assertEquals(100,balance.get()+state.refund(payer));assertEquals(1,dirty.get());
        // A recipient rejection does not perform a second wallet operation.
        assertEquals(1,state.changes());
    }

    @Test void failedDebitCannotCreateUnfundedClaimOrContactRecipient() {
        var state=new TransportState();var payer=payer();
        assertFalse(TransportPaymentSettlement.settle(state,payer,37,()->false,
                ()->{fail("No recipient call after refused debit");return false;},
                ()->fail("Nothing to persist")));
        assertEquals(0,state.refund(payer));assertEquals(0,state.changes());
    }

    @Test void refundBoundsAndRevisionHeadroomAreRequiredBeforeDebit() {
        var state=new TransportState();var payer=payer();var calls=new AtomicInteger();
        java.util.function.BooleanSupplier debit=()->{calls.incrementAndGet();return true;};
        for(long amount:new long[]{-1,0,TransportState.MAX_MONEY+1})
            assertFalse(TransportPaymentSettlement.settle(state,payer,amount,debit,()->false,()->{}));
        state.changes=Long.MAX_VALUE-1;
        assertFalse(TransportPaymentSettlement.settle(state,payer,7,debit,()->false,()->{}));
        state.changes=0;state.refunds.put(payer,TransportState.MAX_MONEY-3);
        assertFalse(TransportPaymentSettlement.settle(state,payer,7,debit,()->false,()->{}));
        assertEquals(0,calls.get());assertEquals(TransportState.MAX_MONEY-3,state.refund(payer));
    }

    @Test void fullRefundAccountInventoryRejectsNewPayerBeforeDebit() {
        var state=new TransportState();
        for(int i=0;i<TransportState.MAX_TRIPS;i++)
            state.refunds.put(new Actor(ActorKind.CIVILIAN,new UUID(0,i)),1L);
        assertFalse(TransportPaymentSettlement.settle(state,payer(),7,
                ()->{fail("No unfundable refund liability");return false;},()->false,()->{}));
        assertEquals(TransportState.MAX_TRIPS,state.refunds.size());assertEquals(0,state.changes());
    }

    @Test void existingRefundIsPreservedWhenASecondKnownRefusalAddsFundedValue() {
        var state=new TransportState();var payer=payer();state.refunds.put(payer,11L);
        assertFalse(TransportPaymentSettlement.settle(state,payer,37,()->true,()->false,()->{}));
        assertEquals(48,state.refund(payer));assertFalse(state.claimRefund(payer,37));
        assertTrue(state.claimRefund(payer,48));assertFalse(state.claimRefund(payer,48));
    }

    @Test void pendingRefundSurvivesOriginalNativeCodecAndDiskReopen(@TempDir Path directory) throws Exception {
        var state=new TransportState();var payer=payer();var balance=new AtomicLong(100);
        assertFalse(TransportPaymentSettlement.settle(state,payer,37,
                ()->{balance.addAndGet(-37);return true;},()->false,()->{}));
        var path=directory.resolve("transport-refund.dat");
        NbtIo.writeCompressed(TransportCodec.encode(state),path);
        var reopened=TransportCodec.decode(NbtIo.readCompressed(path,NbtAccounter.create(1_048_576)));
        assertEquals(37,reopened.refund(payer));assertEquals(100,balance.get()+reopened.refund(payer));
        assertFalse(reopened.claimRefund(new Actor(ActorKind.GUILD,payer.id()),37));
        assertFalse(reopened.claimRefund(payer,36));assertTrue(reopened.canClaimRefund(payer,37));
        balance.addAndGet(37);assertTrue(reopened.claimRefund(payer,37));
        NbtIo.writeCompressed(TransportCodec.encode(reopened),path);
        var claimed=TransportCodec.decode(NbtIo.readCompressed(path,NbtAccounter.create(1_048_576)));
        assertEquals(100,balance.get());assertEquals(0,claimed.refund(payer));
        assertFalse(claimed.canClaimRefund(payer,37));assertFalse(claimed.claimRefund(payer,37));
    }

    @Test void lastTwoRevisionsCanRetainThenClaimOneExactRefund() {
        var state=new TransportState();var payer=payer();state.changes=Long.MAX_VALUE-2;
        assertFalse(TransportPaymentSettlement.settle(state,payer,7,()->true,()->false,()->{}));
        assertEquals(Long.MAX_VALUE-1,state.changes());assertTrue(state.canClaimRefund(payer,7));
        assertTrue(state.claimRefund(payer,7));assertEquals(Long.MAX_VALUE,state.changes());
        assertFalse(state.claimRefund(payer,7));
    }

    @Test void recipientExceptionAfterMutationIsNeverTreatedAsAnUnchangedRefusal() {
        var state=new TransportState();var payer=payer();var debit=new AtomicLong(100);var credit=new AtomicLong(50);
        var failure=new IllegalStateException("fixture rollback could not restore native bank");
        var thrown=assertThrows(IllegalStateException.class,()->TransportPaymentSettlement.settle(state,payer,37,
                ()->{debit.addAndGet(-37);return true;},
                ()->{credit.addAndGet(37);throw failure;},
                ()->fail("An indeterminate outcome cannot authorize compensation")));
        assertSame(failure,thrown.getCause());assertTrue(thrown.getMessage().contains("Indeterminate transport recipient credit"));
        assertEquals(150,debit.get()+credit.get());assertEquals(0,state.refund(payer));assertEquals(0,state.changes());
    }

    @Test void debitExceptionNeverTriggersRecipientOrAutomaticCompensation() {
        var state=new TransportState();var payer=payer();var failure=new IllegalStateException("unknown debit outcome");
        var thrown=assertThrows(IllegalStateException.class,()->TransportPaymentSettlement.settle(state,payer,37,
                ()->{throw failure;},
                ()->{fail("Unknown debit cannot authorize recipient credit");return false;},
                ()->fail("Unknown debit cannot authorize refund")));
        assertSame(failure,thrown.getCause());assertTrue(thrown.getMessage().contains("Indeterminate transport debit"));
        assertEquals(0,state.refund(payer));assertEquals(0,state.changes());
    }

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

    @Test void ownerNotificationFailureLeavesFundedClaimAndPropagates() {
        var state = new TransportState(); var payer = payer(); var balance = new AtomicLong(100);
        var failure = new IllegalStateException("fixture owner notification unavailable");
        var thrown = assertThrows(IllegalStateException.class, () -> TransportPaymentSettlement.settle(state, payer, 37,
                () -> { balance.addAndGet(-37); return true; }, () -> false,
                () -> { assertEquals(37, state.refund(payer)); throw failure; }));
        assertSame(failure, thrown);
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
                () -> { balance.addAndGet(-7); return true; }, () -> false, () -> {}));
        long due = state.refund(payer); assertTrue(state.canClaimRefund(payer, due));
        balance.addAndGet(due); assertTrue(state.claimRefund(payer, due));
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
