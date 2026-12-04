package com.huntersandgates.evolution.time;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ManualWaitStateTest {
    private static ManualWaitState request(int ticks) {
        return ManualWaitState.start(42, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), 3, 800, ticks);
    }
    @Test void onlyDistinctCompletedNativeTicksReachTheFiniteTarget() {
        var state = request(3); var first = state.observe(801);
        assertEquals(1, first.reachedTicks()); assertSame(first, first.observe(801));
        var done = first.observe(802).observe(803);
        assertEquals(ManualWaitState.Status.COMPLETED, done.status());
        assertEquals(3, done.reachedTicks()); assertEquals(803, done.targetGameTime());
        assertSame(done, done.observe(804));
    }
    @Test void AYearAbsentCannotBecomeObservedTicks() {
        var state = request(1_200).observe(801);
        var missing = state.observe(801 + 365L * 86_400 * 20);
        assertEquals(ManualWaitState.Status.INTERRUPTED, missing.status());
        assertEquals(ManualWaitState.Reason.NATIVE_TIME_CHANGED, missing.reason());
        assertEquals(1, missing.reachedTicks());
    }
    @Test void AnInFlightTickIsRetainedWhenANewDependencyStopsTheRequest() {
        var state = request(3).observe(801);
        var stopped = state.stopAfterObservation(802, ManualWaitState.Reason.UNSAFE_WORLD);
        assertEquals(2, stopped.reachedTicks()); assertEquals(ManualWaitState.Status.INTERRUPTED, stopped.status());
        assertSame(stopped, stopped.observe(803));
        var lastTick = request(1).stopAfterObservation(801, ManualWaitState.Reason.UNSAFE_WORLD);
        assertEquals(1, lastTick.reachedTicks()); assertEquals(ManualWaitState.Status.INTERRUPTED, lastTick.status());
    }
    @Test void RestartAndCancellationNeverResumeOrRepeatBacklog() {
        var active = request(100).observe(801);
        var restarted = active.interrupt(ManualWaitState.Reason.SERVER_RESTART);
        assertEquals(active.id(), restarted.id()); assertEquals(active.reachedTicks(), restarted.reachedTicks());
        assertSame(restarted, restarted.observe(802)); assertSame(restarted, restarted.cancel());
        var cancelled = active.cancel(); assertEquals(ManualWaitState.Status.CANCELLED, cancelled.status());
        assertSame(cancelled, cancelled.observe(802));
    }
    @Test void TargetsAndStorageHaveFiniteValidatedRanges() {
        assertEquals(126_000, ManualWaitState.MAX_TICKS);
        assertThrows(IllegalArgumentException.class, () -> request(0));
        assertThrows(IllegalArgumentException.class, () -> request(126_001));
        assertThrows(ArithmeticException.class, () -> ManualWaitState.start(42, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), 0, Long.MAX_VALUE, 1));
        var state = request(10);
        assertThrows(IllegalArgumentException.class, () -> new ManualWaitState(state.worldSeed(), state.id(), state.owner(),
                state.calendarEpoch(), 0, 800, 10, 2, ManualWaitState.Status.COMPLETED, ManualWaitState.Reason.TARGET_REACHED));
    }
    @Test void MorningMeansTheNextDaylightBoundaryUsingSelectedPhaseDurations() {
        var selected = LivingTimeSettings.defaults();
        assertEquals(6, CalendarPosition.fromNativeDayTime(23_999).ticksUntilNext(CalendarPhase.DAYLIGHT, selected));
        assertEquals(27_000, CalendarPosition.fromNativeDayTime(18_000).ticksUntilNext(CalendarPhase.DAYLIGHT, selected));
        assertEquals(126_000, CalendarPosition.fromNativeDayTime(0).ticksUntilNext(CalendarPhase.DAYLIGHT, selected));
        var fraction = CalendarPosition.fromNativeTime(23_999, 0.75f);
        assertEquals(2, fraction.ticksUntilNext(CalendarPhase.DAYLIGHT, selected));
        assertEquals(CalendarPhase.DAYLIGHT, fraction.advance(2, selected).phase());
    }
}
