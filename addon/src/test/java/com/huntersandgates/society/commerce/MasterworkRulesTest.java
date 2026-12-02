package com.huntersandgates.society.commerce;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MasterworkRulesTest {
    @Test void qualificationRequiresBothEarnedThresholds() {
        for(int days=-1;days<=366;days++)
            for(int reputation=-1;reputation<=101;reputation++)
                assertEquals(days>=60&&reputation>=85&&reputation<=100,MasterworkRules.qualified(days,reputation));
    }
    @Test void durabilityIsBoundedAndNeverOverflows() {
        int previous=0;
        for(int base=-1;base<=6000;base++){
            int improved=MasterworkRules.improvedDurability(base);
            if(base>=100&&base<=5000){
                assertEquals(base+base*15/100,improved);
                assertTrue(improved>=previous&&improved>base);
                previous=improved;
            }else assertEquals(0,improved);
        }
        assertEquals(0,MasterworkRules.improvedDurability(Integer.MAX_VALUE));
        assertEquals(0,MasterworkRules.improvedDurability(Integer.MIN_VALUE));
    }
    @Test void actualAdditionalLaborIsBounded() {
        for(int days=1;days<=8;days++) assertEquals(days+2,MasterworkRules.workDays(days));
        assertThrows(IllegalArgumentException.class,()->MasterworkRules.workDays(0));
        assertThrows(IllegalArgumentException.class,()->MasterworkRules.workDays(9));
    }
}
