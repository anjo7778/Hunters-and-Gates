package com.huntersandgates.society.life;

import com.huntersandgates.evolution.time.CalendarPosition;
import com.huntersandgates.evolution.time.LivingTimeSettings;
import java.math.BigInteger;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.society.life.HunterPhysiologyState.*;
import static org.junit.jupiter.api.Assertions.*;

class HunterPhysiologyStateTest {
    static final UUID HUNTER = new UUID(0, 1), ADOPTION = new UUID(0, 2), CIVIL = new UUID(0, 3), EPOCH = new UUID(0, 4);
    static final LivingTimeSettings SETTINGS = new LivingTimeSettings(true, 1, 1, 1, 1);
    static CivilAgingState.Observation clock(long year) {
        long ticks = year * 365 * SETTINGS.cycleTicks();
        return new CivilAgingState.Observation(EPOCH, 1, SETTINGS,
                CalendarPosition.fromNativeDayTime(0).advance(ticks, SETTINGS), 1000 + ticks, year);
    }
    static Policy policy() { return new Policy(ADOPTION, CIVIL, clock(0), 0, true); }
    static Observation point(CivilAgeFraction age, long year, Availability availability, boolean verified) {
        return new Observation(HUNTER, CIVIL, age, clock(year), year, availability, verified);
    }
    static Observation point(long age, long year) { return point(CivilAgeFraction.of(age), year, Availability.PRESENT, true); }
    static HunterPhysiologyState at(long age) { return adopt(policy(), point(age, 0)); }

    @Test void adoptionAtAnOlderKnownAgeDoesNotInventPriorWearOrARejuvenation() {
        var state = at(90);
        assertEquals(CivilAgeFraction.of(90), state.adoptedYears());
        assertEquals(CivilAgeFraction.ZERO, state.wearYears()); assertEquals(1.0, state.conditionFactor());
        assertEquals(state, state.observe(policy(), point(90, 0)));
    }
    @Test void onlyTheFuturePortionAboveSixtyContributesCondition() {
        var state = at(59).observe(policy(), point(CivilAgeFraction.of(239, 4), 1, Availability.PRESENT, true));
        assertEquals(CivilAgeFraction.ZERO, state.wearYears());
        state = state.observe(policy(), point(CivilAgeFraction.of(121, 2), 2, Availability.PRESENT, true));
        assertEquals(CivilAgeFraction.of(1, 2), state.wearYears()); assertEquals(.9975, state.conditionFactor(), 1e-12);
    }
    @Test void oneFutureYearIsChargedOnceAndCodecReopenCannotReplayIt() {
        var state = at(60).observe(policy(), point(61, 1));
        assertEquals(.995, state.conditionFactor(), 1e-12);
        var loaded = HunterPhysiologyCodec.read(HunterPhysiologyCodec.write(state));
        assertEquals(state, loaded); assertEquals(state, loaded.observe(policy(), point(61, 1)));
        assertEquals(CivilAgeFraction.of(2), loaded.observe(policy(), point(62, 2)).wearYears());
    }
    @Test void largeSupportedIntervalsSaturateAtTheAuthoredFloorWithoutWrapping() {
        var state = at(60).observe(policy(), point(260, 200));
        assertEquals(MAX_WEAR_YEARS, state.wearYears()); assertEquals(.75, state.conditionFactor());
        assertEquals(MAX_WEAR_YEARS, state.observe(policy(), point(560, 500)).wearYears());
    }
    @Test void disabledObservationsAreConsumedWithoutBankingAndRetainExistingCondition() {
        var enabled = policy(); var paused = enabled.enabled(false);
        var state = at(60).observe(enabled, point(61, 1));
        state = state.observe(paused, point(65, 5));
        assertFalse(state.continuous()); assertEquals(CivilAgeFraction.of(1), state.wearYears());
        state = state.observe(enabled, point(69, 9));
        assertEquals(CivilAgeFraction.of(1), state.wearYears());
        assertEquals(CivilAgeFraction.of(2), state.observe(enabled, point(70, 10)).wearYears());
    }
    @Test void eachOriginalUnavailableStateConsumesTheGapAndCannotResetWear() {
        for (var unavailable : new Availability[]{Availability.DEAD, Availability.MISSING, Availability.INELIGIBLE}) {
            var state = at(60).observe(policy(), point(61, 1));
            state = state.observe(policy(), point(CivilAgeFraction.of(63), 3, unavailable, true));
            assertFalse(state.continuous()); assertEquals(.995, state.conditionFactor(), 1e-12);
            state = state.observe(policy(), point(66, 6));
            assertEquals(CivilAgeFraction.of(1), state.wearYears());
            assertEquals(CivilAgeFraction.of(2), state.observe(policy(), point(67, 7)).wearYears());
        }
    }
    @Test void unverifiedChronologyDoesNotTurnElapsedAgeIntoConditionCatchup() {
        var state = at(60).observe(policy(), point(CivilAgeFraction.of(62), 2, Availability.PRESENT, false));
        state = state.observe(policy(), point(64, 4));
        assertEquals(CivilAgeFraction.ZERO, state.wearYears());
        assertEquals(CivilAgeFraction.of(1), state.observe(policy(), point(65, 5)).wearYears());
    }
    @Test void observedEpochChangeConsumesTheWholeBoundaryBeforeResuming() {
        var state = at(60).observe(policy(), point(61, 1));
        var ordinary = clock(3);
        var changed = new CivilAgingState.Observation(new UUID(0, 99), 0, SETTINGS,
                ordinary.position(), ordinary.gameTime(), ordinary.nativeCycle());
        state = state.observe(policy(), new Observation(HUNTER, CIVIL, CivilAgeFraction.of(63), changed, 3, Availability.PRESENT, true));
        assertEquals(CivilAgeFraction.of(1), state.wearYears());
        var next = clock(4);
        var sameNewEpoch = new CivilAgingState.Observation(changed.epoch(), 0, SETTINGS, next.position(), next.gameTime(), 4);
        state = state.observe(policy(), new Observation(HUNTER, CIVIL, CivilAgeFraction.of(64), sameNewEpoch, 4, Availability.PRESENT, true));
        assertEquals(CivilAgeFraction.of(2), state.wearYears());
    }
    @Test void observedSettingsChangeAndRestorationCannotBankTheTwoTransitions() {
        var state = at(60); var later = clock(1);
        var changed = new CivilAgingState.Observation(EPOCH, 2, SETTINGS, later.position(), later.gameTime(), 1);
        state = state.observe(policy(), new Observation(HUNTER, CIVIL, CivilAgeFraction.of(61), changed, 1, Availability.PRESENT, true));
        state = state.observe(policy(), point(62, 2));
        assertEquals(CivilAgeFraction.ZERO, state.wearYears());
        assertEquals(CivilAgeFraction.of(1), state.observe(policy(), point(63, 3)).wearYears());
    }
    @Test void nativeOrChronologicalRewindRetainsTheProvenBoundaryAndBreaksContinuity() {
        var state = at(60).observe(policy(), point(62, 2));
        var invalid = state.observe(policy(), point(61, 1));
        assertEquals(state.observedYears(), invalid.observedYears()); assertEquals(state.checkpoint(), invalid.checkpoint());
        assertFalse(invalid.continuous());
        assertEquals(CivilAgeFraction.of(2), invalid.observe(policy(), point(63, 3)).wearYears());
        assertEquals(CivilAgeFraction.of(3), invalid.observe(policy(), point(63, 3)).observe(policy(), point(64, 4)).wearYears());
    }
    @Test void anotherIdentityOrAdoptionCannotConsumeThisPersonsBoundary() {
        var state = at(60);
        assertThrows(IllegalArgumentException.class, () -> state.observe(policy(),
                new Observation(new UUID(0, 9), CIVIL, CivilAgeFraction.of(61), clock(1), 1, Availability.PRESENT, true)));
        assertThrows(IllegalArgumentException.class, () -> state.observe(new Policy(new UUID(0, 9), CIVIL, clock(0), 0, true), point(61, 1)));
        assertThrows(IllegalArgumentException.class, () -> state.observe(new Policy(ADOPTION, new UUID(0, 9), clock(0), 0, true), point(61, 1)));
        assertEquals(CivilAgeFraction.ZERO, state.wearYears());
    }
    @Test void adoptionRequiresTheActualLivingVerifiedOriginalIdentity() {
        assertThrows(IllegalArgumentException.class, () -> adopt(policy(), point(CivilAgeFraction.of(80), 0, Availability.DEAD, true)));
        assertThrows(IllegalArgumentException.class, () -> adopt(policy(), point(CivilAgeFraction.of(80), 0, Availability.PRESENT, false)));
    }
    @Test void inconsistentWearOrFutureNativeCheckpointIsRejectedBeforeExposure() {
        assertThrows(IllegalArgumentException.class, () -> new HunterPhysiologyState(HUNTER, ADOPTION, CIVIL,
                CivilAgeFraction.of(60), CivilAgeFraction.of(61), CivilAgeFraction.of(2), Clock.from(clock(1)), 0, 1, Availability.PRESENT, true));
        assertThrows(IllegalArgumentException.class, () -> new HunterPhysiologyState(HUNTER, ADOPTION, CIVIL,
                CivilAgeFraction.of(60), CivilAgeFraction.of(61), CivilAgeFraction.of(1), Clock.from(clock(2)), 0, 1, Availability.PRESENT, true));
    }
    @Test void boundedExactWearCannotCreateNaNFromLargeValidFractions() {
        BigInteger denominator = BigInteger.ONE.shiftLeft(319).subtract(BigInteger.ONE);
        var wear = new CivilAgeFraction(denominator.multiply(BigInteger.valueOf(50)).subtract(BigInteger.ONE), denominator);
        var state = new HunterPhysiologyState(HUNTER, ADOPTION, CIVIL, CivilAgeFraction.of(60), CivilAgeFraction.of(110),
                wear, Clock.from(clock(50)), 0, 50, Availability.PRESENT, true);
        assertTrue(Double.isFinite(state.conditionFactor())); assertTrue(state.conditionFactor() >= .75 && state.conditionFactor() <= 1);
    }
}
