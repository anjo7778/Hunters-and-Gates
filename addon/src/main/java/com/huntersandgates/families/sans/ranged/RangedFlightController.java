package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.power.NativeCastCommits;
import java.util.*;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.solocraft.api.AbilityCost;
import net.solocraft.api.HunterMana;

/** One explicitly requested finite personal levitation source. Original
 * positive native payment precedes every service interval; no energy bank,
 * damage, teleport, flight permission or gravity/physics flag is created. */
public final class RangedFlightController extends LeasedFamilyController implements RangedCombatRuntime.PendingWork {
    public record ContinuationTerms(int nativeMana,double protectedMana,int work){}
    public record MotionObservation(UUID owner,int body,int nativeTick,net.minecraft.world.phys.Vec3 position,net.minecraft.world.phys.Vec3 before,
            net.minecraft.world.phys.Vec3 desired,net.minecraft.world.phys.Vec3 actualAfter,int work,double gravity,
            boolean noGravity,boolean flying,boolean noPhysics){}
    private MotionObservation lastMotion;
    public Optional<MotionObservation> lastMotion(){return getServer()!=null&&getServer().isSameThread()?Optional.ofNullable(lastMotion):Optional.empty();}
    boolean supportsOriginalBody(net.minecraft.server.level.ServerPlayer owner){
        if(plan==null||owner!=plan.owner()||!continuationReady()||!RangedFlightPlanning.ready(owner)||lastMotion==null)return false;
        int now=getServer().getTickCount(),age=now-lastMotion.nativeTick();
        if(age<0||age>1||!serviced(lastMotion.work(),now))return false;
        double distance=.25+Math.max(.42,lastMotion.actualAfter().length())*(age+1);
        return owner.position().distanceToSqr(lastMotion.position())<=distance*distance;
    }
    public static final class Continuation {
        private final RangedFlightController source;
        private final FamilyExecution execution;
        private final RangedPreferences choices;
        private final RangedFlightPlanning.Prepared prepared;
        private final int tick;
        private boolean consumed;
        private Continuation(RangedFlightController source,RangedPreferences choices,RangedFlightPlanning.Prepared prepared){
            this.source=source;execution=source.execution;this.choices=choices;this.prepared=prepared;tick=source.getServer().getTickCount();
        }
        public ContinuationTerms consume(FamilyExecution caller,LeasedFamilyController actual){
            if(caller!=execution||actual!=source||source.pending!=this||!source.continuationReady()
                    ||source.getServer().getTickCount()!=tick||source.lastDebitTick==tick)return null;
            source.pending=null;source.lastDebitTick=tick;consumed=true;
            var live=RangedPreferencesStore.read(source.plan.owner()).preferences().orElse(null);
            if(!choices.equals(live)||!prepared.currentObservation(source.plan.owner())||!prepared.resource().current(source.plan.owner(),live)
                    ||source.serviced(prepared.motion().work(),tick))return null;
            return new ContinuationTerms(prepared.resource().numerical().nativeManaCost(),prepared.resource().reserveMana(),prepared.motion().work());
        }
        public boolean afterNativeDebitCurrent(FamilyExecution caller,LeasedFamilyController actual){
            if(!consumed||caller!=execution||actual!=source||source.lastDebitTick!=tick||!source.continuationReady()
                    ||source.getServer().getTickCount()!=tick)return false;
            var live=RangedPreferencesStore.read(source.plan.owner()).preferences().orElse(null);
            return choices.equals(live)&&prepared.resource().selectionCurrent(source.plan.owner(),live)
                    &&prepared.currentObservation(source.plan.owner());
        }
    }
    private RangedNativeAdmission.Prepared plan;
    private FamilyExecution execution;
    private Continuation pending;
    private FamilyExecution.FlightDebit continuing;
    private boolean tracked,rootPaid;
    private int rootTick=-1,lastDebitTick=-1,lastWork,lastPrice;
    private final List<FamilyExecution.FlightDebit> debits=new ArrayList<>();
    public RangedFlightController(EntityType<? extends RangedFlightController> type,Level level){super(type,level);}
    @Override protected void defineFamilyData(SynchedEntityData.Builder b){}
    @Override protected boolean followsOwner(){return true;}
    @Override protected boolean initialize(FamilyExecution e){
        execution=e;plan=NativeCastCommits.rangedPlan(e);
        if(plan==null||!plan.flightAction()||!plan.reserve(e.lease().nativeCastIdentity(),getUUID())||!plan.runtime().stageFlight(this))return false;
        return NativeCastCommits.afterCommit(e.actor(),e.lease(),receipt->{
            if(rootPaid||!fundedActive()||!leaseValid()||!plan.capacityActive(getUUID())||committedPlayerMana()!=plan.nativePrice())return;
            rootPaid=true;rootTick=lastDebitTick=getServer().getTickCount();lastWork=plan.flight().motion().work();lastPrice=plan.nativePrice();
        });
    }
    @Override protected boolean validateFundedPlan(FamilyExecution e){return plan!=null&&plan.flightAction()&&plan.validatePending(getUUID());}
    private boolean continuationReady(){return execution!=null&&plan!=null&&plan.flightAction()&&plan.retained()
            &&rootPaid&&fundedActive()&&leaseValid()&&plan.capacityActive(getUUID())&&plan.runtime().personalFlight()==this;}
    private boolean serviced(int work,int tick){
        return continuing!=null?continuing.supports(this,work,tick):rootPaid&&tick>=rootTick&&tick-rootTick<20&&work<=lastWork;
    }
    private boolean pay(RangedFlightPlanning.Prepared prepared,RangedPreferences choices){
        if(debits.size()>=1024)return false;
        pending=new Continuation(this,choices,prepared);
        var paid=execution.spendFlight(pending);pending=null;
        if(paid==null)return false;
        continuing=paid;debits.add(paid);lastWork=prepared.motion().work();lastPrice=paid.paidMana();
        plan.runtime().spending(prepared.resource().spending());return true;
    }
    @Override protected void serverTick(FamilyExecution e,int ignoredAge){
        if(!continuationReady()){discard();return;}
        int age=elapsedNativePaidTicks(),tick=getServer().getTickCount();
        if(age<0||age>=1024){discard();return;}
        if(!tracked){plan.runtime().track(this,this);tracked=true;}
        var owner=plan.owner();
        if(!RangedFlightPlanning.ready(owner)){discard();return;}
        // Preserve the existing paid evasion's four-tick physical forecast.
        // No additional levitation force may change that original trajectory.
        var previous=plan.runtime().observation().lastMovement();
        if(previous!=null&&tick>=previous.nativeTick()&&tick-previous.nativeTick()<=4)return;
        if(!plan.runtime().movementAvailable())return;
        var development=RangedBaselineDevelopment.fromMastery(com.huntersandgates.progression.PowerProgression.earned(owner,"sans"));
        var motion=RangedFlightPlanning.motion(owner,plan.runtime(),development).orElse(null);
        if(motion==null){discard();return;}
        // A newly blocked direction never authorizes force through geometry.
        // Keep normal collisions/gravity; the paid interval still expires.
        if(!RangedFlightPlanning.clear(owner,motion))return;
        if(!serviced(motion.work(),tick)){
            // Native jump/knockback can change motion after the root debit
            // in its own tick. Never double-debit that tick, discard paid
            // custody, or supply stronger unpaid force: let native physics
            // proceed and requote actual work next tick.
            if(lastDebitTick==tick)return;
            var choices=RangedPreferencesStore.read(owner).preferences().orElse(null);
            if(choices==null){discard();return;}
            var result=RangedFlightPlanning.prepare(owner,choices,plan.runtime(),development,HunterMana.cost(owner,AbilityCost.LOW),this);
            var prepared=result.prepared().orElse(null);
            if(prepared==null||!pay(prepared,choices)){discard();return;}
            motion=prepared.motion();
        }
        if(!continuationReady()||!serviced(motion.work(),tick)||!motion.before().equals(owner.getDeltaMovement())
                ||!RangedFlightPlanning.clear(owner,motion))return;
        owner.setDeltaMovement(motion.next());owner.hurtMarked=true;
        lastMotion=new MotionObservation(owner.getUUID(),System.identityHashCode(owner),tick,owner.position(),motion.before(),motion.desired(),owner.getDeltaMovement(),motion.work(),
                owner.getGravity(),owner.isNoGravity(),owner.getAbilities().flying,owner.noPhysics);
    }
    @Override public Map<UUID,Double> committedDamage(){return Map.of();}
    @Override public List<RangedManaForecast.Demand> manaDemands(){
        if(!continuationReady()||lastPrice<1)return List.of();
        int age=elapsedNativePaidTicks(),now=getServer().getTickCount();if(age<0||age>=1024)return List.of();
        int paid=continuing==null?rootTick:continuing.nativeTick();
        return List.of(new RangedManaForecast.Demand(RangedManaForecast.Channel.FLIGHT,lastPrice,Math.max(0,paid+20-now),20,Math.max(1,(1024-age+19)/20)));
    }
    public List<FamilyExecution.FlightDebit> continuingDebits(){return List.copyOf(debits);}
    @Override protected void cleanup(FamilyExecution e){
        pending=null;
        if(plan!=null)try{plan.runtime().removed(this);}finally{plan.close();}
        // No gravity/flying/physics/fallDistance flags were owned or changed.
        // Preserve current native velocity and every other source on exit.
    }
}
