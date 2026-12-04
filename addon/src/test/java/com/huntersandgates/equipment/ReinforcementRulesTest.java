package com.huntersandgates.equipment;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ReinforcementRulesTest {
    @Test void exactBoundedCostsAndBonuses(){
        for(int i=0;i<3;i++){
            var step=ReinforcementRules.next(i,i+1,0).orElseThrow();
            assertEquals(i+1,step.nextLevel());
            assertEquals(i+1,step.crystals());
            assertEquals(6*(i+1),step.experienceLevels());
            assertEquals(.5*(i+1),ReinforcementRules.weaponBonus(i+1));
            assertEquals(.25*(i+1),ReinforcementRules.armorToughness(i+1));
            assertTrue(ReinforcementRules.next(i,i,0).isEmpty());
        }
        assertEquals(39,ReinforcementRules.next(2,3,21).orElseThrow().experienceLevels());
        assertTrue(ReinforcementRules.next(2,3,22).isEmpty());
    }
    @Test void malformedAndCappedLevelsCannotAdvance(){
        for(int invalid:new int[]{Integer.MIN_VALUE,-1,3,4,Integer.MAX_VALUE})
            assertTrue(ReinforcementRules.next(invalid,64,0).isEmpty());
        assertEquals(0,ReinforcementRules.weaponBonus(4));
        assertEquals(0,ReinforcementRules.armorToughness(-1));
        assertTrue(ReinforcementRules.next(0,64,-1).isEmpty());
        assertTrue(ReinforcementRules.next(0,64,Long.MAX_VALUE).isEmpty());
    }
}
