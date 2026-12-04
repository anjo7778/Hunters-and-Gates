package com.huntersandgates.evolution.time;

/** Exact controller evidence for one bounded burst. A same-size replacement still loses ownership. */
public record NativeSprintLease(long generation, long scheduled, long remaining) {
    public enum Observation { OWNED, FINISHED, LOST }
    public NativeSprintLease {
        if (generation < 0 || generation == Long.MAX_VALUE || scheduled < 1 || scheduled > ManualWaitServer.BURST_TICKS
                || remaining < 0 || remaining > scheduled) throw new IllegalArgumentException("Unsupported native sprint lease");
    }
    public Observation inspect(long currentGeneration, long currentScheduled, long currentRemaining, boolean sprinting) {
        if (remaining == 0 && !sprinting && currentScheduled == 0 && currentRemaining == 0 && currentGeneration == generation + 1)
            return Observation.FINISHED;
        if (sprinting && currentGeneration == generation && currentScheduled == scheduled
                && currentRemaining >= Math.max(0, remaining - 1) && currentRemaining <= remaining) return Observation.OWNED;
        return Observation.LOST;
    }
    public NativeSprintLease observed(long currentRemaining) { return new NativeSprintLease(generation, scheduled, currentRemaining); }
}
