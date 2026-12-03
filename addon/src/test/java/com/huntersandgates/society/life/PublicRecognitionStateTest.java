package com.huntersandgates.society.life;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.society.life.LifeState.*;
import static org.junit.jupiter.api.Assertions.*;

final class PublicRecognitionStateTest {
    private static final UUID FIRST = new UUID(92, 1), SECOND = new UUID(92, 2), SUBJECT = new UUID(92, 10);

    @Test void disabledByDefaultAndRejectedInteractionsLeaveNoStateChanges() {
        LifeState state = observers();
        String original = state.toJson();
        assertFalse(state.publicRecognitionEnabled());
        assertFalse(state.canRecognize(FIRST, SUBJECT, 0));
        assertFalse(state.recordPublicRecognition(FIRST, SUBJECT, 0, 0, "Met a publicly recognized Hunter."));
        assertEquals(original, state.toJson());
        long changes = state.changes();
        assertTrue(state.setPublicRecognitionEnabled(true));
        assertFalse(state.setPublicRecognitionEnabled(true));
        assertEquals(changes + 1, state.changes());
        assertFalse(state.canRecognize(null, SUBJECT, 0));
        assertFalse(state.canRecognize(FIRST, null, 0));
        assertFalse(state.canRecognize(FIRST, FIRST, 0));
        assertFalse(state.canRecognize(SUBJECT, FIRST, 0));
        assertFalse(state.canRecognize(FIRST, SUBJECT, -1));
        assertTrue(state.canRecognize(FIRST, SUBJECT, 0));
    }

    @Test void crowdsAndRepeatedObserversHaveIndependentPersistentCooldowns() {
        LifeState state = observers();
        state.setPublicRecognitionEnabled(true);
        assertTrue(state.recordPublicRecognition(FIRST, SUBJECT, 100, 0, "Recognized a public rescue record."));
        assertFalse(state.canRecognize(SECOND, SUBJECT, 699), "The whole crowd shares a notification limit");
        assertTrue(state.canRecognize(SECOND, SUBJECT, 700));
        assertFalse(state.canRecognize(FIRST, SUBJECT, 700), "The original observer retains a longer limit");
        assertTrue(state.recordPublicRecognition(SECOND, SUBJECT, 700, 0, "Recognized a public rescue record."));
        LifeState restored = LifeState.fromJson(state.toJson());
        assertTrue(restored.publicRecognitionEnabled());
        assertEquals(100, restored.person(FIRST).lastPublicRecognitionTick());
        assertEquals(700, restored.person(SECOND).lastPublicRecognitionTick());
        assertEquals(700, restored.lastPublicRecognitionTick());
        assertFalse(restored.recordPublicRecognition(SECOND, SUBJECT, 700, 0, "Repeated encounter."));
        assertFalse(restored.canRecognize(FIRST, SUBJECT, 12_099));
        assertTrue(restored.canRecognize(FIRST, SUBJECT, 12_100));
        assertEquals(state.toJson(), restored.toJson());
        restored.setPublicRecognitionEnabled(false);
        restored.setPublicRecognitionEnabled(true);
        assertFalse(restored.canRecognize(SECOND, SUBJECT, 700), "Changing policy cannot reset saved timing");
    }

    @Test void recognitionKeepsPrivateMemoryWithoutGrantingRelationshipsOrWork() {
        LifeState state = observers();
        state.setPublicRecognitionEnabled(true);
        assertTrue(state.relationshipEvent(FIRST, SECOND, Activity.CONVERSATION, 0, "conversation", 0));
        var relationship = state.relationship(FIRST, SECOND);
        var publicHistory = state.publicView(FIRST).publicHistory();
        var observer = state.person(FIRST);
        assertTrue(state.recordPublicRecognition(FIRST, SECOND, 0, 0, "Recognized a public explorer title."));
        assertEquals(relationship, state.relationship(FIRST, SECOND));
        assertEquals(publicHistory, state.publicView(FIRST).publicHistory());
        assertEquals(0, observer.observedTraining());
        assertEquals(0, observer.observedRaids());
        assertEquals(0, observer.lessons());
        assertEquals(0, observer.workDays());
        assertEquals(-1, observer.lastConversationWith(SECOND));
        var memory = observer.memories().getLast();
        assertEquals("PUBLIC_RECOGNITION", memory.kind());
        assertEquals(SECOND, memory.other());
        assertFalse(memory.publicRecord(), "Witness recollection is not automatically broadcast as public history");
        LifeState restored = LifeState.fromJson(state.toJson());
        assertEquals(memory, restored.person(FIRST).memories().getLast());
    }

    @Test void unknownInactiveDeadOrHistoricallyImpossibleObserversAreRejected() {
        LifeState state = observers();
        state.setPublicRecognitionEnabled(true);
        state.observe(FIRST, 4, 0, 0, false, false, 0, Routine.RETIRED);
        state.observe(SECOND, 4, 0, 0, false, true, 0, Routine.DECEASED);
        String unchanged = state.toJson();
        assertFalse(state.recordPublicRecognition(FIRST, SUBJECT, 0, 4, "Retired observer."));
        assertFalse(state.recordPublicRecognition(SECOND, SUBJECT, 0, 4, "Deceased observer."));
        assertEquals(unchanged, state.toJson());
        LifeState late = new LifeState();
        late.enroll(FIRST, Career.HUNTER, Specialty.GENERAL, "Learn", false, 25, false, 10, 0, 0);
        late.setPublicRecognitionEnabled(true);
        assertFalse(late.recordPublicRecognition(FIRST, SUBJECT, 0, 9, "Before enrollment."));
        assertTrue(late.recordPublicRecognition(FIRST, SUBJECT, 0, 10, "After enrollment."));
    }

    @Test void invalidDescriptionsCannotConsumeAnEncounterOrItsCooldown() {
        LifeState state = observers();
        state.setPublicRecognitionEnabled(true);
        String unchanged = state.toJson();
        for (String invalid : new String[]{null, "", " ", "A\nB", "A\u2028B", "x".repeat(181)}) {
            assertThrows(IllegalArgumentException.class,
                    () -> state.recordPublicRecognition(FIRST, SUBJECT, 100, 0, invalid));
            assertEquals(unchanged, state.toJson());
        }
        assertTrue(state.canRecognize(FIRST, SUBJECT, 100));
    }

    @Test void clockRewindAndLongOverflowDoNotBypassCooldowns() {
        LifeState state = observers();
        state.setPublicRecognitionEnabled(true);
        assertTrue(state.recordPublicRecognition(FIRST, SUBJECT, Long.MAX_VALUE - 600, 0, "Late encounter."));
        assertFalse(state.canRecognize(SECOND, SUBJECT, 0));
        assertFalse(state.canRecognize(SECOND, SUBJECT, Long.MAX_VALUE - 1));
        assertTrue(state.recordPublicRecognition(SECOND, SUBJECT, Long.MAX_VALUE, 0, "Later encounter."));
        LifeState restored = LifeState.fromJson(state.toJson());
        assertFalse(restored.canRecognize(FIRST, SUBJECT, Long.MAX_VALUE));
        assertFalse(restored.canRecognize(FIRST, SUBJECT, 0));
    }

    @Test void bothLegacyLifeSchemasMigrateWithoutEnablingRecognitionOrLosingIdentity() {
        for (int schema : new int[]{1, 2}) {
            JsonObject legacy = json(observers());
            legacy.addProperty("schema", schema);
            legacy.remove("publicRecognitionEnabled");
            legacy.remove("lastPublicRecognitionTick");
            if (schema == 1) legacy.remove("playerAcademies");
            for (var person : legacy.getAsJsonArray("people"))
                person.getAsJsonObject().remove("lastPublicRecognitionTick");
            LifeState restored = LifeState.fromJson(legacy.toString());
            assertEquals(2, restored.people().size());
            assertFalse(restored.publicRecognitionEnabled());
            assertEquals(-1, restored.lastPublicRecognitionTick());
            assertEquals(-1, restored.person(FIRST).lastPublicRecognitionTick());
            assertEquals(Career.HUNTER, restored.person(FIRST).career());
            assertFalse(restored.canRecognize(FIRST, SUBJECT, 10_000));
            assertEquals(3, json(restored).get("schema").getAsInt());
        }
    }

    @Test void malformedRecognitionFieldsAreRejectedForOuterOwnerQuarantine() {
        JsonObject source = json(observers());
        JsonObject wrongType = source.deepCopy(); wrongType.addProperty("publicRecognitionEnabled", "true");
        assertInvalid(wrongType);
        JsonObject missing = source.deepCopy(); missing.remove("lastPublicRecognitionTick"); assertInvalid(missing);
        JsonObject invalidTick = source.deepCopy(); invalidTick.addProperty("lastPublicRecognitionTick", -2); assertInvalid(invalidTick);
        JsonObject fractionalTick = source.deepCopy(); fractionalTick.addProperty("lastPublicRecognitionTick", 0.5); assertInvalid(fractionalTick);
        JsonObject future = source.deepCopy(); future.addProperty("schema", 4); assertInvalid(future);
        JsonObject downgraded = source.deepCopy(); downgraded.addProperty("schema", 2); assertInvalid(downgraded);
        JsonObject personFuture = source.deepCopy();
        personFuture.getAsJsonArray("people").get(0).getAsJsonObject().addProperty("lastPublicRecognitionTick", 0);
        assertInvalid(personFuture);
        JsonObject missingPerson = source.deepCopy();
        missingPerson.getAsJsonArray("people").get(0).getAsJsonObject().remove("lastPublicRecognitionTick");
        assertInvalid(missingPerson);
    }

    private static JsonObject json(LifeState state) { return JsonParser.parseString(state.toJson()).getAsJsonObject(); }
    private static void assertInvalid(JsonObject json) {
        assertThrows(IllegalArgumentException.class, () -> LifeState.fromJson(json.toString()));
    }
    private static LifeState observers() {
        LifeState state = new LifeState();
        for (UUID id : new UUID[]{FIRST, SECOND}) {
            state.enroll(id, Career.HUNTER, Specialty.FRONTLINE, "Protect others", false, 24, false, 0, 0, 0);
            state.observe(id, 0, 0, 0, true, false, 0, Routine.AVAILABLE);
        }
        return state;
    }
}
