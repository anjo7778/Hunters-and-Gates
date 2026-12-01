package com.huntersandgates.families.poison;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.*;
import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.power.PowerCombat;
import net.minecraft.network.syncher.*;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

/** One physical adhesive delivery and one source-owned, washable floor bond.
 * Protected bodies/terrain stop delivery. No damage, raw target movement,
 * attribute mutation, block replacement or permanent poison is introduced. */
public final class AdhesiveGlob extends LeasedFamilyController {
    private static final EntityDataAccessor<Integer> PHASE=SynchedEntityData.defineId(AdhesiveGlob.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TARGET=SynchedEntityData.defineId(AdhesiveGlob.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> AGE=SynchedEntityData.defineId(AdhesiveGlob.class,EntityDataSerializers.INT);
    private Vec3 velocity=Vec3.ZERO,anchor=Vec3.ZERO;
    private LivingEntity target;
    private int contactAge;
    private double distance;
    private boolean heldOnce,holding;
    public AdhesiveGlob(EntityType<? extends AdhesiveGlob> type,Level level){super(type,level);}
    protected void defineFamilyData(SynchedEntityData.Builder builder){builder.define(PHASE,0);builder.define(TARGET,-1);builder.define(AGE,0);}
    public static boolean stable(LivingEntity body){
        return body!=null&&body.isAlive()&&!body.isPassenger()&&!body.noPhysics
                &&!body.isInWaterOrBubble()&&!body.isInLava()&&Math.abs(body.getDeltaMovement().y)<=.15
                &&body.level() instanceof net.minecraft.server.level.ServerLevel level
                &&PowerCombat.isLoadedAndUnobstructed(level,body,body.getBoundingBox())
                &&!PowerCombat.isLoadedAndUnobstructed(level,body,body.getBoundingBox().move(0,-.08,0));
    }
    public static boolean bindable(LivingEntity actor,LivingEntity body){
        if(!stable(body)||body.level()!=actor.level()||!NativeHunterAccess.isValidTarget(actor,body)
                ||body.getBbWidth()>1.5||body.getBbHeight()>3)return false;
        var resistance=body.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        return (resistance==null||resistance.getValue()<.7)&&!PowerOperations.externalMotionBlocked(body)
                &&!PowerOperations.controlled(body,"mark")&&!PowerOperations.controlled(body,"confuse")
                &&!PowerOperations.controlled(body,"interrupt");
    }
    protected boolean initialize(FamilyExecution execution){
        Vec3 aim=PowerTargets.aim(execution.actor()).normalize();
        setPos(execution.actor().getEyePosition().add(aim.scale(.5)));
        velocity=aim.scale(.75).add(0,.1,0);
        return execution.loaded(getBoundingBox());
    }
    protected void serverTick(FamilyExecution execution,int age){
        entityData.set(AGE,age);
        if(phase()==2){if(age-contactAge>=8)discard();return;}
        if(phase()==1){
            if(!holding||target==null||!stable(target)||target.getBbWidth()>1.5||target.getBbHeight()>3
                    ||target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE)>=.7
                    ||target.position().distanceToSqr(anchor)>1
                    ||!NativeHunterAccess.isValidTarget(execution.actor(),target)
                    ||!PowerCombat.hasLoadedLineOfSight(execution.actor(),target)
                    ||execution.actor().distanceToSqr(target)>Math.pow(execution.step().number("range",18),2)
                    ||!PowerOperations.controlledBy(execution.actor(),target,"root",execution.lease())
                    ||age-contactAge>=execution.step().integer("hold_ticks",40)){discard();return;}
            setPos(target.position().add(0,.12,0));return;
        }
        Vec3 start=position(),desired=start.add(velocity);
        Vec3 end=PowerCombat.blockedEnd(execution.level(),execution.actor(),start,desired);
        double length=start.distanceTo(end);
        for(double d=0;d<=length+.1;d+=.1){
            Vec3 point=start.lerp(end,Math.min(1,d/Math.max(.001,length)));
            if(!execution.loaded(new AABB(point.subtract(.12,.12,.12),point.add(.12,.12,.12)))){contact(execution,null,age);return;}
        }
        var bodies=execution.level().getEntitiesOfClass(LivingEntity.class,
                new AABB(start,end).inflate(.2),body->body!=execution.actor()&&body.isAlive()&&!body.isSpectator());
        // Extremely dense contact fails closed instead of skipping a protecting body.
        if(bodies.size()>16){contact(execution,null,age);return;}
        LivingEntity first=null;Vec3 point=null;double nearest=Double.POSITIVE_INFINITY;
        for(var body:bodies){
            var box=body.getBoundingBox().inflate(.16);
            var hit=box.contains(start)?java.util.Optional.of(start):box.clip(start,end);
            if(hit.isPresent()&&hit.get().distanceToSqr(start)<nearest){first=body;point=hit.get();nearest=point.distanceToSqr(start);}
        }
        if(first!=null){setPos(point);contact(execution,first,age);return;}
        setPos(end);distance+=length;velocity=velocity.add(0,-.025,0);
        if(end.distanceToSqr(desired)>.0001||distance>=execution.step().number("range",18)||age>=35)contact(execution,null,age);
    }
    private void contact(FamilyExecution execution,LivingEntity body,int age){
        if(phase()!=0)return;
        contactAge=age;
        if(body!=null&&bindable(execution.actor(),body)
                &&execution.control(body,"root",execution.step().integer("hold_ticks",40))){
            target=body;anchor=body.position();holding=true;heldOnce=true;
            entityData.set(PHASE,1);entityData.set(TARGET,body.getId());setPos(anchor.add(0,.12,0));
        }else entityData.set(PHASE,2);
        execution.level().playSound(null,blockPosition(),SoundEvents.SLIME_SQUISH_SMALL,SoundSource.PLAYERS,.65f,.65f);
    }
    protected void cleanup(FamilyExecution execution){holding=false;PowerOperations.releaseControls(execution.actor(),execution.lease());}
    public int phase(){return entityData.get(PHASE);}
    public int visualAge(){return entityData.get(AGE);}
    public boolean heldOnce(){return heldOnce;}
    public boolean holding(){return holding;}
    public Entity targetEntity(){return level().getEntity(entityData.get(TARGET));}
}
