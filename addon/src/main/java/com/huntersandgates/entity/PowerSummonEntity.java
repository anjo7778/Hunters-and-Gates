package com.huntersandgates.entity;

import com.huntersandgates.platform.*;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.level.Level;

/** Attackable leased creature; its bounded command controller remains the existing power runtime. */
public final class PowerSummonEntity extends PathfinderMob {
    private static final EntityDataAccessor<String> MODEL=SynchedEntityData.defineId(PowerSummonEntity.class,EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> FAMILY=SynchedEntityData.defineId(PowerSummonEntity.class,EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> SOURCE=SynchedEntityData.defineId(PowerSummonEntity.class,EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> ANIMATION=SynchedEntityData.defineId(PowerSummonEntity.class,EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> VARIANT=SynchedEntityData.defineId(PowerSummonEntity.class,EntityDataSerializers.INT);
    private UUID ownerId;private PowerEngine.StepLease lease;private int animationStarted,attackUntil,lifetime=200;
    public PowerSummonEntity(EntityType<? extends PathfinderMob> type,Level level){super(type,level);setNoAi(true);setPersistenceRequired();setCanPickUpLoot(false);}
    public static AttributeSupplier.Builder attributes(){return Mob.createMobAttributes().add(Attributes.MAX_HEALTH,24).add(Attributes.MOVEMENT_SPEED,.25).add(Attributes.ATTACK_DAMAGE,3);}
    public boolean bind(LivingEntity owner,String ability,PowerCatalog.Step step){
        if(level().isClientSide||step.type()!=PowerCatalog.Operator.SUMMON||!Set.of("wolf","stag").contains(step.text("model","")))return false;
        lease=PowerEngine.lease(owner,ability,step);if(lease==null)return false;var definition=PowerCatalog.get().abilities().get(lease.abilityId());if(definition==null)return false;
        ownerId=owner.getUUID();lifetime=step.integer("duration_ticks",200);
        entityData.set(MODEL,step.text("model","wolf"));entityData.set(FAMILY,definition.family());entityData.set(SOURCE,lease.abilityId());
        refreshDimensions();getAttribute(Attributes.MAX_HEALTH).setBaseValue(Math.max(1,Math.min(64,step.number("health",24))));setHealth(getMaxHealth());return true;
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder){super.defineSynchedData(builder);builder.define(MODEL,"wolf");builder.define(FAMILY,"ten_shadows");builder.define(SOURCE,"");builder.define(ANIMATION,"idle");builder.define(VARIANT,0);}
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key){super.onSyncedDataUpdated(key);if(key.equals(ANIMATION))animationStarted=tickCount;if(key.equals(MODEL))refreshDimensions();}
    public String model(){return entityData.get(MODEL);}
    public String family(){return entityData.get(FAMILY);}
    public String sourceAbility(){return entityData.get(SOURCE);}
    public String animation(){return entityData.get(ANIMATION);}
    public int variant(){return entityData.get(VARIANT);}
    public void variant(int index){if(!level().isClientSide)entityData.set(VARIANT,Math.floorMod(index,2));}
    public double animationTime(float partial){return Math.max(0,tickCount-animationStarted+partial)/20.0;}
    public boolean ownedBy(LivingEntity actor){return actor.getUUID().equals(ownerId);}
    public void commanded(boolean moving,boolean attacking){
        if(level().isClientSide)return;if(attacking)attackUntil=tickCount+14;
        entityData.set(ANIMATION,tickCount<attackUntil?"attack":moving?"walk":"idle");
    }
    @Override protected EntityDimensions getDefaultDimensions(Pose pose){return model().equals("stag")?EntityDimensions.scalable(1.1f,2.1f):EntityDimensions.scalable(.9f,1.1f);}
    @Override public void tick(){
        super.tick();if(!(level() instanceof ServerLevel level))return;
        var owner=ownerId==null?null:level.getEntity(ownerId);
        if(!(owner instanceof LivingEntity actor)||lease==null||!lease.valid(actor)||tickCount>lifetime||actor.distanceToSqr(this)>48*48){discard();return;}
        if(tickCount>=attackUntil&&animation().equals("attack"))commanded(false,false);
    }
    @Override protected boolean shouldDropLoot(){return false;}
    @Override public boolean shouldDropExperience(){return false;}
    @Override public void readAdditionalSaveData(CompoundTag data){super.readAdditionalSaveData(data);lease=null;ownerId=null;}
}
