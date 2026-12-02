package com.huntersandgates.families.super_strength;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.*;
import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.power.PowerCombat;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

/** A finite contact hold. Lifting the caster, separating, resistance or injury breaks the grip. */
public final class GroundGrip extends LeasedFamilyController {
    private static final EntityDataAccessor<Integer> OWNER=SynchedEntityData.defineId(GroundGrip.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TARGET=SynchedEntityData.defineId(GroundGrip.class,EntityDataSerializers.INT);
    private LivingEntity target;
    private boolean held,heldOnce;
    private float vitals;
    private DamageSource lastDamage;
    private int hurtStamp;
    public GroundGrip(EntityType<? extends GroundGrip> type,Level level){super(type,level);}
    protected void defineFamilyData(SynchedEntityData.Builder builder){builder.define(OWNER,-1);builder.define(TARGET,-1);}
    public static boolean hasFooting(LivingEntity actor){
        if(actor==null||!actor.isAlive()||actor.isPassenger()||actor.noPhysics||!(actor.level() instanceof ServerLevel level)
                ||Math.abs(actor.getDeltaMovement().y)>.15||!level.hasChunkAt(actor.blockPosition().below()))return false;
        // An actual collision surface within eight centimetres supports the body.
        // This also handles partial block shapes without forging an onGround flag.
        return PowerCombat.isLoadedAndUnobstructed(level,actor,actor.getBoundingBox())
                &&!PowerCombat.isLoadedAndUnobstructed(level,actor,actor.getBoundingBox().move(0,-.08,0));
    }
    public static boolean canGrip(LivingEntity actor,LivingEntity target,double range){
        var resistance=target==null?null:target.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        return actor!=null&&target!=null&&target.level()==actor.level()&&target.isAlive()&&!target.isPassenger()&&NativeHunterAccess.isValidTarget(actor,target)
                &&actor.distanceToSqr(target)<=range*range&&target.getBbHeight()<=actor.getBbHeight()*1.6
                &&(resistance==null||resistance.getValue()<.7)&&!PowerOperations.externalMotionBlocked(target)
                &&!PowerOperations.controlled(target,"mark");
    }
    protected boolean initialize(FamilyExecution execution){
        if(!hasFooting(execution.actor()))return false;
        target=PowerTargets.aimed(execution.actor(),execution.step().number("range",2.6));
        if(!canGrip(execution.actor(),target,execution.step().number("range",2.6)))return false;
        setPos(execution.actor().position().add(0,1,0));
        entityData.set(OWNER,execution.actor().getId());entityData.set(TARGET,target.getId());
        vitals=execution.actor().getHealth()+execution.actor().getAbsorptionAmount();lastDamage=execution.actor().getLastDamageSource();
        hurtStamp=execution.actor().getLastHurtByMobTimestamp();
        return true;
    }
    protected void serverTick(FamilyExecution execution,int age){
        var actor=execution.actor();setPos(actor.position().add(0,1,0));
        float current=actor.getHealth()+actor.getAbsorptionAmount();var damage=actor.getLastDamageSource();
        boolean injured=current<vitals&&damage!=null&&(damage!=lastDamage||actor.getLastHurtByMobTimestamp()!=hurtStamp)
                &&damage.getEntity() instanceof LivingEntity enemy
                &&NativeHunterAccess.isValidTarget(actor,enemy);
        vitals=current;lastDamage=damage;hurtStamp=actor.getLastHurtByMobTimestamp();
        var resistance=target==null?null:target.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        boolean own=PowerOperations.controlledBy(actor,target,"tether",execution.lease());
        if(injured||!hasFooting(actor)||target==null||target.level()!=actor.level()||!target.isAlive()
                ||target.isPassenger()||target.getBbHeight()>actor.getBbHeight()*1.6
                ||resistance!=null&&resistance.getValue()>=.7||!NativeHunterAccess.isValidTarget(actor,target)
                ||actor.distanceToSqr(target)>Math.pow(execution.step().number("range",2.6),2)
                ||!PowerCombat.hasLoadedLineOfSight(actor,target)||held&&!own
                ||!held&&PowerOperations.externalMotionBlocked(target)) {discard();return;}
        if(!held){held=execution.control(target,"tether",execution.step().integer("duration_ticks",40)-age);heldOnce|=held;if(!held)discard();}
    }
    protected void cleanup(FamilyExecution execution){PowerOperations.releaseControls(execution.actor(),execution.lease());held=false;}
    public boolean holding(){return held;}
    /** Historical observation of real native control, retained after ordinary severing. */
    public boolean heldOnce(){return heldOnce;}
    public Entity ownerEntity(){return level().getEntity(entityData.get(OWNER));}
    public Entity targetEntity(){return level().getEntity(entityData.get(TARGET));}
}
