package com.huntersandgates.immersion;

import java.util.UUID;

/** Rare fictional intolerance, determined once from the original adult identity. */
public final class SlumberPolicy {
    private SlumberPolicy() {}

    public static boolean susceptible(UUID identity) {
        if (identity == null) return false;
        long bits = identity.getMostSignificantBits()
                ^ Long.rotateLeft(identity.getLeastSignificantBits(), 23)
                ^ 0x61f3d7b829ce415aL;
        bits = (bits ^ (bits >>> 30)) * 0xbf58476d1ce4e5b9L;
        bits = (bits ^ (bits >>> 27)) * 0x94d049bb133111ebL;
        bits ^= bits >>> 31;
        return (bits & 511L) == 0;
    }

    /** Native society days and actual elapsed world days are different clocks. */
    public static boolean recentWitness(long enabledWorldDay, long witnessedWorldDay, long worldDay) {
        return enabledWorldDay >= 0 && witnessedWorldDay >= enabledWorldDay
                && worldDay >= witnessedWorldDay && worldDay - witnessedWorldDay <= 1;
    }
}
