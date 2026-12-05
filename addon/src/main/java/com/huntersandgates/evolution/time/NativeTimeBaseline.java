package com.huntersandgates.evolution.time;

/** The pre-existing NeoForge solar rate, retained for an explicit disable or loss of ownership. */
public record NativeTimeBaseline(float rate, float fraction) {
    public NativeTimeBaseline {
        if (!Float.isFinite(rate) || rate == 0 || !Float.isFinite(fraction) || fraction < 0 || fraction >= 1)
            throw new IllegalArgumentException("Unsupported native solar rate or fraction");
    }
    public static NativeTimeBaseline vanilla() { return new NativeTimeBaseline(-1, 0); }
}
