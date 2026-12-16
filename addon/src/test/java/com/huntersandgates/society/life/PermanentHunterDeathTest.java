package com.huntersandgates.society.life;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.society.generation.SocietyGenerationPlan;
import com.huntersandgates.society.generation.SocietyGenerationSettings;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.society.life.LifeState.*;
import static org.junit.jupiter.api.Assertions.*;

class PermanentHunterDeathTest {
    private static final UUID FALLEN = new UUID(41, 1), SURVIVOR = new UUID(41, 2), RECRUIT = new UUID(41, 3);

    private static LifeState enrolled() {
        var state = new LifeState();
        state.enroll(FALLEN, Career.HUNTER, Specialty.FRONTLINE, "Serve", false, 30, false, 1, 87, 45);
        state.observe(FALLEN, 1, 87, 45, true, false, 0, Routine.AVAILABLE);
        return state;
    }

    @Test void duplicateDeathAndLaterActiveProjectionCannotReverseASavedMemorial() {
        var state = enrolled();
        assertTrue(state.observe(FALLEN, 2, 87, 45, false, true, 0, Routine.DECEASED));
        var saved = state.toJson();
        state = LifeState.fromJson(saved);
        assertFalse(state.observe(FALLEN, 2, 87, 45, false, true, 0, Routine.DECEASED));
        assertFalse(state.observe(FALLEN, 20, 0, 0, true, false, 0, Routine.AVAILABLE));
        assertFalse(state.observe(FALLEN, 21, 0, 0, false, false, -1, Routine.RETIRED));
        assertEquals(saved, state.toJson());
        assertTrue(state.person(FALLEN).dead());
        assertFalse(state.person(FALLEN).active());
        assertEquals(1, state.person(FALLEN).memories().stream().filter(m -> m.kind().equals("MEMORIAL")).count());
    }

    @Test void missingRecordIsNotDeathAndLaterConfirmedDeathStillGetsOneMemorial() {
        var state = enrolled();
        state.observe(FALLEN, 2, 87, 45, false, false, 0, Routine.RETIRED);
        assertFalse(state.person(FALLEN).dead());
        assertTrue(state.observe(FALLEN, 3, 87, 45, true, false, 0, Routine.RECOVERING));
        state.observe(FALLEN, 4, 87, 45, false, false, 0, Routine.RETIRED);
        state.observe(FALLEN, 5, 87, 45, false, true, 0, Routine.DECEASED);
        var saved = LifeState.fromJson(state.toJson()).person(FALLEN);
        assertTrue(saved.dead());
        assertEquals(1, saved.memories().stream().filter(m -> m.kind().equals("MEMORIAL")).count());
    }

    @Test void legacyToggleStillRoundTripsWithoutAuthorityOverDeath() {
        for (boolean enabled : List.of(false, true)) {
            var settings = new SocietyGenerationSettings(SocietyGenerationPlan.legacy(56), true, enabled,
                    true, SocietyGenerationSettings.EventIntensity.NORMAL, false);
            assertEquals(settings, SocietyGenerationSettings.decode(settings.encode()));
            var state = enrolled();
            state.observe(FALLEN, 2, 87, 45, false, true, 0, Routine.DECEASED);
            state = LifeState.fromJson(state.toJson());
            state.observe(FALLEN, 3, 87, 45, true, false, 0, Routine.AVAILABLE);
            assertTrue(state.person(FALLEN).dead());
        }
    }

    @Test void boundedLifeQueueKeepsTheMemorialAndCountsOverflowWithoutReusingTheId() {
        var state = enrolled();
        state.observe(FALLEN, 2, 87, 45, false, true, 0, Routine.DECEASED);
        var ids = new java.util.ArrayList<UUID>(MAX_PEOPLE + 2);
        for (int i = 0; i < MAX_PEOPLE; i++) ids.add(new UUID(0, i + 1));
        ids.add(FALLEN);
        ids.add(FALLEN);
        assertTrue(state.beginCycle(30, ids));
        assertEquals(MAX_PEOPLE, state.backlog());
        assertEquals(1, state.untrackedPopulation());
        state = LifeState.fromJson(state.toJson());
        assertEquals(FALLEN, state.nextWork());
        state.finishWork(FALLEN);
        assertEquals(MAX_PEOPLE - 1, state.backlog());
        assertTrue(state.enroll(FALLEN, Career.HUNTER, Specialty.FRONTLINE, "Another", false, 22, false, 30, 0, 0).dead());
        assertEquals(87, state.person(FALLEN).observedTraining());
    }

    @Test void unpositionedGlobalRecruitDoesNotProveRecoveryOfAnEmptyRegionalCity() {
        checkCoverage(false);
    }

    @Test void noSurvivingHuntersOrGrownDependentsDoesNotReuseADeadIdentity() {
        checkCoverage(true);
    }

    private static void checkCoverage(boolean extinct) {
        var region = new CountryState(56, new CountryConfig(1, 4096, 3));
        var site = region.country(0).cities().get(1);
        var life = enrolled();
        region.enroll(FALLEN, false, "Test", site.x(), site.z(), true, null, 1);
        assertEquals(1, region.citizen(FALLEN).city());
        if (!extinct) {
            region.enroll(SURVIVOR, false, "Test", 0, 0, false, null, 1);
            life.enroll(SURVIVOR, Career.HUNTER, Specialty.FRONTLINE, "Serve", false, 20, false, 1, 0, 0);
        }
        life.observe(FALLEN, 2, 87, 45, false, true, 0, Routine.DECEASED);
        region.observe(FALLEN, null, false, false, 50, -1);
        assertEquals(extinct ? 0 : 1, region.citizens().stream().filter(c -> c.active()).count());
        assertTrue(life.families().dependents().isEmpty());
        assertNull(life.families().eligibleAdult(3, Set.of(FALLEN)));
        // Supply one already-created native identity. Only the native GameTest can measure
        // creation latency. This isolates the existing unloaded registration fallback.
        for (long day = 3; day <= 9; day++) {
            region = CountryState.restore(region.save());
            life = LifeState.fromJson(life.toJson());
            region.enroll(RECRUIT, false, "Test", 0, 0, false, null, day);
            life.enroll(RECRUIT, Career.HUNTER, Specialty.FRONTLINE, "Serve", false, 22, false, day, 0, 0);
            assertTrue(life.beginCycle(day, List.of(FALLEN, RECRUIT, RECRUIT)));
            life.finishWork(FALLEN);
            life = LifeState.fromJson(life.toJson());
            assertEquals(RECRUIT, life.nextWork());
            life.finishWork(RECRUIT);
            assertNull(life.nextWork());
            assertTrue(life.person(FALLEN).dead());
            assertEquals(87, life.person(FALLEN).observedTraining());
            assertEquals(0, life.person(RECRUIT).observedTraining());
            assertEquals(0, life.person(RECRUIT).observedRaids());
            assertEquals(extinct ? 2 : 3, life.people().size());
            assertEquals(life.people().size(), region.citizenCount());
            assertEquals(extinct ? 1 : 2, region.citizens().stream().filter(c -> c.active()).count());
            assertEquals(0, region.citizens().stream().filter(c -> c.active() && c.city() == site.id()).count());
        }
    }
}
