package com.huntersandgates.power;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.families.sans.SansBlasterProfiles;
import com.huntersandgates.families.sans.SansSustainedProfiles;
import com.huntersandgates.platform.*;
import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.policy.*;
import com.huntersandgates.society.SocietyPowerAccess;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.*;
import java.util.function.*;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.solocraft.api.*;
import net.solocraft.api.skill.*;
import net.solocraft.entity.HunterEntity;

/** Exact native invocation observation and opted-in new-source admission; never a second resource ledger. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class NativeCastCommits {
    public enum PaymentKind { PLAYER_MANA, MANAGED_FATIGUE }
    /** Server-local identity evidence. Retaining this object grants no borrowing or mutation permission. */
    public static final class Receipt {
        private final UUID eventId,actorId,session;
        private final PowerHolder holder;
        private final ServerLevel level;
        private final PowerCatalog.Ability ability;
        private final String fingerprint;
        private final long tick,policyRevision;
        private final PaymentKind payment;
        private final int paid;
        private final double manaBefore,manaAfter;
        private final boolean borrowed;
        private Receipt(Frame frame){
            eventId=frame.eventId;
            actorId=frame.actor.getUUID();session=frame.session;holder=frame.holder;level=frame.level;
            ability=frame.ability;fingerprint=frame.fingerprint;tick=level.getGameTime();
            policyRevision=PowerPolicyServer.revision(level.getServer());payment=frame.payment;paid=frame.paid;
            manaBefore=frame.manaBefore;manaAfter=frame.manaAfter;
            borrowed=ability.steps().stream().anyMatch(s->s.type()==PowerCatalog.Operator.COPY&&s.text("mode","").equals("replay"));
        }
        public UUID eventId(){return eventId;} public UUID actorId(){return actorId;} public UUID castSession(){return session;}
        public PowerHolder holder(){return holder;} public ResourceKey<Level> world(){return level.dimension();}
        public ServerLevel level(){return level;} public PowerCatalog.Ability ability(){return ability;}
        public String abilityId(){return ability.id();} public String catalogueFingerprint(){return fingerprint;}
        public long tick(){return tick;} public long policyRevision(){return policyRevision;}
        public PaymentKind paymentKind(){return payment;} public int paidAmount(){return paid;} public boolean borrowed(){return borrowed;}
        /** Actual original MP snapshots for a positive PLAYER_MANA receipt; managed fatigue has no player MP. */
        public double playerManaBefore(){return manaBefore;} public double playerManaAfter(){return manaAfter;}
    }
    public interface Subscription extends AutoCloseable { @Override void close(); }
    /** Opaque current-native-invocation/controller binding; not a receipt or an old-allocation payment stamp. */
    public static final class Funding {
        private enum State { PENDING,ACTIVE,RETIRED }
        private final Frame frame;private final FamilyExecution source;private final LeasedFamilyController controller;
        private State state=State.PENDING;private boolean committed;
        private Funding(Frame frame,FamilyExecution source,LeasedFamilyController controller){this.frame=frame;this.source=source;this.controller=controller;}
        public boolean pending(){return state==State.PENDING;}
        public boolean active(){return state==State.ACTIVE&&!controller.isRemoved()&&valid(frame);}
        /** Read-only actual paid amount for this exact, completed player controller admission. */
        public int committedPlayerMana(LeasedFamilyController value){
            return controller==value&&active()&&!frame.open&&frame.payment==PaymentKind.PLAYER_MANA
                    &&frame.spent&&frame.cooldown?frame.paid:0;
        }
        /** Closing a paid source may extend only its own original native clock, even after death/revocation. */
        public void exitCooldown(LeasedFamilyController value,int ticks){
            if(controller!=value||!committed||ticks<1||ticks>2400||frame.payment!=PaymentKind.PLAYER_MANA
                    ||!(frame.actor instanceof ServerPlayer player)||!(player.level() instanceof ServerLevel level)
                    ||!level.getServer().isSameThread()||!PowerCombat.isCurrentSession(player,frame.session)
                    ||!Objects.equals(frame.holder,holder(player)))return;
            int remaining=AbilityCooldowns.remainingTicks(player,HuntersGates.ID,frame.ability.id());
            if(remaining<ticks)AbilityCooldowns.set(player,HuntersGates.ID,frame.ability.id(),ticks);
        }
        public boolean retained(LeasedFamilyController value){return controller==value&&pending()&&frame.open&&valid(frame);}
        public boolean authorizes(LivingEntity actor,PowerEngine.StepLease root){return pending()&&frame.open&&current()==frame
                &&source.actor()==actor&&source.lease()==root&&valid(frame)&&source.planningValid();}
        public void retire(LeasedFamilyController value){if(controller==value)state=State.RETIRED;}
        private boolean ready(){return retained(controller)&&controller.isAddedToLevel()&&controller.fundedPlanValid(this);}
        private boolean activate(){if(!ready())return false;state=State.ACTIVE;return controller.leaseValid()&&controller.admitFundedPresentation(this);}
        private void abort(){state=State.RETIRED;controller.discard();}
    }
    /** One original-root refinement source, funded by its own actual completed native admission. */
    public static final class ProfileFunding {
        private final Frame frame;private final PowerEngine.StepLease lease;
        private final com.huntersandgates.entity.PowerFormationEntity source;
        private final Map<String,Long> next=new HashMap<>();private boolean retired,spending;
        private ProfileFunding(Frame frame,PowerEngine.StepLease lease,com.huntersandgates.entity.PowerFormationEntity source){
            this.frame=frame;this.lease=lease;this.source=source;
            var upkeep=frame.refinement.spends().get("upkeep");
            if(upkeep!=null)next.put("upkeep",frame.level.getGameTime()+upkeep.intervalTicks());
        }
        public ServerPlayer owner(){return (ServerPlayer)frame.actor;}
        private boolean ready(){return !retired&&frame.refinement.active()&&source.isAddedToLevel()&&!source.isRemoved()
                &&lease.planningValid(frame.actor)&&frame.refinement.mayBegin(frame.actor)&&source.refinementPlanValid();}
        public boolean active(){return !retired&&!frame.open&&frame.profileCommitted&&frame.spent&&frame.cooldown&&frame.paid>0
                &&source.isAddedToLevel()&&!source.isRemoved()&&source.distanceToSqr(frame.actor)<=36
                &&frame.level.isPositionEntityTicking(source.blockPosition())&&lease.valid(frame.actor)&&valid(frame);}
        public void retire(){retired=true;}
        public boolean spend(String channel,int reservePercent,int... indices){
            var rule=frame.refinement.spends().get(channel);
            if(rule==null||indices==null||reservePercent<0||reservePercent>90||spending||!active()||HunterMana.isFree(frame.actor))return false;
            long now=frame.level.getGameTime();if(now<next.getOrDefault(channel,Long.MIN_VALUE))return false;
            double multiplier=1;var mode=frame.refinement.mode();
            if(channel.equals("volley")&&(mode==SansSustainedProfiles.Mode.ORBIT||mode==SansSustainedProfiles.Mode.LEGION)){
                if(indices.length!=4||Arrays.stream(indices).distinct().count()!=4||Arrays.stream(indices).anyMatch(i->i<0||i>=frame.blasters.size()))return false;
                multiplier=frame.blasters.priceMultiplier(indices);
            }else if(indices.length!=0)return false;
            double maximum=HunterMana.maximum(frame.actor),current=HunterMana.current(frame.actor);
            int standard=NativePercentRules.quote(maximum,rule.percent());int amount=SansBlasterProfiles.weightedPrice(standard,multiplier);
            if(amount<1||!Double.isFinite(current)||current-amount+1e-9<maximum*reservePercent/100.0)return false;
            spending=true;
            try{
                if(!NativeManaPayments.spend(frame.actor,amount))return false;
                next.put(channel,now+rule.intervalTicks());return active();
            }finally{spending=false;}
        }
    }
    private static final int MAX_DEPTH=16,MAX_WATCHES=256,MAX_SOURCE_WATCHES=8,MAX_DEFERRED=8;
    private static final ThreadLocal<Deque<Frame>> CALLS=ThreadLocal.withInitial(ArrayDeque::new);
    private static final ThreadLocal<Integer> DEPTH=ThreadLocal.withInitial(()->0);
    private static final Map<MinecraftServer,List<Watch>> WATCHES=new IdentityHashMap<>();
    private static final Map<LivingEntity,Deque<Receipt>> PAID_PROOFS=new WeakHashMap<>();
    private static final StackWalker WALKER=StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);
    private static final System.Logger LOG=System.getLogger(NativeCastCommits.class.getName());
    private static final class Frame {
        final LivingEntity actor;final ServerLevel level;final PowerCatalog.Ability ability;
        final UUID session,eventId=UUID.randomUUID();final PowerHolder holder;final Object nativeOwner;
        final NativeManaPayments.Owner manaOwner;final NativeManaPayments.Scope manaScope;
        final String fingerprint;final PaymentKind payment;
        final List<Watch> audience;
        final List<Deferred> deferred=new ArrayList<>();
        final List<ProfileAllocation> profileAllocations=new ArrayList<>();
        final SansBlasterProfiles.Quote blasters;final SansSustainedProfiles.Quote refinement;
        ProfileFunding profileFunding;
        final boolean funded,profiled;final int fixedPlayerMana;Funding funding;boolean open=true,profileCommitted;
        AbilityExecutor.AbilityContext context;boolean executing,useful,executed,spent,cooldown,managedCommitted;int paid;
        int admittedPlayerMana;boolean manaInvalid;double manaBefore=Double.NaN,manaAfter=Double.NaN;
        Frame(LivingEntity actor,PowerCatalog.Ability ability,PowerHolder holder,Object nativeOwner,PaymentKind payment){
            this.actor=actor;this.level=(ServerLevel)actor.level();this.ability=ability;this.holder=holder;
            this.nativeOwner=nativeOwner;this.payment=payment;session=PowerCombat.castSession(actor);fingerprint=PowerCatalog.fingerprint();
            manaOwner=payment==PaymentKind.PLAYER_MANA?NativeManaPayments.captureOwner(actor):null;
            manaScope=payment==PaymentKind.PLAYER_MANA?NativeManaPayments.observeInvalidity(actor,manaOwner,()->manaInvalid=true):null;
            boolean initialized=false;
            try{
            funded=FamilyModules.requiresFunding(ability);
            refinement=payment==PaymentKind.PLAYER_MANA?SansSustainedProfiles.snapshot(actor,ability):SansSustainedProfiles.local(actor);
            blasters=payment==PaymentKind.PLAYER_MANA?SansBlasterProfiles.snapshot(actor,ability,refinement):SansBlasterProfiles.local(actor,ability);
            profiled=payment==PaymentKind.PLAYER_MANA&&!funded&&(blasters.modified()||refinement.active());
            fixedPlayerMana=payment!=PaymentKind.PLAYER_MANA?-1:quotedPlayerMana(actor,ability,blasters,refinement,profiled);
            admittedPlayerMana=payment!=PaymentKind.PLAYER_MANA?-1:percentPriced(ability)||profiled?fixedPlayerMana
                    :NativeManaPayments.quote(actor,AbilityCost.valueOf(ability.cost()));
            audience=WATCHES.getOrDefault(level.getServer(),List.of()).stream()
                    .filter(w->w.live()&&w.source==actor&&w.session.equals(session)&&w.qualifies()).toList();
            initialized=true;
            }finally{if(!initialized&&manaScope!=null)manaScope.close();}
        }
    }
    private record Deferred(PowerEngine.StepLease lease,Consumer<Receipt> action) {}
    private record ProfileAllocation(PowerEngine.StepLease lease,Entity entity,Runnable committed) {}
    private static final class Watch implements Subscription {
        final LivingEntity source;final ServerLevel level;final UUID session;final PowerHolder holder;
        final long until;final BooleanSupplier qualification;final Consumer<Receipt> observer;boolean closed;
        Watch(LivingEntity source,int ticks,BooleanSupplier qualification,Consumer<Receipt> observer){
            this.source=source;level=(ServerLevel)source.level();session=PowerCombat.castSession(source);holder=holder(source);
            until=level.getGameTime()+ticks;this.qualification=qualification;this.observer=observer;
        }
        boolean live(){return !closed&&source.level()==level&&!source.isRemoved()&&source.isAlive()
                &&level.getGameTime()<until&&PowerCombat.isCurrentSession(source,session)&&Objects.equals(holder,holder(source));}
        boolean qualifies(){try{return qualification.getAsBoolean();}catch(RuntimeException error){LOG.log(System.Logger.Level.ERROR,"Native cast observation qualification failed closed",error);return false;}}
        public void close(){if(!level.getServer().isSameThread())throw new IllegalStateException("Server observation must close on its owning thread");closed=true;}
    }
    private NativeCastCommits(){}
    private static boolean owningThread(LivingEntity actor){return actor!=null&&actor.level() instanceof ServerLevel level&&level.getServer().isSameThread()&&!actor.isRemoved()&&actor.isAlive();}
    private static PowerHolder holder(LivingEntity actor){return actor instanceof ServerPlayer p?PowerHolder.player(p.getUUID()):actor instanceof HunterEntity h&&SocietyPowerAccess.isManaged(h)?SocietyPowerAccess.holder(h):null;}
    private static boolean canonical(PowerCatalog.Ability ability){return ability!=null&&PowerCatalog.get().abilities().get(ability.id())==ability;}
    private static Frame current(){return CALLS.get().peek();}
    public static SansBlasterProfiles.Quote blasterQuote(LivingEntity actor,String id){
        var frame=current();return frame!=null&&frame.actor==actor&&frame.ability.id().equals(id)&&frame.open&&valid(frame)
                ?frame.blasters:SansBlasterProfiles.local(actor,PowerCombat.operationAbility(id));
    }
    public static SansSustainedProfiles.Quote refinementQuote(LivingEntity actor,String id){
        var frame=current();return frame!=null&&frame.actor==actor&&frame.ability.id().equals(id)&&frame.open&&valid(frame)
                ?frame.refinement:SansSustainedProfiles.local(actor);
    }
    public static ProfileFunding stageRefinement(LivingEntity actor,PowerEngine.StepLease lease,com.huntersandgates.entity.PowerFormationEntity source){
        var frame=current();
        if(frame==null||frame.profileFunding!=null||!frame.refinement.active()||lease==null||lease.refinement()!=frame.refinement
                ||source==null||source.isAddedToLevel()||!frame.refinement.mayBegin(actor))return null;
        var token=new ProfileFunding(frame,lease,source);
        if(!stageProfile(actor,lease,source,()->source.refinementCommitted(token)))return null;
        frame.profileFunding=token;return token;
    }
    public static BooleanSupplier pendingProfile(LivingEntity actor,String id){
        var frame=current();return frame!=null&&frame.profiled&&frame.actor==actor&&frame.ability.id().equals(id)?()->frame.open:()->false;
    }
    public static BooleanSupplier retainedProfilePermission(LivingEntity actor,String id){
        var frame=current();return frame!=null&&frame.profiled&&frame.refinement.active()&&frame.actor==actor&&frame.ability.id().equals(id)
                ?()->frame.profileFunding!=null&&frame.profileFunding.active():()->false;
    }
    /** A new profile can allocate inert geometry during the native executor, then admit it only after actual payment and cooldown. */
    public static boolean stageProfile(LivingEntity actor,PowerEngine.StepLease lease,Entity entity,Runnable committed){
        if(lease==null||entity==null||committed==null||!lease.planningValid(actor))return false;
        if(!lease.blasters().modified()&&!lease.refinement().active())return true;
        var frame=current();
        if(frame==null||!frame.profiled||!frame.open||!frame.executing||frame.actor!=actor||lease.blasters()!=frame.blasters
                ||!valid(frame)||!lease.abilityId().equals(frame.ability.id())||frame.profileAllocations.size()>=64||entity.level()!=frame.level||entity.isRemoved())return false;
        frame.profileAllocations.add(new ProfileAllocation(lease,entity,committed));return true;
    }
    /** Observation identity only. A matching completed Receipt is still required to prove payment. */
    public static UUID currentInvocationIdentity(LivingEntity actor,String abilityId){
        var frame=current();return frame!=null&&frame.open&&frame.actor==actor&&frame.ability.id().equals(abilityId)
                &&valid(frame)?frame.eventId:null;
    }
    /** Read-only proof of this lease's own completed native player payment; never permits a new effect or spend. */
    public static boolean paidPlayerLease(ServerPlayer actor,PowerEngine.StepLease lease){
        if(actor==null||lease==null||lease.nativeCastIdentity()==null||!lease.valid(actor))return false;
        var proofs=PAID_PROOFS.get(actor);if(proofs==null)return false;
        long now=actor.serverLevel().getGameTime();
        return proofs.stream().anyMatch(r->r.eventId().equals(lease.nativeCastIdentity())&&r.abilityId().equals(lease.abilityId())
                &&r.paymentKind()==PaymentKind.PLAYER_MANA&&r.paidAmount()>0&&!r.borrowed()&&r.level()==actor.level()
                &&now>=r.tick()&&now-r.tick()<=1200&&PowerCombat.isCurrentSession(actor,r.castSession()));
    }
    /** Exact completed native mana/fatigue payment for an existing source; never authorizes a new cast. */
    public static boolean paidLease(LivingEntity actor,PowerEngine.StepLease lease){
        if(!owningThread(actor)||lease==null||lease.nativeCastIdentity()==null||!lease.valid(actor))return false;
        var proofs=PAID_PROOFS.get(actor);if(proofs==null)return false;
        var expected=actor instanceof ServerPlayer?PaymentKind.PLAYER_MANA:PaymentKind.MANAGED_FATIGUE;
        var currentHolder=holder(actor);if(currentHolder==null)return false;
        long now=actor.level().getGameTime();
        return proofs.stream().anyMatch(r->r.eventId().equals(lease.nativeCastIdentity())&&r.actorId().equals(actor.getUUID())
                &&r.abilityId().equals(lease.abilityId())&&r.ability()==PowerCatalog.get().abilities().get(lease.abilityId())
                &&r.catalogueFingerprint().equals(PowerCatalog.fingerprint())&&Objects.equals(r.holder(),currentHolder)
                &&r.paymentKind()==expected&&r.paidAmount()>0&&!r.borrowed()&&r.level()==actor.level()
                &&now>=r.tick()&&now-r.tick()<=1200&&PowerCombat.isCurrentSession(actor,r.castSession()));
    }
    /** A root funded execution never obtains an effect permission, even after its controller activates. */
    public static BooleanSupplier effectPermission(LivingEntity actor,String id,PowerCatalog.Step step){
        var ability=PowerCombat.operationAbility(id);
        if(ability!=null&&FamilyModules.requiresFunding(ability))return ()->false;
        var frame=current();
        return frame!=null&&frame.profiled&&frame.actor==actor&&frame.ability.id().equals(id)
                ?()->frame.profileCommitted&&valid(frame):()->true;
    }
    /** Must run before any engine step: mixed/multiple funded paths and non-native calls fail closed. */
    public static boolean allowsFundedExecution(LivingEntity actor,PowerCatalog.Ability ability){
        if(!FamilyModules.requiresFunding(ability))return true;
        var frame=current();return FamilyModules.fundedShape(ability)&&canonical(ability)&&frame!=null&&frame.actor==actor
                &&frame.ability==ability&&frame.open&&valid(frame)
                &&(frame.payment!=PaymentKind.PLAYER_MANA||frame.executing);
    }
    public static Funding stageFunded(FamilyExecution source,LeasedFamilyController controller){
        var frame=current();
        if(frame==null||!frame.funded||frame.funding!=null||!frame.open||source==null||controller==null
                ||!allowsFundedExecution(source.actor(),frame.ability)||!source.planningValid()
                ||source.step()!=frame.ability.steps().getFirst()||!source.abilityId().equals(frame.ability.id())
                ||!frame.ability.id().equals(PowerEngine.currentAbility(source.actor()))||controller.level()!=frame.level
                ||controller.isRemoved()||controller.isAddedToLevel()||!controller.sourceAbility().isEmpty())return null;
        return frame.funding=new Funding(frame,source,controller);
    }
    /** Only a canonical single funded handler may opt into an exact native percentage quote. */
    private static boolean percentPriced(PowerCatalog.Ability ability){
        return ability!=null&&FamilyModules.nativeManaPercent(ability)>0;
    }
    private static int exactPrice(PowerCatalog.Ability ability,LivingEntity actor,SansBlasterProfiles.Quote quote){
        int nativePrice=NativePercentRules.quote(HunterMana.maximum(actor),FamilyModules.nativeManaPercent(ability));
        return nativePrice>0?SansBlasterProfiles.weightedPrice(nativePrice,quote.entryPriceMultiplier()):nativePrice;
    }
    private static int quotedPlayerMana(LivingEntity actor,PowerCatalog.Ability ability,SansBlasterProfiles.Quote blasters,
                                       SansSustainedProfiles.Quote refinement,boolean profiled){
        return refinement.active()?refinement.admissionPercent()>0
                ?NativePercentRules.quote(HunterMana.maximum(actor),refinement.admissionPercent()):NativeManaPayments.quote(actor,AbilityCost.valueOf(ability.cost()))
                :percentPriced(ability)?exactPrice(ability,actor,blasters):profiled
                ?SansBlasterProfiles.weightedPrice(NativeManaPayments.quote(actor,AbilityCost.valueOf(ability.cost())),blasters.entryPriceMultiplier()):-1;
    }
    /** Read-only native quote for the next cast. It creates no frame, reservation, payment or entitlement. */
    public static int previewPlayerMana(ServerPlayer actor,PowerCatalog.Ability ability){
        if(actor==null||ability==null||!actor.server.isSameThread()||PowerCatalog.get().abilities().get(ability.id())!=ability)return -1;
        var refinement=SansSustainedProfiles.snapshot(actor,ability);
        var blasters=SansBlasterProfiles.snapshot(actor,ability,refinement);
        boolean profiled=!FamilyModules.requiresFunding(ability)&&(blasters.modified()||refinement.active());
        int quoted=quotedPlayerMana(actor,ability,blasters,refinement,profiled);
        return quoted<0&&!percentPriced(ability)&&!profiled?NativeManaPayments.quote(actor,AbilityCost.valueOf(ability.cost())):quoted;
    }
    public static int playerManaCost(Entity actor,NativeManaArithmetic.Quote original){
        if(!boundary("net.solocraft.api.skill.HunterAbilityRegistry"))throw new IllegalStateException("Native cost boundary required");
        var frame=current();
        if(frame==null||frame.actor!=actor)return original.amount();
        manaOwnerReady(frame);
        // Existing explicit percentage/profile pricing replaces the native band
        // quote; an irrelevant saturated band must not replace its own exact fee.
        int amount=percentPriced(frame.ability)||frame.profiled?frame.fixedPlayerMana:original.amount();
        if(!(percentPriced(frame.ability)||frame.profiled)&&!original.supported()){
            frame.manaInvalid=true;NativeManaPayments.reject(actor,original.limit());
        }
        frame.admittedPlayerMana=amount;
        return amount;
    }
    private static boolean manaOwnerReady(Frame frame){
        if(frame.payment!=PaymentKind.PLAYER_MANA)return true;
        if(!NativeManaPayments.sameOwner(frame.actor,frame.manaOwner))frame.manaInvalid=true;
        return !frame.manaInvalid;
    }
    private static boolean manaReady(Frame frame){return manaOwnerReady(frame)&&(frame.payment!=PaymentKind.PLAYER_MANA||HunterMana.isFree(frame.actor)
            ||frame.admittedPlayerMana>0&&NativeManaPayments.ready(frame.actor,frame.admittedPlayerMana));}
    private static boolean manaAdmission(Frame frame){
        if(!manaOwnerReady(frame))return false;
        if(frame.payment!=PaymentKind.PLAYER_MANA||HunterMana.isFree(frame.actor))return true;
        if(frame.admittedPlayerMana<=0){
            NativeManaPayments.reject(frame.actor,Double.isFinite(HunterMana.maximum(frame.actor))
                    ?NativeManaArithmetic.Limit.QUOTE_RANGE:NativeManaArithmetic.Limit.INVALID_INPUT);return false;
        }
        return !frame.manaInvalid&&NativeManaPayments.admissible(frame.actor,frame.admittedPlayerMana);
    }
    private static boolean exactManaReady(Frame frame){
        return !(percentPriced(frame.ability)||frame.profiled)||frame.fixedPlayerMana>0
                &&(!percentPriced(frame.ability)||frame.fixedPlayerMana==exactPrice(frame.ability,frame.actor,frame.blasters))
                &&(frame.refinement.admissionPercent()<=0||frame.fixedPlayerMana==NativePercentRules.quote(HunterMana.maximum(frame.actor),frame.refinement.admissionPercent()))
                &&com.huntersandgates.families.sans.ColossusSkillRules.affordable(HunterMana.current(frame.actor),frame.fixedPlayerMana);
    }
    private static boolean prepared(Frame frame){return frame!=null&&valid(frame)&&frame.funding!=null&&frame.funding.ready();}
    private static boolean activate(Frame frame){if(!prepared(frame)||!frame.funding.activate()){abort(frame);return false;}return true;}
    private static void abort(Frame frame){if(frame!=null&&frame.funding!=null)frame.funding.abort();}
    /** Internal exact native pre-cost boundary; ordinary contributed paths remain unchanged. */
    public static boolean playerBeforePayment(AbilityExecutor.AbilityContext context){
        if(!boundary("net.solocraft.api.skill.HunterAbilityRegistry"))throw new IllegalStateException("Native prepayment boundary required");
        var frame=current();if(frame!=null&&!manaOwnerReady(frame))return false;
        if(frame!=null&&frame.profiled)return frame.context==context&&frame.executed&&frame.useful&&context.executionModifierUsed()>0
                &&valid(frame)&&exactManaReady(frame)&&!frame.profileAllocations.isEmpty()&&(frame.profileFunding==null||frame.profileFunding.ready())
                &&frame.profileAllocations.stream().allMatch(a->a.entity.isAddedToLevel()&&!a.entity.isRemoved()&&a.lease.planningValid(frame.actor));
        if(frame==null||!frame.funded)return true;
        if(frame.context==context&&frame.executed&&frame.useful&&context.executionModifierUsed()>0
                &&context.ability().cooldownTicks()>0&&!HunterMana.isFree(frame.actor)&&exactManaReady(frame)&&prepared(frame))return true;
        abort(frame);return false;
    }
    public static boolean playerMayCooldown(AbilityExecutor.AbilityContext context){
        if(!boundary("net.solocraft.api.skill.HunterAbilityRegistry"))throw new IllegalStateException("Native cooldown boundary required");
        var frame=current();if(frame!=null&&!manaOwnerReady(frame))return false;
        if(frame!=null&&frame.profiled)return frame.context==context&&frame.spent&&frame.paid==frame.fixedPlayerMana&&valid(frame);
        if(frame==null||!frame.funded)return true;
        if(frame.context==context&&frame.spent&&valid(frame)&&frame.funding!=null&&frame.funding.active()
                &&frame.funding.controller.leaseValid())return true;
        abort(frame);return false;
    }
    public static int playerCooldownTicks(AbilityExecutor.AbilityContext context,Entity actor,String namespace,String path,int ticks){
        if(!boundary("net.solocraft.api.skill.HunterAbilityRegistry"))throw new IllegalStateException("Native cooldown boundary required");
        var frame=current();if(frame==null||frame.actor!=actor||frame.context!=context||!namespace.equals(HuntersGates.ID)
                ||!path.equals(frame.ability.id())||frame.refinement.minimumCooldownTicks()==0)return ticks;
        return Math.max(Math.max(ticks,frame.refinement.minimumCooldownTicks()),AbilityCooldowns.remainingTicks(actor,namespace,path));
    }
    public static boolean funded(PowerCatalog.Ability ability){return FamilyModules.requiresFunding(ability);}
    public static boolean managedBeforePayment(HunterEntity actor,PowerCatalog.Ability ability,Object owner){
        if(!boundary("com.huntersandgates.society.NativeSocietyPowerBridge"))throw new IllegalStateException("Native managed prepayment boundary required");
        var frame=current();if(!funded(ability))return true;
        if(frame!=null&&frame.actor==actor&&frame.ability==ability&&frame.nativeOwner==owner&&prepared(frame))return true;
        abort(frame);return false;
    }
    public static boolean managedFundedPaid(HunterEntity actor,PowerCatalog.Ability ability,Object owner,int actualPaid){
        if(!boundary("com.huntersandgates.society.NativeSocietyPowerBridge"))throw new IllegalStateException("Native managed payment boundary required");
        var frame=current();if(!funded(ability))return true;
        if(frame==null||frame.actor!=actor||frame.ability!=ability||frame.nativeOwner!=owner||actualPaid<=0){abort(frame);return false;}
        frame.spent=true;frame.paid=actualPaid;return activate(frame);
    }
    // Mixin hooks are merged into the native registry. No other Java caller can open/advance an issuer scope.
    private static boolean boundary(String owner){return WALKER.walk(s->s.map(StackWalker.StackFrame::getDeclaringClass)
            .dropWhile(c->c==NativeCastCommits.class).findFirst().map(c->c.getName().equals(owner)).orElse(false));}
    private static boolean valid(Frame frame){return !frame.manaInvalid&&manaOwnerReady(frame)&&owningThread(frame.actor)&&frame.actor.level()==frame.level&&canonical(frame.ability)
            &&Objects.equals(frame.fingerprint,PowerCatalog.fingerprint())&&PowerCombat.isCurrentSession(frame.actor,frame.session)
            &&Objects.equals(frame.holder,holder(frame.actor))&&PowerCombat.canUseAbility(frame.actor,frame.ability.id())
            &&frame.blasters.eligible(frame.actor)&&frame.refinement.eligible(frame.actor)
            &&PowerCombat.eligible(frame.actor,PowerFamily.fromId(frame.ability.family()).orElse(null))
            &&(!(frame.actor instanceof ServerPlayer)||HunterSkills.hasLearned(frame.actor,frame.ability.name()))
            &&!PowerOperations.suppressed(frame.actor)&&PowerEvolution.canUse(frame.actor,frame.ability);}

    /** Diagnostic subscription only; does not establish a paid/qualified Copy observation. */
    public static Optional<Subscription> observe(LivingEntity source,int ticks,Consumer<Receipt> observer){
        return observe(source,ticks,()->true,observer);
    }
    /** The pure guard must verify the shared owner's paid watch, both identities, loaded range/LOS and target policy.
     * It qualifies native entry and commit delivery; false at entry cannot be repaired by an execution callback. */
    public static Optional<Subscription> observe(LivingEntity source,int ticks,BooleanSupplier qualification,Consumer<Receipt> observer){
        if(!owningThread(source)||ticks<1||ticks>200||qualification==null||observer==null||holder(source)==null)return Optional.empty();
        var watches=WATCHES.computeIfAbsent(source.getServer(),key->new ArrayList<>());watches.removeIf(w->!w.live());
        if(watches.size()>=MAX_WATCHES||watches.stream().filter(w->w.source==source).count()>=MAX_SOURCE_WATCHES)return Optional.empty();
        var watch=new Watch(source,ticks,qualification,observer);watches.add(watch);return Optional.of(watch);
    }
    /** Stage only during the same real native execution; no work runs until its original useful action is paid and committed. */
    public static boolean afterCommit(LivingEntity actor,PowerEngine.StepLease lease,Consumer<Receipt> action){
        var frame=current();
        if(frame==null||frame.actor!=actor||lease==null||action==null||!valid(frame)||!lease.valid(actor)
                ||!frame.ability.id().equals(PowerEngine.currentAbility(actor))
                ||!frame.ability.id().equals(lease.abilityId())||frame.ability.steps().stream().noneMatch(s->s==lease.step())
                ||frame.deferred.size()>=MAX_DEFERRED||frame.payment==PaymentKind.PLAYER_MANA&&!frame.executing)return false;
        frame.deferred.add(new Deferred(lease,action));return true;
    }
    /** Internal pinned native wrapper, not a callable cast/mint API. */
    public static boolean playerCast(Entity actor,String name,Operation<Boolean> original){
        if(!boundary("net.solocraft.api.skill.HunterAbilityRegistry"))throw new IllegalStateException("Native cast boundary required");
        NativeManaPayments.observeOpenOwners(actor);
        int depth=DEPTH.get();DEPTH.set(depth+1);
        try{
        var nativeAbility=HunterAbilityRegistry.byName(name).orElse(null);
        var ability=nativeAbility==null?null:PowerCatalog.get().abilities().get(nativeAbility.id().getPath());
        if(nativeAbility!=null&&nativeAbility.id().getNamespace().equals(HuntersGates.ID)&&percentPriced(ability)){
            if(!(actor instanceof ServerPlayer player)||!owningThread(player)||!PowerEvolution.canUse(player,ability)
                    ||HunterMana.isFree(player))return false;
        }
        Frame frame=actor instanceof ServerPlayer player&&owningThread(player)&&nativeAbility!=null
                &&nativeAbility.id().getNamespace().equals(HuntersGates.ID)&&canonical(ability)&&holder(player)!=null
                &&depth<MAX_DEPTH?new Frame(player,ability,holder(player),null,PaymentKind.PLAYER_MANA):null;
        // Even an unsupported/refused nested cast must hide its parent's context.
        if(frame==null){var hidden=CALLS.get();CALLS.set(new ArrayDeque<>());try{return original.call(actor,name);}finally{CALLS.set(hidden);}}
        try{
        // A numeric refusal is handled: native dispatch must not reinterpret the
        // registered ability as an unknown name and enter a fallback producer.
        if(!manaAdmission(frame))return true;
        if(!frame.blasters.eligible(frame.actor)||!frame.refinement.mayBegin(frame.actor)||frame.profiled&&HunterMana.isFree(frame.actor)||!exactManaReady(frame))return false;
        return invoke(frame,()->original.call(actor,name));
        }finally{frame.manaScope.close();}
        }finally{if(depth==0)DEPTH.remove();else DEPTH.set(depth);}
    }
    static void execute(AbilityExecutor.AbilityContext context,PowerCatalog.Ability ability,Runnable original){
        var frame=current();
        boolean matches=frame!=null&&frame.actor==context.player()&&frame.ability==ability&&frame.context==null
                &&HunterAbilityRegistry.byName(ability.name()).orElse(null)==context.ability();
        if(!matches){original.run();return;}
        frame.context=context;
        if(!manaReady(frame)){context.noEffect();return;}
        frame.executing=true;
        try{original.run();frame.executed=context.executionModifierUsed()>0;}finally{frame.executing=false;}
    }
    static void useful(AbilityExecutor.AbilityContext context,PowerCatalog.Ability ability,boolean useful){
        var frame=current();if(frame!=null&&frame.context==context&&frame.ability==ability&&frame.executing)frame.useful=useful;
    }
    public static boolean playerSpend(AbilityExecutor.AbilityContext context,Entity actor,int amount,BooleanSupplier original){
        if(!boundary("net.solocraft.api.skill.HunterAbilityRegistry"))throw new IllegalStateException("Native spend boundary required");
        var frame=current();
        if(frame==null||frame.actor!=actor||frame.context!=context)return original.getAsBoolean();
        if(!manaOwnerReady(frame))return false;
        if(frame.manaInvalid||amount!=frame.admittedPlayerMana){
            frame.manaInvalid=true;NativeManaPayments.reject(actor,NativeManaArithmetic.Limit.QUOTE_CHANGED);return false;
        }
        var payment=NativeManaPayments.payment(actor,amount,original);
        if(payment.paid()){frame.manaBefore=payment.before();frame.manaAfter=payment.after();}
        playerSpent(context,amount,payment.paid());
        return payment.paid();
    }
    private static void playerSpent(AbilityExecutor.AbilityContext context,int amount,boolean success){
        if(!boundary("net.solocraft.api.skill.HunterAbilityRegistry"))throw new IllegalStateException("Native spend boundary required");
        var frame=current();if(frame!=null&&frame.context==context&&frame.executed&&amount>0&&!HunterMana.isFree(frame.actor)){
            frame.spent=success;frame.paid=amount;
            if(frame.funded){if(success&&(!percentPriced(frame.ability)||amount==frame.fixedPlayerMana))activate(frame);else abort(frame);}
        }
    }
    public static void playerCooldown(AbilityExecutor.AbilityContext context,String namespace,String path,int ticks){
        if(!boundary("net.solocraft.api.skill.HunterAbilityRegistry"))throw new IllegalStateException("Native cooldown boundary required");
        // Observe the actual native call's duration, not a catalogue/base-duration equality:
        // the native source or another native modifier may legitimately change it.
        var frame=current();if(frame!=null&&frame.context==context&&ticks>0
                &&HunterAbilityRegistry.byName(frame.ability.name()).orElse(null)==context.ability()
                &&namespace.equals(HuntersGates.ID)&&path.equals(frame.ability.id())
                &&AbilityCooldowns.remainingTicks(frame.actor,namespace,path)>0)frame.cooldown=true;
    }
    /** Native society bridge only; its existing CASTING lock remains the sole reentrancy owner. */
    public static boolean managedCast(HunterEntity actor,PowerCatalog.Ability ability,Object nativeOwner,BooleanSupplier original){
        if(!boundary("com.huntersandgates.society.NativeSocietyPowerBridge"))throw new IllegalStateException("Native managed boundary required");
        int depth=DEPTH.get();DEPTH.set(depth+1);
        try{
            if(!owningThread(actor)||!canonical(ability)||holder(actor)==null||nativeOwner==null||depth>=MAX_DEPTH){
                var hidden=CALLS.get();CALLS.set(new ArrayDeque<>());try{return original.getAsBoolean();}finally{CALLS.set(hidden);}
            }
            return invoke(new Frame(actor,ability,holder(actor),nativeOwner,PaymentKind.MANAGED_FATIGUE),original);
        }finally{if(depth==0)DEPTH.remove();else DEPTH.set(depth);}
    }
    public static void managedCommitted(HunterEntity actor,PowerCatalog.Ability ability,Object nativeOwner,int actualPaid){
        if(!boundary("com.huntersandgates.society.NativeSocietyPowerBridge"))throw new IllegalStateException("Native managed commit boundary required");
        var frame=current();if(frame!=null&&frame.actor==actor&&frame.ability==ability&&frame.nativeOwner==nativeOwner&&actualPaid>0){
            frame.managedCommitted=true;frame.paid=actualPaid;
        }
    }
    private static boolean invoke(Frame frame,BooleanSupplier original){
        var stack=CALLS.get();stack.push(frame);boolean result=false,returned=false;
        try{result=original.getAsBoolean();returned=true;}finally{
            frame.open=false;
            frame.profileCommitted=frame.profiled&&returned&&result&&frame.executed&&frame.useful&&frame.spent&&frame.cooldown
                    &&frame.paid==frame.fixedPlayerMana&&valid(frame)&&!frame.profileAllocations.isEmpty()&&(frame.profileFunding==null||frame.profileFunding.ready())
                    &&frame.profileAllocations.stream().allMatch(a->a.entity.isAddedToLevel()&&!a.entity.isRemoved()&&a.lease.planningValid(frame.actor));
            if(frame.profiled&&!frame.profileCommitted)for(var allocation:frame.profileAllocations)allocation.entity.discard();
            if(frame.funded&&!(returned&&result&&frame.funding!=null&&frame.funding.active()&&valid(frame)
                    &&(frame.payment==PaymentKind.PLAYER_MANA?frame.spent&&frame.cooldown:frame.managedCommitted)))abort(frame);
            if(stack.peek()!=frame){stack.clear();throw new IllegalStateException("Native cast scopes closed out of order");}stack.pop();if(stack.isEmpty())CALLS.remove();}
        if(result&&valid(frame)&&(!frame.funded||frame.funding!=null&&frame.funding.active())&&(frame.payment==PaymentKind.PLAYER_MANA
                ?frame.context!=null&&frame.executed&&frame.useful&&frame.context.executionModifierUsed()>0&&frame.spent&&frame.cooldown
                :frame.managedCommitted)){
            if(frame.funding!=null)frame.funding.committed=true;
            deliver(frame);
            if(frame.profileCommitted)for(var allocation:frame.profileAllocations)if(allocation.lease.valid(frame.actor)&&!allocation.entity.isRemoved())allocation.committed.run();
            // Staging an inert funded/profile body is not a laboratory experiment.
            // The exact original actor/ability records it once, only after paid commit.
            if(valid(frame)&&(frame.profileCommitted||frame.funded&&frame.funding!=null&&frame.funding.active()))
                com.huntersandgates.citylife.TrainingService.executed(frame.actor,frame.ability);
            // Funded plans produce no cast cosmetics before payment. Commit
            // observers still run first, before any optional feedback callback.
            if(frame.funded&&valid(frame)&&frame.funding!=null&&frame.funding.active()){
                if(!frame.ability.family().equals("sans"))FamilySounds.cast(frame.actor,frame.ability.family());
                FamilyModules.afterExecution(frame.actor,frame.ability);
            }
        }
        return result;
    }
    private static void deliver(Frame frame){
        // Audience was fixed at native entry, before even the useful execution.
        // Neither damage callbacks nor deferred work can arm a retroactive witness.
        var receipt=new Receipt(frame);
        boolean managedProof=frame.payment==PaymentKind.MANAGED_FATIGUE
                &&com.huntersandgates.evolution.EvolutionPolicyServer.supernaturalEnabled(frame.level.getServer())
                &&(PAID_PROOFS.containsKey(frame.actor)||PAID_PROOFS.keySet().stream().filter(a->!(a instanceof ServerPlayer)).count()<256);
        if((frame.payment==PaymentKind.PLAYER_MANA||managedProof)&&frame.paid>0){
            var proofs=PAID_PROOFS.computeIfAbsent(frame.actor,k->new ArrayDeque<>());
            proofs.removeIf(r->r.level()!=frame.level||frame.level.getGameTime()-r.tick()>1200);
            while(proofs.size()>=32)proofs.removeFirst();proofs.addLast(receipt);
        }
        // A later real paid family expression ends only the old concealment.
        // Rejected input, direct helpers and unpaid/creative executions cannot do so.
        if(frame.paid>0&&!com.huntersandgates.evolution.combat.ManaConcealmentRuntime.technique(frame.ability.id()))
            PowerRuntime.interruptManaVeil(frame.actor);
        // Fix qualifications at the commit boundary, before any observer or deferred
        // callback can move a character or recursively enter another native cast.
        var qualified=frame.audience.stream().filter(w->w.live()&&w.qualifies()).toList();
        for(var watch:qualified)if(valid(frame)&&watch.live()&&watch.qualifies())notify(watch.observer,receipt);
        for(var deferred:frame.deferred)if(valid(frame)&&deferred.lease().valid(frame.actor))notify(deferred.action(),receipt);
    }
    private static void notify(Consumer<Receipt> action,Receipt receipt){try{action.accept(receipt);}catch(RuntimeException error){LOG.log(System.Logger.Level.ERROR,"Native cast observer failed after commit",error);}}
    @SubscribeEvent public static void tick(ServerTickEvent.Post event){
        var watches=WATCHES.get(event.getServer());if(watches!=null)watches.removeIf(w->!w.live());
        if(event.getServer().getTickCount()%20!=0)return;
        PAID_PROOFS.entrySet().removeIf(entry->{
            var actor=entry.getKey();if(actor.getServer()!=event.getServer())return false;
            if(actor.isRemoved()||!actor.isAlive())return true;
            long now=actor.level().getGameTime();
            entry.getValue().removeIf(r->r.level()!=actor.level()||now<r.tick()||now-r.tick()>1200
                    ||!PowerCombat.isCurrentSession(actor,r.castSession()));
            return entry.getValue().isEmpty()||!(actor instanceof ServerPlayer)
                    &&!com.huntersandgates.evolution.EvolutionPolicyServer.supernaturalEnabled(event.getServer());
        });
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){WATCHES.remove(event.getServer());PAID_PROOFS.clear();CALLS.remove();DEPTH.remove();}
}
