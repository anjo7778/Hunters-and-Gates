package com.huntersandgates.evolution.divine;

import static com.huntersandgates.evolution.divine.DivineProgression.Stage.*;

/** Standalone Java 21 domain regression; no Minecraft/native encounter is executed here. */
public final class DivineProgressionCheck {
    private static int checks;
    private static void check(boolean valid) { checks++; if (!valid) throw new AssertionError("Check " + checks); }
    private static void rejects(Runnable test) {
        checks++;
        try { test.run(); } catch (IllegalArgumentException | ArithmeticException expected) { return; }
        throw new AssertionError("Expected rejection " + checks);
    }
    private static DivineProgression.Proof proof(String family, long tick, boolean complete) {
        return new DivineProgression.Proof(family, tick, complete);
    }
    public static void main(String[] args) {
        check(DivineProgression.EMPTY.stage() == NONE);
        var first = DivineProgression.EMPTY.observe(proof("gravity", 10, true));
        check(first.stage() == OMEGA_QUALIFIED && first.godTick() == -1);
        var second = first.observe(proof("gravity", 20, true));
        check(second.stage() == GOD_QUALIFIED && second.gravityAscensionTick() == -1);
        var notComplete = second.observe(proof("gravity", 30, false));
        check(notComplete.stage() == GOD_QUALIFIED);
        var otherFamily = notComplete.observe(proof("fire", 40, false));
        check(otherFamily.stage() == GOD_QUALIFIED);
        var ascended = otherFamily.observe(proof("gravity", 50, true));
        check(ascended.stage() == GRAVITY_ASCENSION_CERTIFIED && ascended.postAscensionVictories() == 0);
        var suspended = ascended.observe(proof("fire", 60, false));
        check(suspended.stage() == GRAVITY_ASCENSION_CERTIFIED);
        var beyond = suspended.observe(proof("gravity", 70, true));
        check(beyond.stage() == BEYOND_GOD && beyond.postAscensionVictories() == 1);
        rejects(() -> beyond.observe(proof("gravity", 70, true)));
        rejects(() -> beyond.observe(proof("gravity", 69, true)));
        rejects(() -> proof("sans", 80, false));
        rejects(() -> proof("fire", 80, true));
        rejects(() -> proof("gravity", -1, false));
        rejects(() -> new DivineProgression(2, 20, -1, -1, 0));
        rejects(() -> new DivineProgression(3, 30, 20, 20, 0));
        rejects(() -> new DivineProgression(2, 20, 20, -1, 1));
        rejects(() -> new DivineProgression(4, 40, 20, 40, 1));
        // Exercise different sequences of complete-authority and ordinary mastery wins.
        for (int mask = 0; mask < 1024; mask++) {
            var state = DivineProgression.EMPTY;
            int expectedAscension = -1, expectedBeyond = 0;
            for (int n = 1; n <= 10; n++) {
                boolean complete = (mask & (1 << (n - 1))) != 0;
                if (n >= 3 && complete) {
                    if (expectedAscension < 0) expectedAscension = n;
                    else expectedBeyond++;
                }
                state = state.observe(proof(complete ? "gravity" : "fire", n, complete));
                check(state.victories() == n && state.lastTick() == n);
                check(state.godTick() == (n < 2 ? -1 : 2));
                check(state.gravityAscensionTick() == expectedAscension && state.postAscensionVictories() == expectedBeyond);
                check(state.stage() == (n == 1 ? OMEGA_QUALIFIED : expectedBeyond > 0 ? BEYOND_GOD
                        : expectedAscension >= 0 ? GRAVITY_ASCENSION_CERTIFIED : GOD_QUALIFIED));
            }
        }
        var large = beyond;
        for (int n = 1; n <= 100_000; n++) large = large.observe(proof("gravity", 70L + n, true));
        check(large.postAscensionVictories() == 100_001 && large.godTick() == 20 && large.gravityAscensionTick() == 50);
        System.out.println("PASS: " + checks + " divine progression assertions (pure Java; no native rewards or encounters)");
    }
}
