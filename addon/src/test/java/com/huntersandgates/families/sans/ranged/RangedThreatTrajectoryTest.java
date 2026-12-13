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
    @Test void eightStaggeredShotsNeedOneJointEscapeAndTheLastShotCanVetoIt(){
        var shots=new java.util.ArrayList<RangedThreatTrajectory>();
        for(int i=0;i<7;i++)shots.add(crossing(0,1+i%4));
        var left=java.util.Collections.nCopies(4,body.move(0,0,-1.25));
        var right=java.util.Collections.nCopies(4,body.move(0,0,1.25));
        assertTrue(RangedThreatTrajectory.avoidsAll(shots,right));
        shots.add(crossing(1.25,4));
        assertFalse(RangedThreatTrajectory.avoidsAll(shots,right));
        assertTrue(RangedThreatTrajectory.avoidsAll(shots,left));
        java.util.Collections.reverse(shots);
        assertFalse(RangedThreatTrajectory.avoidsAll(shots,right));
        assertFalse(RangedThreatTrajectory.avoidsAll(shots,java.util.Collections.nCopies(4,body)));
    }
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
    private static boolean contains(AABB outer,AABB inner){return outer.minX<=inner.minX+1e-9&&outer.minY<=inner.minY+1e-9&&outer.minZ<=inner.minZ+1e-9
            &&outer.maxX+1e-9>=inner.maxX&&outer.maxY+1e-9>=inner.maxY&&outer.maxZ+1e-9>=inner.maxZ;}
    @Test void analyticBroadPhaseEnclosesEveryGroundedCandidateAndActualDrift(){
        var velocity=new Vec3(.2,-.0784,-.1);var translation=new Vec3(.28,0,.1);
        for(double reach:new double[]{3,8}){
            var possible=RangedThreatReachability.possibleBodies(body,velocity,translation,true,.08,reach);assertEquals(4,possible.size());
            for(int direction=0;direction<8;direction++)for(double distance:new double[]{1.25,2.5,reach})for(boolean step:new boolean[]{false,true}){
                double angle=direction*Math.PI/4;var delta=new Vec3(Math.cos(angle)*distance,0,Math.sin(angle)*distance);
                var actual=RangedEvasionEnvelope.forecast(body,delta,velocity,translation,4,step);
                for(int tick=0;tick<4;tick++)assertTrue(contains(possible.get(tick),actual.get(tick)),"Every original native candidate/tick must remain enclosed");
            }
        }
    }
    @Test void analyticBroadPhaseEnclosesActualAirborneIntervalsAndHeldPacketPoses(){
        var elevated=body.move(0,10,0);var velocity=new Vec3(.1,.36,-.1);var translation=new Vec3(.2,.41,0);
        var possible=RangedThreatReachability.possibleBodies(elevated,velocity,translation,false,.08,3);
        for(int direction=0;direction<8;direction++)for(double distance:new double[]{1.25,2.5,3}){
            double angle=direction*Math.PI/4;var actual=RangedEvasionEnvelope.airborne(elevated,new Vec3(Math.cos(angle)*distance,0,Math.sin(angle)*distance),velocity,translation,4,.08);
            for(int tick=0;tick<4;tick++)assertTrue(contains(possible.get(tick),actual.get(tick)));
        }
    }
    @Test void departingFarArrowCanBeRejectedButFastIncomingArrowRemains(){
        var possible=RangedThreatReachability.possibleBodies(body,Vec3.ZERO,Vec3.ZERO,true,.08,3);
        assertFalse(RangedThreatReachability.couldReach(possible,new Vec3(10,1,0),new Vec3(1,0,0),.5,false));
        assertTrue(RangedThreatReachability.couldReach(possible,new Vec3(12,1,0),new Vec3(-3,0,0),.5,false));
    }
    @Test void arrowMissingCurrentBodyButCrossingAnEscapeCannotBeOmitted(){
        var possible=RangedThreatReachability.possibleBodies(body,Vec3.ZERO,Vec3.ZERO,true,.08,3);
        assertTrue(RangedThreatReachability.couldReach(possible,new Vec3(2.5,1,4),new Vec3(0,0,-2),.5,false));
    }
    @Test void actualNativeDriftCanMakeAnOtherwiseUnreachableArrowRelevant(){
        var fixed=RangedThreatReachability.possibleBodies(body,Vec3.ZERO,Vec3.ZERO,true,.08,3);
        var drifting=RangedThreatReachability.possibleBodies(body,Vec3.ZERO,new Vec3(2,0,0),true,.08,3);
        assertFalse(RangedThreatReachability.couldReach(fixed,new Vec3(8,1,0),new Vec3(.2,0,0),.5,false));
        assertTrue(RangedThreatReachability.couldReach(drifting,new Vec3(8,1,0),new Vec3(.2,0,0),.5,false));
    }
    @Test void positiveArrowGravityCannotBeReplacedByAStraightLine(){
        var possible=RangedThreatReachability.possibleBodies(body,Vec3.ZERO,Vec3.ZERO,true,.08,3);
        assertTrue(RangedThreatReachability.couldReach(possible,new Vec3(0,3.5,0),new Vec3(0,-.2,0),.5,false));
        assertFalse(RangedThreatReachability.couldReach(possible,new Vec3(0,3.5,0),new Vec3(0,-.2,0),.5,true));
    }
    @Test void nativeJumpEnvelopeCannotBeApproximatedByAGroundedBody(){
        var elevated=body.move(0,10,0);
        var ground=RangedThreatReachability.possibleBodies(elevated,Vec3.ZERO,Vec3.ZERO,true,.08,3);
        var jump=RangedThreatReachability.possibleBodies(elevated,new Vec3(0,.36,0),Vec3.ZERO,false,.08,3);
        assertFalse(RangedThreatReachability.couldReach(ground,new Vec3(0,13,4),new Vec3(0,0,-2),.5,false));
        assertTrue(RangedThreatReachability.couldReach(jump,new Vec3(0,13,4),new Vec3(0,0,-2),.5,false));
    }
    @Test void uncertainMotionOrIncompleteEnvelopeAlwaysKeepsOriginalWorldChecks(){
        assertTrue(RangedThreatReachability.couldReach(List.of(),new Vec3(10,1,0),new Vec3(1,0,0),.5,false));
        assertTrue(RangedThreatReachability.couldReach(List.of(body),new Vec3(10,1,0),new Vec3(1,0,0),.5,false));
        assertTrue(RangedThreatReachability.possibleBodies(body,null,Vec3.ZERO,true,.08,3).isEmpty());
        assertTrue(RangedThreatReachability.possibleBodies(body,new Vec3(9,0,0),Vec3.ZERO,true,.08,3).isEmpty());
        assertTrue(RangedThreatReachability.possibleBodies(body,Vec3.ZERO,Vec3.ZERO,false,Double.NaN,3).isEmpty());
    }
    private RangedThreatTrajectory meleeAt(AABB volume,int tick){return new RangedThreatTrajectory(UUID.randomUUID(),List.of(RangedThreatTrajectory.Segment.volume(tick,volume)));}
    @Test void distantNativeMeleeCanBeExcludedButEveryEscapeDestinationRemainsProtected(){
        var possible=RangedThreatReachability.possibleBodies(body,Vec3.ZERO,Vec3.ZERO,true,.08,3);
        assertFalse(RangedThreatReachability.couldReachMelee(possible,meleeAt(new AABB(8,0,-1,10,2,1),4)));
        var candidateOnly=meleeAt(new AABB(2.8,0,-1,4.8,2,1),4);
        assertFalse(candidateOnly.threatensStationary(body));
        assertTrue(RangedThreatReachability.couldReachMelee(possible,candidateOnly));
        assertTrue(RangedThreatReachability.couldReachMelee(possible,meleeAt(new AABB(-1,0,-1,1,2,1),1)));
    }
    @Test void actualOwnerDriftAndAirborneIntervalsCanRetainDistantMelee(){
        var fixed=RangedThreatReachability.possibleBodies(body,Vec3.ZERO,Vec3.ZERO,true,.08,3);
        var drifting=RangedThreatReachability.possibleBodies(body,Vec3.ZERO,new Vec3(2,0,0),true,.08,3);
        var distant=meleeAt(new AABB(8,0,-1,10,2,1),4);
        assertFalse(RangedThreatReachability.couldReachMelee(fixed,distant));
        assertTrue(RangedThreatReachability.couldReachMelee(drifting,distant));
        var jump=RangedThreatReachability.possibleBodies(body,new Vec3(0,.36,0),Vec3.ZERO,false,.08,3);
        var elevated=meleeAt(new AABB(-1,2.1,-1,1,3,1),2);
        assertFalse(RangedThreatReachability.couldReachMelee(fixed,elevated));
        assertTrue(RangedThreatReachability.couldReachMelee(jump,elevated));
    }
    @Test void unsupportedMeleeForecastsOrIncompleteOwnerEnvelopesNeverSkipWorldChecks(){
        var possible=RangedThreatReachability.possibleBodies(body,Vec3.ZERO,Vec3.ZERO,true,.08,3);
        var distant=new AABB(8,0,-1,10,2,1);
        assertTrue(RangedThreatReachability.couldReachMelee(List.of(),meleeAt(distant,4)));
        assertTrue(RangedThreatReachability.couldReachMelee(List.of(body),meleeAt(distant,4)));
        assertTrue(RangedThreatReachability.couldReachMelee(possible,meleeAt(distant,5)));
        assertTrue(RangedThreatReachability.couldReachMelee(possible,crossing(12,4)));
        assertTrue(RangedThreatReachability.couldReachMelee(possible,null));
    }
}
