package com.huntersandgates.test;

import java.util.Objects;

/** Test-only accounting for the original funded setup resale and independently observed native salaries. Never
 * infers a credit from the final assertion's discrepancy or changes a wallet. */
final class NativeWeaponSalaryAudit {
    record Snapshot(long tick, long cycle, long methodCycle, boolean canonical,
                    long buyerGold, long salary, double sellerGold, Object commerce,
                    Object economics, Object payables) {
        boolean valid() {
            return tick >= 0 && cycle >= 0 && methodCycle == cycle && canonical
                    && buyerGold >= 0 && salary >= 0 && Double.isFinite(sellerGold)
                    && sellerGold >= 0 && commerce != null && economics != null && payables != null;
        }
    }

    record Payable(long count, long amount) {
        boolean empty() { return count == 0 && amount == 0; }
    }

    /** Actual snapshots around the one existing stock purchase/resale control. */
    record TradeSnapshot(Snapshot sale, long overworldTick, Object buyer, Object supplier, double supplierGold,
                         Object counterparty, long counterpartyGold, Object stock,
                         Payable supplierPayable, Payable buyerPayable) {
        boolean valid() {
            return sale != null && sale.valid() && overworldTick >= 0 && buyer != null && supplier != null
                    && buyer != supplier && Double.isFinite(supplierGold) && supplierGold >= 0
                    && supplierPayable != null && buyerPayable != null;
        }
    }

    private Snapshot pending;
    private TradeSnapshot tradeStart, tradeFunding, tradeFinish;
    private long lastCycle = -1;
    private long credits, stockCost, resaleProceeds;
    private boolean sealed;
    private boolean healthy = true;

    void invalidate() { healthy = false; }

    void beginTrade(TradeSnapshot sample) {
        if (!healthy || sealed || pending != null || lastCycle != -1 || credits != 0 || tradeStart != null
                || sample == null || !sample.valid() || !readyForClaim(sample.sale().sellerGold(), sample.sale().buyerGold())
                || sample.counterparty() != null || sample.counterpartyGold() != 0 || sample.stock() != null
                || !sample.supplierPayable().empty() || !sample.buyerPayable().empty()) {
            invalidate(); return;
        }
        tradeStart = sample;
    }

    /** The actual native quote and finite counterparty are sampled before its purchase. */
    void fundTrade(TradeSnapshot sample, long purchaseCost, long quotedProceeds) {
        if (!healthy || sealed || tradeStart == null || tradeFunding != null || tradeFinish != null
                || pending != null || !sameTrade(sample, tradeStart) || purchaseCost != 1 || quotedProceeds <= purchaseCost
                || sample.counterparty() == null || sample.counterparty() == sample.buyer()
                || sample.counterparty() == sample.supplier() || sample.stock() == null
                || sample.counterpartyGold() < quotedProceeds
                || Double.compare(sample.supplierGold(), tradeStart.supplierGold()) != 0
                || sample.supplierPayable().count() != 1 || sample.supplierPayable().amount() != purchaseCost
                || !sample.buyerPayable().empty()) { invalidate(); return; }
        try {
            if (sample.sale().buyerGold() != Math.subtractExact(tradeStart.sale().buyerGold(), purchaseCost)) {
                invalidate(); return;
            }
            // Reject an impossible final balance before observing any later wallet.
            Math.addExact(sample.sale().buyerGold(), quotedProceeds);
        } catch (ArithmeticException overflow) { invalidate(); return; }
        stockCost = purchaseCost;
        resaleProceeds = quotedProceeds;
        tradeFunding = sample;
    }

    void finishTrade(TradeSnapshot sample) {
        if (!healthy || sealed || tradeFunding == null || tradeFinish != null || pending != null
                || !sameTrade(sample, tradeStart) || sample.counterparty() != tradeFunding.counterparty()
                || sample.stock() != tradeFunding.stock() || !sample.supplierPayable().empty()
                || !sample.buyerPayable().empty()
                || sample.supplierGold() - tradeStart.supplierGold() != stockCost) { invalidate(); return; }
        try {
            if (sample.sale().buyerGold() != Math.addExact(Math.subtractExact(tradeStart.sale().buyerGold(), stockCost), resaleProceeds)
                    || sample.counterpartyGold() != Math.subtractExact(tradeFunding.counterpartyGold(), resaleProceeds)) {
                invalidate(); return;
            }
        } catch (ArithmeticException overflow) { invalidate(); return; }
        tradeFinish = sample;
    }

    /** No later adjustment may change the principal while native decision ticks run. */
    boolean seal(double sellerGold, long buyerGold) {
        if (sealed || pending != null || (tradeStart != null && tradeFinish == null)
                || !readyForClaim(sellerGold, buyerGold)) invalidate();
        sealed = true;
        return healthy;
    }

    private static boolean sameTrade(TradeSnapshot sample, TradeSnapshot before) {
        if (sample == null || before == null || !sample.valid()) return false;
        var a = sample.sale(); var b = before.sale();
        return sample.buyer() == before.buyer() && sample.supplier() == before.supplier()
                && sample.overworldTick() == before.overworldTick() && a.tick() == b.tick()
                && a.cycle() == b.cycle() && a.methodCycle() == b.methodCycle()
                && a.commerce() == b.commerce() && a.salary() == b.salary()
                && a.sellerGold() == 0.0 && Double.compare(a.sellerGold(), b.sellerGold()) == 0
                && Objects.equals(a.payables(), b.payables());
    }

    void observe(boolean entering, Snapshot sample) {
        if (!healthy) return;
        if (!sealed || sample == null || !sample.valid()) { invalidate(); return; }
        if (entering) {
            if (pending != null || sample.cycle() <= lastCycle
                    || !readyForClaim(sample.sellerGold(), sample.buyerGold())) { invalidate(); return; }
            pending = sample;
            return;
        }
        var before = pending;
        pending = null;
        if (before == null || sample.tick() != before.tick() || sample.cycle() != before.cycle()
                || sample.methodCycle() != before.methodCycle() || sample.commerce() != before.commerce()
                || sample.salary() != before.salary() || Double.compare(sample.sellerGold(), before.sellerGold()) != 0
                || !Objects.equals(sample.economics(), before.economics())
                || !Objects.equals(sample.payables(), before.payables())) { invalidate(); return; }
        long delta = sample.buyerGold() - before.buyerGold();
        if (delta != 0 && delta != before.salary()) { invalidate(); return; }
        try { credits = Math.addExact(credits, delta); }
        catch (ArithmeticException overflow) { invalidate(); return; }
        lastCycle = sample.cycle();
    }

    long credits() { return credits; }
    long stockCost() { return stockCost; }
    long resaleProceeds() { return resaleProceeds; }

    boolean readyForClaim(double sellerGold, long buyerGold) {
        return sellerGold == 0.0 && expectedBuyerGold(buyerGold);
    }

    boolean conserves(double sellerGold, long buyerGold) {
        return sellerGold == 20.0 && expectedBuyerGold(buyerGold);
    }

    private boolean expectedBuyerGold(long buyerGold) {
        if (!healthy || pending != null || buyerGold < 0 || (tradeStart != null && tradeFinish == null)) return false;
        try { return buyerGold == Math.addExact(Math.addExact(Math.subtractExact(980L, stockCost), resaleProceeds), credits); }
        catch (ArithmeticException overflow) { return false; }
    }
}
