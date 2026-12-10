package com.huntersandgates.evolution.time;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LivingTimeStateTest {
    private static final UUID FIRST = UUID.fromString("9655d34d-d4e1-4fa5-9bec-d755d2120edb");
    private static final UUID SECOND = UUID.fromString("75fb4140-53b9-4647-b166-ed494e75c7c5");
    private static final UUID THIRD = UUID.fromString("fa88d8c2-7c1e-4d9f-b70e-5ec03aba67bd");
    private static LivingTimeState inactive() { return LivingTimeState.create(42, 100, 6000, FIRST); }
    private static LivingTimeState active() { return inactive().configure(0, LivingTimeSettings.defaults().withEnabled(true), 100, 6000, SECOND); }
    private static LivingTimeState tick(LivingTimeState state) {
        var result = state.tick(state.lastGameTime(), state.lastDayTime(), true,
                state.lastGameTime() + 1, state.lastDayTime() + 1, true);
        assertEquals(LivingTimeState.PauseReason.NONE, result.state().pauseReason());
        assertTrue(result.dayTimeToSet().isPresent());
        return result.state();
    }

    @Test void runtimeStartsDisabledAndNoObservedGapAwardsCalendarTime() {
        var state = inactive();
        assertFalse(state.settings().enabled()); assertEquals(0, state.settingsRevision());
        var result = state.tick(100, 6000, true, 100 + 365L * 86400 * 20, 9000000, true);
        assertSame(state, result.state()); assertTrue(result.dayTimeToSet().isEmpty());
    }

    @Test void enablingMigratesOnlyTheCurrentNativePositionIntoANewEpoch() {
        var state = inactive().configure(0, LivingTimeSettings.defaults().withEnabled(true), 50000, 51000, SECOND);
        assertEquals(SECOND, state.epoch()); assertEquals(51000, state.position().nativeDayTime());
        assertEquals(50000, state.lastGameTime()); assertEquals(1, state.settingsRevision());
    }

    @Test void completedTicksAdvanceTheFractionWithoutChangingElapsedNativeTime() {
        var state = active();
        for (int i = 0; i < 5; i++) state = tick(state);
        assertEquals(105, state.lastGameTime()); assertEquals(6000, state.lastDayTime());
        state = tick(state);
        assertEquals(106, state.lastGameTime()); assertEquals(6001, state.lastDayTime());
        assertEquals(1, state.settingsRevision());
    }

    @Test void zeroProgressAndDisabledDaylightCycleFreezeOnlyTheSolarClock() {
        var state = active();
        assertSame(state, state.tick(100, 6000, true, 100, 6000, true).state());
        var frozen = state.tick(100, 6000, false, 101, 6000, false);
        assertEquals(state.position(), frozen.state().position()); assertEquals(101, frozen.state().lastGameTime());
        assertTrue(frozen.dayTimeToSet().isEmpty());
        assertNotEquals(state.position(), tick(frozen.state()).position());
    }

    @Test void sleepAndTimeCommandsPauseWithoutCompletingTheMissingInterval() {
        var state = active();
        var sleep = state.tick(100, 6000, true, 101, 24000, true);
        assertEquals(LivingTimeState.PauseReason.EXTERNAL_TIME_CHANGE, sleep.state().pauseReason());
        assertEquals(state.position(), sleep.state().position()); assertTrue(sleep.dayTimeToSet().isEmpty());
        var betweenTicks = state.tick(100, 1000, true, 101, 1001, true);
        assertEquals(LivingTimeState.PauseReason.EXTERNAL_TIME_CHANGE, betweenTicks.state().pauseReason());
        assertEquals(state.position(), betweenTicks.state().position());
    }

    @Test void missingTicksRuleRacesAndReplayedCallbacksNeverManufactureProgress() {
        var state = active();
        assertEquals(LivingTimeState.PauseReason.GAME_TIME_DISCONTINUITY,
                state.tick(100, 6000, true, 200, 6100, true).state().pauseReason());
        assertEquals(LivingTimeState.PauseReason.DAYLIGHT_RULE_CHANGED_DURING_TICK,
                state.tick(100, 6000, true, 101, 6001, false).state().pauseReason());
        var one = tick(state);
        var replay = one.tick(100, 6000, true, 101, 6001, true);
        assertEquals(one.position(), replay.state().position()); assertTrue(replay.dayTimeToSet().isEmpty());
    }

    @Test void liveSettingsEditPreservesExactPositionAndRejectsStaleEdits() {
        var state = tick(active());
        var settings = new LivingTimeSettings(true, 20, 15, 3, 7);
        var changed = state.configure(1, settings, state.lastGameTime(), state.lastDayTime(), THIRD);
        assertEquals(state.position(), changed.position()); assertEquals(state.epoch(), changed.epoch());
        assertEquals(2, changed.settingsRevision());
        assertThrows(IllegalStateException.class, () -> changed.configure(1, LivingTimeSettings.defaults(), 101, 6000, FIRST));
        assertThrows(IllegalStateException.class, () -> state.configure(1, settings, 102, 6001, THIRD));
    }

    @Test void externalTimelineMustBeExplicitlyDisabledAndReanchored() {
        var paused = active().pause(LivingTimeState.PauseReason.EXTERNAL_TIME_CHANGE);
        assertThrows(IllegalStateException.class, () -> paused.configure(1, new LivingTimeSettings(true, 61, 35, 5, 5), 101, 24000, THIRD));
        var disabled = paused.configure(1, paused.settings().withEnabled(false), 101, 24000, THIRD);
        assertFalse(disabled.settings().enabled()); assertEquals(paused.position(), disabled.position());
        var resumed = disabled.configure(2, disabled.settings().withEnabled(true), 105, 24004, THIRD);
        assertEquals(THIRD, resumed.epoch()); assertEquals(24004, resumed.position().nativeDayTime());
        assertEquals(3, resumed.settingsRevision()); assertEquals(LivingTimeState.PauseReason.NONE, resumed.pauseReason());
    }

    @Test void invalidSavedAnchorsAndRevisionExhaustionAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new LivingTimeState(42, FIRST, 0,
                LivingTimeSettings.defaults().withEnabled(true), CalendarPosition.fromNativeDayTime(6000), 100, 6001,
                LivingTimeState.PauseReason.NONE, new EcologyDayAnchor(0, 100, 0, true), NativeTimeBaseline.vanilla()));
        var state = new LivingTimeState(42, FIRST, Long.MAX_VALUE, LivingTimeSettings.defaults(),
                CalendarPosition.fromNativeDayTime(6000), 100, 6000, LivingTimeState.PauseReason.NONE,
                EcologyDayAnchor.legacy(100, 0), NativeTimeBaseline.vanilla());
        assertThrows(ArithmeticException.class, () -> state.configure(Long.MAX_VALUE, state.settings().withEnabled(true), 100, 6000, SECOND));
    }

    @Test void nativeProviderBaselineAndFractionSurviveActivationEditingAndDisabling() {
        var baseline = new NativeTimeBaseline(0.25f, 0.75f);
        var state = inactive().configure(0, LivingTimeSettings.defaults().withEnabled(true), 100, 6000, SECOND, baseline);
        assertEquals(baseline, state.nativeBaseline());
        assertEquals(CalendarPosition.fromNativeTime(6000, 0.75f), state.position());
        var changed = state.configure(1, new LivingTimeSettings(true, 61, 35, 5, 5), 100, 6000, THIRD);
        assertEquals(baseline, changed.nativeBaseline());
        var disabled = changed.configure(2, changed.settings().withEnabled(false), 100, 6000, THIRD);
        assertEquals(baseline, disabled.nativeBaseline());
        assertEquals(state.position(), disabled.position());
        assertThrows(IllegalArgumentException.class, () -> new NativeTimeBaseline(0, 0));
        assertThrows(IllegalArgumentException.class, () -> new NativeTimeBaseline(Float.NaN, 0));
    }

    @Test void actualSlowNativeTicksAllowZeroSolarIncrementAndDoNotAccumulateFloatDrift() {
        for (long start : new long[]{0, 11_999, 12_999, 17_999, 22_999, 23_999}) {
            var initial = LivingTimeState.create(42, 100, start, FIRST);
            var state = initial.configure(0, initial.settings().withEnabled(true), 100, start, SECOND);
            var expected = state.position().advance(200, state.settings());
            for (int i = 0; i < 200; i++) {
                long increment = (long) (state.position().nativeFraction() + state.position().nativeRate(state.settings()));
                var next = state.tick(state.lastGameTime(), state.lastDayTime(), true,
                        state.lastGameTime() + 1, state.lastDayTime() + increment, true, increment);
                assertEquals(LivingTimeState.PauseReason.NONE, next.state().pauseReason());
                state = next.state();
            }
            assertEquals(300, state.lastGameTime());
            assertEquals(expected, state.position());
        }
    }
}
