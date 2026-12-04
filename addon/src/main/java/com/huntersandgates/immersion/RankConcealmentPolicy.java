package com.huntersandgates.immersion;

import java.util.UUID;
import com.huntersandgates.society.NpcGrowthProfile;

/**
 * Rare, deterministic voluntary deferral of the routine assessment.
 * Public disclosure is a separate setting. No actual rank or ceiling is changed.
 */
public final class RankConcealmentPolicy {
    public static final long MAX_DEFER_CYCLES = 28;
    private RankConcealmentPolicy() {}

    public static boolean prefersLowProfile(UUID identity, boolean canonical, boolean nativeStaff,
            boolean committed, int ambition, int discipline) {
        if (identity == null || canonical || nativeStaff || committed
                || ambition > 35 || discipline < 65) return false;
        // Stable small subset of already eligible low-profile personalities.
        return Math.floorMod(identity.hashCode(),16) == 0;
    }

    public static boolean suppresses(NpcGrowthProfile profile, boolean preference,
                                    long lastAssessment, long cycle) {
        return preference && profile != null && cycle >= lastAssessment && lastAssessment >= 0
                && cycle - lastAssessment < MAX_DEFER_CYCLES
                && profile.currentRank().ordinal() > profile.registeredRank().ordinal();
    }
}
