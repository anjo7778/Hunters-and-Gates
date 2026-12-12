package com.huntersandgates.families.sans.ranged;
import static org.junit.jupiter.api.Assertions.*;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

final class RangedEyePerceptionTest {
    private static final Vec3 LOOK=new Vec3(0,0,1);
    @Test void paidAwakenedRearAngleKeepsTheSameFiniteRangeAndSilentCounterplay(){
        var rear=new Vec3(0,0,-10);
        assertFalse(RangedEyePerception.awakenedWarning(rear,LOOK,40,14,false,false));
        assertTrue(RangedEyePerception.awakenedWarning(rear,LOOK,40,14,false,true));
        assertFalse(RangedEyePerception.awakenedWarning(rear,LOOK,40,14,true,true));
        assertFalse(RangedEyePerception.awakenedWarning(new Vec3(0,0,-14.01),LOOK,40,14,false,true));
        assertFalse(RangedEyePerception.awakenedWarning(rear,Vec3.ZERO,40,14,false,true));
        assertFalse(RangedEyePerception.awakenedWarning(rear,LOOK,Double.NaN,14,false,true));
        assertFalse(RangedEyePerception.awakenedWarning(rear,LOOK,40,49,false,true));
    }
    @Test void anInactiveAwakenedChannelPreservesEveryPassiveWarningResult(){
        for(var toward:new Vec3[]{new Vec3(0,0,-3),new Vec3(0,0,-10),new Vec3(0,0,10),new Vec3(0,8,0),new Vec3(0,0,15)})
            for(boolean silent:new boolean[]{false,true})
                assertEquals(RangedEyePerception.projectileWarning(toward,LOOK,40,14,silent),RangedEyePerception.awakenedWarning(toward,LOOK,40,14,silent,false));
    }
    @Test void closeRearPreparationHasLimitedBaselineWarningWithoutChangingVisualReach(){
        assertTrue(RangedEyePerception.meleeWarning(new Vec3(0,0,-2.9),LOOK,0,8,false));
        assertFalse(RangedEyePerception.meleeWarning(new Vec3(0,0,-3.1),LOOK,0,8,false));
        assertTrue(RangedEyePerception.meleeWarning(new Vec3(0,0,7),LOOK,0,8,true));
        assertFalse(RangedEyePerception.meleeWarning(new Vec3(0,0,8.1),LOOK,0,8,false));
    }
    @Test void actualPerceptionGrowsTheCloseChannelButCannotBecomeDistantRearOmniscience(){
        assertTrue(RangedEyePerception.closeRange(40)>RangedEyePerception.closeRange(0));
        assertTrue(RangedEyePerception.meleeWarning(new Vec3(0,0,-3.5),LOOK,40,15,false));
        assertFalse(RangedEyePerception.meleeWarning(new Vec3(0,0,-4.01),LOOK,1_000_000,48,false));
        assertFalse(RangedEyePerception.meleeWarning(new Vec3(0,0,-2),LOOK,40,1.5,false));
    }
    @Test void silenceAndFullThreeDimensionalDistanceRetainCounterplay(){
        assertFalse(RangedEyePerception.meleeWarning(new Vec3(0,0,-2),LOOK,40,15,true));
        assertFalse(RangedEyePerception.meleeWarning(new Vec3(0,4,-2),LOOK,40,15,false));
        assertTrue(RangedEyePerception.meleeWarning(new Vec3(0,0,2),LOOK,40,15,true));
    }
    @Test void malformedNativeGeometryOrStatsCannotProduceAWarning(){
        assertFalse(RangedEyePerception.meleeWarning(new Vec3(Double.NaN,0,0),LOOK,40,15,false));
        assertFalse(RangedEyePerception.meleeWarning(new Vec3(0,0,-2),Vec3.ZERO,40,15,false));
        assertFalse(RangedEyePerception.meleeWarning(new Vec3(0,0,-2),LOOK,Double.POSITIVE_INFINITY,15,false));
        assertFalse(RangedEyePerception.meleeWarning(new Vec3(0,0,-2),LOOK,-1,15,false));
        assertFalse(RangedEyePerception.meleeWarning(new Vec3(0,0,-2),LOOK,40,49,false));
    }
    @Test void closeProjectileWarningKeepsFinitePerceptionSilenceAndVisualCounterplay(){
        assertTrue(RangedEyePerception.projectileWarning(new Vec3(0,0,-1.95),LOOK,40,14,false));
        assertFalse(RangedEyePerception.projectileWarning(new Vec3(0,0,-1.95),LOOK,40,14,true));
        assertFalse(RangedEyePerception.projectileWarning(new Vec3(0,0,-4.01),LOOK,1_000_000,48,false));
        assertTrue(RangedEyePerception.projectileWarning(new Vec3(0,0,13),LOOK,40,14,true));
        assertFalse(RangedEyePerception.projectileWarning(new Vec3(0,0,15),LOOK,40,14,false));
        assertFalse(RangedEyePerception.projectileWarning(new Vec3(0,4,-2),LOOK,40,14,false));
    }
    @Test void closeProjectileWarningCannotInventGeometryOrPerception(){
        assertFalse(RangedEyePerception.projectileWarning(new Vec3(Double.NaN,0,0),LOOK,40,14,false));
        assertFalse(RangedEyePerception.projectileWarning(new Vec3(0,0,-2),Vec3.ZERO,40,14,false));
        assertFalse(RangedEyePerception.projectileWarning(new Vec3(0,0,-2),LOOK,Double.POSITIVE_INFINITY,14,false));
        assertFalse(RangedEyePerception.projectileWarning(new Vec3(0,0,-2),LOOK,-1,14,false));
    }
}
