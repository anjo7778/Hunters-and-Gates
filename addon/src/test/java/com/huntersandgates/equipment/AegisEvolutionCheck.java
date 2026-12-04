package com.huntersandgates.equipment;

/** Standalone Java 21 rules; no native combat or saved Minecraft world is executed. */
public final class AegisEvolutionCheck {
    private static int checks;
    private static void check(boolean ok) { checks++; if (!ok) throw new AssertionError("Check " + checks); }
    private static void rejects(Runnable r) {
        checks++;
        try { r.run(); } catch (IllegalArgumentException expected) { return; }
        throw new AssertionError("Expected rejection " + checks);
    }
    public static void main(String[] args) {
        var state = AegisEvolution.EMPTY;
        check(state.stage() == AegisEvolution.Stage.DORMANT);
        check(state.observe(1, Float.NaN) == state);
        check(state.observe(1, Float.POSITIVE_INFINITY) == state);
        check(state.observe(1, -1) == state);
        check(state.observe(1, 1.999F) == state);
        check(state.observe(0, 100) == state);
        rejects(() -> new AegisEvolution(-1, 0));
        rejects(() -> new AegisEvolution(0, 1));
        rejects(() -> new AegisEvolution(2, 1));
        rejects(() -> new AegisEvolution(1, -1));
        for (int i = 1; i <= 10_000; i++) {
            long revision = i * 3L; // Intervening ownership rotations must not count as guarding.
            state = state.observe(revision, 2);
            check(state.guardedActivations() == i && state.lastRevision() == revision);
            check(state.observe(revision, 8) == state);
            check(state.observe(revision - 1, 8) == state);
            check(state.observe(revision + 1, 0) == state);
            check(state.durationTicks(false) == 200);
            check(state.durationTicks(true) == (i < 5 ? 200 : i < 20 ? 240 : i < 50 ? 300 : 400));
            check(state.stage() == (i < 5 ? AegisEvolution.Stage.DORMANT : i < 20 ? AegisEvolution.Stage.TEMPERED
                    : i < 50 ? AegisEvolution.Stage.AWAKENED : AegisEvolution.Stage.RESONANT));
        }
        var last = new AegisEvolution(Long.MAX_VALUE - 1, Long.MAX_VALUE - 1).observe(Long.MAX_VALUE, 2);
        check(last.guardedActivations() == Long.MAX_VALUE && last.observe(Long.MAX_VALUE, 2) == last);
        System.out.println("PASS: " + checks + " evolving Aegis rule assertions (not native combat)");
    }
}
