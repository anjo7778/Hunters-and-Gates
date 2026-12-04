package com.huntersandgates.test;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import com.huntersandgates.test.NativeBoardingInput.*;

class NativeBoardingInputTest {
    // Original pinned A320 floor_head and doorway_1/2, in model-block units.
    private static final Box FLOOR=new Box(-29/16d,3,-230/16d,29/16d,3,-206/16d);
    private static final Box LEFT=new Box(-40/16d,3,-229/16d,-29/16d,3,-213/16d);
    private static final Box RIGHT=new Box(29/16d,3,-229/16d,40/16d,3,-213/16d);
    private static Reading rider(long vehicle,int car,double x,long timer){return new Reading(vehicle,car,new Point(x,3,-13.75),timer);}

    @Test void bothOriginalDoorSidesPointIntoTheirOriginalCabinFloor(){
        for(var door:List.of(LEFT,RIGHT)){
            double x=(door.minX()+door.maxX())/2;
            var target=NativeBoardingInput.inward(new Point(x,3,-13.75),door,List.of(FLOOR)).orElseThrow();
            assertEquals(FLOOR,target.originalFloor());
            assertTrue(x<0?target.local().x()>x:target.local().x()<x);
            assertTrue(target.local().x()>FLOOR.minX()+.3&&target.local().x()<FLOOR.maxX()-.3);
            assertTrue(target.local().z()>FLOOR.minZ()+.3&&target.local().z()<FLOOR.maxZ()-.3);
        }
    }
    @Test void missingNarrowDisconnectedOrNonfiniteFloorCannotSupplyInputGeometry(){
        var point=new Point(-2.1,3,-13.75);
        assertTrue(NativeBoardingInput.inward(point,LEFT,List.of()).isEmpty());
        assertTrue(NativeBoardingInput.inward(point,LEFT,List.of(new Box(20,3,20,24,3,24))).isEmpty());
        assertTrue(NativeBoardingInput.inward(point,LEFT,List.of(new Box(-29/16d,3,-14,29/16d,3,-13.5))).isEmpty());
        assertTrue(NativeBoardingInput.inward(new Point(Double.NaN,3,-13.75),LEFT,List.of(FLOOR)).isEmpty());
        assertTrue(NativeBoardingInput.inward(point,LEFT,List.of(new Box(-29/16d,4,-230/16d,29/16d,4,-206/16d))).isEmpty());
    }
    @Test void oneNativeSchedulingWitnessStopsInputWithoutTreatingItAsServerAdmission(){
        var pulse=new Pulse(rider(81,0,-2.1,0),10);
        assertTrue(pulse.observe(rider(81,0,-2.1,0),11).forward());
        var armed=pulse.observe(rider(81,0,-1.95,1200),20);
        assertFalse(armed.forward());assertFalse(armed.failed());assertEquals("native_update_scheduled",armed.phase());
        // Native sendUpdate clears its timer. No polling delay may rearm input.
        var sent=pulse.observe(rider(81,0,-1.95,0),2_000_000_020L);
        assertFalse(sent.forward());assertFalse(sent.failed());assertEquals(armed.phase(),sent.phase());
    }
    @Test void alreadyScheduledNativeUpdateNeedsNoNewInput(){
        var entry=rider(81,0,-2.1,1200);var pulse=new Pulse(entry,10);
        assertFalse(pulse.observe(entry,11).forward());
        assertFalse(pulse.observe(rider(81,0,-2.1,0),12).forward());
    }
    @Test void bodyOrCarDiscontinuityFailsClosedBeforeAnyNewTarget(){
        var pulse=new Pulse(rider(81,0,-2.1,0),10);
        assertTrue(pulse.observe(rider(82,0,-2.1,0),11).failed());
        assertFalse(pulse.observe(rider(81,0,-2.1,0),12).forward());
        assertTrue(new Pulse(rider(81,0,-2.1,0),10).observe(rider(81,1,-2.1,0),11).failed());
    }
    @Test void inputBoundsReleaseWithoutInventingAnEarlierBoardingDeadline(){
        var entry=rider(81,0,-2.1,0);
        var pulse=new Pulse(entry,10);
        var elapsed=pulse.observe(entry,10+NativeBoardingInput.MAX_INPUT_NANOS);
        assertFalse(elapsed.failed());assertFalse(elapsed.forward());
        assertFalse(pulse.observe(entry,20+NativeBoardingInput.MAX_INPUT_NANOS).forward());
        var moved=new Pulse(entry,10).observe(rider(81,0,-2.1+NativeBoardingInput.MAX_LOCAL_DISPLACEMENT,1200),11);
        assertFalse(moved.failed());assertFalse(moved.forward());
        // A timer may arm and clear between reads. Releasing input keeps the
        // original authoritative wait, rather than declaring early failure.
        assertTrue(elapsed.phase().startsWith("input_released:"));
        assertTrue(new Pulse(entry,10).observe(entry,9).failed());
    }
    @Test void nativeWorldMotionCannotMasqueradeAsLocalInput(){
        var entry=rider(81,0,-2.1,0);var pulse=new Pulse(entry,10);
        // Only body-local native coordinates enter this controller. A world
        // head position or its travel distance cannot satisfy scheduling.
        var waiting=pulse.observe(entry,500_000_010L);
        assertTrue(waiting.forward());assertEquals(0,waiting.localDisplacement());
    }
}
