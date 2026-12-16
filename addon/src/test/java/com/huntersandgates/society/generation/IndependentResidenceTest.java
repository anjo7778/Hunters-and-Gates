package com.huntersandgates.society.generation;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryModel;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.life.LifeState;
import com.huntersandgates.society.raid.TacticalRaidReadiness;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.society.civic.CivicState.LicenseStatus.*;
import static com.huntersandgates.society.generation.IndependentResidence.Resident.*;
import static com.huntersandgates.society.life.LifeState.*;
import static com.huntersandgates.society.raid.TacticalRaidAssessment.*;
import static org.junit.jupiter.api.Assertions.*;

class IndependentResidenceTest {
    private static final UUID FALLEN = new UUID(41, 1), SURVIVOR = new UUID(41, 2), RECRUIT = new UUID(41, 3);
    private static final UUID SECOND = new UUID(41, 4), NEXT = new UUID(41, 5);

    private static CountryState region() {
        return new CountryState(56, new CountryConfig(1, 4096, 3));
    }

    private static void place(CountryState state, UUID id, int city) {
        var site = state.country(0).cities().get(city);
        state.enroll(id, false, "Test", site.x(), site.z(), true, null, 1);
        assertEquals(city, state.citizen(id).city());
    }

    private static void register(CountryState state, UUID id, long day, Set<UUID> dead) {
        IndependentResidence.register(state, id, day,
                () -> state.enroll(id, false, "Test", 0, 0, false, null, day),
                other -> dead.contains(other) ? DEAD : LIVING);
        // Ordinary reconciliation still occurs for profiles that did not need special handling.
        state.enroll(id, false, "Test", 0, 0, false, null, day);
    }

    @Test void sevenUnloadedDaysWithSurvivorElsewhere() { recovery(false); }
    @Test void sevenUnloadedDaysWithNoParentsOrLivingHunters() { recovery(true); }

    private static void recovery(boolean extinct) {
        var state = region();
        var life = new LifeState();
        place(state, FALLEN, 1);
        life.enroll(FALLEN, Career.HUNTER, Specialty.FRONTLINE, "Serve", false, 30, false, 1, 87, 45);
        if (!extinct) {
            place(state, SURVIVOR, 0);
            life.enroll(SURVIVOR, Career.HUNTER, Specialty.FRONTLINE, "Serve", false, 20, false, 1, 0, 0);
        }
        life.observe(FALLEN, 2, 87, 45, false, true, 0, Routine.DECEASED);
        state.observe(FALLEN, null, false, false, 50, -1);
        assertEquals(extinct ? 0 : 1, state.citizens().stream().filter(c -> c.active()).count());
        assertNull(life.families().eligibleAdult(3, Set.of(FALLEN)));
        for (long day = 3; day <= 9; day++) {
            state = CountryState.restore(state.save());
            life = LifeState.fromJson(life.toJson());
            assertTrue(life.person(FALLEN).dead());
            register(state, RECRUIT, day, Set.of(FALLEN));
            life.enroll(RECRUIT, Career.HUNTER, Specialty.FRONTLINE, "Serve", false, 22, false, day, 0, 0);
            assertTrue(life.beginCycle(day, List.of(FALLEN, RECRUIT, RECRUIT)));
            life.finishWork(FALLEN);
            life = LifeState.fromJson(life.toJson());
            assertEquals(RECRUIT, life.nextWork());
            life.finishWork(RECRUIT);
            assertNull(life.nextWork());
            state.advance(day, 16, Long.MAX_VALUE);
            var citizen = state.citizen(RECRUIT);
            assertEquals(1, citizen.city(), "Fresh vacancy should cover the established site on day " + day);
            assertEquals(-1, citizen.physicalCountry());
            assertEquals(3, citizen.lastMigrationCycle());
            assertEquals(extinct ? 2 : 3, state.citizenCount());
            assertEquals(state.citizenCount(), life.people().size());
            assertTrue(life.families().dependents().isEmpty());
            assertEquals(87, life.person(FALLEN).observedTraining());
            assertEquals(0, life.person(RECRUIT).observedTraining());
            assertEquals(0, life.person(RECRUIT).observedRaids());
            if (!extinct) assertEquals(0, state.citizen(SURVIVOR).city());
        }
    }

    @Test void localAddressAloneCannotGrantAssociationClearanceOrRaidReadiness() {
        var state = region();
        place(state, FALLEN, 1);
        place(state, SECOND, 1);
        var dead = Set.of(FALLEN, SECOND);
        for (var id : dead) state.observe(id, null, false, false, 50, -1);
        register(state, RECRUIT, 3, dead);
        state = CountryState.restore(state.save());
        register(state, NEXT, 4, dead);
        var civic = new CivicState();
        civic.observe(RECRUIT, false, "First", 0, "E", ACTIVE, 3);
        civic.observe(NEXT, false, "Second", 0, "E", SUSPENDED, 4);
        civic = CivicState.fromJson(civic.toJson());
        assertEquals(1, state.citizen(NEXT).city());
        assertFalse(civic.authorize(NEXT, 0, state, false, 4).allowed());
        civic.observe(NEXT, false, "Second", 0, "E", ACTIVE, 5);
        civic = CivicState.fromJson(civic.toJson());
        state.observe(RECRUIT, null, true, false, 50, -1);
        state = CountryState.restore(state.save());
        assertFalse(TacticalRaidReadiness.approveSelected(team(state, civic), 100));
        state.observe(RECRUIT, null, true, true, 50, -1);
        var ready = team(state, civic);
        assertTrue(TacticalRaidReadiness.approveSelected(ready, 100));
        assertFalse(TacticalRaidReadiness.approveSelected(ready, 1000));
        assertEquals(0, civic.registration(RECRUIT).raids());
        assertEquals(0, civic.registration(NEXT).raids());
    }

    // Fixed planning inputs only. The native GameTest uses actual availability, strength and selection.
    private static List<Member> team(CountryState state, CivicState civic) {
        return List.of(RECRUIT, NEXT).stream().map(id -> {
            var c = state.citizen(id);
            assertEquals(1, c.city());
            assertTrue(civic.authorize(id, c.residence(), state, false, 5).allowed());
            return new Member(id, Role.FIGHTER, 80, 0, c.active() && c.available());
        }).toList();
    }

    @Test void busyResidentsCountAndEmptySitesWinBeforePartialShortages() {
        var state = region();
        place(state, FALLEN, 1);
        place(state, SECOND, 1);
        place(state, SURVIVOR, 1);
        state.observe(SURVIVOR, null, true, false, 50, -1);
        var other = new UUID(41, 6);
        place(state, other, 2);
        var dead = Set.of(FALLEN, SECOND, other);
        register(state, RECRUIT, 3, dead);
        assertEquals(2, state.citizen(RECRUIT).city());
        register(state, NEXT, 4, dead);
        assertEquals(1, state.citizen(NEXT).city());
        register(state, new UUID(41, 7), 5, dead);
        assertEquals(0, state.citizen(new UUID(41, 7)).city());
    }

    @Test void preexistingHomesAndNativePlacementWinAndPolicyCanDecline() {
        var state = region();
        place(state, FALLEN, 1);
        place(state, SURVIVOR, 0);
        var before = state.changes();
        IndependentResidence.register(state, SURVIVOR, 3, () -> fail("Existing address"), id -> DEAD);
        assertEquals(before, state.changes());
        IndependentResidence.register(state, RECRUIT, 3, () -> place(state, RECRUIT, 0), id -> id.equals(FALLEN) ? DEAD : LIVING);
        assertEquals(0, state.citizen(RECRUIT).city());
        assertEquals(-1, state.citizen(RECRUIT).lastMigrationCycle());
        var country = state.country(0);
        state.edit(0, country.name(), country.cities().getFirst().name(),
                new CountryModel.Policy(country.policy().border(), false, true));
        register(state, NEXT, 3, Set.of(FALLEN));
        assertEquals(0, state.citizen(NEXT).city());
        assertEquals(-1, state.citizen(NEXT).lastMigrationCycle());
    }

    @Test void noCrossBorderPlacementOrReassignmentOnReplay() {
        var state = new CountryState(56, new CountryConfig(2, 4096, 3));
        var reference = CountryState.restore(state.save());
        int home = reference.enroll(RECRUIT, false, "Test", 0, 0, false, null, 3).nationality();
        var foreign = state.country(1 - home).cities().get(1);
        state.enroll(FALLEN, false, "Test", foreign.x(), foreign.z(), true, null, 1);
        register(state, RECRUIT, 3, Set.of(FALLEN));
        assertEquals(reference.citizen(RECRUIT), state.citizen(RECRUIT));
        var local = state.country(home).cities().get(2);
        state.enroll(SECOND, false, "Test", local.x(), local.z(), true, null, 4);
        state = CountryState.restore(state.save());
        register(state, RECRUIT, 5, Set.of(FALLEN, SECOND));
        assertEquals(reference.citizen(RECRUIT), state.citizen(RECRUIT));
    }

    @Test void capitalAndRegionalLossesInSameBatchAreCountedOnceInSiteOrder() {
        var state = region();
        place(state, FALLEN, 0);
        place(state, SECOND, 1);
        for (var id : List.of(RECRUIT, NEXT)) {
            IndependentResidence.register(state, id, 3,
                    () -> state.enroll(id, false, "Test", 0, 0, false, null, 3),
                    other -> other.equals(FALLEN) || other.equals(SECOND) ? DEAD : LIVING);
        }
        assertEquals(0, state.citizen(RECRUIT).city());
        assertEquals(1, state.citizen(NEXT).city());
    }

    @Test void missingProfileDuringReconciliationCannotFreeTheLastLocalPlace() {
        for (boolean returnedFirst : List.of(false, true)) {
            var original = region();
            place(original, FALLEN, 1);
            place(original, SURVIVOR, 1);
            original.observe(FALLEN, null, false, false, 50, -1);
            // A sweep without a profile marks even a living citizen inactive.
            original.observe(SURVIVOR, null, false, false, 50, -1);
            var state = CountryState.restore(original.save());
            if (returnedFirst) state.observe(SURVIVOR, null, true, false, 50, -1);
            IndependentResidence.register(state, RECRUIT, 3,
                    () -> state.enroll(RECRUIT, false, "Test", 0, 0, false, null, 3),
                    id -> id.equals(FALLEN) ? DEAD : returnedFirst ? LIVING : UNKNOWN);
            // The ordinary population owner can still enroll its candidate at the default home.
            state.enroll(RECRUIT, false, "Test", 0, 0, false, null, 3);
            var restored = CountryState.restore(state.save());
            restored.observe(SURVIVOR, null, true, false, 50, -1);
            register(restored, RECRUIT, 4, Set.of(FALLEN));
            assertEquals(0, restored.citizen(RECRUIT).city());
            assertEquals(-1, restored.citizen(RECRUIT).lastMigrationCycle());
            assertEquals(1, restored.citizen(SURVIVOR).city());
            assertTrue(restored.citizen(SURVIVOR).active());
            assertFalse(restored.citizen(SURVIVOR).available());
            assertEquals(-1, restored.citizen(SURVIVOR).physicalCountry());
            assertEquals(3, restored.citizenCount());
        }
    }

    @Test void unresolvedResidentReservesOnlyOnePlaceAndLaterConfirmedLossStillCounts() {
        var initial = region();
        for (var id : List.of(FALLEN, SECOND, SURVIVOR)) {
            place(initial, id, 1);
            initial.observe(id, null, false, false, 50, -1);
        }
        var state = CountryState.restore(initial.save());
        for (var applicant : List.of(RECRUIT, NEXT)) {
            IndependentResidence.register(state, applicant, 3,
                    () -> state.enroll(applicant, false, "Test", 0, 0, false, null, 3),
                    id -> id.equals(SURVIVOR) ? UNKNOWN : id.equals(RECRUIT) ? LIVING : DEAD);
            state.enroll(applicant, false, "Test", 0, 0, false, null, 3);
        }
        var restored = CountryState.restore(state.save());
        assertEquals(1, restored.citizen(RECRUIT).city());
        assertEquals(0, restored.citizen(NEXT).city());
        var civic = new CivicState();
        civic.observe(SURVIVOR, false, "Resident", 0, "E", DECEASED, 4);
        var saved = CivicState.fromJson(civic.toJson());
        var life = new LifeState();
        assertFalse(IndependentResidence.recordedLoss(SURVIVOR, 3, life, saved));
        assertTrue(IndependentResidence.recordedLoss(SURVIVOR, 4, life, saved));
        var later = new UUID(41, 9);
        IndependentResidence.register(restored, later, 4,
                () -> restored.enroll(later, false, "Test", 0, 0, false, null, 4),
                id -> id.equals(FALLEN) || id.equals(SECOND)
                        || IndependentResidence.recordedLoss(id, 4, life, saved) ? DEAD : LIVING);
        assertEquals(1, restored.citizen(later).city());
        assertEquals(-1, restored.citizen(later).physicalCountry());
        assertFalse(restored.citizen(SURVIVOR).active());
    }

    @Test void knownRetirementNeitherCreatesALossNorReservesAnotherHuntersPlace() {
        var state = region();
        place(state, SURVIVOR, 1);
        state.observe(SURVIVOR, null, false, false, 50, -1);
        IndependentResidence.register(state, RECRUIT, 3, () -> fail("Retirement alone"),
                id -> IndependentResidence.Resident.RETIRED);
        place(state, FALLEN, 1);
        IndependentResidence.register(state, RECRUIT, 4,
                () -> state.enroll(RECRUIT, false, "Test", 0, 0, false, null, 4),
                id -> id.equals(FALLEN) ? DEAD : IndependentResidence.Resident.RETIRED);
        assertEquals(1, state.citizen(RECRUIT).city());
        assertFalse(state.citizen(SURVIVOR).active());
    }

    @Test void missingRetiredAndPlayerRecordsAreNotEvidenceOfLoss() {
        var state = region();
        place(state, FALLEN, 1);
        state.observe(FALLEN, null, false, false, 50, -1);
        var site = state.country(0).cities().get(2);
        state.enroll(SURVIVOR, true, "Player", site.x(), site.z(), true, null, 1);
        IndependentResidence.register(state, RECRUIT, 3, () -> fail("No confirmed shortage"),
                id -> id.equals(SURVIVOR) ? DEAD : UNKNOWN);
        assertNull(state.citizen(RECRUIT));
    }
}
