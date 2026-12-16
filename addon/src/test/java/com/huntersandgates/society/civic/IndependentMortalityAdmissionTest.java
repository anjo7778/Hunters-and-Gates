package com.huntersandgates.society.civic;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.society.civic.CivicState.LicenseStatus.*;
import static org.junit.jupiter.api.Assertions.*;

class IndependentMortalityAdmissionTest {
    private static final UUID HUNTER = new UUID(47, 1);

    @Test void initiallyDeceasedNpcNeedsNoFabricatedMemorialToStayIneligible() {
        var state = new CivicState();
        var initial = state.observe(HUNTER, false, "Hunter", 0, "D", DECEASED, 3);
        state = CivicState.fromJson(state.toJson());
        assertEquals(initial, state.observe(HUNTER, false, "Stale", 0, "S", ACTIVE, 3));
        assertFalse(state.authorize(HUNTER, 0, null, true, 4).allowed());
        assertTrue(state.memorials().isEmpty());
        assertTrue(state.news().isEmpty());
    }

    @Test void olderContradictoryRecordCannotAuthorizeOrRepublishADeath() {
        var state = new CivicState();
        state.observe(HUNTER, false, "Hunter", 0, "D", ACTIVE, 1);
        state.observe(HUNTER, false, "Hunter", 0, "D", DECEASED, 2);
        var prior = state.memorial(HUNTER);
        var old = state.toJson().replace("\"DECEASED\"", "\"ACTIVE\"");
        assertNotEquals(state.toJson(), old);
        var loaded = CivicState.fromJson(old);
        assertFalse(loaded.authorize(HUNTER, 0, null, false, 3).allowed());
        loaded.observe(HUNTER, false, "Hunter", 0, "D", ACTIVE, 3);
        loaded = CivicState.fromJson(loaded.toJson());
        assertEquals(DECEASED, loaded.registration(HUNTER).status());
        assertEquals(prior, loaded.memorial(HUNTER));
        assertEquals(state.news(), loaded.news());
    }

    @Test void playerCanReturnUnderTheExistingPolicy() {
        var state = new CivicState();
        state.observe(HUNTER, true, "Player", 0, "D", ACTIVE, 1);
        state.observe(HUNTER, true, "Player", 0, "D", DECEASED, 2);
        state = CivicState.fromJson(state.toJson());
        assertEquals(ACTIVE, state.observe(HUNTER, true, "Player", 0, "D", ACTIVE, 3).status());
        assertTrue(state.authorize(HUNTER, 0, null, false, 3).allowed());
    }
}
