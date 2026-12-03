package com.huntersandgates.immersion;

import java.util.HashSet;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class LocalPatrolPolicyTest {
    @Test void allEightLocalWaypointsAreStableAndBounded(){
        var points=new HashSet<LocalPatrolPolicy.Offset>();
        for(int i=0;i<8;i++){
            var p=LocalPatrolPolicy.waypoint(i);
            assertTrue(points.add(p));
            assertEquals(p,LocalPatrolPolicy.waypoint(i+8));
            assertEquals(p,LocalPatrolPolicy.waypoint(i-8));
            assertTrue(LocalPatrolPolicy.within(p.x()+.5,64,p.z()+.5,0,64,0));
        }
        assertFalse(LocalPatrolPolicy.within(13.5,64,.5,0,64,0));
        assertFalse(LocalPatrolPolicy.within(.5,68,.5,0,64,0));
        assertFalse(LocalPatrolPolicy.within(Double.NaN,64,.5,0,64,0));
    }
    @Test void workRequiresCompletedPhysicalProgressAtTheActualWaypoint(){
        assertTrue(LocalPatrolPolicy.completed(.5,.5,6.5,64,.5,6,64,0,true));
        assertFalse(LocalPatrolPolicy.completed(.5,.5,6.5,64,.5,6,64,0,false));
        assertFalse(LocalPatrolPolicy.completed(.5,.5,2.5,64,.5,6,64,0,true));
        assertFalse(LocalPatrolPolicy.completed(6,.5,6.5,64,.5,6,64,0,true));
        assertFalse(LocalPatrolPolicy.completed(.5,.5,6.5,66,.5,6,64,0,true));
        assertFalse(LocalPatrolPolicy.completed(.5,.5,6.5,64,Double.NaN,6,64,0,true));
        assertFalse(LocalPatrolPolicy.expired(100,339));
        assertTrue(LocalPatrolPolicy.expired(100,340));
        assertTrue(LocalPatrolPolicy.expired(100,99));
    }
}
