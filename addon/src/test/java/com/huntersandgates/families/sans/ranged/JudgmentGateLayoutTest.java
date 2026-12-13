package com.huntersandgates.families.sans.ranged;

import java.util.*;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class JudgmentGateLayoutTest {
    JudgmentGateLayout.Contact mob(int number,double x,double hp,boolean threat,boolean focus){
        return new JudgmentGateLayout.Contact(new UUID(0,number),x,64,0,hp,threat,focus);
    }
    @Test void paidCrossfireGuessesCanMiss(){
        var seen=List.of(mob(1,0,100,true,true),mob(2,20,300,true,false));
        var layout=JudgmentGateLayout.barrage(seen,5,11,true,3).orElseThrow();
        assertEquals(3,layout.zones().size());assertEquals(5,layout.blasters());assertEquals(11,layout.bones());
        assertEquals(1,JudgmentGateLayout.barrage(seen,3,5,true,3).orElseThrow().zones().size());
        assertEquals(1,JudgmentGateLayout.barrage(List.of(mob(3,0,5,false,false)),5,11,true,3).orElseThrow().zones().size());
        var bones=new ArrayList<RangedBoneProgram.Bone>();
        for(var zone:layout.zones()){
            assertEquals(seen.getFirst().id(),zone.target());
            assertTrue(JudgmentGateWave.append(bones,zone,new Vec3(0,2,5),Vec3.ZERO,new Vec3(0,1,10),new Vec3(.1,0,0)));
        }
        assertEquals(9,bones.size());
        assertEquals(11,bones.stream().mapToInt(b->b.kind().points).sum());
        for(int i=1;i<bones.size();i++)assertTrue(bones.get(i).fireTick()>bones.get(i-1).fireTick());
        var exit=bones.get(1);
        assertEquals(1.65,exit.aim().x,1e-6);
        assertTrue(bones.get(2).aim().x<0);
        assertTrue(JudgmentGateWave.forecast(exit,exit.fireTick()-5,exit.tipAt(exit.lastTick())).isEmpty());
        var wall=exit.tipAt(exit.fireTick()+1);
        var steps=JudgmentGateWave.forecast(exit,exit.fireTick()-2,wall);
        assertEquals(2,steps.size());assertEquals(2,steps.getFirst().afterTicks());
        assertEquals(wall,steps.getLast().to());
        var path=JudgmentGateWave.forecast(exit,exit.fireTick()+2,exit.tipAt(exit.lastTick()));
        assertEquals(4,path.size());
        assertTrue(path.stream().anyMatch(step->step.intersects(new net.minecraft.world.phys.AABB(1.35,0,9.7,1.95,2,10.3))));
        assertFalse(path.stream().anyMatch(step->step.intersects(new net.minecraft.world.phys.AABB(-1.95,0,9.7,-1.35,2,10.3))));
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
