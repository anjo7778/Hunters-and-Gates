package com.huntersandgates.families.sans;

import java.util.Optional;

/** Pure elapsed-time policy; actual WoM keys must be validated by the native adapter. */
public final class OsteoforgeDormantRules {
    public static final int MAX_TIMER = 72000, MAX_STACK = 1024;
    public record MoonlessWindow(int remainingTicks, int lunarStack) {}
    private OsteoforgeDormantRules() {}
    public static long elapsed(long captured, long now) {
        return captured < 0 || now < captured ? -1 : now - captured;
    }
    public static int remaining(int ticks, long elapsed) {
        if (ticks < 0 || elapsed < 0) throw new IllegalArgumentException("Invalid elapsed clock");
        return elapsed >= ticks ? 0 : ticks - (int) elapsed;
    }
    /** Candidate countdown semantics from the reviewed Moonless timer contract.
     * Zero elapsed preserves the exact captured state, including a pending reset. */
    public static Optional<MoonlessWindow> moonless(int timer, int stack, long elapsed) {
        if (timer < 0 || timer > MAX_TIMER || stack < 0 || stack > MAX_STACK || elapsed < 0)
            return Optional.empty();
        if (elapsed == 0) return Optional.of(new MoonlessWindow(timer, stack));
        int left = remaining(timer, elapsed);
        return Optional.of(new MoonlessWindow(left, left == 0 ? 0 : stack));
    }
}
