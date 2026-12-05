package com.huntersandgates.society.life;

import com.huntersandgates.evolution.time.CalendarPosition;
import com.huntersandgates.evolution.time.LivingTimeSettings;
import java.math.BigInteger;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CivilAgingStateTest {
    static final LivingTimeSettings FAST = new LivingTimeSettings(true, 1, 1, 1, 1);
    static final UUID EPOCH = new UUID(100, 1), ADOPTION = new UUID(100, 2);
    static UUID id(long n) { return new UUID(0, n); }
    static CivilAgingState.Observation point(long cycle) {
        return new CivilAgingState.Observation(EPOCH, 1, FAST, CalendarPosition.fromNativeDayTime(0), 1_000, cycle);
    }
    static CivilAgingState.Observation ticks(CivilAgingState.Observation point, long ticks) {
        return new CivilAgingState.Observation(point.epoch(), point.settingsRevision(), point.settings(),
                point.position().advance(ticks, point.settings()), Math.addExact(point.gameTime(), ticks), point.nativeCycle());
    }
    static CivilAgingState single(CivilAgeFraction age) {
        return CivilAgingState.adopt(ADOPTION, point(120), List.of(new CivilAgingState.Seed(id(1), CivilAgingState.Origin.LEGACY_PERSON, age, true, false, false)));
    }
    static LifeState family(long cycle, int year) {
        LifeState life = new LifeState(); life.families().configure(true, year);
        person(life, id(1), 24, 0); person(life, id(2), 24, 0);
        assertNotNull(life.families().welcome(id(1), id(2), 0, "Original dependent", 0, "Korea", true));
        life.adoptCivilAging(ADOPTION, point(cycle)); return life;
    }
    static void person(LifeState life, UUID id, int age, long cycle) {
        life.enroll(id, LifeState.Career.HUNTER, LifeState.Specialty.FRONTLINE, "Family", age == 0, age, age >= 18, cycle, 0, 0);
    }
    @Test void aYearIsExactly365AdmittedCivilDaysAndKeepsTheOriginalPartialYear() {
        var state = single(CivilAgeFraction.of(2_999, 120));
        state.observe(ticks(state.checkpoint(), 365 * FAST.cycleTicks()));
        assertEquals(CivilAgeFraction.of(3_119, 120), state.exactYears(id(1)));
        assertEquals(CivilAgeFraction.of(365), state.acceptedDays());
        assertEquals(CivilAgingState.Status.ADVANCING, state.status());
    }
    @Test void smallAndLargeTickObservationsProduceTheSameExactAge() {
        var whole = single(CivilAgeFraction.of(2_999, 120)); var split = single(CivilAgeFraction.of(2_999, 120));
        whole.observe(ticks(whole.checkpoint(), 9_876_543));
        for (long amount : new long[]{1, 1_199, 1, 4_801, 2_000_000, 7_870_541}) split.observe(ticks(split.checkpoint(), amount));
        assertEquals(whole.acceptedDays(), split.acceptedDays());
        assertEquals(whole.exactYears(id(1)), split.exactYears(id(1)));
    }
    @Test void disabledTimeCannotBeBankedEvenWithoutIntermediateObservations() {
        var state = single(CivilAgeFraction.of(24));
        state.enabled(false, state.checkpoint());
        var later = ticks(state.checkpoint(), 10 * 365 * FAST.cycleTicks());
        state.enabled(true, later);
        assertEquals(24, state.years(id(1))); assertEquals(CivilAgeFraction.ZERO, state.acceptedDays());
        assertEquals(10 * 365 * FAST.cycleTicks(), state.excludedNativeTicks());
        state.observe(ticks(later, 365 * FAST.cycleTicks()));
        assertEquals(25, state.years(id(1)));
    }
    @Test void pendingOwnerAndUnavailableClockConsumeTheirBoundary() {
        var state = single(CivilAgeFraction.of(24));
        state.unavailable(CivilAgingState.Status.OWNER_NOT_READY);
        state.observe(ticks(state.checkpoint(), 365 * FAST.cycleTicks()));
        assertEquals(24, state.years(id(1))); assertEquals(CivilAgingState.Status.OWNER_NOT_READY, state.lastExclusion());
        state.unavailable(CivilAgingState.Status.CLOCK_UNAVAILABLE);
        state.observe(ticks(state.checkpoint(), 365 * FAST.cycleTicks()));
        assertEquals(24, state.years(id(1)));
        state.observe(ticks(state.checkpoint(), 365 * FAST.cycleTicks()));
        assertEquals(25, state.years(id(1)));
    }
    @Test void limitedOfflineSolarProgressWithUnchangedNativeGameTimeIsExcluded() {
        var state = single(CivilAgeFraction.of(24)); var before = state.checkpoint();
        var offline = new CivilAgingState.Observation(before.epoch(), before.settingsRevision(), before.settings(),
                CalendarPosition.fromNativeDayTime(365 * 24_000L), before.gameTime(), before.nativeCycle());
        state.observe(offline);
        assertEquals(24, state.years(id(1))); assertEquals(CivilAgeFraction.ZERO, state.acceptedDays());
        assertEquals(CivilAgingState.Status.TIME_DISCONTINUITY, state.lastExclusion());
        state.observe(ticks(offline, 365 * FAST.cycleTicks())); assertEquals(25, state.years(id(1)));
    }
    @Test void newEpochAndSettingsRevisionEstablishFutureOnlyBaselines() {
        var state = single(CivilAgeFraction.of(24)); var before = state.checkpoint();
        var other = new CivilAgingState.Observation(new UUID(100, 3), 2, FAST,
                CalendarPosition.fromNativeDayTime(3_000 * 24_000L), before.gameTime() + 10, before.nativeCycle());
        state.observe(other); assertEquals(24, state.years(id(1)));
        var settings = new LivingTimeSettings(true, 2, 3, 4, 5);
        var revision = new CivilAgingState.Observation(other.epoch(), 3, settings, other.position(), other.gameTime() + 1, other.nativeCycle());
        state.observe(revision); assertEquals(24, state.years(id(1)));
        state.observe(ticks(revision, 365 * settings.cycleTicks())); assertEquals(25, state.years(id(1)));
    }
    @Test void unexplainedNativeElapsedTimeDoesNotGenerateAge() {
        var state = single(CivilAgeFraction.of(24)); var before = state.checkpoint();
        state.observe(new CivilAgingState.Observation(before.epoch(), before.settingsRevision(), before.settings(), before.position(), Long.MAX_VALUE, before.nativeCycle()));
        assertEquals(24, state.years(id(1))); assertFalse(state.exhausted());
        assertEquals(CivilAgingState.Status.TIME_DISCONTINUITY, state.status());
    }
    @Test void deadIntervalsFreezeChronologyAndNativeRevivalResumesProspectively() {
        LifeState life = new LifeState(); person(life, id(1), 24, 0);
        life.adoptCivilAging(ADOPTION, point(0)); var state = life.civilAging();
        state.observe(ticks(state.checkpoint(), 365 * FAST.cycleTicks()));
        life.observe(id(1), 0, 0, 0, false, true, 0, LifeState.Routine.DECEASED);
        assertEquals(25, life.ageYears(id(1), 0));
        state.observe(ticks(state.checkpoint(), 20 * 365 * FAST.cycleTicks()));
        assertEquals(25, life.ageYears(id(1), 0));
        life = LifeState.fromJson(life.toJson()); state = life.civilAging();
        life.observe(id(1), 1, 0, 0, true, false, 0, LifeState.Routine.AVAILABLE);
        state.observe(ticks(state.checkpoint(), 365 * FAST.cycleTicks()));
        assertEquals(26, life.ageYears(id(1), Long.MAX_VALUE));
        assertEquals(life.toJson(), LifeState.fromJson(life.toJson()).toJson());
    }
    @Test void retirementHasNoChronologicalAgeCapOrDeathAuthority() {
        LifeState life = new LifeState(); person(life, id(1), 24, 0);
        life.adoptCivilAging(ADOPTION, point(0));
        life.observe(id(1), 0, 0, 0, false, false, 0, LifeState.Routine.RETIRED);
        life.civilAging().observe(ticks(life.civilAging().checkpoint(), 80 * 365 * FAST.cycleTicks()));
        assertEquals(104, life.ageYears(id(1), 0)); assertFalse(life.person(id(1)).dead()); assertFalse(life.person(id(1)).active());
    }
    @Test void legacyCapIsConservativeAndUnknownCanonicalAgeStaysUnknown() {
        LifeState life = new LifeState(); person(life, id(1), 24, 0); person(life, id(2), 0, 0);
        life.adoptCivilAging(ADOPTION, point(40_000)); var state = life.civilAging();
        assertEquals(100, life.ageYears(id(1), 40_000)); assertTrue(state.age(id(1)).legacyCapped());
        assertEquals(CivilAgeFraction.of(100), state.age(id(1)).initialYears());
        state.observe(ticks(state.checkpoint(), 365 * FAST.cycleTicks()));
        assertEquals(101, life.ageYears(id(1), 40_000)); assertEquals(0, life.ageYears(id(2), Long.MAX_VALUE));
        assertFalse(state.age(id(2)).known());
        assertTrue(life.ageDescription(id(1), 40_000).contains("older legacy chronology unknown"));
        assertEquals("chronological age unknown", life.ageDescription(id(2), 40_000));
    }
    @Test void chronologySafelyExceedsTheOldIntDisplayRange() {
        var state = single(CivilAgeFraction.of(24)); long years = (long) Integer.MAX_VALUE + 20;
        state.observe(ticks(state.checkpoint(), Math.multiplyExact(years, 365 * FAST.cycleTicks())));
        assertEquals(years + 24, state.years(id(1)));
        var loaded = CivilAgingCodec.read(CivilAgingCodec.write(state)); assertEquals(state.exactYears(id(1)), loaded.exactYears(id(1)));
    }
    @Test void rangeExhaustionPreservesTheOriginalAgeAndCannotBeClearedByToggle() {
        var state = single(CivilAgeFraction.of(24));
        state.observe(ticks(state.checkpoint(), CalendarPosition.MAX_SOLAR_DAY * FAST.cycleTicks()));
        var earned = state.exactYears(id(1));
        var epoch = new CivilAgingState.Observation(new UUID(100, 9), 2, FAST, CalendarPosition.fromNativeDayTime(0), state.checkpoint().gameTime(), 120);
        state.observe(epoch); state.observe(ticks(epoch, FAST.cycleTicks()));
        assertTrue(state.exhausted()); assertEquals(earned, state.exactYears(id(1)));
        state.enabled(false, state.checkpoint()); assertEquals(CivilAgingState.Status.NUMERIC_LIMIT, state.status());
        assertThrows(IllegalStateException.class, () -> state.enabled(true, state.checkpoint()));
        assertEquals(earned, CivilAgingCodec.read(CivilAgingCodec.write(state)).exactYears(id(1)));
    }
    @Test void fractionArithmeticNeverRoundsUnsupportedCarry() {
        BigInteger huge = BigInteger.ONE.shiftLeft(CivilAgeFraction.DENOMINATOR_BITS + 1).add(BigInteger.ONE);
        assertThrows(IllegalArgumentException.class, () -> new CivilAgeFraction(BigInteger.ONE, huge));
        assertEquals(CivilAgeFraction.of(1, 3), CivilAgeFraction.of(2, 6));
        assertThrows(IllegalArgumentException.class, () -> CivilAgeFraction.ZERO.subtract(CivilAgeFraction.of(1)));
    }
}
