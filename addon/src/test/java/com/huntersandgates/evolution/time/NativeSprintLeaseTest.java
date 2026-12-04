package com.huntersandgates.evolution.time;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NativeSprintLeaseTest {
    @Test void OneRealControllerDecrementCanBeObservedBeforeAndAfterTheSameTick() {
        var lease = new NativeSprintLease(12, 20, 20);
        assertEquals(NativeSprintLease.Observation.OWNED, lease.inspect(12, 20, 19, true));
        var next = lease.observed(19);
        assertEquals(NativeSprintLease.Observation.OWNED, next.inspect(12, 20, 19, true));
        assertEquals(NativeSprintLease.Observation.OWNED, next.inspect(12, 20, 18, true));
        assertEquals(NativeSprintLease.Observation.LOST, next.inspect(12, 20, 17, true));
    }
    @Test void EvenASameSizeExternalReplacementLosesOwnership() {
        var lease = new NativeSprintLease(12, 20, 20);
        assertEquals(NativeSprintLease.Observation.LOST, lease.inspect(14, 20, 20, true));
        assertEquals(NativeSprintLease.Observation.LOST, lease.inspect(12, 19, 19, true));
        assertEquals(NativeSprintLease.Observation.LOST, lease.inspect(12, 20, 21, true));
    }
    @Test void NativeFinishIsRecognizedOnlyAfterTheLastRealSprintTick() {
        var last = new NativeSprintLease(12, 20, 0);
        assertEquals(NativeSprintLease.Observation.OWNED, last.inspect(12, 20, 0, true));
        assertEquals(NativeSprintLease.Observation.FINISHED, last.inspect(13, 0, 0, false));
        assertEquals(NativeSprintLease.Observation.LOST, last.inspect(14, 0, 0, false));
        assertEquals(NativeSprintLease.Observation.LOST, new NativeSprintLease(12, 20, 1).inspect(13, 0, 0, false));
    }
    @Test void BurstAndGenerationLimitsCannotWrapIntoAnotherLease() {
        assertThrows(IllegalArgumentException.class, () -> new NativeSprintLease(-1, 20, 20));
        assertThrows(IllegalArgumentException.class, () -> new NativeSprintLease(Long.MAX_VALUE, 20, 20));
        assertThrows(IllegalArgumentException.class, () -> new NativeSprintLease(0, 21, 21));
        assertThrows(IllegalArgumentException.class, () -> new NativeSprintLease(0, 20, 21));
    }
}
