package com.huntersandgates.test;

import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.test.FerryBoardingPolicy.*;

class FerryBoardingPolicyTest {
    // Original PR229 artifact15967941203: raw boat frame and real quay edge.
    private static final Frame ORIGINAL = nativeFrame(new Point(2950,63,-1671.5),-Math.PI/2,0,0);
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
            Frame frame=nativeFrame(new Point(20,63,-30),-angle,0,0);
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
        Frame rendered=nativeFrame(ORIGINAL.origin().add(new Point(-1,0,0)),-Math.PI/2,0,0);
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

    @Test void supersededFutureMissingPassWrongVehicleOrClosedWindowNeverKeepsForwardPressed() {
        Target target=target(DOOR,ORIGINAL,QUAY,.3,WAITING);
        for (Decision decision : List.of(
                decision(false,10,10,102,100,true,true,true,WAITING,target),
                decision(false,10,10,99,100,true,true,true,WAITING,target),
                decision(false,10,10,0,0,true,true,true,WAITING,target),
                decision(false,10,11,100,100,true,true,true,WAITING,target),
                decision(false,10,10,100,100,false,true,true,WAITING,target),
                decision(false,10,10,100,100,true,true,true,WAITING,null))) {
            assertFalse(decision.forward());assertTrue(decision.crouch());assertEquals(Reason.WAIT_OPEN_DOOR,decision.reason());
        }
    }

    @Test void actualNativeRiderImmediatelyReleasesShiftDespiteIncompleteObservation() {
        assertEquals(new Decision(false,false,Reason.ACTUAL_RIDER),
                decide(true,10,11,300,100,false,false,true,false,WAITING,null,QUAY,.3));
    }

    @Test void anAirborneOrAlreadyUnsupportedObserverCannotKeepChasingADoor() {
        Target target=target(DOOR,ORIGINAL,QUAY,.3,WAITING);
        assertEquals(Reason.WAIT_SUPPORTED_FOOTING,decision(false,10,10,100,100,true,true,false,WAITING,target).reason());
        var fallen=new Point(2950.1887172432675,60.896820670033236,-1672.6187497478863);
        assertEquals(new Decision(false,true,Reason.WAIT_SUPPORTED_FOOTING),decision(false,10,10,100,100,true,true,true,fallen,target));
    }

    @Test void completedNativePassKeepsGuidanceAcrossSparseClientTicks() {
        Target target=target(DOOR,ORIGINAL,QUAY,.3,WAITING);
        var inventory=new RenderPassInventory<Long,Boolean>(8);
        long observedPass=inventory.begin();inventory.record(observedPass,10L,true);inventory.finish(observedPass);
        // PR231 observed native renders several client ticks apart. Client
        // ticks consume the same completed pass; only a native render replaces it.
        for(long clientTick:new long[]{1626,1627,1628,1629,1630}) {
            var pass=inventory.snapshot();
            assertEquals(observedPass,pass.epoch());
            assertEquals(new Decision(true,true,Reason.APPROACH_NATIVE_DOOR),
                    decide(false,10,10,pass.epoch(),observedPass,pass.complete(),pass.readings().getFirst(),
                            true,true,WAITING,target,QUAY,.3),"client tick="+clientTick);
        }
    }

    @Test void latestPassReplacesOmittedCarsAndEmptyPassCannotResurrectAnOldDoor() {
        var inventory=new RenderPassInventory<Long,Long>(8);
        long first=inventory.begin();inventory.record(first,10L,10L);inventory.record(first,11L,11L);inventory.finish(first);
        var original=inventory.snapshot();assertEquals(List.of(10L,11L),original.readings());
        long second=inventory.begin();
        assertFalse(inventory.snapshot().complete());assertTrue(inventory.snapshot().readings().isEmpty());
        inventory.record(second,11L,11L);inventory.finish(second);
        assertEquals(List.of(11L),inventory.snapshot().readings(),"The omitted car cannot survive another native pass");
        long empty=inventory.begin();inventory.finish(empty);
        assertTrue(inventory.snapshot().complete());assertTrue(inventory.snapshot().readings().isEmpty());
        Target target=target(DOOR,ORIGINAL,QUAY,.3,WAITING);
        assertEquals(Reason.WAIT_OPEN_DOOR,decide(false,10,10,empty,first,true,true,true,true,
                WAITING,target,QUAY,.3).reason());
        assertEquals(List.of(10L,11L),original.readings(),"A retained immutable snapshot cannot alter the latest pass");
    }

    @Test void closedNativeReplacementStopsForwardWithoutChangingDoorContainment() {
        var inventory=new RenderPassInventory<Long,Boolean>(8);
        long open=inventory.begin();inventory.record(open,10L,true);inventory.finish(open);
        long closed=inventory.begin();inventory.record(closed,10L,false);inventory.finish(closed);
        var pass=inventory.snapshot();Target target=target(DOOR,ORIGINAL,QUAY,.3,WAITING);
        assertTrue(DOOR.containsNative(ORIGINAL.local(target.feet())));
        assertEquals(new Decision(false,true,Reason.WAIT_OPEN_DOOR),
                decide(false,10,10,pass.epoch(),closed,pass.complete(),pass.readings().getFirst(),
                        true,true,WAITING,target,QUAY,.3));
    }

    @Test void unfinishedMismatchedAndOverlappingPassesExposeNoPartialInventory() {
        var inventory=new RenderPassInventory<Long,Long>(8);
        assertThrows(IllegalStateException.class,()->inventory.record(0,10L,10L));
        long partial=inventory.begin();inventory.record(partial,10L,10L);
        assertFalse(inventory.snapshot().complete());assertTrue(inventory.snapshot().readings().isEmpty());
        Target target=target(DOOR,ORIGINAL,QUAY,.3,WAITING);
        assertEquals(Reason.WAIT_OPEN_DOOR,decide(false,10,10,partial,partial,false,true,true,true,
                WAITING,target,QUAY,.3).reason());
        assertThrows(IllegalStateException.class,inventory::begin);
        assertTrue(inventory.snapshot().readings().isEmpty());
        long next=inventory.begin();
        assertThrows(IllegalStateException.class,()->inventory.record(partial,10L,10L));
        assertThrows(IllegalStateException.class,()->inventory.finish(next));
        long complete=inventory.begin();inventory.record(complete,11L,11L);inventory.finish(complete);
        assertThrows(IllegalStateException.class,()->inventory.finish(complete));
        assertFalse(inventory.snapshot().complete());assertTrue(inventory.snapshot().readings().isEmpty());
    }

    @Test void boundedPassSnapshotsAreImmutableAndOverflowCannotPublishAUsableSubset() {
        var inventory=new RenderPassInventory<Long,String>(2);
        long first=inventory.begin();inventory.record(first,10L,"first");inventory.record(first,11L,"second");inventory.finish(first);
        var retained=inventory.snapshot();
        assertThrows(UnsupportedOperationException.class,()->retained.readings().add("injected"));
        long overflow=inventory.begin();inventory.record(overflow,20L,"third");inventory.record(overflow,21L,"fourth");
        assertThrows(IllegalStateException.class,()->inventory.record(overflow,22L,"fifth"));
        assertFalse(inventory.snapshot().complete());assertTrue(inventory.snapshot().readings().isEmpty());
        assertEquals(List.of("first","second"),retained.readings());
    }

    @Test void signedNativeYawRetainsItsNonUnitBasisAndIndependentBackwardMap() {
        Point origin=new Point(2950,63,-1671.5);
        Frame frame=nativeFrame(origin,-.7,0,0);
        // Actual mapped Vec3/Mth lookup behavior, not ideal Math.sin/cos axes.
        assertTrue(Math.abs(frame.xAxis().dot(frame.xAxis())-1)>1e-5);
        Point local=new Point(-1.3,1,-.125),world=origin.add(new Point(4,1,-2));
        assertPoint(nativeForward(local,origin,-.7,0,0),frame.world(local),1e-9);
        Point expected=nativeBackward(world,origin,-.7,0,0);
        assertPoint(expected,frame.local(world),1e-9);
        Point delta=world.subtract(origin);
        Point formerTranspose=new Point(delta.dot(frame.xAxis()),delta.dot(frame.yAxis()),delta.dot(frame.zAxis()));
        assertTrue(expected.distanceSquared(formerTranspose)>1e-8);
        assertTrue(frame.checkLocal(world,expected).matches());
    }

    @Test void separateNativeDirectionsMatchSignedMixedRotationsAwayFromSamplePoints() {
        List<Point> probes=List.of(new Point(-1.3,1,-.125),new Point(-4.2,1.75,.75),
                new Point(30,5,-12),new Point(.01,-.4,2.4));
        for(Point origin:List.of(new Point(2950,63,-1671.5),
                new Point(Math.nextDown(32768d),127.25,-32768.125))) {
            for(double[] angles:new double[][]{{-.7,0,0},{.7,0,0},{-.7,.35,-.17},{.7,-.35,.17}}) {
                Frame frame=nativeFrame(origin,angles[0],angles[1],angles[2]);
                for(Point probe:probes) {
                    assertPoint(nativeForward(probe,origin,angles[0],angles[1],angles[2]),frame.world(probe),1e-8);
                    Point world=origin.add(probe);
                    Point expected=nativeBackward(world,origin,angles[0],angles[1],angles[2]);
                    assertPoint(expected,frame.local(world),1e-8);
                    assertTrue(frame.checkLocal(world,expected).matches());
                }
            }
        }
    }

    @Test void nativeDoorSelectionStillRequiresSupportAndActualBackwardContainment() {
        Point origin=new Point(0,63,0),waiting=new Point(-4,64,0);
        Frame frame=nativeFrame(origin,-.7,0,0);
        List<Box> supports=List.of(new Box(-10,63,-10,10,64,10));
        Target target=target(DOOR,frame,supports,.3,waiting);
        assertNotNull(target);
        assertTrue(DOOR.containsNative(nativeBackward(target.feet(),origin,-.7,0,0)));
        assertTrue(supportDepth(target.feet(),supports,.3)>=MIN_SUPPORT_DEPTH);
        assertEquals(Reason.INSIDE_NATIVE_DOOR,decide(false,10,10,100,100,true,true,true,true,
                target.feet(),target,supports,.3).reason());
        Point outside=nativeForward(new Point(-1.8,1,0),origin,-.7,0,0);
        assertFalse(DOOR.containsNative(nativeBackward(outside,origin,-.7,0,0)));
        assertEquals(Reason.APPROACH_NATIVE_DOOR,decide(false,10,10,100,100,true,true,true,true,
                outside,target,supports,.3).reason());
        assertNull(target(DOOR,frame,List.of(),.3,waiting));
    }

    @Test void originalTupleCheckRejectsTheFormerTransposeAndInconsistentCoordinates() {
        Point origin=new Point(2950,63,-1671.5),world=origin.add(new Point(4,1,-2));
        Frame actual=nativeFrame(origin,-.7,0,0);
        Point original=nativeBackward(world,origin,-.7,0,0);
        Frame former=new Frame(actual.forwards(),Affine.sample(origin,p->{
            Point delta=p.subtract(origin);
            return new Point(delta.dot(actual.xAxis()),delta.dot(actual.yAxis()),delta.dot(actual.zAxis()));
        }));
        assertFalse(former.checkLocal(world,original).matches());
        assertTrue(actual.checkLocal(world,original).matches());
        assertFalse(actual.checkLocal(world,original.add(new Point(.001,0,0))).matches());
        // Numeric comparison never expands the actual native doorway.
        assertFalse(DOOR.containsNative(new Point(Math.nextDown(DOOR.minX()),1,0)));
    }

    @Test void nonfiniteAndDegenerateNativeSamplesFailClosed() {
        Point origin=new Point(0,0,0);
        assertThrows(IllegalArgumentException.class,()->Frame.capture(origin,
                p->new Point(p.x(),0,p.z()),p->p));
        assertThrows(IllegalArgumentException.class,()->Frame.capture(origin,
                p->p,p->origin));
        assertThrows(IllegalArgumentException.class,()->Frame.capture(origin,
                p->new Point(Double.NaN,p.y(),p.z()),p->p));
        assertThrows(IllegalArgumentException.class,()->Frame.capture(origin,
                p->p,p->new Point(p.x(),Double.POSITIVE_INFINITY,p.z())));
    }

    @Test void originalAlternatingBerthsKeepOnePierPointAcrossClosedAndMissingPasses() {
        // PR232 original windows: west boat A, east boat B, then A and B again.
        Frame west=nativeFrame(new Point(2939.3053608309897,63,-1671.5),Math.PI/2,0,0);
        Box westDoor=new Box(1.125,1,-1,1.5,1,.75);
        Target first=target(westDoor,west,QUAY,.3,WAITING);
        Target far=target(DOOR,ORIGINAL,QUAY,.3,WAITING);
        Staging stage=retainStaging(null,2678528336466909941L,0,924,924,true,true,first,true);
        assertNotNull(stage);
        assertEquals(2939.1803608309897,stage.feet().x(),1e-9);
        assertSame(stage,retainStaging(stage,7772489551318326391L,0,2182,2182,true,true,far,true));
        assertSame(stage,retainStaging(stage,0,0,2183,0,false,false,null,false));
        assertFalse(sameBerth(stage,far));
        for(boolean completed:new boolean[]{false,true}) {
            assertEquals(new Decision(true,true,Reason.APPROACH_PIER),
                    decide(false,stage.sourceVehicle(),0,2183,0,completed,false,true,true,
                            WAITING,null,List.of(),.3,stage,true));
        }
        Frame laterWest=nativeFrame(new Point(2939.3869982895444,63,-1671.5),Math.PI/2,0,0);
        assertTrue(sameBerth(stage,target(westDoor,laterWest,QUAY,.3,WAITING)),
                "The original later west stop still includes the fixed point despite its small native pose shift");
    }

    @Test void stagingCaptureRequiresTheActualCompleteOpenSupportedObservation() {
        Target target=target(DOOR,ORIGINAL,QUAY,.3,WAITING);
        assertNull(retainStaging(null,10,0,100,99,true,true,target,true));
        assertNull(retainStaging(null,10,0,100,100,false,true,target,true));
        assertNull(retainStaging(null,10,0,100,100,true,false,target,true));
        assertNull(retainStaging(null,10,0,100,100,true,true,target,false));
        assertNull(retainStaging(null,10,0,100,100,true,true,null,true));
        Staging stage=retainStaging(null,10,0,100,100,true,true,target,true);
        assertNotNull(stage);assertEquals(target.feet(),stage.feet());assertEquals(100,stage.sourcePass());
        // A new leg starts without a stage. It cannot acquire one from the old
        // coordinates alone after the original open observation disappears.
        assertNull(retainStaging(null,0,0,101,0,true,false,null,true));
    }

    @Test void arrivalAtPierIsNotBoardingAuthorityAndAnotherBoatCanUseTheSameBerth() {
        Target target=target(DOOR,ORIGINAL,QUAY,.3,WAITING);
        Staging stage=retainStaging(null,10,0,100,100,true,true,target,true);
        for(Decision unavailable:List.of(
                decide(false,10,10,101,100,true,true,true,true,stage.feet(),target,QUAY,.3,stage,true),
                decide(false,10,10,101,101,true,false,true,true,stage.feet(),target,QUAY,.3,stage,true),
                decide(false,10,10,101,101,false,true,true,true,stage.feet(),target,QUAY,.3,stage,true)))
            assertEquals(new Decision(false,true,Reason.WAIT_AT_PIER),unavailable);
        // Source vehicle 10 is provenance, not a reservation. Current vehicle
        // 11 still needs its own fresh completed pass and the exact native box.
        assertEquals(new Decision(false,true,Reason.INSIDE_NATIVE_DOOR),
                decide(false,11,11,200,200,true,true,true,true,stage.feet(),target,QUAY,.3,stage,true));
        assertEquals(new Decision(false,true,Reason.WAIT_AT_PIER),
                decide(false,11,12,200,200,true,true,true,true,stage.feet(),target,QUAY,.3,stage,true));
    }

    @Test void retainedPierApproachStillRequiresCurrentPostureAndSafeLoadedGeometry() {
        Target target=target(DOOR,ORIGINAL,QUAY,.3,WAITING);
        Staging stage=retainStaging(null,10,0,100,100,true,true,target,true);
        assertEquals(Reason.WAIT_CROUCH,decide(false,10,0,101,0,false,false,false,true,
                WAITING,null,List.of(),.3,stage,true).reason());
        assertEquals(Reason.WAIT_SUPPORTED_FOOTING,decide(false,10,0,101,0,false,false,true,false,
                WAITING,null,List.of(),.3,stage,true).reason());
        assertEquals(new Decision(false,true,Reason.WAIT_SAFE_APPROACH),
                decide(false,10,0,101,0,false,false,true,true,WAITING,null,List.of(),.3,stage,false));
        Point near=stage.feet().add(new Point(-.08,0,0));
        assertEquals(new Decision(false,true,Reason.WAIT_AT_PIER),
                decide(false,10,0,101,0,false,false,true,true,near,null,List.of(),.3,stage,true));
        assertEquals(new Decision(false,false,Reason.ACTUAL_RIDER),
                decide(true,10,11,101,0,false,false,false,false,WAITING,null,List.of(),.3,stage,false));
    }

    @Test void freshThinDoorResumesInputWhenPierBrakeStoppedJustLandwardOfNativeBounds() {
        Target target=target(DOOR,ORIGINAL,QUAY,.3,WAITING);
        Staging stage=retainStaging(null,10,0,100,100,true,true,target,true);
        Point justLandward=stage.feet().add(new Point(0,0,-.075));
        assertTrue(justLandward.distanceSquared(stage.feet())<STAGING_ARRIVAL_DISTANCE*STAGING_ARRIVAL_DISTANCE);
        assertFalse(DOOR.containsNative(ORIGINAL.local(justLandward)));
        assertEquals(SegmentSafety.SAFE,segmentSafety(justLandward,stage.feet(),QUAY,List.of(),.3,1.8));
        assertEquals(new Decision(false,true,Reason.WAIT_AT_PIER),
                decide(false,10,10,101,101,true,false,true,true,justLandward,target,QUAY,.3,stage,true));
        assertEquals(new Decision(true,true,Reason.APPROACH_PIER),
                decide(false,10,10,102,102,true,true,true,true,justLandward,target,QUAY,.3,stage,true));
        assertEquals(new Decision(false,true,Reason.INSIDE_NATIVE_DOOR),
                decide(false,10,10,102,102,true,true,true,true,stage.feet(),target,QUAY,.3,stage,true));
    }

    @Test void continuousPlatformCoverageRejectsAnInteriorGapDespiteSafeEndpoints() {
        Point from=new Point(.5,64,0),to=new Point(2,64,0);
        var gap=List.of(new Box(0,63,-1,1,64,1),new Box(1.21,63,-1,3,64,1));
        assertTrue(supportDepth(from,gap,.3)>=MIN_SUPPORT_DEPTH);
        assertTrue(supportDepth(to,gap,.3)>=MIN_SUPPORT_DEPTH);
        assertEquals(SegmentSafety.SUPPORT_GAP,segmentSafety(from,to,gap,List.of(),.3,1.8),
                "Endpoint support cannot authorize crossing the interior gap in minimum support coverage");
        var adjacent=List.of(new Box(0,63,-1,1,64,1),new Box(1,63,-1,3,64,1));
        assertEquals(SegmentSafety.SAFE,segmentSafety(from,to,adjacent,List.of(),.3,1.8));
        assertEquals(SegmentSafety.SAFE,segmentSafety(to,from,adjacent,List.of(),.3,1.8));
    }

    @Test void sweptStandingClearanceRejectsThinAndOverheadObstructionsBetweenEndpoints() {
        Point from=new Point(.5,64,0),to=new Point(2,64,0);
        var support=List.of(new Box(0,63,-1,3,64,1));
        assertEquals(SegmentSafety.OBSTRUCTED,segmentSafety(from,to,support,
                List.of(new Box(1.24,64,-.1,1.25,65.8,.1)),.3,1.8));
        assertEquals(SegmentSafety.OBSTRUCTED,segmentSafety(from,to,support,
                List.of(new Box(1.24,65.5,-.1,1.25,66,.1)),.3,1.8),"Crouch does not replace standing clearance");
        assertEquals(SegmentSafety.SAFE,segmentSafety(from,to,support,
                List.of(new Box(1.24,64,1,1.25,65.8,2)),.3,1.8),"An obstacle away from the swept body is not a collision");
    }

    @Test void originalLandwardStagingSegmentKeepsHeightSupportAndBoundedGeometry() {
        Target target=target(DOOR,ORIGINAL,QUAY,.3,WAITING);
        assertEquals(SegmentSafety.SAFE,segmentSafety(WAITING,target.feet(),QUAY,List.of(),.3,1.8));
        assertEquals(SegmentSafety.SAFE,segmentSafety(target.feet(),target.feet(),QUAY,List.of(),.3,1.8));
        assertEquals(SegmentSafety.SUPPORT_GAP,segmentSafety(WAITING,target.feet(),List.of(),List.of(),.3,1.8));
        assertEquals(SegmentSafety.INVALID_GEOMETRY,segmentSafety(WAITING,target.feet().add(new Point(0,-1,0)),QUAY,List.of(),.3,1.8));
        assertEquals(SegmentSafety.INVALID_GEOMETRY,segmentSafety(WAITING,WAITING.add(new Point(65,0,0)),QUAY,List.of(),.3,1.8));
        assertEquals(SegmentSafety.INVALID_GEOMETRY,segmentSafety(WAITING,target.feet(),
                java.util.Collections.nCopies(129,QUAY.getFirst()),List.of(),.3,1.8));
    }

    // Pinned MTR PositionAndRotation invokes the actual mapped Vec3 rotations
    // in these orders, narrowing every angle to float. This CPU oracle uses
    // Minecraft's real Mth lookup without constructing a client-lighting pose,
    // launching a renderer or claiming a native MTR boarding operation.
    private static Frame nativeFrame(Point origin,double yaw,double pitch,double roll) {
        return Frame.capture(origin,p->nativeForward(p,origin,yaw,pitch,roll),
                p->nativeBackward(p,origin,yaw,pitch,roll));
    }
    private static Point nativeForward(Point p,Point origin,double yaw,double pitch,double roll) {
        return point(vec(p).zRot((float)roll).xRot((float)pitch).yRot((float)yaw).add(vec(origin)));
    }
    private static Point nativeBackward(Point p,Point origin,double yaw,double pitch,double roll) {
        return point(vec(p).add(-origin.x(),-origin.y(),-origin.z())
                .yRot((float)-yaw).xRot((float)-pitch).zRot((float)-roll));
    }
    private static Vec3 vec(Point p) { return new Vec3(p.x(),p.y(),p.z()); }
    private static Point point(Vec3 p) { return new Point(p.x,p.y,p.z); }
    private static void assertPoint(Point expected,Point actual,double tolerance) {
        assertEquals(expected.x(),actual.x(),tolerance);
        assertEquals(expected.y(),actual.y(),tolerance);
        assertEquals(expected.z(),actual.z(),tolerance);
    }

    private static Decision decision(boolean rider,long expected,long observed,long currentPass,long capturedPass,
            boolean open,boolean crouch,boolean grounded,Point feet,Target target) {
        return decide(rider,expected,observed,currentPass,capturedPass,true,open,crouch,grounded,feet,target,QUAY,.3);
    }
}
