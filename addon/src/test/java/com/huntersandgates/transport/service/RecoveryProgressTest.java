package com.huntersandgates.transport.service;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class RecoveryProgressTest {
    @Test void blockedSamplesConsumeTimeWithoutBackdatingTravelOnReopen() {
        var paused = RecoveryProgress.sample(3, 20, 10, 90, false);
        assertEquals(new RecoveryProgress(3, 90), paused);
        assertEquals(new RecoveryProgress(4, 91),
                RecoveryProgress.sample(paused.elapsed(), 20, paused.last(), 91, true));
    }
    @Test void repeatedOrRegressedClockCannotCreateTravel() {
        assertEquals(new RecoveryProgress(3, 90), RecoveryProgress.sample(3, 20, 90, 90, true));
        assertEquals(new RecoveryProgress(3, 90), RecoveryProgress.sample(3, 20, 90, 89, true));
    }
    @Test void completionIsBoundedEvenAtMaximumClock() {
        assertEquals(new RecoveryProgress(20, Long.MAX_VALUE),
                RecoveryProgress.sample(19, 20, 90, Long.MAX_VALUE, true));
        assertEquals(new RecoveryProgress(20, 91), RecoveryProgress.sample(20, 20, 90, 91, false));
        assertThrows(IllegalArgumentException.class, () -> RecoveryProgress.sample(21, 20, 90, 91, true));
    }
}
