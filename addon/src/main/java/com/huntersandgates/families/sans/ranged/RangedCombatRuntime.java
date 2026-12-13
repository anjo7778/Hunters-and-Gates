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
import net.neoforged.bus.api.SubscribeEvent;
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
    private final ServerPlayer owner;
    private final RangedPlayerSessions.Ready readiness;
    private final RangedCapacityLedger capacity;
    private final IdentityHashMap<LeasedFamilyController,PendingWork> sources=new IdentityHashMap<>();
    private RangedJudgmentBudget.Spending spending=RangedJudgmentBudget.Spending.BALANCED;
    private final java.util.ArrayDeque<RangedPreferences.BonePattern> recentBones=new java.util.ArrayDeque<>();
    private boolean closed;
    private RangedGasterController persistent;
    private final RangedDodgeCadence evasion=new RangedDodgeCadence();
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
    public record Observation(int nativeTick,int currentWorkUnits,int trackedSources,int lastRejectedNativeTick,int lastRejectedWorkUnits,String outcome,MovementObservation lastMovement){}
    /** Read-only original owner diagnostics, no plan/source/funding or rights. */
    public Observation observation(){return new Observation(owner.server.getTickCount(),RangedWorldWorkBudget.observedOwnerUse(owner),sources.size(),rejectedEvasionTick,rejectedEvasionWork,lastEvasionOutcome,lastMovement);}
    void recordMovement(LeasedFamilyController source,String kind,String result,int before,net.minecraft.world.phys.Vec3 origin,net.minecraft.world.phys.Vec3 destination,boolean moved,List<UUID> originalThreatSources,NativeMotion motionBefore){
        if(!live()||!sources.containsKey(source)||!source.ownedBy(owner)||!source.fundedActive()||!source.leaseValid())throw new IllegalStateException("Original tracked paid source required for movement observation");
        lastMovement=new MovementObservation(owner.server.getTickCount(),kind,result,before,RangedWorldWorkBudget.observedOwnerUse(owner),origin,destination,owner.position(),moved,originalThreatSources,motionBefore,NativeMotion.capture(owner));
        RangedJobTrial.evasionOutcome(owner);
    }
    private java.lang.ref.WeakReference<net.minecraft.world.entity.LivingEntity> focused=new java.lang.ref.WeakReference<>(null);
    private RangedCombatRuntime(ServerPlayer p,RangedPlayerSessions.Ready readiness){
        owner=p;this.readiness=readiness;capacity=new RangedCapacityLedger(p.getUUID(),PowerCombat.castSession(p));
    }
    public static Optional<RangedCombatRuntime> current(ServerPlayer p){
        var ready=RangedPlayerSessions.ready(p).orElse(null);if(ready==null)return Optional.empty();
        var old=ACTIVE.get(p);
        if(old!=null&&(!old.live()||old.readiness!=ready)){old.close();ACTIVE.remove(p,old);old=null;}
        if(old==null){if(ACTIVE.size()>=64)return Optional.empty();old=new RangedCombatRuntime(p,ready);ACTIVE.put(p,old);}
        return Optional.of(old);
    }
    /** Presentation may inspect an existing owner only. It must never begin
     * migration, create a coordinator, retire a source or change a resource. */
    public static Optional<RangedCombatRuntime> observed(ServerPlayer p){
        if(p==null||p.server==null||!p.server.isSameThread())return Optional.empty();
        var runtime=ACTIVE.get(p);
        return runtime!=null&&runtime.live()?Optional.of(runtime):Optional.empty();
    }
    public boolean live(){return !closed&&readiness.current(owner)&&capacity.matches(owner.getUUID(),PowerCombat.castSession(owner));}
    public RangedCapacityLedger capacity(){return capacity;}
    /** At most the already bounded tracked sources; reading does not prune,
     * create a plan, inspect targets, reprice or activate a retained volley. */
    List<RangedGasterController.SelectionObservation> observedGasters(){
        if(!live())return List.of();var result=new java.util.ArrayList<RangedGasterController.SelectionObservation>();
        for(var source:sources.keySet())if(source instanceof RangedGasterController gaster)
            gaster.observedSelection(owner).ifPresent(result::add);
        return List.copyOf(result);
    }
    boolean movementAvailable(){return live()&&owner.server.getTickCount()>lastPersonalMovement;}
    boolean evasionAvailable(){return movementAvailable()&&evasion.available(owner.server.getTickCount());}
    int evasionWeight(){return evasion.weightMultiplier(owner.server.getTickCount());}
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
    private void automaticEvasion(){
        int tick=owner.server.getTickCount();if(!live())return;observedTranslation();
        if(lastEvasionAttempt==tick||!evasionAvailable())return;
        lastEvasionAttempt=tick;
        var choices=RangedPreferencesStore.read(owner).preferences().orElse(null);
        if(choices==null||!choices.automaticDodge()||!RangedShortcutPlanning.motionReady(owner)
                ||RangedNativeCooldownMigration.currentGroupRemaining(owner,"sans_emergency_shortcut")>0)return;
        var ability=RangedPlayerControls.learnedEvasion(owner);
        if(ability==null)return;
        var observed=RangedThreatObservation.capture(owner).snapshot().orElse(null);
        if(observed!=null&&observed.currentlyThreatened()){
            boolean accepted=net.solocraft.api.skill.HunterAbilityRegistry.cast(owner,ability.name());
            lastEvasionOutcome=accepted?"NATIVE_ACCEPTED":"NATIVE_REJECTED";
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
    /** Display-only focus read; even a stale weak reference is left for the
     * original combat owner to retire in its normal lifecycle. */
    Optional<UUID> observedFocus(){
        var target=focused.get();
        return live()&&target!=null&&target.isAlive()&&!target.isRemoved()&&target.level()==owner.level()
                &&owner.serverLevel().getEntity(target.getUUID())==target?Optional.of(target.getUUID()):Optional.empty();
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
        var staged=persistentGaster();if(staged!=null)staged.discard();
        for(var source:List.copyOf(sources.keySet()))source.discard();
    }}
    public void removed(LeasedFamilyController source){sources.remove(source);if(source==persistent)persistent=null;}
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
        if(closed)return;closed=true;focused.clear();
        try{
            for(var source:List.copyOf(sources.keySet()))try{source.discard();}
            catch(RuntimeException failure){System.getLogger(RangedCombatRuntime.class.getName()).log(System.Logger.Level.ERROR,"Sans source cleanup remains failed",failure);}
        }finally{sources.clear();capacity.close();}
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
                &&(com.huntersandgates.power.PowerProfiles.family(p).orElse(null)==com.huntersandgates.power.PowerFamily.SANS||!RangedJobTrial.trialSkills(p).isEmpty())
                &&PowerCombat.eligible(p,com.huntersandgates.power.PowerFamily.SANS))current(p);
        for(var entry:List.copyOf(ACTIVE.entrySet()))if(entry.getKey().server==event.getServer()&&entry.getValue().live())entry.getValue().automaticEvasion();
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){
        for(var entry:List.copyOf(ACTIVE.entrySet()))if(entry.getKey().server==event.getServer()){
            entry.getValue().close();ACTIVE.remove(entry.getKey(),entry.getValue());
        }
    }
}
