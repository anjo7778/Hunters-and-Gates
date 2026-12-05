package com.huntersandgates.evolution.time;

/** Ownership evidence and a presentation-only marker for an actual admitted wait's native burst. */
public interface NativeSprintControl {
    long hg$sprintGeneration();
    long hg$scheduledSprintTicks();
    long hg$remainingSprintTicks();
    boolean hg$quietOwnedBurst(NativeSprintLease owned);
}
