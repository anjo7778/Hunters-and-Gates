package com.huntersandgates.test;

import java.util.Objects;

/** Test-only accounting for an independently observed native salary. Never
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

    private Snapshot pending;
    private long lastCycle = -1;
    private long credits;
    private boolean healthy = true;

    void invalidate() { healthy = false; }

    void observe(boolean entering, Snapshot sample) {
        if (!healthy) return;
        if (sample == null || !sample.valid()) { invalidate(); return; }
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

    boolean readyForClaim(double sellerGold, long buyerGold) {
        return sellerGold == 0.0 && expectedBuyerGold(buyerGold);
    }

    boolean conserves(double sellerGold, long buyerGold) {
        return sellerGold == 20.0 && expectedBuyerGold(buyerGold);
    }

    private boolean expectedBuyerGold(long buyerGold) {
        if (!healthy || pending != null || buyerGold < 0) return false;
        try { return buyerGold == Math.addExact(980L, credits); }
        catch (ArithmeticException overflow) { return false; }
    }
}
