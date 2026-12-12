package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.power.NativeCastCommits;
import java.util.*;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.solocraft.api.AbilityCost;
import net.solocraft.api.HunterMana;

/** Explicit finite paid awakened Eye. It widens existing unobscured warning
 * angles only: no wall/invisibility reveal, new target right or native damage,
 * identity disclosure, perfect forecast, movement, or ordinary NPC enrollment. */
public final class RangedEyeController extends LeasedFamilyController implements RangedCombatRuntime.PendingWork {
    public record ContinuationTerms(int nativeMana,double protectedMana){}
    public static final class Continuation {
        private final RangedEyeController source;private final FamilyExecution execution;
        private final RangedPreferences choices;private final RangedEyePlanning.Prepared prepared;private final int tick;private boolean consumed;
        private Continuation(RangedEyeController source,RangedPreferences choices,RangedEyePlanning.Prepared prepared){
            this.source=source;execution=source.execution;this.choices=choices;this.prepared=prepared;tick=source.getServer().getTickCount();
        }
        public ContinuationTerms consume(FamilyExecution caller,LeasedFamilyController actual){
            if(caller!=execution||actual!=source||source.pending!=this||!source.continuationReady()
                    ||source.getServer().getTickCount()!=tick||source.lastDebitTick==tick)return null;
            source.pending=null;source.lastDebitTick=tick;consumed=true;
            var live=RangedPreferencesStore.read(source.plan.owner()).preferences().orElse(null);
            if(!choices.equals(live)||!prepared.currentObservation(source.plan.owner())||!prepared.resource().current(source.plan.owner(),live)
                    ||source.serviced(tick))return null;
            return new ContinuationTerms(prepared.resource().numerical().nativeManaCost(),prepared.resource().reserveMana());
        }
        public boolean afterNativeDebitCurrent(FamilyExecution caller,LeasedFamilyController actual){
            if(!consumed||caller!=execution||actual!=source||source.lastDebitTick!=tick||!source.continuationReady()||source.getServer().getTickCount()!=tick)return false;
            var live=RangedPreferencesStore.read(source.plan.owner()).preferences().orElse(null);
            return choices.equals(live)&&prepared.currentObservation(source.plan.owner())&&prepared.resource().selectionCurrent(source.plan.owner(),live);
        }
    }
    private RangedNativeAdmission.Prepared plan;private FamilyExecution execution;private Continuation pending;
    private FamilyExecution.EyeDebit continuing;private boolean rootPaid,tracked;private int rootTick=-1,lastDebitTick=-1,lastPrice;
    private final List<FamilyExecution.EyeDebit> debits=new ArrayList<>();
    public RangedEyeController(EntityType<? extends RangedEyeController> type,Level level){super(type,level);}
    @Override protected void defineFamilyData(SynchedEntityData.Builder b){}
    @Override protected boolean followsOwner(){return true;}
    @Override protected boolean initialize(FamilyExecution e){
        execution=e;plan=NativeCastCommits.rangedPlan(e);
        if(plan==null||!plan.eyeAction()||!plan.reserve(e.lease().nativeCastIdentity(),getUUID())||!plan.runtime().stageEye(this))return false;
        return NativeCastCommits.afterCommit(e.actor(),e.lease(),receipt->{
            if(rootPaid||!fundedActive()||!leaseValid()||!plan.capacityActive(getUUID())||committedPlayerMana()!=plan.nativePrice())return;
            rootPaid=true;rootTick=lastDebitTick=getServer().getTickCount();lastPrice=plan.nativePrice();
            plan.runtime().track(this,this);tracked=true;
        });
    }
    @Override protected boolean validateFundedPlan(FamilyExecution e){return plan!=null&&plan.eyeAction()&&plan.validatePending(getUUID());}
    private boolean continuationReady(){return execution!=null&&plan!=null&&plan.eyeAction()&&plan.retained()&&rootPaid
            &&fundedActive()&&leaseValid()&&plan.capacityActive(getUUID())&&plan.runtime().awakenedEye()==this;}
    private boolean serviced(int now){return continuing!=null?continuing.supports(this,now):rootPaid&&now>=rootTick&&now-rootTick<RangedEyePlanning.INTERVAL;}
    boolean supportsOriginalOwner(net.minecraft.server.level.ServerPlayer owner){return plan!=null&&owner==plan.owner()&&continuationReady()
            &&serviced(getServer().getTickCount())&&elapsedNativePaidTicks()>=0&&elapsedNativePaidTicks()<RangedEyePlanning.LIFETIME;}
    @Override protected void serverTick(FamilyExecution e,int ignoredAge){
        if(!continuationReady()||elapsedNativePaidTicks()<0||elapsedNativePaidTicks()>=RangedEyePlanning.LIFETIME){discard();return;}
        if(!tracked){plan.runtime().track(this,this);tracked=true;}
        int now=getServer().getTickCount();if(serviced(now))return;
        var choices=RangedPreferencesStore.read(plan.owner()).preferences().orElse(null);if(choices==null||debits.size()>=128||lastDebitTick==now){discard();return;}
        var development=RangedBaselineDevelopment.fromMastery(com.huntersandgates.progression.PowerProgression.earned(plan.owner(),"sans"));
        var prepared=RangedEyePlanning.prepare(plan.owner(),choices,plan.runtime(),development,HunterMana.cost(plan.owner(),AbilityCost.LOW),this).orElse(null);
        if(prepared==null){discard();return;}
        pending=new Continuation(this,choices,prepared);var paid=execution.spendEye(pending);pending=null;
        if(paid==null){discard();return;}continuing=paid;lastPrice=paid.paidMana();debits.add(paid);plan.runtime().spending(prepared.resource().spending());
    }
    public List<FamilyExecution.EyeDebit> continuingDebits(){return List.copyOf(debits);}
    @Override public Map<UUID,Double> committedDamage(){return Map.of();}
    @Override public List<RangedManaForecast.Demand> manaDemands(){
        if(!continuationReady()||lastPrice<1)return List.of();int age=elapsedNativePaidTicks(),now=getServer().getTickCount();
        if(age<0||age>=RangedEyePlanning.LIFETIME)return List.of();int paid=continuing==null?rootTick:continuing.nativeTick();
        return List.of(new RangedManaForecast.Demand(RangedManaForecast.Channel.EYE,lastPrice,Math.max(0,paid+RangedEyePlanning.INTERVAL-now),RangedEyePlanning.INTERVAL,
                Math.max(1,(RangedEyePlanning.LIFETIME-age+RangedEyePlanning.INTERVAL-1)/RangedEyePlanning.INTERVAL)));
    }
    @Override protected void cleanup(FamilyExecution e){pending=null;if(plan!=null)try{plan.runtime().removed(this);}finally{plan.close();}}
}
