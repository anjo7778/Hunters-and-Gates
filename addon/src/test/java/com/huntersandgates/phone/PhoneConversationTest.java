package com.huntersandgates.phone;

import com.huntersandgates.society.life.LifeState;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class PhoneConversationTest {
    @Test void actualConversationCheckpointSurvivesSaveAndIsScopedToParticipant() {
        UUID hunter = new UUID(0, 1), player = new UUID(0, 2), stranger = new UUID(0, 3);
        LifeState state = new LifeState();
        state.enroll(hunter, LifeState.Career.HUNTER, LifeState.Specialty.FRONTLINE, "Protect others",
                false, 24, false, 0, 0, 0);
        state.observe(hunter, 0, 0, 0, true, false, 0, LifeState.Routine.AVAILABLE);
        assertEquals(-1, state.person(hunter).lastConversationWith(player));
        assertTrue(state.playerConversation(hunter, player, 4));
        assertFalse(state.playerConversation(hunter, player, 4));
        var restored = LifeState.fromJson(state.toJson());
        assertEquals(4, restored.person(hunter).lastConversationWith(player));
        assertEquals(-1, restored.person(hunter).lastConversationWith(stranger));
    }
}
