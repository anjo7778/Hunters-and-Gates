package com.huntersandgates.test;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.test.FerryBoardingPolicy.*;

class FerryBoardingPolicyTest {
    // Original PR229 artifact15967941203: raw boat frame and real quay edge.
    private static final Frame ORIGINAL = new Frame(new Point(2950,63,-1671.5),
            new Point(0,0,1),new Point(0,1,0),new Point(-1,0,0));
    private static final Box DOOR = new Box(-1.5,1,-1,-1.125,1,.75);
    private static final List<Box> QUAY = List.of(new Box(2936,63,-1675,2953,64,-1673));
    private static final Point WAITING = new Point(2944.5,64,-1674.5);

    @Test void originalThinDoorUsesSupportedLandwardEdgeRatherThanUnsupportedOvershoot() {
        Target target = target(DOOR, ORIGINAL, QUAY, .3, WAITING);
        assertNotNull(target);
        assertEquals(2950.125,target.feet().x(),1e-9);
        assertEquals(-1672.95,target.feet().z(),1e-9);
        assertEquals(.25,target.supportDepth(),1e-9);
        assertTrue(DOOR.containsNative(ORIGINAL.local(target.feet())));
        assertEquals(.1125,supportDepth(new Point(2950.125,64,-1672.8125),QUAY,.3),1e-9);
        assertEquals(0,supportDepth(new Point(2950.1887172432675,64,-1672.6187497478863),QUAY,.3),1e-9);
    }

    @Test void allQuayDirectionsAndOppositeNativeDoorSidesRetainRealFootSupport() {
        Box localQuay = new Box(-4,0,-4,-1.5,1,4);
        for (int turn=0;turn<4;turn++) for (int side : new int[]{-1,1}) {
            double angle=turn*Math.PI/2;
            Frame frame=new Frame(new Point(20,63,-30),new Point(Math.cos(angle),0,Math.sin(angle)),
                    new Point(0,1,0),new Point(-Math.sin(angle),0,Math.cos(angle)));
            Box door=side<0?DOOR:new Box(1.125,1,-1,1.5,1,.75);
            Box shore=side<0?localQuay:new Box(1.5,0,-4,4,1,4);
            Point a=frame.world(new Point(shore.minX(),shore.minY(),shore.minZ()));
            Point b=frame.world(new Point(shore.maxX(),shore.maxY(),shore.maxZ()));
            List<Box> supports=List.of(new Box(Math.min(a.x(),b.x()),Math.min(a.y(),b.y()),Math.min(a.z(),b.z()),
                    Math.max(a.x(),b.x()),Math.max(a.y(),b.y()),Math.max(a.z(),b.z())));
            Target target=target(door,frame,supports,.3,frame.world(new Point(side*3,1,0)));
            assertNotNull(target,"turn="+turn+", side="+side);
            assertTrue(door.containsNative(frame.local(target.feet())));
            assertEquals(.25,target.supportDepth(),1e-9);
        }
    }

    @Test void openNativeDoorWithoutLoadedFootSupportIsNotAnApproachTarget() {
        assertNull(target(DOOR,ORIGINAL,List.of(),.3,WAITING));
        assertNull(target(DOOR,ORIGINAL,List.of(new Box(2936,49,-1675,2953,50,-1673)),.3,WAITING));
        assertNull(target(DOOR,ORIGINAL,List.of(new Box(2936,63,-1675,2953,64,-1673.2)),.3,WAITING));
    }

    @Test void originalNativeVerticalAllowanceAndHorizontalEdgesAreInclusive() {
        assertTrue(DOOR.containsNative(new Point(-1.5,.25,-1)));
        assertTrue(DOOR.containsNative(new Point(-1.125,1.75,.75)));
        assertFalse(DOOR.containsNative(new Point(-1.3,Math.nextDown(.25),0)));
        assertFalse(DOOR.containsNative(new Point(-1.3,Math.nextUp(1.75),0)));
        assertFalse(DOOR.containsNative(new Point(Math.nextDown(-1.5),1,0)));
        assertFalse(DOOR.containsNative(new Point(-1.3,1,Math.nextUp(.75))));
    }

    @Test void renderedShiftSelectsItsOwnSupportedDoorRatherThanTheOldRawCenter() {
        Frame rendered=new Frame(ORIGINAL.origin().add(new Point(-1,0,0)),ORIGINAL.xAxis(),ORIGINAL.yAxis(),ORIGINAL.zAxis());
        Target target=target(DOOR,rendered,QUAY,.3,WAITING);
        assertNotNull(target);
        assertEquals(2949.125,target.feet().x(),1e-9);
        assertTrue(DOOR.containsNative(rendered.local(target.feet())));
        assertFalse(DOOR.containsNative(rendered.local(new Point(2950.125,64,-1672.8125))));
    }

    @Test void actualCrouchMustPrecedeForwardAndArrivalReleasesForward() {
        Target target=target(DOOR,ORIGINAL,QUAY,.3,WAITING);
        assertEquals(new Decision(false,true,Reason.WAIT_CROUCH),decision(false,10,10,100,100,true,false,true,WAITING,target));
        assertEquals(new Decision(true,true,Reason.APPROACH_NATIVE_DOOR),decision(false,10,10,100,100,true,true,true,WAITING,target));
        Point originalNearTarget=new Point(2950.0936659603008,64,-1672.8989478073145);
        assertEquals(new Decision(false,true,Reason.INSIDE_NATIVE_DOOR),decision(false,10,10,100,100,true,true,true,originalNearTarget,target));
    }

    @Test void staleFutureWrongVehicleOrClosedWindowNeverKeepsForwardPressed() {
        Target target=target(DOOR,ORIGINAL,QUAY,.3,WAITING);
        for (Decision decision : List.of(
                decision(false,10,10,102,100,true,true,true,WAITING,target),
                decision(false,10,10,99,100,true,true,true,WAITING,target),
                decision(false,10,11,100,100,true,true,true,WAITING,target),
                decision(false,10,10,100,100,false,true,true,WAITING,target),
                decision(false,10,10,100,100,true,true,true,WAITING,null))) {
            assertFalse(decision.forward());assertTrue(decision.crouch());assertEquals(Reason.WAIT_OPEN_DOOR,decision.reason());
        }
    }

    @Test void actualNativeRiderImmediatelyReleasesShiftDespiteExpiredObservation() {
        assertEquals(new Decision(false,false,Reason.ACTUAL_RIDER),
                decision(true,10,11,300,100,false,true,false,WAITING,null));
    }

    @Test void anAirborneOrAlreadyUnsupportedObserverCannotKeepChasingADoor() {
        Target target=target(DOOR,ORIGINAL,QUAY,.3,WAITING);
        assertEquals(Reason.WAIT_SUPPORTED_FOOTING,decision(false,10,10,100,100,true,true,false,WAITING,target).reason());
        var fallen=new Point(2950.1887172432675,60.896820670033236,-1672.6187497478863);
        assertEquals(new Decision(false,true,Reason.WAIT_SUPPORTED_FOOTING),decision(false,10,10,100,100,true,true,true,fallen,target));
    }

    private static Decision decision(boolean rider,long expected,long observed,long now,long captured,
            boolean open,boolean crouch,boolean grounded,Point feet,Target target) {
        return decide(rider,expected,observed,now,captured,open,crouch,grounded,feet,target,QUAY,.3);
    }
}
