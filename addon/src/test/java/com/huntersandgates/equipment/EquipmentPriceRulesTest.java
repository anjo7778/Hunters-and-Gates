package com.huntersandgates.equipment;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.equipment.EquipmentPriceRules.*;

final class EquipmentPriceRulesTest {
    private static Profile gear(Grade grade){return new Profile(grade,Rarity.COMMON,Kind.WEAPON);}
    @Test void gradesAnchorToExistingNativeCrystalsAndSeparateDiscovery(){
        for(Grade g:Grade.values()){
            assertEquals(g.ordinal()<=Grade.S.ordinal()?g.name().toLowerCase(java.util.Locale.ROOT):"s",g.nativeAnchor());
            assertEquals(g==Grade.OMEGA||g==Grade.GOD,gear(g).discoveryOnly());
        }
        long prior=0;
        for(Grade g:Grade.values()){
            if(g.ordinal()<Grade.S.ordinal())continue;
            long price=value(gear(g),100,1,0,0,false,10000,false);
            assertTrue(price>prior);
            prior=price;
        }
        assertFalse(new Profile(Grade.GOD,Rarity.MYTHICAL,Kind.COMPONENT).discoveryOnly(),
            "Discovery-only finished gear policy does not forbid refining a found material");
        assertTrue(new Profile(Grade.B,Rarity.UNIQUE,Kind.ARTIFACT).unique());
    }
    @Test void exactConditionAndPaidEnhancementPremiums(){
        var p=gear(Grade.D);
        assertEquals(400,value(p,100,1,0,0,false,10000,false));
        assertEquals(260,value(p,100,1,0,0,false,5000,false));
        assertEquals(580,value(p,100,1,3,0,false,10000,false));
        assertEquals(2030,value(p,100,1,3,4,false,10000,false));
        assertEquals(2436,value(p,100,1,3,4,true,10000,false));
        assertEquals(2842,value(p,100,1,3,4,2,10000,false));
        assertEquals(3654,value(p,100,1,3,4,4,10000,false));
        assertEquals(0,value(p,100,1,0,0,5,10000,false));
        var artifact=new Profile(Grade.S,Rarity.RARE,Kind.ARTIFACT);
        assertEquals(1000,value(artifact,100,1,0,0,false,10000,true));
        assertEquals(250,value(artifact,100,1,0,0,false,2500,true));
        assertEquals(0,value(artifact,100,1,0,0,false,0,true));
        assertEquals(180,value(new Profile(Grade.C,Rarity.COMMON,Kind.INGOT),100,4,0,0,false,10000,false));
    }
    @Test void boundedArithmeticAndMalformedInputsFailClosed(){
        var p=gear(Grade.GOD);
        assertEquals(MAX_PRICE,value(p,Long.MAX_VALUE,99,3,4,true,10000,false));
        for(long anchor:new long[]{Long.MIN_VALUE,-1,0})assertEquals(0,value(p,anchor,1,0,0,false,10000,false));
        for(int count:new int[]{0,-1,100,Integer.MAX_VALUE})assertEquals(0,value(p,100,count,0,0,false,10000,false));
        assertEquals(0,value(p,100,1,2,1,false,10000,false));
        assertEquals(0,value(p,100,1,4,0,false,10000,false));
        assertEquals(0,value(p,100,1,3,5,false,10000,false));
        assertEquals(0,value(p,100,1,0,0,false,10001,false));
        assertEquals(0,value(new Profile(Grade.C,Rarity.RARE,Kind.RUNESTONE),100,1,1,0,false,10000,false));
    }
}
