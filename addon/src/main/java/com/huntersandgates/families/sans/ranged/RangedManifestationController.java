package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.entity.PowerEffectEntity;
import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.progression.PowerProgression;
import java.util.*;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.solocraft.api.AbilityCost;
import net.solocraft.api.HunterMana;

/** One original native paid manifestation per actual player body. No native stat
 * writes, extra regeneration, saved active flags or later-stage grants. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class RangedManifestationController extends LeasedFamilyController implements RangedCombatRuntime.PendingWork {
    private static final IdentityHashMap<ServerPlayer,RangedManifestationController> SOURCES=new IdentityHashMap<>();
    private RangedNativeAdmission.Prepared plan;
    private FamilyExecution execution;
    private RangedManifestationRules.PaidWindow window;
    private Continuation pending;
    private PowerEffectEntity aura;
    private boolean tracked,advancingInterval;
    private int lastDebitTick=-1,lastPrice,maintenancePayments;
    private long maintenanceMana;
    private RangedManifestationRules.Intensity paidIntensity;
    private final ArrayDeque<FamilyExecution.ManifestationDebit> debitHistory=new ArrayDeque<>();

    public RangedManifestationController(EntityType<? extends RangedManifestationController> type,Level level){super(type,level);}
    @Override protected void defineFamilyData(SynchedEntityData.Builder builder){}
    @Override protected boolean sustainedLifetime(){return true;}
    @Override protected boolean followsOwner(){return true;}
    static boolean canAdmit(ServerPlayer owner){
        if(owner==null||!owner.server.isSameThread())return false;
        var previous=SOURCES.get(owner);
        if(previous!=null&&previous.isRemoved()){SOURCES.remove(owner,previous);previous=null;}
        return previous==null&&SOURCES.size()<64;
    }
    public static boolean dismiss(ServerPlayer owner){
        if(owner==null||!owner.server.isSameThread())return false;
        var original=SOURCES.get(owner);if(original==null)return false;
        original.discard();return true;
    }
    @Override protected boolean initialize(FamilyExecution value){
        execution=value;plan=NativeCastCommits.rangedPlan(value);
        if(plan==null||!plan.manifestationAction()||!canAdmit(plan.owner())
                ||!plan.reserve(value.lease().nativeCastIdentity(),getUUID()))return false;
        paidIntensity=plan.manifestation().intensity();
        SOURCES.put(plan.owner(),this);setPos(plan.owner().position());return true;
    }
    @Override protected boolean validateFundedPlan(FamilyExecution value){
        return plan!=null&&SOURCES.get(plan.owner())==this&&plan.manifestationAction()&&plan.validatePending(getUUID());
    }
    private boolean retained(){
        return plan!=null&&execution!=null&&SOURCES.get(plan.owner())==this&&fundedActive()&&leaseValid()
                &&plan.capacityActive(getUUID())&&committedPlayerMana()==plan.nativePrice()
                &&plan.manifestation().currentObservation(plan.owner());
    }
    /** Reserve is read again at each effect boundary. Spending a protected
     * dodge reserve elsewhere never leaves a stale free manifestation bonus. */
    private boolean reserveCurrent(){
        if(plan==null)return false;
        var owner=plan.owner();var choices=RangedPreferencesStore.read(owner).preferences().orElse(null);
        if(choices==null||HunterMana.isFree(owner))return false;
        int emergency=HunterMana.cost(owner,AbilityCost.LOW);
        double current=HunterMana.current(owner),reserve=Math.max(choices.reserveMana(),2.0*emergency);
        return emergency>0&&Double.isFinite(current)&&Double.isFinite(reserve)&&current>=reserve;
    }
    private boolean lowActive(){return retained()&&window!=null&&window.active(getServer().getTickCount())&&reserveCurrent();}

    public record ContinuationTerms(int nativeMana,double protectedMana){}
    /** Only this exact original source can construct a one-use current native
     * workload. FamilyExecution remains the sole native debit owner. */
    public static final class Continuation {
        private final RangedManifestationController source;
        private final FamilyExecution execution;
        private final RangedPreferences choices;
        private final RangedManaPlanner.WorkQuote quote;
        private final int tick;
        private boolean consumed;
        private Continuation(RangedManifestationController source,RangedPreferences choices,RangedManaPlanner.WorkQuote quote){
            this.source=source;execution=source.execution;this.choices=choices;this.quote=quote;tick=source.getServer().getTickCount();
        }
        public ContinuationTerms consume(FamilyExecution caller,LeasedFamilyController actual){
            if(consumed||caller!=execution||actual!=source||source.pending!=this||!source.retained()
                    ||source.getServer().getTickCount()!=tick||source.lastDebitTick==tick||source.window==null)return null;
            var live=RangedPreferencesStore.read(source.plan.owner()).preferences().orElse(null);
            if(!choices.equals(live)||!quote.current(source.plan.owner(),live)||!source.window.beginPayment(tick))return null;
            consumed=true;source.pending=null;source.lastDebitTick=tick;
            return new ContinuationTerms(quote.numerical().nativeManaCost(),quote.reserveMana());
        }
        public boolean afterNativeDebitCurrent(FamilyExecution caller,LeasedFamilyController actual){
            if(!consumed||caller!=execution||actual!=source||source.lastDebitTick!=tick
                    ||source.getServer().getTickCount()!=tick||!source.retained())return false;
            var live=RangedPreferencesStore.read(source.plan.owner()).preferences().orElse(null);
            return choices.equals(live)&&quote.selectionCurrent(source.plan.owner(),live);
        }
    }
    private boolean maintain(int now){
        var owner=plan.owner();var choices=RangedPreferencesStore.read(owner).preferences().orElse(null);
        var development=RangedEarnedDevelopment.current(owner);
        var choice=RangedManifestationPlanning.choose(owner,choices,plan.runtime(),development,this).orElse(null);
        if(choice==null)return false;
        var quote=choice.resource();
        pending=new Continuation(this,choices,quote);
        var debit=execution.spendManifestation(pending);pending=null;
        if(debit==null||!window.confirmPayment(now))return false;
        paidIntensity=choice.intensity();lastPrice=debit.paidMana();maintenancePayments++;maintenanceMana+=lastPrice;
        debitHistory.addLast(debit);while(debitHistory.size()>8)debitHistory.removeFirst();
        plan.runtime().spending(quote.spending());return true;
    }
    /** An explicit native work phase, never a side effect of reading limits or
     * bonuses. The pinned server increments its native clock and emits Pre
     * before ticking any player, controller or other world entity. */
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void beforeWorldTick(ServerTickEvent.Pre event){
        for(var entry:List.copyOf(SOURCES.entrySet())){
            var source=entry.getValue();
            if(entry.getKey().server!=event.getServer()||source.pendingFunding()||source.advancingInterval)continue;
            // This owner-attached source has the same position update as its
            // ordinary entity lifecycle before its loaded lease is checked.
            if(source.plan!=null&&source.plan.owner().level()==source.level())source.setPos(source.plan.owner().position());
            if(!source.advancePaidInterval())source.discard();
        }
    }
    /** A fresh cast may join after Pre. Its ordinary entity tick initializes
     * the already-paid first interval; repeated calls cannot debit it twice. */
    private boolean advancePaidInterval(){
        if(advancingInterval||!retained()||!reserveCurrent())return false;
        advancingInterval=true;
        try{
            int elapsed=elapsedNativePaidTicks(),now=getServer().getTickCount();
            if(elapsed<0)return false;
            if(window==null){
                int entry=now-elapsed;
                if(entry<0||entry>Integer.MAX_VALUE-RangedManifestationRules.INTERVAL_TICKS)return false;
                window=new RangedManifestationRules.PaidWindow(entry);lastPrice=committedPlayerMana();
            }
            if(now>=window.dueTick()&&!maintain(now))return false;
            return lowActive();
        }finally{advancingInterval=false;}
    }
    @Override protected void serverTick(FamilyExecution value,int age){
        if(!advancePaidInterval()){discard();return;}
        if(!tracked){plan.runtime().track(this,this);tracked=true;}
        if(aura==null||aura.isRemoved()){
            var owner=plan.owner();
            aura=value.effect(PowerEffectEntity.AURA,owner.position(),owner.position().add(0,owner.getBbHeight(),0),.8f,20);
            if(aura!=null)aura.follow();
        }
    }
    /** Opaque current funded output contribution. The attack's own original
     * paid exposure is separately mandatory; this object cannot cause a hit. */
    public static final class DamageBoost {
        private final RangedManifestationController source;
        private final int tick,paidTick;
        private final double original,maximum;
        private DamageBoost(RangedManifestationController source,double original){
            this.source=source;tick=source.getServer().getTickCount();paidTick=source.window.paidTick();
            this.original=original;maximum=RangedManifestationRules.enhancedDamage(original,source.paidIntensity);
        }
        public UUID source(){return source.getUUID();}
        public int paidNativeTick(){return paidTick;}
        public double originalDamage(){return original;}
        public double maximumNativeDamage(){return maximum;}
        public boolean current(){return source.getServer()!=null&&source.getServer().isSameThread()
                &&source.getServer().getTickCount()==tick&&source.lowActive()&&source.window.paidTick()==paidTick;}
    }
    public static Optional<DamageBoost> damageBoost(LivingEntity actor,double original){
        if(!(actor instanceof ServerPlayer owner)||!owner.server.isSameThread()||!Double.isFinite(original)||original<=0||original>Float.MAX_VALUE)
            return Optional.empty();
        var source=SOURCES.get(owner);
        return source!=null&&source.lowActive()?Optional.of(new DamageBoost(source,original)):Optional.empty();
    }
    public record Observation(UUID source,int entryPaid,int continuingPayments,long continuingMana,int paidThroughNativeTick,boolean active){}
    /** Bounded read-only original receipts, no new source/payment authority. */
    public List<FamilyExecution.ManifestationDebit> continuingDebits(){return List.copyOf(debitHistory);}
    public static Optional<Observation> observe(ServerPlayer owner){
        if(owner==null||!owner.server.isSameThread())return Optional.empty();var source=SOURCES.get(owner);
        if(source==null||!source.fundedActive()||source.window==null)return Optional.empty();
        return Optional.of(new Observation(source.getUUID(),source.committedPlayerMana(),source.maintenancePayments,
                source.maintenanceMana,source.window.dueTick(),source.lowActive()));
    }
    public static Optional<RangedManifestationRules.Intensity> observedIntensity(ServerPlayer owner){
        if(owner==null||!owner.server.isSameThread())return Optional.empty();
        var source=SOURCES.get(owner);return source!=null&&source.lowActive()?Optional.of(source.paidIntensity):Optional.empty();
    }
    /** Opaque original paid source observation. It supplies neither a native
     * debit nor a cast: the requesting action still needs its own original
     * admission, exact positive payment and activation. No replacement source
     * or later intensity may satisfy this same observation. */
    public static final class ActionBenefit {
        private final RangedManifestationController source;
        private final ServerPlayer owner;
        private final int tick,paidTick;
        private final RangedManifestationRules.Intensity intensity;
        private ActionBenefit(RangedManifestationController source){
            this.source=source;owner=source.plan.owner();tick=owner.server.getTickCount();
            paidTick=source.window.paidTick();intensity=source.paidIntensity;
        }
        public RangedManifestationRules.Intensity intensity(){return intensity;}
        /** Same original interval and native tick for prepayment/activation. */
        public boolean current(ServerPlayer actor){return active(actor)&&owner.server.getTickCount()==tick
                &&source.window.paidTick()==paidTick;}
        /** A retained charge may continue across genuine paid renewals only
         * while this exact source and this exact intensity remain active. */
        public boolean active(ServerPlayer actor){return actor==owner&&owner.server.isSameThread()
                &&SOURCES.get(owner)==source&&source.plan!=null&&source.plan.owner()==owner
                &&source.paidIntensity==intensity&&source.lowActive();}
        /** Emergency spending that would retire Manifestation cannot depend
         * on its discount at the post-debit activation boundary. This reads
         * the one native bank; it does not protect or create another balance. */
        boolean survivesDebit(int amount){
            if(amount<1||!current(owner))return false;
            var choices=RangedPreferencesStore.read(owner).preferences().orElse(null);
            if(choices==null||HunterMana.isFree(owner))return false;
            int emergency=HunterMana.cost(owner,AbilityCost.LOW);
            double before=HunterMana.current(owner),after=before-amount,reserve=Math.max(choices.reserveMana(),2.0*emergency);
            return emergency>0&&Double.isFinite(before)&&Double.isFinite(after)&&Double.isFinite(reserve)
                    &&after<before&&Math.abs(before-after-amount)<1e-6&&after>=reserve;
        }
    }
    public static Optional<ActionBenefit> actionBenefit(ServerPlayer owner){
        if(owner==null||!owner.server.isSameThread())return Optional.empty();var source=SOURCES.get(owner);
        return source!=null&&source.lowActive()?Optional.of(new ActionBenefit(source)):Optional.empty();
    }
    /** Opaque source-owned sustained Medium witness, never an activation or
     * award. Completion also requires each original paid attack's real loss. */
    static final class CompletionSupport {
        private final RangedManifestationController source;
        private final com.huntersandgates.policy.JudgmentCompletion.Support history;
        private CompletionSupport(RangedManifestationController source){
            this.source=source;
            long at=source.getServer().overworld().getGameTime()-(source.getServer().getTickCount()-source.window.paidTick());
            history=new com.huntersandgates.policy.JudgmentCompletion.Support(source.getUUID(),
                    source.execution.lease().nativeCastIdentity(),at,source.lastPrice);
        }
        boolean current(ServerPlayer owner){return source.plan!=null&&source.plan.owner()==owner&&SOURCES.get(owner)==source
                &&source.lowActive()&&source.maintenancePayments>0&&source.paidIntensity==RangedManifestationRules.Intensity.MEDIUM;}
        boolean sameSource(CompletionSupport other){return other!=null&&other.source==source;}
        com.huntersandgates.policy.JudgmentCompletion.Support history(){return history;}
    }
    static CompletionSupport completionSupport(ServerPlayer owner){
        if(owner==null||!owner.server.isSameThread())return null;var source=SOURCES.get(owner);
        return source!=null&&source.lowActive()&&source.maintenancePayments>0
                &&source.paidIntensity==RangedManifestationRules.Intensity.MEDIUM?new CompletionSupport(source):null;
    }
    @Override public Map<UUID,Double> committedDamage(){return Map.of();}
    @Override public List<RangedManaForecast.Demand> manaDemands(){
        if(!retained()||window==null||lastPrice<1)return List.of();
        return List.of(new RangedManaForecast.Demand(RangedManaForecast.Channel.MANIFESTATION,lastPrice,
                Math.max(0,window.dueTick()-getServer().getTickCount()),RangedManifestationRules.INTERVAL_TICKS,5));
    }
    @Override protected void cleanup(FamilyExecution value){
        pending=null;if(window!=null)window.end();
        if(aura!=null){aura.discard();aura=null;}
        if(plan!=null){SOURCES.remove(plan.owner(),this);plan.runtime().removed(this);plan.close();}
    }
    @SubscribeEvent public static void loggedOut(PlayerEvent.PlayerLoggedOutEvent event){
        if(event.getEntity() instanceof ServerPlayer player)dismiss(player);
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){
        for(var entry:List.copyOf(SOURCES.entrySet()))if(entry.getKey().server==event.getServer())entry.getValue().discard();
    }
}
