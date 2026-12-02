package com.huntersandgates.society.commerce;

import java.util.Random;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NpcRepairRulesTest {
    @Test void repairConsumesOnlyNeededNativeMaterialUnits(){
        for(int max=0;max<=512;max++)
            for(int damage=-1;damage<=max+1;damage++)
                for(int count=0;count<=6;count++){
                    boolean eligible=max>=4&&damage>0&&damage<max&&2L*damage>=max&&count>0;
                    var plan=NpcRepairRules.plan(max,damage,count);
                    assertEquals(eligible,plan!=null);
                    if(plan!=null){
                        int unit=max/4,remaining=damage,used=0;
                        while(remaining>0&&used<count&&used<4){remaining=Math.max(0,remaining-unit);used++;}
                        assertEquals(used,plan.units());
                        assertEquals(remaining,plan.damageAfter());
                        assertTrue(plan.damageAfter()<damage);
                    }
                }
        assertNull(NpcRepairRules.plan(Integer.MAX_VALUE,Integer.MAX_VALUE-1,64));
    }

    @Test void discretionaryBudgetProtectsNativeWallet(){
        var random=new Random(316);
        for(int i=0;i<100_000;i++){
            long wallet=random.nextLong(1_000_000_000_000_001L);
            long fee=random.nextLong(0,1_000_000_000_001L);
            assertEquals(fee>=1&&fee*4<=wallet,NpcRepairRules.affordable(wallet,fee));
        }
        assertTrue(NpcRepairRules.affordable(Long.MAX_VALUE,1_000_000_000_000L));
        assertFalse(NpcRepairRules.affordable(Long.MAX_VALUE,Long.MAX_VALUE));
        assertFalse(NpcRepairRules.affordable(-1,1));
        assertFalse(NpcRepairRules.affordable(100,26));
        assertTrue(NpcRepairRules.affordable(100,25));
    }

    @Test void narrowSupplyRegistryDoesNotIncludeOtherItems(){
        assertTrue(NpcRepairRules.supply("minecraft:iron_ingot"));
        assertTrue(NpcRepairRules.supply("minecraft:diamond"));
        assertFalse(NpcRepairRules.supply("minecraft:stick"));
        assertFalse(NpcRepairRules.supply("modded:diamond"));
        assertFalse(NpcRepairRules.supply(null));
    }
}
