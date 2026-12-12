package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.entity.PowerEffectEntity;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEvolution;
import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerCombat;
import java.util.*;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.solocraft.api.AbilityCost;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;
import net.solocraft.api.skill.HunterSkills;

/** One anchored paid Domain and one finite Gate per original body. Gate
 * waves invoke the existing learned/paid Gaster and Bone roots. They retain
 * their ordinary cooldowns, exposure, target protections and shared capacity. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class RangedAuthorityController extends LeasedFamilyController implements RangedCombatRuntime.PendingWork {
    private static final IdentityHashMap<ServerPlayer,EnumMap<RangedAuthorityRules.Mode,RangedAuthorityController>> SOURCES=new IdentityHashMap<>();
    private static final ThreadLocal<RangedAuthorityController> WAVE=new ThreadLocal<>();
    private RangedNativeAdmission.Prepared plan;
    private FamilyExecution execution;
    private RangedManifestationRules.PaidWindow window;
    private Continuation pending;
    private List<LivingEntity> paidTargets=List.of();
    private JudgmentHallFootprint<LivingEntity> paidHall;
    private boolean tracked;
    private int lastDebit=-1,lastPrice,continuations,nextWave=12,waveSequence,paidWaves;
    private long upkeepMana,waveMana;
    private final ArrayDeque<UUID> waveReceipts=new ArrayDeque<>();

    public RangedAuthorityController(EntityType<? extends RangedAuthorityController> type,Level level){super(type,level);}
    @Override protected void defineFamilyData(SynchedEntityData.Builder builder){}
    @Override protected boolean sustainedLifetime(){return true;}
    static boolean canAdmit(ServerPlayer owner,RangedAuthorityRules.Mode mode){
        if(owner==null||mode==null||!owner.server.isSameThread())return false;
        var modes=SOURCES.get(owner);var prior=modes==null?null:modes.get(mode);
        if(prior!=null&&prior.isRemoved()){modes.remove(mode,prior);prior=null;}
        return prior==null&&(modes!=null||SOURCES.size()<64);
    }
    public static boolean dismiss(ServerPlayer owner,RangedAuthorityRules.Mode mode){
        if(owner==null||mode==null||!owner.server.isSameThread())return false;
        var modes=SOURCES.get(owner);var source=modes==null?null:modes.get(mode);
        if(source==null)return false;source.discard();return true;
    }
    private boolean originalSource(){
        if(plan==null)return false;var modes=SOURCES.get(plan.owner());
        return modes!=null&&modes.get(plan.authority().mode())==this;
    }
    @Override protected boolean initialize(FamilyExecution value){
        execution=value;plan=NativeCastCommits.rangedPlan(value);
        if(plan==null||!plan.authorityAction()||!canAdmit(plan.owner(),plan.authority().mode())
                ||!plan.reserve(value.lease().nativeCastIdentity(),getUUID()))return false;
        paidTargets=plan.authority().quote().targets();paidHall=plan.authority().quote().hall();setPos(plan.authority().center());
        SOURCES.computeIfAbsent(plan.owner(),ignored->new EnumMap<>(RangedAuthorityRules.Mode.class)).put(plan.authority().mode(),this);
        return true;
    }
    @Override protected boolean validateFundedPlan(FamilyExecution value){
        // Funding rechecks this controller immediately before debit and again before activation.
        return plan!=null&&plan.authorityAction()&&originalSource()&&plan.validatePending(getUUID())
                &&plan.authority().currentTargets(plan.authority().quote());
    }
    private boolean retained(){return plan!=null&&execution!=null&&originalSource()&&fundedActive()&&leaseValid()
            &&plan.capacityActive(getUUID())&&committedPlayerMana()==plan.nativePrice()&&plan.authority().currentObservation(plan.owner());}
    private boolean reserveCurrent(){
        if(plan==null)return false;var owner=plan.owner();var choices=RangedPreferencesStore.read(owner).preferences().orElse(null);
        if(choices==null||HunterMana.isFree(owner))return false;
        int emergency=HunterMana.cost(owner,AbilityCost.LOW);double current=HunterMana.current(owner);
        return emergency>0&&Double.isFinite(current)&&current>=Math.max(choices.reserveMana(),2d*emergency);
    }
    private boolean active(){return retained()&&window!=null&&window.active(getServer().getTickCount())&&reserveCurrent();}
    public record ContinuationTerms(int nativeMana,double protectedMana){}
    public static final class Continuation {
        private final RangedAuthorityController source;
        private final FamilyExecution execution;
        private final RangedPreferences choices;
        private final RangedAuthorityPlanning.Quote quote;
        private final int tick;
        private boolean consumed;
        private Continuation(RangedAuthorityController source,RangedPreferences choices,RangedAuthorityPlanning.Quote quote){
            this.source=source;this.execution=source.execution;this.choices=choices;this.quote=quote;tick=source.getServer().getTickCount();
        }
        public ContinuationTerms consume(FamilyExecution caller,LeasedFamilyController actual){
            if(consumed||caller!=execution||actual!=source||source.pending!=this||!source.retained()
                    ||source.window==null||source.lastDebit==tick||source.getServer().getTickCount()!=tick)return null;
            var live=RangedPreferencesStore.read(source.plan.owner()).preferences().orElse(null);
            if(!choices.equals(live)||!quote.resource().current(source.plan.owner(),live)
                    ||!source.plan.authority().currentTargets(quote)||!source.window.beginPayment(tick))return null;
            consumed=true;source.pending=null;source.lastDebit=tick;
            return new ContinuationTerms(quote.resource().numerical().nativeManaCost(),quote.resource().reserveMana());
        }
        public boolean afterNativeDebitCurrent(FamilyExecution caller,LeasedFamilyController actual){
            if(!consumed||caller!=execution||actual!=source||source.lastDebit!=tick||source.getServer().getTickCount()!=tick||!source.retained())return false;
            var live=RangedPreferencesStore.read(source.plan.owner()).preferences().orElse(null);
            return choices.equals(live)&&source.plan.authority().currentTargets(quote)&&quote.resource().selectionCurrent(source.plan.owner(),live);
        }
    }
    private boolean maintain(int now){
        var owner=plan.owner();var choices=RangedPreferencesStore.read(owner).preferences().orElse(null);var area=plan.authority();
        var quote=RangedAuthorityPlanning.quote(owner,choices,plan.runtime(),RangedEarnedDevelopment.current(owner),
                area.mode(),area.center(),area.radius(),this).orElse(null);
        if(quote==null)return false;
        pending=new Continuation(this,choices,quote);var debit=execution.spendAuthority(pending);pending=null;
        if(debit==null||!window.confirmPayment(now))return false;
        paidTargets=quote.targets();paidHall=quote.hall();lastPrice=debit.paidMana();continuations++;upkeepMana+=lastPrice;
        plan.runtime().spending(quote.resource().spending());return true;
    }
    @Override protected void serverTick(FamilyExecution value,int age){
        if(!retained()||!reserveCurrent()){discard();return;}
        int elapsed=elapsedNativePaidTicks(),now=getServer().getTickCount();var area=plan.authority();
        if(elapsed<0||area.mode()==RangedAuthorityRules.Mode.GATE&&elapsed>=RangedAuthorityRules.GATE_TICKS){discard();return;}
        if(window==null){
            int entry=now-elapsed;
            if(entry<0||entry>Integer.MAX_VALUE-RangedAuthorityRules.UPKEEP_TICKS){discard();return;}
            window=new RangedManifestationRules.PaidWindow(entry);lastPrice=committedPlayerMana();
        }
        if(now>=window.dueTick()&&!maintain(now)){discard();return;}
        if(!active()){discard();return;}
        if(!tracked){plan.runtime().track(this,this);tracked=true;}
        if(elapsed%20==0)present(value,area);
        if(area.mode()==RangedAuthorityRules.Mode.GATE&&elapsed>=nextWave){nextWave=elapsed+20;gateWave();}
    }
    private void present(FamilyExecution value,RangedAuthorityPlanning.Prepared area){
        var center=area.center();
        if(area.mode()==RangedAuthorityRules.Mode.DOMAIN){
            value.effect(PowerEffectEntity.SIGIL,center.add(0,.05,0),center.add(0,.1,0),area.radius(),20);
            // Perceived original bodies only; no names, hidden identities or
            // through-wall outlines are exposed by the territory.
            for(var body:paidTargets.stream().filter(this::allows).limit(4).toList())
                value.effect(PowerEffectEntity.TETHER,center.add(0,.2,0),body.getBoundingBox().getCenter(),.06f,4);
        }else for(int i=0;i<4;i++){
            double angle=i*Math.PI/2;var at=center.add(Math.cos(angle)*3,1,Math.sin(angle)*3);
            value.effect(PowerEffectEntity.PORTAL,at,at.add(0,2.5,0),1.2f,20);
        }
    }
    private boolean allows(LivingEntity body){
        return body!=null&&active()&&paidTargets.stream().anyMatch(original->original==body)
                &&RangedAuthorityPlanning.eligible(plan.owner(),body,plan.authority().center(),plan.authority().radius());
    }
    /** Only the currently invoking exact Gate can narrow its paid child
     * plan's observation. Normal player casts keep their normal target rules. */
    public static boolean requestAllowsTarget(ServerPlayer owner,LivingEntity body){
        var source=WAVE.get();return source==null||source.plan.owner()==owner&&source.allows(body);
    }
    private void gateWave(){
        if(!active()||WAVE.get()!=null||paidWaves>=10||paidTargets.stream().noneMatch(this::allows))return;
        var owner=plan.owner();
        var destination=(waveSequence++&1)==0?RangedLegacyRoutes.Destination.GASTER_DOMINION:RangedLegacyRoutes.Destination.BONE_DOMINION;
        if(RangedNativeCooldownMigration.currentGroupRemaining(owner,destination.canonicalRoot)>0)return;
        var ability=PowerCatalog.get().abilities().values().stream()
                .filter(a->a.family().equals("sans")&&RangedLegacyRoutes.route(a.id()).filter(r->r.destination()==destination).isPresent())
                .filter(a->HunterSkills.hasLearned(owner,a.name())&&PowerEvolution.canUse(owner,a))
                .sorted(Comparator.comparing((PowerCatalog.Ability a)->!a.id().equals(destination.canonicalRoot)).thenComparing(PowerCatalog.Ability::id))
                .findFirst().orElse(null);
        if(ability==null)return;
        var watch=NativeCastCommits.observe(owner,1,()->WAVE.get()==this&&active(),receipt->{
            if(receipt.ability()==ability&&receipt.paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA&&receipt.paidAmount()>0
                    &&receipt.actorId().equals(owner.getUUID())&&!waveReceipts.contains(receipt.eventId())){
                waveReceipts.addLast(receipt.eventId());paidWaves++;waveMana+=receipt.paidAmount();
                while(waveReceipts.size()>10)waveReceipts.removeFirst();
            }
        }).orElse(null);
        if(watch==null)return;
        try{WAVE.set(this);HunterAbilityRegistry.cast(owner,ability.name());}
        finally{WAVE.remove();watch.close();}
    }
    /** The target's original gravity program still applies mass, resistance,
     * control fatigue and collision. Leaving/contesting the paid territory
     * immediately removes this single additive assist. */
    public static double gravityMultiplier(ServerPlayer owner,LivingEntity target){
        if(owner==null||!owner.server.isSameThread())return 1;
        var modes=SOURCES.get(owner);var source=modes==null?null:modes.get(RangedAuthorityRules.Mode.DOMAIN);
        double domain=source!=null&&source.allows(target)?RangedAuthorityRules.gravityMultiplier(RangedLastJudgmentQualification.earnedStage(owner).orElse(null)):1;
        return RangedManifestationRules.combinedGravity(RangedManifestationController.observedIntensity(owner).orElse(null),domain);
    }
    // Geometry may inspect a live paid source. It must never create a player session.
    static JudgmentHallFootprint<LivingEntity> existingHall(LivingEntity actor){
        if(!(actor instanceof ServerPlayer owner)||!owner.server.isSameThread())return null;
        var modes=SOURCES.get(owner);var source=modes==null?null:modes.get(RangedAuthorityRules.Mode.DOMAIN);
        if(source==null||source.paidHall==null||!source.active())return null;
        return source.paidHall.contains(owner.getX(),owner.getY(),owner.getZ())?source.paidHall:null;
    }
    public static int paidHallTier(ServerPlayer actor){
        var current=existingHall(actor);
        return current==null?0:current.intensity();
    }
    static boolean contested(LivingEntity body){
        return body instanceof ServerPlayer player&&RangedPlayerSessions.alreadyReady(player)
                &&!com.huntersandgates.platform.PowerOperations.suppressed(player)
                &&!com.huntersandgates.tournament.TournamentSuppression.limited(player)
                &&com.huntersandgates.families.sans.JudgmentNativeAccess.view(player)
                    .filter(v->v.ownsSans()&&v.soulWarden()&&v.nativeFinished()&&!v.selectionPending()).isPresent();
    }
    /** Same funded original territory; marks still require a separate useful
     * paid hit and share the target's one finite accumulation window. */
    public static double karmaMultiplier(ServerPlayer owner,LivingEntity target){
        var hall=existingHall(owner);
        if(hall==null||target==null||!hall.covers(target,target.getX(),target.getY(),target.getZ()))return 1;
        var source=SOURCES.get(owner).get(RangedAuthorityRules.Mode.DOMAIN);
        return source.allows(target)?hall.markRate(contested(target))/hall.markRate(true):1;
    }
    public record Observation(UUID source,RangedAuthorityRules.Mode mode,Vec3 anchor,int radius,int entryMana,
            int upkeepPayments,long upkeepMana,int paidWaves,long waveMana,int originalTargets,List<UUID> nativeWaveInvocations,boolean active){
        public Observation{nativeWaveInvocations=List.copyOf(nativeWaveInvocations);}
    }
    public static Optional<Observation> observe(ServerPlayer owner,RangedAuthorityRules.Mode mode){
        if(owner==null||mode==null||!owner.server.isSameThread())return Optional.empty();
        var modes=SOURCES.get(owner);var source=modes==null?null:modes.get(mode);
        if(source==null||!source.fundedActive()||source.window==null)return Optional.empty();
        return Optional.of(new Observation(source.getUUID(),mode,source.plan.authority().center(),source.plan.authority().radius(),
                source.committedPlayerMana(),source.continuations,source.upkeepMana,source.paidWaves,source.waveMana,source.paidTargets.size(),
                List.copyOf(source.waveReceipts),source.active()));
    }
    /** The original territory alone can bind a completion observation to its
     * real paid continuation and, for a Gate, its actual native child cast. */
    static final class CompletionSupport {
        private final RangedAuthorityController source;
        private final com.huntersandgates.policy.JudgmentCompletion.Support history;
        private CompletionSupport(RangedAuthorityController source){
            this.source=source;
            long at=source.getServer().overworld().getGameTime()-(source.getServer().getTickCount()-source.window.paidTick());
            history=new com.huntersandgates.policy.JudgmentCompletion.Support(source.getUUID(),
                    source.execution.lease().nativeCastIdentity(),at,source.lastPrice);
        }
        boolean current(ServerPlayer owner){return source.plan!=null&&source.plan.owner()==owner&&source.originalSource()
                &&source.active()&&source.continuations>0;}
        boolean sameSource(CompletionSupport other){return other!=null&&other.source==source;}
        com.huntersandgates.policy.JudgmentCompletion.Support history(){return history;}
    }
    static CompletionSupport completionDomain(ServerPlayer owner,LivingEntity original){
        if(owner==null||!owner.server.isSameThread())return null;var modes=SOURCES.get(owner);
        var source=modes==null?null:modes.get(RangedAuthorityRules.Mode.DOMAIN);
        return source!=null&&source.continuations>0&&source.allows(original)?new CompletionSupport(source):null;
    }
    static CompletionSupport completionGate(ServerPlayer owner,LivingEntity original,UUID child){
        if(owner==null||child==null||!owner.server.isSameThread())return null;var modes=SOURCES.get(owner);
        var source=modes==null?null:modes.get(RangedAuthorityRules.Mode.GATE);
        return source!=null&&source.continuations>0&&source.waveReceipts.contains(child)&&source.allows(original)
                ?new CompletionSupport(source):null;
    }
    @Override public Map<UUID,Double> committedDamage(){return Map.of();}
    @Override public List<RangedManaForecast.Demand> manaDemands(){
        if(!retained()||window==null||lastPrice<1)return List.of();
        boolean gate=plan.authority().mode()==RangedAuthorityRules.Mode.GATE;
        int remaining=gate?Math.max(1,(RangedAuthorityRules.GATE_TICKS-elapsedNativePaidTicks()+19)/20):5;
        return List.of(new RangedManaForecast.Demand(gate?RangedManaForecast.Channel.GATE:RangedManaForecast.Channel.DOMAIN,
                lastPrice,Math.max(0,window.dueTick()-getServer().getTickCount()),20,Math.min(10,remaining)));
    }
    @Override protected void cleanup(FamilyExecution value){
        pending=null;paidTargets=List.of();paidHall=null;if(window!=null)window.end();
        if(plan!=null){var modes=SOURCES.get(plan.owner());if(modes!=null){modes.remove(plan.authority().mode(),this);if(modes.isEmpty())SOURCES.remove(plan.owner(),modes);}
            plan.runtime().removed(this);plan.close();}
    }
    @SubscribeEvent public static void loggedOut(PlayerEvent.PlayerLoggedOutEvent event){
        if(event.getEntity() instanceof ServerPlayer player)for(var mode:RangedAuthorityRules.Mode.values())dismiss(player,mode);
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){
        for(var entry:List.copyOf(SOURCES.entrySet()))if(entry.getKey().server==event.getServer())
            for(var source:List.copyOf(entry.getValue().values()))source.discard();
    }
}
