package com.huntersandgates.evolution.time;

import java.math.BigInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CalendarPositionTest {
    private static final LivingTimeSettings SELECTED = LivingTimeSettings.defaults();

    @Test void selectedDurationsAndEveryPhaseBoundaryAreExact() {
        assertFalse(SELECTED.enabled());
        assertEquals(126_000, SELECTED.cycleTicks());
        var day = CalendarPosition.fromNativeDayTime(0);
        var dusk = day.advance(72_000, SELECTED);
        assertEquals(CalendarPhase.SUNSET, dusk.phase()); assertEquals(12_000, dusk.nativeDayTime());
        var night = dusk.advance(6_000, SELECTED);
        assertEquals(CalendarPhase.NIGHT, night.phase()); assertEquals(13_000, night.nativeDayTime());
        var dawn = night.advance(42_000, SELECTED);
        assertEquals(CalendarPhase.SUNRISE, dawn.phase()); assertEquals(23_000, dawn.nativeDayTime());
        assertEquals(CalendarPosition.fromNativeDayTime(24_000), dawn.advance(6_000, SELECTED));
        assertEquals(CalendarPosition.fromNativeDayTime(24_000), day.advance(126_000, SELECTED));
    }

    @Test void midnightOccursInsideNightAndSolarWrapIsSixAm() {
        var night = CalendarPosition.fromNativeDayTime(13_000);
        assertEquals(0, night.civilDay()); assertEquals(19 * 60, night.civilMinute());
        var last = night.advance(20_999, SELECTED);
        assertEquals(0, last.civilDay()); assertEquals(23 * 60 + 59, last.civilMinute());
        var midnight = night.advance(21_000, SELECTED);
        assertEquals(18_000, midnight.nativeDayTime()); assertEquals(1, midnight.civilDay()); assertEquals(0, midnight.civilMinute());
        var dawn = night.advance(42_000, SELECTED);
        assertEquals(1, dawn.civilDay()); assertEquals(5 * 60, dawn.civilMinute());
        var six = dawn.advance(6_000, SELECTED);
        assertEquals(1, six.civilDay()); assertEquals(6 * 60, six.civilMinute());
    }

    @Test void phaseSpecificHoursDifferFromTheDailyAverage() {
        assertEquals(1_000, CalendarPosition.fromNativeDayTime(0).advance(6_000, SELECTED).nativeDayTime());
        assertEquals(14_000, CalendarPosition.fromNativeDayTime(13_000).advance(4_200, SELECTED).nativeDayTime());
        assertEquals(13_000, CalendarPosition.fromNativeDayTime(12_000).advance(6_000, SELECTED).nativeDayTime());
        assertEquals(24_000, CalendarPosition.fromNativeDayTime(23_000).advance(6_000, SELECTED).nativeDayTime());
    }

    @Test void fractionalProgressSurvivesTickBatchingAndDurationChanges() {
        var start = CalendarPosition.fromNativeDayTime(5_173);
        var oneTick = start.advance(1, SELECTED);
        assertEquals(5_173, oneTick.nativeDayTime()); assertNotEquals(start, oneTick);
        var different = new LivingTimeSettings(true, 17, 11, 3, 7);
        assertEquals(oneTick, oneTick.advance(0, different));
        var batched = oneTick.advance(17_017, different);
        var fragmented = oneTick;
        for (int i = 0; i < 17_017; i++) fragmented = fragmented.advance(1, different);
        assertEquals(batched, fragmented);
    }

    @Test void fullCyclesFromAnArbitraryFractionDoNotDrift() {
        var point = CalendarPosition.fromNativeDayTime(40_137).advance(7, SELECTED);
        var advanced = point.advance(SELECTED.cycleTicks() * 1_000_000L, SELECTED);
        assertEquals(point.phase(), advanced.phase());
        assertEquals(point.numerator(), advanced.numerator()); assertEquals(point.denominator(), advanced.denominator());
        assertEquals(point.solarDay() + 1_000_000, advanced.solarDay());
    }

    @Test void partitioningAcrossAllPhasesProducesTheSamePosition() {
        var settings = new LivingTimeSettings(true, 11, 19, 2, 3);
        for (long nativeStart : new long[]{0, 11999, 12000, 12999, 13000, 17999, 22999, 23000, 23999, 170003}) {
            var point = CalendarPosition.fromNativeDayTime(nativeStart);
            long total = 0;
            for (long step : new long[]{1, 1199, 4001, 30017, 4400, 9999999}) {
                point = point.advance(step, settings); total += step;
                assertEquals(CalendarPosition.fromNativeDayTime(nativeStart).advance(total, settings), point);
            }
        }
    }

    @Test void fractionAndDateLimitsFailWithoutWrapping() {
        assertThrows(IllegalArgumentException.class, () -> CalendarPosition.fromNativeDayTime(-1));
        assertThrows(IllegalArgumentException.class, () -> CalendarPosition.fromNativeDayTime(Long.MAX_VALUE));
        assertThrows(IllegalArgumentException.class, () -> new CalendarPosition(0, CalendarPhase.DAYLIGHT, BigInteger.ONE, BigInteger.ZERO));
        assertThrows(IllegalArgumentException.class, () -> new CalendarPosition(0, CalendarPhase.DAYLIGHT, BigInteger.ONE, BigInteger.ONE));
        assertThrows(IllegalArgumentException.class, () -> new CalendarPosition(0, CalendarPhase.DAYLIGHT, BigInteger.ONE, BigInteger.ONE.shiftLeft(257)));
        var last = new CalendarPosition(CalendarPosition.MAX_SOLAR_DAY, CalendarPhase.SUNRISE, BigInteger.ZERO, BigInteger.ONE);
        assertThrows(IllegalArgumentException.class, () -> last.advance(6_000, SELECTED));
        assertEquals(CalendarPosition.MAX_SOLAR_DAY, last.solarDay());
    }

    @Test void settingsHaveExplicitFiniteSupportedRanges() {
        assertThrows(IllegalArgumentException.class, () -> new LivingTimeSettings(true, 0, 35, 5, 5));
        assertThrows(IllegalArgumentException.class, () -> new LivingTimeSettings(true, 60, -1, 5, 5));
        assertThrows(IllegalArgumentException.class, () -> new LivingTimeSettings(true, 60, 35, 10_081, 5));
        assertEquals(48_384_000, new LivingTimeSettings(true, 10_080, 10_080, 10_080, 10_080).cycleTicks());
    }

    @Test void nativeFractionMigrationIsExactEvenForSmallestFloat() {
        for (float fraction : new float[]{0, Float.MIN_VALUE, 0.1f, 0.75f, Math.nextDown(1.0f)}) {
            var point = CalendarPosition.fromNativeTime(17_999, fraction);
            assertEquals(17_999, point.nativeDayTime());
            assertEquals(Float.floatToIntBits(fraction), Float.floatToIntBits(point.nativeFraction()));
            assertTrue(point.denominator().bitLength() <= CalendarPosition.MAX_FRACTION_BITS);
        }
        assertThrows(IllegalArgumentException.class, () -> CalendarPosition.fromNativeTime(0, Float.NaN));
        assertThrows(IllegalArgumentException.class, () -> CalendarPosition.fromNativeTime(0, 1));
        assertThrows(IllegalArgumentException.class, () -> CalendarPosition.fromNativeTime(0, -0.1f));
    }

    @Test void nativeRateChangesAtTheSameBoundariesAsTheExactCalendar() {
        var day = CalendarPosition.fromNativeDayTime(0);
        assertEquals(1.0f / 6, day.nativeRate(SELECTED));
        assertEquals(1.0f / 6, day.advance(72_000, SELECTED).nativeRate(SELECTED));
        assertEquals(5.0f / 21, day.advance(78_000, SELECTED).nativeRate(SELECTED));
        assertEquals(1.0f / 6, day.advance(120_000, SELECTED).nativeRate(SELECTED));
    }
}
