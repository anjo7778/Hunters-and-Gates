package com.huntersandgates.platform.extensions;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.syncher.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/** Common finite controller lifecycle. Family nodes are presentation/simulation data, not ticking entities. */
public abstract class LeasedFamilyController extends Entity implements BoundedFamilyConstruct {
    private static final EntityDataAccessor<String> SOURCE=SynchedEntityData.defineId(LeasedFamilyController.class,EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> FAMILY=SynchedEntityData.defineId(LeasedFamilyController.class,EntityDataSerializers.STRING);
    private FamilyExecution execution;private int age,lifetime;private boolean ended;
    protected LeasedFamilyController(EntityType<? extends LeasedFamilyController> type,Level level){super(type,level);noPhysics=true;}
    final boolean bind(FamilyExecution value){
        if(execution!=null||!value.valid()||value.limits().controllers()<1||level()!=value.level())return false;
        execution=value.forController(this);if(execution==null)return false;
        lifetime=Math.min(value.limits().durationTicks(),value.step().integer("duration_ticks",value.limits().durationTicks()));
        entityData.set(SOURCE,value.abilityId());entityData.set(FAMILY,value.family());
        return lifetime>0&&initialize(execution)&&execution.loaded(getBoundingBox());
    }
    /** Called before world admission. A false result charges no native cast cost. */
    protected abstract boolean initialize(FamilyExecution execution);
    @Override protected final void defineSynchedData(SynchedEntityData.Builder builder){builder.define(SOURCE,"");builder.define(FAMILY,"");defineFamilyData(builder);}
    protected abstract void defineFamilyData(SynchedEntityData.Builder builder);
    protected abstract void serverTick(FamilyExecution execution,int age);
    /** Restore only state owned by this controller; do not erase other sources. */
    protected void cleanup(FamilyExecution execution){}
    public final String sourceAbility(){return entityData.get(SOURCE);}
    public final String sourceFamily(){return entityData.get(FAMILY);}
    public final boolean ownedBy(LivingEntity actor){return execution!=null&&execution.actor()==actor;}
    final boolean liveSource(){return !ended&&!isRemoved();}
    final boolean unbound(){return execution==null&&liveSource()&&!isAddedToLevel();}
    public final boolean leaseValid(){return liveSource()&&execution!=null&&execution.valid()&&execution.loaded(getBoundingBox());}
    public final int controllerAge(){return age;}
    @Override public final void tick(){
        super.tick();if(!(level()instanceof ServerLevel))return;
        if(!leaseValid()||++age>lifetime){discard();return;}serverTick(execution,age);
    }
    @Override public final void remove(RemovalReason reason){
        // A join callback can retire the source before the level attaches its
        // removal callback. A post-admission discard must still detach that body.
        if(ended){if(isAddedToLevel())super.remove(reason);return;}
        ended=true;try{if(execution!=null)cleanup(execution);}finally{FamilyConstructs.removed(this);super.remove(reason);}
    }
    @Override protected final void readAdditionalSaveData(CompoundTag tag){execution=null;}
    @Override protected final void addAdditionalSaveData(CompoundTag tag){}
    @Override public AABB getBoundingBoxForCulling(){return getBoundingBox().inflate(48);}
    @Override public boolean shouldRenderAtSqrDistance(double distance){return distance<96*96;}
}
