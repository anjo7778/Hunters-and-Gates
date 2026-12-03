package com.huntersandgates.families.sans;

import com.huntersandgates.appearance.SansAppearance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Separate hostile, unsaved Judgment boss. Cannot be summoned or mounted as a companion. */
public final class JudgmentColossus extends Monster implements ColossusVisual {
    private static final EntityDataAccessor<CompoundTag> FRAME=SynchedEntityData.defineId(JudgmentColossus.class,EntityDataSerializers.COMPOUND_TAG);
    public JudgmentColossus(EntityType<? extends Monster> type,Level level){
        super(type,level);setNoAi(true);setNoGravity(true);setPersistenceRequired();setCanPickUpLoot(false);
    }
    public static AttributeSupplier.Builder attributes(){
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH,240).add(Attributes.MOVEMENT_SPEED,.22)
                .add(Attributes.ATTACK_DAMAGE,8).add(Attributes.KNOCKBACK_RESISTANCE,1);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder){super.defineSynchedData(builder);builder.define(FRAME,new CompoundTag());}
    public CompoundTag visualFrame(){return entityData.get(FRAME).copy();}
    public SansAppearance appearance(){return SansAppearance.CLASSIC;}
    @Override public String renderSource(){return "sans_judgment_trial";}
    @Override public void tick(){
        if(level() instanceof ServerLevel&&!JudgmentHall.liveBoss(this)){discard();return;}
        if(!level().isClientSide)setDeltaMovement(Vec3.ZERO);
        super.tick();
        if(!level().isClientSide)setDeltaMovement(Vec3.ZERO);
    }
    void present(String phase,long until,Vec3 facing,Vec3 mouth,Vec3 end){
        var tag=new CompoundTag();tag.putString("phase",phase);tag.putLong("until",until);
        tag.putDouble("look_x",facing.x);tag.putDouble("look_y",facing.y);tag.putDouble("look_z",facing.z);
        if(mouth!=null&&end!=null){
            tag.putDouble("mouth_x",mouth.x);tag.putDouble("mouth_y",mouth.y);tag.putDouble("mouth_z",mouth.z);
            tag.putDouble("end_x",end.x);tag.putDouble("end_y",end.y);tag.putDouble("end_z",end.z);
        }
        entityData.set(FRAME,tag);
        float yaw=(float)Math.toDegrees(Math.atan2(-facing.x,facing.z));setYRot(yaw);yBodyRot=yaw;yHeadRot=yaw;
    }
    @Override protected boolean shouldDropLoot(){return false;}
    @Override public boolean shouldDropExperience(){return false;}
    @Override public AABB getBoundingBoxForCulling(){return getBoundingBox().inflate(36);}
}
