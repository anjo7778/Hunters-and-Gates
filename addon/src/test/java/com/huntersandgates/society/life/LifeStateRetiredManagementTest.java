package com.huntersandgates.society.life;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.huntersandgates.evolution.time.CalendarPosition;
import com.huntersandgates.evolution.time.LivingTimeSettings;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static com.huntersandgates.society.life.LifeState.*;
import static org.junit.jupiter.api.Assertions.*;

/** Model boundaries only. Actual payment, original retirement and current-owner checks require native cases. */
class LifeStateRetiredManagementTest {
    private static final UUID MANAGER = new UUID(48, 1);
    private static LifeState worker(Career career, boolean active, boolean dead) {
        var state = new LifeState();
        state.enroll(MANAGER, career, Specialty.FRONTLINE, "Manage accounts", false, 25, false, 4, 0, 0);
        state.observe(MANAGER, 5, 0, 0, active, dead, 0, dead ? Routine.DECEASED : active ? Routine.AVAILABLE : Routine.RETIRED);
        return state;
    }
    private static LifeState retired() { return worker(Career.RESEARCHER, false, false); }
    private static JsonObject json(LifeState state) { return JsonParser.parseString(state.toJson()).getAsJsonObject(); }

    @Test void defaultOffReadsAndRejectedWorkPreserveLegacyBytes() {
        var state = retired(); String before = state.toJson(); long changes = state.changes();
        assertFalse(state.retiredManagementEnabled());
        assertFalse(state.retiredManagement(false));
        assertFalse(state.permitsRetiredManagement(MANAGER));
        assertFalse(state.recordRetiredManagementWork(MANAGER, 6));
        assertEquals(2, json(state).get("schema").getAsInt());
        assertFalse(json(state).has("retiredManagement"));
        assertEquals(before, state.toJson()); assertEquals(changes, state.changes());
        assertEquals(before, LifeState.fromJson(before).toJson());
    }

    @Test void schemaOneAndTwoDoNotSilentlyAdoptManagement() {
        JsonObject original = json(retired()); JsonObject legacy = original.deepCopy();
        legacy.addProperty("schema", 1); legacy.remove("playerAcademies");
        for (var source : List.of(original, legacy)) {
            var loaded = LifeState.fromJson(source.toString());
            assertFalse(loaded.retiredManagementEnabled());
            assertFalse(loaded.retiredManagement(false));
            assertEquals(original, json(loaded));
        }
    }

    @Test void independentAdoptionAndPausePreserveEveryBiographyAndExistingCheckpoint() {
        var state = retired(); JsonObject before = json(state); long changes = state.changes();
        assertTrue(state.retiredManagement(true));
        assertEquals(changes + 1, state.changes());
        JsonObject expected = before.deepCopy(); expected.addProperty("schema", 5); expected.addProperty("retiredManagement", true);
        assertEquals(expected, json(state));
        assertFalse(state.retiredManagement(true));
        assertEquals(changes + 1, state.changes());
        assertEquals(expected, json(LifeState.fromJson(state.toJson())));
        assertTrue(state.retiredManagement(false));
        expected.addProperty("retiredManagement", false);
        assertEquals(expected, json(LifeState.fromJson(state.toJson())));
        assertFalse(state.retiredTeachingEnabled());
        assertFalse(json(state).has("retiredTeaching"));
    }

    @Test void teachingAndManagementChoicesRemainIndependentInBothOrders() {
        var teachingFirst = retired(); teachingFirst.retiredTeaching(true);
        String schemaFour = teachingFirst.toJson();
        assertFalse(teachingFirst.retiredManagement(false));
        assertEquals(schemaFour, teachingFirst.toJson());
        assertEquals(schemaFour, LifeState.fromJson(schemaFour).toJson());
        teachingFirst.retiredManagement(true); teachingFirst.retiredManagement(false);
        var restored = LifeState.fromJson(teachingFirst.toJson());
        assertTrue(restored.retiredTeachingEnabled()); assertFalse(restored.retiredManagementEnabled());
        assertEquals(5, json(restored).get("schema").getAsInt());

        var managementFirst = retired(); managementFirst.retiredManagement(true);
        managementFirst.retiredTeaching(true); managementFirst.retiredTeaching(false);
        restored = LifeState.fromJson(managementFirst.toJson());
        assertTrue(restored.retiredManagementEnabled()); assertFalse(restored.retiredTeachingEnabled());
        assertTrue(json(restored).has("retiredTeaching"));
    }

    @Test void onlyTheExistingThreeManagerCareersAdmitInactiveLivingBiographies() {
        var allowed = Set.of(Career.ASSOCIATION, Career.CIVILIAN, Career.RESEARCHER);
        for (var career : Career.values()) {
            var state = worker(career, false, false); state.retiredManagement(true);
            assertEquals(allowed.contains(career), state.permitsRetiredManagement(MANAGER), career.name());
            assertEquals(allowed.contains(career), state.recordRetiredManagementWork(MANAGER, 6), career.name());
        }
        for (var state : List.of(worker(Career.RESEARCHER, true, false), worker(Career.RESEARCHER, false, true), new LifeState())) {
            state.retiredManagement(true); String before = state.toJson();
            assertFalse(state.permitsRetiredManagement(MANAGER));
            assertFalse(state.recordRetiredManagementWork(MANAGER, 6));
            assertEquals(before, state.toJson());
        }
    }

    @Test void onePaidWorkDayUsesTheExistingCheckpointAcrossReopenAndReplay() {
        var state = retired(); state.retiredManagement(true);
        assertFalse(state.recordRetiredManagementWork(MANAGER, 3));
        assertTrue(state.recordRetiredManagementWork(MANAGER, 6));
        assertEquals(1, state.person(MANAGER).workDays());
        assertEquals(6, state.person(MANAGER).lastWorkCycle());
        var restored = LifeState.fromJson(state.toJson()); String before = restored.toJson();
        assertFalse(restored.recordRetiredManagementWork(MANAGER, 5));
        assertFalse(restored.recordRetiredManagementWork(MANAGER, 6));
        assertEquals(before, restored.toJson());
        assertTrue(restored.recordRetiredManagementWork(MANAGER, 7));
        assertEquals(2, restored.person(MANAGER).workDays());
        assertEquals(0, restored.person(MANAGER).observedTraining());
        assertEquals(0, restored.person(MANAGER).observedRaids());
    }

    @Test void retirementDoesNotResetEarlierProfessionalWorkOrGrantGenericActivity() {
        var state = worker(Career.RESEARCHER, true, false);
        assertTrue(state.recordProfessionalWork(MANAGER, 6));
        state.observe(MANAGER, 6, 0, 0, false, false, 0, Routine.RETIRED);
        state.retiredManagement(true); String before = state.toJson();
        assertFalse(state.recordRetiredManagementWork(MANAGER, 6));
        assertFalse(state.canRecordProfessionalWork(MANAGER, 7));
        assertFalse(state.recordProfessionalWork(MANAGER, 7));
        assertFalse(state.changeCareer(MANAGER, Career.HUNTER, 7));
        state.working(MANAGER, 7);
        assertEquals(before, state.toJson());
        assertEquals(Routine.RETIRED, state.publicView(MANAGER).routine());
        assertFalse(state.person(MANAGER).active());
        assertTrue(state.recordRetiredManagementWork(MANAGER, 7));
        assertEquals(2, state.person(MANAGER).workDays());
    }

    @Test void pauseRetainsWorkAndRejectsNewManagementWithoutChangingRetirement() {
        var state = retired(); state.retiredManagement(true);
        assertTrue(state.recordRetiredManagementWork(MANAGER, 6));
        state.retiredManagement(false); String before = state.toJson();
        assertFalse(state.permitsRetiredManagement(MANAGER));
        assertFalse(state.recordRetiredManagementWork(MANAGER, 7));
        assertEquals(before, state.toJson());
        var restored = LifeState.fromJson(before); restored.retiredManagement(true);
        assertFalse(restored.recordRetiredManagementWork(MANAGER, 6));
        assertEquals(1, restored.person(MANAGER).workDays());
        assertFalse(restored.person(MANAGER).active());
    }

    @Test void saturatedWorkCountStillAdvancesItsOriginalReplayCheckpoint() {
        var state = retired(); state.retiredManagement(true); JsonObject saved = json(state);
        JsonObject person = saved.getAsJsonArray("people").get(0).getAsJsonObject();
        person.addProperty("workDays", Integer.MAX_VALUE); person.addProperty("lastWorkCycle", 6);
        var restored = LifeState.fromJson(saved.toString());
        assertTrue(restored.recordRetiredManagementWork(MANAGER, 7));
        assertEquals(Integer.MAX_VALUE, restored.person(MANAGER).workDays());
        assertEquals(7, restored.person(MANAGER).lastWorkCycle());
        assertFalse(LifeState.fromJson(restored.toJson()).recordRetiredManagementWork(MANAGER, 7));
    }

    @Test void civilChronologyAndFamilyOwnerSurviveIndependentManagementAdoption() {
        var state = retired(); var settings = new LivingTimeSettings(true, 1, 1, 1, 1);
        var observation = new CivilAgingState.Observation(new UUID(48, 2), 1, settings,
                CalendarPosition.fromNativeDayTime(0), 1_000, 20);
        assertTrue(state.adoptCivilAging(new UUID(48, 3), observation));
        JsonObject before = json(state); assertEquals(3, before.get("schema").getAsInt());
        assertFalse(state.retiredManagement(false)); assertEquals(before, json(state));
        assertEquals(before, json(LifeState.fromJson(state.toJson())));
        state.retiredManagement(true); state.retiredManagement(false);
        var restored = LifeState.fromJson(state.toJson()); restored.validateCivilNativeCycle(20);
        assertEquals(before.get("civilAging"), json(restored).get("civilAging"));
        assertEquals(before.get("families"), json(restored).get("families"));
        assertEquals(before.get("people"), json(restored).get("people"));
        assertEquals(state.civilAging().exactYears(MANAGER), restored.civilAging().exactYears(MANAGER));
    }

    @Test void schemaFiveRequiresExplicitBooleanAndRejectsUnknownOrDowngradedData() {
        var state = retired(); state.retiredManagement(true); JsonObject valid = json(state);
        JsonObject missing = valid.deepCopy(); missing.remove("retiredManagement");
        assertThrows(IllegalArgumentException.class, () -> LifeState.fromJson(missing.toString()));
        for (String malformed : List.of("null", "0", "1", "\"true\"", "[]", "{}")) {
            JsonObject row = valid.deepCopy(); row.add("retiredManagement", JsonParser.parseString(malformed));
            assertThrows(IllegalArgumentException.class, () -> LifeState.fromJson(row.toString()), malformed);
        }
        for (String malformed : List.of("6", "5.5", "\"5\"", "null")) {
            JsonObject row = valid.deepCopy(); row.add("schema", JsonParser.parseString(malformed));
            assertThrows(IllegalArgumentException.class, () -> LifeState.fromJson(row.toString()), malformed);
        }
        JsonObject unknown = valid.deepCopy(); unknown.addProperty("unknownManagementPolicy", true);
        assertThrows(IllegalArgumentException.class, () -> LifeState.fromJson(unknown.toString()));
        for (int schema : new int[]{1, 2, 3, 4}) {
            JsonObject downgraded = valid.deepCopy(); downgraded.addProperty("schema", schema);
            assertThrows(IllegalArgumentException.class, () -> LifeState.fromJson(downgraded.toString()));
        }
        JsonObject invalidTeaching = valid.deepCopy(); invalidTeaching.addProperty("retiredTeaching", "true");
        assertThrows(IllegalArgumentException.class, () -> LifeState.fromJson(invalidTeaching.toString()));
    }
}
