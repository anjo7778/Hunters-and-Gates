package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerCombat;
import java.util.*;
import com.huntersandgates.families.sans.ranged.RangedUtilityRules.Impact;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Finite prepaid optional observation or one exact resisted release. The
 * original native cast owns payment/cooldown; there is no second observer,
 * mana pool, immunity, hidden-stat payload or control-cleanse loop. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class RangedUtilityController extends LeasedFamilyController implements RangedCombatRuntime.PendingWork {
    private static final IdentityHashMap<ServerPlayer,RangedUtilityController> EYES=new IdentityHashMap<>();
    private RangedNativeAdmission.Prepared plan;private FamilyExecution execution;
    private NativeCastCommits.Receipt paid;private ReleaseRequest publishingRelease;
    private int paidAt=-1,samples,lastSlot=-1,visible;private boolean tracked,released,threatKnown,threat;
    private double karma;private String impact="unobserved";
    private final IdentityHashMap<LivingEntity,Impact> impacts=new IdentityHashMap<>();
    private long impactOrder;
    public record Observation(UUID source,String mode,int nativePaidTick,int manaPaid,int samples,int visibleTargets,
            boolean threatKnown,boolean imminentThreat,double observedKarma,String observedImpact,boolean released,boolean active){}
    public RangedUtilityController(EntityType<? extends RangedUtilityController> type,Level level){super(type,level);}
    @Override protected void defineFamilyData(SynchedEntityData.Builder builder){}
    @Override protected boolean followsOwner(){return true;}
    static boolean canAdmitEye(ServerPlayer owner){
        if(owner==null||!owner.server.isSameThread())return false;var old=EYES.get(owner);
        if(old!=null&&old.isRemoved()){EYES.remove(owner,old);old=null;}
        return old==null&&EYES.size()<64;
    }
    public static boolean dismissEye(ServerPlayer owner){
        if(owner==null||!owner.server.isSameThread())return false;var source=EYES.get(owner);
        if(source==null)return false;source.discard();return true;
    }
    // Exact current controller identity for same-tick threat revalidation.
    // A learned skill, an old observation or a replacement never pays for it.
    static RangedUtilityController paidEyeSource(ServerPlayer owner){
        if(owner==null||!owner.server.isSameThread())return null;
        var source=EYES.get(owner);
        return source!=null&&source.active()?source:null;
    }
    public static Optional<Observation> eye(ServerPlayer owner){var source=paidEyeSource(owner);
        return source!=null?Optional.of(source.observation()):Optional.empty();}
    public Observation observation(){return new Observation(getUUID(),plan==null?"UNBOUND":plan.utility().mode().name(),paidAt,
            paid==null?0:paid.paidAmount(),samples,visible,threatKnown,threat,karma,impact,released,active());}
    private boolean active(){return plan!=null&&paid!=null&&fundedActive()&&leaseValid()&&plan.capacityActive(getUUID())
            &&committedPlayerMana()==paid.paidAmount()&&plan.utility().retained(plan.owner())
            &&getServer()!=null&&getServer().getTickCount()>=paidAt
            &&getServer().getTickCount()-paidAt<(plan.utility().mode()==RangedUtilityRules.Mode.EYE?RangedUtilityRules.EYE_TICKS:2);}
    @Override protected boolean initialize(FamilyExecution original){
        execution=original;plan=NativeCastCommits.rangedPlan(original);
        if(plan==null||!plan.utilityAction()||!plan.utility().currentObservation(plan.owner())
                ||plan.utility().mode()==RangedUtilityRules.Mode.EYE&&!canAdmitEye(plan.owner())
                ||!plan.reserve(original.lease().nativeCastIdentity(),getUUID()))return false;
        setPos(plan.owner().position());if(plan.utility().mode()==RangedUtilityRules.Mode.EYE)EYES.put(plan.owner(),this);
        return NativeCastCommits.afterCommit(original.actor(),original.lease(),receipt->{
            if(paid!=null||!fundedActive()||!leaseValid()||!plan.capacityActive(getUUID())||committedPlayerMana()!=plan.nativePrice()
                    ||!receipt.eventId().equals(original.lease().nativeCastIdentity())||receipt.borrowed()
                    ||receipt.paymentKind()!=NativeCastCommits.PaymentKind.PLAYER_MANA||receipt.paidAmount()!=plan.nativePrice())return;
            paid=receipt;paidAt=getServer().getTickCount();plan.runtime().track(this,this);tracked=true;
            if(plan.utility().mode()==RangedUtilityRules.Mode.EYE){if(EYES.get(plan.owner())==this)sample();}
            else{
                publishingRelease=new ReleaseRequest(this);
                try{released=plan.utility().release().release(publishingRelease);}finally{publishingRelease=null;}
                plan.owner().displayClientMessage(Component.literal(released?"Sovereign Break-Free released the original resisted control."
                        :"The original control changed after payment; no other effect was removed."),true);
            }
        });
    }
    @Override protected boolean validateFundedPlan(FamilyExecution original){return plan!=null&&plan.utilityAction()
            &&(plan.utility().mode()!=RangedUtilityRules.Mode.EYE||EYES.get(plan.owner())==this)&&plan.validatePending(getUUID());}
    /** Only the exact afterCommit branch can create this one-call request. */
    public static final class ReleaseRequest {
        private final RangedUtilityController original;private final int tick;
        private ReleaseRequest(RangedUtilityController original){this.original=original;tick=original.getServer().getTickCount();}
        public boolean current(ServerPlayer actor,PowerOperations.ResistedRelease control){return original.publishingRelease==this&&original.active()
                &&actor==original.plan.owner()&&actor.server.isSameThread()&&actor.server.getTickCount()==tick
                &&original.plan.utility().mode()==RangedUtilityRules.Mode.BREAK_FREE&&control==original.plan.utility().release()
                &&original.paid.actorId().equals(actor.getUUID())&&original.paid.level()==actor.level()
                &&PowerCombat.isCurrentSession(actor,original.paid.castSession());}
        public double selectedSoul(){return original.plan.utility().resource().numerical().outputRawIntelligence();}
    }
    private boolean visible(LivingEntity body){
        if(body==null||body==plan.owner()||body.isInvisible()||body.isSpectator()||!body.isAlive()||body.isRemoved()
                ||body.level()!=level()||((net.minecraft.server.level.ServerLevel)level()).getEntity(body.getUUID())!=body
                ||plan.owner().distanceToSqr(body)>RangedUtilityRules.EYE_RANGE*RangedUtilityRules.EYE_RANGE
                ||!RangedHostility.allowed(plan.owner(),body,false)||!PowerCombat.hasLoadedLineOfSight(plan.owner(),body))return false;
        var toward=body.getEyePosition().subtract(plan.owner().getEyePosition());
        return toward.lengthSqr()<1e-6||toward.normalize().dot(plan.owner().getLookAngle())>=.25;
    }
    /** Called by the original useful paid hit owner, without taking its single
     * trial-observer registration or treating numerical readouts as evidence. */
    public static void observePaidDamage(FamilyExecution.PaidDamage outcome){
        if(outcome==null||!(outcome.actor() instanceof ServerPlayer owner)||!owner.server.isSameThread())return;var source=EYES.get(owner);
        if(source==null||!source.active()||!outcome.current()||outcome.entryManaPaid()<1
                ||!RangedWorldWorkBudget.tryUse(owner,owner.getBoundingBox().minmax(outcome.originalTarget().getBoundingBox()),8+source.impacts.size()*4)
                ||!source.visible(outcome.originalTarget()))return;
        double actual=outcome.actualHealthAndAbsorptionLost(),submitted=outcome.submittedNativeDamageMaximum();
        if(!Double.isFinite(actual)||actual<=0||!Double.isFinite(submitted)||submitted<=0)return;
        source.impacts.entrySet().removeIf(e->!source.visible(e.getKey())||owner.server.getTickCount()-e.getValue().tick()>RangedUtilityRules.EYE_TICKS);
        if(!source.impacts.containsKey(outcome.originalTarget())&&source.impacts.size()>=RangedUtilityRules.VISIBLE_LIMIT)return;
        source.impacts.put(outcome.originalTarget(),new Impact(owner.server.getTickCount(),++source.impactOrder,actual,submitted));
    }
    private void sample(){
        if(!active()||plan.utility().mode()!=RangedUtilityRules.Mode.EYE||EYES.get(plan.owner())!=this)return;
        int elapsed=getServer().getTickCount()-paidAt,slot=elapsed/RangedUtilityRules.SAMPLE_INTERVAL;
        if(!RangedUtilityRules.sampleDue(elapsed,samples)||slot<=lastSlot)return;
        lastSlot=slot;samples++;visible=0;karma=0;impact="unobserved";threatKnown=false;threat=false;
        var owner=plan.owner();var query=RangedNativeEntities.query(owner,owner.getBoundingBox().inflate(RangedUtilityRules.EYE_RANGE),RangedUtilityRules.QUERY_LIMIT);
        if(query.denial()!=RangedNativeEntities.Denial.NONE||!query.complete()
                ||!RangedWorldWorkBudget.tryUse(owner,owner.getBoundingBox().inflate(RangedUtilityRules.EYE_RANGE),8+query.entities().size()*4)){
            owner.displayClientMessage(Component.literal("Awakened Eye: the current local observation is unavailable."),true);return;
        }
        var bodies=query.entities().stream().filter(LivingEntity.class::isInstance).map(LivingEntity.class::cast)
                .filter(this::visible).sorted(Comparator.comparingDouble(owner::distanceToSqr)).limit(RangedUtilityRules.VISIBLE_LIMIT).toList();
        visible=bodies.size();for(var body:bodies){
            karma+=RangedKarma.observe(owner,body).map(RangedKarma.Observation::marks).orElse(0.0);
        }
        int now=owner.server.getTickCount();
        var recent=RangedUtilityRules.lastVisible(impacts,bodies,now);
        if(recent!=null)impact=String.format(Locale.ROOT,"%.1f / %.1f (%dt ago)",
                recent.actual(),recent.submitted(),now-recent.tick());
        var incoming=RangedThreatObservation.capture(owner).snapshot().orElse(null);
        if(incoming!=null){threatKnown=true;threat=incoming.currentlyThreatened();}
        owner.displayClientMessage(Component.literal(String.format(Locale.ROOT,
                "Eye · %d seen · Karma %.1f · last paid hit %s · %s",visible,karma,impact,
                !threatKnown?"threat unknown":threat?"incoming threat":"no threat seen")),true);
    }
    @Override protected void serverTick(FamilyExecution original,int age){
        if(!active()||plan.utility().mode()==RangedUtilityRules.Mode.BREAK_FREE){discard();return;}sample();
    }
    @Override public Map<UUID,Double> committedDamage(){return Map.of();}
    @Override protected void cleanup(FamilyExecution original){
        impacts.clear();publishingRelease=null;
        if(plan!=null){EYES.remove(plan.owner(),this);try{if(tracked)plan.runtime().removed(this);}finally{plan.close();}}
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event){if(event.getEntity() instanceof ServerPlayer owner)dismissEye(owner);}
    @SubscribeEvent public static void stop(ServerStoppedEvent event){for(var entry:List.copyOf(EYES.entrySet()))if(entry.getKey().server==event.getServer())entry.getValue().discard();}
}
