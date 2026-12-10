package com.huntersandgates.society;

import com.huntersandgates.policy.PowerMastery;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class NativePowerMigrationTest {
    @Test
    void captureConvertsRemainingDurationFromTheSourceClockOnce() {
        assertEquals(9300, NativePowerMigration.overworldDeadline(2300, 2000, 9000));
        assertEquals(0, NativePowerMigration.overworldDeadline(1999, 2000, 9000));
        assertEquals(0, NativePowerMigration.overworldDeadline(2000, 2000, 9000));
        assertEquals(300, NativePowerMigration.overworldDeadline(9300, 9000, 0));
    }

    @Test
    void captureCannotWrapOrAcceptCorruptClocks() {
        assertEquals(Long.MAX_VALUE, NativePowerMigration.overworldDeadline(Long.MAX_VALUE, 0, 500));
        assertEquals(Long.MAX_VALUE, NativePowerMigration.overworldDeadline(500, 0, Long.MAX_VALUE));
        assertThrows(IllegalArgumentException.class, () -> NativePowerMigration.overworldDeadline(-1, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> NativePowerMigration.overworldDeadline(5, -1, 0));
        assertThrows(IllegalArgumentException.class, () -> NativePowerMigration.overworldDeadline(5, 0, -1));
    }

    @Test
    void anEmptyAcquisitionPoolStillPreservesPotentialAndAbsoluteDeadlines() {
        var id = UUID.randomUUID();
        var input = new HashMap<>(Map.of("gaster_blaster", 9300L));
        var pending = NativePowerMigration.unassigned(id, input, NpcGrowthProfile.HumanRank.A);
        input.clear();
        assertFalse(pending.hasFamily());
        assertNull(pending.powers());
        assertEquals(id, pending.hunterId());
        assertEquals(Map.of("gaster_blaster", 9300L), pending.unassigned().readyAt());

        var consumedPotential = pending.withoutPreviousPotential();
        assertNull(consumedPotential.previousPotential());
        assertEquals(pending.unassigned(), consumedPotential.unassigned());
        var assigned = consumedPotential.withFamily("lightning");
        assertEquals(id, assigned.powers().hunterId());
        assertEquals("lightning", assigned.powers().familyId());
        assertEquals(9300L, assigned.powers().readyAt().get("gaster_blaster"));
        assertEquals(PowerMastery.BEGINNER, assigned.powers().earnedMastery());
        assertTrue(assigned.powers().portfolio().families().isEmpty());
        var observed=assigned.powers().observeMastery(85);
        assertEquals(PowerMastery.MASTER,observed.earnedMastery());
        assertEquals(assigned.powers().readyAt(),observed.readyAt());
        assertTrue(observed.portfolio().families().isEmpty());
        assertThrows(IllegalStateException.class, () -> assigned.withFamily("sans"));
    }

    @Test
    void pendingFormsCannotMixAssignmentOrAcceptMalformedDeadlineEvidence() {
        var id = UUID.randomUUID();
        var assigned = new NativePowerState(id, "sans", 0, Map.of());
        var unassigned = new NativePowerMigration.Unassigned(id, Map.of());
        assertThrows(IllegalArgumentException.class, () -> new NativePowerMigration(null, null, null));
        assertThrows(IllegalArgumentException.class, () -> new NativePowerMigration(assigned, null, unassigned));
        assertThrows(IllegalArgumentException.class,
                () -> NativePowerMigration.unassigned(id, Map.of("../invalid", 1L), null));
        assertThrows(IllegalArgumentException.class,
                () -> NativePowerMigration.unassigned(id, Map.of("gaster_blaster", -1L), null));
    }
}
