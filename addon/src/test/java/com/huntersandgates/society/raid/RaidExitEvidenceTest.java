package com.huntersandgates.society.raid;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.society.raid.RaidInstanceScope.*;
import static com.huntersandgates.society.raid.RaidExitEvidence.*;

class RaidExitEvidenceTest {
    @Test void nativeSuppressionDeferralAndUnvisitedCoordinatesNeverAuthorizeRoutes(){
        var a=new Point(0,70,0);var b=new Point(1,70,0);var c=new Point(2,70,0);
        var volumes=List.of(new Volume(a,new Point(8,74,8)));var visited=List.of(a,b,c);
        assertEquals(Status.UNKNOWN,review(null,volumes,visited).status());
        assertEquals(Status.NOT_REGISTERED,review(new NativeExit(false,false,false,null),volumes,visited).status());
        assertEquals(new Report(Status.SUPPRESSED,true,null),review(new NativeExit(true,true,true,c),volumes,visited));
        assertEquals(new Report(Status.DEFERRED,true,null),review(new NativeExit(true,false,true,c),volumes,visited));
        assertEquals(new Report(Status.NOT_OBSERVED,true,null),
                review(new NativeExit(true,false,false,new Point(3,70,0)),volumes,visited));
        assertEquals(new Report(Status.OBSERVED,false,c),review(new NativeExit(false,false,false,c),volumes,visited));
        assertEquals(Status.UNKNOWN,review(new NativeExit(false,false,false,new Point(20,70,0)),volumes,visited).status());
        assertEquals(Status.UNKNOWN,review(new NativeExit(false,false,false,c),volumes,
                List.of(a,c,new Point(20,70,0))).status());
    }

    @Test void routeEndsAtObservedDestinationRatherThanInventingNewConnections(){
        var a=new Point(0,70,0);var b=new Point(1,70,0);var c=new Point(2,70,0);var d=new Point(3,70,0);
        var trail=RaidTraversalTrail.start(a,0);
        trail=RaidTraversalTrail.observe(trail,b,1);
        trail=RaidTraversalTrail.observe(trail,c,2);
        trail=RaidTraversalTrail.observe(trail,d,3);
        assertEquals(List.of(c,b),RaidTraversalTrail.backtrackTo(trail,d,b,3,6));
        assertEquals(List.of(c),RaidTraversalTrail.backtrackTo(trail,d,b,3,1));
        assertTrue(RaidTraversalTrail.backtrackTo(trail,d,d,3,6).isEmpty());
        assertTrue(RaidTraversalTrail.backtrackTo(trail,d,new Point(4,70,0),3,6).isEmpty());
        assertTrue(RaidTraversalTrail.backtrackTo(trail,d,b,9,6).isEmpty());
        assertEquals(List.of(c,b,a),RaidTraversalTrail.backtrack(trail,d,3,6));
    }
}
