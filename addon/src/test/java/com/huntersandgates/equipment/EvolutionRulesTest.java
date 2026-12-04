package com.huntersandgates.equipment;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EvolutionRulesTest {
    @Test void fourPaidTransitionsRequireFullyReinforcedGear(){
        assertEquals(5,EvolutionRules.Stage.values().length);
        for(int stage=0;stage<4;stage++){
            int next=stage+1;
            var step=EvolutionRules.next(stage,3,2*next,0).orElseThrow();
            assertEquals(next,step.nextStage());
            assertEquals(2*next,step.crystals());
            assertEquals(6+6*next,step.experienceLevels());
            assertEquals(next*.5,EvolutionRules.weaponBonus(next));
            assertEquals(next*.25,EvolutionRules.armorToughness(next));
            assertTrue(EvolutionRules.next(stage,3,2*next-1,0).isEmpty());
            for(int reinforcement:new int[]{-1,0,1,2,4})
                assertTrue(EvolutionRules.next(stage,reinforcement,64,0).isEmpty());
        }
        assertEquals(39,EvolutionRules.next(3,3,8,9).orElseThrow().experienceLevels());
        assertTrue(EvolutionRules.next(3,3,8,10).isEmpty());
    }
    @Test void noMalformedCappedOrOverflowingEvolution(){
        for(int stage:new int[]{Integer.MIN_VALUE,-1,4,5,Integer.MAX_VALUE})
            assertTrue(EvolutionRules.next(stage,3,64,0).isEmpty());
        assertTrue(EvolutionRules.next(0,3,64,-1).isEmpty());
        assertTrue(EvolutionRules.next(0,3,64,Long.MAX_VALUE).isEmpty());
        assertEquals(0,EvolutionRules.weaponBonus(5));
        assertEquals(0,EvolutionRules.armorToughness(-1));
    }
}
