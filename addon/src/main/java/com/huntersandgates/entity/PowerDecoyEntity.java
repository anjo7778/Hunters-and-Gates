package com.huntersandgates.entity;

import com.huntersandgates.power.PowerCombat;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Attackable, unsaved hunter image. It redirects attention without dealing damage or dropping loot. */
public final class PowerDecoyEntity extends PathfinderMob {
    private static final EntityDataAccessor<java.util.Optional<UUID>> OWNER=SynchedEntityData.defineId(PowerDecoyEntity.class,EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<Integer> ACTOR=SynchedEntityData.defineId(PowerDecoyEntity.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> SOURCE=SynchedEntityData.defineId(PowerDecoyEntity.class,EntityDataSerializers.STRING);
    private UUID session;private int lifetime=100;
    public PowerDecoyEntity(EntityType<? extends PathfinderMob> type,Level level){super(type,level);setNoAi(true);}
    public static AttributeSupplier.Builder attributes(){return Mob.createMobAttributes().add(Attributes.MAX_HEALTH,1).add(Attributes.MOVEMENT_SPEED,0);}
    public static PowerDecoyEntity create(LivingEntity owner,Vec3 position,int lifetime){
        var image=new PowerDecoyEntity(PowerEntities.DECOY.get(),owner.level());image.entityData.set(OWNER,java.util.Optional.of(owner.getUUID()));image.entityData.set(ACTOR,owner.getId());image.entityData.set(SOURCE,com.huntersandgates.platform.PowerEngine.currentAbility());image.session=PowerCombat.castSession(owner);image.setPos(position);image.lifetime=Math.min(200,lifetime);image.setYRot(owner.getYRot());return image;
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder){super.defineSynchedData(builder);builder.define(OWNER,java.util.Optional.empty());builder.define(ACTOR,0);builder.define(SOURCE,"");}
    public UUID ownerId(){return entityData.get(OWNER).orElse(new UUID(0,0));}
    public Entity visualOwner(){return level().getEntity(entityData.get(ACTOR));}
    public String sourceAbility(){return entityData.get(SOURCE);}
    @Override public void tick(){
        super.tick();if(!(level() instanceof ServerLevel level))return;
        Entity owner=level.getEntity(ownerId());if(!(owner instanceof LivingEntity living)||!living.isAlive()||!PowerCombat.isCurrentSession(living,session)||tickCount>=lifetime){discard();return;}
        setYRot(living.getYRot());yBodyRot=living.getYRot();yHeadRot=living.getYRot();setXRot(living.getXRot());
    }
    @Override protected boolean shouldDropLoot(){return false;}
    @Override public boolean shouldDropExperience(){return false;}
    @Override public void readAdditionalSaveData(CompoundTag data){super.readAdditionalSaveData(data);session=null;}
    @Override public void addAdditionalSaveData(CompoundTag data){super.addAdditionalSaveData(data);}
}
