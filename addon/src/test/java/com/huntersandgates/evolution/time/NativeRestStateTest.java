package com.huntersandgates.evolution.time;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NativeRestStateTest {
    private static ManualWaitState start(ManualWaitActivity activity, int ticks) {
        return ManualWaitState.start(42, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), 3, 800, ticks, activity);
    }
    @Test void observedMorningWakeConservesItsPrefixAndDoesNotInventTheRemainingNight() {
        var state = start(ManualWaitActivity.sleeping(123), 1_200).observe(801);
        var woke = state.completeNativeActivity(802, ManualWaitState.Reason.NATIVE_MORNING_WAKE);
        assertEquals(ManualWaitState.Status.COMPLETED, woke.status());
        assertEquals(2, woke.reachedTicks()); assertEquals(1_200, woke.requestedTicks());
        assertEquals(123, woke.activity().bedPosition());
        assertSame(woke, woke.observe(1_000)); assertSame(woke, woke.cancel());
    }
    @Test void nativeActivitySuccessCannotBeBorrowedByAnotherActivityOrSkipElapsedTicks() {
        var sleep = start(ManualWaitActivity.sleeping(123), 100);
        assertThrows(IllegalArgumentException.class, () -> sleep.completeNativeActivity(800, ManualWaitState.Reason.NATIVE_MORNING_WAKE));
        assertEquals(ManualWaitState.Reason.NATIVE_TIME_CHANGED,
                sleep.completeNativeActivity(900, ManualWaitState.Reason.NATIVE_MORNING_WAKE).reason());
        var wait = start(ManualWaitActivity.waiting(), 100);
        assertThrows(IllegalArgumentException.class, () -> wait.completeNativeActivity(801, ManualWaitState.Reason.NATIVE_MORNING_WAKE));
        var rest = start(ManualWaitActivity.resting(20), 100);
        assertThrows(IllegalArgumentException.class, () -> rest.completeNativeActivity(801, ManualWaitState.Reason.NATIVE_FOOD_RECOVERED));
        assertThrows(IllegalArgumentException.class, () -> rest.observeActivity(801, 1, ManualWaitState.Reason.NATIVE_MORNING_WAKE));
    }
    @Test void recoveryHasDistinctFullHealthAndExhaustedTimeLimitOutcomes() {
        var rest = start(ManualWaitActivity.resting(20), 2).observeActivity(801, 0.5f, ManualWaitState.Reason.NONE);
        var full = rest.observeActivity(802, 0.5f, ManualWaitState.Reason.NATIVE_FOOD_RECOVERED);
        assertEquals(ManualWaitState.Status.COMPLETED, full.status());
        assertEquals(1, full.activity().nativeFoodHealing()); assertEquals(2, full.reachedTicks());
        var limited = rest.observe(802);
        assertEquals(ManualWaitState.Status.INTERRUPTED, limited.status());
        assertEquals(ManualWaitState.Reason.TIME_LIMIT_REACHED, limited.reason());
        assertEquals(0.5f, limited.activity().nativeFoodHealing());
        assertSame(limited, limited.completeNativeActivity(803, ManualWaitState.Reason.NATIVE_FOOD_RECOVERED));
    }
    @Test void cancellationBedLossAndRestartPreserveOnlyTheirObservedActivityWork() {
        var sleep = start(ManualWaitActivity.sleeping(-10), 100).observe(801);
        var left = sleep.stopAfterObservation(802, ManualWaitState.Reason.UNSAFE_WORLD);
        assertEquals(2, left.reachedTicks()); assertEquals(ManualWaitState.Status.INTERRUPTED, left.status());
        var rest = start(ManualWaitActivity.resting(20), 100).observeActivity(801, 1, ManualWaitState.Reason.NONE);
        for (var reason : new ManualWaitState.Reason[]{ManualWaitState.Reason.SERVER_RESTART, ManualWaitState.Reason.RECOVERY_RESOURCES_CHANGED}) {
            var stopped = rest.interrupt(reason);
            assertEquals(rest.activity(), stopped.activity()); assertEquals(1, stopped.reachedTicks());
            assertSame(stopped, stopped.observe(802)); assertSame(stopped, stopped.observeActivity(802, 3, ManualWaitState.Reason.NONE));
        }
        assertEquals(rest.activity(), rest.cancel().activity());
    }
    @Test void recoveryEvidenceCannotContainSyntheticPriorCreditOrNonfiniteHealth() {
        assertThrows(IllegalArgumentException.class, () -> start(ManualWaitActivity.resting(20).healed(1), 100));
        for (float invalid : new float[]{Float.NaN, Float.POSITIVE_INFINITY, 0, -1, -0.0f})
            assertThrows(IllegalArgumentException.class, () -> ManualWaitActivity.resting(invalid));
        for (float invalid : new float[]{Float.NaN, Float.POSITIVE_INFINITY, 0, -1})
            assertThrows(IllegalArgumentException.class, () -> ManualWaitActivity.resting(20).healed(invalid));
        assertThrows(IllegalArgumentException.class, () -> ManualWaitActivity.sleeping(1).healed(1));
    }
}
