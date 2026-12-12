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
    private static final EntityDataAccessor<Boolean> RENDER_ADMITTED=SynchedEntityData.defineId(LeasedFamilyController.class,EntityDataSerializers.BOOLEAN);
    private FamilyExecution execution;private int age,lifetime;private boolean ended;
    private com.huntersandgates.power.NativeCastCommits.Funding funding;
    protected LeasedFamilyController(EntityType<? extends LeasedFamilyController> type,Level level){super(type,level);noPhysics=true;}
    final boolean bind(FamilyExecution value,com.huntersandgates.power.NativeCastCommits.Funding token){
        if(execution!=null||!(token==null?value.valid():value.planningValid())||value.limits().controllers()<1||level()!=value.level())return false;
        if(sustainedLifetime()&&(token==null||!FamilyModules.sustainedController(value.family(),value.step())))return false;
        funding=token;
        execution=value.forController(this,token);if(execution==null)return false;
        lifetime=Math.min(value.limits().durationTicks(),value.step().integer("duration_ticks",value.limits().durationTicks()));
        entityData.set(SOURCE,value.abilityId());entityData.set(FAMILY,value.family());
        boolean initialized=lifetime>0&&initialize(execution)&&execution.loaded(getBoundingBox());
        if(initialized&&token==null)entityData.set(RENDER_ADMITTED,true);
        return initialized;
    }
    /** Explicit reviewed, funded opt-in. All other controllers retain finite lifetime. */
    protected boolean sustainedLifetime(){return false;}
    /** Owner-attached state only; world-anchored constructs keep their original loaded source bounds. */
    protected boolean followsOwner(){return false;}
    /** Called before world admission. A false result charges no native cast cost. */
    protected abstract boolean initialize(FamilyExecution execution);
    /** Opt-in pure revalidation of every bounded logical node/target/geometry plan; default denial. */
    protected boolean validateFundedPlan(FamilyExecution execution){return false;}
    @Override protected final void defineSynchedData(SynchedEntityData.Builder builder){builder.define(SOURCE,"");builder.define(FAMILY,"");builder.define(RENDER_ADMITTED,false);defineFamilyData(builder);}
    protected abstract void defineFamilyData(SynchedEntityData.Builder builder);
    protected abstract void serverTick(FamilyExecution execution,int age);
    /** Restore only state owned by this controller; do not erase other sources. */
    protected void cleanup(FamilyExecution execution){}
    public final String sourceAbility(){return entityData.get(SOURCE);}
    public final String sourceFamily(){return entityData.get(FAMILY);}
    public final boolean ownedBy(LivingEntity actor){return execution!=null&&execution.actor()==actor;}
    final boolean liveSource(){return !ended&&!isRemoved();}
    final boolean unbound(){return execution==null&&liveSource()&&!isAddedToLevel();}
    public final boolean fundedPlanValid(com.huntersandgates.power.NativeCastCommits.Funding token){return token!=null&&funding==token&&liveSource()
            &&execution!=null&&execution.planningValid()&&execution.loaded(getBoundingBox())&&validateFundedPlan(execution);}
    public final boolean pendingFunding(){return funding!=null&&funding.pending();}
    public final boolean fundedActive(){return funding!=null&&funding.active();}
    protected final int committedPlayerMana(){return funding==null?0:funding.committedPlayerMana(this);}
    /** A source may receive its first entity tick in the debit's own server
     * tick. New ranged charge clocks use elapsed real native ticks, rather
     * than treating that same-tick callback as a completed charge tick. */
    protected final int elapsedNativePaidTicks(){
        if(funding==null||getServer()==null||!getServer().isSameThread())return -1;
        int paid=funding.committedPlayerNativeTick(this),now=getServer().getTickCount();return paid<0||now<paid?-1:now-paid;
    }
    /** Native admission only: neither a family nor a client can present a still-pending token. */
    public final boolean admitFundedPresentation(com.huntersandgates.power.NativeCastCommits.Funding token){
        if(token==null||funding!=token||!token.active()||!leaseValid())return false;
        entityData.set(RENDER_ADMITTED,true);return true;
    }
    public final boolean renderAdmitted(){return entityData.get(RENDER_ADMITTED)&&liveSource();}
    final boolean retainedSourceValid(){return pendingFunding()?funding.retained(this)&&fundedPlanValid(funding):leaseValid();}
    public final boolean leaseValid(){return liveSource()&&execution!=null&&execution.valid()&&execution.loaded(getBoundingBox());}
    public final int controllerAge(){return age;}
    @Override public final void tick(){
        super.tick();if(!(level()instanceof ServerLevel))return;
        if(pendingFunding()){if(!retainedSourceValid())discard();return;}
        if(followsOwner()&&execution!=null&&execution.actor().level()==level())setPos(execution.actor().position());
        if(!leaseValid()){discard();return;}
        if(age<Integer.MAX_VALUE)age++;
        if(age>lifetime&&!sustainedLifetime()){discard();return;}
        serverTick(execution,age);
    }
    @Override public final void remove(RemovalReason reason){
        // A join callback can retire the source before the level attaches its
        // removal callback. A post-admission discard must still detach that body.
        if(ended){if(isAddedToLevel())super.remove(reason);return;}
        ended=true;entityData.set(RENDER_ADMITTED,false);if(funding!=null)funding.retire(this);
        try{if(execution!=null){execution.finish();cleanup(execution);}}finally{FamilyConstructs.removed(this);super.remove(reason);}
    }
    @Override protected final void readAdditionalSaveData(CompoundTag tag){execution=null;}
    @Override protected final void addAdditionalSaveData(CompoundTag tag){}
    @Override public AABB getBoundingBoxForCulling(){return getBoundingBox().inflate(48);}
    @Override public final boolean shouldRenderAtSqrDistance(double distance){return renderAdmitted()&&distance<96*96;}
    /** Keep the narrowed execution private. The committing owner can ask
     * this exact controller to present its paid Sans action once. */
    private boolean sansGesturePresented;
    public final void presentPaidSansGesture(com.huntersandgates.power.NativeCastCommits.Funding token,
            com.huntersandgates.families.sans.ranged.RangedNativeAdmission.Prepared plan){
        if(token==null||token!=funding||plan==null||execution==null||sansGesturePresented
                ||getServer()==null||!getServer().isSameThread()||!ownedBy(plan.owner())
                ||!execution.family().equals("sans")||!execution.paidSource()
                ||token.committedPlayerNativeTick(this)!=getServer().getTickCount())return;
        sansGesturePresented=true;
        com.huntersandgates.families.sans.SansCastMotions.paidGesture(execution,plan);
    }
}
