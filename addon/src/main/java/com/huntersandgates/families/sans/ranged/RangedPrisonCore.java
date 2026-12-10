package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.platform.extensions.BoundedFamilyConstruct;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;

/** Native attackable construct, like a destructible crystal, not a hunter or
 * living enemy. No XP, mob death, loot, natural spawn, save or item custody.
 * Only a genuine paid parent may admit its small visible physical hit target. */
public final class RangedPrisonCore extends Entity implements BoundedFamilyConstruct {
    private static final EntityDataAccessor<Float> INTEGRITY=SynchedEntityData.defineId(RangedPrisonCore.class,EntityDataSerializers.FLOAT);
    private RangedBoneController parent;private LivingEntity target;
    public RangedPrisonCore(EntityType<? extends RangedPrisonCore> type,Level level){super(type,level);noPhysics=true;}
    @Override protected void defineSynchedData(SynchedEntityData.Builder b){b.define(INTEGRITY,60f);}
    boolean bind(RangedBoneController source,LivingEntity body){
        if(parent!=null||source==null||body==null||body.level()!=level())return false;
        parent=source;target=body;boolean placed=false;
        for(var offset:java.util.List.of(new net.minecraft.world.phys.Vec3(1.4,.6,0),new net.minecraft.world.phys.Vec3(-1.4,.6,0),new net.minecraft.world.phys.Vec3(0,.6,1.4),new net.minecraft.world.phys.Vec3(0,.6,-1.4))){
            setPos(body.position().add(offset));
            if(RangedLoadedSpace.inspect(source.sourceOwner(),getBoundingBox())==RangedLoadedSpace.Result.CLEAR){placed=true;break;}
        }
        if(!placed)return false;
        getPersistentData().putUUID("huntersgates_summoner",source.sourceOwner().getUUID());return true;
    }
    UUID targetId(){return target==null?null:target.getUUID();}LivingEntity target(){return target;}
    public boolean ownedBy(LivingEntity owner){return parent!=null&&parent.sourceOwner()==owner;}
    boolean retainedBy(RangedBoneController source){return parent==source&&!isRemoved()&&target!=null&&target.isAlive()&&target.level()==level()
                &&com.huntersandgates.power.PowerCombat.isLoadedAndUnobstructed((net.minecraft.server.level.ServerLevel)level(),source.sourceOwner(),getBoundingBox());}
    public float integrity(){return entityData.get(INTEGRITY);}
    @Override public boolean isPickable(){return !isRemoved()&&integrity()>0;}
    @Override public boolean canBeCollidedWith(){return false;}
    @Override public boolean hurt(DamageSource source,float amount){
        if(level().isClientSide||parent==null||!parent.coreActive(this)||!Float.isFinite(amount)||amount<=0||isInvulnerableTo(source)
                ||!(source.getEntity() instanceof LivingEntity attacker)||attacker==parent.sourceOwner()
                ||!com.huntersandgates.integration.NativeHunterAccess.isValidTarget(attacker,parent.sourceOwner()))return false;
        entityData.set(INTEGRITY,Math.max(0,integrity()-amount));markHurt();
        if(integrity()<=0){parent.coreBroken(this);discard();}return true;
    }
    @Override public void tick(){
        super.tick();if(level().isClientSide)return;
        if(parent==null||!parent.coreActive(this)||target==null||!target.isAlive()||target.isRemoved()||target.level()!=level()
                ||!com.huntersandgates.power.PowerCombat.isLoadedAndUnobstructed((net.minecraft.server.level.ServerLevel)level(),parent.sourceOwner(),getBoundingBox()))discard();
    }
    @Override public void remove(RemovalReason reason){if(!isRemoved()&&parent!=null)parent.coreBroken(this);super.remove(reason);}
    @Override protected void readAdditionalSaveData(CompoundTag tag){parent=null;target=null;}
    @Override protected void addAdditionalSaveData(CompoundTag tag){}
}
