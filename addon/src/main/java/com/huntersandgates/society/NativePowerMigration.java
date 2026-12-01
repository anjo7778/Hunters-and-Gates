package com.huntersandgates.society;

import com.huntersandgates.society.NpcGrowthProfile.HumanRank;
import java.util.Objects;

/** Temporary entity migration, consumed when normal native growth enrollment is ready. */
public record NativePowerMigration(NativePowerState powers, HumanRank previousPotential) {
    public NativePowerMigration {
        Objects.requireNonNull(powers, "powers");
    }

    /** Capture remaining duration once; pending saves already use the persistent overworld clock. */
    static long overworldDeadline(long deadline, long sourceNow, long overworldNow) {
        if (deadline < 0 || sourceNow < 0 || overworldNow < 0) {
            throw new IllegalArgumentException("Invalid legacy cooldown clock");
        }
        if (deadline <= sourceNow) return 0;
        long remaining = deadline - sourceNow;
        return overworldNow > Long.MAX_VALUE - remaining ? Long.MAX_VALUE : overworldNow + remaining;
    }
}
