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

    @Test void directDungeonHitSpendsTheOrdinaryReserveAndNeverGrantsImmunity(){
        for(float raw:new float[]{460.665f,465.33f,10000f}){
            float spent=MonarchCombatRules.block(raw,36);
            assertEquals(36f,spent);
            assertEquals(288f,MonarchCombatRules.dungeonBlock(raw,spent));
            assertEquals(0f,MonarchCombatRules.dungeonBlock(raw,36-spent));
        }
        for(float invalid:new float[]{0,-1,Float.NaN,Float.POSITIVE_INFINITY}){
            assertEquals(0f,MonarchCombatRules.dungeonBlock(465,invalid));
            assertEquals(0f,MonarchCombatRules.dungeonBlock(invalid,36));
        }
    }
    @Test void earlierPressureLeavesOnlyItsRemainderForABurst(){
        float spent=MonarchCombatRules.block(40,36);
        assertEquals(26f,spent);
        assertEquals(26f,MonarchCombatRules.dungeonBlock(40,spent));
        assertEquals(80f,MonarchCombatRules.dungeonBlock(465,36-spent));
        assertEquals(65f,MonarchCombatRules.dungeonBlock(100,36));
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
