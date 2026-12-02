package com.huntersandgates.society.commerce;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class DutyArmamentPolicyTest {
    @Test void onlyExistingDutyRolesCanPurchaseOneItem(){
        for(String role:new String[]{"POLICE","POLICE_OFFICER","SOLDIER"})
            assertTrue(DutyArmamentPolicy.profession(role));
        for(String role:new String[]{"HUNTER","CLERK","DOCTOR","REPORTER",""})
            assertFalse(DutyArmamentPolicy.profession(role));
        assertFalse(DutyArmamentPolicy.profession(null));
        assertTrue(DutyArmamentPolicy.eligible(true,true,false,1000,100));
        assertFalse(DutyArmamentPolicy.eligible(true,true,true,1000,100));
        assertFalse(DutyArmamentPolicy.eligible(true,false,false,1000,100));
        assertFalse(DutyArmamentPolicy.eligible(false,true,false,1000,100));
    }
    @Test void boundedPurchaseNeverCreatesDebtOrConsumesProtectedSavings(){
        for(long balance=-5;balance<=10_000;balance++){
            long limit=DutyArmamentPolicy.limit(balance);
            assertTrue(limit>=0&&limit<=DutyArmamentPolicy.MAX_BID);
            if(balance<=DutyArmamentPolicy.CASH_RESERVE)assertEquals(0,limit);
            else assertTrue(balance-limit>=DutyArmamentPolicy.CASH_RESERVE&&limit<=balance/10);
        }
        assertEquals(DutyArmamentPolicy.MAX_BID,DutyArmamentPolicy.limit(Long.MAX_VALUE));
        assertFalse(DutyArmamentPolicy.eligible(true,true,false,1000,0));
        assertFalse(DutyArmamentPolicy.eligible(true,true,false,1000,101));
    }
}
