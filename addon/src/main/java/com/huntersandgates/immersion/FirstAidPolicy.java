package com.huntersandgates.immersion;

/** Basic non-magical first aid tuning; does not alter the native injury/recovery clock. */
public final class FirstAidPolicy {
    public static final float MAX_HEAL = 2.0f;
    public static final int COMBAT_QUIET_TICKS = 200;
    private FirstAidPolicy() {}

    public static float amount(float health, float maximum) {
        if (!Float.isFinite(health) || !Float.isFinite(maximum) || health <= 0 || maximum <= health)
            return 0;
        return Math.min(MAX_HEAL, maximum - health);
    }

    public static boolean quiet(int age, int lastIncoming, int lastOutgoing) {
        if (age < 0 || lastIncoming > age || lastOutgoing > age) return false;
        // Native timestamps are initialized to zero when there is no recorded target.
        // Do not read a future or overflowed age as a completed recovery period.
        return (lastIncoming <= 0 || (long) age - lastIncoming >= COMBAT_QUIET_TICKS)
                && (lastOutgoing <= 0 || (long) age - lastOutgoing >= COMBAT_QUIET_TICKS);
    }
}
