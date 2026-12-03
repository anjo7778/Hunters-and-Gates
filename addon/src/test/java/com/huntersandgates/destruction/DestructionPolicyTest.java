package com.huntersandgates.destruction;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.destruction.DestructionPolicy.*;

final class DestructionPolicyTest {
    @Test void defaultNeedsAnExplicitOptInAndVisualModeDoesNotPermitBlockWrites() {
        var initial = defaults();
        assertEquals(Mode.OFF, initial.mode()); assertFalse(initial.physical());
        for (Source source : Source.values()) assertFalse(initial.admits(source));
        var visual = initial.withMode(Mode.VISUAL);
        assertFalse(visual.physical()); assertTrue(visual.admits(Source.MONSTER));
        for (Mode mode : new Mode[]{Mode.LIMITED, Mode.REALISTIC, Mode.UNRESTRICTED})
            assertTrue(initial.withMode(mode).physical());
    }
    @Test void sourceAndPropertyPoliciesRemainIndependentOfModeAndRepairPolicy() {
        var policy = defaults().withMode(Mode.REALISTIC).withSources(true, false, true)
                .withPlayerProperty(true).withAutomaticPublicRepairs(false).withRepairDelay(1200);
        assertTrue(policy.admits(Source.PLAYER)); assertFalse(policy.admits(Source.NPC));
        assertTrue(policy.admits(Source.MONSTER)); assertTrue(policy.playerProperty());
        assertFalse(policy.automaticPublicRepairs()); assertEquals(1200, policy.repairDelayTicks());
        var disabled = policy.withMode(Mode.OFF);
        assertTrue(disabled.playerProperty()); assertFalse(disabled.automaticPublicRepairs());
        assertEquals(policy.withMode(Mode.OFF), disabled);
    }
    @Test void unrestrictedStillRequiresFiniteWorkAndInspectionBudgets() {
        var unrestricted = defaults().withMode(Mode.UNRESTRICTED);
        assertThrows(IllegalArgumentException.class, () -> unrestricted.withBudgets(MAX_MUTATIONS + 1, MAX_INSPECTIONS));
        assertThrows(IllegalArgumentException.class, () -> unrestricted.withBudgets(32, 31));
        assertThrows(IllegalArgumentException.class, () -> unrestricted.withBudgets(0, 32));
        assertThrows(IllegalArgumentException.class, () -> unrestricted.withBudgets(1, 32));
        assertEquals(2, unrestricted.withBudgets(2, 2).perTickMutations());
        assertThrows(IllegalArgumentException.class, () -> unrestricted.withRepairDelay(-1));
        assertThrows(IllegalArgumentException.class, () -> unrestricted.withRepairDelay(MAX_REPAIR_DELAY + 1));
        assertEquals(MAX_MUTATIONS, unrestricted.withBudgets(MAX_MUTATIONS, MAX_INSPECTIONS).perTickMutations());
    }
}
