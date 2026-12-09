package com.huntersandgates.monarch;

/** Finite geometry and combat arithmetic; none of these values grants a cast or certificate. */
public final class MonarchFrostRules {
    public static final int MAX_GUARDIANS = 1;
    public static final int MAX_PILLARS = 3;
    public static final int GUARDIAN_HEALTH = 32;
    public static final int PILLAR_HEALTH = 16;
    public static final int ATTACK_INTERVAL = 20;
    public static final int TARGET_INTERVAL = 10;
    public static final double GUARDIAN_RANGE = 12;
    public static final double GUARDIAN_LEASH = 16;
    public static final double BASTION_LEASH = 12;
    public static final double PROTECTED_RADIUS = 7;
    public static final double GUARDIAN_DAMAGE = 3;
    private MonarchFrostRules() {}

    /** A breakable wall can absorb part of a crossing hit, never erase arbitrary damage. */
    public static float intercept(float incoming, float availableHealth) {
        if (!Float.isFinite(incoming) || incoming <= 0 || !Float.isFinite(availableHealth) || availableHealth <= 0) return 0;
        return Math.min(availableHealth, Math.min(8, incoming * .75f));
    }

    /** Clamp the claim to health actually spent by the native damage owner. */
    public static float confirmed(float quoted, float before, float after) {
        if (!Float.isFinite(quoted) || quoted <= 0 || !Float.isFinite(before) || !Float.isFinite(after)) return 0;
        return Math.max(0, Math.min(quoted, before - after));
    }
}
