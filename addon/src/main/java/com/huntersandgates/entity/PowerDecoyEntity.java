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
    private com.huntersandgates.platform.PowerEngine.StepLease lease;
    public PowerDecoyEntity(EntityType<? extends PathfinderMob> type,Level level){super(type,level);setNoAi(true);}
    public static AttributeSupplier.Builder attributes(){return Mob.createMobAttributes().add(Attributes.MAX_HEALTH,1).add(Attributes.MOVEMENT_SPEED,0);}
    public static PowerDecoyEntity create(LivingEntity owner,Vec3 position,int lifetime){
        return create(owner,position,lifetime,null);
    }
    public static PowerDecoyEntity create(LivingEntity owner,Vec3 position,int lifetime,com.huntersandgates.platform.PowerEngine.StepLease lease){
        var image=new PowerDecoyEntity(PowerEntities.DECOY.get(),owner.level());
        if(!(owner.level() instanceof ServerLevel level)||!level.getServer().isSameThread()||!owner.isAlive()||owner.isRemoved()
                ||position==null||!Double.isFinite(position.lengthSqr())||lease!=null&&!lease.valid(owner)||!PowerCombat.constructBudget(owner,1)){
            image.discard();return image;
        }
        if(owner instanceof net.solocraft.entity.HunterEntity&&(lease==null||!lease.valid(owner)||lease.step().type()!=com.huntersandgates.platform.PowerCatalog.Operator.DECOY)){image.discard();return image;}
        image.lease=lease;image.entityData.set(OWNER,java.util.Optional.of(owner.getUUID()));image.entityData.set(ACTOR,owner.getId());
        if(!com.huntersandgates.platform.PowerRuntime.markTemporarySummon(owner,image)){image.discard();return image;}
        image.getPersistentData().putBoolean("huntersgates_mastery_farm",true);
        String abilityId=lease==null?com.huntersandgates.platform.PowerEngine.currentAbility(owner):lease.abilityId();
        image.entityData.set(SOURCE,abilityId==null?"":abilityId);image.session=PowerCombat.castSession(owner);image.setPos(position);image.lifetime=Math.max(1,Math.min(200,lifetime));image.setYRot(owner.getYRot());
        PowerCombat.trackDecoy(owner,image);return image;
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder){super.defineSynchedData(builder);builder.define(OWNER,java.util.Optional.empty());builder.define(ACTOR,0);builder.define(SOURCE,"");}
    public UUID ownerId(){return entityData.get(OWNER).orElse(new UUID(0,0));}
    public Entity visualOwner(){return level().getEntity(entityData.get(ACTOR));}
    public String sourceAbility(){return entityData.get(SOURCE);}
    @Override public void tick(){
        super.tick();if(!(level() instanceof ServerLevel level))return;
        Entity owner=level.getEntity(ownerId());if(!(owner instanceof LivingEntity living)||!living.isAlive()||!PowerCombat.canUseAbility(living,sourceAbility())||!PowerCombat.isCurrentSession(living,session)||lease!=null&&!lease.valid(living)||tickCount>=lifetime){discard();return;}
        setYRot(living.getYRot());yBodyRot=living.getYRot();yHeadRot=living.getYRot();setXRot(living.getXRot());
    }
    @Override protected boolean shouldDropLoot(){return false;}
    @Override public boolean shouldDropExperience(){return false;}
    @Override public void readAdditionalSaveData(CompoundTag data){super.readAdditionalSaveData(data);session=null;}
    @Override public void addAdditionalSaveData(CompoundTag data){super.addAdditionalSaveData(data);}
}
