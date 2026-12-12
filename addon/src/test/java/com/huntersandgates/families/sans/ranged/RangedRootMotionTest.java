package com.huntersandgates.families.sans.ranged;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
final class RangedRootMotionTest {
    @Test void turningLungeUsesTravelRatherThanOnlyTheFinalOffset(){
        assertEquals(List.of(1d,2d,3d,4d),RangedRootMotion.reach(List.of(Vec3.ZERO,new Vec3(1,0,0),new Vec3(1,0,1),new Vec3(0,0,1),Vec3.ZERO)));
    }
    @Test void wholeExistingEightTickContactWindowCanBeRepresented(){
        var coordinates=new ArrayList<Vec3>();for(int i=0;i<=8;i++)coordinates.add(new Vec3(i*.1,0,0));
        var travel=RangedRootMotion.reach(coordinates);assertEquals(8,travel.size());assertEquals(.8,travel.getLast(),1e-9);
    }
    @Test void AbsoluteAuthoredOriginDoesNotAddTravel(){
        var a=new Vec3(4,2,3);assertEquals(List.of(0d,0d,0d,0d),RangedRootMotion.reach(Collections.nCopies(5,a)));
    }
    @Test void verticalRootComponentsRemainConservativelyIncluded(){
        assertEquals(List.of(1d,2d,3d,4d),RangedRootMotion.reach(List.of(Vec3.ZERO,new Vec3(0,1,0),new Vec3(0,2,0),new Vec3(0,3,0),new Vec3(0,4,0))));
    }
    @Test void unknownOrOversizedCurvesCannotProduceAForecast(){
        assertThrows(IllegalArgumentException.class,()->RangedRootMotion.reach(List.of(Vec3.ZERO)));
        assertThrows(IllegalArgumentException.class,()->RangedRootMotion.reach(List.of(Vec3.ZERO,new Vec3(9,0,0),Vec3.ZERO,Vec3.ZERO,Vec3.ZERO)));
        assertThrows(IllegalArgumentException.class,()->RangedRootMotion.reach(List.of(Vec3.ZERO,new Vec3(Double.NaN,0,0),Vec3.ZERO,Vec3.ZERO,Vec3.ZERO)));
    }
    @Test void conservativeCurvedTravelBlocksAnOtherwiseFalselySafeDestination(){
        var corners=List.of(new Vec3(.2,0,.2),new Vec3(-.2,0,.2),new Vec3(.2,1,.2),new Vec3(-.2,1,.2),new Vec3(.2,0,-.2),new Vec3(-.2,0,-.2),new Vec3(.2,1,-.2),new Vec3(-.2,1,-.2));
        var destination=new net.minecraft.world.phys.AABB(1.4,0,0,2,1.8,.6);
        assertFalse(RangedThreatTrajectory.Segment.rotatingVolume(4,corners,new Vec3(0,.5,0),Vec3.ZERO,0).intersects(destination));
        assertTrue(RangedThreatTrajectory.Segment.rotatingVolume(4,corners,new Vec3(0,.5,0),Vec3.ZERO,1.2).intersects(destination));
    }
}
