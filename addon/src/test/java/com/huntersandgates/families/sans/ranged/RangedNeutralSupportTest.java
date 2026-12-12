package com.huntersandgates.families.sans.ranged;
import static org.junit.jupiter.api.Assertions.*;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Pure prediction expiry/motion controls, never funding or native hover proof. */
final class RangedNeutralSupportTest {
    private static final Vec3 FALL=new Vec3(0,-.08*.98,0);
    @Test void anUnannouncedWindowCannotApply(){assertFalse(new RangedNeutralSupport.Window().permit(10,.08,FALL,true,true));}
    @Test void genuineShortWindowAllowsOnlyTwoLaterClientTicks(){
        var w=new RangedNeutralSupport.Window();assertTrue(w.accept(100,10,2,.08));
        assertFalse(w.permit(10,.08,FALL,true,true));
        assertTrue(w.permit(11,.08,FALL,true,true));assertTrue(w.permit(12,.08,FALL,true,true));
        assertFalse(w.permit(13,.08,FALL,true,true));assertFalse(w.snapshot().active());
    }
    @Test void aDuplicateBodyTickCannotApplyTwiceOrReplayedPacketRenew(){
        var w=new RangedNeutralSupport.Window();assertTrue(w.accept(100,10,2,.08));assertTrue(w.permit(11,.08,Vec3.ZERO,true,true));
        assertFalse(w.permit(11,.08,FALL,true,true));assertFalse(w.accept(100,12,2,.08));assertFalse(w.accept(99,12,2,.08));
        assertFalse(w.permit(13,.08,FALL,true,true));
    }
    @Test void nativeGravityChangesAndStrongerMotionPassThrough(){
        var w=new RangedNeutralSupport.Window();assertTrue(w.accept(100,10,2,.08));
        assertFalse(w.permit(11,.1,FALL,true,true));assertFalse(w.snapshot().active());
        for(var velocity:new Vec3[]{new Vec3(0,-.155232,0),new Vec3(.01,-.0784,0),new Vec3(0,.1,0),new Vec3(Double.NaN,0,0)}){
            var fresh=new RangedNeutralSupport.Window();assertTrue(fresh.accept(100,10,2,.08));
            assertFalse(fresh.permit(11,.08,velocity,true,true));assertFalse(fresh.snapshot().active());
        }
    }
    @Test void nativeActionsOrDirectionImmediatelyExpireTheOldWindow(){
        var w=new RangedNeutralSupport.Window();assertTrue(w.accept(100,10,2,.08));assertFalse(w.permit(11,.08,FALL,false,true));
        assertFalse(w.permit(12,.08,FALL,true,true));assertTrue(w.accept(101,12,2,.08));assertFalse(w.permit(13,.08,FALL,true,false));
        assertFalse(w.permit(14,.08,FALL,true,true));
    }
    @Test void malformedOrLongCouponsCannotCreateService(){
        var w=new RangedNeutralSupport.Window();assertFalse(w.accept(1,10,3,.08));assertFalse(w.accept(1,10,0,.08));
        assertFalse(w.accept(1,-1,2,.08));assertFalse(w.accept(-1,10,2,.08));assertFalse(w.accept(1,10,2,Double.NaN));
        assertFalse(w.accept(1,10,2,0));assertFalse(w.accept(1,10,2,1.01));assertFalse(w.permit(11,.08,FALL,true,true));
    }
    @Test void correctionPreservesNativeRiseAndOnlySupportsItsExactDrag(){
        var w=new RangedNeutralSupport.Window();assertTrue(w.accept(100,10,2,.08,26));
        assertFalse(w.permit(11,.08,new Vec3(0,.00325,0),true,true));
        assertTrue(w.permit(12,.08,new Vec3(0,(.00325-.08)*.98,0),true,true));
        assertFalse(w.permit(13,.08,FALL,true,true));
    }
    @Test void unrelatedFallOrSecondCorrectionCannotReusePaidRise(){
        var w=new RangedNeutralSupport.Window();assertTrue(w.accept(100,10,2,.08,26));
        assertFalse(w.permit(11,.08,FALL,true,true));assertFalse(w.snapshot().active());
        var drag=new Vec3(0,(.00325-.08)*.98,0);
        assertTrue(w.accept(101,12,2,.08,26));assertTrue(w.permit(13,.08,drag,true,true));
        assertFalse(w.permit(14,.08,drag,true,true));
    }
    @Test void invalidRiseCannotExpandWindow(){
        var w=new RangedNeutralSupport.Window();
        for(int rise:new int[]{-1,1,23,321,Integer.MAX_VALUE})assertFalse(w.accept(100,10,2,.08,rise));
        assertFalse(w.accept(100,10,2,.01,80));assertFalse(w.snapshot().active());
    }
    @Test void oneRemainingPaidTickCannotBecomeTwo(){
        var w=new RangedNeutralSupport.Window();assertTrue(w.accept(100,10,1,.08));assertTrue(w.permit(11,.08,FALL,true,true));assertFalse(w.permit(12,.08,FALL,true,true));
    }
    @Test void clientCounterArithmeticCannotOverflowOrSpendBeforeReceipt(){
        var w=new RangedNeutralSupport.Window();assertTrue(w.accept(100,Integer.MAX_VALUE-1,2,.08));
        assertFalse(w.permit(Integer.MAX_VALUE-2,.08,FALL,true,true));assertTrue(w.permit(Integer.MAX_VALUE,.08,FALL,true,true));
        assertFalse(w.permit(Integer.MIN_VALUE,.08,FALL,true,true));
    }
}
