package com.huntersandgates.families.sans.ranged;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

final class RangedGravityProgramTest {
    private RangedGravityProgram plan(RangedPreferences.GravityAction action,RangedGravityProgram.Target target){return new RangedGravityProgram(action,List.of(target),Vec3.ZERO,new Vec3(0,0,1),6,32,100,20);}
    private RangedGravityProgram.Target target(double mass,double soul,double resistance){return new RangedGravityProgram.Target(UUID.randomUUID(),mass,soul,resistance);}
    @Test void actualMassOpposingSoulAndResistanceReduceForceInsteadOfGrantingImmunityByLevel(){
        var light=target(1,10,0);var heavy=target(16,10,0);var soul=target(1,1000,0);var resistant=target(1,10,.9);var immune=target(1,10,1);
        double normal=plan(RangedPreferences.GravityAction.WELL,light).acceleration(light);
        assertTrue(normal>0);assertTrue(plan(RangedPreferences.GravityAction.WELL,heavy).acceleration(heavy)<normal);
        assertTrue(plan(RangedPreferences.GravityAction.WELL,soul).acceleration(soul)<normal);assertTrue(plan(RangedPreferences.GravityAction.WELL,resistant).acceleration(resistant)<normal);
        assertEquals(0,plan(RangedPreferences.GravityAction.WELL,immune).acceleration(immune));
    }
    @Test void deliberateActionChargeAndFiniteWindowConstrainTheSameOriginalWorkload(){
        var body=target(1,10,0);var position=new Vec3(3,0,0);
        for(var action:RangedPreferences.GravityAction.values()){
            var p=plan(action,body);assertEquals(Vec3.ZERO,p.impulse(body,position,5));assertEquals(Vec3.ZERO,p.impulse(body,position,38));
            var v=p.impulse(body,position,6);assertTrue(v.lengthSqr()>0);
            switch(action){case WELL->assertTrue(v.x<0);case REPULSION->assertTrue(v.x>0);case GRIP->assertTrue(v.z>0);case CRUSH->{assertTrue(v.y>0);assertTrue(p.impulse(body,position,30).y<0);}}
        }
        var p=plan(RangedPreferences.GravityAction.WELL,body);assertThrows(IllegalArgumentException.class,()->p.acceleration(new RangedGravityProgram.Target(body.id(),1,10,0)));
    }
}
