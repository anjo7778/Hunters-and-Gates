package com.huntersandgates.power;

import java.util.Objects;
import java.util.UUID;
import com.huntersandgates.platform.PowerCatalog;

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
        return assign(identity,worldSeed,PowerCatalog.get().awakeningFamilies());
    }
    public static PowerFamily assign(UUID identity,long worldSeed,java.util.List<PowerCatalog.Family> families){
        Objects.requireNonNull(identity, "identity");
        if(families.isEmpty())throw new IllegalArgumentException("An eligible awakening pool is required");
        long mixed = mix64(worldSeed ^ identity.getMostSignificantBits());
        mixed = mix64(mixed ^ identity.getLeastSignificantBits());
        int total=families.stream().mapToInt(PowerCatalog.Family::weight).sum();
        int ticket=(int)Long.remainderUnsigned(mixed,total);
        for(var family:families){
            if(ticket<family.weight())return PowerFamily.fromId(family.id()).orElseThrow();
            ticket-=family.weight();
        }
        throw new IllegalStateException("Invalid awakening distribution");
    }

    // Fixed SplitMix64 finalizer: stable across JDK versions and server restarts.
    private static long mix64(long value) {
        value = (value ^ (value >>> 30)) * 0xbf58476d1ce4e5b9L;
        value = (value ^ (value >>> 27)) * 0x94d049bb133111ebL;
        return value ^ (value >>> 31);
    }
}
