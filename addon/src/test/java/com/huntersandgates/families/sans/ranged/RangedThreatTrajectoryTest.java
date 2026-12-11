package com.huntersandgates.families.sans.ranged;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import net.minecraft.world.phys.*;
import org.junit.jupiter.api.Test;

final class RangedThreatTrajectoryTest {
    @Test void anEnemyThatCanTurnCannotMakeASidestepInsideItsReachLookSafe(){
        var fixed=new AABB(-.2,.8,0,.2,1.2,2);var corners=new ArrayList<Vec3>();
        for(double x:new double[]{-.2,.2})for(double y:new double[]{.8,1.2})for(double z:new double[]{0,2})corners.add(new Vec3(x,y,z));
        var side=new AABB(1.1,0,-.2,1.7,1.8,.4);
        assertFalse(RangedThreatTrajectory.Segment.volume(3,fixed).intersects(side));
        var turned=RangedThreatTrajectory.Segment.rotatingVolume(3,corners,new Vec3(0,1,0),Vec3.ZERO,.2);
        assertTrue(turned.intersects(side));assertFalse(turned.intersects(side.move(2,0,0)));
        assertThrows(IllegalArgumentException.class,()->RangedThreatTrajectory.Segment.rotatingVolume(3,corners.subList(0,7),Vec3.ZERO,Vec3.ZERO,0));
    }
    @Test void nativeMeleeVolumeCannotBecomeATinyCenterLineOrDisappearFromJointEscape(){
        var original=new AABB(-1,0,-1,1,2,1);var segment=RangedThreatTrajectory.Segment.volume(3,original);
        var edge=new AABB(.7,0,.7,1.3,1.8,1.3);assertTrue(segment.intersects(edge));
        var threat=new RangedThreatTrajectory(UUID.randomUUID(),List.of(segment));
        assertFalse(RangedThreatTrajectory.avoidsAll(List.of(threat),List.of(edge,edge,edge)));
        assertTrue(RangedThreatTrajectory.avoidsAll(List.of(threat),List.of(edge,edge,edge.move(2,0,0))));
        assertThrows(IllegalArgumentException.class,()->RangedThreatTrajectory.Segment.volume(3,new AABB(0,0,0,9,2,1)));
        assertThrows(IllegalArgumentException.class,()->RangedThreatTrajectory.Segment.volume(0,original));
    }
    private RangedThreatTrajectory crossing(double z,int tick){return new RangedThreatTrajectory(UUID.randomUUID(),List.of(new RangedThreatTrajectory.Segment(tick,new Vec3(-3,1,z),new Vec3(3,1,z),1)));}
    private final AABB body=new AABB(-.3,0,-.3,.3,1.8,.3);
    @Test void oneEscapeMustAvoidBothActuallyObservedAttacksAtTheirNativeTicks(){
        var incoming=crossing(0,3);var other=crossing(2,3);assertTrue(incoming.threatensStationary(body));
        var apparentlySafe=List.of(body.minmax(body.move(0,0,1)),body.move(0,0,1).minmax(body.move(0,0,2)),body.move(0,0,2));
        assertTrue(RangedThreatTrajectory.avoidsAll(List.of(incoming),apparentlySafe));
        assertFalse(RangedThreatTrajectory.avoidsAll(List.of(incoming,other),apparentlySafe));
        var joint=List.of(body.minmax(body.move(0,0,-1)),body.move(0,0,-1).minmax(body.move(0,0,-2)),body.move(0,0,-2));
        assertTrue(RangedThreatTrajectory.avoidsAll(List.of(incoming,other),joint));
    }
    @Test void destinationAloneCannotHideAnUnsafeSweptRouteOrAMissingFutureTick(){
        var incoming=crossing(0,1);
        assertFalse(RangedThreatTrajectory.avoidsAll(List.of(incoming),List.of(body.minmax(body.move(0,0,3)))));
        assertFalse(RangedThreatTrajectory.avoidsAll(List.of(crossing(0,3)),List.of(body.move(0,0,3))));
        assertFalse(RangedThreatTrajectory.avoidsAll(List.of(),List.of(body)));
        assertThrows(IllegalArgumentException.class,()->new RangedThreatTrajectory(UUID.randomUUID(),List.of(new RangedThreatTrajectory.Segment(1,Vec3.ZERO,new Vec3(129,0,0),1))));
    }
}
