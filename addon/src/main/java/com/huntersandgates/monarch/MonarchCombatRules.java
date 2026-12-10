package com.huntersandgates.monarch;

/** Bounded combat arithmetic; these values grant neither identity nor cast permission. */
public final class MonarchCombatRules {
    public static final int FROST_PULSES_TO_SHATTER = 3;
    public static final int FROST_TARGET_LIMIT = 8;
    public static final double IRON_MITIGATION = .65;
    private MonarchCombatRules() {}

    public static boolean shatters(int exposure, boolean burning) {
        return !burning && exposure >= FROST_PULSES_TO_SHATTER - 1;
    }

    public static int afterFrostHit(int exposure, boolean burning, boolean confirmed) {
        if (burning) return 0;
        if (!confirmed) return Math.clamp(exposure, 0, FROST_PULSES_TO_SHATTER - 1);
        return shatters(exposure, false) ? 0 : Math.clamp(exposure + 1, 0, FROST_PULSES_TO_SHATTER - 1);
    }

    public static float block(float incoming, double reserve) {
        if (!Float.isFinite(incoming) || incoming <= 0 || !Double.isFinite(reserve) || reserve <= 0) return 0;
        return (float) Math.min(reserve, incoming * IRON_MITIGATION);
    }
}
