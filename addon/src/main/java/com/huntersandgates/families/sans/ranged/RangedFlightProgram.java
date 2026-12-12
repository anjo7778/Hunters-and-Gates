package com.huntersandgates.families.sans.ranged;

import java.util.Optional;
import net.minecraft.world.phys.Vec3;

/** Finite personal levitation intent arithmetic. No movement, gravity flag,
 * entitlement, payment, loaded-space result or native input is created here. */
final class RangedFlightProgram {
    record Motion(Vec3 before,Vec3 desired,Vec3 next,int work){
        Motion {
            if(!finite(before)||!finite(desired)||!finite(next)||work<1||work>40)
                throw new IllegalArgumentException("Bounded actual personal motion required");
        }
    }
    private RangedFlightProgram(){}
    private static boolean finite(Vec3 v){return v!=null&&Double.isFinite(v.lengthSqr());}
    static double speed(RangedDevelopmentLimits development){
        if(development==null)throw new IllegalArgumentException("Actual earned development required");
        return switch(development){case BEGINNER->.08;case INTERMEDIATE->.12;case ADVANCED->.18;
            case MASTER->.24;case MONARCH->.32;case PARTIAL_AUTHORITY->.4;case COMPLETE_AUTHORITY->.48;
            case TRANSCENDENT,DIVINE->.64;};
    }
    static Optional<Motion> propose(Vec3 actualVelocity,double actualGravity,float yaw,float strafe,float forward,
            boolean ascend,boolean descend,boolean sprint,RangedDevelopmentLimits development){
        return propose(actualVelocity,actualGravity,yaw,strafe,forward,ascend,descend,sprint,development,0);
    }
    static Optional<Motion> propose(Vec3 actualVelocity,double actualGravity,float yaw,float strafe,float forward,
            boolean ascend,boolean descend,boolean sprint,RangedDevelopmentLimits development,double originalNeutralHeightError){
        if(!finite(actualVelocity)||actualVelocity.lengthSqr()>4||!Double.isFinite(actualGravity)||actualGravity<=0||actualGravity>1||!Float.isFinite(yaw)||!Float.isFinite(strafe)
                ||!Float.isFinite(forward)||Math.abs(strafe)>1||Math.abs(forward)>1||development==null
                ||!Double.isFinite(originalNeutralHeightError)||Math.abs(originalNeutralHeightError)>2)return Optional.empty();
        double speed=speed(development)*(sprint?1.5:1);
        var horizontal=new Vec3(strafe,0,forward);
        if(horizontal.lengthSqr()>1)horizontal=horizontal.normalize();
        horizontal=horizontal.yRot((float)Math.toRadians(-yaw)).scale(speed);
        double vertical=ascend==descend?0:(ascend?1:-1)*speed*.75;
        // Actual finite positional error from THIS paid source's current
        // uninterrupted neutral interval, never a packet destination. Native
        // client gravity steps can arrive between server support updates.
        // Arresting velocity alone leaves each small height loss permanent.
        // Recover gradually through the SAME speed/force/work/terrain gates.
        if(strafe==0&&forward==0&&!ascend&&!descend&&Math.abs(originalNeutralHeightError)>.005){
            // LivingEntity zeroes components below .003 before travel.
            // A smaller nonzero request never closes the error and also
            // prevents the exact-zero paid support packet. Leave two wire
            // units for truncation, still below the .005 stop tolerance.
            double correction=Math.max(26.0/8000,Math.abs(originalNeutralHeightError)*.25);
            vertical=Math.copySign(Math.min(correction,speed*.75),originalNeutralHeightError);
        }
        var desired=horizontal.add(0,vertical,0);
        // Bounded force toward requested native-input motion. A large
        // external knockback is refused above, never erased or clamped away.
        double acceleration=.1+Math.min(5,development.ordinal())*.02;
        var change=desired.subtract(actualVelocity);double length=change.length();
        // This is the velocity supplied BEFORE original native travel.
        // LivingEntity first moves, then subtracts its original gravity and
        // applies vertical drag. Adding gravity here would create upward
        // movement every tick. Counter actual current fall only within the
        // bounded force; do not disable gravity or erase stronger knockback.
        var next=actualVelocity.add(length>acceleration?change.scale(acceleration/length):change);
        // Supporting positive original gravity is real service work even
        // when the initial grounded/hovering velocity happens to be zero.
        double observedLoad=Math.max(actualGravity,Math.max(actualVelocity.length(),Math.max(next.length(),desired.length())));
        int work=Math.max(1,(int)Math.ceil(20*observedLoad));
        return work<=40?Optional.of(new Motion(actualVelocity,desired,next,work)):Optional.empty();
    }
}
