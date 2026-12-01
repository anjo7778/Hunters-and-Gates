package com.huntersandgates.society.life;

import com.google.gson.JsonParser;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FamilyStateTest {
    private static UUID id(int value) { return new UUID(0, value); }
    private static LifeState parents() {
        LifeState state = new LifeState(); state.families().configure(true, 8);
        for (int i = 1; i <= 4; i++) state.enroll(id(i), LifeState.Career.HUNTER, LifeState.Specialty.FRONTLINE,
                "Live well", false, 24, true, 0, 0, 0);
        return state;
    }
    @Test void ageUsesNativeCyclesAndExistingBirthsKeepTheirYearLength() {
        LifeState state = parents(); var child = state.families().welcome(id(1), id(2), 20, "Child", 0, "Korea", true);
        assertEquals(0, child.age(20)); assertEquals(17, child.age(163));
        state.families().configure(true, 365);
        assertEquals(18, child.age(164)); assertEquals(FamilyState.Stage.ADULT_CIVILIAN, child.stage(164));
        assertNull(state.person(child.id())); assertEquals(4, state.people().size());
        var restored = LifeState.fromJson(state.toJson());
        assertEquals(18, restored.families().dependent(child.id()).age(164));
        assertEquals(child.id(), restored.families().eligibleAdult(164, Set.of(), "Korea").id());
        assertNull(restored.families().eligibleAdult(164, Set.of(child.id()), "Korea"));
        assertNull(restored.families().eligibleAdult(164, Set.of(), "France"));
    }
    @Test void householdCapacitySpacingAndNoDailyReplaySurviveRestart() {
        LifeState state = parents(); var first = state.families().welcome(id(1), id(2), 0, "One", 0, "Korea", true);
        assertNull(state.families().welcome(id(2), id(1), 1, "Too soon", 0, "Korea", true));
        assertTrue(state.families().recordCare(first.id(), 0, true));
        assertFalse(state.families().recordCare(first.id(), 0, true));
        assertTrue(state.families().recordCare(first.id(), 90, false));
        var second = state.families().welcome(id(2), id(1), 16, "Two", 0, "Korea", false);
        assertNotNull(second); assertNull(state.families().welcome(id(1), id(2), 40, "Third", 0, "Korea", true));
        state.families().beginCycle(90); UUID work = state.families().nextWork(); state.families().finishWork(work);
        var restored = LifeState.fromJson(state.toJson());
        assertNotNull(restored.families().nextWork()); assertNotEquals(work, restored.families().nextWork());
        var child = restored.families().dependent(first.id());
        assertEquals(1, child.supportedDays()); assertEquals(1, child.hardshipDays()); assertEquals(1, child.spentGold());
        assertFalse(restored.families().recordCare(first.id(), 90, true));
    }
    @Test void realRegistrationKeepsIdentityAndCanSupportAnotherGenerationWithoutStatInheritance() {
        LifeState state = parents(); var child = state.families().welcome(id(1), id(2), 0, "Child", 0, "Korea", true);
        assertFalse(state.families().confirmNativeRegistration(child.id(), 143));
        state.enroll(child.id(), LifeState.Career.HUNTER, LifeState.Specialty.ARCANE, "Learn", false, 18, true, 144, 0, 0);
        assertTrue(state.families().confirmNativeRegistration(child.id(), 144));
        assertFalse(state.families().confirmNativeRegistration(child.id(), 145));
        var grandchild = state.families().welcome(child.id(), id(3), 145, "Grandchild", 0, "Korea", false);
        assertNotNull(grandchild); assertEquals(0, state.person(child.id()).observedTraining());
        var restored = LifeState.fromJson(state.toJson());
        assertEquals(child.id(), restored.families().dependent(grandchild.id()).firstParent().equals(child.id())
                ? restored.families().dependent(grandchild.id()).firstParent() : restored.families().dependent(grandchild.id()).secondParent());
        assertTrue(restored.families().related(id(1), grandchild.id()));
        assertEquals(FamilyState.Stage.HUNTER, restored.families().dependent(child.id()).stage(145));
    }
    @Test void adoptiveFamilyTreePreventsRomanceBetweenRelatedAdults() {
        LifeState state = parents(); var child = state.families().welcome(id(1), id(2), 0, "Child", 0, "Korea", true);
        state.enroll(child.id(), LifeState.Career.HUNTER, LifeState.Specialty.FRONTLINE, "Learn", false, 18, true, 144, 0, 0);
        state.families().confirmNativeRegistration(child.id(), 144);
        for (int i = 0; i < 30; i++) state.relationshipEvent(id(1), child.id(), LifeState.Activity.RESCUE, 144 + i, "rescue", i);
        assertNull(state.person(id(1)).partner()); assertNull(state.person(child.id()).partner());
        assertEquals(state.toJson(), LifeState.fromJson(state.toJson()).toJson());
    }
    @Test void guardianReferencesAndRegistrationCannotSilentlyCorruptIdentity() {
        LifeState state = parents(); var child = state.families().welcome(id(1), id(2), 0, "Child", 0, "Korea", true);
        state.families().assignGuardian(child.id(), id(3));
        assertEquals(id(3), LifeState.fromJson(state.toJson()).families().dependent(child.id()).guardian());
        assertThrows(IllegalArgumentException.class, () -> state.families().assignGuardian(child.id(), child.id()));
        var json = JsonParser.parseString(state.toJson()).getAsJsonObject();
        json.getAsJsonObject("families").getAsJsonArray("dependents").get(0).getAsJsonObject().addProperty("hunterRegistered", true);
        assertThrows(IllegalArgumentException.class, () -> LifeState.fromJson(json.toString()));
    }
}
