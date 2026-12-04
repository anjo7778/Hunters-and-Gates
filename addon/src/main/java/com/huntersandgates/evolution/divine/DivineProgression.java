package com.huntersandgates.evolution.divine;

import java.util.Objects;

/** Derived from distinct authenticated native encounter receipts; never a combat, XP or item owner. */
public record DivineProgression(long victories, long lastTick, long godTick, long gravityAscensionTick,
                                long postAscensionVictories) {
    public enum Stage { NONE, OMEGA_QUALIFIED, GOD_QUALIFIED, GRAVITY_ASCENSION_CERTIFIED, BEYOND_GOD }
    public static final DivineProgression EMPTY = new DivineProgression(0, -1, -1, -1, 0);

    /** The owning native receipt transaction validates the actor, family and encounter before admitting this proof. */
    public record Proof(String family, long tick, boolean completeGravityAuthority) {
        public Proof {
            Objects.requireNonNull(family);
            if (!family.matches("[a-z][a-z0-9_]{0,79}") || family.equals("sans") || tick < 0
                    || completeGravityAuthority && !family.equals("gravity"))
                throw new IllegalArgumentException("Invalid divine trial proof");
        }
    }

    public DivineProgression {
        if (victories < 0 || postAscensionVictories < 0 || lastTick < -1 || godTick < -1 || gravityAscensionTick < -1
                || (victories == 0) != (lastTick == -1) || (victories < 2) != (godTick == -1)
                || godTick > lastTick || gravityAscensionTick > lastTick
                || gravityAscensionTick >= 0 && (victories < 3 || gravityAscensionTick <= godTick)
                || gravityAscensionTick < 0 && postAscensionVictories != 0
                || postAscensionVictories > Math.max(0, victories - 3)
                || postAscensionVictories > 0 && gravityAscensionTick == lastTick)
            throw new IllegalArgumentException("Inconsistent divine progression");
    }

    /** The ledger owns distinct instance identities and calls this in strictly increasing event order. */
    public DivineProgression observe(Proof proof) {
        Objects.requireNonNull(proof);
        if (proof.tick() <= lastTick) throw new IllegalArgumentException("Replayed or unordered divine trial");
        long count = Math.addExact(victories, 1);
        long god = count == 2 ? proof.tick() : godTick;
        long ascension = gravityAscensionTick, beyond = postAscensionVictories;
        // Neither the first nor the qualifying second victory can also certify Ascension.
        if (godTick >= 0 && proof.completeGravityAuthority()) {
            if (ascension < 0) ascension = proof.tick();
            else beyond = Math.addExact(beyond, 1);
        }
        return new DivineProgression(count, proof.tick(), god, ascension, beyond);
    }

    public Stage stage() {
        if (postAscensionVictories > 0) return Stage.BEYOND_GOD;
        if (gravityAscensionTick >= 0) return Stage.GRAVITY_ASCENSION_CERTIFIED;
        if (godTick >= 0) return Stage.GOD_QUALIFIED;
        return victories == 1 ? Stage.OMEGA_QUALIFIED : Stage.NONE;
    }
}
