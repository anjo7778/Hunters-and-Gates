package com.huntersandgates.monarch;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class MonarchCreationRepairRulesTest {
    @Test void reserveIsSharedWithEquipmentAndCannotRefill(){
        int reserve=36,restored=0;
        while(reserve>=2){
            int hp=MonarchCreationRepairRules.healthForBudget(Math.min(4,reserve),8+restored,64);
            if(hp==0)break;
            restored+=hp;
            reserve-=MonarchCreationRepairRules.unitsForHealth(hp);
        }
        assertEquals(18,restored);
        assertEquals(0,reserve);
        assertEquals(0,MonarchCreationRepairRules.healthForBudget(reserve,26,64));
    }

    @Test void maintenanceNeverExceedsMissingWholeHealthOrAvailableUnits(){
        assertEquals(0,MonarchCreationRepairRules.healthForBudget(1,20,64));
        assertEquals(1,MonarchCreationRepairRules.healthForBudget(3,20,64));
        assertEquals(1,MonarchCreationRepairRules.healthForBudget(4,63,64));
        assertEquals(0,MonarchCreationRepairRules.healthForBudget(4,63.5f,64));
        assertEquals(0,MonarchCreationRepairRules.healthForBudget(4,64,64));
        assertEquals(0,MonarchCreationRepairRules.healthForBudget(4,0,64));
        assertEquals(0,MonarchCreationRepairRules.healthForBudget(4,Float.NaN,64));
        assertEquals(0,MonarchCreationRepairRules.healthForBudget(4,1,Float.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class,()->MonarchCreationRepairRules.unitsForHealth(3));
    }
}
