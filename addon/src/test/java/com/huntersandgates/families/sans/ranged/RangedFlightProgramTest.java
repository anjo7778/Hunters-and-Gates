package com.huntersandgates.families.sans.ranged;
import static org.junit.jupiter.api.Assertions.*;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

final class RangedFlightProgramTest {
    @Test void idleHoverHasPositiveWorkAndDoesNotCreateVerticalMotion(){
        var m=RangedFlightProgram.propose(Vec3.ZERO,.08,0,0,0,false,false,false,RangedDevelopmentLimits.ADVANCED).orElseThrow();
        assertEquals(Vec3.ZERO,m.desired());assertEquals(Vec3.ZERO,m.next());assertEquals(2,m.work());
    }
    @Test void nativeAxesYawAndOpposingVerticalInputsRemainDistinct(){
        var a=RangedFlightProgram.propose(Vec3.ZERO,.08,90,0,1,true,false,false,RangedDevelopmentLimits.ADVANCED).orElseThrow();
        assertTrue(a.desired().x<0&&Math.abs(a.desired().z)<1e-6&&a.desired().y>0);
        var both=RangedFlightProgram.propose(Vec3.ZERO,.08,0,0,0,true,true,false,RangedDevelopmentLimits.ADVANCED).orElseThrow();
        assertEquals(0,both.desired().y);
        var down=RangedFlightProgram.propose(Vec3.ZERO,.08,0,0,0,false,true,false,RangedDevelopmentLimits.ADVANCED).orElseThrow();
        assertTrue(down.desired().y<0);
    }
    @Test void diagonalAndSprintAreBoundedAndHigherEarnedDevelopmentIsGradual(){
        var straight=RangedFlightProgram.propose(Vec3.ZERO,.08,0,0,1,false,false,true,RangedDevelopmentLimits.ADVANCED).orElseThrow();
        var diagonal=RangedFlightProgram.propose(Vec3.ZERO,.08,0,1,1,false,false,true,RangedDevelopmentLimits.ADVANCED).orElseThrow();
        assertEquals(straight.desired().length(),diagonal.desired().length(),1e-8);
        assertEquals(1.5*RangedFlightProgram.speed(RangedDevelopmentLimits.ADVANCED),straight.desired().length(),1e-8);
        assertTrue(RangedFlightProgram.speed(RangedDevelopmentLimits.BEGINNER)<RangedFlightProgram.speed(RangedDevelopmentLimits.MONARCH));
        assertTrue(diagonal.work()>=Math.ceil(20*diagonal.desired().length()));
    }
    @Test void realIncomingMotionHasBoundedCounterforceAndCannotBecomeFreeWork(){
        var incoming=new Vec3(.5,-.08,0);
        var m=RangedFlightProgram.propose(incoming,.08,0,0,0,false,false,false,RangedDevelopmentLimits.ADVANCED).orElseThrow();
        assertEquals(incoming,m.before());assertTrue(m.next().x>0);
        assertTrue(m.next().subtract(incoming).length()<=.140000001);
        assertTrue(m.work()>=Math.ceil(20*incoming.length()));
        assertTrue(RangedFlightProgram.propose(new Vec3(2.01,0,0),.08,0,0,0,false,false,false,RangedDevelopmentLimits.ADVANCED).isEmpty());
    }
    @Test void repeatedOriginalMoveThenGravityOrderDoesNotCreateVerticalDrift(){
        // Pure arithmetic control of the pinned ordinary-air order only.
        // No native/client/frame synchronization or physical hover evidence.
        for(double gravity:new double[]{.04,.08,.12}){
            var velocity=Vec3.ZERO;double height=0;
            for(int tick=0;tick<100;tick++){
                var m=RangedFlightProgram.propose(velocity,gravity,0,0,0,false,false,false,RangedDevelopmentLimits.MASTER).orElseThrow();
                height+=m.next().y; // original native move precedes gravity
                velocity=new Vec3(m.next().x,(m.next().y-gravity)*(double).98f,m.next().z);
                assertEquals(0,height,1e-9);assertTrue(m.work()>=Math.ceil(20*gravity));
            }
        }
    }
    @Test void strongerActualGravityDoesNotGrantUnboundedCounterforce(){
        var incoming=new Vec3(0,-.98,0);
        var m=RangedFlightProgram.propose(incoming,1,0,0,0,false,false,false,RangedDevelopmentLimits.MASTER).orElseThrow();
        assertTrue(m.next().y<0);assertTrue(m.next().subtract(incoming).length()<=.160000001);assertTrue(m.work()>=20);
    }
    @Test void actualSmallNeutralHeightLossRecoversThroughPaidBoundedMotion(){
        // Exact cumulative height loss from retained386c197 physical failure.
        // Pure force arithmetic only; actual physical CI remains mandatory.
        double error=.31203200756836225;var velocity=new Vec3(0,-.0784000015258789,0);
        for(int tick=0;tick<40;tick++){
            var m=RangedFlightProgram.propose(velocity,.08,0,0,0,false,false,false,RangedDevelopmentLimits.MASTER,error).orElseThrow();
            assertTrue(Math.abs(m.desired().y)<=.18+1e-9);
            assertTrue(m.next().subtract(velocity).length()<=.160000001);
            assertTrue(m.work()>=Math.ceil(20*Math.max(.08,Math.max(velocity.length(),m.next().length()))));
            error-=m.next().y;velocity=new Vec3(0,(m.next().y-.08)*(double).98f,0);
        }
        assertTrue(Math.abs(error)<=.005);
    }
    @Test void smallCorrectionsSurviveWireQuantizationAndNativeTravelThreshold(){
        for(double initial:new double[]{.00500001,.006,.0088,.0092,.0119,.012,.08,.31203200756836225})for(int sign:new int[]{-1,1}){
            double error=sign*initial;var velocity=new Vec3(0,-.0784000015258789,0);
            for(int tick=0;tick<40;tick++){
                var motion=RangedFlightProgram.propose(velocity,.08,0,0,0,false,false,false,RangedDevelopmentLimits.MASTER,error).orElseThrow();
                double wire=(int)(motion.next().y*8000)/8000.0;
                assertTrue(motion.next().subtract(velocity).length()<=.160000001);
                if(Math.abs(error)<=.005){
                    assertEquals(Vec3.ZERO,motion.desired());assertEquals(Vec3.ZERO,motion.next());break;
                }
                assertTrue(Math.abs(wire)>=.003&&Math.abs(wire)<Math.abs(error)&&wire*error>0);
                error-=wire;velocity=new Vec3(0,(wire-.08)*(double).98f,0);
            }
            assertTrue(Math.abs(error)<=.005);
        }
    }
    @Test void neutralHeightCorrectionCannotOverrideDirectionOrAmplifyKnockbackForce(){
        var moving=RangedFlightProgram.propose(Vec3.ZERO,.08,0,0,1,true,false,false,RangedDevelopmentLimits.MASTER,1).orElseThrow();
        var original=RangedFlightProgram.propose(Vec3.ZERO,.08,0,0,1,true,false,false,RangedDevelopmentLimits.MASTER).orElseThrow();
        assertEquals(original,moving);
        var incoming=new Vec3(.7,-.8,.5);
        var m=RangedFlightProgram.propose(incoming,.08,0,0,0,false,false,false,RangedDevelopmentLimits.MASTER,2).orElseThrow();
        assertTrue(m.next().subtract(incoming).length()<=.160000001);assertTrue(m.next().y<0);assertTrue(m.next().x>0&&m.next().z>0);
        assertTrue(RangedFlightProgram.propose(Vec3.ZERO,.08,0,0,0,false,false,false,RangedDevelopmentLimits.MASTER,2.01).isEmpty());
        assertTrue(RangedFlightProgram.propose(Vec3.ZERO,.08,0,0,0,false,false,false,RangedDevelopmentLimits.MASTER,Double.NaN).isEmpty());
    }
    @Test void malformedOrUnboundedNativeInputsCannotProduceMotion(){
        assertTrue(RangedFlightProgram.propose(Vec3.ZERO,.08,Float.NaN,0,0,false,false,false,RangedDevelopmentLimits.ADVANCED).isEmpty());
        assertTrue(RangedFlightProgram.propose(Vec3.ZERO,.08,0,2,0,false,false,false,RangedDevelopmentLimits.ADVANCED).isEmpty());
        assertTrue(RangedFlightProgram.propose(new Vec3(Double.NaN,0,0),.08,0,0,0,false,false,false,RangedDevelopmentLimits.ADVANCED).isEmpty());
        assertTrue(RangedFlightProgram.propose(Vec3.ZERO,.08,0,0,0,false,false,false,null).isEmpty());
        assertTrue(RangedFlightProgram.propose(Vec3.ZERO,0,0,0,0,false,false,false,RangedDevelopmentLimits.ADVANCED).isEmpty());
        assertTrue(RangedFlightProgram.propose(Vec3.ZERO,Double.NaN,0,0,0,false,false,false,RangedDevelopmentLimits.ADVANCED).isEmpty());
    }
}
