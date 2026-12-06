package com.huntersandgates.test;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

final class NativeArtifactWalletAuditTest {
    private final Object profile = new Object();
    private final Object commerce = new Object();

    private record Payable(String id, String owner, long amount) {}
    private record Context(Object profileIdentity, Object commerceIdentity,
                           String profileWithoutGold, List<String> lots,
                           List<Payable> payables, double sellerGold) {}

    private Context context() {
        return new Context(profile, commerce, "contract=original;equipment=native_sword",
                List.of("low:nightglass:7:stored:buyer", "high:eclipse:6:stored:buyer"),
                List.of(new Payable("original-low", "seller", 20),
                        new Payable("original-high", "seller", 20)), 0.0);
    }

    private NativeArtifactWalletAudit.Snapshot sample(long cycle, long gold) {
        return sample(cycle, gold, 50, 4400, 2, 0, context());
    }

    private NativeArtifactWalletAudit.Snapshot sample(long cycle, long gold,
            long salary, long value, long purchases, long sales, Object context) {
        return new NativeArtifactWalletAudit.Snapshot(100 + cycle, 1000 + cycle, 2000 + cycle,
                cycle, cycle, true, gold, salary, value, purchases, sales, context);
    }

    private NativeArtifactWalletAudit paidOnce() {
        var audit = new NativeArtifactWalletAudit(960);
        audit.observe(true, sample(8, 960));
        audit.observe(false, sample(8, 1010));
        assertTrue(audit.conserves(960, 1010, true));
        return audit;
    }

    private void assertPermanentlyInvalid(NativeArtifactWalletAudit audit) {
        assertFalse(audit.healthy());
        assertFalse(audit.conserves(960, 960, true));
        audit.observe(true, sample(99, 960));
        audit.observe(false, sample(99, 1010));
        assertFalse(audit.healthy());
        assertFalse(audit.conserves(960, 1010, true));
    }

    @Test void independentlyCalculatedNativeCreditsRetainTheOriginalPaidPrincipal() {
        var audit = new NativeArtifactWalletAudit(960);
        assertTrue(audit.conserves(960, 960, true));
        audit.observe(true, sample(8, 960));
        assertTrue(audit.healthy());
        assertEquals(0, audit.expectedCredits(), "HEAD alone cannot commit a credit");
        // Actual explicit native control: salary 50, market value 4400,
        // purchases 2 and sales 0, with only marketGold changing 960 -> 1010.
        audit.observe(false, sample(8, 1010));
        assertEquals(50, audit.expectedCredits());
        assertTrue(audit.conserves(960, 1010, true));
        audit.observe(true, sample(9, 1010));
        audit.observe(false, sample(9, 1060));
        assertEquals(100, audit.expectedCredits());
        assertTrue(audit.conserves(960, 1060, true));
    }

    @Test void noNativeFlowStillRequiresExactOriginalWalletWithoutRecapture() {
        var unchanged = new NativeArtifactWalletAudit(960);
        assertTrue(unchanged.conserves(960, 960, true));
        assertEquals(0, unchanged.expectedCredits());
        var drifted = new NativeArtifactWalletAudit(960);
        assertFalse(drifted.conserves(960, 1010, true));
        assertPermanentlyInvalid(drifted);
        assertEquals(0, drifted.expectedCredits());
    }

    @Test void nativeMinimumPartialCapAndFullCapAreCalculatedBeforeReturn() {
        var minimum = new NativeArtifactWalletAudit(960);
        minimum.observe(true, sample(8, 960, 0, 4400, 2, 0, context()));
        minimum.observe(false, sample(8, 980, 0, 4400, 2, 0, context()));
        assertTrue(minimum.conserves(960, 980, true));
        assertEquals(20, minimum.expectedCredits());

        var floor = new NativeArtifactWalletAudit(1990);
        floor.observe(true, sample(8, 1990, 0, 0, 2, 0, context()));
        floor.observe(false, sample(8, 2000, 0, 0, 2, 0, context()));
        assertTrue(floor.conserves(1990, 2000, true));
        assertEquals(10, floor.expectedCredits(), "The native cap has its original 2000 minimum");

        var partial = new NativeArtifactWalletAudit(10_290);
        partial.observe(true, sample(8, 10_290));
        partial.observe(false, sample(8, 10_300));
        assertTrue(partial.conserves(10_290, 10_300, true));
        assertEquals(10, partial.expectedCredits(), "The native cap is 10300 for this salary/value");
        partial.observe(true, sample(9, 10_300));
        partial.observe(false, sample(9, 10_300));
        assertTrue(partial.conserves(10_290, 10_300, true));
        assertEquals(10, partial.expectedCredits(), "An already saturated cap adds exactly zero");
    }

    @Test void unchangedPartialOrExcessReturnBelowCapCannotMasqueradeAsSalary() {
        for (long returned : new long[] {959, 960, 1009, 1011, 50_000}) {
            var audit = new NativeArtifactWalletAudit(960);
            audit.observe(true, sample(8, 960));
            audit.observe(false, sample(8, returned));
            assertPermanentlyInvalid(audit);
            assertEquals(0, audit.expectedCredits(), "No credit is inferred from an unexpected delta");
        }
    }

    @Test void initializationCapDebitsAndEveryOwnerArithmeticOverflowAreRejected() {
        for (long principal : new long[] {-1, 0}) {
            var audit = new NativeArtifactWalletAudit(principal);
            assertFalse(audit.conserves(principal, principal, true));
            assertPermanentlyInvalid(audit);
        }
        // Separate cases cover value*2, salary*30, their sum, gold+increment,
        // and the native cap reducing an already positive wallet.
        var invalidHeads = List.of(
                sample(8, 960, 0, Long.MAX_VALUE / 2 + 1, 2, 0, context()),
                sample(8, 960, Long.MAX_VALUE / 30 + 1, 0, 2, 0, context()),
                sample(8, 960, 1, Long.MAX_VALUE / 2, 2, 0, context()),
                sample(8, Long.MAX_VALUE - 8, Long.MAX_VALUE / 30, 0, 2, 0, context()),
                sample(8, 2001, 0, 0, 2, 0, context()));
        for (var head : invalidHeads) {
            var audit = new NativeArtifactWalletAudit(head.gold());
            audit.observe(true, head);
            assertPermanentlyInvalid(audit);
            assertEquals(0, audit.expectedCredits());
        }
    }

    @Test void malformedHeadInputsAndLostCanonicalOwnerAreNeverFundingEvidence() {
        var c = context();
        NativeArtifactWalletAudit.Snapshot[] invalidHeads = {
                null,
                new NativeArtifactWalletAudit.Snapshot(-1, 1008, 2008, 8, 8, true, 960, 50, 4400, 2, 0, c),
                new NativeArtifactWalletAudit.Snapshot(108, -1, 2008, 8, 8, true, 960, 50, 4400, 2, 0, c),
                new NativeArtifactWalletAudit.Snapshot(108, 1008, -1, 8, 8, true, 960, 50, 4400, 2, 0, c),
                new NativeArtifactWalletAudit.Snapshot(108, 1008, 2008, -1, -1, true, 960, 50, 4400, 2, 0, c),
                new NativeArtifactWalletAudit.Snapshot(108, 1008, 2008, 8, 7, true, 960, 50, 4400, 2, 0, c),
                new NativeArtifactWalletAudit.Snapshot(108, 1008, 2008, 8, 8, false, 960, 50, 4400, 2, 0, c),
                sample(8, 0), sample(8, -1),
                sample(8, 960, -1, 4400, 2, 0, c),
                sample(8, 960, 50, -1, 2, 0, c),
                sample(8, 960, 50, 4400, -1, 0, c),
                sample(8, 960, 50, 4400, 2, -1, c),
                sample(8, 960, 50, 4400, 2, 0, null)};
        for (var head : invalidHeads) {
            var audit = new NativeArtifactWalletAudit(960);
            audit.observe(true, head);
            assertPermanentlyInvalid(audit);
        }
    }

    @Test void pairCannotCrossAnyClockCycleOrEconomicBoundary() {
        var c = context();
        var invalidReturns = List.of(
                new NativeArtifactWalletAudit.Snapshot(109, 1008, 2008, 8, 8, true, 1010, 50, 4400, 2, 0, c),
                new NativeArtifactWalletAudit.Snapshot(108, 1009, 2008, 8, 8, true, 1010, 50, 4400, 2, 0, c),
                new NativeArtifactWalletAudit.Snapshot(108, 1008, 2009, 8, 8, true, 1010, 50, 4400, 2, 0, c),
                new NativeArtifactWalletAudit.Snapshot(108, 1008, 2008, 9, 9, true, 1010, 50, 4400, 2, 0, c),
                new NativeArtifactWalletAudit.Snapshot(108, 1008, 2008, 8, 9, true, 1010, 50, 4400, 2, 0, c),
                new NativeArtifactWalletAudit.Snapshot(108, 1008, 2008, 8, 8, false, 1010, 50, 4400, 2, 0, c),
                sample(8, 1010, 51, 4400, 2, 0, c),
                sample(8, 1010, 50, 4401, 2, 0, c),
                sample(8, 1010, 50, 4400, 3, 0, c),
                sample(8, 1010, 50, 4400, 2, 1, c));
        for (var returned : invalidReturns) {
            var audit = new NativeArtifactWalletAudit(960);
            audit.observe(true, sample(8, 960));
            audit.observe(false, returned);
            assertPermanentlyInvalid(audit);
            assertEquals(0, audit.expectedCredits());
        }
    }

    @Test void exactContextRejectsReplacementOwnersItemsContractsAndEqualTotalPayables() {
        var c = context();
        var changed = List.of(
                new Context(new Object(), commerce, c.profileWithoutGold(), c.lots(), c.payables(), 0),
                new Context(profile, new Object(), c.profileWithoutGold(), c.lots(), c.payables(), 0),
                new Context(profile, commerce, "contract=replaced;equipment=native_sword", c.lots(), c.payables(), 0),
                new Context(profile, commerce, "contract=original;equipment=other_sword", c.lots(), c.payables(), 0),
                new Context(profile, commerce, c.profileWithoutGold(),
                        List.of("low:nightglass:7:stored:buyer", "replacement:eclipse:6:stored:buyer"), c.payables(), 0),
                new Context(profile, commerce, c.profileWithoutGold(),
                        List.of("low:nightglass:7:stored:buyer", "high:eclipse:5:stored:buyer"), c.payables(), 0),
                new Context(profile, commerce, c.profileWithoutGold(), c.lots(),
                        List.of(new Payable("replacement-low", "seller", 20), new Payable("original-high", "seller", 20)), 0),
                new Context(profile, commerce, c.profileWithoutGold(), c.lots(),
                        List.of(new Payable("original-low", "other-seller", 20), new Payable("original-high", "seller", 20)), 0),
                new Context(profile, commerce, c.profileWithoutGold(), c.lots(), c.payables(), 1));
        for (var returnedContext : changed) {
            var audit = new NativeArtifactWalletAudit(960);
            audit.observe(true, sample(8, 960));
            audit.observe(false, sample(8, 1010, 50, 4400, 2, 0, returnedContext));
            assertPermanentlyInvalid(audit);
        }
        var copied = new NativeArtifactWalletAudit(960);
        copied.observe(true, sample(8, 960, 50, 4400, 2, 0, context()));
        copied.observe(false, sample(8, 1010, 50, 4400, 2, 0, context()));
        assertTrue(copied.conserves(960, 1010, true), "Equal independent immutable copies are valid");
    }

    @Test void missingDuplicateAndReorderedBoundariesPermanentlyInvalidateReceipts() {
        var noHead = new NativeArtifactWalletAudit(960);
        noHead.observe(false, sample(8, 1010));
        assertPermanentlyInvalid(noHead);
        var noReturn = new NativeArtifactWalletAudit(960);
        noReturn.observe(true, sample(8, 960));
        assertFalse(noReturn.conserves(960, 960, true));
        noReturn.observe(false, sample(8, 1010));
        assertPermanentlyInvalid(noReturn);
        var doubleHead = new NativeArtifactWalletAudit(960);
        doubleHead.observe(true, sample(8, 960));
        doubleHead.observe(true, sample(8, 960));
        assertPermanentlyInvalid(doubleHead);
        var doubleReturn = paidOnce();
        doubleReturn.observe(false, sample(8, 1010));
        assertPermanentlyInvalid(doubleReturn);
        for (var stale : List.of(sample(8, 1010), sample(7, 1010),
                new NativeArtifactWalletAudit.Snapshot(107, 1009, 2009, 9, 9, true, 1010, 50, 4400, 2, 0, context()),
                new NativeArtifactWalletAudit.Snapshot(109, 1007, 2009, 9, 9, true, 1010, 50, 4400, 2, 0, context()),
                new NativeArtifactWalletAudit.Snapshot(109, 1009, 2007, 9, 9, true, 1010, 50, 4400, 2, 0, context()))) {
            var audit = paidOnce();
            audit.observe(true, stale);
            assertPermanentlyInvalid(audit);
            assertEquals(50, audit.expectedCredits(), "A fault cannot erase or add to the preceding valid receipt");
        }
    }

    @Test void unobservedDriftAndSupersededPrincipalCannotBeRecaptured() {
        var beforeHead = new NativeArtifactWalletAudit(960);
        beforeHead.observe(true, sample(8, 1010));
        assertPermanentlyInvalid(beforeHead);
        var betweenReceipts = paidOnce();
        betweenReceipts.observe(true, sample(9, 1060));
        assertPermanentlyInvalid(betweenReceipts);
        var afterReceipt = paidOnce();
        assertFalse(afterReceipt.conserves(960, 1011, true));
        assertPermanentlyInvalid(afterReceipt);
        var recaptured = paidOnce();
        assertFalse(recaptured.conserves(1010, 1010, true));
        assertPermanentlyInvalid(recaptured);
        var replaced = paidOnce();
        assertFalse(replaced.conserves(960, 1010, false));
        assertPermanentlyInvalid(replaced);
    }

    @Test void explicitObserverFaultOrUnavailableContextComparisonCannotRecover() {
        var fault = paidOnce();
        fault.invalidate();
        assertPermanentlyInvalid(fault);
        Object unavailableContext = new Object() {
            @Override public boolean equals(Object other) { throw new IllegalStateException("Unavailable copied context"); }
        };
        var unavailable = new NativeArtifactWalletAudit(960);
        unavailable.observe(true, sample(8, 960));
        assertDoesNotThrow(() -> unavailable.observe(false, sample(8, 1010, 50, 4400, 2, 0, unavailableContext)));
        assertPermanentlyInvalid(unavailable);
    }
}
