package com.huntersandgates.integration;

/** Connection-local observation budget. Never changes a world or simulation clock. */
final class DiagnosticRequestBudget {
    private double tokens = 4;
    private long updated, lastRequest;
    DiagnosticRequestBudget(long now) { updated = now; }
    boolean take(long request, boolean opening, long now) {
        if (opening ? request != 0 : request < 1 || request <= lastRequest) return false;
        long elapsed = now - updated;
        if (elapsed > 0) {
            tokens = Math.min(4, tokens + elapsed / 500_000_000.0);
            updated = now;
        }
        if (tokens < 1) return false;
        tokens--;
        if (!opening) lastRequest = request;
        return true;
    }
}
