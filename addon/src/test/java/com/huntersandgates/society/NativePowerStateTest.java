package com.huntersandgates.society;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import com.huntersandgates.policy.PowerMastery;

import static org.junit.jupiter.api.Assertions.*;

final class NativePowerStateTest {
    private static final UUID ID = UUID.fromString("ae3def6b-5139-47e7-baf8-4cf415351212");

    @Test void nativeObservationKeepsEarnedMasteryWithoutChangingResourcesOrFamily() {
        var original = new NativePowerState(ID, "sans", 100, Map.of("gaster_blaster", 200L));
        assertEquals(PowerMastery.BEGINNER, original.earnedMastery());
        var advanced = original.observeMastery(41);
        assertEquals(PowerMastery.ADVANCED, advanced.earnedMastery());
        assertSame(advanced, advanced.observeMastery(1));
        assertEquals(original.readyAt(), advanced.readyAt());
        assertEquals(original.globalReadyAt(), advanced.globalReadyAt());
        assertEquals(original.familyId(), advanced.familyId());
        assertEquals(PowerMastery.TRANSCENDENT, advanced.observeMastery(100).earnedMastery());
    }

    @Test void successfulCastingNeverErasesTheNativeMasteryCheckpoint() {
        var mastered = new NativePowerState(ID, "sans", 0, Map.of()).observeMastery(81);
        assertEquals(PowerMastery.MASTER, mastered.afterCast("gaster_blaster", 100, 160, 20).earnedMastery());
        assertThrows(NullPointerException.class, () -> new NativePowerState(ID, "sans", 0, Map.of(), null));
    }

    @Test void castCommitsIndependentAbilityAndSharedDeadlines() {
        var initial = new NativePowerState(ID, "sans", 0, Map.of());
        var cast = initial.afterCast("gaster_blaster", 100, 160, 20);
        assertEquals(0, initial.readyAt().size());
        assertEquals(120, cast.globalReadyAt());
        assertFalse(cast.ready("bone_barrage", 119));
        assertTrue(cast.ready("bone_barrage", 120));
        assertFalse(cast.ready("gaster_blaster", 259));
        assertTrue(cast.ready("gaster_blaster", 260));
        assertThrows(IllegalArgumentException.class, () -> cast.afterCast("gaster_blaster", 200, 160, 20));
    }

    @Test void restoredIdentityRetainsCooldownAndRejectsTimeRollback() {
        var original = new NativePowerState(ID, "lightning", 80, Map.of("arc_lightning", 200L));
        var restored = new NativePowerState(original.hunterId(), original.familyId(),
                original.globalReadyAt(), original.readyAt());
        assertEquals(original, restored);
        assertFalse(restored.ready("arc_lightning", -1));
        assertFalse(restored.ready("arc_lightning", 100));
        assertEquals(ID, restored.afterCast("arc_lightning", 200, 100, 20).hunterId());
    }

    @Test void mutationOfInputOrReturnedDeadlineMapCannotResetCooldowns() {
        var supplied = new HashMap<String, Long>();
        supplied.put("gaster_blaster", 300L);
        var state = new NativePowerState(ID, "sans", 100, supplied);
        supplied.clear();
        assertFalse(state.ready("gaster_blaster", 200));
        assertThrows(UnsupportedOperationException.class, () -> state.readyAt().clear());
    }

    @Test void expiredEntriesArePrunedAndOutstandingEntryBudgetFailsClosed() {
        var full = new HashMap<String, Long>();
        for (int i = 0; i < NativePowerState.MAX_COOLDOWNS; i++) full.put("ability_" + i, 1000L);
        var state = new NativePowerState(ID, "sans", 0, full);
        assertFalse(state.ready("new_ability", 100));
        assertThrows(IllegalArgumentException.class, () -> state.afterCast("new_ability", 100, 20, 20));
        var pruned = state.afterCast("new_ability", 1000, 20, 20);
        assertEquals(Map.of("new_ability", 1020L), pruned.readyAt());
    }

    @Test void malformedIdentifiersAndNegativeDeadlinesCannotBecomeSavedState() {
        for (String family : new String[]{"", "../sans", "Sans", "a".repeat(81)}) {
            assertThrows(IllegalArgumentException.class, () -> new NativePowerState(ID, family, 0, Map.of()));
        }
        assertThrows(IllegalArgumentException.class, () -> new NativePowerState(ID, "sans", -1, Map.of()));
        assertThrows(IllegalArgumentException.class, () -> new NativePowerState(ID, "sans", 0, Map.of("bone_barrage", -1L)));
        assertThrows(IllegalArgumentException.class, () -> new NativePowerState(ID, "sans", 0, Map.of("invalid/id", 1L)));
        // A disabled catalog family keeps its original identifier instead of rerolling.
        assertEquals("future_family", new NativePowerState(ID, "future_family", 0, Map.of()).familyId());
        assertEquals("a".repeat(80), new NativePowerState(ID, "a".repeat(80), 0, Map.of()).familyId());
    }

    @Test void deadlinesSaturateWithoutWrappingIntoAnImmediatelyReadyCast() {
        var state = new NativePowerState(ID, "sans", 0, Map.of());
        var exhausted = state.afterCast("gaster_blaster", Long.MAX_VALUE - 1, 160, 20);
        assertEquals(Long.MAX_VALUE, exhausted.globalReadyAt());
        assertEquals(Long.MAX_VALUE, exhausted.readyAt().get("gaster_blaster"));
        assertFalse(exhausted.ready("gaster_blaster", Long.MAX_VALUE - 1));
        assertFalse(exhausted.ready("gaster_blaster", Long.MAX_VALUE));
    }
}
