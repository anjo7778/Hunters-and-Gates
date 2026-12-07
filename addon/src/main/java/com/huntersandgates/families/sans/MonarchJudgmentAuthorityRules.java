package com.huntersandgates.families.sans;

import java.util.EnumSet;
import java.util.Objects;

/** One attempted reprieve and sentence share the original Verdict reserve; no second resource pool or refill. */
public final class MonarchJudgmentAuthorityRules {
    public enum Action { REPRIEVE, SENTENCE }
    public static final double COST = 2;
    public static final int SENTENCE_TICKS = 20;
    private final MonarchJudgmentRules original;
    private final EnumSet<Action> reserved = EnumSet.noneOf(Action.class);
    private boolean closed;

    public MonarchJudgmentAuthorityRules(MonarchJudgmentRules original) { this.original = Objects.requireNonNull(original); }

    /** The native owner validates current stage, patient, source and counter policy before this irreversible reservation. */
    public boolean reserve(Action action, double actuallyRestored) {
        if (closed || action == null || reserved.contains(action) || !Double.isFinite(actuallyRestored)
                || actuallyRestored <= 0 || !original.spendAid(COST)) return false;
        reserved.add(action); // Debit and one-use mark precede any effect/removal/control callback.
        return true;
    }
    public boolean reserved(Action action) { return action != null && reserved.contains(action); }
    public void close() { closed = true; }
}
