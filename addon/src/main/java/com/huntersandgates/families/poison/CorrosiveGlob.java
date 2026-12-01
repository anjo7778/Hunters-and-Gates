package com.huntersandgates.families.poison;

import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.power.PowerCombat;
import net.minecraft.network.syncher.*;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

/** Swept ballistic acid. Corrosion does no permanent armor/terrain mutation or poison-status farming. */
public final class CorrosiveGlob extends LeasedFamilyController {
    private static final EntityDataAccessor<Boolean> IMPACT = SynchedEntityData.defineId(CorrosiveGlob.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> AGE = SynchedEntityData.defineId(CorrosiveGlob.class, EntityDataSerializers.INT);
    private Vec3 velocity = Vec3.ZERO;
    private double distance;
    private int impactAge=-1,hits;
    public CorrosiveGlob(EntityType<? extends CorrosiveGlob> type, Level level) { super(type, level); }
    protected void defineFamilyData(SynchedEntityData.Builder builder) { builder.define(IMPACT,false); builder.define(AGE,0); }
    protected boolean initialize(FamilyExecution execution) {
        Vec3 aim = PowerTargets.aim(execution.actor()).normalize();
        setPos(execution.actor().getEyePosition().add(aim.scale(.5)));
        velocity = aim.scale(.75).add(0,.1,0);
        return execution.loaded(getBoundingBox());
    }
    protected void serverTick(FamilyExecution execution, int age) {
        entityData.set(AGE,age);
        if(impacted()) { if(age-impactAge>=12)discard(); return; }
        Vec3 start=position(), desired=start.add(velocity);
        Vec3 end=PowerCombat.blockedEnd(execution.level(),execution.actor(),start,desired);
        double length=start.distanceTo(end);
        for(double d=.1; d<=length+.001; d+=.1) {
            Vec3 point=start.lerp(end,Math.min(1,d/Math.max(.001,length)));
            if(!execution.loaded(new AABB(point.subtract(.12,.12,.12),point.add(.12,.12,.12)))) {
                detonate(execution,age); return;
            }
        }
        LivingEntity first=null; double nearest=Double.POSITIVE_INFINITY;
        for(var target:execution.hostiles(execution.step().number("range",18),16)) {
            var body=target.getBoundingBox().inflate(.18);
            var contact=body.contains(start)?java.util.Optional.of(start):body.clip(start,end);
            if(contact.isPresent() && contact.get().distanceToSqr(start)<nearest) {
                nearest=contact.get().distanceToSqr(start); first=target;
            }
        }
        if(first!=null) {
            setPos(start.add(end.subtract(start).normalize().scale(Math.sqrt(nearest))));
            detonate(execution,age); return;
        }
        setPos(end); distance+=length; velocity=velocity.add(0,-.025,0);
        if(end.distanceToSqr(desired)>.0001 || distance>=execution.step().number("range",18) || age>=35)
            detonate(execution,age);
    }
    private void detonate(FamilyExecution execution,int age) {
        if(impacted())return;
        entityData.set(IMPACT,true); impactAge=age;
        for(var target:execution.hostiles(execution.step().number("range",18),16)) {
            if(hits>=3)break;
            if(target.getBoundingBox().inflate(1.25).contains(position())
                    && PowerCombat.blockedEnd(execution.level(),execution.actor(),position(),target.getEyePosition())
                        .distanceToSqr(target.getEyePosition())<.01
                    && execution.hit(target,execution.step().number("damage",0)))hits++;
        }
        execution.level().playSound(null,blockPosition(),SoundEvents.SLIME_SQUISH_SMALL,SoundSource.PLAYERS,.65f,.7f);
    }
    public boolean impacted(){return entityData.get(IMPACT);}
    public int visualAge(){return entityData.get(AGE);}
    public int hits(){return hits;}
}
