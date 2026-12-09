package com.huntersandgates.monarch;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class MonarchCombatRulesTest {
    @Test void frostNeedsConfirmedExposureAndHeatBreaksTheSequence() {
        int exposure = 0;
        for (int misses = 0; misses < 100; misses++) exposure = MonarchCombatRules.afterFrostHit(exposure, false, false);
        assertFalse(MonarchCombatRules.shatters(exposure, false));
        exposure = MonarchCombatRules.afterFrostHit(exposure, false, true);
        assertFalse(MonarchCombatRules.shatters(exposure, false));
        exposure = MonarchCombatRules.afterFrostHit(exposure, false, true);
        assertTrue(MonarchCombatRules.shatters(exposure, false));
        assertFalse(MonarchCombatRules.shatters(exposure, true));
        assertEquals(0, MonarchCombatRules.afterFrostHit(exposure, true, false));
        assertEquals(0, MonarchCombatRules.afterFrostHit(exposure, false, true));
    }

    @Test void ironReserveCannotGrantFullImmunityOrRefillDuringRepeatedHits() {
        double remaining = 36, total = 0;
        for (int hit = 0; hit < 1_000; hit++) {
            float blocked = MonarchCombatRules.block(10, remaining);
            assertTrue(blocked >= 0 && blocked <= 6.5);
            total += blocked;
            remaining = Math.max(0, remaining - blocked);
        }
        assertEquals(36, total, 0.00001);
        assertEquals(0, remaining);
        assertEquals(0, MonarchCombatRules.block(10, remaining));
    }

    @Test void invalidDamageCannotCreateMitigationOrAnUnboundedReserve() {
        for (float incoming : new float[]{Float.NaN, Float.POSITIVE_INFINITY, -1, 0})
            assertEquals(0, MonarchCombatRules.block(incoming, 36));
        for (double reserve : new double[]{Double.NaN, Double.POSITIVE_INFINITY, -1, 0})
            assertEquals(0, MonarchCombatRules.block(10, reserve));
        assertTrue(Float.isFinite(MonarchCombatRules.block(Float.MAX_VALUE, Double.MAX_VALUE)));
    }
}
