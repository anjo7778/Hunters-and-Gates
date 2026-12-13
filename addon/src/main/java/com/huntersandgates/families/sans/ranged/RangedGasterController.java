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

/** One native paid bounded group; logical skulls never tick as entities.
 * Aim/output are committed at native entry. Missed ticks are never replayed. */
public final class RangedGasterController extends LeasedFamilyController implements RangedCombatRuntime.PendingWork {
    private static final EntityDataAccessor<CompoundTag> FRAME=SynchedEntityData.defineId(RangedGasterController.class,EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<String> APPEARANCE=SynchedEntityData.defineId(RangedGasterController.class,EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Optional<UUID>> OWNER=SynchedEntityData.defineId(RangedGasterController.class,EntityDataSerializers.OPTIONAL_UUID);
    private RangedNativeAdmission.Prepared plan;
    private FamilyExecution.Exposure exposure;
    private FamilyExecution execution;
    private RangedGasterPlanning.Prepared volley;
    private RangedGasterEmissionProgram.Program program;
    private int cycleStart,nextMaintenance=20,nextVolleyAttempt,lastDebitTick=-1;
    private boolean paused,recalling;
    private List<Vec3> stationed=List.of();
    private Continuation pending;
    private final List<FamilyExecution.GasterDebit> debitHistory=new ArrayList<>();
    public record ContinuationTerms(int nativeMana,double protectedMana,double nativeDamage){}
    /** Private-constructor, original-controller-owned one-use request. An
     * ordinary caller cannot issue a workload or choose a native debit amount. */
    public static final class Continuation {
        private final RangedGasterController source;private final FamilyExecution execution;
        private final RangedPreferences choices;private final int tick;
        private final RangedGasterPlanning.Prepared volley;
        private final RangedGasterEmissionProgram.Program program;
        private final RangedManaPlanner.WorkQuote maintenance;private boolean consumed;
        private Continuation(RangedGasterController source,RangedPreferences choices,RangedGasterPlanning.Prepared volley,
                RangedGasterEmissionProgram.Program program,RangedManaPlanner.WorkQuote maintenance){
            this.source=source;execution=source.execution;this.choices=choices;this.volley=volley;this.program=program;this.maintenance=maintenance;
            tick=source.getServer().getTickCount();
        }
        public ContinuationTerms consume(FamilyExecution caller,LeasedFamilyController actual){
            if(caller!=execution||actual!=source||source.pending!=this||!source.continuationReady()
                    ||source.getServer().getTickCount()!=tick||source.lastDebitTick==tick)return null;
            // Remove exact request and cadence before native callbacks. Failure
            // cannot replay a plan or reserve a paid damage allowance later.
            source.pending=null;source.lastDebitTick=tick;consumed=true;
            var live=RangedPreferencesStore.read(source.plan.owner()).preferences().orElse(null);
            if(!choices.equals(live)||!maintenance.current(source.plan.owner(),live)
                    ||volley!=null&&(source.paused||!volley.current(source.plan.owner(),live)))return null;
            if(volley==null&&source.elapsedNativePaidTicks()<source.nextMaintenance)return null;
            if(volley!=null&&!volley.chargeBenefitCurrent())return null;
            if(volley!=null&&(source.elapsedNativePaidTicks()-source.cycleStart<source.program.expiresAtTick()
                    ||source.elapsedNativePaidTicks()<source.nextVolleyAttempt))return null;
            double damage=0;if(program!=null)for(var shot:program.shots())damage+=program.nativeDamage(shot);
            if(!Double.isFinite(damage)||damage<0)return null;
            int price=program==null?maintenance.numerical().nativeManaCost():program.nativeEntryPrice();
            double reserve=program==null?maintenance.reserveMana():Math.max(maintenance.reserveMana(),volley.resource().reserveMana());
            return new ContinuationTerms(price,reserve,damage);
        }
        /** Exact post-debit context only. The original FamilyExecution still
         * must independently prove native spend and its exact bank delta. */
        public boolean afterNativeDebitCurrent(FamilyExecution caller,LeasedFamilyController actual){
            if(!consumed||caller!=execution||actual!=source||source.lastDebitTick!=tick||!source.continuationReady()
                    ||source.getServer().getTickCount()!=tick)return false;
            var live=RangedPreferencesStore.read(source.plan.owner()).preferences().orElse(null);
            return choices.equals(live)&&maintenance.selectionCurrent(source.plan.owner(),live)
                    &&(volley==null||volley.resource().selectionCurrent(source.plan.owner(),live)&&volley.geometry().currentObservation(source.plan.owner())
                    &&volley.chargeBenefitCurrent());
        }
    }
    /** Read-only actual debit receipts; no request or new effect authority. */
    public List<FamilyExecution.GasterDebit> continuingDebits(){return List.copyOf(debitHistory);}
    private List<LivingEntity> precedingTargetBodies(){
        var bodies=new ArrayList<LivingEntity>();if(volley==null)return List.of();
        for(int i=0;i<volley.geometry().nodes().size();i++){
            var original=volley.geometry().originalTarget(i).orElse(null);
            if(original!=null&&bodies.stream().noneMatch(body->body==original))bodies.add(original);
        }
        return List.copyOf(bodies);
    }
    private boolean continuationReady(){return execution!=null&&plan!=null&&plan.persistent()&&fundedActive()&&leaseValid()
            &&committedPlayerMana()==plan.nativePrice()&&plan.capacityActive(getUUID());}
    public boolean persistent(){return plan!=null&&plan.persistent();}
    public boolean paused(){return paused;}
    public record SelectionObservation(String formation,String firing,String type,int quantity,boolean paused){}
    /** Existing original paid volley only. No pricing, target observation,
     * new work, source identity or prediction is exposed to presentation. */
    Optional<SelectionObservation> observedSelection(net.minecraft.server.level.ServerPlayer owner){
        if(owner==null||!owner.server.isSameThread()||plan==null||plan.owner()!=owner||volley==null||program==null
                ||isRemoved()||!fundedActive()||!leaseValid()||!plan.capacityActive(getUUID())
                ||committedPlayerMana()!=plan.nativePrice())return Optional.empty();
        var nodes=volley.geometry().nodes();if(nodes.isEmpty())return Optional.empty();
        var first=nodes.getFirst().kind();String type=nodes.stream().allMatch(node->node.kind()==first)?first.name():"MIXED";
        return Optional.of(new SelectionObservation(volley.geometry().actualFormation().name(),volley.firing().name(),type,nodes.size(),paused));
    }
    boolean recall(){if(!continuationReady())return false;recalling=true;return true;}
    boolean togglePause(){if(!continuationReady())return false;paused=!paused;return true;}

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
        var development=RangedEarnedDevelopment.current(owner);
        var observed=RangedCombatObservation.captureForContinuation(owner,128,runtime.focus().orElse(null),target->owner.serverLevel().getWorldBorder().isWithinBounds(target.getBoundingBox()),Math.min(RangedCombatObservation.MAX_TARGETS,retained.blasters()),precedingTargetBodies()).orElse(null);
        if(observed==null)return Optional.empty();int emergency=net.solocraft.api.HunterMana.cost(owner,net.solocraft.api.AbilityCost.LOW);
        var next=RangedGasterPlanning.prepareRetained(owner,choices,observed,runtime.capacity(),retained,development,
                development.ordinal()>=RangedDevelopmentLimits.ADVANCED.ordinal(),runtime.manaDemands(),runtime.committedDamage(),runtime.spending(),emergency,128).plan().orElse(null);
        var maintenance=RangedManaPlanner.retainedMaintenance(owner,choices,runtime.capacity(),RangedEarnedDevelopment.limits(owner,development),retained,emergency,runtime.spending(),runtime.manaDemands(this)).quote().orElse(null);
        if(next==null||maintenance==null||!next.current(owner,choices)||!maintenance.current(owner,choices))return Optional.empty();
        return Optional.of(new RetainedPlanningObservation(retained.blasters(),next.resource().numerical().nativeManaCost(),maintenance.numerical().nativeManaCost(),before.equals(runtime.capacity().occupied())));
    }
    @Override protected boolean initialize(FamilyExecution e){
        execution=e;plan=NativeCastCommits.rangedPlan(e);
        if(plan==null||!plan.reserve(e.lease().nativeCastIdentity(),getUUID()))return false;
        if(plan.persistent()&&!plan.runtime().stagePersistent(this))return false;
        volley=plan.gaster();program=plan.program();stationed=volley.geometry().nodes().stream().map(RangedBlasterGeometryPlan.Node::origin).toList();
        entityData.set(APPEARANCE,AppearanceProfiles.snapshotForCast(e.actor()).encode());entityData.set(OWNER,Optional.of(e.actor().getUUID()));
        return true;
    }
    @Override protected boolean followsOwner(){return persistent();}
    private RangedManaPlanner.WorkQuote maintenance(RangedPreferences choices){
        var retained=plan.retainedCapacity(getUUID()).orElse(null);if(retained==null)return null;
        var d=RangedEarnedDevelopment.current(plan.owner());
        return RangedManaPlanner.retainedMaintenance(plan.owner(),choices,plan.runtime().capacity(),RangedEarnedDevelopment.limits(plan.owner(),d),retained,
                net.solocraft.api.HunterMana.cost(plan.owner(),net.solocraft.api.AbilityCost.LOW),plan.runtime().spending(),plan.runtime().manaDemands(this)).quote().orElse(null);
    }
    private boolean payMaintenance(int paidAge){
        var choices=RangedPreferencesStore.read(plan.owner()).preferences().orElse(null);if(choices==null)return false;
        var upkeep=maintenance(choices);if(upkeep==null)return false;
        pending=new Continuation(this,choices,null,null,upkeep);
        var paid=execution.spendGaster(pending);pending=null;if(paid==null)return false;
        debitHistory.add(paid);nextMaintenance=paidAge+20;return true;
    }
    private boolean nextVolley(int paidAge){
        var owner=plan.owner();var choices=RangedPreferencesStore.read(owner).preferences().orElse(null);if(choices==null)return false;
        var upkeep=maintenance(choices);var retained=plan.retainedCapacity(getUUID()).orElse(null);if(upkeep==null||retained==null)return false;
        var d=RangedEarnedDevelopment.current(owner);
        var runtime=plan.runtime();var observed=RangedCombatObservation.captureForContinuation(owner,128,runtime.focus().orElse(null),target->owner.serverLevel().getWorldBorder().isWithinBounds(target.getBoundingBox()),Math.min(RangedCombatObservation.MAX_TARGETS,retained.blasters()),precedingTargetBodies()).orElse(null);
        if(observed==null)return false;
        var placement=recalling?null:switch(choices.gaster().persistence()){
            case FOLLOW->null;case STATION->new RangedBlasterGeometryPlan.Placement(stationed,false);case PURSUE->new RangedBlasterGeometryPlan.Placement(null,true);
        };
        var prepared=RangedGasterPlanning.prepareRetained(owner,choices,observed,runtime.capacity(),retained,d,d.ordinal()>=RangedDevelopmentLimits.ADVANCED.ordinal(),
                runtime.manaDemands(),runtime.committedDamage(),runtime.spending(),net.solocraft.api.HunterMana.cost(owner,net.solocraft.api.AbilityCost.LOW),128,placement).plan().orElse(null);
        if(prepared==null)return false;var selected=RangedGasterEmissionProgram.prepare(prepared);
        pending=new Continuation(this,choices,prepared,selected,upkeep);
        var paid=execution.spendGaster(pending);pending=null;
        if(paid==null){discard();return false;}
        var allowance=paid.claimExposure(this);if(allowance==null){discard();return false;}
        debitHistory.add(paid);volley=prepared;program=selected;exposure=allowance;cycleStart=paidAge;clipped.clear();emitted.clear();
        stationed=volley.geometry().nodes().stream().map(RangedBlasterGeometryPlan.Node::origin).toList();recalling=false;
        runtime.spending(prepared.resource().spending());return true;
    }
    @Override protected boolean validateFundedPlan(FamilyExecution e){return plan!=null&&plan.validatePending(getUUID());}
    @Override protected void serverTick(FamilyExecution e,int age){
        if(plan==null||!plan.capacityActive(getUUID())||committedPlayerMana()!=plan.nativePrice()){discard();return;}
        int paidAge=elapsedNativePaidTicks();if(paidAge<0){discard();return;}
        if(program.accelerated()&&!volley.chargeBenefitActive())program=program.originalTiming(emitted);
        if(persistent()&&paidAge>=nextMaintenance&&!payMaintenance(paidAge)){discard();return;}
        age=paidAge-cycleStart;
        if(!tracked){
            exposure=e.claimExposure("entry");if(exposure==null){discard();return;}
            plan.runtime().track(this,this);tracked=true;
        }
        if(persistent()&&age>=program.expiresAtTick()&&!paused&&paidAge>=nextVolleyAttempt){
            // A due upkeep already consumed this native tick. Wait for a fresh
            // real tick, without replaying missed volleys or shortening charge.
            if(lastDebitTick!=getServer().getTickCount()){
                boolean started=nextVolley(paidAge);nextVolleyAttempt=paidAge+20;if(isRemoved())return;if(started)age=0;
            }
        }
        // Recheck the complete skull volume before publishing or firing.
        // A skipped frame never extends the native lifetime or replays damage.
        var muzzle=volley.geometry().muzzleStatus();
        if(muzzle==RangedLoadedSpace.Result.WORK_BUDGET){
            entityData.set(FRAME,new CompoundTag());
            // Refusing an unverifiable frame cannot extend a temporary
            // program's original expiry or occupied capacity.
            if(!persistent()&&age>=program.expiresAtTick())discard();
            return;
        }
        if(muzzle!=RangedLoadedSpace.Result.CLEAR){discard();return;}
        var amounts=new IdentityHashMap<LivingEntity,Double>();var shots=program.shots();
        for(int i=0;i<shots.size();i++){
            var shot=shots.get(i);if(age!=shot.fireTick()||!emitted.add(i))continue;
            var node=volley.geometry().nodes().get(shot.node());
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
                    &&RangedHostility.allowed(e.actor(),target,volley.geometry().originalFocus(target))
                    &&e.level().getWorldBorder().isWithinBounds(target.getBoundingBox())
                    &&RangedBeamGeometry.intersects(ray.start(),ray.end(),ray.width(),target.getBoundingBox()))
                amounts.merge(target,(double)program.nativeDamage(shot),Double::sum);
        }
        // One actual native hit per enemy for same-frame overlapping nodes.
        for(var entry:amounts.entrySet())if(e.valid())e.hitExposure(exposure,entry.getKey(),Math.min(1,entry.getValue()/exposure.nativeBudget()));
        publish(age);
        if(!persistent()&&age>=program.expiresAtTick())discard();
    }
    private void publish(int age){
        var nodes=new ArrayList<RangedBlasterFrame.Node>();var shots=program.shots();
        for(var node:volley.geometry().nodes()){
            int selected=-1;
            for(int i=0;i<shots.size();i++)if(shots.get(i).node()==node.index()){
                if(selected<0)selected=i;
                if(shots.get(i).fireTick()<=age)selected=i;
            }
            var shot=shots.get(selected);int first=shots.stream().filter(s->s.node()==node.index()).mapToInt(RangedGasterEmissionProgram.Shot::fireTick).min().orElseThrow();
            var phase=persistent()&&age>=program.expiresAtTick()?RangedBlasterFrame.Phase.IDLE:age<first?RangedBlasterFrame.Phase.CHARGING:
                    age>=shot.fireTick()&&age<shot.fireTick()+shot.readableTicks()&&clipped.containsKey(selected)?RangedBlasterFrame.Phase.FIRING:RangedBlasterFrame.Phase.DISSIPATING;
            nodes.add(new RangedBlasterFrame.Node(node.index(),node.kind(),node.origin(),clipped.getOrDefault(selected,node.terrainEnd()),age,first,phase));
        }
        if(nodes.stream().anyMatch(node->position().distanceToSqr(node.origin())>128*128||position().distanceToSqr(node.end())>128*128)){discard();return;}
        entityData.set(FRAME,new RangedBlasterFrame(++revision,position(),nodes,volley.geometry().fullSize()).encode());
    }
    record ObservedCharge(int afterTicks,Vec3 origin,Vec3 end,double width){}
    /** Read-only forecasts use the same slower fallback even when another
     * original entity queries this source before its own native tick. */
    private RangedGasterEmissionProgram.Program observedProgram(){
        return program!=null&&program.accelerated()&&!volley.chargeBenefitActive()?program.originalTiming(emitted):program;
    }
    /** Actual paid preparation only. The cosmetic frame cannot issue this
     * observation and a caller-created source has no native effect lease. */
    List<ObservedCharge> observedCharges(net.minecraft.server.level.ServerPlayer observer){
        if(plan==null||observer==null||observer.level()!=level()||plan.owner()==observer||!fundedActive()||!leaseValid()
                ||!plan.capacityActive(getUUID())||!com.huntersandgates.integration.NativeHunterAccess.isValidTarget(plan.owner(),observer))return List.of();
        var result=new ArrayList<ObservedCharge>();var shots=observedProgram().shots();
        int paidAge=elapsedNativePaidTicks()-cycleStart;if(paidAge<0)return List.of();
        for(int i=0;i<shots.size();i++){
            var shot=shots.get(i);int after=shot.fireTick()-paidAge;if(after<1||after>4||emitted.contains(i))continue;
            var node=volley.geometry().nodes().get(shot.node());var delta=node.committedAim().subtract(node.origin()).yRot((float)Math.toRadians(shot.sweepYaw()));
            result.add(new ObservedCharge(after,node.origin(),node.origin().add(delta),node.kind().beamWidth));
        }
        return List.copyOf(result);
    }
    @Override public List<RangedManaForecast.Demand> manaDemands(){
        if(!continuationReady())return List.of();int paidAge=elapsedNativePaidTicks();if(paidAge<0||paidAge>=1024)return List.of();
        int next=Math.max(0,nextMaintenance-paidAge);if(next>1024-paidAge)return List.of();
        int price=com.huntersandgates.progression.UncappedProgressionRules.quote(com.huntersandgates.progression.UncappedProgressionRules.Band.NOMINAL,0,0,
                plan.gaster().geometry().weightedPoints()).orElseThrow();
        return List.of(new RangedManaForecast.Demand(RangedManaForecast.Channel.BLASTER,price,next,20,1+(1024-paidAge-next)/20));
    }
    @Override public Map<UUID,Double> committedDamage(){
        if(plan==null||!fundedActive()||!leaseValid())return Map.of();var work=new HashMap<UUID,Double>();
        int paidAge=elapsedNativePaidTicks()-cycleStart;if(paidAge<0)return Map.of();
        var observed=observedProgram();var shots=observed.shots();for(int i=0;i<shots.size();i++)if(!emitted.contains(i)&&shots.get(i).fireTick()>paidAge){
            var shot=shots.get(i);volley.geometry().originalTarget(shot.node()).ifPresent(target->work.merge(target.getUUID(),(double)observed.nativeDamage(shot),Double::sum));
        }
        return Map.copyOf(work);
    }
    @Override protected void cleanup(FamilyExecution e){if(plan!=null)try{pending=null;plan.runtime().removed(this);}finally{plan.close();}}
    @Override public AABB getBoundingBoxForCulling(){return getBoundingBox().inflate(128);}
}
