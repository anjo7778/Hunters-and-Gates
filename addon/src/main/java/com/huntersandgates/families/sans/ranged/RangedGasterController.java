package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.appearance.AppearanceProfiles;
import com.huntersandgates.appearance.SansAppearance;
import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.power.NativeCastCommits;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

/** One native paid finite group; logical skulls never tick as entities.
 * Aim/output are committed at native entry. Missed ticks are never replayed. */
public final class RangedGasterController extends LeasedFamilyController implements RangedCombatRuntime.PendingWork {
    private static final EntityDataAccessor<CompoundTag> FRAME=SynchedEntityData.defineId(RangedGasterController.class,EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<String> APPEARANCE=SynchedEntityData.defineId(RangedGasterController.class,EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Optional<UUID>> OWNER=SynchedEntityData.defineId(RangedGasterController.class,EntityDataSerializers.OPTIONAL_UUID);
    private RangedNativeAdmission.Prepared plan;
    private FamilyExecution.Exposure exposure;
    private final Map<Integer,Vec3> clipped=new HashMap<>();
    private final Set<Integer> emitted=new HashSet<>();
    private boolean tracked;
    private long revision;
    public RangedGasterController(EntityType<? extends RangedGasterController> type,Level level){super(type,level);}
    @Override protected void defineFamilyData(SynchedEntityData.Builder b){b.define(FRAME,new CompoundTag());b.define(APPEARANCE,"");b.define(OWNER,Optional.empty());}
    public Optional<RangedBlasterFrame> frame(){return RangedBlasterFrame.decode(entityData.get(FRAME));}
    public SansAppearance appearance(){return SansAppearance.decode(entityData.get(APPEARANCE)).orElse(SansAppearance.CLASSIC);}
    public Optional<UUID> visualOwner(){return entityData.get(OWNER);}
    public record RetainedPlanningObservation(int points,int nextVolleyNativePrice,int maintenanceNativePrice,boolean capacityStillOccupied){}
    /** Original paid source, actual next-work pricing only. It does not arm a
     * firing cycle, debit upkeep, release capacity or issue another native cast. */
    public Optional<RetainedPlanningObservation> observeRetainedPlanning(){
        if(plan==null||!fundedActive()||!leaseValid()||committedPlayerMana()!=plan.nativePrice()||!plan.capacityActive(getUUID()))return Optional.empty();
        var owner=plan.owner();var choices=RangedPreferencesStore.read(owner).preferences().orElse(null);if(choices==null)return Optional.empty();
        var retained=plan.retainedCapacity(getUUID()).orElse(null);if(retained==null)return Optional.empty();
        var runtime=plan.runtime();var before=runtime.capacity().occupied();
        var development=RangedBaselineDevelopment.fromMastery(com.huntersandgates.progression.PowerProgression.earned(owner,"sans"));
        var observed=RangedCombatObservation.capture(owner,128,runtime.focus().orElse(null),target->owner.serverLevel().getWorldBorder().isWithinBounds(target.getBoundingBox())).orElse(null);
        if(observed==null)return Optional.empty();int emergency=net.solocraft.api.HunterMana.cost(owner,net.solocraft.api.AbilityCost.LOW);
        var next=RangedGasterPlanning.prepareRetained(owner,choices,observed,runtime.capacity(),retained,development,
                development.ordinal()>=RangedDevelopmentLimits.ADVANCED.ordinal(),List.of(),runtime.committedDamage(),runtime.spending(),emergency,128).plan().orElse(null);
        var maintenance=RangedManaPlanner.retainedMaintenance(owner,choices,runtime.capacity(),new RangedCapacityLedger.Limits(development.blasterPoints,development.bonePoints),retained,emergency,runtime.spending()).quote().orElse(null);
        if(next==null||maintenance==null||!next.current(owner,choices)||!maintenance.current(owner,choices))return Optional.empty();
        return Optional.of(new RetainedPlanningObservation(retained.blasters(),next.resource().numerical().nativeManaCost(),maintenance.numerical().nativeManaCost(),before.equals(runtime.capacity().occupied())));
    }
    @Override protected boolean initialize(FamilyExecution e){
        plan=NativeCastCommits.rangedPlan(e);
        if(plan==null||!plan.reserve(e.lease().nativeCastIdentity(),getUUID()))return false;
        entityData.set(APPEARANCE,AppearanceProfiles.snapshotForCast(e.actor()).encode());entityData.set(OWNER,Optional.of(e.actor().getUUID()));
        return true;
    }
    @Override protected boolean validateFundedPlan(FamilyExecution e){return plan!=null&&plan.validatePending(getUUID());}
    @Override protected void serverTick(FamilyExecution e,int age){
        if(plan==null||!plan.capacityActive(getUUID())||committedPlayerMana()!=plan.nativePrice()){discard();return;}
        age=elapsedNativePaidTicks();if(age<0){discard();return;}
        if(!tracked){
            exposure=e.claimExposure("entry");if(exposure==null){discard();return;}
            plan.runtime().track(this,this);tracked=true;
        }
        var amounts=new IdentityHashMap<LivingEntity,Double>();var shots=plan.program().shots();
        for(int i=0;i<shots.size();i++){
            var shot=shots.get(i);if(age!=shot.fireTick()||!emitted.add(i))continue;
            var node=plan.gaster().geometry().nodes().get(shot.node());
            Vec3 delta=node.committedAim().subtract(node.origin()).yRot((float)Math.toRadians(shot.sweepYaw()));
            Vec3 requested=node.origin().add(delta);
            var ray=RangedLoadedBeamTrace.clip(e.actor(),node.origin(),requested,node.kind().beamWidth).trace().orElse(null);
            // A failed work/loaded query cannot produce a beam or hit.
            if(ray==null){clipped.put(i,node.origin());continue;}
            clipped.put(i,ray.end());
            var bounds=new AABB(ray.start(),ray.end()).inflate(node.kind().beamWidth*.5);
            var found=RangedNativeEntities.query(e.actor(),bounds,128);
            if(found.denial()!=RangedNativeEntities.Denial.NONE)continue;
            // This is an offensive bounded subset, never proof that space is clear.
            for(var entity:found.entities())if(entity instanceof LivingEntity target
                    &&RangedHostility.allowed(e.actor(),target,plan.gaster().geometry().originalFocus(target))
                    &&e.level().getWorldBorder().isWithinBounds(target.getBoundingBox())
                    &&RangedBeamGeometry.intersects(ray.start(),ray.end(),ray.width(),target.getBoundingBox()))
                amounts.merge(target,(double)plan.program().nativeDamage(shot),Double::sum);
        }
        // One actual native hit per enemy for same-frame overlapping nodes.
        for(var entry:amounts.entrySet())if(e.valid())e.hitExposure(exposure,entry.getKey(),Math.min(1,entry.getValue()/exposure.nativeBudget()));
        publish(age);
        if(age>=plan.program().expiresAtTick())discard();
    }
    private void publish(int age){
        var nodes=new ArrayList<RangedBlasterFrame.Node>();var shots=plan.program().shots();
        for(var node:plan.gaster().geometry().nodes()){
            int selected=-1;
            for(int i=0;i<shots.size();i++)if(shots.get(i).node()==node.index()){
                if(selected<0)selected=i;
                if(shots.get(i).fireTick()<=age)selected=i;
            }
            var shot=shots.get(selected);int first=shots.stream().filter(s->s.node()==node.index()).mapToInt(RangedGasterEmissionProgram.Shot::fireTick).min().orElseThrow();
            var phase=age<first?RangedBlasterFrame.Phase.CHARGING:
                    age>=shot.fireTick()&&age<shot.fireTick()+shot.readableTicks()&&clipped.containsKey(selected)?RangedBlasterFrame.Phase.FIRING:RangedBlasterFrame.Phase.DISSIPATING;
            nodes.add(new RangedBlasterFrame.Node(node.index(),node.kind(),node.origin(),clipped.getOrDefault(selected,node.terrainEnd()),age,first,phase));
        }
        entityData.set(FRAME,new RangedBlasterFrame(++revision,position(),nodes).encode());
    }
    record ObservedCharge(int afterTicks,Vec3 origin,Vec3 end,double width){}
    /** Actual paid preparation only. The cosmetic frame cannot issue this
     * observation and a caller-created source has no native effect lease. */
    List<ObservedCharge> observedCharges(net.minecraft.server.level.ServerPlayer observer){
        if(plan==null||observer==null||observer.level()!=level()||plan.owner()==observer||!fundedActive()||!leaseValid()
                ||!plan.capacityActive(getUUID())||!com.huntersandgates.integration.NativeHunterAccess.isValidTarget(plan.owner(),observer))return List.of();
        var result=new ArrayList<ObservedCharge>();var shots=plan.program().shots();
        int paidAge=elapsedNativePaidTicks();if(paidAge<0)return List.of();
        for(int i=0;i<shots.size();i++){
            var shot=shots.get(i);int after=shot.fireTick()-paidAge;if(after<1||after>4||emitted.contains(i))continue;
            var node=plan.gaster().geometry().nodes().get(shot.node());var delta=node.committedAim().subtract(node.origin()).yRot((float)Math.toRadians(shot.sweepYaw()));
            result.add(new ObservedCharge(after,node.origin(),node.origin().add(delta),node.kind().beamWidth));
        }
        return List.copyOf(result);
    }
    @Override public Map<UUID,Double> committedDamage(){
        if(plan==null||!fundedActive()||!leaseValid())return Map.of();var work=new HashMap<UUID,Double>();
        int paidAge=elapsedNativePaidTicks();if(paidAge<0)return Map.of();
        var shots=plan.program().shots();for(int i=0;i<shots.size();i++)if(!emitted.contains(i)&&shots.get(i).fireTick()>paidAge){
            var shot=shots.get(i);plan.gaster().geometry().originalTarget(shot.node()).ifPresent(target->work.merge(target.getUUID(),(double)plan.program().nativeDamage(shot),Double::sum));
        }
        return Map.copyOf(work);
    }
    @Override protected void cleanup(FamilyExecution e){if(plan!=null)try{plan.runtime().removed(this);}finally{plan.close();}}
    @Override public AABB getBoundingBoxForCulling(){return getBoundingBox().inflate(128);}
}
