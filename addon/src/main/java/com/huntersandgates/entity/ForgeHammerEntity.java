package com.huntersandgates.entity;

import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A brief, non-item, server-authorized workstation visual.
 * The original NPC's held stack, skeleton, path, and economic state remain authoritative. */
public final class ForgeHammerEntity extends Entity {
    public static final int LIFETIME=10,IMPACT_TICK=4;
    private static final EntityDataAccessor<Integer> ACTOR=SynchedEntityData.defineId(ForgeHammerEntity.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> AGE=SynchedEntityData.defineId(ForgeHammerEntity.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<BlockPos> ANVIL=SynchedEntityData.defineId(ForgeHammerEntity.class,EntityDataSerializers.BLOCK_POS);
    private UUID owner;
    private BooleanSupplier admission;
    public ForgeHammerEntity(EntityType<? extends ForgeHammerEntity> type,Level level){
        super(type,level);noPhysics=true;setNoGravity(true);
    }
    public static ForgeHammerEntity begin(LivingEntity smith,BlockPos anvil,BooleanSupplier admission){
        if(!(smith.level() instanceof ServerLevel level)||!level.getServer().isSameThread()
                ||!smith.isAlive()||anvil==null||admission==null||!admission.getAsBoolean()
                ||!level.hasChunkAt(anvil)||smith.getEyePosition().distanceToSqr(Vec3.atCenterOf(anvil))>3.5*3.5)return null;
        var anchor=Vec3.atCenterOf(anvil);
        var nearby=level.getEntitiesOfClass(ForgeHammerEntity.class,new AABB(anchor,anchor).inflate(16));
        for(var old:nearby)if(old.ownedBy(smith))old.discard();
        if(nearby.stream().filter(e->!e.isRemoved()).count()>=32)return null;
        var hammer=new ForgeHammerEntity(PowerEntities.FORGE_HAMMER.get(),level);
        hammer.owner=smith.getUUID();hammer.admission=admission;
        hammer.entityData.set(ACTOR,smith.getId());hammer.entityData.set(ANVIL,anvil.immutable());
        hammer.setPos(anchor);
        if(!level.addFreshEntity(hammer)){hammer.discard();return null;}
        return hammer;
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b){
        b.define(ACTOR,0);b.define(AGE,0);b.define(ANVIL,BlockPos.ZERO);
    }
    public Entity actor(){return level().getEntity(entityData.get(ACTOR));}
    public BlockPos anvil(){return entityData.get(ANVIL);}
    public int age(){return entityData.get(AGE);}
    public boolean ownedBy(LivingEntity smith){return smith.getUUID().equals(owner);}
    @Override public void tick(){
        super.tick();
        if(!(level() instanceof ServerLevel level))return;
        Entity actor=owner==null?null:level.getEntity(owner);
        if(!(actor instanceof LivingEntity smith)||!smith.isAlive()||smith.isRemoved()
                ||smith.getId()!=entityData.get(ACTOR)||admission==null||!admission.getAsBoolean()
                ||!level.hasChunkAt(anvil())||smith.getEyePosition().distanceToSqr(Vec3.atCenterOf(anvil()))>3.5*3.5){
            discard();return;
        }
        int next=age()+1;
        if(next>=LIFETIME){discard();return;}
        entityData.set(AGE,next);
        if(next==IMPACT_TICK){
            Vec3 spark=Vec3.atCenterOf(anvil()).add(0,.55,0);
            level.sendParticles(ParticleTypes.CRIT,spark.x,spark.y,spark.z,5,.2,.15,.2,.08);
            level.playSound(null,anvil(),SoundEvents.ANVIL_USE,SoundSource.BLOCKS,.35f,1.1f);
        }
    }
    @Override public boolean isPickable(){return false;}
    @Override public boolean isPushable(){return false;}
    @Override public boolean shouldRenderAtSqrDistance(double distance){return distance<48*48;}
    @Override public AABB getBoundingBoxForCulling(){return super.getBoundingBoxForCulling().inflate(2);}
    @Override protected void readAdditionalSaveData(CompoundTag tag){owner=null;admission=null;}
    @Override protected void addAdditionalSaveData(CompoundTag tag){}
}
