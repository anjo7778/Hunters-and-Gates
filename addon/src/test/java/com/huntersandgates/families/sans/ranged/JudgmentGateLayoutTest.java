package com.huntersandgates.families.sans.ranged;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class JudgmentGateLayoutTest {
    JudgmentGateLayout.Contact mob(int number,double x,double hp,boolean threat,boolean focus){
        return new JudgmentGateLayout.Contact(new UUID(0,number),x,64,0,hp,threat,focus);
    }
    @Test void oneDurableBodyConcentrates(){
        var plan=JudgmentGateLayout.plan(List.of(mob(1,0,300,true,false)),8,64,true,3).orElseThrow();
        assertEquals(1,plan.zones().size());assertEquals(3,plan.blasters());assertEquals(5,plan.bones());
        assertEquals(9,plan.weight());assertEquals(24,plan.zones().getFirst().fireTick());
    }
    @Test void crowdedGroupStaysLocal(){
        var plan=JudgmentGateLayout.plan(List.of(mob(1,0,20,false,false),mob(2,1,10,true,false),mob(3,5,30,false,false)),4,8,true,3).orElseThrow();
        var z=plan.zones().getFirst();assertEquals(3,z.occupants());assertTrue(z.titan());assertEquals(new UUID(0,2),z.target());
    }
    @Test void spreadUsesDistinctZonesAndReadableStagger(){
        var mobs=List.of(mob(1,0,100,true,false),mob(2,24,80,true,false),mob(3,48,60,true,false),mob(4,72,50,true,false));
        var plan=JudgmentGateLayout.plan(mobs,5,11,true,3).orElseThrow();
        assertEquals(3,plan.zones().size());assertEquals(5,plan.blasters());assertEquals(11,plan.bones());
        assertEquals(List.of(24,32,40),plan.zones().stream().map(JudgmentGateLayout.Zone::fireTick).toList());
        assertEquals(plan,JudgmentGateLayout.plan(mobs.reversed(),5,11,true,3).orElseThrow());
    }
    @Test void noSilentRetargetOrDuplicate(){
        var f=mob(1,0,4,false,true);var other=mob(2,25,400,true,false);
        assertEquals(f.id(),JudgmentGateLayout.plan(List.of(other,f),8,64,true,3).orElseThrow().zones().getFirst().target());
        assertTrue(JudgmentGateLayout.plan(List.of(other,mob(1,0,0,false,true)),8,64,true,3).isEmpty());
        assertTrue(JudgmentGateLayout.plan(List.of(other,other),8,64,true,3).isEmpty());
        assertTrue(JudgmentGateLayout.plan(List.of(mob(2,25,0,true,false)),8,64,true,3).isEmpty());
    }
    @Test void capsHoldAcrossProgressionBudgets(){
        var mobs=new ArrayList<JudgmentGateLayout.Contact>();
        for(int i=0;i<32;i++)mobs.add(mob(i+1,i*3,100-i,true,false));
        for(int skulls=0;skulls<=12;skulls++)for(int bones=0;bones<=24;bones++)for(int limit=1;limit<=3;limit++){
            var plan=JudgmentGateLayout.plan(mobs,skulls,bones,true,limit);
            if(skulls==0||bones<3){assertTrue(plan.isEmpty());continue;}
            var p=plan.orElseThrow();
            assertTrue(p.blasters()<=skulls&&p.bones()<=bones&&p.zones().size()<=limit);
        }
        mobs.add(mob(33,-10,100,false,false));
        assertTrue(JudgmentGateLayout.plan(mobs,48,384,true,3).isEmpty());
    }
    @Test void noTitanByCapacityAlone(){
        var plan=JudgmentGateLayout.plan(List.of(mob(1,0,1000,true,false)),48,384,false,3).orElseThrow();
        assertFalse(plan.zones().getFirst().titan());
        assertThrows(IllegalArgumentException.class,()->mob(1,Double.NaN,0,true,false));
    }
}
