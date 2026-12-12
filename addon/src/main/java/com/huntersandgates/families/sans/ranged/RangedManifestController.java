package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.power.NativeCastCommits;
import java.util.*;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.solocraft.api.AbilityCost;
import net.solocraft.api.HunterMana;

/** Owner-only initial Manifestation. Every service interval requires a real
 * native debit. A lost claim, suppressed powers or an expired interval removes
 * all benefit immediately. No general mitigation or lasting attribute write. */
public final class RangedManifestController extends LeasedFamilyController implements RangedCombatRuntime.PendingWork {
    public record ContinuationTerms(int nativeMana,double protectedMana){}
    public static final class Continuation {
        private final RangedManifestController source;private final FamilyExecution execution;
        private final RangedPreferences choices;private final RangedManifestPlanning.Prepared prepared;private final int tick;private boolean consumed;
        private Continuation(RangedManifestController source,RangedPreferences choices,RangedManifestPlanning.Prepared prepared){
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
    private FamilyExecution.ManifestDebit continuing;private boolean rootPaid,tracked;private int intensity;private int rootTick=-1,lastDebitTick=-1,lastPrice;
    private final List<FamilyExecution.ManifestDebit> debits=new ArrayList<>();
    private final ManifestRecoveryBudget budget=new ManifestRecoveryBudget(ManifestRecoveryBudget.Resource.PLAYER_MANA);
    private int lastRecovery=-1;
    private static final StackWalker CALLER=StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);
    ManifestRecoveryBudget.Permit recovery(net.minecraft.server.level.ServerPlayer owner,int tick,double base,double room){
        if(CALLER.getCallerClass()!=RangedNativeRecovery.Scope.class||tick<=lastRecovery||continuing==null
                ||!supportsOriginalOwner(owner)||!continuing.supports(this,tick))return null;
        lastRecovery=tick;
        return budget.naturalRecovery((long)tick+1,base,room);
    }
    public RangedManifestController(EntityType<? extends RangedManifestController> type,Level level){super(type,level);}
    @Override protected void defineFamilyData(SynchedEntityData.Builder b){}
    @Override protected boolean followsOwner(){return true;}
    @Override protected boolean initialize(FamilyExecution e){
        execution=e;plan=NativeCastCommits.rangedPlan(e);
        if(plan==null||!plan.manifestAction()||!plan.reserve(e.lease().nativeCastIdentity(),getUUID())||!plan.runtime().stageManifest(this))return false;
        return NativeCastCommits.afterCommit(e.actor(),e.lease(),receipt->{
            if(rootPaid||!fundedActive()||!leaseValid()||!plan.capacityActive(getUUID())||committedPlayerMana()!=plan.nativePrice())return;
            intensity=plan.manifest().intensity();rootPaid=true;rootTick=lastDebitTick=getServer().getTickCount();lastPrice=plan.nativePrice();
            plan.runtime().track(this,this);tracked=true;
        });
    }
    @Override protected boolean validateFundedPlan(FamilyExecution e){return plan!=null&&plan.manifestAction()&&plan.validatePending(getUUID());}
    private boolean continuationReady(){return execution!=null&&plan!=null&&plan.manifestAction()&&plan.retained()&&rootPaid
            &&fundedActive()&&leaseValid()&&plan.capacityActive(getUUID())&&plan.runtime().manifestation()==this&&RangedSovereignResistance.active(plan.owner());}
    private boolean serviced(int now){return continuing!=null?continuing.supports(this,now):rootPaid&&now>=rootTick&&now-rootTick<RangedManifestPlanning.INTERVAL;}
    boolean supportsOriginalOwner(net.minecraft.server.level.ServerPlayer owner){return plan!=null&&owner==plan.owner()&&continuationReady()
            &&serviced(getServer().getTickCount())&&elapsedNativePaidTicks()>=0&&elapsedNativePaidTicks()<RangedManifestPlanning.LIFETIME;}
    @Override protected void serverTick(FamilyExecution e,int ignoredAge){
        if(!continuationReady()||elapsedNativePaidTicks()<0||elapsedNativePaidTicks()>=RangedManifestPlanning.LIFETIME){discard();return;}
        if(!tracked){plan.runtime().track(this,this);tracked=true;}
        int now=getServer().getTickCount();if(serviced(now))return;
        var choices=RangedPreferencesStore.read(plan.owner()).preferences().orElse(null);if(choices==null||debits.size()>=128||lastDebitTick==now){discard();return;}
        var development=RangedBaselineDevelopment.fromMastery(com.huntersandgates.progression.PowerProgression.earned(plan.owner(),"sans"));
        var prepared=RangedManifestPlanning.prepare(plan.owner(),choices,plan.runtime(),development,HunterMana.cost(plan.owner(),AbilityCost.LOW),this).orElse(null);
        if(prepared==null){discard();return;}
        pending=new Continuation(this,choices,prepared);var paid=execution.spendManifest(pending);pending=null;
        if(paid==null||!paid.supports(this,now)||!budget.upkeepPaid((long)now+1,paid.paidMana())){discard();return;}
        intensity=prepared.intensity();continuing=paid;lastPrice=paid.paidMana();debits.add(paid);plan.runtime().spending(prepared.resource().spending());
    }
    int paidIntensity(net.minecraft.server.level.ServerPlayer player){
        return supportsOriginalOwner(player)?intensity:0;
    }
    public List<FamilyExecution.ManifestDebit> continuingDebits(){return List.copyOf(debits);}
    @Override public Map<UUID,Double> committedDamage(){return Map.of();}
    @Override public List<RangedManaForecast.Demand> manaDemands(){
        if(!continuationReady()||lastPrice<1)return List.of();int age=elapsedNativePaidTicks(),now=getServer().getTickCount();
        if(age<0||age>=RangedManifestPlanning.LIFETIME)return List.of();int paid=continuing==null?rootTick:continuing.nativeTick();
        return List.of(new RangedManaForecast.Demand(RangedManaForecast.Channel.MANIFESTATION,lastPrice,Math.max(0,paid+RangedManifestPlanning.INTERVAL-now),RangedManifestPlanning.INTERVAL,
                Math.max(1,(RangedManifestPlanning.LIFETIME-age+RangedManifestPlanning.INTERVAL-1)/RangedManifestPlanning.INTERVAL)));
    }
    @Override protected void cleanup(FamilyExecution e){pending=null;budget.end();if(plan!=null)try{plan.runtime().removed(this);}finally{plan.close();}}
}
