package com.huntersandgates.families.sans;

import static com.huntersandgates.families.sans.OsteoforgeDormantRules.*;

public final class OsteoforgeDormantRulesChecks {
    private static int checks;
    private static void check(boolean condition) {
        if (!condition) throw new AssertionError("Check " + checks);
        checks++;
    }
    public static void main(String[] args) {
        for (int timer = 0; timer <= 240; timer++) {
            for (int stack = 0; stack <= 12; stack++) {
                int nativeTimer = timer, nativeStack = stack;
                for (int ticks = 0; ticks <= 260; ticks++) {
                    var aged = moonless(timer, stack, ticks).orElseThrow();
                    check(aged.remainingTicks() == nativeTimer);
                    check(aged.lunarStack() == nativeStack);
                    check(aged.lunarStack() <= stack && aged.remainingTicks() <= timer);
                    check(remaining(timer, ticks) == Math.max(0, timer - ticks));
                    // Independent tick-order oracle transcribed from the pinned
                    // LunarEclipseSkill.updateContainer bytecode, not the closed
                    // form used by the production projection.
                    if (nativeStack > 0) {
                        if (nativeTimer > 0) nativeTimer--;
                        else nativeStack = 0;
                    } else nativeTimer = 0;
                }
            }
        }
        check(moonless(5, 2, 4).orElseThrow().equals(new MoonlessWindow(1, 2)));
        check(moonless(5, 2, 5).orElseThrow().equals(new MoonlessWindow(0, 2)));
        check(moonless(5, 2, 6).orElseThrow().equals(new MoonlessWindow(0, 0)));
        check(moonless(0, 2, 0).orElseThrow().equals(new MoonlessWindow(0, 2)));
        check(moonless(0, 2, 1).orElseThrow().equals(new MoonlessWindow(0, 0)));
        check(moonless(5, 0, 0).orElseThrow().equals(new MoonlessWindow(5, 0)));
        check(moonless(5, 0, 1).orElseThrow().equals(new MoonlessWindow(0, 0)));
        check(elapsed(0, Long.MAX_VALUE) == Long.MAX_VALUE);
        check(elapsed(Long.MAX_VALUE, Long.MAX_VALUE) == 0);
        check(elapsed(-1, 0) == -1 && elapsed(2, 1) == -1);
        check(moonless(100, 3, Long.MAX_VALUE).orElseThrow().equals(new MoonlessWindow(0, 0)));
        check(moonless(-1, 1, 0).isEmpty());
        check(moonless(1, -1, 0).isEmpty());
        check(moonless(MAX_TIMER + 1, 1, 0).isEmpty());
        check(moonless(1, MAX_STACK + 1, 0).isEmpty());
        check(moonless(1, 1, -1).isEmpty());
        System.out.println("Osteoforge elapsed-state policy: " + checks + " checks passed");
    }
}
