package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.platform.extensions.LeasedFamilyController;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.progression.RangedJudgmentBudget;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** One current native player coordinator. Capacity and planned work are shared
 * bookkeeping; MP, cooldowns and effect funding remain their original owners. */
@EventBusSubscriber(modid=HuntersGates.ID)
public final class RangedCombatRuntime {
    public interface PendingWork {
        Map<UUID,Double> committedDamage();
        default List<RangedManaForecast.Demand> manaDemands(){return List.of();}
    }
    private static final IdentityHashMap<ServerPlayer,RangedCombatRuntime> ACTIVE=new IdentityHashMap<>();
    private record AutomaticObservation(ServerPlayer owner,RangedThreatObservation.Snapshot snapshot){}
    private static final ThreadLocal<AutomaticObservation> AUTOMATIC_OBSERVATION=new ThreadLocal<>();
    /** Same synchronous original automatic cast only. This is an opaque
     * observation, never funding; original native admission revalidates it. */
    static RangedThreatObservation.Snapshot automaticObservation(ServerPlayer owner){
        var scoped=AUTOMATIC_OBSERVATION.get();return scoped!=null&&scoped.owner()==owner?scoped.snapshot():null;
    }
    private final ServerPlayer owner;
    private final RangedPlayerSessions.Ready readiness;
    private final RangedCapacityLedger capacity;
    private final IdentityHashMap<LeasedFamilyController,PendingWork> sources=new IdentityHashMap<>();
    private RangedJudgmentBudget.Spending spending=RangedJudgmentBudget.Spending.BALANCED;
    private final java.util.ArrayDeque<RangedPreferences.BonePattern> recentBones=new java.util.ArrayDeque<>();
    private boolean closed;
    private RangedGasterController persistent;
    private RangedFlightController flight;
    private RangedEyeController eye;
    private RangedManifestController manifest,hall;
    private RangedGateController gate;
    RangedGateController gate(){
        if(!live()||gate==null)return null;
        if(gate.isRemoved()||!gate.ownedBy(owner)){gate=null;return null;}
        return gate;
    }
    boolean stageGate(RangedGateController original){
        if(!live()||original==null||!original.ownedBy(owner)||!original.pendingFunding()||gate()!=null)return false;
        gate=original;return true;
    }
    private final RangedDodgeCadence evasion=new RangedDodgeCadence();
    private final RangedKarmaLedger karma=new RangedKarmaLedger();
    /** Pure pre-damage classification captured by the private native paid
     * fact. A genuinely defeated original target may already be dying when
     * the confirmed actual HP delta is delivered; it is never reclassified
     * as a different body or granted a damage/progression right here. */
    public static boolean acceptsPaidKarmaTarget(ServerPlayer owner,net.minecraft.world.entity.LivingEntity target){
        var runtime=ACTIVE.get(owner);
        return runtime!=null&&runtime.live()&&target!=null&&target!=owner&&target.level()==owner.level()
                &&owner.serverLevel().getEntity(target.getUUID())==target&&target.isAlive()&&!target.isRemoved()
                &&!(target instanceof net.minecraft.world.entity.Mob mob&&mob.isNoAi())
                &&!(target instanceof net.minecraft.world.entity.OwnableEntity)&&!target.getPersistentData().contains("huntersgates_summoner")
                &&RangedHostility.allowed(owner,target,runtime.focus().filter(target.getUUID()::equals).isPresent());
    }
    /** Opaque actual positive paid HP loss only, never a public number/DTO
     * admission. Shared target/source/event caps prevent overlap farming.
     * Marks grant no damage, native XP, mastery or Authority by themselves. */
    public static void confirmedPaidKarma(com.huntersandgates.platform.extensions.FamilyExecution.PaidDamage fact){
        if(fact==null||!fact.current()||!fact.karmaHostileBeforeDamage()||!(fact.actor() instanceof ServerPlayer owner))return;
        var runtime=ACTIVE.get(owner);var target=fact.originalTarget();
        if(runtime==null||!runtime.live()||target==null||target.level()!=owner.level()||target.isRemoved()
                ||owner.serverLevel().getEntity(target.getUUID())!=target)return;
        var route=RangedLegacyRoutes.route(fact.abilityId()).orElse(null);
        if(route==null||route.destination()!=RangedLegacyRoutes.Destination.GASTER_DOMINION
                &&route.destination()!=RangedLegacyRoutes.Destination.BONE_DOMINION&&route.destination()!=RangedLegacyRoutes.Destination.SOUL_GRAVITY)return;
        // Includes the bounded worst-case128-target expiry sweep and16 live
        // source windows. The original common work ceilings are unchanged.
        if(!RangedWorldWorkBudget.tryUse(owner,owner.getBoundingBox().minmax(target.getBoundingBox()),192))return;
        runtime.lastPaidContact=owner.server.getTickCount();
        if(runtime.lastPaidContact-runtime.lastWitnessTick>=20 && JudgmentAwakening.awakened(owner)
                &&net.neoforged.fml.ModList.get().isLoaded("hunter_society")){
            runtime.lastWitnessTick=runtime.lastPaidContact;
            com.huntersandgates.monster.intelligence.hunter.NativeHunterIntelligence.observeJudgment(owner,fact);
        }
        var source=runtime.hall();var pulse=source==null?null:source.paidHall(owner);
        if(pulse==null||!pulse.covers(target,target.getX(),target.getY(),target.getZ())){
            double gain=runtime.karma.record(target,fact.nativeInvocation(),fact.event(),fact.actualHealthAndAbsorptionLost(),owner.server.getTickCount());
            JudgmentDevelopment.contact(owner,target,fact,gain>0);
            return;
        }
        // Never substitute effective damage for actual health lost. Original
        // hit evidence, event uniqueness, decay and shared ceilings stay intact.
        double gain=runtime.karma.recordHallContact(target,fact.nativeInvocation(),fact.event(),fact.actualHealthAndAbsorptionLost(),
                owner.server.getTickCount(),pulse,RangedSovereignResistance.active(target));
        JudgmentDevelopment.contact(owner,target,fact,gain>0);
    }
    public static boolean acceptsHostileKarmaTarget(ServerPlayer owner,net.minecraft.world.entity.LivingEntity attacker){
        return acceptsPaidKarmaTarget(owner,attacker)&&RangedHostility.allowed(owner,attacker,false);
    }
    /** Consumes only the opaque original native incoming-damage proof. These
     * marks share every target/source rate ceiling with outgoing paid marks,
     * but are never a paid damage/mastery/quest outcome. */
    public static void confirmedHostileKarma(RangedHostileDamageObservation.Fact fact){
        if(fact==null||!fact.consume())return;var owner=fact.owner();var runtime=ACTIVE.get(owner);var attacker=fact.attacker();
        if(runtime==null||!acceptsHostileKarmaTarget(owner,attacker)
                ||!RangedWorldWorkBudget.tryUse(owner,owner.getBoundingBox().minmax(attacker.getBoundingBox()),192))return;
        runtime.karma.hostile(attacker,attacker.getUUID(),fact.event(),fact.actualLost(),owner.server.getTickCount());
    }
    /** Read-only transient observation of this exact original native body.
     * No consumers may turn a copied UUID/value into a gameplay right. */
    public double karmaOn(net.minecraft.world.entity.LivingEntity target){
        if(!live()||target==null||target.level()!=owner.level()||target.isRemoved()||owner.serverLevel().getEntity(target.getUUID())!=target)return 0;
        return karma.amount(target,owner.server.getTickCount());
    }
    /** Provenance projection only; hostile action cannot impersonate useful
     * outgoing paid damage in native evidence or progression checks. */
    public double paidKarmaOn(net.minecraft.world.entity.LivingEntity target){
        if(!live()||target==null||target.level()!=owner.level()||target.isRemoved()||owner.serverLevel().getEntity(target.getUUID())!=target)return 0;
        return karma.paidAmount(target,owner.server.getTickCount());
    }
    /** Original finite funded Verdict source only. A copied mark amount,
     * target UUID, quote or DTO cannot authorize this consumption or damage. */
    RangedKarmaLedger.Consumed consumeVerdict(RangedVerdictController source,net.minecraft.world.entity.LivingEntity target,double maximum){
        if(!live()||source==null||target==null||!source.markConsumptionAllowed(this,target)
                ||!RangedWorldWorkBudget.tryUse(owner,owner.getBoundingBox().minmax(target.getBoundingBox()),16))return null;
        int tick=owner.server.getTickCount();var quote=karma.quote(target,tick);
        return quote==null?null:karma.consume(quote,target,tick,maximum);
    }
    private int lastEvasionAttempt=-1;
    private int lastPersonalMovement=-1;
    private final RangedOwnerMotion motion=new RangedOwnerMotion();
    private int rejectedEvasionTick=-1,rejectedEvasionWork;
    private String lastEvasionOutcome="UNOBSERVED";
    public record NativeMotion(net.minecraft.world.phys.Vec3 velocity,boolean grounded,double gravity,boolean noGravity,boolean noPhysics,boolean invulnerable){
        static NativeMotion capture(ServerPlayer owner){return new NativeMotion(owner.getDeltaMovement(),owner.onGround(),owner.getGravity(),owner.isNoGravity(),owner.noPhysics,owner.isInvulnerable());}
    }
    public record MovementObservation(int nativeTick,String kind,String result,int workBefore,int workAfter,net.minecraft.world.phys.Vec3 origin,net.minecraft.world.phys.Vec3 destination,net.minecraft.world.phys.Vec3 positionAfter,boolean moved,List<UUID> originalThreatSources,NativeMotion motionBefore,NativeMotion motionAfter){
        public MovementObservation{originalThreatSources=List.copyOf(originalThreatSources);if(originalThreatSources.size()>32||originalThreatSources.stream().anyMatch(java.util.Objects::isNull))throw new IllegalArgumentException("Bounded observed original threats required");}
    }
    private MovementObservation lastMovement;
    /** Plain diagnostic projection; never serialize Java Optional internals or
     * expose an executable original native observation in a report. */
    public record ThreatFrameObservation(int afterTicks,net.minecraft.world.phys.Vec3 from,net.minecraft.world.phys.Vec3 to,double width,net.minecraft.world.phys.AABB nativeVolume){}
    public record ThreatSourceObservation(UUID source,String nativeType,net.minecraft.world.phys.Vec3 position,net.minecraft.world.phys.Vec3 velocity,
                                          net.minecraft.world.phys.AABB bounds,List<ThreatFrameObservation> frames,List<Double> nativeRootTravel){
        public ThreatSourceObservation{frames=List.copyOf(frames);nativeRootTravel=List.copyOf(nativeRootTravel);}
    }
    private int lastPaidContact=-1;
    private int lastWitnessTick=-20;
    static boolean recentCombat(ServerPlayer owner){
        var runtime=ACTIVE.get(owner);
        if(runtime==null||!runtime.live())return false;
        int last=Math.max(runtime.lastThreatTick,runtime.lastPaidContact),now=owner.server.getTickCount();
        return last>=0&&now>=last&&now-last<=60;
    }
    private List<ThreatSourceObservation> lastThreats=List.of();private int lastThreatTick=-1;
    public record GasterPreparationObservation(int nativeTick,String result,String resourceReason,String geometryReason,int workUnits,
                                                net.minecraft.world.phys.Vec3 position,net.minecraft.world.phys.Vec3 look){}
    private GasterPreparationObservation lastGasterPreparation;
    public record AutomaticEvasionObservation(int nativeTick,String tickPhase,String result,String capture,int workUnits,int recovery,
            net.minecraft.world.phys.Vec3 position,float yaw,float pitch,int perceivedSources,boolean threatened,int analyticallyExcludedArrows,int analyticallyExcludedMelee){}
    private AutomaticEvasionObservation lastAutomaticEvasion;
    private String automaticPhase="UNOBSERVED";
    private void observedAutomaticEvasion(String result,String capture,int recovery,int sources,boolean threatened){
        observedAutomaticEvasion(result,capture,recovery,sources,threatened,0,0);
    }
    private void observedAutomaticEvasion(String result,String capture,int recovery,int sources,boolean threatened,int excluded,int excludedMelee){
        lastAutomaticEvasion=new AutomaticEvasionObservation(owner.server.getTickCount(),automaticPhase,result,capture,
                RangedWorldWorkBudget.observedOwnerUse(owner),recovery,owner.position(),owner.getYRot(),owner.getXRot(),sources,threatened,excluded,excludedMelee);
    }
    /** Preserve only the last already computed native result. No re-query,
     * retained plan, payment right or alternate planning algorithm. */
    void observedGasterPreparation(RangedGasterPlanning.Result result){
        if(live()&&result!=null)lastGasterPreparation=new GasterPreparationObservation(owner.server.getTickCount(),result.denial().name(),
                result.resourceReason().name(),result.geometryReason().name(),RangedWorldWorkBudget.observedOwnerUse(owner),owner.position(),owner.getLookAngle());
    }
    public record Observation(int nativeTick,int currentWorkUnits,int trackedSources,int lastRejectedNativeTick,int lastRejectedWorkUnits,String outcome,MovementObservation lastMovement,
                              int threatNativeTick,List<ThreatSourceObservation> originalThreatForecasts,boolean automaticThreatScopeOpen,GasterPreparationObservation lastGasterPreparation,AutomaticEvasionObservation lastAutomaticEvasion,RangedCapacityLedger.Occupied actualCapacity){}
    /** Read-only original owner diagnostics, no plan/source/funding or rights. */
    public Observation observation(){return new Observation(owner.server.getTickCount(),RangedWorldWorkBudget.observedOwnerUse(owner),sources.size(),rejectedEvasionTick,rejectedEvasionWork,lastEvasionOutcome,lastMovement,lastThreatTick,lastThreats,automaticObservation(owner)!=null,lastGasterPreparation,lastAutomaticEvasion,capacity.occupied());}
    void recordMovement(LeasedFamilyController source,String kind,String result,int before,net.minecraft.world.phys.Vec3 origin,net.minecraft.world.phys.Vec3 destination,boolean moved,List<UUID> originalThreatSources,NativeMotion motionBefore){
        if(!live()||!sources.containsKey(source)||!source.ownedBy(owner)||!source.fundedActive()||!source.leaseValid())throw new IllegalStateException("Original tracked paid source required for movement observation");
        lastMovement=new MovementObservation(owner.server.getTickCount(),kind,result,before,RangedWorldWorkBudget.observedOwnerUse(owner),origin,destination,owner.position(),moved,originalThreatSources,motionBefore,NativeMotion.capture(owner));
        RangedJobTrial.evasionOutcome(owner);
    }
    private java.lang.ref.WeakReference<net.minecraft.world.entity.LivingEntity> focused=new java.lang.ref.WeakReference<>(null);
    private RangedCombatRuntime(ServerPlayer p,RangedPlayerSessions.Ready readiness){
        owner=p;this.readiness=readiness;capacity=new RangedCapacityLedger(p.getUUID(),PowerCombat.castSession(p));
    }
    // Read an existing paid interval without enrolling actors during geometry planning.
    static JudgmentHallFootprint<LivingEntity> existingHall(LivingEntity actor){
        if(!(actor instanceof ServerPlayer p)||!p.server.isSameThread())return null;
        var runtime=ACTIVE.get(p);
        var hall=runtime!=null&&runtime.live()?runtime.hall():null;
        return hall==null?null:hall.paidHall(p);
    }
    public static Optional<RangedCombatRuntime> current(ServerPlayer p){
        var ready=RangedPlayerSessions.ready(p).orElse(null);if(ready==null)return Optional.empty();
        var old=ACTIVE.get(p);
        if(old!=null&&(!old.live()||old.readiness!=ready)){old.close();ACTIVE.remove(p,old);old=null;}
        if(old==null){if(ACTIVE.size()>=64)return Optional.empty();old=new RangedCombatRuntime(p,ready);ACTIVE.put(p,old);}
        return Optional.of(old);
    }
    public boolean live(){return !closed&&readiness.current(owner)&&capacity.matches(owner.getUUID(),PowerCombat.castSession(owner));}
    public RangedCapacityLedger capacity(){return capacity;}
    /** Owner-only display projection; no target scan, threat recapture,
     * planning, native payment, damage or source creation. */
    public Optional<RangedHudSnapshot> hud(){
        if(!live())return Optional.empty();
        var choices=RangedPreferencesStore.read(owner).preferences().orElse(null);if(choices==null)return Optional.empty();
        int tick=owner.server.getTickCount();var occupied=capacity.occupied();
        var limit=liveLimits(owner,JudgmentDevelopment.current(owner));
        int remaining=RangedNativeCooldownMigration.currentGroupRemaining(owner,"sans_emergency_shortcut");
        String dodge=!choices.automaticDodge()?"OFF":RangedPlayerControls.learnedEvasion(owner)==null?"LOCKED":remaining>0?"RECOVERING":!RangedShortcutPlanning.motionReady(owner)?"ACTION_LOCK":"READY";
        // Display only this owner's already recorded marks on its retained
        // manual focus. No target identity, health, resistance, location,
        // visibility claim, entity scan or new sensing/world trace is sent.
        var target=focused.get();boolean retained=target!=null&&target.isAlive()&&!target.isRemoved()&&target.level()==owner.level()
                &&owner.serverLevel().getEntity(target.getUUID())==target&&RangedHostility.allowed(owner,target,true);
        double amount=retained?karma.amount(target,tick):0;
        var resource=RangedNativeRecovery.snapshot(owner).orElse(null);
        double recovered=resource==null?0:resource.displayedRecovery();
        boolean complete=resource!=null&&resource.completeRecoveryWindow()&&Double.isFinite(recovered);
        var net=resource==null?java.util.OptionalDouble.empty():resource.observedManaChangeLastSecond();boolean netObserved=net.isPresent()&&Double.isFinite(net.getAsDouble());
        var territory=existingHall(owner);
        int gateTicks=RangedGatePlanning.qualified(owner)?RangedNativeCooldownMigration.currentGroupRemaining(owner,"sans_gaster_armageddon"):-1;
        int verdictTicks=RangedVerdictPlanning.qualified(owner)?RangedNativeCooldownMigration.currentGroupRemaining(owner,"sans_final_judgment"):-1;
        var barrage=gate();boolean gateLive=gateTicks>=0&&barrage!=null&&barrage.serving(owner);
        boolean active=territory!=null||gateLive||occupied.sources()>0||lastThreatTick>=0&&tick-lastThreatTick<=60||lastMovement!=null&&tick-lastMovement.nativeTick()<=60;
        return Optional.of(new RangedHudSnapshot(tick,occupied.blasters(),limit.blasters(),occupied.bones(),limit.bones(),remaining,dodge,
                choices.gaster().formation().name(),choices.gaster().firing().name(),choices.gaster().type().name(),choices.bones().pattern().name(),active,retained,amount,
                complete,complete?recovered:0,netObserved,netObserved?net.getAsDouble():0,supportsPaidAwakenedEye(owner),
                territory==null?0:territory.intensity(),gateLive,gateTicks,verdictTicks));
    }
    boolean movementAvailable(){return live()&&owner.server.getTickCount()>lastPersonalMovement;}
    boolean evasionAvailable(){return movementAvailable()&&evasion.available(owner.server.getTickCount());}
    int evasionWeight(){return evasion.weightMultiplier(owner.server.getTickCount());}
    /** Read the existing body's actual heat only; never create a runtime,
     * movement, threat observation or evasion entitlement for a quote. */
    static int currentEvasionWeight(ServerPlayer owner){
        var runtime=ACTIVE.get(owner);
        return runtime!=null&&runtime.live()?runtime.evasionWeight():1;
    }
    java.util.Optional<net.minecraft.world.phys.Vec3> observedTranslation(){return live()?motion.observe(owner.server.getTickCount(),owner.position()):java.util.Optional.empty();}
    void evaded(LeasedFamilyController source,net.minecraft.world.phys.Vec3 origin){
        personallyMoved(source,origin);
        evasion.moved(owner.server.getTickCount());
        com.huntersandgates.families.sans.SansCastNetwork.paidSlip(owner,origin);
    }
    void personallyMoved(LeasedFamilyController source,net.minecraft.world.phys.Vec3 origin){
        if(!live()||source==null||!sources.containsKey(source)||!source.ownedBy(owner)||!source.fundedActive()||!source.leaseValid())throw new IllegalStateException("Original paid evasion source required");
        if(!movementAvailable())throw new IllegalStateException("Only one actual personal maneuver per native tick");
        motion.paidCorrection(owner.server.getTickCount(),origin,owner.position());
        lastPersonalMovement=owner.server.getTickCount();
    }
    /** Explicit saved automatic-dodge preference authorizes only defensive
     * native learned casts. No hurt-event hook and no offensive auto casts. */
    private void automaticEvasion(String phase){
        int tick=owner.server.getTickCount();if(!live()||lastEvasionAttempt==tick)return;
        automaticPhase=phase;observedTranslation();
        if(!evasionAvailable()){observedAutomaticEvasion("MANEUVER_THIS_TICK","NOT_CAPTURED",0,0,false);return;}
        lastEvasionAttempt=tick;
        var choices=RangedPreferencesStore.read(owner).preferences().orElse(null);
        if(choices==null||!choices.automaticDodge()){observedAutomaticEvasion("NOT_ENABLED","NOT_CAPTURED",0,0,false);return;}
        if(!RangedShortcutPlanning.motionReady(owner)){observedAutomaticEvasion("ACTION_LOCK","NOT_CAPTURED",0,0,false);return;}
        int remaining=RangedNativeCooldownMigration.currentGroupRemaining(owner,"sans_emergency_shortcut");
        if(remaining>0){observedAutomaticEvasion("NATIVE_RECOVERY","NOT_CAPTURED",remaining,0,false);return;}
        var ability=RangedPlayerControls.learnedEvasion(owner);
        if(ability==null){observedAutomaticEvasion("NO_LEARNED_ROOT","NOT_CAPTURED",0,0,false);return;}
        var captured=RangedThreatObservation.capture(owner);var observed=captured.snapshot().orElse(null);
        boolean threatened=observed!=null&&observed.currentlyThreatened();
        observedAutomaticEvasion(threatened?"PERCEIVED_THREAT":observed==null?"OBSERVATION_REFUSED":"NO_CURRENT_THREAT",captured.denial().name(),0,observed==null?0:observed.trajectories().size(),threatened,observed==null?0:observed.analyticallyExcludedArrows(),observed==null?0:observed.analyticallyExcludedMelee());
        if(threatened){
            // Retain only already-computed original geometry for failed native
            // proof diagnosis. No second capture, trace or collision query.
            var diagnostic=new java.util.ArrayList<ThreatSourceObservation>();
            var roots=observed.nativeRootTravel();
            for(var trajectory:observed.trajectories()){
                var body=owner.serverLevel().getEntity(trajectory.originalSource());
                if(body!=null){
                    var frames=trajectory.segments().stream().map(frame->new ThreatFrameObservation(frame.afterTicks(),frame.from(),frame.to(),frame.width(),frame.nativeVolume().orElse(null))).toList();
                    diagnostic.add(new ThreatSourceObservation(body.getUUID(),body.getType().toString(),body.position(),body.getDeltaMovement(),body.getBoundingBox(),frames,roots.getOrDefault(body.getUUID(),List.of())));
                }
            }
            lastThreats=List.copyOf(diagnostic);lastThreatTick=tick;
            // Reuse this exact already-computed current native observation;
            // repeating its collider/world scan would spend the same shared
            // work budget twice. Never cache it across casts or native ticks.
            if(AUTOMATIC_OBSERVATION.get()!=null)return;boolean accepted;
            AUTOMATIC_OBSERVATION.set(new AutomaticObservation(owner,observed));
            try{accepted=net.solocraft.api.skill.HunterAbilityRegistry.cast(owner,ability.name());}
            finally{AUTOMATIC_OBSERVATION.remove();}
            lastEvasionOutcome=accepted?"NATIVE_ACCEPTED":"NATIVE_REJECTED";
            observedAutomaticEvasion(lastEvasionOutcome,captured.denial().name(),0,observed.trajectories().size(),true,observed.analyticallyExcludedArrows(),observed.analyticallyExcludedMelee());
            if(!accepted){rejectedEvasionTick=tick;rejectedEvasionWork=RangedWorldWorkBudget.observedOwnerUse(owner);}
        }
    }
    public List<RangedPreferences.BonePattern> recentBones(){return List.copyOf(recentBones);}
    void boneCommitted(RangedPreferences.BonePattern pattern){if(!live())throw new IllegalStateException("Current paid bone owner required");recentBones.addLast(pattern);while(recentBones.size()>4)recentBones.removeFirst();}
    public Optional<UUID> focus(){
        var target=focused.get();
        if(!live()||target==null||!target.isAlive()||target.isRemoved()||target.level()!=owner.level()||owner.serverLevel().getEntity(target.getUUID())!=target){focused.clear();return Optional.empty();}
        return Optional.of(target.getUUID());
    }
    void focus(net.minecraft.world.entity.LivingEntity target){
        if(target!=null&&(!live()||target.level()!=owner.level()||owner.serverLevel().getEntity(target.getUUID())!=target||!RangedHostility.allowed(owner,target,true)))
            throw new IllegalArgumentException("Only a current original native target can receive focus");
        focused=new java.lang.ref.WeakReference<>(target);
    }
    public RangedJudgmentBudget.Spending spending(){return spending;}
    void spending(RangedJudgmentBudget.Spending chosen){spending=java.util.Objects.requireNonNull(chosen);}
    public void track(LeasedFamilyController source,PendingWork work){
        if(!live()||source==null||work!=source||source.level()!=owner.level()||!source.ownedBy(owner)
                ||!source.sourceFamily().equals("sans")||!source.fundedActive()||!source.leaseValid()||sources.size()>=64)
            throw new IllegalStateException("Only a genuine current native paid source can join the coordinator");
        sources.put(source,work);
    }
    /** Read-only authority for native floating detection only. No runtime,
     * resource, flight flag or source is created; original ordinary movement
     * and every caller without this exact paid source stay unchanged. */
    static boolean receiveFlightInput(ServerPlayer owner,RangedFlightInput.Command command){
        if(owner==null||command==null||!owner.server.isSameThread())return false;
        var runtime=ACTIVE.get(owner);if(runtime==null||!runtime.live())return false;
        var source=runtime.personalFlight();return source!=null&&source.acceptMotionInput(owner,command);
    }
    /** One read-only original retirement observation. No network/UI, actor
     * state, funding, readiness, source lifetime or resource write. */
    public record FlightRetirement(UUID owner,int body,UUID source,int nativeTick,String reason,
            net.minecraft.world.phys.Vec3 position,net.minecraft.world.phys.Vec3 velocity,double mana,
            boolean parkourActionLocked,boolean epicFightActionLocked,boolean noGravity,boolean noPhysics,
            boolean flying,boolean mayFly,boolean grounded,int observedWork){}
    private FlightRetirement lastFlightRetirement;
    void flightRetired(RangedFlightController source,String reason){
        if(source==null||!source.ownedBy(owner)||!owner.server.isSameThread()||owner.server.getPlayerList().getPlayer(owner.getUUID())!=owner
                ||reason==null||reason.length()>64)return;
        lastFlightRetirement=new FlightRetirement(owner.getUUID(),System.identityHashCode(owner),source.getUUID(),owner.server.getTickCount(),reason,
                owner.position(),owner.getDeltaMovement(),net.solocraft.api.HunterMana.current(owner),
                com.huntersandgates.integration.ParCoolTraversalBridge.isActionLocked(owner),com.huntersandgates.integration.EpicFightGuardBridge.isActionLocked(owner),
                owner.isNoGravity(),owner.noPhysics,owner.getAbilities().flying,owner.mayFly(),owner.onGround(),RangedWorldWorkBudget.observedOwnerUse(owner));
    }
    public static Optional<FlightRetirement> lastPersonalFlightRetirement(ServerPlayer owner){
        if(owner==null||owner.server==null||!owner.server.isSameThread())return Optional.empty();
        var runtime=ACTIVE.get(owner);return runtime!=null&&runtime.live()?Optional.ofNullable(runtime.lastFlightRetirement):Optional.empty();
    }
    public static boolean supportsPaidPersonalFlight(ServerPlayer owner){
        if(owner==null||owner.server==null||!owner.server.isSameThread())return false;
        var runtime=ACTIVE.get(owner);if(runtime==null||!runtime.live())return false;
        var source=runtime.personalFlight();return source!=null&&source.supportsOriginalBody(owner);
    }
    // One explicit Utility tap requests the next ordinary native learning
    // pass. No serialized permission, delayed cast or cross-body transfer.
    private int levitationStudyTick;
    private boolean levitationStudyPending;
    void requestLevitationStudy(){
        if(live()){
            levitationStudyTick=owner.tickCount;
            levitationStudyPending=true;
        }
    }
    static boolean levitationStudyRequested(ServerPlayer player){
        var active=ACTIVE.get(player);
        if(active==null||active.owner!=player||!active.levitationStudyPending||!active.live())return false;
        long age=(long)player.tickCount-active.levitationStudyTick;
        return age>=0&&age<=20&&RangedPreferencesStore.read(player).preferences()
                .filter(saved->saved.utility()==RangedPreferences.Utility.LEVITATION).isPresent();
    }
    RangedFlightController personalFlight(){
        if(!live())return null;
        var original=flight;if(original==null)return null;
        if(original.isRemoved()||!original.ownedBy(owner)){flight=null;return null;}
        // An owner-attached controller follows on its own native entity tick.
        // A support/input query can run before that update. Refuse the SAME
        // invalid lease now, but do not permanently orphan the source from a
        // read query. Its original entity lifecycle still revalidates after
        // following and retires a genuinely invalid funding/lease normally.
        if(!original.pendingFunding()&&(!original.fundedActive()||!original.leaseValid()))return null;
        return original;
    }
    boolean stageFlight(RangedFlightController source){
        if(!live()||source==null||!source.ownedBy(owner)||!source.pendingFunding()||personalFlight()!=null)return false;
        flight=source;return true;
    }
    RangedEyeController awakenedEye(){
        if(!live())return null;var original=eye;if(original==null)return null;
        if(original.isRemoved()||!original.ownedBy(owner)){eye=null;return null;}
        if(!original.pendingFunding()&&(!original.fundedActive()||!original.leaseValid()))return null;
        return original;
    }
    boolean stageEye(RangedEyeController source){
        if(!live()||source==null||!source.ownedBy(owner)||!source.pendingFunding()||eye!=null&&!eye.isRemoved())return false;
        eye=source;return true;
    }
    public static boolean supportsPaidAwakenedEye(ServerPlayer owner){
        if(owner==null||owner.server==null||!owner.server.isSameThread())return false;
        var runtime=ACTIVE.get(owner);if(runtime==null||!runtime.live())return false;
        var source=runtime.awakenedEye();return source!=null&&source.supportsOriginalOwner(owner);
    }
    RangedManifestController hall(){
        if(!live()||hall==null)return null;
        if(hall.isRemoved()||!hall.ownedBy(owner)){hall=null;return null;}
        return hall;
    }
    boolean stageHall(RangedManifestController source){
        if(!live()||source==null||!source.ownedBy(owner)||!source.pendingFunding()||hall()!=null)return false;
        hall=source;return true;
    }
    RangedManifestController manifestation(){
        if(!live())return null;var original=manifest;if(original==null)return null;
        if(original.isRemoved()||!original.ownedBy(owner)){manifest=null;return null;}
        if(!original.pendingFunding()&&(!original.fundedActive()||!original.leaseValid()))return null;
        return original;
    }
    boolean stageManifest(RangedManifestController source){
        if(!live()||source==null||!source.ownedBy(owner)||!source.pendingFunding()||manifest!=null&&!manifest.isRemoved())return false;
        manifest=source;return true;
    }
    public record ManifestScene(UUID source,int intensity){}
    public static Optional<ManifestScene> manifestScene(ServerPlayer owner){
        var source=paidManifest(owner);
        if(source==null)return Optional.empty();
        int tier=source.paidIntensity(owner);
        return tier>0?Optional.of(new ManifestScene(source.getUUID(),tier)):Optional.empty();
    }
    static RangedManifestController paidManifest(ServerPlayer owner){
        if(owner==null||!owner.server.isSameThread())return null;
        var runtime=ACTIVE.get(owner);if(runtime==null||!runtime.live())return null;
        var source=runtime.manifestation();return source!=null&&source.supportsOriginalOwner(owner)?source:null;
    }
    /** Read-only multiplier for a delivered paid exposure. No extra hit,
     * cast admission, Karma event or stored bonus for a later volley. */
    public static double deliveredOutputFactor(ServerPlayer owner,com.huntersandgates.platform.PowerCatalog.Step step){
        if(step!=RangedExecutionDefinitions.GASTER&&step!=RangedExecutionDefinitions.BONES
                &&step!=RangedExecutionDefinitions.GRAVITY)return 1;
        return RangedManifestIntensity.outputFactor(paidManifestIntensity(owner));
    }
    static RangedCapacityLedger.Limits liveLimits(ServerPlayer owner,RangedDevelopmentLimits earned){
        int tier=paidManifestIntensity(owner);
        return new RangedCapacityLedger.Limits(
                JudgmentDevelopment.capacity(owner,earned,tier),
                RangedManifestIntensity.capacity(earned.bonePoints,tier));
    }
    static int paidManifestIntensity(ServerPlayer owner){
        var source=paidManifest(owner);return source==null?0:source.paidIntensity(owner);
    }
    RangedGasterController persistentGaster(){
        if(!live())return null;
        if(persistent!=null&&(persistent.isRemoved()||!persistent.ownedBy(owner)||!persistent.pendingFunding()&&(!persistent.fundedActive()||!persistent.leaseValid())))persistent=null;
        return persistent;
    }
    boolean stagePersistent(RangedGasterController source){
        if(!live()||source==null||!source.persistent()||!source.ownedBy(owner)||!source.pendingFunding()||persistentGaster()!=null)return false;
        persistent=source;return true;
    }
    void dismissGasters(){if(live()){
        var staged=persistentGaster();if(staged!=null)staged.discard();
        for(var source:List.copyOf(sources.keySet()))if(source instanceof RangedGasterController)source.discard();
    }}
    /** End only this actor's original ranged sources at an owned trial chamber
     * boundary. No session, native resource, cooldown or recovery reset. */
    void finishTrialSources(){if(live()){
        var personal=personalFlight();if(personal!=null)personal.discard();
        var ultimate=gate;if(ultimate!=null)ultimate.discard();
        var domain=hall;if(domain!=null)domain.discard();
        var form=manifest;if(form!=null)form.discard();
        var perception=eye;if(perception!=null)perception.discard();
        var staged=persistentGaster();if(staged!=null)staged.discard();
        for(var source:List.copyOf(sources.keySet()))source.discard();
    }}
    public void removed(LeasedFamilyController source){sources.remove(source);if(source==persistent)persistent=null;if(source==flight)flight=null;if(source==eye)eye=null;if(source==manifest)manifest=null;if(source==hall)hall=null;if(source==gate)gate=null;}
    /** Original live source estimates only; this never grants resources,
     * continuation, a debit or a future effect. Defense may consume its reserve. */
    public List<RangedManaForecast.Demand> manaDemands(){return manaDemands(null);}
    List<RangedManaForecast.Demand> manaDemands(LeasedFamilyController payingItsOwnUpkeep){
        if(!live())return List.of();var result=new java.util.ArrayList<RangedManaForecast.Demand>();
        for(var entry:List.copyOf(sources.entrySet())){
            var source=entry.getKey();
            if(source==payingItsOwnUpkeep||source.isRemoved()||!source.ownedBy(owner)||!source.fundedActive()||!source.leaseValid())continue;
            var demands=entry.getValue().manaDemands();if(demands.size()>8||demands.stream().anyMatch(java.util.Objects::isNull))throw new IllegalStateException("Bounded original-source mana demands required");
            result.addAll(demands);
        }
        if(result.size()>512)throw new IllegalStateException("Shared original-source forecast limit exceeded");return List.copyOf(result);
    }
    public Map<UUID,Double> committedDamage(){
        if(!live())return Map.of();var result=new HashMap<UUID,Double>();
        for(var entry:List.copyOf(sources.entrySet())){
            var source=entry.getKey();if(source.isRemoved()||!source.fundedActive()||!source.leaseValid()){sources.remove(source);continue;}
            var work=entry.getValue().committedDamage();
            if(work.size()>128)throw new IllegalStateException("Unbounded paid source forecast");
            work.forEach((target,damage)->{
                if(target==null||!Double.isFinite(damage)||damage<0)throw new IllegalStateException("Invalid paid source forecast");
                double total=result.getOrDefault(target,0.0)+damage;if(!Double.isFinite(total))throw new IllegalStateException("Unrepresentable forecast");result.put(target,total);
            });
        }
        return Map.copyOf(result);
    }
    private void close(){
        if(closed)return;closed=true;focused.clear();karma.clear();
        var personal=flight;flight=null;if(personal!=null)personal.discard();
        var ultimate=gate;gate=null;
        var domain=hall;hall=null;
        var form=manifest;manifest=null;
        var perception=eye;eye=null;
        try{
            if(ultimate!=null)try{ultimate.discard();}
            catch(RuntimeException failure){System.getLogger(RangedCombatRuntime.class.getName()).log(System.Logger.Level.ERROR,"Gate cleanup failed",failure);}
            if(domain!=null)try{domain.discard();}
            catch(RuntimeException failure){System.getLogger(RangedCombatRuntime.class.getName()).log(System.Logger.Level.ERROR,"Judgment Hall cleanup failed",failure);}
            if(form!=null)try{form.discard();}
            catch(RuntimeException failure){System.getLogger(RangedCombatRuntime.class.getName()).log(System.Logger.Level.ERROR,"Sans Manifestation cleanup failed",failure);}
            if(perception!=null)try{perception.discard();}
            catch(RuntimeException failure){System.getLogger(RangedCombatRuntime.class.getName()).log(System.Logger.Level.ERROR,"Sans Eye cleanup remains failed",failure);}
            for(var source:List.copyOf(sources.keySet()))try{source.discard();}
            catch(RuntimeException failure){System.getLogger(RangedCombatRuntime.class.getName()).log(System.Logger.Level.ERROR,"Sans source cleanup remains failed",failure);}
        }finally{sources.clear();capacity.close();}
    }
    /** Observe original preparation before this tick's native AI/projectiles
     * and paid offensive controllers consume the shared work budget. Ordinary
     * input handlers at normal priority run first. This changes scheduling,
     * never perception, forecasts, payment, collision or native damage rules.
     * The original one-attempt/native-tick guard also covers the Post fallback. */
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void beforeWorld(ServerTickEvent.Pre event){
        for(var entry:List.copyOf(ACTIVE.entrySet()))if(entry.getKey().server==event.getServer()&&entry.getValue().live())
            entry.getValue().automaticEvasion("BEFORE_WORLD");
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post event){
        for(var entry:List.copyOf(ACTIVE.entrySet()))if(entry.getKey().server==event.getServer()&&!entry.getValue().live()){
            entry.getValue().close();ACTIVE.remove(entry.getKey(),entry.getValue());
        }
        // Automatic defense is an opted-in baseline, not a side effect of
        // first casting an offensive skill or opening the optional client UI.
        // current() still requires original saved native actor readiness; it
        // creates no source, native payment, learned skill or free movement.
        for(var p:event.getServer().getPlayerList().getPlayers())if(ACTIVE.size()<64&&!ACTIVE.containsKey(p)
                &&com.huntersandgates.power.PowerProfiles.family(p).orElse(null)==com.huntersandgates.power.PowerFamily.SANS
                &&PowerCombat.eligible(p,com.huntersandgates.power.PowerFamily.SANS))current(p);
        for(var entry:List.copyOf(ACTIVE.entrySet()))if(entry.getKey().server==event.getServer()&&entry.getValue().live())entry.getValue().automaticEvasion("POST_READY_FALLBACK");
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){
        for(var entry:List.copyOf(ACTIVE.entrySet()))if(entry.getKey().server==event.getServer()){
            entry.getValue().close();ACTIVE.remove(entry.getKey(),entry.getValue());
        }
    }
}
