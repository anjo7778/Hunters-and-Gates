package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.platform.extensions.BoundedFamilyConstruct;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.item.ItemStack;

/** Native-health attackable construct, with no hunter/AI enrollment. Original
 * summon markers exclude mastery farming; construct break emits no mob death,
 * XP, loot, natural spawn, save or item custody. Ordinary paid ranged attacks
 * can observe/hit this living hit target through their original native rules.
 * Only a genuine paid parent may admit its small visible physical hit target. */
public final class RangedPrisonCore extends LivingEntity implements BoundedFamilyConstruct,Enemy {
    private RangedBoneController parent;private LivingEntity target;
    public RangedPrisonCore(EntityType<? extends RangedPrisonCore> type,Level level){super(type,level);noPhysics=true;setNoGravity(true);}
    public static AttributeSupplier.Builder attributes(){return LivingEntity.createLivingAttributes().add(Attributes.MAX_HEALTH,60).add(Attributes.KNOCKBACK_RESISTANCE,1);}
    @Override protected void defineSynchedData(SynchedEntityData.Builder b){super.defineSynchedData(b);}
    boolean bind(RangedBoneController source,LivingEntity body){
        if(parent!=null||source==null||body==null||body.level()!=level())return false;
        parent=source;target=body;setCustomName(net.minecraft.network.chat.Component.literal("Bone Prison Core"));setCustomNameVisible(true);boolean placed=false;
        for(var offset:java.util.List.of(new net.minecraft.world.phys.Vec3(1.4,.6,0),new net.minecraft.world.phys.Vec3(-1.4,.6,0),new net.minecraft.world.phys.Vec3(0,.6,1.4),new net.minecraft.world.phys.Vec3(0,.6,-1.4))){
            setPos(body.position().add(offset));
            if(RangedLoadedSpace.inspect(source.sourceOwner(),getBoundingBox())==RangedLoadedSpace.Result.CLEAR){placed=true;break;}
        }
        if(!placed)return false;
        getPersistentData().putString("huntersgates_summoner",source.sourceOwner().getUUID().toString());return true;
    }
    UUID targetId(){return target==null?null:target.getUUID();}LivingEntity target(){return target;}
    public boolean ownedBy(LivingEntity owner){return parent!=null&&parent.sourceOwner()==owner;}
    boolean retainedBy(RangedBoneController source){return parent==source&&!isRemoved()&&target!=null&&target.isAlive()&&target.level()==level()
                &&com.huntersandgates.power.PowerCombat.isLoadedAndUnobstructed((net.minecraft.server.level.ServerLevel)level(),source.sourceOwner(),getBoundingBox());}
    public float integrity(){return getHealth();}
    @Override public boolean isPickable(){return !isRemoved()&&integrity()>0;}
    @Override public boolean canBeCollidedWith(){return false;}
    @Override public boolean hurt(DamageSource source,float amount){
        if(level().isClientSide||parent==null||!parent.coreActive(this)||!Float.isFinite(amount)||amount<=0||isInvulnerableTo(source)
                ||!(source.getEntity() instanceof LivingEntity attacker)||attacker==parent.sourceOwner()
                ||attacker.level()!=level()||!attacker.isAlive()||attacker.isRemoved()
                ||!RangedHostility.allowed(parent.sourceOwner(),attacker,true))return false;
        return super.hurt(source,amount);
    }
    /** A destroyed magical object retires its paid source, never a mob kill.
     * Do not emit LivingDeath/loot/native XP for a player-created farm target. */
    @Override public void die(DamageSource source){if(!level().isClientSide){if(parent!=null)parent.coreBroken(this);discard();}}
    @Override public Iterable<ItemStack> getArmorSlots(){return java.util.List.of();}
    @Override public ItemStack getItemBySlot(EquipmentSlot slot){return ItemStack.EMPTY;}
    @Override public void setItemSlot(EquipmentSlot slot,ItemStack item){}
    @Override public HumanoidArm getMainArm(){return HumanoidArm.RIGHT;}
    @Override public void tick(){
        super.tick();if(level().isClientSide)return;setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        if(parent==null||!parent.coreActive(this)||target==null||!target.isAlive()||target.isRemoved()||target.level()!=level()
                ||!com.huntersandgates.power.PowerCombat.isLoadedAndUnobstructed((net.minecraft.server.level.ServerLevel)level(),parent.sourceOwner(),getBoundingBox()))discard();
    }
    @Override public void remove(RemovalReason reason){if(!isRemoved()&&parent!=null)parent.coreBroken(this);super.remove(reason);}
    @Override public void readAdditionalSaveData(CompoundTag tag){super.readAdditionalSaveData(tag);parent=null;target=null;}
    @Override public void addAdditionalSaveData(CompoundTag tag){super.addAdditionalSaveData(tag);}
}
