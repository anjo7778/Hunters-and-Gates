package com.huntersandgates.society.commerce;

import java.util.Random;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NpcCraftRulesTest {
    @Test void exactIngredientAndWarehouseCapacityConservation(){
        for(int iron=-1;iron<=65;iron++)for(int sticks=-1;sticks<=65;sticks++)
            for(int capacity=2;capacity<=32;capacity++)for(int lots=0;lots<=capacity+1;lots++){
                var plan=NpcCraftRules.plan(iron,sticks,lots,capacity);
                int remaining=lots-(iron==2?1:0)-(sticks==1?1:0);
                boolean eligible=iron>=2&&iron<=64&&sticks>=1&&sticks<=64
                        &&lots>=2&&lots<=capacity&&remaining<capacity;
                if(eligible){
                    if(plan==null||plan.ironLeft()+2!=iron||plan.sticksLeft()+1!=sticks
                            ||plan.freedLots()!=lots-remaining||lots-plan.freedLots()+1>capacity)
                        fail("Invalid material conservation or output capacity");
                }else if(plan!=null)fail("An invalid or over-capacity recipe was accepted");
            }
        var random=new Random(316);
        for(int i=0;i<100_000;i++){
            int capacity=random.nextInt(2,513),lots=random.nextInt(2,capacity+1);
            int iron=random.nextInt(2,65),sticks=random.nextInt(1,65);
            var plan=NpcCraftRules.plan(iron,sticks,lots,capacity);
            if(plan==null){
                assertEquals(capacity,lots);assertTrue(iron>2&&sticks>1);
            }else{
                assertEquals(iron,plan.ironLeft()+2);
                assertEquals(sticks,plan.sticksLeft()+1);
                assertTrue(lots-plan.freedLots()+1<=capacity);
            }
        }
    }

    @Test void fullWarehouseMayOnlyReuseExhaustedIngredientSlots(){
        assertNull(NpcCraftRules.plan(4,3,512,512));
        assertEquals(new NpcCraftRules.Plan(0,2,1),NpcCraftRules.plan(2,3,512,512));
        assertEquals(new NpcCraftRules.Plan(2,0,1),NpcCraftRules.plan(4,1,512,512));
        assertEquals(new NpcCraftRules.Plan(0,0,2),NpcCraftRules.plan(2,1,512,512));
        assertNull(NpcCraftRules.plan(Integer.MAX_VALUE,1,2,512));
        assertNull(NpcCraftRules.plan(2,1,Integer.MAX_VALUE,512));
    }

    @Test void onlyReviewedOrdinaryIngredientsAreSupported(){
        assertTrue(NpcCraftRules.ingredient("minecraft:iron_ingot"));
        assertTrue(NpcCraftRules.ingredient("minecraft:stick"));
        assertFalse(NpcCraftRules.ingredient("minecraft:diamond"));
        assertFalse(NpcCraftRules.ingredient("modded:iron_ingot"));
        assertFalse(NpcCraftRules.ingredient(null));
    }
}
