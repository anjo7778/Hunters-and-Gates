package com.huntersandgates.test;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NativeSalaryCreditWitnessTest {
    private static final class Fixture {
        final Object server = new Object(), data = new Object(), profile = new Object();
        final long remainder;
        final NativeSalaryCreditWitness witness;
        Fixture() { this(980); }
        Fixture(long remainder) {
            this.remainder = remainder;
            witness = new NativeSalaryCreditWitness(server, data, profile, 100, 40, remainder, 2466);
        }
        NativeSalaryCreditWitness.Before frame() {
            return new NativeSalaryCreditWitness.Before(server, data, profile, 110, 41,
                    remainder, 2466, Long.MAX_VALUE, 2466, true, true, true, false, "S", 100, 50, "Tanker");
        }
        void enter() { assertTrue(witness.enter(server, 41, 110)); }
        void credit() {
            enter();
            assertTrue(witness.before(NativeSalaryCreditWitness.Site.SALARY, frame()));
            assertTrue(witness.after(server, 41, 110, 3446));
            assertTrue(witness.leave(server, 41, 110));
        }
    }

    @Test void actualPairedSalaryWriteAndOriginalReturnAreRequiredBeforeAccounting() {
        var f = new Fixture(); f.enter();
        assertTrue(f.witness.before(NativeSalaryCreditWitness.Site.SALARY, f.frame()));
        assertFalse(f.witness.verifiesBalances(20, 3446));
        assertTrue(f.witness.after(f.server, 41, 110, 3446));
        assertFalse(f.witness.verifiesBalances(20, 3446), "The original native method has not returned");
        assertTrue(f.witness.leave(f.server, 41, 110));
        assertTrue(f.witness.verifiesBalances(20, 3446));
        assertEquals(2466, f.witness.verifiedIncome());
        assertFalse(f.witness.verifiesBalances(20, 3447), "Unrelated credits remain unexplained");
        assertFalse(f.witness.verifiesBalances(20, 3445), "Unrelated debits remain unexplained");
        assertFalse(f.witness.verifiesBalances(40, 3446), "Duplicate seller payout remains invalid");
    }

    @Test void aWalletDeltaWithoutTheNativeInstructionIsNeverEvidence() {
        var f = new Fixture();
        assertTrue(f.witness.verifiesBalances(20, 980));
        assertEquals(0, f.witness.verifiedIncome());
        assertFalse(f.witness.verifiesBalances(20, 3446));
        f.enter(); assertTrue(f.witness.leave(f.server, 41, 110));
        assertFalse(f.witness.verifiesBalances(20, 3446), "A cycle alone does not prove this profile received salary");
    }

    @Test void anotherServerDataOwnerOrProfileCannotSupplyTheCredit() {
        for (int wrong = 0; wrong < 3; wrong++) {
            var f = new Fixture(); f.enter(); var v = f.frame();
            var foreign = copy(v, wrong == 0 ? new Object() : v.server(), wrong == 1 ? new Object() : v.data(),
                    wrong == 2 ? new Object() : v.profile(), v.tick(), v.cycle(), v.wallet(), v.income(), v.cap());
            assertFalse(f.witness.before(NativeSalaryCreditWitness.Site.SALARY, foreign));
            assertFalse(f.witness.verifiesBalances(20, 3446));
        }
    }

    @Test void walletInitializationAndAnUnpairedAfterCallbackAreNotSalary() {
        var initialized = new Fixture(); initialized.enter();
        assertFalse(initialized.witness.before(NativeSalaryCreditWitness.Site.WALLET_INITIALIZATION, initialized.frame()));
        assertFalse(initialized.witness.verifiesBalances(20, 3446));
        var missing = new Fixture(); missing.enter();
        assertFalse(missing.witness.after(missing.server, 41, 110, 3446));
        assertFalse(missing.witness.verifiesBalances(20, 3446));
    }

    @Test void initializationFollowedBySalaryCannotHideTheChangedOriginalWallet() {
        var f = new Fixture(); f.enter(); var v = f.frame();
        var initialized = copy(v, v.server(), v.data(), v.profile(), v.tick(), v.cycle(), 14_796, v.income(), v.cap());
        assertFalse(f.witness.before(NativeSalaryCreditWitness.Site.SALARY, initialized));
        assertFalse(f.witness.verifiesBalances(20, 17_262));
    }

    @Test void repeatedNativeCreditsNeverAuthorizeDuplicateIncome() {
        var f = new Fixture(); f.credit();
        assertTrue(f.witness.enter(f.server, 41, 111));
        var v = f.frame();
        var repeated = copy(v, v.server(), v.data(), v.profile(), 111, 41, 3446, v.income(), v.cap());
        assertFalse(f.witness.before(NativeSalaryCreditWitness.Site.SALARY, repeated));
        assertFalse(f.witness.verifiesBalances(20, 5912));
    }

    @Test void missingAfterMissingReturnAndWrongActualWriteFailClosed() {
        var missingAfter = new Fixture(); missingAfter.enter();
        assertTrue(missingAfter.witness.before(NativeSalaryCreditWitness.Site.SALARY, missingAfter.frame()));
        assertFalse(missingAfter.witness.leave(missingAfter.server, 41, 110));
        assertFalse(missingAfter.witness.valid());
        var missingReturn = new Fixture(); missingReturn.enter();
        assertTrue(missingReturn.witness.before(NativeSalaryCreditWitness.Site.SALARY, missingReturn.frame()));
        assertTrue(missingReturn.witness.after(missingReturn.server, 41, 110, 3446));
        missingReturn.witness.close();
        assertFalse(missingReturn.witness.verifiesBalances(20, 3446));
        var wrongWrite = new Fixture(); wrongWrite.enter();
        assertTrue(wrongWrite.witness.before(NativeSalaryCreditWitness.Site.SALARY, wrongWrite.frame()));
        assertFalse(wrongWrite.witness.after(wrongWrite.server, 41, 110, 3447));
    }

    @Test void cappedAndOverflowedNativeAmountsCannotBecomeAnAllowance() {
        var capped = new Fixture(); capped.enter(); var v = capped.frame();
        assertFalse(capped.witness.before(NativeSalaryCreditWitness.Site.SALARY,
                copy(v, v.server(), v.data(), v.profile(), v.tick(), v.cycle(), v.wallet(), v.income(), 3445)));
        assertFalse(capped.witness.verifiesBalances(20, 3445));
        var overflow = new Fixture(Long.MAX_VALUE - 100); overflow.enter();
        assertFalse(overflow.witness.before(NativeSalaryCreditWitness.Site.SALARY, overflow.frame()));
        assertEquals("salary_addition_overflow", overflow.witness.evidence().get("failure"));
        assertFalse(overflow.witness.valid());
    }

    @Test void exactCycleAndOriginalObservationWindowCannotBeExtended() {
        for (long cycle : new long[]{40, 42, Long.MAX_VALUE}) {
            var f = new Fixture(); assertTrue(f.witness.enter(f.server, cycle, 110)); var v = f.frame();
            assertFalse(f.witness.before(NativeSalaryCreditWitness.Site.SALARY,
                    copy(v, v.server(), v.data(), v.profile(), 110, cycle, v.wallet(), v.income(), v.cap())));
        }
        var expired = new Fixture(); assertFalse(expired.witness.enter(expired.server, 41, 800));
        var changedTick = new Fixture(); changedTick.enter(); var v = changedTick.frame();
        assertFalse(changedTick.witness.before(NativeSalaryCreditWitness.Site.SALARY,
                copy(v, v.server(), v.data(), v.profile(), 111, 41, v.wallet(), v.income(), v.cap())));
    }

    @Test void nativeProfileChangesAndObserverErrorsCannotWaiveTheAssertion() {
        var f = new Fixture(); f.enter(); var v = f.frame();
        var changed = new NativeSalaryCreditWitness.Before(v.server(), v.data(), v.profile(), v.tick(), v.cycle(),
                v.wallet(), v.income(), v.cap(), v.salary(), false, true, true, false, "S", 100, 50, "Tanker");
        assertFalse(f.witness.before(NativeSalaryCreditWitness.Site.SALARY, changed));
        var unavailable = new Fixture(); unavailable.witness.unavailable("capture_failed");
        assertFalse(unavailable.witness.verifiesBalances(20, 3446));
        assertThrows(IllegalStateException.class, unavailable.witness::verifiedIncome);
    }

    @Test void closedAndOverlappingInvocationsCannotContinueCollecting() {
        var closed = new Fixture(); closed.witness.close();
        assertFalse(closed.witness.enter(closed.server, 41, 110));
        assertFalse(closed.witness.valid());
        var overlap = new Fixture(); overlap.enter();
        assertFalse(overlap.witness.enter(overlap.server, 41, 110));
        assertFalse(overlap.witness.verifiesBalances(20, 3446));
    }

    private static NativeSalaryCreditWitness.Before copy(NativeSalaryCreditWitness.Before v,
            Object server, Object data, Object profile, long tick, long cycle, long wallet, long income, long cap) {
        return new NativeSalaryCreditWitness.Before(server, data, profile, tick, cycle, wallet, income, cap,
                v.salary(), v.canonical(), v.currentCycle(), v.active(), v.customizedSalary(),
                v.rank(), v.level(), v.potential(), v.role());
    }
}
