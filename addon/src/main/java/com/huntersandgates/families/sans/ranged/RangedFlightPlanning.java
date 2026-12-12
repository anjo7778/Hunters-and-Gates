package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.power.PowerCombat;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;

/** Personal native-input motion/resource preflight only. No source, debit,
 * position/velocity write, flight permission, gravity change or trial grant. */
final class RangedFlightPlanning {
    enum Denial { NONE,CONTEXT,ACTION_LOCK,MOTION,GEOMETRY,RESOURCE,WORK_BUDGET }
    record Result(Denial denial,Optional<Prepared> prepared){}
    static final class Prepared {
        private final ServerPlayer owner;
        private final RangedDevelopmentLimits development;
        private final RangedCombatRuntime runtime;private final Vec3 translation;
        private final RangedManaPlanner.WorkQuote resource;
        private final RangedFlightProgram.Motion motion;
        private final Vec3 position;
        private final float yaw;private final RangedFlightInput.Sample input;
        private final double gravity;
        private final boolean jumping,descending,sprinting;
        private Prepared(ServerPlayer owner,RangedCombatRuntime runtime,RangedDevelopmentLimits development,RangedFlightProgram.Motion motion,RangedManaPlanner.WorkQuote resource){
            this.owner=owner;this.runtime=runtime;translation=runtime.observedTranslation().orElseThrow();this.development=development;this.motion=motion;this.resource=resource;
            position=owner.position();yaw=owner.getYRot();input=RangedFlightPlanning.input(owner,runtime);gravity=owner.getGravity();
            jumping=input.jumping();descending=owner.isShiftKeyDown();sprinting=owner.isSprinting();
        }
        RangedManaPlanner.WorkQuote resource(){return resource;}
        RangedFlightProgram.Motion motion(){return motion;}
        RangedFlightInput.Sample input(){return input;}
        RangedDevelopmentLimits development(){return development;}
        boolean currentObservation(ServerPlayer p){
            return p==owner&&runtime.live()&&runtime.observedTranslation().filter(translation::equals).isPresent()&&ready(p)&&position.equals(p.position())&&motion.before().equals(p.getDeltaMovement())
                    &&Float.compare(yaw,p.getYRot())==0&&input.equals(RangedFlightPlanning.input(p,runtime))
                    &&Double.compare(gravity,p.getGravity())==0&&jumping==RangedFlightPlanning.input(p,runtime).jumping()
                    &&descending==p.isShiftKeyDown()&&sprinting==p.isSprinting()
                    &&clear(p,motion);
        }
    }
    private RangedFlightPlanning(){}
    private static Result deny(Denial reason){return new Result(reason,Optional.empty());}
    static boolean ready(ServerPlayer p){
        return RangedShortcutPlanning.motionReady(p)&&!p.isNoGravity()&&!p.mayFly()&&!p.getAbilities().flying&&!p.isFallFlying()
                &&!p.isInFluidType()&&!p.onClimbable()&&!p.shouldDiscardFriction()
                &&!p.hasEffect(MobEffects.LEVITATION)&&!p.hasEffect(MobEffects.SLOW_FALLING)
                &&Double.isFinite(p.getGravity())&&p.getGravity()>0&&p.getGravity()<=1;
    }
    static RangedFlightInput.Sample input(ServerPlayer owner,RangedCombatRuntime runtime){
        if(owner==null||runtime==null||!runtime.live())return RangedFlightInput.NEUTRAL;
        var source=runtime.personalFlight();return source==null?RangedFlightInput.NEUTRAL:source.currentMotionInput(owner);
    }
    static Optional<RangedFlightProgram.Motion> motion(ServerPlayer owner,RangedCombatRuntime runtime,RangedDevelopmentLimits development){
        if(!ready(owner)||runtime==null||!runtime.live())return Optional.empty();
        var translation=runtime.observedTranslation().orElse(null);
        if(translation==null||!Double.isFinite(translation.lengthSqr())||translation.lengthSqr()>4)return Optional.empty();
        var input=RangedFlightPlanning.input(owner,runtime);
        var source=runtime.personalFlight();double neutralError=source==null?0:source.neutralHeightError(owner);
        var proposed=RangedFlightProgram.propose(owner.getDeltaMovement(),owner.getGravity(),owner.getYRot(),input.strafe(),input.forward(),
                input.jumping(),input.descending()&&owner.isShiftKeyDown(),owner.isSprinting(),development,neutralError).orElse(null);
        if(proposed==null)return Optional.empty();
        // Native player position packets need not update its velocity field.
        // Include measured physical translation too, never just input intent.
        int work=Math.max(proposed.work(),Math.max(1,(int)Math.ceil(20*translation.length())));
        return work<=40?Optional.of(new RangedFlightProgram.Motion(proposed.before(),proposed.desired(),proposed.next(),work)):Optional.empty();
    }
    static boolean clear(ServerPlayer owner,RangedFlightProgram.Motion motion){
        if(!ready(owner)||motion==null||!motion.before().equals(owner.getDeltaMovement()))return false;
        var swept=owner.getBoundingBox().minmax(owner.getBoundingBox().move(motion.next()));
        return owner.serverLevel().getWorldBorder().isWithinBounds(swept)
                &&RangedLoadedSpace.inspect(owner,swept)==RangedLoadedSpace.Result.CLEAR;
    }
    static Result prepare(ServerPlayer owner,RangedPreferences choices,RangedCombatRuntime runtime,
            RangedDevelopmentLimits development,int emergency,com.huntersandgates.platform.extensions.LeasedFamilyController exclude){
        if(owner==null||choices==null||runtime==null||development==null||!runtime.live()
                ||!runtime.capacity().matches(owner.getUUID(),PowerCombat.castSession(owner)))return deny(Denial.CONTEXT);
        if(!ready(owner))return deny(Denial.ACTION_LOCK);
        var motion=motion(owner,runtime,development).orElse(null);if(motion==null)return deny(Denial.MOTION);
        if(!clear(owner,motion))return deny(Denial.GEOMETRY);
        var resource=RangedManaPlanner.motion(owner,choices,runtime.capacity(),
                new RangedCapacityLedger.Limits(development.blasterPoints,development.bonePoints),motion.work(),emergency,
                runtime.spending(),exclude==null?runtime.manaDemands():runtime.manaDemands(exclude));
        if(resource.quote().isEmpty())return deny(resource.denial()==RangedManaPlanner.Denial.WORK_BUDGET?Denial.WORK_BUDGET:Denial.RESOURCE);
        var result=new Prepared(owner,runtime,development,motion,resource.quote().orElseThrow());
        return result.currentObservation(owner)&&result.resource().current(owner,choices)
                ?new Result(Denial.NONE,Optional.of(result)):deny(Denial.GEOMETRY);
    }
}
