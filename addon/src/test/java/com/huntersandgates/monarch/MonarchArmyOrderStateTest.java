package com.huntersandgates.monarch;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.monarch.MonarchArmyOrderState.Formation.*;

final class MonarchArmyOrderStateTest {
    @Test void explicitChoicesSurviveSerializationAndAutomaticRetainsCrouchControl() {
        var initial = MonarchArmyOrderState.initial(UUID.randomUUID(), "destruction");
        assertEquals(initial, MonarchArmyOrderState.decode(initial.encode()));
        assertSame(initial, initial.select(AUTO));
        assertTrue(AUTO.defensive(true));
        assertFalse(AUTO.defensive(false));
        var guard = initial.select(GUARD);
        assertEquals(1, guard.revision());
        assertEquals(initial.owner(), guard.owner());
        assertEquals(initial.monarch(), guard.monarch());
        assertEquals(guard, MonarchArmyOrderState.decode(guard.encode()));
        assertTrue(guard.formation().defensive(false));
        assertFalse(guard.select(ASSAULT).formation().defensive(true));
    }

    @Test void unreadableRecordsAndExhaustedRevisionsCannotBeSilentlyRewritten() {
        var state = MonarchArmyOrderState.initial(UUID.randomUUID(), "evolution");
        var future = state.encode(); future.putInt("schema", 2);
        assertThrows(IllegalArgumentException.class, () -> MonarchArmyOrderState.decode(future));
        assertEquals(2, future.getInt("schema"));
        var wrongType = state.encode(); wrongType.putInt("revision", 0);
        assertThrows(IllegalArgumentException.class, () -> MonarchArmyOrderState.decode(wrongType));
        var unknown = state.encode(); unknown.putString("formation", "unlimited");
        assertThrows(IllegalArgumentException.class, () -> MonarchArmyOrderState.decode(unknown));
        var extra = state.encode(); extra.putString("future", "preserve");
        assertThrows(IllegalArgumentException.class, () -> MonarchArmyOrderState.decode(extra));
        assertEquals("preserve", extra.getString("future"));
        var exhausted = new MonarchArmyOrderState(state.owner(), state.monarch(), GUARD, Long.MAX_VALUE);
        assertSame(exhausted, exhausted.select(GUARD));
        assertThrows(IllegalStateException.class, () -> exhausted.select(ASSAULT));
        assertThrows(IllegalArgumentException.class, () -> new MonarchArmyOrderState(new UUID(0, 0), "evolution", AUTO, 0));
        assertThrows(IllegalArgumentException.class, () -> new MonarchArmyOrderState(state.owner(), "shadow", AUTO, 0));
        assertThrows(IllegalArgumentException.class, () -> new MonarchArmyOrderState(state.owner(), null, AUTO, 0));
    }
}
