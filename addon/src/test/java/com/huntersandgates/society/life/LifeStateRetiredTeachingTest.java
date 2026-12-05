package com.huntersandgates.society.life;

import com.google.gson.JsonElement;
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

/**
 * Original LifeState policy, serialization and transaction checkpoints. Calls to
 * completeLesson model an already completed native transaction; these tests do
 * not establish native retirement, tuition payment, fatigue or live eligibility.
 */
class LifeStateRetiredTeachingTest {
    private static final UUID TEACHER = id(1);
    private static final UUID PUPIL = id(2);
    private static final LivingTimeSettings FAST = new LivingTimeSettings(true, 1, 1, 1, 1);

    private static UUID id(int number) { return new UUID(47, number); }

    private static LifeState people(int count) {
        LifeState state = new LifeState();
        for (int i = 1; i <= count; i++) {
            state.enroll(id(i), Career.HUNTER, Specialty.FRONTLINE, "Teach and learn", false, 24, false, 0, 0, 0);
            state.observe(id(i), 0, 0, 0, true, false, 0, Routine.AVAILABLE);
        }
        assertTrue(state.changeCareer(TEACHER, Career.INSTRUCTOR, 1));
        return state;
    }

    private static LifeState retired(int count) {
        LifeState state = people(count);
        assertTrue(state.observe(TEACHER, 5, 0, 0, false, false, 0, Routine.RETIRED));
        return state;
    }

    private static LifeState enabled(int count) {
        LifeState state = retired(count);
        assertTrue(state.retiredTeaching(true));
        return state;
    }

    private static JsonObject json(LifeState state) {
        return JsonParser.parseString(state.toJson()).getAsJsonObject();
    }

    private static JsonObject person(JsonObject root, UUID id) {
        for (JsonElement item : root.getAsJsonArray("people")) {
            JsonObject row = item.getAsJsonObject();
            if (id.toString().equals(row.get("id").getAsString())) return row;
        }
        throw new AssertionError("Missing original biography " + id);
    }

    private static int lessons(LifeState state) {
        return state.academies().stream().mapToInt(Academy::completedLessons).sum();
    }

    @Test void defaultOffReadsAndRejectedLessonsDoNotAdoptOrChangeLegacyState() {
        LifeState state = retired(2);
        String before = state.toJson();
        long changes = state.changes();
        assertEquals(2, json(state).get("schema").getAsInt());
        assertFalse(json(state).has("retiredTeaching"));
        assertFalse(state.retiredTeachingEnabled());
        assertFalse(state.retiredTeaching(false));
        assertTrue(state.candidateMentors(0, Specialty.FRONTLINE).isEmpty());
        assertFalse(state.assignMentor(PUPIL, TEACHER, 6));
        assertFalse(state.canCompleteLesson(PUPIL, TEACHER, 6));
        assertFalse(state.completeLesson(PUPIL, TEACHER, 6, 1));
        state.registerInstructor(TEACHER);
        assertEquals(changes, state.changes());
        assertEquals(before, state.toJson());
        assertEquals(before, LifeState.fromJson(before).toJson());
    }

    @Test void schemaOneAndTwoRemainDefaultOffWithTheOriginalCanonicalWriter() {
        LifeState state = people(2);
        JsonObject schemaTwo = json(state);
        JsonObject schemaOne = schemaTwo.deepCopy();
        schemaOne.addProperty("schema", 1);
        schemaOne.remove("playerAcademies");
        for (JsonObject legacy : List.of(schemaOne, schemaTwo)) {
            LifeState loaded = LifeState.fromJson(legacy.toString());
            assertFalse(loaded.retiredTeachingEnabled());
            assertFalse(loaded.retiredTeaching(false));
            assertEquals(schemaTwo, json(loaded));
            assertTrue(loaded.assignMentor(PUPIL, TEACHER, 2));
        }
    }

    @Test void explicitAdoptionAndDisableReindexWithoutChangingOriginalBiographies() {
        LifeState state = retired(3);
        assertTrue(state.changeCareer(id(3), Career.INSTRUCTOR, 1));
        JsonElement originalPeople = json(state).get("people").deepCopy();
        long before = state.changes();
        assertEquals(List.of(id(3)), state.candidateMentors(0, Specialty.FRONTLINE));
        assertTrue(state.retiredTeaching(true));
        assertEquals(before + 1, state.changes());
        assertEquals(Set.of(TEACHER, id(3)), Set.copyOf(state.candidateMentors(0, Specialty.FRONTLINE)));
        assertEquals(4, json(state).get("schema").getAsInt());
        assertTrue(json(state).get("retiredTeaching").getAsBoolean());
        assertEquals(originalPeople, json(state).get("people"));
        String adopted = state.toJson();
        assertFalse(state.retiredTeaching(true));
        assertEquals(adopted, state.toJson());
        assertEquals(adopted, LifeState.fromJson(adopted).toJson());

        assertTrue(state.retiredTeaching(false));
        assertEquals(List.of(id(3)), state.candidateMentors(0, Specialty.FRONTLINE));
        assertEquals(originalPeople, json(state).get("people"));
        LifeState disabled = LifeState.fromJson(state.toJson());
        assertFalse(disabled.retiredTeachingEnabled());
        assertEquals(4, json(disabled).get("schema").getAsInt());
        assertFalse(json(disabled).get("retiredTeaching").getAsBoolean());
        assertEquals(List.of(id(3)), disabled.candidateMentors(0, Specialty.FRONTLINE));
        assertNull(disabled.civilAging());
    }

    @Test void regionalCandidatesDistinguishActiveInactiveDeadAndOtherCareers() {
        LifeState state = people(5);
        for (int i : new int[]{2, 3, 5}) assertTrue(state.changeCareer(id(i), Career.INSTRUCTOR, 1));
        state.observe(id(2), 5, 0, 0, false, false, 0, Routine.RETIRED);
        state.observe(id(3), 5, 0, 0, false, true, 0, Routine.DECEASED);
        state.observe(id(4), 5, 0, 0, false, false, 0, Routine.RETIRED);
        state.observe(id(5), 5, 0, 0, true, false, 1, Routine.AVAILABLE);
        state.enroll(id(6), Career.INSTRUCTOR, Specialty.ARCANE, "Teach", false, 24, false, 0, 0, 0);
        state.observe(id(6), 5, 0, 0, true, false, 0, Routine.AVAILABLE);
        assertEquals(List.of(TEACHER), state.candidateMentors(0, Specialty.FRONTLINE));
        assertTrue(state.retiredTeaching(true));
        assertEquals(Set.of(TEACHER, id(2)), Set.copyOf(state.candidateMentors(0, Specialty.FRONTLINE)));
        assertEquals(List.of(id(5)), state.candidateMentors(1, Specialty.FRONTLINE));
        assertEquals(List.of(id(6)), state.candidateMentors(0, Specialty.ARCANE));
        assertTrue(state.candidateMentors(-1, Specialty.FRONTLINE).isEmpty());
        assertEquals(state.toJson(), LifeState.fromJson(state.toJson()).toJson());
    }

    @Test void optInDoesNotReviveTheTeacherOrAuthorizeOtherProfessionalWork() {
        LifeState state = enabled(2);
        String before = state.toJson();
        assertFalse(state.canRecordProfessionalWork(TEACHER, 6));
        assertFalse(state.recordProfessionalWork(TEACHER, 6));
        assertFalse(state.changeCareer(TEACHER, Career.HUNTER, 6));
        state.working(TEACHER, 6);
        assertFalse(state.person(TEACHER).active());
        assertFalse(state.person(TEACHER).dead());
        assertEquals(Career.INSTRUCTOR, state.person(TEACHER).career());
        assertEquals(Routine.RETIRED, state.publicView(TEACHER).routine());
        assertEquals(before, state.toJson());
    }

    @Test void twoCompletedPupilTransactionsShareOneOriginalTeacherWorkCheckpoint() {
        LifeState state = enabled(3);
        assertTrue(state.assignMentor(PUPIL, TEACHER, 6));
        assertTrue(state.assignMentor(id(3), TEACHER, 6));
        assertTrue(state.completeLesson(PUPIL, TEACHER, 7, 1));
        assertTrue(state.completeLesson(id(3), TEACHER, 7, 1));
        assertEquals(2, lessons(state));
        assertEquals(1, state.person(TEACHER).workDays());
        assertEquals(7, state.person(TEACHER).lastWorkCycle());
        assertEquals(0, state.person(TEACHER).observedTraining());
        assertFalse(state.person(TEACHER).active());
        assertEquals(Routine.RETIRED, state.publicView(TEACHER).routine());
        for (UUID pupil : List.of(PUPIL, id(3))) {
            assertEquals(1, state.person(pupil).lessons());
            assertEquals(7, state.person(pupil).lessonCycle());
            assertEquals(7, state.person(pupil).nativeTrainingCycle());
        }
        LifeState loaded = LifeState.fromJson(state.toJson());
        String beforeReplay = loaded.toJson();
        assertFalse(loaded.completeLesson(PUPIL, TEACHER, 7, 2));
        assertFalse(loaded.completeLesson(PUPIL, TEACHER, 8, 1));
        assertEquals(beforeReplay, loaded.toJson());
        assertTrue(loaded.completeLesson(PUPIL, TEACHER, 8, 2));
        assertEquals(2, loaded.person(TEACHER).workDays());
        assertEquals(3, lessons(loaded));
    }

    @Test void teacherWorkCountSaturatesWithoutLosingTheOriginalReplayCheckpoint() {
        LifeState state = enabled(2);
        assertTrue(state.assignMentor(PUPIL, TEACHER, 6));
        JsonObject saved = json(state);
        person(saved, TEACHER).addProperty("workDays", Integer.MAX_VALUE);
        person(saved, TEACHER).addProperty("lastWorkCycle", 6);
        LifeState loaded = LifeState.fromJson(saved.toString());
        assertTrue(loaded.completeLesson(PUPIL, TEACHER, 7, 1));
        assertEquals(Integer.MAX_VALUE, loaded.person(TEACHER).workDays());
        assertEquals(7, loaded.person(TEACHER).lastWorkCycle());
        LifeState restored = LifeState.fromJson(loaded.toJson());
        assertFalse(restored.completeLesson(PUPIL, TEACHER, 7, 2));
        assertTrue(restored.completeLesson(PUPIL, TEACHER, 8, 2));
        assertEquals(Integer.MAX_VALUE, restored.person(TEACHER).workDays());
        assertEquals(8, restored.person(TEACHER).lastWorkCycle());
    }

    @Test void disableImmediatelyBlocksExistingMentorshipAndDoesNotBankNativeTraining() {
        LifeState state = enabled(2);
        assertTrue(state.assignMentor(PUPIL, TEACHER, 6));
        assertTrue(state.completeLesson(PUPIL, TEACHER, 7, 1));
        assertTrue(state.retiredTeaching(false));
        assertEquals(TEACHER, state.person(PUPIL).mentor());
        String disabled = state.toJson();
        assertFalse(state.canCompleteLesson(PUPIL, TEACHER, 8));
        assertFalse(state.completeLesson(PUPIL, TEACHER, 8, 2));
        assertEquals(disabled, state.toJson());
        state.recordNativeTraining(PUPIL, 8, 2);
        LifeState loaded = LifeState.fromJson(state.toJson());
        assertFalse(loaded.retiredTeachingEnabled());
        assertTrue(loaded.retiredTeaching(true));
        assertFalse(loaded.canCompleteLesson(PUPIL, TEACHER, 8));
        assertFalse(loaded.completeLesson(PUPIL, TEACHER, 9, 2));
        assertTrue(loaded.completeLesson(PUPIL, TEACHER, 9, 3));
        assertEquals(2, loaded.person(PUPIL).lessons());
        assertEquals(3, loaded.person(PUPIL).observedTraining());
        assertEquals(2, loaded.person(TEACHER).workDays());
    }

    @Test void originalFourPupilCapacitySurvivesReloadDisableAndRelease() {
        LifeState state = enabled(6);
        for (int i = 2; i <= 5; i++) assertTrue(state.assignMentor(id(i), TEACHER, 6));
        assertFalse(state.assignMentor(id(6), TEACHER, 6));
        LifeState loaded = LifeState.fromJson(state.toJson());
        assertFalse(loaded.assignMentor(id(6), TEACHER, 7));
        loaded.retiredTeaching(false);
        loaded.retiredTeaching(true);
        assertFalse(loaded.assignMentor(id(6), TEACHER, 7));
        loaded.releaseMentor(PUPIL, 7);
        assertTrue(loaded.assignMentor(id(6), TEACHER, 7));
        assertNull(loaded.person(PUPIL).mentor());
        assertEquals(TEACHER, loaded.person(id(6)).mentor());

        JsonObject excessive = json(loaded);
        person(excessive, PUPIL).addProperty("mentor", TEACHER.toString());
        assertThrows(IllegalArgumentException.class, () -> LifeState.fromJson(excessive.toString()));
    }

    @Test void retirementPermissionDoesNotBypassResidenceSpecialtyOrNativeDeathObservations() {
        LifeState state = enabled(3);
        assertFalse(state.assignMentor(TEACHER, TEACHER, 6));
        state.observe(PUPIL, 6, 0, 0, true, false, 1, Routine.AVAILABLE);
        assertFalse(state.assignMentor(PUPIL, TEACHER, 6));
        state.enroll(id(4), Career.HUNTER, Specialty.ARCANE, "Learn", false, 24, false, 0, 0, 0);
        state.observe(id(4), 6, 0, 0, true, false, 0, Routine.AVAILABLE);
        assertFalse(state.assignMentor(id(4), TEACHER, 6));
        assertTrue(state.assignMentor(id(3), TEACHER, 6));
        state.observe(TEACHER, 7, 0, 0, false, true, 0, Routine.DECEASED);
        assertTrue(state.candidateMentors(0, Specialty.FRONTLINE).isEmpty());
        String deceased = state.toJson();
        assertFalse(state.canCompleteLesson(id(3), TEACHER, 8));
        assertFalse(state.completeLesson(id(3), TEACHER, 8, 1));
        assertEquals(deceased, state.toJson());
        assertTrue(LifeState.fromJson(deceased).person(TEACHER).dead());
    }

    @Test void historicalAcademyRosterIsRetainedButCannotOverrideDisabledEligibility() {
        LifeState state = enabled(2);
        state.registerInstructor(TEACHER);
        assertEquals(List.of(TEACHER), state.academies().iterator().next().instructors());
        assertTrue(state.retiredTeaching(false));
        LifeState loaded = LifeState.fromJson(state.toJson());
        assertEquals(List.of(TEACHER), loaded.academies().iterator().next().instructors());
        assertTrue(loaded.candidateMentors(0, Specialty.FRONTLINE).isEmpty());
        assertFalse(loaded.assignMentor(PUPIL, TEACHER, 6));
        String before = loaded.toJson();
        loaded.registerInstructor(TEACHER);
        assertEquals(before, loaded.toJson());
    }

    @Test void originalPaidLessonCertificateThresholdAndReplayRulesRemainAuthoritative() {
        LifeState state = enabled(2);
        assertTrue(state.assignMentor(PUPIL, TEACHER, 6));
        for (int n = 1; n <= 8; n++) {
            long cycle = 6L + n;
            assertTrue(state.completeLesson(PUPIL, TEACHER, cycle, n));
            var earned = state.assessPaidLesson(PUPIL, TEACHER, cycle, n, 0, 0);
            if (n < 8) assertNull(earned);
            else assertEquals(AcademyQualifications.Tier.FOUNDATIONS, earned.tier());
            assertNull(state.assessPaidLesson(PUPIL, TEACHER, cycle, n, 0, 0));
        }
        LifeState loaded = LifeState.fromJson(state.toJson());
        assertEquals(state.person(PUPIL).credential(), loaded.person(PUPIL).credential());
        assertEquals(8, loaded.person(PUPIL).lessons());
        assertEquals(8, loaded.person(TEACHER).workDays());
        assertFalse(loaded.completeLesson(PUPIL, TEACHER, 14, 9));
        assertFalse(loaded.person(TEACHER).active());
    }

    @Test void schemaFourRequiresAnExplicitBooleanAndRejectsUnknownOrFutureData() {
        JsonObject valid = json(enabled(2));
        JsonObject missing = valid.deepCopy(); missing.remove("retiredTeaching");
        assertThrows(IllegalArgumentException.class, () -> LifeState.fromJson(missing.toString()));
        for (String malformed : List.of("null", "0", "1", "\"true\"", "[]", "{}")) {
            JsonObject row = valid.deepCopy(); row.add("retiredTeaching", JsonParser.parseString(malformed));
            assertThrows(IllegalArgumentException.class, () -> LifeState.fromJson(row.toString()), malformed);
        }
        for (String malformed : List.of("5", "4.5", "\"4\"", "null")) {
            JsonObject row = valid.deepCopy(); row.add("schema", JsonParser.parseString(malformed));
            assertThrows(IllegalArgumentException.class, () -> LifeState.fromJson(row.toString()), malformed);
        }
        JsonObject unknown = valid.deepCopy(); unknown.addProperty("unknownTeachingPolicy", true);
        assertThrows(IllegalArgumentException.class, () -> LifeState.fromJson(unknown.toString()));
        for (int older : new int[]{1, 2, 3}) {
            JsonObject downgraded = valid.deepCopy(); downgraded.addProperty("schema", older);
            if (older == 1) downgraded.remove("playerAcademies");
            assertThrows(IllegalArgumentException.class, () -> LifeState.fromJson(downgraded.toString()));
        }
        JsonObject deadActive = valid.deepCopy(); person(deadActive, TEACHER).addProperty("active", true);
        person(deadActive, TEACHER).addProperty("dead", true);
        assertThrows(IllegalArgumentException.class, () -> LifeState.fromJson(deadActive.toString()));
    }

    @Test void civilChronologyAndFractionalLegacyAgeSurviveIndependentTeachingAdoption() {
        LifeState state = retired(2);
        var point = new CivilAgingState.Observation(id(100), 1, FAST,
                CalendarPosition.fromNativeDayTime(0), 1_000, 20);
        assertTrue(state.adoptCivilAging(id(101), point));
        assertEquals(3, json(state).get("schema").getAsInt());
        String civilOnly = state.toJson();
        assertFalse(state.retiredTeaching(false));
        assertEquals(civilOnly, state.toJson());
        long ticks = 365 * FAST.cycleTicks();
        state.civilAging().observe(new CivilAgingState.Observation(point.epoch(), point.settingsRevision(), FAST,
                point.position().advance(ticks, FAST), point.gameTime() + ticks, point.nativeCycle()));
        assertEquals(CivilAgeFraction.of(151, 6), state.civilAging().exactYears(TEACHER));
        JsonElement chronology = json(state).get("civilAging").deepCopy();
        JsonElement family = json(state).get("families").deepCopy();
        JsonElement biographies = json(state).get("people").deepCopy();
        assertTrue(state.retiredTeaching(true));
        assertEquals(4, json(state).get("schema").getAsInt());
        assertTrue(state.retiredTeaching(false));
        LifeState loaded = LifeState.fromJson(state.toJson());
        loaded.validateCivilNativeCycle(20);
        assertEquals(chronology, json(loaded).get("civilAging"));
        assertEquals(family, json(loaded).get("families"));
        assertEquals(biographies, json(loaded).get("people"));
        assertEquals(CivilAgeFraction.of(151, 6), loaded.civilAging().exactYears(TEACHER));
        assertFalse(loaded.person(TEACHER).active());
        assertFalse(loaded.retiredTeachingEnabled());
        assertEquals(4, json(loaded).get("schema").getAsInt());
    }

    @Test void schemaFourCannotDropOrReplaceAnAlreadyAdoptedCivilOwner() {
        LifeState state = enabled(2);
        var point = new CivilAgingState.Observation(id(100), 1, FAST,
                CalendarPosition.fromNativeDayTime(0), 1_000, 20);
        assertTrue(state.adoptCivilAging(id(101), point));
        JsonObject missing = json(state); missing.remove("civilAging");
        assertThrows(IllegalArgumentException.class, () -> LifeState.fromJson(missing.toString()));
        JsonObject malformed = json(state); malformed.add("civilAging", new JsonObject());
        assertThrows(IllegalArgumentException.class, () -> LifeState.fromJson(malformed.toString()));
        JsonObject downgraded = json(state); downgraded.addProperty("schema", 2); downgraded.remove("retiredTeaching");
        assertThrows(IllegalArgumentException.class, () -> LifeState.fromJson(downgraded.toString()));
    }
}
