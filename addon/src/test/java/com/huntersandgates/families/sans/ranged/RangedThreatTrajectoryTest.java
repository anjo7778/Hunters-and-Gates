package com.huntersandgates.families.sans.ranged;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import net.minecraft.world.phys.*;
import org.junit.jupiter.api.Test;

final class RangedThreatTrajectoryTest {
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
