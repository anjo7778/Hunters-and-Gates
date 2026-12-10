package com.huntersandgates.families.destruction;

/** Finite, telegraphed breath geometry independent of player or opponent levels. */
public final class DestructionBreathRules {
    public static final int CHARGE = 24, INTERVAL = 20, VOLLEYS = 3, LIFETIME = 80;
    public static final double RANGE = 24, COSINE = .82;
    private DestructionBreathRules() {}

    public static boolean fires(int age) {
        return age >= CHARGE && age < CHARGE + VOLLEYS * INTERVAL && (age - CHARGE) % INTERVAL == 0;
    }

    /** Dot is the displacement projected onto the cast's fixed unit direction. */
    public static boolean covered(double distanceSquared, double dot) {
        return Double.isFinite(distanceSquared) && Double.isFinite(dot)
                && distanceSquared > .0001 && distanceSquared <= RANGE * RANGE
                && dot > 0 && dot * dot >= distanceSquared * COSINE * COSINE;
    }
}
