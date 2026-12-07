package com.huntersandgates.test;

import static org.junit.jupiter.api.Assertions.*;
import java.util.Map;
import org.junit.jupiter.api.Test;

final class NativeWeaponSalaryAuditTest {
    private final Object owner = new Object();
    private final Object buyer = new Object(), supplier = new Object(), counterparty = new Object(), stock = new Object();
    private final Map<String, Long> economics = Map.of("salary", 2466L, "purchases", 1L);
    private final Map<String, Long> payments = Map.of("original-sale", 20L);

    private NativeWeaponSalaryAudit.Snapshot sample(long cycle, long gold) {
        return new NativeWeaponSalaryAudit.Snapshot(100 + cycle, cycle, cycle, true,
                gold, 2466, 0, owner, economics, payments);
    }

    private NativeWeaponSalaryAudit sealedAudit() {
        var audit = new NativeWeaponSalaryAudit();
        assertTrue(audit.seal(0, 980));
        return audit;
    }

    private NativeWeaponSalaryAudit.TradeSnapshot tradeSample(int stage) {
        return new NativeWeaponSalaryAudit.TradeSnapshot(sample(7, stage == 0 ? 980 : stage == 1 ? 979 : 2379),
                107, buyer, supplier, stage == 2 ? 1 : 0, stage == 0 ? null : counterparty,
                stage == 0 ? 0 : stage == 1 ? 5600 : 4200, stage == 0 ? null : stock,
                new NativeWeaponSalaryAudit.Payable(stage == 1 ? 1 : 0, stage == 1 ? 1 : 0),
                new NativeWeaponSalaryAudit.Payable(0, 0));
    }

    private NativeWeaponSalaryAudit.TradeSnapshot withSale(NativeWeaponSalaryAudit.TradeSnapshot value,
                                                          NativeWeaponSalaryAudit.Snapshot sale) {
        return new NativeWeaponSalaryAudit.TradeSnapshot(sale, value.overworldTick(), value.buyer(), value.supplier(),
                value.supplierGold(), value.counterparty(), value.counterpartyGold(), value.stock(),
                value.supplierPayable(), value.buyerPayable());
    }

    private NativeWeaponSalaryAudit.TradeSnapshot parties(Object originalBuyer, Object originalSupplier,
                                                         Object finiteCounterparty, Object originalStock) {
        var value = tradeSample(2);
        return new NativeWeaponSalaryAudit.TradeSnapshot(value.sale(), value.overworldTick(), originalBuyer, originalSupplier,
                value.supplierGold(), finiteCounterparty, value.counterpartyGold(), originalStock,
                value.supplierPayable(), value.buyerPayable());
    }

    private NativeWeaponSalaryAudit.TradeSnapshot wallets(int stage, long buyerGold, double supplierGold,
                                                         long counterpartyGold, long supplierPending, long buyerPending) {
        var value = tradeSample(stage);
        return new NativeWeaponSalaryAudit.TradeSnapshot(sample(7, buyerGold), value.overworldTick(), value.buyer(), value.supplier(),
                supplierGold, value.counterparty(), counterpartyGold, value.stock(),
                new NativeWeaponSalaryAudit.Payable(supplierPending == 0 ? 0 : 1, supplierPending),
                new NativeWeaponSalaryAudit.Payable(buyerPending == 0 ? 0 : 1, buyerPending));
    }

    private NativeWeaponSalaryAudit completedTrade() {
        var audit = new NativeWeaponSalaryAudit();
        audit.beginTrade(tradeSample(0));
        audit.fundTrade(tradeSample(1), 1, 1400);
        audit.finishTrade(tradeSample(2));
        return audit;
    }

    @Test void independentlyObservedSalaryRetainsExactPrincipalAndSellerPayment() {
        var audit = new NativeWeaponSalaryAudit();
        assertTrue(audit.readyForClaim(0, 980));
        assertFalse(audit.readyForClaim(20, 980));
        assertTrue(audit.conserves(20, 980));
        assertFalse(audit.conserves(20, 3446));
        assertFalse(audit.conserves(19, 981));
        assertTrue(audit.seal(0, 980));
        audit.observe(true, sample(8, 980));
        assertFalse(audit.conserves(20, 980));
        audit.observe(false, sample(8, 3446));
        assertEquals(2466L, audit.credits());
        assertTrue(audit.conserves(20, 3446));
        assertFalse(audit.conserves(20, 3447));
        assertFalse(audit.conserves(19, 3447));
        audit.observe(true, sample(9, 3446));
        audit.observe(false, sample(9, 3446));
        assertTrue(audit.conserves(20, 3446));
        audit.observe(true, sample(10, 3446));
        audit.observe(false, sample(10, 5912));
        assertTrue(audit.conserves(20, 5912));
        audit.observe(true, sample(10, 5912));
        assertFalse(audit.conserves(20, 5912));
    }

    @Test void unexplainedAmountsAndMissingNativeMethodBoundariesFailClosed() {
        var wrong = sealedAudit();
        wrong.observe(true, sample(8, 980));
        wrong.observe(false, sample(8, 3445));
        assertFalse(wrong.conserves(20, 3445));
        var missing = sealedAudit();
        missing.observe(false, sample(8, 3446));
        assertFalse(missing.conserves(20, 3446));
        var unavailable = sealedAudit();
        unavailable.invalidate();
        assertFalse(unavailable.conserves(20, 980));
        var alteredBeforeEnter = sealedAudit();
        alteredBeforeEnter.observe(true, sample(8, 981));
        alteredBeforeEnter.observe(false, sample(8, 3447));
        assertFalse(alteredBeforeEnter.conserves(20, 3447));
    }

    @Test void identityEscrowCycleAndEconomicChangesCannotBeTreatedAsSalary() {
        for (var invalid : java.util.List.of(
                new NativeWeaponSalaryAudit.Snapshot(108, 8, 8, true, 3446, 2466, 0, owner, economics, Map.of()),
                new NativeWeaponSalaryAudit.Snapshot(108, 8, 8, true, 3446, 2466, 0, new Object(), economics, payments),
                new NativeWeaponSalaryAudit.Snapshot(108, 8, 8, false, 3446, 2466, 0, owner, economics, payments),
                new NativeWeaponSalaryAudit.Snapshot(109, 8, 8, true, 3446, 2466, 0, owner, economics, payments),
                new NativeWeaponSalaryAudit.Snapshot(108, 8, 8, true, 3446, 2466, 20, owner, economics, payments),
                new NativeWeaponSalaryAudit.Snapshot(108, 8, 8, true, 3446, 2466, 0, owner,
                        Map.of("salary", 2466L, "purchases", 2L), payments))) {
            var audit = sealedAudit();
            audit.observe(true, sample(8, 980));
            audit.observe(false, invalid);
            assertFalse(audit.conserves(20, 3446));
        }
    }

    @Test void finiteSetupResaleAndLaterNativeSalaryRemainSeparateExactSources() {
        var audit = new NativeWeaponSalaryAudit();
        assertFalse(audit.readyForClaim(0, 2379));
        audit.beginTrade(tradeSample(0));
        assertFalse(audit.readyForClaim(0, 980));
        audit.fundTrade(tradeSample(1), 1, 1400);
        assertFalse(audit.readyForClaim(0, 2379));
        audit.finishTrade(tradeSample(2));
        assertEquals(1, audit.stockCost());
        assertEquals(1400, audit.resaleProceeds());
        assertEquals(0, audit.credits());
        assertTrue(audit.readyForClaim(0, 2379));
        assertFalse(audit.readyForClaim(0, 2380));
        assertTrue(audit.seal(0, 2379));
        assertTrue(audit.conserves(20, 2379));
        assertFalse(audit.conserves(19, 2380));
        audit.observe(true, sample(8, 2379));
        audit.observe(false, sample(8, 4845));
        assertEquals(2466, audit.credits());
        assertEquals(1400, audit.resaleProceeds());
        assertTrue(audit.conserves(20, 4845));
        assertFalse(audit.conserves(20, 4846));
    }

    @Test void missingRepeatedOrLateTradeBoundariesCannotAdjustThePrincipal() {
        for (java.util.function.Consumer<NativeWeaponSalaryAudit> invalid : java.util.List.<java.util.function.Consumer<NativeWeaponSalaryAudit>>of(
                a -> a.fundTrade(tradeSample(1), 1, 1400),
                a -> a.finishTrade(tradeSample(2)),
                a -> { a.beginTrade(tradeSample(0)); a.beginTrade(tradeSample(0)); },
                a -> { a.beginTrade(tradeSample(0)); a.finishTrade(tradeSample(2)); },
                a -> { a.beginTrade(tradeSample(0)); a.seal(0, 980); },
                a -> { a.beginTrade(tradeSample(0)); a.fundTrade(tradeSample(1), 1, 1400); a.seal(0, 2379); },
                a -> { a.beginTrade(tradeSample(0)); a.fundTrade(tradeSample(1), 1, 1400); a.fundTrade(tradeSample(1), 1, 1400); },
                a -> { a.beginTrade(tradeSample(0)); a.fundTrade(tradeSample(1), 1, 1400); a.finishTrade(tradeSample(2)); a.finishTrade(tradeSample(2)); },
                a -> { a.seal(0, 980); a.beginTrade(tradeSample(0)); },
                a -> a.observe(true, sample(8, 980)))) {
            var audit = new NativeWeaponSalaryAudit();
            invalid.accept(audit);
            assertFalse(audit.readyForClaim(0, 980));
            assertFalse(audit.readyForClaim(0, 2379));
        }
        var late = completedTrade();
        assertTrue(late.seal(0, 2379));
        late.finishTrade(tradeSample(2));
        assertFalse(late.conserves(20, 2379));
    }

    @Test void onlyTheOriginalPurchaseCostAndActualFundedQuoteCanAuthorizeTradeProceeds() {
        for (long[] wrong : java.util.List.of(new long[]{0, 1400}, new long[]{2, 1400},
                new long[]{1, 0}, new long[]{1, 1}, new long[]{1, 1401})) {
            var audit = new NativeWeaponSalaryAudit();
            audit.beginTrade(tradeSample(0));
            audit.fundTrade(tradeSample(1), wrong[0], wrong[1]);
            audit.finishTrade(tradeSample(2));
            assertFalse(audit.conserves(20, 2379));
        }
        for (var invalid : java.util.List.of(
                wallets(1, 980, 0, 5600, 1, 0), wallets(1, 979, 1, 5600, 1, 0),
                wallets(1, 979, 0, 1399, 1, 0), wallets(1, 979, 0, 5600, 0, 0),
                wallets(1, 979, 0, 5600, 2, 0), wallets(1, 979, 0, 5600, 1, 1400))) {
            var audit = new NativeWeaponSalaryAudit();
            audit.beginTrade(tradeSample(0));
            audit.fundTrade(invalid, 1, 1400);
            audit.finishTrade(tradeSample(2));
            assertFalse(audit.conserves(20, 2379));
        }
        var overflow = new NativeWeaponSalaryAudit();
        overflow.beginTrade(tradeSample(0));
        overflow.fundTrade(wallets(1, 979, 0, Long.MAX_VALUE, 1, 0), 1, Long.MAX_VALUE);
        assertFalse(overflow.seal(0, 2379));
    }

    @Test void tradeMustPreserveOriginalIdentitiesEscrowClocksAndEachFiniteWallet() {
        for (var changedSale : java.util.List.of(
                new NativeWeaponSalaryAudit.Snapshot(107, 7, 7, false, 2379, 2466, 0, owner, economics, payments),
                new NativeWeaponSalaryAudit.Snapshot(107, 7, 7, true, 2379, 2466, 0, new Object(), economics, payments),
                new NativeWeaponSalaryAudit.Snapshot(107, 7, 7, true, 2379, 2466, 0, owner, economics, Map.of("replacement-sale", 20L)),
                new NativeWeaponSalaryAudit.Snapshot(107, 7, 7, true, 2379, 2466, 1, owner, economics, payments),
                new NativeWeaponSalaryAudit.Snapshot(108, 7, 7, true, 2379, 2466, 0, owner, economics, payments),
                new NativeWeaponSalaryAudit.Snapshot(107, 8, 8, true, 2379, 2466, 0, owner, economics, payments),
                new NativeWeaponSalaryAudit.Snapshot(107, 7, 8, true, 2379, 2466, 0, owner, economics, payments))) {
            var audit = new NativeWeaponSalaryAudit();
            audit.beginTrade(tradeSample(0)); audit.fundTrade(tradeSample(1), 1, 1400);
            audit.finishTrade(withSale(tradeSample(2), changedSale));
            assertFalse(audit.conserves(20, 2379));
        }
        var end = tradeSample(2);
        for (var invalid : java.util.List.of(
                parties(new Object(), supplier, counterparty, stock), parties(buyer, new Object(), counterparty, stock),
                parties(buyer, supplier, new Object(), stock), parties(buyer, supplier, counterparty, new Object()),
                new NativeWeaponSalaryAudit.TradeSnapshot(end.sale(), 108, buyer, supplier, 1, counterparty, 4200, stock,
                        end.supplierPayable(), end.buyerPayable()),
                wallets(2, 2380, 0, 4200, 0, 0), wallets(2, 2378, 1, 4201, 0, 0),
                wallets(2, 2379, 2, 4200, 0, 0), wallets(2, 2379, 1, 4201, 0, 0),
                wallets(2, 2379, 1, 4200, 1, 0), wallets(2, 2379, 1, 4200, 0, 1400))) {
            var audit = new NativeWeaponSalaryAudit();
            audit.beginTrade(tradeSample(0)); audit.fundTrade(tradeSample(1), 1, 1400);
            audit.finishTrade(invalid);
            assertFalse(audit.conserves(20, 2379));
        }
    }
}
