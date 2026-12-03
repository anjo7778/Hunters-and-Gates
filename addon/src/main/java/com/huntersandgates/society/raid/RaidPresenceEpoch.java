package com.huntersandgates.society.raid;

/** A monotonic physical-observation watermark, never a raid result or resource. */
public final class RaidPresenceEpoch {
    public static final long INVALID = -1;
    private RaidPresenceEpoch() {}

    /** Exhaustion and unrecognized saved evidence cannot authorize abstract combat. */
    public static boolean usable(long epoch) { return epoch >= 0 && epoch < Long.MAX_VALUE; }

    /** A real physical observation consumes the old watermark even in the same tick. */
    public static long observed(long previous) {
        if (previous < 0) return INVALID;
        return previous == Long.MAX_VALUE ? previous : previous + 1;
    }

    /** Replacement of the same registered identity must never erase stronger evidence. */
    public static long merge(long saved, long replacement) {
        return saved < 0 || replacement < 0 ? INVALID : Math.max(saved, replacement);
    }

    public static boolean unchanged(long captured, long current) {
        return usable(captured) && usable(current) && captured == current;
    }
}
