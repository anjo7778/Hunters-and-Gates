package com.huntersandgates.integration;

import com.huntersandgates.evolution.time.CalendarPosition;
import com.huntersandgates.evolution.time.LivingTimeState;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class WorldClockDomainsTest {
    @Test void legacyElapsedConversionsRetainEverySavedBoundary() {
        for (long tick : new long[]{-24_001, -20, -1, 0, 19, 20, 5_999, 6_000,
                23_999, 24_000, 126_000, Long.MAX_VALUE}) {
            var elapsed = new WorldClockDomains.Elapsed(tick);
            assertEquals(Math.max(0, tick / 20), elapsed.transportSeconds());
            assertEquals(tick / 6_000, elapsed.routinePollSlot());
            assertEquals(tick / 24_000, elapsed.legacyCountryCycle());
        }
    }

    @Test void solarChangeDoesNotChangeElapsedDeadlinesOrPollSlot() {
        var before = WorldClockDomains.routines(126_000, 0);
        var after = WorldClockDomains.routines(126_000, 18_000);
        assertEquals(6_300, before.elapsed().transportSeconds());
        assertEquals(before.elapsed(), after.elapsed());
        assertEquals(before.pollSlot(), after.pollSlot());
        assertEquals(0, before.dayPart());
        assertEquals(3, after.dayPart());
        assertEquals(360, before.solar().civilMinute());
        assertEquals(0, after.solar().civilMinute());
    }

    @Test void slowerOrFrozenSunDoesNotFreezeElapsedTransport() {
        var start = WorldClockDomains.routines(0, 5_999);
        var slow = WorldClockDomains.routines(6_000, 5_999);
        var next = WorldClockDomains.routines(6_001, 6_000);
        assertEquals(start.dayPart(), slow.dayPart());
        assertEquals(300, slow.elapsed().transportSeconds());
        assertEquals(start.pollSlot() + 1, slow.pollSlot());
        assertEquals(slow.pollSlot(), next.pollSlot());
        assertEquals(1, next.dayPart());
    }

    @Test void solarProjectionUsesFloorModuloAndMidnightNotSunrise() {
        for (long time : new long[]{Long.MIN_VALUE, -24_001, -1, 0, 5_999, 6_000,
                12_000, 17_999, 18_000, 23_999, 24_000, Long.MAX_VALUE}) {
            var solar = new WorldClockDomains.Solar(time);
            assertEquals((int)Math.floorMod(time, 24_000) / 6_000, solar.routinePart());
            assertTrue(solar.civilMinute() >= 0 && solar.civilMinute() < 1440);
        }
        assertEquals(1439, new WorldClockDomains.Solar(17_999).civilMinute());
        assertEquals(0, new WorldClockDomains.Solar(18_000).civilMinute());
        assertEquals(360, new WorldClockDomains.Solar(24_000).civilMinute());
    }

    @Test void societyChronologyIsNotDerivedFromEitherWorldClock() {
        assertEquals(0, WorldClockDomains.serviceCycle(-1));
        assertEquals(73, WorldClockDomains.serviceCycle(73));
        assertEquals(Long.MAX_VALUE, WorldClockDomains.serviceCycle(Long.MAX_VALUE));
        var clocks = WorldClockDomains.routines(126_000, 24_000);
        assertNotEquals(73, clocks.elapsed().legacyCountryCycle());
        assertNotEquals(73, clocks.elapsed().transportSeconds());
    }

    @Test void confirmedAbsentCalendarPreservesTheExactLegacyEcologyDay() {
        for (long ticks : new long[]{0, 23_999, 24_000, 59_000, Long.MAX_VALUE}) {
            var sample = WorldClockDomains.livingTime(new WorldClockDomains.Elapsed(ticks),
                    new WorldClockDomains.Solar(18_000), Optional.empty());
            assertTrue(sample.calendar().isEmpty());
            assertEquals(ticks / 24_000, sample.ecology().orElseThrow().day());
            assertEquals(Math.max(0, ticks / 20), sample.routines().elapsed().transportSeconds());
        }
    }

    @Test void originalCalendarOwnerIsProjectedWithoutRescalingAnyElapsedConsumer() {
        var initial = LivingTimeState.create(42, 59_000, 17_999, UUID.randomUUID());
        var active = initial.configure(0, initial.settings().withEnabled(true), 59_000, 17_999, UUID.randomUUID());
        var elapsed = new WorldClockDomains.Elapsed(59_000);
        var sample = WorldClockDomains.livingTime(elapsed, new WorldClockDomains.Solar(17_999), Optional.of(active));
        assertEquals(active.epoch(), sample.calendar().orElseThrow().epoch());
        assertEquals(active.settingsRevision(), sample.calendar().orElseThrow().settingsRevision());
        assertSame(active.position(), sample.calendar().orElseThrow().position());
        assertEquals(2, sample.ecology().orElseThrow().day());
        assertEquals(2_950, sample.routines().elapsed().transportSeconds());
        assertEquals(9, sample.routines().pollSlot());
        assertEquals(2, sample.routines().elapsed().legacyCountryCycle());
        assertEquals(81, WorldClockDomains.serviceCycle(81));

        var settings = new com.huntersandgates.evolution.time.LivingTimeSettings(true, 1, 1, 1, 1);
        var edited = active.configure(1, settings, 59_000, 17_999, UUID.randomUUID());
        var after = WorldClockDomains.livingTime(elapsed, sample.routines().solar(), Optional.of(edited));
        assertEquals(sample.routines(), after.routines());
        assertEquals(sample.ecology(), after.ecology());
        assertEquals(sample.calendar().orElseThrow().position(), after.calendar().orElseThrow().position());
        assertEquals(2, after.calendar().orElseThrow().settingsRevision());
    }

    @Test void migratedEcologyKeepsItsNumericHistoryAcrossMidnightAndAnExternalSolarReanchor() {
        var initial = LivingTimeState.create(42, 59_000, 17_999, UUID.randomUUID());
        var state = initial.configure(0, initial.settings().withEnabled(true), 59_000, 17_999, UUID.randomUUID());
        for (int i = 0; i < 5; i++) {
            long increment = (long) (state.position().nativeFraction() + state.position().nativeRate(state.settings()));
            state = state.tick(state.lastGameTime(), state.lastDayTime(), true,
                    state.lastGameTime() + 1, state.lastDayTime() + increment, true, increment).state();
        }
        var midnight = WorldClockDomains.livingTime(new WorldClockDomains.Elapsed(state.lastGameTime()),
                new WorldClockDomains.Solar(state.lastDayTime()), Optional.of(state));
        assertEquals(1, midnight.calendar().orElseThrow().position().civilDay());
        assertEquals(3, midnight.ecology().orElseThrow().day());
        assertEquals(2_950, midnight.routines().elapsed().transportSeconds());

        var off = state.configure(1, state.settings().withEnabled(false), 59_005, 18_000, UUID.randomUUID());
        var on = off.configure(2, off.settings().withEnabled(true), 59_005, 700_000, UUID.randomUUID());
        var reanchored = WorldClockDomains.livingTime(new WorldClockDomains.Elapsed(59_005),
                new WorldClockDomains.Solar(700_000), Optional.of(on));
        assertEquals(3, reanchored.ecology().orElseThrow().day());
        assertNotEquals(state.epoch(), on.epoch());
        assertEquals(CalendarPosition.fromNativeDayTime(700_000), on.position());
        assertEquals(midnight.routines().elapsed(), reanchored.routines().elapsed());
    }

    @Test void pausedOrDiscontinuousCalendarCannotSupplyScheduleProgress() {
        var initial = LivingTimeState.create(42, 59_000, 17_999, UUID.randomUUID());
        var active = initial.configure(0, initial.settings().withEnabled(true), 59_000, 17_999, UUID.randomUUID());
        var paused = active.pause(LivingTimeState.PauseReason.EXTERNAL_TIME_CHANGE);
        var sample = WorldClockDomains.livingTime(new WorldClockDomains.Elapsed(1_000_000),
                new WorldClockDomains.Solar(700_000), Optional.of(paused));
        assertTrue(sample.calendar().isEmpty());
        assertEquals(2, sample.ecology().orElseThrow().day());
        assertEquals(50_000, sample.routines().elapsed().transportSeconds());
        assertTrue(WorldClockDomains.livingTime(new WorldClockDomains.Elapsed(59_001),
                new WorldClockDomains.Solar(17_999), Optional.of(active)).calendar().isEmpty());
        assertTrue(WorldClockDomains.livingTime(new WorldClockDomains.Elapsed(59_000),
                new WorldClockDomains.Solar(18_000), Optional.of(active)).calendar().isEmpty());
    }

    @Test void unreadableClockDoesNotFallBackToLegacyGrowthButElapsedTimeRemainsReadable() {
        var sample = WorldClockDomains.unavailableLivingTime(new WorldClockDomains.Elapsed(1_000_000),
                new WorldClockDomains.Solar(700_000));
        assertTrue(sample.calendar().isEmpty());
        assertTrue(sample.ecology().isEmpty());
        assertEquals(50_000, sample.routines().elapsed().transportSeconds());
        assertEquals(166, sample.routines().pollSlot());
        var legacy = LivingTimeState.create(42, 59_000, 17_999, UUID.randomUUID());
        assertTrue(WorldClockDomains.livingTime(new WorldClockDomains.Elapsed(47_999),
                new WorldClockDomains.Solar(17_999), Optional.of(legacy)).ecology().isEmpty());
    }
}
