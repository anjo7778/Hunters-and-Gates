package com.huntersandgates.families.sans;

/** Bounded, dependency-free policy for the two new paid techniques. */
public final class SansAdvancedTechniqueRules {
    public static final String RECONSTRUCTION = "sans_skeletal_reconstruction";
    public static final String DOMINION = "sans_soul_dominion";
    public static final int RECONSTRUCTION_TICKS = 24;
    public static final int DOMINION_DURATION = 120, DOMINION_PULSE = 10, DOMINION_TARGETS = 8;
    public static final double DOMINION_RADIUS = 8;
    private SansAdvancedTechniqueRules() {}

    /** A completed native cast heals no more than 30% of current max HP, never revives. */
    public static float reconstruction(float health, float maximum) {
        if (!Float.isFinite(health) || !Float.isFinite(maximum) || health <= 0 || maximum <= health) return 0;
        return Math.min(maximum - health, maximum * .30f);
    }
    public enum Channel { WAIT, COMPLETE, INTERRUPT }
    /** Count only consecutive server ticks in the same paid source; skipped or reversed clocks fail closed. */
    public static Channel channel(long start, long previous, long now, boolean valid, boolean interrupted,
                                  double distanceSquared, float health, float previousHealth) {
        if (!valid || interrupted || start < 0 || previous < start || now < previous
                || now - previous > 1 || now - start > RECONSTRUCTION_TICKS
                || !Double.isFinite(distanceSquared) || distanceSquared < 0 || distanceSquared > .25
                || !Float.isFinite(health) || !Float.isFinite(previousHealth) || health <= 0 || health < previousHealth)
            return Channel.INTERRUPT;
        return now - start == RECONSTRUCTION_TICKS ? Channel.COMPLETE : Channel.WAIT;
    }
    /** Native knockback resistance scales down the field, with a full-resistance target unaffected. */
    public static double slow(double resistance) {
        return Double.isFinite(resistance) ? .65 * (1 - Math.clamp(resistance, 0, 1)) : 0;
    }
    /** Preserve falling velocity; limit upward velocity proportionally, not an absolute freeze. */
    public static double vertical(double velocity, double resistance) {
        if (!Double.isFinite(velocity) || velocity <= 0) return velocity;
        return velocity * (1 - slow(resistance));
    }
}
