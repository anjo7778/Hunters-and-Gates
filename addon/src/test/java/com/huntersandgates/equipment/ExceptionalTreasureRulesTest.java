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
        assertEquals(25,ExceptionalTreasureRules.table().size());
        assertEquals(920,total);
        assertEquals(9080,counts.get("").intValue());
        var id=new UUID(41,298);
        assertEquals(ExceptionalTreasureRules.roll(31,id),ExceptionalTreasureRules.roll(31,id));
        assertThrows(IllegalArgumentException.class,()->ExceptionalTreasureRules.outcome(-1));
        assertThrows(IllegalArgumentException.class,()->ExceptionalTreasureRules.outcome(10000));
    }
}
