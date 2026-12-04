package com.huntersandgates.evolution.time;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class OfflineCalendarAdmissionTest {
    private static final Instant STOP = Instant.parse("2026-01-01T00:00:00Z");
    private static final UUID OPERATION = new UUID(1, 2), EPOCH = new UUID(3, 4);
    private static final LivingTimeSettings SETTINGS = LivingTimeSettings.defaults().withEnabled(true);

    private static OfflineCalendarAdmission.Departure departure(long solarTime, String cap) {
        return new OfflineCalendarAdmission.Departure(OPERATION, STOP, EPOCH, 7,
                CalendarPosition.fromNativeDayTime(solarTime), SETTINGS,
                new OfflineProgressionPolicy(OfflineProgressionPolicy.Mode.LIMITED, new BigDecimal(cap)));
    }

    @Test void defaultDisabledNeverBackfillsEvenAfterAYear() {
        var stop = new OfflineCalendarAdmission.Departure(OPERATION, STOP, null, 0,
                CalendarPosition.fromNativeDayTime(0), LivingTimeSettings.defaults(),
                OfflineProgressionPolicy.disabled());
        var result = OfflineCalendarAdmission.propose(stop, STOP.plus(Duration.ofDays(365)));
        assertFalse(result.hasAdmittedTime());
        assertEquals(630_720_000L, result.observedNativeTicks());
        assertEquals(result.observedNativeTicks(), result.excludedNativeTicks());
        assertEquals(stop.position(), result.proposedEnd());
    }

    @Test void exactWholeDayCapIsIndependentOfStartingPhase() {
        for (long start : new long[]{0, 12_000, 13_000, 18_000, 23_000, 24_007}) {
            var stop = departure(start, "1");
            var result = OfflineCalendarAdmission.propose(stop, STOP.plus(Duration.ofHours(24)));
            assertEquals(126_000L, result.admittedNativeTicks());
            assertEquals(stop.position().advance(126_000, SETTINGS), result.proposedEnd());
            assertEquals(1_728_000L - 126_000L, result.excludedNativeTicks());
            assertEquals(0L, result.excludedSubTickNanos());
        }
    }

    @Test void fractionalCapRespectsTheDifferentSolarPhaseRates() {
        var dawn = OfflineCalendarAdmission.propose(departure(0, ".5"), STOP.plus(Duration.ofHours(10)));
        var midnight = OfflineCalendarAdmission.propose(departure(18_000, ".5"), STOP.plus(Duration.ofHours(10)));
        assertEquals(72_000L, dawn.admittedNativeTicks());
        assertEquals(12_000L, dawn.proposedEnd().nativeDayTime());
        assertEquals(63_000L, midnight.admittedNativeTicks());
        assertEquals(30_000L, midnight.proposedEnd().nativeDayTime());
    }

    @Test void fractionsAreFlooredToWholeTicksWithoutOverrunningCap() {
        var stop = departure(0, ".00001");
        var result = OfflineCalendarAdmission.propose(stop, STOP.plusSeconds(100));
        assertEquals(1L, result.admittedNativeTicks()); // 0.24 solar units; one tick is 1/6
        assertEquals(1_999L, result.excludedNativeTicks());
        assertEquals(0L, OfflineCalendarAdmission.propose(departure(0, ".00000001"),
                STOP.plusSeconds(100)).admittedNativeTicks());
    }

    @Test void shortIntervalsAccountForSubTickRemainderWithoutFutureCredit() {
        var stop = departure(0, "1");
        var result = OfflineCalendarAdmission.propose(stop, STOP.plusMillis(123));
        assertEquals(2L, result.observedNativeTicks());
        assertEquals(2L, result.admittedNativeTicks());
        assertEquals(0L, result.excludedNativeTicks());
        assertEquals(23_000_000L, result.excludedSubTickNanos());
        assertEquals(stop.position().advance(2, SETTINGS), result.proposedEnd());
        assertEquals(result, OfflineCalendarAdmission.propose(stop, STOP.plusMillis(123)));
        assertEquals(OPERATION, result.departure().operationId());
    }

    @Test void capAndPhaseDurationsAreTakenFromDepartureNotReturn() {
        var frozen = departure(0, "1");
        var otherSettings = new LivingTimeSettings(true, 1, 1, 1, 1);
        var changed = new OfflineCalendarAdmission.Departure(OPERATION, STOP, EPOCH, 8,
                frozen.position(), otherSettings, frozen.policy());
        assertEquals(126_000L, OfflineCalendarAdmission.propose(frozen, STOP.plusSeconds(10_000)).admittedNativeTicks());
        assertEquals(4_800L, OfflineCalendarAdmission.propose(changed, STOP.plusSeconds(10_000)).admittedNativeTicks());
        assertEquals(7, frozen.settingsRevision());
    }

    @Test void clockRollbackAndUnsupportedActivationAreRejected() {
        var stop = departure(0, "1");
        assertThrows(IllegalArgumentException.class, () -> OfflineCalendarAdmission.propose(stop, STOP.minusNanos(1)));
        assertThrows(IllegalArgumentException.class, () -> new OfflineCalendarAdmission.Departure(
                OPERATION, STOP, null, 1, stop.position(), LivingTimeSettings.defaults(), stop.policy()));
        assertThrows(IllegalArgumentException.class, () -> new OfflineProgressionPolicy(
                OfflineProgressionPolicy.Mode.FULL, null));
    }

    @Test void unsupportedCalendarOverflowIsNotSilentlyRewritten() {
        var start = new CalendarPosition(CalendarPosition.MAX_SOLAR_DAY, CalendarPhase.SUNRISE,
                java.math.BigInteger.ZERO, java.math.BigInteger.ONE);
        var stop = new OfflineCalendarAdmission.Departure(OPERATION, STOP, EPOCH, 7,
                start, SETTINGS, new OfflineProgressionPolicy(OfflineProgressionPolicy.Mode.FULL, BigDecimal.ONE));
        assertThrows(IllegalArgumentException.class,
                () -> OfflineCalendarAdmission.propose(stop, STOP.plusSeconds(10_000)));
    }
}
