package com.huntersandgates.families.dragon;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.power.PowerCombat;
import java.util.*;
import net.minecraft.network.syncher.*;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.solocraft.entity.HunterEntity;

/** One source-owned mouth channel, not a chain of damaging entities. */
public final class BreathSweepController extends LeasedFamilyController {
    private static final EntityDataAccessor<Integer> AGE = SynchedEntityData.defineId(BreathSweepController.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> HITS = SynchedEntityData.defineId(BreathSweepController.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> X = SynchedEntityData.defineId(BreathSweepController.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> Y = SynchedEntityData.defineId(BreathSweepController.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> Z = SynchedEntityData.defineId(BreathSweepController.class, EntityDataSerializers.FLOAT);
    private final Map<UUID,Integer> victims = new HashMap<>();
    private int attempts;
    private UUID plannedTarget;
    private record AimPlan(Vec3 mouth,Vec3 delta,UUID target) {}
    public BreathSweepController(EntityType<? extends BreathSweepController> type, Level level) { super(type, level); }
    protected void defineFamilyData(SynchedEntityData.Builder builder) { builder.define(AGE,0); builder.define(HITS,0); builder.define(X,0f); builder.define(Y,0f); builder.define(Z,0f); }
    public int phaseAge() { return entityData.get(AGE); }
    public int confirmedHits() { return entityData.get(HITS); }
    public Vec3 beam() { return new Vec3(entityData.get(X),entityData.get(Y),entityData.get(Z)); }
    /** Pure geometry/intent: safe to repeat at both real native payment boundaries. */
    private AimPlan plan(FamilyExecution execution, int age) {
        if(!execution.planningValid())return null;
        var actor = execution.actor(); Vec3 eye=actor.getEyePosition();
        Vec3 direction = actor.getLookAngle();UUID targetId=null;
        if (actor instanceof HunterEntity hunter) {
            var target = hunter.getTarget();
            if (target == null || !NativeHunterAccess.isValidTarget(hunter,target)) return null;
            direction = target.getEyePosition().subtract(eye).normalize();
            targetId=target.getUUID();
        }
        if(direction.lengthSqr()<.9)return null;
        Vec3 mouth=eye.add(direction.scale(.35));
        double progress = Math.clamp((age - 12) / 52.0, 0, 1);
        direction = direction.yRot((float)Math.toRadians(-35 + 70 * progress)).normalize();
        if (direction.lengthSqr() < .9) return null;
        // Intersect the ray with the declared actor-relative range sphere.
        // Eye height and a steep look must not extend the endpoint past 12.
        Vec3 offset=mouth.subtract(actor.position());double along=offset.dot(direction);
        double remaining=144-offset.lengthSqr();if(remaining<=0)return null;
        double length=Math.min(11.65,-along+Math.sqrt(along*along+remaining));
        Vec3 end = PowerCombat.blockedEnd(execution.level(), actor, mouth, mouth.add(direction.scale(length)));
        Vec3 delta = end.subtract(mouth);
        return delta.lengthSqr()>=.04&&end.distanceToSqr(actor.position())<=144.0001?new AimPlan(mouth,delta,targetId):null;
    }
    private void apply(AimPlan plan) {
        setPos(plan.mouth());Vec3 delta=plan.delta();
        entityData.set(X,(float)delta.x); entityData.set(Y,(float)delta.y); entityData.set(Z,(float)delta.z);
    }
    protected boolean initialize(FamilyExecution execution) {
        var plan=plan(execution,0);if(plan==null)return false;
        plannedTarget=plan.target();apply(plan);return true;
    }
    protected boolean validateFundedPlan(FamilyExecution execution) {
        var current=plan(execution,0);
        return current!=null&&Objects.equals(plannedTarget,current.target())
                &&current.mouth().distanceToSqr(position())<.000001&&current.delta().distanceToSqr(beam())<.000001;
    }
    protected void serverTick(FamilyExecution execution, int age) {
        entityData.set(AGE,age);
        var current=plan(execution,age);if(current==null){discard();return;}apply(current);
        if(!leaseValid()||isRemoved())return;
        if(age==1)execution.level().playSound(null,execution.actor().blockPosition(),SoundEvents.ENDER_DRAGON_GROWL,SoundSource.PLAYERS,.45f,1.2f);
        if(!leaseValid()||isRemoved())return;
        if (age < 12 || age % 8 != 0 || attempts >= 8) return;
        Vec3 from = position(), end = from.add(beam());
        for (var target : execution.hostiles(12,8)) {
            if (!leaseValid() || isRemoved()) return;
            if (execution.actor() instanceof HunterEntity hunter && hunter.getTarget() != target) continue;
            if (victims.getOrDefault(target.getUUID(),0) >= 2 || victims.size() >= 4 && !victims.containsKey(target.getUUID())) continue;
            var body = target.getBoundingBox().inflate(.2);
            if (!body.contains(from) && body.clip(from,end).isEmpty()) continue;
            // Guarded/immune contacts still consume this cast's finite attention.
            victims.merge(target.getUUID(),1,Integer::sum); attempts++;
            float before = target.getHealth()+target.getAbsorptionAmount();
            boolean accepted = execution.hit(target,4);
            // A real damage callback may retire this exact channel synchronously.
            if (!leaseValid() || isRemoved()) return;
            if (accepted && target.getHealth()+target.getAbsorptionAmount() < before) entityData.set(HITS,confirmedHits()+1);
            if (attempts >= 8) return;
        }
    }
    protected void cleanup(FamilyExecution execution) { victims.clear();plannedTarget=null; }
}
