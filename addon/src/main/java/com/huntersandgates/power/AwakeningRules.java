package com.huntersandgates.power;

import java.util.Objects;
import java.util.UUID;

/**
 * First-assignment rules only. The caller must persist the assigned identifier and use the saved
 * value thereafter; reevaluation, relogging, and future balance changes must not reroll a hunter.
 */
public final class AwakeningRules {
    public static final int ASSIGNMENT_VERSION = 1;

    private AwakeningRules() {
    }

    /**
     * Produces a reproducible initial family, with weights Sans 1, Lightning 4, Spirit Arsenal 3,
     * and Kinetic 4. Uses no shared RNG state and deliberately does not depend on enum ordinals.
     * These are family frequencies, not rank or potential probabilities.
     */
    public static PowerFamily assign(UUID identity, long worldSeed) {
        Objects.requireNonNull(identity, "identity");
        long mixed = mix64(worldSeed ^ identity.getMostSignificantBits());
        mixed = mix64(mixed ^ identity.getLeastSignificantBits());
        int ticket = (int) Long.remainderUnsigned(mixed, 12);
        if (ticket < 1) {
            return PowerFamily.SANS;
        }
        if (ticket < 5) {
            return PowerFamily.LIGHTNING;
        }
        if (ticket < 8) {
            return PowerFamily.SPIRIT_ARSENAL;
        }
        return PowerFamily.KINETIC;
    }

    // Fixed SplitMix64 finalizer: stable across JDK versions and server restarts.
    private static long mix64(long value) {
        value = (value ^ (value >>> 30)) * 0xbf58476d1ce4e5b9L;
        value = (value ^ (value >>> 27)) * 0x94d049bb133111ebL;
        return value ^ (value >>> 31);
    }
}
