package com.huntersandgates.evolution.time;

import java.util.Objects;

/** Bounded activity evidence attached to the existing native-tick receipt, never a second clock or a health owner. */
public record ManualWaitActivity(Kind kind, long bedPosition, float healthTarget, float nativeFoodHealing) {
    public enum Kind { WAIT, SLEEP, REST }
    private static final ManualWaitActivity WAIT = new ManualWaitActivity(Kind.WAIT, 0, 0, 0);
    public ManualWaitActivity {
        Objects.requireNonNull(kind);
        if (!Float.isFinite(healthTarget) || !Float.isFinite(nativeFoodHealing)
                || healthTarget < 0 || nativeFoodHealing < 0
                || Float.floatToIntBits(healthTarget) == Integer.MIN_VALUE
                || Float.floatToIntBits(nativeFoodHealing) == Integer.MIN_VALUE)
            throw new IllegalArgumentException("Invalid native recovery observation");
        if (kind != Kind.SLEEP && bedPosition != 0
                || kind == Kind.REST && healthTarget <= 0
                || kind != Kind.REST && (healthTarget != 0 || nativeFoodHealing != 0))
            throw new IllegalArgumentException("Activity evidence belongs to another native owner");
    }
    public static ManualWaitActivity waiting() { return WAIT; }
    public static ManualWaitActivity sleeping(long originalBedPosition) {
        return new ManualWaitActivity(Kind.SLEEP, originalBedPosition, 0, 0);
    }
    public static ManualWaitActivity resting(float originalMaximumHealth) {
        return new ManualWaitActivity(Kind.REST, 0, originalMaximumHealth, 0);
    }
    public ManualWaitActivity healed(float observedNativeIncrease) {
        if (kind != Kind.REST || !Float.isFinite(observedNativeIncrease) || observedNativeIncrease <= 0)
            throw new IllegalArgumentException("A positive original food-regeneration outcome is required");
        return new ManualWaitActivity(kind, bedPosition, healthTarget, nativeFoodHealing + observedNativeIncrease);
    }
}
