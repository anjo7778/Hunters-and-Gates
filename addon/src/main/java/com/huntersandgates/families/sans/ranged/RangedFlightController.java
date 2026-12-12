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
    public record OwnerMotionSync(int entityId,net.minecraft.world.phys.Vec3 wireVelocity,boolean nativeHurtMarkedBefore,boolean nativeHurtMarkedAfter){}
    public record MotionObservation(UUID owner,int body,int nativeTick,net.minecraft.world.phys.Vec3 position,net.minecraft.world.phys.Vec3 before,
            net.minecraft.world.phys.Vec3 desired,net.minecraft.world.phys.Vec3 actualAfter,int work,double gravity,
            boolean noGravity,boolean flying,boolean noPhysics,RangedFlightInput.Sample input,OwnerMotionSync ownerSync){}
    private MotionObservation lastMotion;
    private double neutralHeight=Double.NaN;private int neutralHeightTick=-1;
    private void clearNeutralHeight(){neutralHeight=Double.NaN;neutralHeightTick=-1;}
    private void observeNeutralHeight(net.minecraft.server.level.ServerPlayer owner,RangedFlightInput.Sample input){
        if(input.strafe()!=0||input.forward()!=0||input.jumping()||input.descending()||owner.onGround()||owner.hurtTime>0||owner.hurtMarked){
            clearNeutralHeight();return;
        }
        int now=getServer().getTickCount();double height=owner.getY();
        if(!Double.isFinite(neutralHeight)||neutralHeightTick<0||now-neutralHeightTick!=1||Math.abs(neutralHeight-height)>2)neutralHeight=height;
        neutralHeightTick=now;
    }
    double neutralHeightError(net.minecraft.server.level.ServerPlayer owner){
        if(plan==null||owner!=plan.owner()||getServer()==null||!getServer().isSameThread()||neutralHeightTick!=getServer().getTickCount()
                ||!Double.isFinite(neutralHeight)||owner.onGround()||owner.hurtTime>0||owner.hurtMarked||!continuationReady())return 0;
        double error=neutralHeight-owner.getY();return Double.isFinite(error)&&Math.abs(error)<=2?error:0;
    }
    private UUID motionSession;private RangedFlightInput.Channel motionInput;private int nextMotionState;
    private void announceMotion(boolean active){
        if(plan==null||getServer()==null||!getServer().isSameThread())return;
        var owner=plan.owner();
        if(active){
            if(!continuationReady())return;
            var session=com.huntersandgates.monarch.input.MonarchInputHost.currentMotionSession(owner).orElse(null);if(session==null)return;
            if(!session.equals(motionSession)){
                if(motionInput!=null)motionInput.close();motionSession=session;motionInput=new RangedFlightInput.Channel(session,getUUID());
            }
            int now=getServer().getTickCount();if(now<nextMotionState)return;nextMotionState=now+20;
        }
        if(motionSession!=null&&owner.connection!=null&&owner.connection.hasChannel(RangedFlightInputPacket.State.TYPE.id()))try{
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(owner,new RangedFlightInputPacket.State(motionSession,owner.getUUID(),getUUID(),level().dimension().location(),active));
        }catch(RuntimeException unavailable){
            System.getLogger(RangedFlightController.class.getName()).log(System.Logger.Level.WARNING,"Owner motion notification failed; native funding and source cleanup remain authoritative",unavailable);
        }
    }
    boolean acceptMotionInput(net.minecraft.server.level.ServerPlayer owner,RangedFlightInput.Command command){
        if(plan==null||owner!=plan.owner()||!continuationReady()||motionInput==null||!getServer().isSameThread()
                ||!getUUID().equals(command.source())||!command.session().equals(motionSession)
                ||com.huntersandgates.monarch.input.MonarchInputHost.currentMotionSession(owner).filter(command.session()::equals).isEmpty())return false;
        return motionInput.accept(command,getServer().getTickCount());
    }
    RangedFlightInput.Sample currentMotionInput(net.minecraft.server.level.ServerPlayer owner){
        return plan!=null&&owner==plan.owner()&&continuationReady()&&motionInput!=null&&motionSession!=null
                &&com.huntersandgates.monarch.input.MonarchInputHost.currentMotionSession(owner).filter(motionSession::equals).isPresent()
                ?motionInput.current(getServer().getTickCount()):RangedFlightInput.NEUTRAL;
    }

    public Optional<RangedFlightInput.Sample> currentAcceptedInput(){
        return getServer()!=null&&getServer().isSameThread()&&plan!=null?Optional.of(currentMotionInput(plan.owner())):Optional.empty();
    }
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
            rootPaid=true;rootTick=lastDebitTick=getServer().getTickCount();lastWork=plan.flight().motion().work();lastPrice=plan.nativePrice();announceMotion(true);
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
    private String retirementReason="EXTERNAL_NATIVE_LIFECYCLE";
    private void retire(String reason){retirementReason=reason;discard();}
    @Override protected void serverTick(FamilyExecution e,int ignoredAge){
        if(!continuationReady()){retire("ORIGINAL_CONTINUATION_INVALID");return;}
        announceMotion(true);
        int age=elapsedNativePaidTicks(),tick=getServer().getTickCount();
        if(age<0||age>=1024){retire("ORIGINAL_FINITE_LIFETIME");return;}
        if(!tracked){plan.runtime().track(this,this);tracked=true;}
        var owner=plan.owner();
        if(!RangedFlightPlanning.ready(owner)){retire("NATIVE_ACTION_OR_PHYSICS_LOCK");return;}
        // Preserve the existing paid evasion's four-tick physical forecast.
        // No additional levitation force may change that original trajectory.
        var previous=plan.runtime().observation().lastMovement();
        if(previous!=null&&tick>=previous.nativeTick()&&tick-previous.nativeTick()<=4){clearNeutralHeight();return;}
        if(!plan.runtime().movementAvailable()){clearNeutralHeight();return;}
        var development=RangedBaselineDevelopment.fromMastery(com.huntersandgates.progression.PowerProgression.earned(owner,"sans"));
        var input=RangedFlightPlanning.input(owner,plan.runtime());
        observeNeutralHeight(owner,input);
        var motion=RangedFlightPlanning.motion(owner,plan.runtime(),development).orElse(null);
        if(motion==null){retire("NATIVE_MOTION_UNAVAILABLE");return;}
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
            if(choices==null){retire("ORIGINAL_SETTINGS_UNAVAILABLE");return;}
            var result=RangedFlightPlanning.prepare(owner,choices,plan.runtime(),development,HunterMana.cost(owner,AbilityCost.LOW),this);
            var prepared=result.prepared().orElse(null);
            if(prepared==null){retire("REQUOTE_"+result.denial().name());return;}
            if(!pay(prepared,choices)){retire("OPAQUE_NATIVE_UPKEEP_REJECTED");return;}
            motion=prepared.motion();input=prepared.input();
        }
        if(!continuationReady()||!serviced(motion.work(),tick)||!input.equals(RangedFlightPlanning.input(owner,plan.runtime()))||!motion.before().equals(owner.getDeltaMovement())
                ||!RangedFlightPlanning.clear(owner,motion))return;
        boolean nativeHurtMarked=owner.hurtMarked;
        owner.setDeltaMovement(motion.next());
        // Synchronize the actual funded pre-travel velocity immediately.
        // Deferred hurt synchronization samples a later post-travel velocity;
        // using it for hover sends native gravity's downward step instead.
        // Do not set/clear the native hurt flag or replace real knockback.
        var packet=new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(owner);
        owner.connection.send(packet);
        int paidRemaining=20-(tick-lastDebitTick);
        boolean zero=motion.desired().equals(net.minecraft.world.phys.Vec3.ZERO)&&motion.next().equals(net.minecraft.world.phys.Vec3.ZERO);
        int rise=(int)Math.round(packet.getYa()*8000);
        boolean correction=rise>=24&&rise<=320&&packet.getYa()<owner.getGravity()
                &&motion.desired().horizontalDistanceSqr()==0&&motion.next().horizontalDistanceSqr()==0
                &&motion.desired().y>0&&motion.desired().y<=.04&&Math.abs(motion.next().y-motion.desired().y)<1e-9;
        if((zero||correction)
                &&input.strafe()==0&&input.forward()==0&&!input.jumping()&&!input.descending()&&paidRemaining>0&&motionSession!=null
                &&owner.connection.hasChannel(RangedFlightInputPacket.Support.TYPE.id()))
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(owner,new RangedFlightInputPacket.Support(motionSession,owner.getUUID(),getUUID(),level().dimension().location(),tick,Math.min(2,paidRemaining),owner.getGravity(),zero?0:rise));
        var sync=new OwnerMotionSync(packet.getId(),new net.minecraft.world.phys.Vec3(packet.getXa(),packet.getYa(),packet.getZa()),nativeHurtMarked,owner.hurtMarked);
        lastMotion=new MotionObservation(owner.getUUID(),System.identityHashCode(owner),tick,owner.position(),motion.before(),motion.desired(),owner.getDeltaMovement(),motion.work(),
                owner.getGravity(),owner.isNoGravity(),owner.getAbilities().flying,owner.noPhysics,input,sync);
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
        try{if(plan!=null)plan.runtime().flightRetired(this,retirementReason);}
        finally{
            pending=null;clearNeutralHeight();if(motionInput!=null)motionInput.close();
            try{announceMotion(false);}finally{
                if(plan!=null)try{plan.runtime().removed(this);}finally{plan.close();}
            }
        }
        // No gravity/flying/physics/fallDistance flags were owned or changed.
        // Preserve current native velocity and every other source on exit.
    }
}
