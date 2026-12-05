package com.huntersandgates.society.life;

import com.google.gson.JsonParser;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.life.LifeState.*;

class LifeStateTest {
    private static UUID id(int number) { return new UUID(0, number); }
    private static LifeState people(int count) {
        LifeState state = new LifeState();
        for (int i = 1; i <= count; i++) {
            state.enroll(id(i), Career.HUNTER, Specialty.FRONTLINE, "Protect others", false, 24, true, 0, 0, 0);
            state.observe(id(i), 0, 0, 0, true, false, 0, Routine.AVAILABLE);
        }
        return state;
    }

    @Test void enrollingSameNativeIdentityCannotRerollBiography() {
        LifeState state = people(1); Person person = state.person(id(1));
        state.enroll(id(1), Career.RESEARCHER, Specialty.ARCANE, "Different", false, 50, false, 10, 99, 99);
        assertSame(person, state.person(id(1))); assertEquals(Career.HUNTER, person.career());
        assertEquals(0, person.observedTraining()); assertEquals(Specialty.FRONTLINE, person.specialty());
    }

    @Test void interruptedWorkResumesAndClosedWorldProducesNoCatchUp() {
        LifeState state = people(3);
        assertTrue(state.beginCycle(10, List.of(id(3), id(1), id(2))));
        assertEquals(id(1), state.nextWork()); state.finishWork(id(1));
        LifeState reloaded = LifeState.fromJson(state.toJson());
        assertEquals(2, reloaded.backlog()); assertEquals(id(2), reloaded.nextWork());
        assertFalse(reloaded.beginCycle(11, List.of(id(1))));
        reloaded.finishWork(id(2)); reloaded.finishWork(id(3));
        assertFalse(reloaded.beginCycle(10, List.of(id(1))));
        assertTrue(reloaded.beginCycle(90, List.of(id(1))));
        assertEquals(1, reloaded.backlog()); assertEquals(90, reloaded.workCycle());
        assertEquals(0, reloaded.person(id(1)).workDays());
    }

    @Test void relationshipsNeedRealEventsAndReplayCheckpointsSurviveMemoryPruning() {
        LifeState state = people(2); assertNull(state.relationship(id(1), id(2)));
        assertTrue(state.relationshipEvent(id(1), id(2), Activity.RAID_SUCCESS, 1, "native_raid", 1));
        assertFalse(state.relationshipEvent(id(2), id(1), Activity.RAID_SUCCESS, 1, "native_raid", 1));
        for (int i = 2; i <= 50; i++) assertTrue(state.relationshipEvent(id(1), id(2), Activity.TRAINING, i, "native_training", i));
        assertEquals(MAX_MEMORIES, state.person(id(1)).memories().size());
        LifeState loaded = LifeState.fromJson(state.toJson());
        assertFalse(loaded.relationshipEvent(id(1), id(2), Activity.TRAINING, 50, "native_training", 2));
        assertEquals(50, loaded.relationship(id(1), id(2)).interactions());
    }

    @Test void romanceRequiresMutualAdultChoiceAndRepeatedActualInteraction() {
        LifeState state = people(2);
        for (int i = 1; i <= 11; i++) state.relationshipEvent(id(1), id(2), Activity.RESCUE, i, "rescue", i);
        assertNull(state.person(id(1)).partner());
        state.relationshipEvent(id(1), id(2), Activity.RESCUE, 12, "rescue", 12);
        assertEquals(id(2), state.person(id(1)).partner()); assertEquals(id(1), state.person(id(2)).partner());
        assertEquals(Bond.PARTNER, state.relationship(id(1), id(2)).bond());
        assertTrue(state.publicView(id(1)).publicHistory().stream().noneMatch(m -> m.kind().equals("PARTNER")));
        LifeState unknownAge = new LifeState();
        unknownAge.enroll(id(1), Career.HUNTER, Specialty.ARCANE, "Learn", false, 0, true, 0, 0, 0);
        unknownAge.enroll(id(2), Career.HUNTER, Specialty.ARCANE, "Learn", true, 0, true, 0, 0, 0);
        for (int i = 0; i < 30; i++) unknownAge.relationshipEvent(id(1), id(2), Activity.RESCUE, i, "rescue", i);
        assertNull(unknownAge.person(id(1)).partner()); assertNull(unknownAge.person(id(2)).partner());
    }

    @Test void nativeDeathCreatesBereavementAndDoesNotEraseRelationshipHistory() {
        LifeState state = people(2);
        for (int i = 1; i <= 12; i++) state.relationshipEvent(id(1), id(2), Activity.RESCUE, i, "rescue", i);
        assertTrue(state.canSupportPartner(id(1), id(2), 13));
        assertTrue(state.partnerSupport(id(1), id(2), 13, 25));
        assertFalse(state.partnerSupport(id(1), id(2), 13, 25));
        state.observe(id(2), 14, 0, 0, false, true, 0, Routine.DECEASED);
        assertNull(state.person(id(1)).partner()); assertNull(state.person(id(2)).partner());
        assertTrue(state.person(id(1)).memories().stream().anyMatch(m -> m.kind().equals("BEREAVEMENT")));
        assertNotNull(state.relationship(id(1), id(2))); assertFalse(state.canSupportPartner(id(1), id(2), 15));
        assertEquals(state.toJson(), LifeState.fromJson(state.toJson()).toJson());
    }

    @Test void mentorNeedsCapacityCompatibilityAndActualTrainingOutcome() {
        LifeState state = people(7); assertTrue(state.changeCareer(id(1), Career.INSTRUCTOR, 1));
        for (int i = 2; i <= 5; i++) assertTrue(state.assignMentor(id(i), id(1), 2));
        assertFalse(state.assignMentor(id(6), id(1), 2));
        assertFalse(state.completeLesson(id(2), id(1), 3, 0));
        assertTrue(state.completeLesson(id(2), id(1), 3, 1));
        assertFalse(state.completeLesson(id(2), id(1), 3, 2));
        state.releaseMentor(id(2), 4); assertTrue(state.assignMentor(id(6), id(1), 4));
        assertEquals(1, state.academies().iterator().next().completedLessons());
        LifeState loaded = LifeState.fromJson(state.toJson());
        assertFalse(loaded.assignMentor(id(7), id(1), 5));
        assertEquals(List.of(id(1)), loaded.candidateMentors(0, Specialty.FRONTLINE));
    }

    @Test void immersionCareersArePersistedAdultEmploymentNotRaidingOrPowerGrants() {
        LifeState state = people(1);
        long cycle = 1;
        for (Career career : Career.values()) {
            if (!career.immersionProfession()) continue;
            assertFalse(career.combat());
            assertFalse(career.specialist());
            assertTrue(state.changeCareer(id(1), career, cycle++));
            state = LifeState.fromJson(state.toJson());
            assertEquals(career, state.person(id(1)).career());
            assertEquals(1, state.people().size());
            assertEquals(0, state.person(id(1)).observedTraining());
            assertEquals(0, state.person(id(1)).observedRaids());
        }
        assertTrue(state.changeCareer(id(1), Career.HUNTER, cycle));
        state.enroll(id(2), Career.CIVILIAN, Specialty.GENERAL, "Learn", false, 15, false, 0, 0, 0);
        assertFalse(state.changeCareer(id(2), Career.POLICE_OFFICER, 1));
        assertFalse(state.changeCareer(id(2), Career.GATE_MINER, 1));
        LifeState current = state;
        assertThrows(IllegalArgumentException.class, () -> current.enroll(id(3),
                Career.SOLDIER, Specialty.GENERAL, "Learn", false, 15, false, 0, 0, 0));
    }

    @Test void academyCertificatesRequirePaidLessonAndFieldEvidenceAndSurviveReload() {
        LifeState state = people(2);
        assertTrue(state.changeCareer(id(1), Career.INSTRUCTOR, 1));
        assertTrue(state.assignMentor(id(2), id(1), 2));
        assertNull(state.assessPaidLesson(id(2), id(1), 3, 100, 20, 10));
        for (int n = 1; n <= 40; n++) {
            long cycle = n + 2L;
            assertTrue(state.completeLesson(id(2), id(1), cycle, n));
            var earned = state.assessPaidLesson(id(2), id(1), cycle, n, n >= 20 ? 12 : 0, n >= 20 ? 6 : 0);
            if (n == 8) assertEquals(AcademyQualifications.Tier.FOUNDATIONS, earned.tier());
            else if (n == 20) assertEquals(AcademyQualifications.Tier.FIELD_READY, earned.tier());
            else if (n == 40) assertEquals(AcademyQualifications.Tier.ADVANCED, earned.tier());
            else assertNull(earned);
            assertNull(state.assessPaidLesson(id(2), id(1), cycle, n, 12, 6));
            if (n == 20) state = LifeState.fromJson(state.toJson());
        }
        var restored = LifeState.fromJson(state.toJson());
        assertEquals(state.person(id(2)).credential(), restored.person(id(2)).credential());
        assertEquals(40, restored.person(id(2)).observedTraining());
        assertEquals(40, restored.person(id(2)).lessons());
        assertEquals(AcademyQualifications.Tier.ADVANCED, restored.person(id(2)).credential().tier());
        var malformed = JsonParser.parseString(state.toJson()).getAsJsonObject();
        malformed.getAsJsonArray("people").get(1).getAsJsonObject().getAsJsonObject("credential").addProperty("nativeWins", 99);
        assertThrows(IllegalArgumentException.class, () -> LifeState.fromJson(malformed.toString()));
    }

    @Test void continuedPaidLessonsRetainTheOriginalCredentialAndNativeReplayCheckpoint() {
        LifeState state = advancedGraduate();
        var credential = state.person(id(2)).credential();
        String before = state.toJson();
        assertFalse(state.completeLesson(id(2), id(1), 43, 41));
        assertEquals(before, state.toJson());
        assertTrue(state.canCompleteLesson(id(2), id(1), 43, true));
        assertFalse(state.completeLesson(id(2), id(1), 43, 40, true));
        assertTrue(state.completeLesson(id(2), id(1), 43, 41, true));
        assertNull(state.assessPaidLesson(id(2), id(1), 43, 41, 12, 6));
        assertSame(credential, state.person(id(2)).credential());
        assertEquals(41, state.person(id(2)).lessons());
        assertEquals(41, state.academies().iterator().next().completedLessons());

        var loaded = LifeState.fromJson(state.toJson());
        assertEquals(credential, loaded.person(id(2)).credential());
        assertEquals(id(1), loaded.person(id(2)).mentor());
        assertFalse(loaded.canCompleteLesson(id(2), id(1), 43, true));
        assertFalse(loaded.completeLesson(id(2), id(1), 44, 41, true));
        loaded.recordNativeTraining(id(2), 44, 42);
        assertFalse(loaded.canCompleteLesson(id(2), id(1), 44, true));
        assertFalse(loaded.canCompleteLesson(id(2), id(1), 45, false));
        assertTrue(loaded.completeLesson(id(2), id(1), 45, 43, true));
        assertEquals(42, loaded.person(id(2)).lessons());
        assertEquals(43, loaded.person(id(2)).observedTraining());
        assertEquals(credential, loaded.person(id(2)).credential());
    }

    @Test void advancedMentorshipOptInRetainsCapacityResidenceAndLivingInstructorRules() {
        LifeState state = advancedGraduate();
        state.releaseMentor(id(2), 43);
        String before = state.toJson();
        assertFalse(state.assignMentor(id(2), id(1), 44));
        assertEquals(before, state.toJson());
        assertTrue(state.assignMentor(id(2), id(1), 44, true));
        for (int n = 3; n <= 6; n++) {
            state.enroll(id(n), Career.HUNTER, Specialty.FRONTLINE, "Learn", false, 24, false, 0, 0, 0);
            state.observe(id(n), 0, 0, 0, true, false, 0, Routine.AVAILABLE);
        }
        for (int n = 3; n <= 5; n++) assertTrue(state.assignMentor(id(n), id(1), 44, true));
        assertFalse(state.assignMentor(id(6), id(1), 44, true));
        state.observe(id(2), 45, 40, 12, true, false, 1, Routine.AVAILABLE);
        assertFalse(state.canCompleteLesson(id(2), id(1), 45, true));
        state.releaseMentor(id(2), 45);
        assertFalse(state.assignMentor(id(2), id(1), 45, true));
        state.observe(id(1), 46, 0, 0, false, true, 0, Routine.DECEASED);
        assertFalse(state.canCompleteLesson(id(3), id(1), 46, true));
        assertFalse(state.assignMentor(id(6), id(1), 46, true));
    }

    private static LifeState advancedGraduate() {
        LifeState state = people(2);
        assertTrue(state.changeCareer(id(1), Career.INSTRUCTOR, 1));
        assertTrue(state.assignMentor(id(2), id(1), 2));
        for (int n = 1; n <= 40; n++) {
            assertTrue(state.completeLesson(id(2), id(1), n + 2L, n));
            state.assessPaidLesson(id(2), id(1), n + 2L, n, 12, 6);
        }
        assertEquals(AcademyQualifications.Tier.ADVANCED, state.person(id(2)).credential().tier());
        return state;
    }

    @Test void changedCareerIsReversibleWithoutChangingNativeIdentityOrMasteryCounters() {
        LifeState state = people(1);
        assertTrue(state.changeCareer(id(1), Career.BLACKSMITH, 1));
        state.working(id(1), 1); state.observe(id(1), 1, 0, 0, true, false, 0, Routine.WORKING);
        state.working(id(1), 1); assertEquals(0, state.person(id(1)).workDays());
        assertTrue(state.recordProfessionalWork(id(1), 1)); assertFalse(state.recordProfessionalWork(id(1), 1));
        assertEquals(1, state.person(id(1)).workDays());
        assertEquals(0, state.person(id(1)).observedTraining());
        assertTrue(state.changeCareer(id(1), Career.HUNTER, 2));
        state.working(id(1), 2); assertEquals(1, state.person(id(1)).workDays());
    }

    @Test void professionalSuccessionReusesActualNewNativeIdentityWithoutInventingPopulation() {
        LifeState state = people(1); state.changeCareer(id(1), Career.BLACKSMITH, 1);
        state.observe(id(1), 5, 2, 3, false, false, 0, Routine.RETIRED);
        state.enroll(id(2), Career.HUNTER, Specialty.FRONTLINE, "Learn", false, 21, true, 6, 0, 0);
        state.observe(id(2), 6, 0, 0, true, false, 0, Routine.AVAILABLE);
        assertTrue(state.succession(id(1), id(2), 6)); assertFalse(state.succession(id(1), id(2), 6));
        assertEquals(2, state.people().size()); assertEquals(Career.BLACKSMITH, state.person(id(2)).career());
        assertEquals(0, state.person(id(2)).observedTraining()); assertEquals(0, state.person(id(2)).workDays());
        assertEquals(id(1), LifeState.fromJson(state.toJson()).person(id(2)).predecessor());
    }

    @Test void relationshipDegreeBoundPreventsQuadraticSaveGrowth() {
        LifeState state = people(25);
        for (int i = 2; i <= MAX_RELATIONS_PER_PERSON + 1; i++)
            assertTrue(state.relationshipEvent(id(1), id(i), Activity.CONVERSATION, 1, "conversation", 1));
        assertFalse(state.relationshipEvent(id(1), id(20), Activity.CONVERSATION, 1, "conversation", 1));
        assertNull(state.relationship(id(1), id(20)));
        assertEquals(state.toJson(), LifeState.fromJson(state.toJson()).toJson());
    }

    @Test void privatePlayerConversationsAreLimitedToOneActualVisitPerNativeDay() {
        LifeState state = people(1);
        assertTrue(state.playerConversation(id(1), id(99), 1)); assertFalse(state.playerConversation(id(1), id(99), 1));
        LifeState loaded = LifeState.fromJson(state.toJson());
        assertFalse(loaded.playerConversation(id(1), id(99), 1)); assertTrue(loaded.playerConversation(id(1), id(99), 2));
        assertTrue(loaded.publicView(id(1)).publicHistory().stream().noneMatch(m -> m.kind().equals("CONVERSATION")));
    }

    @Test void malformedOrFutureDataIsRejectedInsteadOfSilentlyRerolled() {
        LifeState state = people(1); var json = JsonParser.parseString(state.toJson()).getAsJsonObject();
        json.addProperty("schema", 3); assertThrows(IllegalArgumentException.class, () -> LifeState.fromJson(json.toString()));
        json.addProperty("schema", 2); json.addProperty("autonomousCareers", "true");
        assertThrows(IllegalArgumentException.class, () -> LifeState.fromJson(json.toString()));
        var duplicate = JsonParser.parseString(state.toJson()).getAsJsonObject();
        duplicate.getAsJsonArray("people").add(duplicate.getAsJsonArray("people").get(0).deepCopy());
        assertThrows(IllegalArgumentException.class, () -> LifeState.fromJson(duplicate.toString()));
        var fraction = JsonParser.parseString(state.toJson()).getAsJsonObject(); fraction.addProperty("cursor", 0.5);
        assertThrows(IllegalArgumentException.class, () -> LifeState.fromJson(fraction.toString()));
    }

    @Test void allLogicalCapacityFitsTheCodecBudgetWithoutAllocatingAHugeWorld() {
        // Includes the incoming 4,096 player academy profiles at 2,048 bytes
        // each alongside Phase 6 biographies, lineage and native work history.
        assertEquals(532_201_472L, maximumValidJsonBytes());
        assertTrue(maximumValidJsonBytes() < MAX_JSON_BYTES,
                "All biographies, full histories, stream checkpoints, academies, lineage and work queues fit together");
        JsonObject person = JsonParser.parseString(people(1).toJson()).getAsJsonObject().getAsJsonArray("people").get(0).getAsJsonObject();
        person.addProperty("ambition", "漢".repeat(80)); person.addProperty("career", "MATERIAL_COLLECTOR");
        person.addProperty("specialty", "PROTECTION"); person.addProperty("routine", "NATIVE_ACTIVITY");
        for (String field : List.of("enrolledCycle", "lastCycle", "observedTraining", "nativeTrainingCycle", "observedRaids",
                "lessonCycle", "supportCycle", "lastWorkCycle", "partnershipCycle")) person.addProperty(field, Long.MAX_VALUE);
        for (String field : List.of("lessons", "workDays")) person.addProperty(field, Integer.MAX_VALUE);
        person.addProperty("adultAgeAtEnrollment", 100); person.addProperty("country", 63);
        for (String field : List.of("mentor", "partner", "predecessor", "successor")) person.addProperty(field, id(2).toString());
        var conversations = new JsonObject();
        for (int i = 0; i < 16; i++) conversations.addProperty(id(i + 100).toString(), Long.MAX_VALUE);
        person.add("playerConversations", conversations); person.add("memories", new JsonArray());
        var credential = new JsonObject();
        credential.addProperty("tier", "FOUNDATIONS"); credential.addProperty("instructor", id(2).toString());
        credential.addProperty("cycle", Long.MAX_VALUE); credential.addProperty("country", 63);
        credential.addProperty("paidLessons", Integer.MAX_VALUE);
        for (String field : List.of("nativeTraining", "nativeRaids", "nativeWins")) credential.addProperty(field, Long.MAX_VALUE);
        person.add("credential", credential);
        for (String field : List.of("canonical", "romanceOptIn", "active", "dead")) person.addProperty(field, false);
        assertTrue(person.toString().getBytes(StandardCharsets.UTF_8).length + 1 <= MAX_PERSON_SCALAR_BYTES, "Biography reserve includes academy evidence, every optional reference and its array separator");
        var memory = new JsonObject(); memory.addProperty("cycle", Long.MAX_VALUE); memory.addProperty("kind", "K".repeat(32));
        memory.addProperty("other", id(2).toString()); memory.addProperty("text", "漢".repeat(180)); memory.addProperty("publicRecord", false);
        assertTrue(memory.toString().getBytes(StandardCharsets.UTF_8).length + 1 <= 736, "Full Unicode narrative plus metadata fits one memory allowance");
        var state = people(2);
        assertThrows(IllegalArgumentException.class, () -> state.familyMemory(id(1), 0, "FAMILY", id(2), "newline\ntext"));
        assertThrows(IllegalArgumentException.class, () -> state.familyMemory(id(1), 0, "FAMILY", id(2), "line\u2028separator"));
        assertThrows(IllegalArgumentException.class, () -> state.relationshipEvent(id(1), id(2), Activity.RESCUE, 0, "非ASCII", 0));
        state.familyMemory(id(1), 0, "FAMILY", id(2), "漢".repeat(180));
        assertEquals(state.toJson(), LifeState.fromJson(state.toJson()).toJson());
    }
}
