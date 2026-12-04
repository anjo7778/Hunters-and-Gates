package com.huntersandgates.equipment;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class ExceptionalTreasureRulesTest{
    @Test void exactStableWeightsAndDeterministicIdentity(){
        var counts=new HashMap<String,Integer>();
        for(int i=0;i<ExceptionalTreasureRules.BASIS;i++)counts.merge(ExceptionalTreasureRules.outcome(i),1,Integer::sum);
        int total=0;
        for(var entry:ExceptionalTreasureRules.table()){
            assertEquals(entry.weight(),counts.get(entry.id()).intValue());total+=entry.weight();
        }
        assertEquals(27,ExceptionalTreasureRules.table().size());
        assertEquals(980,total);
        assertEquals(9020,counts.get("").intValue());
        assertEquals(25,ExceptionalTreasureRules.table(1).size());
        for(int i=0;i<920;i++)assertEquals(ExceptionalTreasureRules.outcome(1,i),ExceptionalTreasureRules.outcome(2,i));
        for(int i=920;i<10000;i++)assertEquals("",ExceptionalTreasureRules.outcome(1,i));
        assertEquals("huntersgates:monarchs_crown",ExceptionalTreasureRules.outcome(2,920));
        assertEquals("huntersgates:nullstone_relic",ExceptionalTreasureRules.outcome(2,930));
        assertThrows(IllegalArgumentException.class,()->ExceptionalTreasureRules.table(3));
        var id=new UUID(41,298);
        assertEquals(ExceptionalTreasureRules.roll(31,id),ExceptionalTreasureRules.roll(31,id));
        assertThrows(IllegalArgumentException.class,()->ExceptionalTreasureRules.outcome(-1));
        assertThrows(IllegalArgumentException.class,()->ExceptionalTreasureRules.outcome(10000));
    }
}
