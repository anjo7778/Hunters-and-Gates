package com.huntersandgates.families.sans;

import com.huntersandgates.appearance.AppearanceProfiles;
import com.huntersandgates.appearance.SansAppearance;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.platform.PowerTargets;
import com.huntersandgates.platform.extensions.BoundedFamilyConstruct;
import com.huntersandgates.power.PowerCombat;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Attackable native living body; its exact box participates in vanilla movement collision. */
public final class SansBonePanel extends PathfinderMob implements BoundedFamilyConstruct {
    private static final EntityDataAccessor<CompoundTag> SHAPE=SynchedEntityData.defineId(SansBonePanel.class,EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<String> PALETTE=SynchedEntityData.defineId(SansBonePanel.class,EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Boolean> SOLID=SynchedEntityData.defineId(SansBonePanel.class,EntityDataSerializers.BOOLEAN);
    private SansBoneStructureController source;private LivingEntity owner;private long buildAt,endAt;
    public SansBonePanel(EntityType<? extends SansBonePanel> type,Level level){super(type,level);setNoAi(true);setNoGravity(true);setPersistenceRequired();setCanPickUpLoot(false);}
    public static AttributeSupplier.Builder attributes(){return Mob.createMobAttributes().add(Attributes.MAX_HEALTH,20).add(Attributes.MOVEMENT_SPEED,0).add(Attributes.KNOCKBACK_RESISTANCE,1);}
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder){super.defineSynchedData(builder);builder.define(SHAPE,new CompoundTag());builder.define(PALETTE,SansAppearance.CLASSIC.encode());builder.define(SOLID,false);}
    boolean bind(SansBoneStructureController controller,LivingEntity actor,Vec3 center,SansBoneStructureLayout.Panel shape,float health,int build,int duration){
        if(source!=null||controller==null||!controller.ownedBy(actor)||!controller.fundedActive()||!controller.leaseValid()
                ||!Float.isFinite(health)||health<=0||!PowerRuntime.markTemporarySummon(actor,this))return false;
        source=controller;owner=actor;setPos(center.add(shape.x(),shape.y(),shape.z()));
        var data=new CompoundTag();data.putDouble("width",shape.width());data.putDouble("height",shape.height());data.putDouble("depth",shape.depth());
        data.putString("ability",controller.sourceAbility());buildAt=level().getGameTime()+build;endAt=level().getGameTime()+duration;
        data.putLong("build_at",buildAt);data.putLong("end_at",endAt);entityData.set(SHAPE,data);entityData.set(PALETTE,AppearanceProfiles.snapshotForCast(actor).encode());
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);setHealth(health);updateBox();return true;
    }
    public CompoundTag shape(){return entityData.get(SHAPE).copy();}
    public String sourceAbility(){return entityData.get(SHAPE).getString("ability");}
    public SansAppearance appearance(){return SansAppearance.decode(entityData.get(PALETTE)).orElse(SansAppearance.CLASSIC);}
    public boolean solid(){return entityData.get(SOLID)&&isAlive()&&!isRemoved();}
    private boolean live(){return source!=null&&owner!=null&&source.owns(this)&&source.fundedActive()&&source.leaseValid()&&owner.isAlive()&&owner.level()==level();}
    private void updateBox(){var s=entityData.get(SHAPE);if(s.isEmpty())return;double w=s.getDouble("width"),h=s.getDouble("height"),d=s.getDouble("depth");
        if(w>0&&w<=8&&d>0&&d<=8&&h>0&&h<=3)setBoundingBox(new AABB(getX()-w/2,getY(),getZ()-d/2,getX()+w/2,getY()+h,getZ()+d/2));}
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key){super.onSyncedDataUpdated(key);if(SHAPE.equals(key))updateBox();}
    @Override public void tick(){
        if(!level().isClientSide&&(!live()||level().getGameTime()>=endAt)){discard();return;}
        setDeltaMovement(Vec3.ZERO);super.tick();setDeltaMovement(Vec3.ZERO);updateBox();
        if(!level().isClientSide&&!solid()&&level().getGameTime()>=buildAt){
            if(!PowerCombat.isLoadedAndUnobstructed((net.minecraft.server.level.ServerLevel)level(),this,getBoundingBox())
                    ||!level().getEntitiesOfClass(LivingEntity.class,getBoundingBox(),other->other!=this&&other.isAlive()).isEmpty()){
                discard();return;
            }
            entityData.set(SOLID,true);
        }
    }
    @Override public boolean hurt(DamageSource damage,float amount){
        if(level().isClientSide||!live()||!(damage.getEntity() instanceof LivingEntity attacker)||attacker==owner
                ||PowerTargets.ally(attacker,owner)||!net.solocraft.util.MageCombatHelper.isValidTarget(attacker,owner)
                ||!Float.isFinite(amount)||amount<=0)return false;
        boolean hit=super.hurt(damage,amount);if(!isAlive())discard();return hit;
    }
    @Override public boolean canBeCollidedWith(){return solid();}
    @Override public boolean isPushable(){return false;}
    @Override public void push(Entity entity){}
    @Override public void travel(Vec3 input){setDeltaMovement(Vec3.ZERO);}
    @Override public boolean isPickable(){return isAlive()&&!isRemoved();}
    @Override public boolean isPersistenceRequired(){return true;}
}
