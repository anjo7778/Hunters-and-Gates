package com.huntersandgates.evolution.time;

/** Read-only ownership evidence from the pinned native sprint controller. */
public interface NativeSprintControl {
    long hg$sprintGeneration();
    long hg$scheduledSprintTicks();
    long hg$remainingSprintTicks();
}
