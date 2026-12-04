package com.huntersandgates.equipment;

/** One earned ward milestone per distinct authenticated activation revision. */
public record AegisEvolution(long guardedActivations, long lastRevision) {
    public static final AegisEvolution EMPTY = new AegisEvolution(0, 0);
    public static final float MIN_ABSORBED_DAMAGE = 2F;
    public static final int BASE_DURATION = 200;

    public enum Stage { DORMANT, TEMPERED, AWAKENED, RESONANT }

    public AegisEvolution {
        if (guardedActivations < 0 || lastRevision < 0 || guardedActivations > lastRevision
                || (guardedActivations == 0) != (lastRevision == 0))
            throw new IllegalArgumentException("Invalid Aegis evolution history");
    }

    /** Called only after the original ward owner verifies a real absorbed hostile attack. */
    public AegisEvolution observe(long activationRevision, float absorbedDamage) {
        if (activationRevision <= lastRevision || !Float.isFinite(absorbedDamage)
                || absorbedDamage < MIN_ABSORBED_DAMAGE) return this;
        return new AegisEvolution(Math.addExact(guardedActivations, 1), activationRevision);
    }

    public Stage stage() {
        if (guardedActivations >= 50) return Stage.RESONANT;
        if (guardedActivations >= 20) return Stage.AWAKENED;
        if (guardedActivations >= 5) return Stage.TEMPERED;
        return Stage.DORMANT;
    }

    /** Duration only: no extra hearts, cooldown reduction or free activation. */
    public int durationTicks(boolean enabled) {
        if (!enabled) return BASE_DURATION;
        return switch (stage()) {
            case DORMANT -> BASE_DURATION;
            case TEMPERED -> 240;
            case AWAKENED -> 300;
            case RESONANT -> 400;
        };
    }
}
