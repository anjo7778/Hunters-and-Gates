package com.huntersandgates.test;

import java.util.Objects;

/** Strict test-only accounting for the original native market owner.
 * Credits are calculated from HEAD inputs, never inferred from a balance delta.
 * The bridge must supply immutable copies of its full non-wallet context.
 * This class never changes a wallet, profile, clock or native method. */
final class NativeArtifactWalletAudit {
    record Snapshot(long serverTick, long levelTick, long overworldTick,
                    long cycle, long methodCycle, boolean canonical,
                    long gold, long dailySalary, long marketValue,
                    long purchases, long sales, Object context) {
        private boolean valid() {
            return serverTick >= 0 && levelTick >= 0 && overworldTick >= 0
                    && cycle >= 0 && methodCycle == cycle && canonical
                    && gold > 0 && dailySalary >= 0 && marketValue >= 0
                    && purchases >= 0 && sales >= 0 && context != null;
        }
    }

    private record Pending(Snapshot before, long expectedGold, long expectedCredit) {}

    private final long principal;
    private long credits;
    private boolean healthy;
    private Pending pending;
    private Snapshot completed;

    NativeArtifactWalletAudit(long originalPrincipal) {
        principal = originalPrincipal;
        healthy = originalPrincipal > 0;
    }

    void invalidate() {
        healthy = false;
        pending = null;
    }

    /** Validity only; an outstanding HEAD still requires its matching RETURN. */
    boolean healthy() { return healthy; }

    /** Diagnostic total of completed, independently calculated credits.
     * Acceptance must use conserves(), including after a later invalidation. */
    long expectedCredits() { return credits; }

    void observe(boolean entering, Snapshot sample) {
        if (!healthy) return;
        if (sample == null || !sample.valid()) { invalidate(); return; }
        try {
            if (entering) begin(sample);
            else finish(sample);
        } catch (RuntimeException | LinkageError invalidObservation) {
            // Includes unsafe arithmetic and an unavailable context comparison.
            // A later apparently valid observation cannot repair this evidence.
            invalidate();
        }
    }

    private void begin(Snapshot sample) {
        if (pending != null || sample.gold() != Math.addExact(principal, credits)
                || completed != null && (sample.cycle() <= completed.cycle()
                    || sample.serverTick() < completed.serverTick()
                    || sample.levelTick() < completed.levelTick()
                    || sample.overworldTick() < completed.overworldTick())) {
            invalidate();
            return;
        }
        // The pinned owner initializes nonpositive wallets before this step;
        // Snapshot.valid deliberately excludes that different funding operation.
        long increment = Math.max(20L, sample.dailySalary());
        long cap = Math.max(2000L, Math.addExact(
                Math.multiplyExact(2L, sample.marketValue()),
                Math.multiplyExact(30L, sample.dailySalary())));
        if (cap < sample.gold()) { invalidate(); return; }
        long expectedGold = Math.min(cap, Math.addExact(sample.gold(), increment));
        long expectedCredit = Math.subtractExact(expectedGold, sample.gold());
        pending = new Pending(sample, expectedGold, expectedCredit);
    }

    private void finish(Snapshot sample) {
        var receipt = pending;
        if (receipt == null) { invalidate(); return; }
        var before = receipt.before();
        if (sample.serverTick() != before.serverTick()
                || sample.levelTick() != before.levelTick()
                || sample.overworldTick() != before.overworldTick()
                || sample.cycle() != before.cycle()
                || sample.methodCycle() != before.methodCycle()
                || sample.dailySalary() != before.dailySalary()
                || sample.marketValue() != before.marketValue()
                || sample.purchases() != before.purchases()
                || sample.sales() != before.sales()
                || !Objects.equals(sample.context(), before.context())
                || sample.gold() != receipt.expectedGold()) {
            invalidate();
            return;
        }
        long nextCredits = Math.addExact(credits, receipt.expectedCredit());
        if (Math.addExact(principal, nextCredits) != sample.gold()) { invalidate(); return; }
        credits = nextCredits;
        completed = sample;
        pending = null;
    }

    /** Exact conservation at a completed observation boundary. A failed check
     * permanently invalidates the ledger; it is not a recapture/reset API. */
    boolean conserves(long originalPrincipal, long liveGold, boolean canonical) {
        if (!healthy) return false;
        try {
            if (pending != null || !canonical || originalPrincipal != principal
                    || liveGold != Math.addExact(principal, credits)) {
                invalidate();
                return false;
            }
            return true;
        } catch (ArithmeticException overflow) {
            invalidate();
            return false;
        }
    }
}
