package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.equipment.ArtifactContent;
import com.huntersandgates.equipment.ExceptionalCrystalLedger;
import com.huntersandgates.equipment.ExceptionalTreasureLedger;
import com.huntersandgates.equipment.NativeAegisDiscovery;
import com.huntersandgates.equipment.UniqueAegisLedger;
import com.huntersandgates.equipment.UniqueAegisService;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesStorage;
import com.huntersandgates.society.commerce.CommerceService;
import com.huntersandgates.society.commerce.CommerceState;
import com.huntersandgates.society.commerce.NpcAegisEscrow;
import com.huntersandgates.society.commerce.NpcArtifactUse;
import com.mojang.logging.LogUtils;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterOperationalState;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.combat.HunterThreatRules;
import com.nexshey.huntersociety.gate.GateEntryManager;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.hunter.IndependentHunterPopulation;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import fr.saruki.slrdungeons.config.SlrGameRules;
import fr.saruki.slrdungeons.api.MobTier;
import fr.saruki.slrdungeons.dungeon.DivineAltars;
import fr.saruki.slrdungeons.entity.mob.DungeonMobEntity;
import fr.saruki.slrdungeons.progress.GodDominion;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.IOUtilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.entity.HunterEntity;
import net.solocraft.entity.Portal12Entity;
import net.solocraft.dungeon.runtime.DungeonMobLevelAdapter;
import static com.huntersandgates.society.commerce.CommerceState.*;

/**
 * Separate fresh-world first discovery. A genuinely admitted native party
 * creates the NPC body; actual player altar strikes open the original divine
 * window; real NPC melee kills the untouched boss. Positive admission and
 * rewards use only native originals. Synchronous negative controls corrupt and
 * restore exact native records to prove they cannot manufacture authority.
 */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyNpcAegisAcquisitionGameTests {
    public static final String PROPERTY="huntersgates.npcAegisAcquisition";
    public static final String TEST="huntersgates:npc_aegis_native_acquisition";
    private static final String BATCH="huntersgates_npc_aegis_native_acquisition";
    private static final Path EVIDENCE=Path.of("npc-aegis-acquisition-evidence.json");

    @GameTestGenerator public static Collection<TestFunction> actualNpcAcquisition(){
        return Boolean.getBoolean(PROPERTY)?List.of(new TestFunction(BATCH,TEST,"huntersgates:empty",16_000,0,true,
            NativeSocietyNpcAegisAcquisitionGameTests::run)):List.of();
    }
    @BeforeBatch(batch=BATCH) public static void prepareCapital(ServerLevel level){
        NativeSocietyGateRightsGameTests.loadTheActualCivicFixtureRegion(level);
    }
    @AfterBatch(batch=BATCH) public static void restoreCapital(ServerLevel level){
        NativeSocietyGateRightsGameTests.restoreTheFixtureRegionTickets(level);
    }
    private static void run(GameTestHelper helper){
        Fixture[] current={null};boolean[] closed={false};long started=System.nanoTime();
        Runnable close=()->{if(!closed[0]){closed[0]=true;if(current[0]!=null)current[0].close();}};
        helper.testInfo.addListener(new GameTestListener(){
            public void testStructureLoaded(GameTestInfo info){}
            public void testPassed(GameTestInfo info,GameTestRunner runner){close.run();}
            public void testFailed(GameTestInfo info,GameTestRunner runner){close.run();}
            public void testAddedForRerun(GameTestInfo old,GameTestInfo next,GameTestRunner runner){close.run();}
        });
        helper.onEachTick(()->{
            if(closed[0])return;
            try{
                helper.assertTrue(System.nanoTime()-started<TimeUnit.SECONDS.toNanos(240),
                    "Real NPC acquisition stays within its finite wall-clock bound: "+(current[0]==null?"capital":current[0].status()));
                if(current[0]==null){
                    if(!NativeSocietyGateLifecycleGameTests.capitalReady(helper.getLevel()))return;
                    current[0]=new Fixture(helper);current[0].prepare();
                }else if(current[0].tick()){close.run();helper.succeed();}
            }catch(Throwable failure){
                try{close.run();}catch(Throwable cleanup){failure.addSuppressed(cleanup);}
                if(failure instanceof RuntimeException runtime)throw runtime;
                throw new IllegalStateException("Native NPC first discovery failed",failure);
            }
        });
    }

    static final class Fixture extends NativeSocietyGodAcquisitionGameTests.Fixture {
        static final int CHECKPOINT_FILE_LIMIT=8*1024*1024;
        static final long CHECKPOINT_NBT_BUDGET=64L*1024*1024;
        static final int MAX_NATIVE_RETURN_RECOVERY_DAYS=7;
        static final int MAX_CUSTODY_DIAGNOSTIC_SNAPSHOTS=6;
        final List<SocietyHunterProfile> profiles=new ArrayList<>();
        final java.util.Map<String,java.util.Map<String,Long>> checkpointReads=new LinkedHashMap<>();
        java.util.Map<String,Object> firstMeleeGuardFailure=java.util.Map.of();
        java.util.Map<String,Object> firstUnavailableMeleeGeometry=java.util.Map.of();
        int unavailableMeleeObservations,meleeGeometryRecoveries;
        long firstMeleeGeometryRecovery=-1;
        boolean waitingForMeleeGeometry;
        long nativeCinematicWaits,lastAltarDefenseAttack=-1;
        int altarDefenseAttempts,altarDefenseHits,altarDefenseInvariantChecks;
        double altarDefenseDamage;
        LivingEntity altarDefenseTarget;
        java.util.function.Consumer<net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post> altarDefenseDamageObserver;
        java.util.Map<String,Object> firstAltarDefense=java.util.Map.of(),lastAltarDefense=java.util.Map.of();
        boolean altarDefenseLogged;
        record DefenseOrigin(UUID uuid,String instance,String encounter,String marker){}
        final java.util.Map<LivingEntity,DefenseOrigin> nativeDefenseBodies=new java.util.IdentityHashMap<>();
        boolean nativeDefenseOriginUnavailable;
        final java.util.Map<Integer,java.util.Map<String,Object>> latestAltarReadiness=new LinkedHashMap<>();
        java.util.Map<String,Object> firstUnreadyAltarSet=java.util.Map.of(),lastUnreadyAltarSet=java.util.Map.of();
        java.util.Map<String,Object> firstUnavailableAltarGeometry=java.util.Map.of();
        int unavailableAltarObservations,altarGeometryRecoveries;
        long firstAltarGeometryRecovery=-1;
        boolean waitingForAltarGeometry;
        int altarStandOffMoves;
        double largestAltarStandOffPlayerStep,largestAltarStandOffFinderStep;
        boolean altarNavigationLogged;
        java.util.Map<String,Object> firstAltarStandOff=java.util.Map.of(),lastAltarStandOff=java.util.Map.of();
        // This fallback only walks supported waypoints; altar selection remains
        // the unchanged native scan on a later ordinary fixture turn.
        static final int ALTAR_ROUTE_NODES=1024,ALTAR_ROUTE_EDGES=8192,ALTAR_ROUTE_WAYPOINTS=128;
        static final int ALTAR_ROUTE_FACES=128,ALTAR_ROUTE_LEVELS=16,ALTAR_ROUTE_ROWS=16;
        static final double ALTAR_SUPPORT_EPS=1.0e-6;
        final List<GroundSupport> altarGroundPath=new ArrayList<>();
        final List<Vec3> unavailableGroundGoals=new ArrayList<>();
        final List<java.util.Map<String,Object>> altarGroundSegments=new ArrayList<>();
        java.util.Map<String,Object> firstGroundPlan=java.util.Map.of(),lastGroundPlan=java.util.Map.of(),lastGroundWait=java.util.Map.of();
        GroundTransition altarGroundTransition;
        long lastGroundPlanTick=Long.MIN_VALUE,groundTransitionSequence;
        long minimumGroundPlanInterval=Long.MAX_VALUE,lastGroundMoveTick=Long.MIN_VALUE,minimumGroundMoveInterval=Long.MAX_VALUE;
        int groundPlans,groundMoves,groundInvalidations,groundWaits,groundProjections,groundCompletedTransitions;
        int groundMaxNodes,groundMaxEdges,groundMaxProbes,groundMaxWaypoints;
        double groundMaxSegment,groundMaxRise,groundMaxDrop,groundMaxFinderDisplacement;
        boolean groundRecoveryRequired,altarGroundLogged;
        GroundRecoveryObservation groundRecoveryObservation;
        NpcNativeMotionObservation nativeMotionObservation;
        NpcNativeMotionObservation.InputGuards nativeInputGuards;
        static final int ALTAR_FALL_WINDOWS=16,ALTAR_FALL_SEGMENTS=16;
        GroundFallRecovery altarFallRecovery;
        int groundFallSearches,groundFallQueries,groundFallMaxQueries,groundFallStarted,groundFallCompleted,groundFallInvalidations,groundFallMoves;
        long lastGroundFallSearchTick=Long.MIN_VALUE,lastGroundFallMove=Long.MIN_VALUE,minimumGroundFallSearch=Long.MAX_VALUE,minimumGroundFallMove=Long.MAX_VALUE;
        double groundFallMaximumSegment,groundFallMaximumDistance;
        java.util.Map<String,Object> firstGroundFallSearch=java.util.Map.of(),lastGroundFallSearch=java.util.Map.of();
        java.util.Map<String,Object> firstGroundFallSegment=java.util.Map.of(),lastGroundFallSegment=java.util.Map.of();
        java.util.Map<String,Object> firstGroundRecoveryRejection=java.util.Map.of(),lastGroundRecoveryRejection=java.util.Map.of();
        int groundRecoveryAttempts,groundRecoveryRejections,groundRecoveryObservationErrors;
        static final int GROUND_RECOVERY_SAMPLE_LIMIT=2,GROUND_RECOVERY_FACE_LIMIT=8,GROUND_RECOVERY_BYTES=6144;
        static final class GroundRecoveryObservation {
            final java.util.Map<String,Object> facts=new LinkedHashMap<>();
            final java.util.Map<String,Integer> guards=new LinkedHashMap<>();
            final List<java.util.Map<String,Object>> supports=new ArrayList<>(),descents=new ArrayList<>();
            java.util.Map<String,Object> firstFailure=java.util.Map.of(),lastFailure=java.util.Map.of(),pickables=java.util.Map.of(),blockFaces=java.util.Map.of();
            int supportQueries,descentCandidates;boolean blockQueryUsed;
        }
        record GroundSupport(Vec3 point,net.minecraft.world.phys.AABB shape){}
        static final class GroundFallRecovery {
            final int id,search;final Vec3 start,landing;final List<Vec3> segments;
            int next;
            GroundFallRecovery(int id,int search,Vec3 start,Vec3 landing,List<Vec3> segments){
                this.id=id;this.search=search;this.start=start;this.landing=landing;this.segments=List.copyOf(segments);
            }
            Vec3 expected(){return next==0?start:segments.get(next-1);}
        }
        record GroundNode(GroundSupport support,GroundNode parent,int length){}
        static final class GroundSearch {
            int nodes,expanded,edges,probes,faces,blocked;
            boolean limited;
        }
        static final class GroundTransition {
            final long id;final int plan;final Vec3 from,to;final double maxUpStep;
            final List<Vec3> segments;final String kind;int next;
            GroundTransition(long id,int plan,Vec3 from,Vec3 to,double maxUpStep,List<Vec3> segments,String kind){
                this.id=id;this.plan=plan;this.from=from;this.to=to;this.maxUpStep=maxUpStep;this.segments=List.copyOf(segments);this.kind=kind;
            }
            boolean projection(){return !kind.equals("standing_edge");}
            Vec3 expected(){return next==0?from:segments.get(next-1);}
        }
        final Set<HunterEntity> nativeHelpers=java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        record OriginalHelper(SocietyHunterProfile profile,NativeAegisDiscovery.NpcParty party){}
        final java.util.Map<HunterEntity,OriginalHelper> originalHelpers=new java.util.IdentityHashMap<>();
        final Set<HunterEntity> authorityControlHelpers=java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        final Set<Long> originalEntryChunks=new java.util.HashSet<>();
        Consumer<EntityJoinLevelEvent> helperObserver;
        Consumer<EntityLeaveLevelEvent> helperRemovalObserver;
        Consumer<LivingIncomingDamageEvent> helperSurvivalControl;
        final Set<String> protectedDamageTypes=new java.util.TreeSet<>();
        SocietyHunterProfile finderProfile;
        HunterEntity raidBody,homeBody;
        NativeAegisDiscovery.NpcParty admittedParty;
        Mob threat;
        CommerceState commerce;
        Lot frame,core,alternative;
        UUID originalDrop;
        long openingCycle,framePaid,npcGoldBeforeBid,usedAt,readyAt,uniqueRevision;
        int afterPhase,altarStrikes,npcRefusals,navigationSteps,protectedIncomingHits,peakFixtureTickets,navigationTicketsReleased;
        long lastNavigationTick=Long.MIN_VALUE;
        double largestNavigationStep;
        boolean copiedDropDenied,missingRosterDenied,nativeReturn,wardObserved,staleBearerDenied,tradeObserved;
        boolean playerCoreClearancePrepared;
        boolean companionsPausedForBoss,companionsResumed;
        boolean entryTicketsReleased,originalGateUnloaded,loadedGateContradictionDenied,missingWitnessDenied;
        boolean copiedBodyDenied,discardedBodyWitnessDenied,deadRosterDenied,duplicateRosterDenied,missingParticipantDenied,staleSessionDenied;
        boolean fundedEscrowReloaded,restoredEscrowReloaded,npcLedgerReloaded,retiredOriginalDenied;
        HunterEntity revokedHelper;
        HunterEntity discardedControlHelper;
        long gateUnloadTick,corePickupTick;
        long recoveryCycleBefore,recoveryCycleAfter,frameListedCycle;
        int returnInjuryDays,recoveryCycles;
        boolean returnInjured,returnRecoveryChecked,originalFrameHeldUntilRecovery;
        ItemStack usedBearer,prerequisiteFrame;
        int custodyDiagnosticSnapshots,custodyLoggedMilestone=-1,custodyScopedPortalCount=-1;
        long custodyDiagnosticStarted=-1,custodyObservedTick=-1,custodyPortalQueryTick=-1,custodyNavigationObservedTick=-1;
        String custodyWait="not_observed",custodyLoggedWait="",custodyNavigationWait="not_observed";
        ItemEntity custodyObservedDrop;
        NpcCoreCollectionObservation coreCollectionObservation;
        NpcEntrantCombatObservation entrantCombatObservation;
        NpcNativeSpawnProvenanceObservation.Scope spawnProvenance;
        java.util.Map<String,Object> discoveryEncounterControls=java.util.Map.of();
        int altarDefenseLedgerChecks,altarDefenseNativeNormalDeaths;
        java.util.Map<String,Object> firstAltarNormalDeath=java.util.Map.of(),lastAltarNormalDeath=java.util.Map.of();
        long lastEntrantAttack=-1;
        EntrantApproachObservation entrantApproachObservation;
        int entrantApproachCalls,entrantApproachCompleted,entrantApproachAborted,entrantApproachFailed,entrantApproachSelected,entrantApproachObservationErrors;
        boolean entrantApproachLogged;
        final java.util.Map<String,Integer> entrantApproachCounts=emptyEntrantApproachCounts(),entrantApproachFalseGuards=emptyEntrantApproachFalseGuards();
        java.util.Map<String,Object> firstEntrantApproachFailure=java.util.Map.of(),lastEntrantApproachFailure=java.util.Map.of();
        // A fallback only after the unchanged direct24 scan actually returns no candidate.
        // Its supported horizontal waypoints never authorize an attack; the original
        // native reach, sight, current-target and cooldown checks remain decisive.
        final List<GroundSupport> entrantDetourPath=new ArrayList<>();
        final Set<String> entrantDetourTriedGoals=new java.util.HashSet<>();
        LivingEntity entrantDetourTarget;
        GroundFallRecovery entrantDetourFall;
        long lastEntrantDetourPlan=Long.MIN_VALUE,lastEntrantDetourFallSearch=Long.MIN_VALUE,lastEntrantDetourMove=Long.MIN_VALUE;
        long entrantDetourMinPlan=Long.MAX_VALUE,entrantDetourMinFallSearch=Long.MAX_VALUE,entrantDetourMinMove=Long.MAX_VALUE;
        int entrantDetourPlans,entrantDetourMoves,entrantDetourWaits,entrantDetourInvalidations;
        int entrantDetourMaxNodes,entrantDetourMaxEdges,entrantDetourMaxProbes,entrantDetourMaxWaypoints;
        int entrantDetourFallSearches,entrantDetourFallWindows,entrantDetourFallMaxWindows;
        int entrantDetourFalls,entrantDetourFallsCompleted,entrantDetourFallsInvalidated,entrantDetourFallMoves,entrantDetourLevelMoves;
        double entrantDetourMaxSegment,entrantDetourMaxFall,entrantDetourMaxFinderDisplacement;
        boolean entrantDetourLogged;
        java.util.Map<String,Object> firstEntrantDetourPlan=java.util.Map.of(),lastEntrantDetourPlanFacts=java.util.Map.of();
        java.util.Map<String,Object> firstEntrantDetourMove=java.util.Map.of(),lastEntrantDetourMoveFacts=java.util.Map.of();
        java.util.Map<String,Object> firstEntrantDetourFallSearch=java.util.Map.of(),lastEntrantDetourFallSearchFacts=java.util.Map.of();
        java.util.Map<String,Object> lastEntrantDetourWait=java.util.Map.of();
        static final class EntrantApproachObservation {
            final java.util.Map<String,Object> facts=new LinkedHashMap<>();
            final java.util.Map<String,Integer> counts=emptyEntrantApproachCounts(),falseGuards=emptyEntrantApproachFalseGuards();
            java.util.Map<String,Object> candidate,volume,firstRejected=java.util.Map.of(),lastRejected=java.util.Map.of(),firstBlockedClip=java.util.Map.of();
            java.util.Map<String,Integer> volumeChecks;String volumeScope;int candidates;boolean completed;
        }
        static java.util.Map<String,Integer> emptyEntrantApproachCounts(){
            var values=new LinkedHashMap<String,Integer>();
            for(var key:List.of("outside_native_reach","endpoint_volume_refused","full_sweep_refused","native_clip_blocked","eligible"))values.put(key,0);
            return values;
        }
        static java.util.Map<String,Integer> emptyEntrantApproachFalseGuards(){
            var values=new LinkedHashMap<String,Integer>();
            for(var scope:List.of("endpoint","sweep"))for(var guard:List.of("room_min","room_max","core_clear","entities_loaded","entity_ticking","no_collision"))
                values.put(scope+"."+guard,0);
            return values;
        }
        List<Portal12Entity> custodyPortalSample=List.of();
        net.minecraft.world.phys.AABB custodyPortalQueryBounds;
        Vec3 custodyNavigationNext;
        boolean custodyNavigationEntitiesLoaded,custodyNavigationTicking,custodyNavigationTickingObserved;

        Fixture(GameTestHelper helper){super(helper);}
        @Override String runProperty(){return PROPERTY;}
        @Override String runDirectory(){return "gametest-npc-aegis-acquisition";}
        @Override Path evidenceFile(){return EVIDENCE;}
        @Override LivingEntity damageActor(){return raidBody;}
        @Override UUID finder(){return finderProfile.hunterId;}
        @Override ResourceKey<DamageType> attackType(){return DamageTypes.MOB_ATTACK;}
        @Override boolean nativeAttackFrame(StackWalker.StackFrame frame){
            return frame.getClassName().equals(Mob.class.getName())&&frame.getMethodName().equals("doHurtTarget");
        }
        DefenseOrigin defenseOrigin(LivingEntity body){
            var tag=body.getPersistentData();
            return new DefenseOrigin(body.getUUID(),tag.getString(DungeonMobLevelAdapter.INSTANCE_TAG),
                tag.getString(DungeonMobLevelAdapter.ENCOUNTER_TAG),tag.getString(DungeonMobLevelAdapter.MARKER_TAG));
        }
        void observeOriginalDefenseBody(EntityJoinLevelEvent event){
            if(event.getLevel()!=dungeon||!(event.getEntity() instanceof DungeonMobEntity body)
                    ||body.tier()==MobTier.BOSS||nativeDefenseOriginUnavailable)return;
            try{
                if(!body.getPersistentData().getBoolean(DungeonMobLevelAdapter.RUNTIME_SPAWN_TAG))return;
                var origin=defenseOrigin(body);
                if(origin.instance().isBlank()||origin.encounter().isBlank()||origin.marker().isBlank())return;
                boolean factory=StackWalker.getInstance().walk(frames->frames.anyMatch(frame->
                    frame.getClassName().equals(DungeonMobLevelAdapter.class.getName())&&frame.getMethodName().equals("spawnExact")));
                boolean nativeReload=event.loadedFromDisk()&&nativeDefenseBodies.entrySet().stream().anyMatch(entry->
                    entry.getKey()!=body&&entry.getKey().isRemoved()
                        &&entry.getKey().getRemovalReason()==Entity.RemovalReason.UNLOADED_TO_CHUNK
                        &&entry.getKey().getType()==body.getType()&&entry.getValue().equals(origin));
                if(factory||nativeReload){
                    if(nativeDefenseBodies.size()>=256&&!nativeDefenseBodies.containsKey(body))nativeDefenseOriginUnavailable=true;
                    else nativeDefenseBodies.put(body,origin);
                }
            }catch(RuntimeException failure){nativeDefenseOriginUnavailable=true;}
        }
        @Override void beforeEntry(){
            spawnProvenance=NpcNativeSpawnProvenanceObservation.open(dungeon,runId);
            commerce=SocietyServices.state(server).commerce();openingCycle=civic.data.getSimulationCycle();
            for(int i=0;i<8;i++){
                var p=new SocietyHunterProfile(UUID.randomUUID(),null,"Native Aegis party "+i,"S","Fighter");
                p.markIndependent();p.level=HunterProgressionRules.naturalMaxLevel(p.rank);p.potential=100;
                HunterProgressionRules.ensureAwakeningPowerModel(p);HunterProgressionRules.recalculatePower(p);
                p.marketGold=100_000;p.greed=20;p.aggression=0;
                civic.data.putHunterProfile(p);profiles.add(p);
                civic.countries.enroll(p.hunterId,false,"",hunter.player.getX(),hunter.player.getZ(),true,null,openingCycle);
                helper.assertTrue(p.isAvailableForPublicContract(home.getGameTime())&&HunterProgressionRules.rankScore(p.rank)==6,
                    "Each controlled helper stays within the real human S licence and native public-contract policy");
            }
            // Ordinary prerequisite stock only, explicitly provisioned before
            // any encounter. Actual escrow/payment transfers these originals.
            prerequisiteFrame=new ItemStack(ArtifactContent.AEGIS_FRAME.get());
            hunter.player.setItemInHand(InteractionHand.OFF_HAND,prerequisiteFrame);
            hunter.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(ArtifactContent.GUARDIAN_PENDANT.get()));
            helperObserver=event->{
                observeOriginalDefenseBody(event);
                if(event.getLevel()==dungeon&&event.getEntity() instanceof HunterEntity body
                    &&StackWalker.getInstance().walk(frames->frames.anyMatch(f->f.getClassName().equals(GateEntryManager.class.getName())
                        &&f.getMethodName().equals("spawnRaidHelpers"))))nativeHelpers.add(body);
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,EntityJoinLevelEvent.class,helperObserver);
            // Native identity synchronization deliberately clears a helper's
            // Invulnerable flag. Keep the already-disclosed survival fixture
            // at the actual incoming-damage boundary for these exact bodies;
            // never modify damage received by the boss or recreate a helper.
            helperSurvivalControl=event->{
                if(event.getEntity()==homeBody||event.getEntity() instanceof HunterEntity body&&nativeHelpers.contains(body)){
                    protectedIncomingHits++;protectedDamageTypes.add(event.getSource().getMsgId());event.setCanceled(true);
                }
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,false,LivingIncomingDamageEvent.class,helperSurvivalControl);
            helperRemovalObserver=event->{
                if(event.getEntity()==raidBody)LogUtils.getLogger().info("HG_NPC_ORIGINAL_HELPER_REMOVED {} caller={}",status(),
                    StackWalker.getInstance().walk(frames->frames.limit(32).map(Object::toString).toList()));
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,EntityLeaveLevelEvent.class,helperRemovalObserver);
            altarDefenseDamageObserver=event->{
                if(altarDefenseTarget!=null&&event.getEntity()==altarDefenseTarget
                        &&event.getSource().getEntity()==hunter.player&&event.getSource().getDirectEntity()==hunter.player
                        &&event.getSource().is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK)&&event.getNewDamage()>0){
                    altarDefenseHits++;altarDefenseDamage+=event.getNewDamage();
                }
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,
                net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post.class,altarDefenseDamageObserver);
            nativeMotionObservation=NpcNativeMotionObservation.watch(this);
        }
        @Override void confirmEntry(){
            GateEntryManager.handleAction(hunter.player,gate.getStringUUID(),"public_team");
            var pending=hunter.player.getPersistentData().getList("hs_gate_pending_helpers",Tag.TAG_COMPOUND);
            helper.assertTrue(pending.size()>=8,"The actual God public-party assessment selects its required native helpers");
            GateEntryManager.handleAction(hunter.player,gate.getStringUUID(),"confirm_public_team");
            helper.assertTrue(hunter.player.getPersistentData().getString("hs_active_gate_party_type").equals("PUBLIC_PARTY"),
                "The admitted native party is a real public roster, never a fabricated NPC God entrant");
        }
        @Override boolean readyForBoss(){
            spawnProvenance.bind(instance.id());
            var rows=hunter.player.getPersistentData().getList("hs_active_gate_npcs",Tag.TAG_COMPOUND);
            if(rows.size()<8)return false;
            if(raidBody!=null)return true;
            for(int i=0;i<rows.size();i++){
                var row=rows.getCompound(i);
                if(!row.hasUUID("id")||!row.hasUUID("profile")||!(dungeon.getEntity(row.getUUID("id")) instanceof HunterEntity body))return false;
                helper.assertTrue(nativeHelpers.contains(body),"Only the donor's observed actual helper spawn supplies raid bodies");
                var p=civic.data.getHunterProfile(row.getUUID("profile"));
                var party=NativeAegisDiscovery.npcParty(body,instance.id());
                helper.assertTrue(p!=null&&party!=null&&party.finder().equals(p.hunterId)&&party.body().equals(body.getUUID()),
                    "Each original helper begins with its exact native profile and private admission before the boss-only pause");
                originalHelpers.put(body,new OriginalHelper(p,party));
                if(raidBody==null&&profiles.contains(p)){raidBody=body;finderProfile=p;}
                // The fixture moves directly to the original boss room. Keep
                // these same native bodies loaded until their own combat move;
                // never recreate a helper after chunk unload or native removal.
                force(body.chunkPosition().x,body.chunkPosition().z);
                originalEntryChunks.add(body.chunkPosition().toLong());
                body.setInvulnerable(true); // Controlled helper survival, never boss state or damage.
            }
            helper.assertTrue(raidBody!=null,"A controlled naturally bounded S helper was selected by native matchmaking");
            helper.assertTrue(originalEntryChunks.size()<=4,"The native radius-bounded helper entry occupies at most four pinned chunks");
            for(var body:nativeHelpers)if(body!=raidBody)body.setNoAi(true);
            companionsPausedForBoss=nativeHelpers.stream().filter(body->body!=raidBody).allMatch(HunterEntity::isNoAi);
            helper.assertTrue(companionsPausedForBoss,"Every nonwinning original helper is paused through the attributed boss kill");
            admittedParty=NativeAegisDiscovery.npcParty(raidBody,instance.id());
            helper.assertTrue(admittedParty!=null
                    &&!instance.participants().contains(finderProfile.hunterId),
                "The exact helper is authorized through the actual player participant and native roster, without adding an NPC participant");
            revokedHelper=nativeHelpers.stream().filter(body->body!=raidBody).findFirst().orElseThrow();
            authorityControlHelpers.add(revokedHelper);
            revokedHelper.setNoAi(false);
            helper.assertTrue(NativeAegisDiscovery.npcParty(revokedHelper,instance.id())!=null,
                "A second actual native body begins with its own witnessed admission");
            var originalParty=gate.getPersistentData().getUUID("hs_raid_party_id");
            try{
                gate.getPersistentData().putUUID("hs_raid_party_id",UUID.randomUUID());
                loadedGateContradictionDenied=NativeAegisDiscovery.npcParty(revokedHelper,instance.id())==null;
            }finally{gate.getPersistentData().putUUID("hs_raid_party_id",originalParty);}
            helper.assertTrue(loadedGateContradictionDenied&&NativeAegisDiscovery.npcParty(revokedHelper,instance.id())==null
                    &&admittedParty.equals(NativeAegisDiscovery.npcParty(raidBody,instance.id())),
                "Contradictory loaded gate authority revokes only the probed body, never falling back to its old witness");
            revokedHelper.setNoAi(true);
            return true;
        }
        @Override boolean moveToEncounter(Vec3 position)throws Exception{
            if(!moveWithinOriginalParty(position))return false;
            if(!entryTicketsReleased){
                helper.assertTrue(home.getEntity(gate.getUUID())==gate
                        &&gate.chunkPosition().getChessboardDistance(new ChunkPos(home.getSharedSpawnPos()))>16,
                    "The original civic entry is a genuinely remote loaded gate before fixture ticket release");
                NativeSocietyGateRightsGameTests.restoreTheFixtureRegionTickets(home);
                entryTicketsReleased=true;
            }
            if(!gateAbsent())return false;
            if(!originalGateUnloaded){
                helper.assertTrue(gate.isRemoved()&&gate.getRemovalReason()==Entity.RemovalReason.UNLOADED_TO_CHUNK,
                    "The original gate actually unloads to its native chunk save, without discard or replacement");
                originalGateUnloaded=true;gateUnloadTick=home.getGameTime();
                unloadedAuthorityControls();
            }
            return true;
        }
        boolean gateAbsent(){
            var chunk=gate.chunkPosition();
            return home.getEntity(gate.getUUID())==null&&!home.areEntitiesLoaded(chunk.toLong())
                &&!home.getChunkSource().hasChunk(chunk.x,chunk.z)&&!home.getForcedChunks().contains(chunk.toLong());
        }
        void unloadedAuthorityControls(){
            helper.assertTrue(gateAbsent()&&admittedParty.equals(NativeAegisDiscovery.npcParty(raidBody,instance.id())),
                "The original body keeps its live witnessed native admission after actual source gate and chunk unload");
            revokedHelper.setNoAi(false);
            missingWitnessDenied=NativeAegisDiscovery.npcParty(revokedHelper,instance.id())==null;
            revokedHelper.setNoAi(true);
            var active=hunter.player.getPersistentData();
            var exactRows=active.getList("hs_active_gate_npcs",Tag.TAG_COMPOUND).copy();
            try{
                var dead=exactRows.copy();
                for(int i=0;i<dead.size();i++)if(dead.getCompound(i).getUUID("id").equals(raidBody.getUUID()))dead.getCompound(i).putBoolean("dead",true);
                active.put("hs_active_gate_npcs",dead);
                deadRosterDenied=NativeAegisDiscovery.npcParty(raidBody,instance.id())==null;
                var duplicate=exactRows.copy();
                for(int i=0;i<exactRows.size();i++)if(exactRows.getCompound(i).getUUID("id").equals(raidBody.getUUID()))duplicate.add(exactRows.getCompound(i).copy());
                active.put("hs_active_gate_npcs",duplicate);
                duplicateRosterDenied=NativeAegisDiscovery.npcParty(raidBody,instance.id())==null;
            }finally{active.put("hs_active_gate_npcs",exactRows.copy());}
            helper.assertTrue(instance.removeParticipant(hunter.player.getUUID()),"The negative control removes the actual player participant once");
            try{missingParticipantDenied=NativeAegisDiscovery.npcParty(raidBody,instance.id())==null;}
            finally{helper.assertTrue(instance.addParticipant(hunter.player.getUUID()),"The exact original participant is restored after synchronous refusal");}
            var forged=(HunterEntity)raidBody.getType().create(dungeon);
            helper.assertTrue(forged!=null,"The forged-body negative control has a distinct physical body");
            forged.setPos(raidBody.position());forged.getPersistentData().merge(raidBody.getPersistentData().copy());
            helper.assertTrue(dungeon.addFreshEntity(forged),"The copied-tag body enters the actual native entity lookup");
            try{
                var forgedRows=exactRows.copy();
                for(int i=0;i<forgedRows.size();i++)if(forgedRows.getCompound(i).getUUID("id").equals(raidBody.getUUID()))
                    forgedRows.getCompound(i).putUUID("id",forged.getUUID());
                active.put("hs_active_gate_npcs",forgedRows);
                copiedBodyDenied=NativeAegisDiscovery.npcParty(forged,instance.id())==null;
            }finally{active.put("hs_active_gate_npcs",exactRows.copy());forged.discard();}
            var otherBodies=nativeHelpers.stream().filter(body->body!=raidBody&&body!=revokedHelper).limit(2).toList();
            helper.assertTrue(otherBodies.size()==2,"Native active-session refusals use two other original helpers");
            authorityControlHelpers.addAll(otherBodies);
            staleSessionDenied=true;
            var keys=List.of("hs_active_gate_party_id","slr_dungeon_instance");
            for(int i=0;i<keys.size();i++){
                var other=otherBodies.get(i);other.setNoAi(false);
                helper.assertTrue(NativeAegisDiscovery.npcParty(other,instance.id())!=null,"Each active-session control begins with its own original witness");
                String key=keys.get(i);Tag exact=active.get(key).copy();
                try{active.remove(key);staleSessionDenied&=NativeAegisDiscovery.npcParty(other,instance.id())==null;}
                finally{active.put(key,exact);}
                staleSessionDenied&=NativeAegisDiscovery.npcParty(other,instance.id())==null;
                other.setNoAi(true);
            }
            var retired=nativeHelpers.stream().filter(body->body!=raidBody&&body!=revokedHelper&&!otherBodies.contains(body))
                .findFirst().orElseThrow();
            authorityControlHelpers.add(retired);
            discardedControlHelper=retired;
            retired.setNoAi(false);
            helper.assertTrue(NativeAegisDiscovery.npcParty(retired,instance.id())!=null,
                "The lifetime negative control begins with another real native admitted body");
            var copiedTags=retired.getPersistentData().copy();UUID retiredId=retired.getUUID();retired.discard();
            var replacement=(HunterEntity)retired.getType().create(dungeon);
            helper.assertTrue(replacement!=null&&retired.getRemovalReason()==Entity.RemovalReason.DISCARDED,
                "The actual native entity discard ends the original body's lifetime");
            replacement.setUUID(retiredId);replacement.setPos(hunter.player.position());replacement.getPersistentData().merge(copiedTags);
            helper.assertTrue(dungeon.addFreshEntity(replacement),"A distinct negative-control object can carry the retired UUID and copied native tags");
            try{discardedBodyWitnessDenied=NativeAegisDiscovery.npcParty(replacement,instance.id())==null;}
            finally{replacement.discard();}
            helper.assertTrue(missingWitnessDenied&&deadRosterDenied&&duplicateRosterDenied&&missingParticipantDenied
                    &&copiedBodyDenied&&discardedBodyWitnessDenied&&staleSessionDenied&&admittedParty.equals(NativeAegisDiscovery.npcParty(raidBody,instance.id()))
                    &&gateAbsent(),
                "Unloaded gate access needs the original private body/session witness and every current native roster/participant fact; tags or stale authority cannot restore it");
            LogUtils.getLogger().info("HG_NPC_UNLOADED_ADMISSION_CONTROLS_PASSED gate={} body={} instance={} loaded=false forced=false removal={} negative_controls=passed",
                gate.getUUID(),raidBody.getUUID(),instance.id(),gate.getRemovalReason());
        }
        boolean moveWithinOriginalParty(Vec3 position)throws Exception{
            return moveWithinOriginalParty(position,true);
        }
        boolean moveWithinOriginalParty(Vec3 position,boolean moveOriginalBody)throws Exception{
            // Native entry transition tracking intentionally retires helpers
            // after a large player teleport. Exercise controlled navigation in
            // small per-tick steps, without rewriting that native tracking or
            // selecting a replacement body after a transition.
            helper.assertTrue(raidBody!=null&&raidBody.isAlive()&&!raidBody.isRemoved()
                    &&dungeon.getEntity(raidBody.getUUID())==raidBody&&admittedParty.body().equals(raidBody.getUUID())
                    &&hunter.player.getPersistentData().hasUUID("hs_active_gate_party_id")
                    &&admittedParty.party().equals(hunter.player.getPersistentData().getUUID("hs_active_gate_party_id")),
                "Controlled navigation retains the exact original live native helper and admitted party: "+status());
            var delta=position.subtract(hunter.player.position());double distance=delta.length();
            if(distance<.001)return true;
            long now=home.getGameTime();if(lastNavigationTick==now){
                if(stage==5&&afterPhase==0)custodyNavigationWait="already_moved_this_tick";
                return false;
            }
            double step=Math.min(4,distance);
            Vec3 next=hunter.player.position().add(delta.scale(step/distance));
            var chunk=new ChunkPos(BlockPos.containing(next));releaseOldNavigationTickets(chunk.toLong());force(chunk.x,chunk.z);
            boolean entitiesLoaded=dungeon.areEntitiesLoaded(chunk.toLong());
            boolean entityTicking=entitiesLoaded&&dungeon.isPositionEntityTicking(BlockPos.containing(next));
            if(stage==5&&afterPhase==0){
                custodyNavigationObservedTick=now;custodyNavigationNext=next;
                custodyNavigationEntitiesLoaded=entitiesLoaded;custodyNavigationTicking=entityTicking;
                custodyNavigationTickingObserved=entitiesLoaded;
                custodyNavigationWait=entityTicking?"advancing_original_party":"next_chunk_not_entity_ready";
            }
            if(!entitiesLoaded||!entityTicking)return false;
            super.move(next);
            // Keep this exact original body in the prepared footprint, so its
            // ordinary FollowOwnerGoal never jumps into an untracked section.
            // This is navigation only: no body recreation, AI privilege or
            // native transition-state override is used.
            if(moveOriginalBody){
                raidBody.getNavigation().stop();raidBody.teleportTo(next.x,next.y,next.z);raidBody.setDeltaMovement(Vec3.ZERO);
            }
            lastNavigationTick=now;navigationSteps++;largestNavigationStep=Math.max(largestNavigationStep,step);
            return distance<=4;
        }
        @Override void force(int x,int z){
            super.force(x,z);peakFixtureTickets=Math.max(peakFixtureTickets,tickets.size());
        }
        void releaseOldNavigationTickets(long destination){
            releaseOldNavigationTickets(destination,originalAltarTicketChunks());
        }
        void releaseOldNavigationTickets(long destination,java.util.Set<Long> altarChunks){
            var retained=new java.util.HashSet<Long>(originalEntryChunks);
            retained.add(destination);retained.add(hunter.player.chunkPosition().toLong());retained.add(raidBody.chunkPosition().toLong());
            if(lair!=null)for(int x=lair.bounds().min().getX()>>4;x<=lair.bounds().max().getX()>>4;x++)
                for(int z=lair.bounds().min().getZ()>>4;z<=lair.bounds().max().getZ()>>4;z++)retained.add(ChunkPos.asLong(x,z));
            retained.addAll(altarChunks);
            retained.addAll(originalPostCombatTicketChunks());
            helper.assertTrue(retained.size()<=16,"The complete original entry, boss, live altar and next-move footprints fit the unchanged sixteen-ticket bound");
            for(long key:List.copyOf(tickets.keySet()))if(!retained.contains(key)&&!tickets.get(key)){
                var old=new ChunkPos(key);dungeon.setChunkForced(old.x,old.z,false);tickets.remove(key);navigationTicketsReleased++;
            }
        }
        java.util.Set<Long> originalPostCombatTicketChunks(){
            if(stage!=5||afterPhase!=0||core!=null||raidBody==null||!raidBody.isAlive()||raidBody.isRemoved()
                    ||raidBody.level()!=dungeon||dungeon.getEntity(raidBody.getUUID())!=raidBody)return java.util.Set.of();
            var chunks=new java.util.HashSet<Long>();chunks.add(raidBody.chunkPosition().toLong());
            var target=raidBody.getTarget();
            if(target!=null){
                var facts=entrantTarget(target).facts();
                boolean original=true;
                for(String key:List.of("post_boss","nonboss","current_finder_target","alive","exact_loaded","native_hostile",
                        "instance_matches","origin_encounter_present","origin_marker_unique"))
                    original&=Boolean.TRUE.equals(facts.get(key));
                if(original)chunks.add(target.chunkPosition().toLong());
            }
            return java.util.Set.copyOf(chunks);
        }
        void prepareOriginalPostCombatTickets(){
            var chunks=originalPostCombatTicketChunks();
            releaseOldNavigationTickets(hunter.player.chunkPosition().toLong());
            // The native helper may chase a real same-instance hallway body.
            // Loaded is not entity-ticking: keep only those two exact original
            // actor chunks in the existing bounded footprint. This grants no
            // player attack outside the lair and changes no native target/AI.
            for(long key:chunks)if(!tickets.containsKey(key)){
                LogUtils.getLogger().info("HG_NPC_ORIGINAL_COMBAT_CHUNK_PREPARATION game_time={} chunk={} fixture_tickets_before={}",
                    home.getGameTime(),key,tickets.size());
                force(ChunkPos.getX(key),ChunkPos.getZ(key));
            }
            // Existing native guards still await actual entity-ticking state.
        }
        java.util.Set<Long> originalAltarTicketChunks(){
            // Native altars can straddle the authored room's chunk boundary.
            // Only the current live original boss's already-loaded exact bodies
            // may extend this fixture's existing bounded ticket footprint.
            if(stage!=4||!(boss instanceof DungeonMobEntity god)||!god.isAlive()
                    ||god.level()!=dungeon||dungeon.getEntity(god.getUUID())!=god)return java.util.Set.of();
            var chunks=new java.util.HashSet<Long>();
            for(var target:originalLiveAltars(god)){
                var altar=target.body();
                if(altar.level()==dungeon&&dungeon.getEntity(altar.getUUID())==altar
                        &&DivineAltars.interaction(god,target.index())==altar
                        &&dungeon.areEntitiesLoaded(altar.chunkPosition().toLong()))
                    chunks.add(altar.chunkPosition().toLong());
            }
            return java.util.Set.copyOf(chunks);
        }
        void prepareOriginalAltarTickets(){
            var chunks=originalAltarTicketChunks();
            // Recompute from live originals so removed/replaced altars do not
            // retain stale owned tickets. Normal movement retains the same set.
            releaseOldNavigationTickets(hunter.player.chunkPosition().toLong(),chunks);
            for(long key:chunks)if(!tickets.containsKey(key)){
                LogUtils.getLogger().info("HG_NPC_ORIGINAL_ALTAR_CHUNK_PREPARATION game_time={} chunk={} fixture_tickets_before={}",
                    home.getGameTime(),key,tickets.size());
                force(ChunkPos.getX(key),ChunkPos.getZ(key));
            }
            // A ticket request is not readiness. originalAltarReady still waits
            // for the actual native entity-ticking predicate on later ticks.
        }
        record AltarTarget(Entity body,int index){}
        record AltarChoice(AltarTarget target,Vec3 position,boolean centerAim){}
        record AltarRay(Vec3 eye,Vec3 end,net.minecraft.world.phys.BlockHitResult block,
                net.minecraft.world.phys.EntityHitResult entity,double range,boolean selectable){}
        double originalAltarReach(){return Math.min(3,hunter.player.entityInteractionRange());}
        List<AltarTarget> originalLiveAltars(DungeonMobEntity god){
            int count=DivineAltars.altarCount(god);
            helper.assertTrue(count<=4,"The pinned native God altar inventory stays within its original four bodies");
            var values=new ArrayList<AltarTarget>();
            for(int i=0;i<count;i++){
                var body=DivineAltars.interaction(god,i);
                if(body!=null&&!body.isRemoved())values.add(new AltarTarget(body,i));
            }
            return values;
        }
        boolean originalAltarReady(DungeonMobEntity god,AltarTarget target){
            var altar=target.body();
            // Preserve the original short-circuit order and actual returns. A
            // later missing predicate is unevaluated, never an inferred refusal.
            var checks=new LinkedHashMap<String,Object>();boolean ready=!altar.isRemoved();checks.put("not_removed",ready);
            if(ready){ready=altar.level()==dungeon;checks.put("original_dimension",ready);}
            if(ready){ready=dungeon.getEntity(altar.getUUID())==altar;checks.put("original_loaded_identity",ready);}
            if(ready){ready=DivineAltars.interaction(god,target.index())==altar;checks.put("original_native_altar_return",ready);}
            if(ready){ready=dungeon.areEntitiesLoaded(altar.chunkPosition().toLong());checks.put("entities_loaded",ready);}
            if(ready){ready=dungeon.isPositionEntityTicking(altar.blockPosition());checks.put("entity_ticking",ready);}
            var facts=new LinkedHashMap<String,Object>();facts.put("altar_index",target.index());facts.put("altar",altar.getStringUUID());
            facts.put("position",coordinates(altar.position()));facts.put("original_returns",checks);facts.put("ready",ready);
            facts.put("game_time",home.getGameTime());facts.put("combat_elapsed_ticks",home.getGameTime()-stageTick);
            facts.put("observed_chunk",altar.chunkPosition().toLong());facts.put("fixture_ticket_listed",tickets.containsKey(altar.chunkPosition().toLong()));
            latestAltarReadiness.put(target.index(),java.util.Map.copyOf(facts));return ready;
        }
        boolean clearAltarVolume(Entity moving,net.minecraft.world.phys.AABB volume){
            var min=BlockPos.containing(volume.minX,volume.minY,volume.minZ);
            var max=BlockPos.containing(Math.nextDown(volume.maxX),Math.nextDown(volume.maxY),Math.nextDown(volume.maxZ));
            if(!observeGroundRecoveryGuard("body_room_min",volume,0,lair.bounds().contains(min))
                    ||!observeGroundRecoveryGuard("body_room_max",volume,0,lair.bounds().contains(max)))return false;
            for(int x=min.getX()>>4;x<=max.getX()>>4;x++)for(int z=min.getZ()>>4;z<=max.getZ()>>4;z++)
                if(!observeGroundRecoveryGuard("body_entities_loaded",volume,ChunkPos.asLong(x,z),dungeon.areEntitiesLoaded(ChunkPos.asLong(x,z)))
                        ||!observeGroundRecoveryGuard("body_entity_ticking",volume,ChunkPos.asLong(x,z),dungeon.isPositionEntityTicking(new BlockPos(x<<4,min.getY(),z<<4))))return false;
            return observeGroundRecoveryCollision(moving,volume,dungeon.noCollision(moving,volume));
        }
        boolean clearAltarPlayerPoint(net.minecraft.world.phys.AABB volume,Entity originalAltar){
            if(!clearAltarVolume(hunter.player,volume))return false;
            var overlaps=dungeon.getEntities(hunter.player,volume,other->other!=originalAltar&&!other.isSpectator()
                &&other.isPickable()&&other.getBoundingBox().intersects(volume));
            return observeGroundRecoveryPickables(volume,overlaps);
        }
        Vec3 altarAim(Entity altar,Vec3 eyes,boolean center){
            var bounds=altar.getBoundingBox();
            if(center)return new Vec3((bounds.minX+bounds.maxX)*.5,(bounds.minY+bounds.maxY)*.5,(bounds.minZ+bounds.maxZ)*.5);
            double ix=Math.min(.01,bounds.getXsize()*.25),iy=Math.min(.01,bounds.getYsize()*.25),iz=Math.min(.01,bounds.getZsize()*.25);
            return new Vec3(Math.max(bounds.minX+ix,Math.min(bounds.maxX-ix,eyes.x)),
                Math.max(bounds.minY+iy,Math.min(bounds.maxY-iy,eyes.y)),Math.max(bounds.minZ+iz,Math.min(bounds.maxZ-iz,eyes.z)));
        }
        AltarRay originalAltarRay(Entity altar,Vec3 position,boolean center,boolean actualPlayerAim){
            double range=originalAltarReach();var eyes=position.add(0,hunter.player.getEyeHeight(),0);
            var aim=altarAim(altar,eyes,center);var direction=NativeAltarAim.direction(hunter.player,eyes,aim);
            net.minecraft.world.phys.BlockHitResult block;Vec3 end;
            if(actualPlayerAim){
                hunter.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,aim);
                var predicted=direction;
                eyes=hunter.player.getEyePosition();direction=hunter.player.getViewVector(1);
                helper.assertTrue(direction.equals(predicted),"The fixture predicts the exact real native float view direction before the unchanged player pick");
                end=eyes.add(direction.scale(range));
                block=(net.minecraft.world.phys.BlockHitResult)hunter.player.pick(range,1,false);
            }else{
                end=eyes.add(direction.scale(range));
                block=dungeon.clip(new net.minecraft.world.level.ClipContext(eyes,end,
                    net.minecraft.world.level.ClipContext.Block.OUTLINE,net.minecraft.world.level.ClipContext.Fluid.NONE,hunter.player));
            }
            double blockDistance=eyes.distanceToSqr(block.getLocation());
            var playerBounds=hunter.player.getBoundingBox().move(position.subtract(hunter.player.position()));
            var hit=net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(hunter.player,eyes,end,
                playerBounds.expandTowards(direction.scale(range)).inflate(1),entity->!entity.isSpectator()&&entity.isPickable(),blockDistance);
            boolean selected=hit!=null&&hit.getEntity()==altar&&eyes.distanceToSqr(hit.getLocation())<blockDistance
                &&eyes.distanceToSqr(hit.getLocation())<range*range&&altar.getBoundingBox().distanceToSqr(eyes)<range*range;
            return new AltarRay(eyes,end,block,hit,range,selected);
        }
        java.util.Map<String,Object> altarRayFacts(AltarTarget target,Vec3 position,boolean center,AltarRay ray){
            var facts=new LinkedHashMap<String,Object>();facts.put("altar_index",target.index());facts.put("altar",target.body().getStringUUID());
            facts.put("candidate",coordinates(position));facts.put("aim_mode",center?"body_center":"nearest_inset_body_point");
            facts.put("eye",coordinates(ray.eye()));facts.put("end",coordinates(ray.end()));facts.put("range",ray.range());
            facts.put("block_type",ray.block().getType().name());facts.put("block_hit",coordinates(ray.block().getLocation()));
            var block=ray.block().getBlockPos();facts.put("block_position",List.of(block.getX(),block.getY(),block.getZ()));
            facts.put("block_face",ray.block().getDirection().name());facts.put("block_inside",ray.block().isInside());
            facts.put("native_entity_hit",ray.entity()!=null);facts.put("selected_original_altar",ray.selectable());
            if(ray.entity()!=null){
                var entity=ray.entity().getEntity();facts.put("hit_entity",entity.getStringUUID());facts.put("hit_entity_type",entity.getType().toString());
                facts.put("entity_hit_position",coordinates(ray.entity().getLocation()));facts.put("hit_entity_bounds",boxCoordinates(entity.getBoundingBox()));
            }
            return facts;
        }
        AltarChoice altarApproach(DungeonMobEntity god,List<AltarTarget> altars){
            if(altars.isEmpty())return null;
            double range=originalAltarReach();var candidates=new ArrayList<AltarChoice>();
            helper.assertTrue(Double.isFinite(range)&&range>.05,
                "The original altar search uses a finite positive native player reach capped at the original three metres");
            int[] counts=new int[7],retained=new int[4];int[][] perAltar=new int[4][7];boolean[] ready=new boolean[4];
            var blocked=new ArrayList<java.util.Map<String,Object>>();
            for(var target:altars){
                ready[target.index()]=originalAltarReady(god,target);
                if(!ready[target.index()]){counts[0]++;continue;}
                var bounds=target.body().getBoundingBox();double cx=(bounds.minX+bounds.maxX)*.5,cz=(bounds.minZ+bounds.maxZ)*.5;
                candidates.add(new AltarChoice(target,hunter.player.position(),false));perAltar[target.index()][0]++;
                for(double height:new double[]{0,.75,1.5})for(double distance:new double[]{range*.5,range-.05})
                    for(var offset:List.of(new Vec3(1,0,0),new Vec3(-1,0,0),new Vec3(0,0,1),new Vec3(0,0,-1),
                            new Vec3(1,0,1),new Vec3(-1,0,1),new Vec3(1,0,-1),new Vec3(-1,0,-1))){
                        var direction=offset.normalize();
                        double edgeX=offset.x>0?bounds.maxX:offset.x<0?bounds.minX:cx;
                        double edgeZ=offset.z>0?bounds.maxZ:offset.z<0?bounds.minZ:cz;
                        candidates.add(new AltarChoice(target,new Vec3(edgeX+direction.x*distance,bounds.minY+height,edgeZ+direction.z*distance),false));
                        perAltar[target.index()][0]++;
                    }
            }
            candidates.sort(java.util.Comparator.comparingDouble((AltarChoice value)->value.position().distanceToSqr(hunter.player.position()))
                .thenComparingInt(value->value.target().index()));
            for(var candidate:candidates){
                var position=candidate.position();var altar=candidate.target().body();var delta=position.subtract(hunter.player.position());
                var local=perAltar[candidate.target().index()];
                var eyes=position.add(0,hunter.player.getEyeHeight(),0);var moved=hunter.player.getBoundingBox().move(delta);
                if(altar.getBoundingBox().distanceToSqr(eyes)>=range*range){counts[1]++;local[1]++;continue;}
                // The controller advances at most four metres. Its actual next
                // body must clear pickable entities too, not just the final aim point.
                if(!NativeAltarStep.clearEndpoints(hunter.player.position(),position,point->
                        clearAltarPlayerPoint(altarGroundBox(point),altar))){counts[2]++;local[2]++;continue;}
                if(!clearAltarVolume(hunter.player,hunter.player.getBoundingBox().expandTowards(delta))){counts[3]++;local[3]++;continue;}
                for(boolean center:new boolean[]{false,true}){
                    var ray=originalAltarRay(altar,position,center,false);counts[4]++;local[4]++;
                    if(ray.selectable()){
                        counts[5]++;local[5]++;if(waitingForAltarGeometry){
                            waitingForAltarGeometry=false;altarGeometryRecoveries++;
                            if(firstAltarGeometryRecovery<0){
                                firstAltarGeometryRecovery=home.getGameTime()-startedTick;
                                LogUtils.getLogger().info("HG_NPC_ALTAR_GEOMETRY_AVAILABLE observations={} recoveries={} elapsed_ticks={}",
                                    unavailableAltarObservations,altarGeometryRecoveries,firstAltarGeometryRecovery);
                            }
                        }
                        return new AltarChoice(candidate.target(),position,center);
                    }
                    if(retained[candidate.target().index()]++<2)blocked.add(altarRayFacts(candidate.target(),position,center,ray));
                }
                counts[6]++;local[6]++;
            }
            // One unavailable observation describes the whole original-altar scan,
            // never an individual rejection before a later altar is selectable.
            unavailableAltarObservations++;waitingForAltarGeometry=true;
            if(firstUnavailableAltarGeometry.isEmpty()&&!altars.isEmpty()){
                var target=altars.getFirst();var altar=target.body();var facts=new LinkedHashMap<String,Object>();
                facts.put("elapsed_ticks",home.getGameTime()-startedTick);facts.put("combat_elapsed_ticks",home.getGameTime()-stageTick);
                facts.put("instance",instance.id().toString());facts.put("npc_body",raidBody.getStringUUID());
                facts.put("player",hunter.player.getStringUUID());facts.put("boss",boss.getStringUUID());facts.put("altar",altar.getStringUUID());
                facts.put("altar_index",target.index());facts.put("altar_count",DivineAltars.altarCount(god));
                facts.put("original_altar",DivineAltars.interaction(god,target.index())==altar);
                facts.put("altar_loaded",dungeon.getEntity(altar.getUUID())==altar);facts.put("altar_removed",altar.isRemoved());
                facts.put("npc_position",coordinates(raidBody.position()));facts.put("player_position",coordinates(hunter.player.position()));
                facts.put("boss_position",coordinates(boss.position()));facts.put("altar_position",coordinates(altar.position()));
                facts.put("npc_eye",coordinates(raidBody.getEyePosition()));facts.put("player_eye",coordinates(hunter.player.getEyePosition()));
                facts.put("boss_eye",coordinates(boss.getEyePosition()));facts.put("altar_eye",coordinates(altar.getEyePosition()));
                facts.put("npc_bounds",boxCoordinates(raidBody.getBoundingBox()));facts.put("player_bounds",boxCoordinates(hunter.player.getBoundingBox()));
                facts.put("boss_bounds",boxCoordinates(boss.getBoundingBox()));facts.put("altar_bounds",boxCoordinates(altar.getBoundingBox()));
                facts.put("player_pose",hunter.player.getPose().name());facts.put("npc_eye_height",raidBody.getEyeHeight());
                facts.put("player_eye_height",hunter.player.getEyeHeight());facts.put("native_player_range",hunter.player.entityInteractionRange());
                facts.put("original_capped_range",range);facts.put("lair_min",List.of(lair.bounds().min().getX(),lair.bounds().min().getY(),lair.bounds().min().getZ()));
                facts.put("lair_max",List.of(lair.bounds().max().getX(),lair.bounds().max().getY(),lair.bounds().max().getZ()));
                facts.put("boss_alive",boss.isAlive());facts.put("boss_no_ai",boss instanceof Mob mob&&mob.isNoAi());
                facts.put("npc_body_loaded",dungeon.getEntity(raidBody.getUUID())==raidBody);
                facts.put("altar_open",DivineAltars.isOpen(god));facts.put("native_window_ticks_left",DivineAltars.windowTicksLeft(god));
                facts.put("selection_policy","original_native_body_pick_and_bounded_ordinary_navigation");
                facts.put("candidates",java.util.Map.of("positions_per_altar_max",49,"positions",candidates.size(),
                    "unready_altars",counts[0],"outside_native_reach",counts[1],"unclear_candidate",counts[2],
                    "unclear_swept_path",counts[3],"native_pick_blocked",counts[6],"ray_pairs",counts[4],"ray_pairs_max",392,"selectable",counts[5]));
                facts.put("live_altar_count",altars.size());facts.put("ready_altar_count",altars.size()-counts[0]);
                var scans=new ArrayList<java.util.Map<String,Object>>();
                for(var scanned:altars){
                    var local=perAltar[scanned.index()];
                    scans.add(java.util.Map.of("altar",scanned.body().getStringUUID(),"altar_index",scanned.index(),"ready",ready[scanned.index()],
                        "candidates",java.util.Map.of("positions",local[0],"outside_native_reach",local[1],"unclear_candidate",local[2],
                            "unclear_swept_path",local[3],"native_pick_blocked",local[6],"ray_pairs",local[4],"selectable",local[5])));
                }
                facts.put("altar_scans",scans);facts.put("first_blocked_native_returns",blocked);firstUnavailableAltarGeometry=java.util.Map.copyOf(facts);
                LogUtils.getLogger().info("HG_NPC_FIRST_UNAVAILABLE_ALTAR_GEOMETRY {}",new GsonBuilder().setPrettyPrinting().create().toJson(facts));
            }
            return null;
        }
        boolean moveToOriginalAltar(AltarChoice choice)throws Exception{
            var before=hunter.player.position();
            var next=NativeAltarStep.next(before,choice.position());var step=next.subtract(before);
            if(!clearAltarPlayerPoint(hunter.player.getBoundingBox().move(step),choice.target().body())
                    ||!clearAltarVolume(hunter.player,hunter.player.getBoundingBox().expandTowards(step)))return false;
            var bodyBefore=raidBody.position();var targetBefore=raidBody.getTarget();boolean aiBefore=raidBody.isNoAi();
            boolean arrived=moveWithinOriginalParty(choice.position(),false);
            helper.assertTrue(raidBody.position().equals(bodyBefore)&&raidBody.getTarget()==targetBefore&&raidBody.isNoAi()==aiBefore,
                "Ordinary altar aiming and player-only movement leave the original native finder position, target and AI unchanged");
            return arrived;
        }
        net.minecraft.world.phys.AABB altarGroundBox(Vec3 at){
            return hunter.player.getBoundingBox().move(at.subtract(hunter.player.position()));
        }
        boolean altarGroundProbeReady(net.minecraft.world.phys.AABB volume){
            var min=BlockPos.containing(volume.minX,volume.minY,volume.minZ);
            var max=BlockPos.containing(Math.nextDown(volume.maxX),Math.nextDown(volume.maxY),Math.nextDown(volume.maxZ));
            if(!observeGroundRecoveryGuard("support_room_min",volume,0,lair.bounds().contains(min))
                    ||!observeGroundRecoveryGuard("support_room_max",volume,0,lair.bounds().contains(max)))return false;
            for(int x=min.getX()>>4;x<=max.getX()>>4;x++)for(int z=min.getZ()>>4;z<=max.getZ()>>4;z++)
                if(!observeGroundRecoveryGuard("support_entities_loaded",volume,ChunkPos.asLong(x,z),dungeon.areEntitiesLoaded(ChunkPos.asLong(x,z)))
                        ||!observeGroundRecoveryGuard("support_entity_ticking",volume,ChunkPos.asLong(x,z),dungeon.isPositionEntityTicking(new BlockPos(x<<4,min.getY(),z<<4))))return false;
            return true;
        }
        List<GroundSupport> altarGroundSupports(double x,double z,double minimum,double maximum,GroundSearch search){
            if(search!=null){if(search.probes>=ALTAR_ROUTE_EDGES){search.limited=true;return List.of();}search.probes++;}
            var box=altarGroundBox(new Vec3(x,maximum,z));
            // Enumerate only the part of the prospective support range inside
            // the original room; an optional lower step must not reject its floor.
            double lower=Math.max(minimum-ALTAR_SUPPORT_EPS,lair.bounds().min().getY());
            double upper=Math.min(maximum+ALTAR_SUPPORT_EPS,lair.bounds().max().getY()+1.0);
            if(lower>=upper)return observeGroundRecoverySupports(minimum,maximum,null,"empty_room_intersection",0,List.of());
            var probe=new net.minecraft.world.phys.AABB(box.minX+ALTAR_SUPPORT_EPS,lower,box.minZ+ALTAR_SUPPORT_EPS,
                box.maxX-ALTAR_SUPPORT_EPS,upper,box.maxZ-ALTAR_SUPPORT_EPS);
            if(!altarGroundProbeReady(probe))return observeGroundRecoverySupports(minimum,maximum,probe,"original_readiness_refused",0,List.of());
            var levels=new java.util.TreeMap<Double,GroundSupport>(java.util.Comparator.reverseOrder());int faces=0;
            for(var shape:dungeon.getBlockCollisions(hunter.player,probe))for(var part:shape.toAabbs()){
                if(++faces>ALTAR_ROUTE_FACES){if(search!=null)search.limited=true;return observeGroundRecoverySupports(minimum,maximum,probe,"original_face_cap",faces,List.of());}
                if(search!=null)search.faces++;
                double top=part.maxY;
                if(top<minimum-ALTAR_SUPPORT_EPS||top>maximum+ALTAR_SUPPORT_EPS||top<lower||top>upper
                        ||part.maxX<=probe.minX||part.minX>=probe.maxX||part.maxZ<=probe.minZ||part.minZ>=probe.maxZ)continue;
                levels.putIfAbsent(top,new GroundSupport(new Vec3(x,top,z),part));
                if(levels.size()>ALTAR_ROUTE_LEVELS){if(search!=null)search.limited=true;return observeGroundRecoverySupports(minimum,maximum,probe,"original_level_cap",faces,List.of());}
            }
            return observeGroundRecoverySupports(minimum,maximum,probe,"returned",faces,List.copyOf(levels.values()));
        }
        GroundSupport altarGroundSupport(Vec3 point){
            for(var support:altarGroundSupports(point.x,point.z,point.y,point.y,null))
                if(Math.abs(support.point().y-point.y)<=ALTAR_SUPPORT_EPS)return support;
            return null;
        }
        boolean clearAltarGroundSegment(Vec3 from,Vec3 to){
            var delta=to.subtract(from);
            return delta.length()<=4+ALTAR_SUPPORT_EPS
                &&clearAltarPlayerPoint(altarGroundBox(from).expandTowards(delta),null);
        }
        List<Vec3> altarGroundSegments(Vec3 from,Vec3 to,double maxUpStep){
            double rise=to.y-from.y,horizontal=Math.hypot(to.x-from.x,to.z-from.z);
            if(!Double.isFinite(maxUpStep)||maxUpStep<0||rise>maxUpStep+ALTAR_SUPPORT_EPS||rise<-1-ALTAR_SUPPORT_EPS
                    ||horizontal>Math.sqrt(2)+ALTAR_SUPPORT_EPS||horizontal<ALTAR_SUPPORT_EPS)return List.of();
            var points=new ArrayList<Vec3>();
            if(rise>ALTAR_SUPPORT_EPS)points.add(new Vec3(from.x,to.y,from.z));
            points.add(new Vec3(to.x,Math.max(from.y,to.y),to.z));
            if(rise<-ALTAR_SUPPORT_EPS)points.add(to);
            Vec3 previous=from;
            for(var point:points){if(!clearAltarGroundSegment(previous,point))return List.of();previous=point;}
            return List.copyOf(points);
        }
        String altarGroundKey(Vec3 at){
            return Math.round(at.x*1_000_000)+":"+Double.doubleToLongBits(at.y)+":"+Math.round(at.z*1_000_000);
        }
        double altarGroundGoalDistance(Vec3 at,List<AltarTarget> altars){
            var eye=at.add(0,hunter.player.getEyeHeight(),0);
            return altars.stream().mapToDouble(value->value.body().getBoundingBox().distanceToSqr(eye)).min().orElse(Double.POSITIVE_INFINITY);
        }
        boolean triedAltarGroundGoal(Vec3 point){
            return unavailableGroundGoals.stream().anyMatch(value->value.distanceToSqr(point)<.0001);
        }
        void altarGroundWait(String reason,long now){
            groundWaits++;lastGroundWait=java.util.Map.of("reason",reason,"game_time",now,
                "combat_elapsed_ticks",now-stageTick,"player",coordinates(hunter.player.position()),
                "pending_transition",altarGroundTransition!=null,"recovery_required",groundRecoveryRequired);
        }
        void planAltarGroundRoute(DungeonMobEntity god,List<AltarTarget> all,long now){
            if(lastGroundPlanTick!=Long.MIN_VALUE){
                helper.assertTrue(now-lastGroundPlanTick>=20,"Ground route replanning preserves the explicit twenty-tick cadence");
                minimumGroundPlanInterval=Math.min(minimumGroundPlanInterval,now-lastGroundPlanTick);
            }
            lastGroundPlanTick=now;groundPlans++;var search=new GroundSearch();
            var start=hunter.player.position();var support=altarGroundSupport(start);double maxUpStep=hunter.player.maxUpStep();
            helper.assertTrue(Double.isFinite(maxUpStep)&&maxUpStep>=0,"Ground route reads a finite actual native step height");
            var altars=all.stream().filter(value->originalAltarReady(god,value)).toList();
            var facts=new LinkedHashMap<String,Object>();facts.put("plan",groundPlans);facts.put("game_time",now);
            facts.put("combat_elapsed_ticks",now-stageTick);facts.put("start",coordinates(start));facts.put("native_max_up_step",maxUpStep);
            facts.put("reach",originalAltarReach());facts.put("ready_altars",altars.size());facts.put("prospective_pick_rays",0);
            if(altars.isEmpty()&&!all.isEmpty()){
                var originalReturns=all.stream().map(value->latestAltarReadiness.get(value.index())).toList();
                var observation=new LinkedHashMap<String,Object>();observation.put("plan",groundPlans);observation.put("game_time",now);
                observation.put("combat_elapsed_ticks",now-stageTick);observation.put("live_original_altars",all.size());
                observation.put("actual_original_returns",originalReturns);lastUnreadyAltarSet=java.util.Map.copyOf(observation);
                if(firstUnreadyAltarSet.isEmpty())firstUnreadyAltarSet=lastUnreadyAltarSet;
            }
            String result="no_route";GroundNode goal=null;
            if(support==null||!clearAltarPlayerPoint(altarGroundBox(start),null))result="unsupported_start";
            else if(altars.isEmpty())result="no_ready_altars";
            else if(unavailableGroundGoals.size()>=ALTAR_ROUTE_WAYPOINTS)result="goal_budget";
            else{
                if(altarGroundGoalDistance(start,altars)<originalAltarReach()*originalAltarReach()&&!triedAltarGroundGoal(start))
                    unavailableGroundGoals.add(start); // The unchanged direct scan just refused this exact standing point.
                var open=new java.util.PriorityQueue<GroundNode>(java.util.Comparator
                    .comparingDouble((GroundNode value)->altarGroundGoalDistance(value.support().point(),altars))
                    .thenComparingInt(GroundNode::length));
                var seen=new java.util.HashSet<String>();open.add(new GroundNode(support,null,0));seen.add(altarGroundKey(start));search.nodes=1;
                searchLoop:while(!open.isEmpty()&&search.expanded<ALTAR_ROUTE_NODES&&!search.limited){
                    var node=open.remove();search.expanded++;var at=node.support().point();
                    if(node.parent()!=null&&!triedAltarGroundGoal(at)
                            &&altarGroundGoalDistance(at,altars)<originalAltarReach()*originalAltarReach()){
                        goal=node;result="found";break;
                    }
                    if(node.length()>=ALTAR_ROUTE_WAYPOINTS)continue;
                    for(var column:NpcGroundColumns.neighbors(at.x,at.z)){
                        for(var next:altarGroundSupports(column.x(),column.z(),at.y-1,at.y+Math.min(maxUpStep,4),search)){
                            if(search.edges>=ALTAR_ROUTE_EDGES){search.limited=true;break searchLoop;}search.edges++;
                            var key=altarGroundKey(next.point());if(seen.contains(key))continue;
                            var segments=altarGroundSegments(at,next.point(),maxUpStep);
                            if(segments.isEmpty()){search.blocked++;continue;}
                            if(search.nodes>=ALTAR_ROUTE_NODES){search.limited=true;break searchLoop;}
                            seen.add(key);search.nodes++;open.add(new GroundNode(next,node,node.length()+1));
                        }
                        if(search.limited)break searchLoop;
                    }
                }
                if(goal==null&&search.limited)result="search_budget";
            }
            altarGroundPath.clear();
            if(goal!=null){
                for(var node=goal;node.parent()!=null;node=node.parent())altarGroundPath.addFirst(node.support());
                facts.put("goal",coordinates(goal.support().point()));
            }
            groundMaxNodes=Math.max(groundMaxNodes,search.nodes);groundMaxEdges=Math.max(groundMaxEdges,search.edges);
            groundMaxProbes=Math.max(groundMaxProbes,search.probes);groundMaxWaypoints=Math.max(groundMaxWaypoints,altarGroundPath.size());
            facts.put("result",result);facts.put("nodes",search.nodes);facts.put("expanded_nodes",search.expanded);
            facts.put("edge_candidates",search.edges);facts.put("neighbor_support_probes",search.probes);facts.put("support_faces_examined",search.faces);
            facts.put("blocked_edges",search.blocked);facts.put("waypoints",altarGroundPath.size());facts.put("tried_goals",unavailableGroundGoals.size());
            lastGroundPlan=java.util.Map.copyOf(facts);if(firstGroundPlan.isEmpty())firstGroundPlan=lastGroundPlan;
        }
        void invalidateAltarGroundTransition(String reason,long now){
            groundInvalidations++;altarGroundTransition=null;altarGroundPath.clear();groundRecoveryRequired=true;altarGroundWait(reason,now);
        }
        boolean continueNativeRecoveryInput(long now){
            if(nativeMotionObservation==null)return true;
            // Consume once even on refusal. Never accumulate displacement or replay an older native tick.
            var motion=nativeMotionObservation.consumeNativeMotion();if(motion==null)return true;
            var before=motion.before();var after=motion.after();
            // Only the observed supported horizontal push needs a client input. Noncandidate
            // frames retain the original downward projection/fall path, including its guards.
            if(before.position().equals(after.position())||!before.onGround()||!after.onGround()
                    ||before.position().y!=after.position().y)return true;
            var current=nativeMotionObservation.currentNativeState();
            var player=hunter.player;String refusal="";
            if(current==null||!before.finite()||!after.finite()||!current.finite())refusal="unavailable_or_nonfinite_native_state";
            else if(!before.player().equals(player.getUUID())||!after.player().equals(before.player())||!current.player().equals(before.player())
                    ||!before.dimension().equals(dungeon.dimension())||!after.dimension().equals(before.dimension())
                    ||!current.dimension().equals(before.dimension())||player.serverLevel()!=dungeon
                    ||dungeon.getEntity(player.getUUID())!=player)refusal="different_native_identity_or_dimension";
            else if(before.gameTime()!=now||after.gameTime()!=now||current.gameTime()!=now
                    ||before.playerTick()!=after.playerTick()||current.playerTick()!=after.playerTick()
                    ||before.connectionTick()!=after.connectionTick()||current.connectionTick()!=after.connectionTick()+1)
                refusal="stale_native_tick";
            else if(before.awaitingTeleport()||after.awaitingTeleport()||current.awaitingTeleport()
                    ||before.teleportId()!=after.teleportId()||current.teleportId()!=after.teleportId()
                    ||player.isChangingDimension())refusal="pending_or_intervening_native_teleport";
            else if(before.receivedMoves()!=after.receivedMoves()||current.receivedMoves()!=after.receivedMoves()
                    ||before.knownMoves()!=after.knownMoves()||current.knownMoves()!=current.receivedMoves())
                refusal="intervening_native_movement_packet";
            else if(!current.position().equals(before.position())||!current.delta().equals(after.delta())
                    ||!before.firstGood().equals(before.position())||!before.lastGood().equals(before.position())
                    ||!after.firstGood().equals(before.position())||!after.lastGood().equals(before.position())
                    ||!current.firstGood().equals(before.position())||!current.lastGood().equals(before.position())
                    ||current.onGround()!=after.onGround())
                refusal="native_rewind_no_longer_matches";
            else if(!groundRecoveryRequired||altarGroundTransition!=null||altarFallRecovery!=null
                    ||!player.isAlive()||player.isRemoved()||player.isPassenger()||player.isSleeping()
                    ||player.noPhysics||player.isNoGravity())refusal="original_recovery_or_native_body_unavailable";
            if(!refusal.isEmpty()){
                nativeMotionObservation.input(now,motion,current,null,false,false,refusal);return false;
            }
            // Ordinary defense may aim without selecting an attack. Do not submit that
            // sample or reset its aim; its otherwise fresh body retains original recovery.
            if(before.yaw()!=after.yaw()||current.yaw()!=after.yaw()
                    ||before.pitch()!=after.pitch()||current.pitch()!=after.pitch()){
                nativeMotionObservation.input(now,motion,current,null,false,false,"native_or_fixture_aim_changed");return true;
            }
            var displacement=after.position().subtract(before.position());
            var inputGuards=new NpcNativeMotionObservation.InputGuards();boolean geometryReady;
            nativeInputGuards=inputGuards;
            try{
                // Observe the same queries, in their original short-circuit order.
                // Unevaluated subconditions remain absent; no diagnostic query admits a move.
                geometryReady=inputGuards.check("displacement",()->!(displacement.length()>4+ALTAR_SUPPORT_EPS))
                    &&inputGuards.check("pre_support",()->altarGroundSupport(before.position())!=null)
                    &&inputGuards.check("post_support",()->altarGroundSupport(after.position())!=null)
                    &&inputGuards.check("body_sweep",()->clearAltarVolume(player,altarGroundBox(before.position()).expandTowards(displacement)));
            }finally{nativeInputGuards=null;}
            if(!geometryReady){
                nativeMotionObservation.input(now,motion,current,null,false,false,"original_room_support_or_block_volume_refused",inputGuards);return false;
            }
            // The connection's tick reset the player to Pre after native PlayerTick.Post.
            // Forward that literal Post position through normal movement admission; never
            // teleport, clear a pending acknowledgement, change velocity or force acceptance.
            // The unchanged recovery below still requires the original pickable-body clearance.
            try{
                player.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(
                    after.position().x,after.position().y,after.position().z,after.onGround()));
            }catch(RuntimeException failure){
                nativeMotionObservation.input(now,motion,current,nativeMotionObservation.currentNativeState(),true,false,"native_handler_exception",inputGuards);
                throw failure;
            }
            var admitted=nativeMotionObservation.currentNativeState();
            boolean accepted=admitted!=null&&admitted.finite()&&admitted.player().equals(current.player())
                &&admitted.dimension().equals(current.dimension())&&admitted.gameTime()==now
                &&admitted.playerTick()==current.playerTick()&&admitted.connectionTick()==current.connectionTick()
                &&!admitted.awaitingTeleport()&&admitted.teleportId()==current.teleportId()
                &&admitted.receivedMoves()==current.receivedMoves()+1&&admitted.knownMoves()==current.knownMoves()
                &&admitted.position().equals(after.position())&&admitted.lastGood().equals(after.position())
                &&admitted.onGround()==after.onGround();
            nativeMotionObservation.input(now,motion,current,admitted,true,accepted,accepted?"native_packet_admitted":"native_packet_refused",inputGuards);
            return accepted;
        }
        boolean recoverAltarGroundStart(long now,String kind)throws Exception{
            beginGroundRecoveryObservation(now,altarFallRecovery==null?kind:"pending_supported_fall");
            try{
                if(altarFallRecovery!=null){advanceAltarGroundFall(now);return false;}
                var from=hunter.player.position();
                if(altarGroundSupport(from)!=null&&clearAltarPlayerPoint(altarGroundBox(from),null)){groundRecoveryRequired=false;return true;}
                // A listener-teleported test player is not assumed to settle through gravity.
                // This is an explicit, downward-only, collision-qualified projection.
                var nearby=altarGroundSupports(from.x,from.z,from.y-1,from.y,null);
                for(var support:nearby){
                    var to=support.point();double descent=from.y-to.y;
                    if(descent<=ALTAR_SUPPORT_EPS||descent>1+ALTAR_SUPPORT_EPS){
                        observeGroundRecoveryDescent(to,descent,"original_downward_limit_refused");continue;
                    }
                    boolean clear=clearAltarGroundSegment(from,to);
                    observeGroundRecoveryDescent(to,descent,clear?"original_sweep_clear":"original_sweep_refused");
                    if(!clear)continue;
                    altarGroundTransition=new GroundTransition(++groundTransitionSequence,groundPlans,from,to,
                        hunter.player.maxUpStep(),List.of(to),kind);
                    advanceAltarGroundTransition(now);return false;
                }
                // The original one-metre query may be empty above an actual deeper floor.
                // Search separate one-metre windows; never turn a blocked nearby landing
                // into permission to move through it or widen an individual down step.
                if(nearby.isEmpty()&&prepareAltarGroundFall(from,now)){advanceAltarGroundFall(now);return false;}
                groundRecoveryRequired=true;altarGroundWait("no_clear_supported_descent_within_one_metre",now);
                retainGroundRecoveryRejection();return false;
            }finally{
                if(nativeMotionObservation!=null)nativeMotionObservation.recovery(now,kind);
                groundRecoveryObservation=null;
            }
        }
        boolean prepareAltarGroundFall(Vec3 from,long now){
            if(lastGroundFallSearchTick!=Long.MIN_VALUE&&now-lastGroundFallSearchTick<20)return false;
            if(lastGroundFallSearchTick!=Long.MIN_VALUE)minimumGroundFallSearch=Math.min(minimumGroundFallSearch,now-lastGroundFallSearchTick);
            lastGroundFallSearchTick=now;groundFallSearches++;
            // Window one is the already evaluated, empty original query above.
            int queries=1;GroundSupport landing=null;double upper=from.y-1;
            while(queries<ALTAR_FALL_WINDOWS&&upper>lair.bounds().min().getY()){
                double lower=Math.max(lair.bounds().min().getY(),upper-1);
                var supports=altarGroundSupports(from.x,from.z,lower,upper,null);queries++;
                if(!supports.isEmpty()){landing=supports.getFirst();break;}
                upper=lower;
            }
            groundFallQueries+=queries;groundFallMaxQueries=Math.max(groundFallMaxQueries,queries);
            var facts=new LinkedHashMap<String,Object>();facts.put("search",groundFallSearches);
            facts.put("game_time",now);facts.put("combat_elapsed_ticks",now-stageTick);facts.put("from",coordinates(from));
            facts.put("player_bounds",boxCoordinates(hunter.player.getBoundingBox()));
            facts.put("support_windows",queries);facts.put("window_height",1);facts.put("room_min_y",lair.bounds().min().getY());
            String result="no_landing";var segments=new ArrayList<Vec3>();
            if(landing!=null){
                var to=landing.point();double descent=from.y-to.y;
                if(descent>1+ALTAR_SUPPORT_EPS&&descent<=ALTAR_FALL_SEGMENTS+ALTAR_SUPPORT_EPS){
                    for(int index=1;index<=ALTAR_FALL_SEGMENTS;index++){
                        double nextY=from.y-index;if(nextY-to.y<=ALTAR_SUPPORT_EPS)nextY=to.y;
                        var next=new Vec3(from.x,nextY,from.z);segments.add(next);
                        if(next.y==to.y)break;
                    }
                    if(!segments.isEmpty()&&segments.getLast().equals(to)){
                        result="landing_found";facts.put("landing",coordinates(to));facts.put("landing_support",boxCoordinates(landing.shape()));
                        facts.put("segments",segments.size());
                        altarFallRecovery=new GroundFallRecovery(++groundFallStarted,groundFallSearches,from,to,segments);
                        groundRecoveryRequired=true;altarGroundPath.clear();
                        groundFallMaximumDistance=Math.max(groundFallMaximumDistance,descent);
                    }
                }
                if(!result.equals("landing_found"))result="landing_outside_finite_segments";
            }
            facts.put("result",result);if(firstGroundFallSearch.isEmpty())firstGroundFallSearch=facts;lastGroundFallSearch=facts;
            return altarFallRecovery!=null;
        }
        void advanceAltarGroundFall(long now)throws Exception{
            var fall=altarFallRecovery;if(fall==null||lastNavigationTick==now)return;
            var from=hunter.player.position();var landing=altarGroundSupport(fall.landing);
            boolean exact=from.distanceToSqr(fall.expected())<=ALTAR_SUPPORT_EPS*ALTAR_SUPPORT_EPS;
            if(groundRecoveryObservation!=null)try{
                groundRecoveryObservation.facts.put("pending_fall",java.util.Map.of(
                    "fall",fall.id,"segment",fall.next+1,"segments",fall.segments.size(),"expected",coordinates(fall.expected()),
                    "actual",coordinates(from),"position_matches",exact,"landing",coordinates(fall.landing),
                    "actual_landing_observed",landing!=null,"landing_support",landing==null?List.of():boxCoordinates(landing.shape())));
            }catch(Exception failure){groundRecoveryObservationErrors++;}
            if(!exact||landing==null){
                groundFallInvalidations++;altarFallRecovery=null;groundRecoveryRequired=true;
                altarGroundWait("pending_fall_position_or_actual_landing_changed",now);retainGroundRecoveryRejection("pending_fall_position_or_actual_landing_changed");return;
            }
            Vec3 previous=from;
            for(int index=fall.next;index<fall.segments.size();index++){
                var next=fall.segments.get(index);double descent=previous.y-next.y;
                helper.assertTrue(previous.x==next.x&&previous.z==next.z&&descent>0&&descent<=1+ALTAR_SUPPORT_EPS,
                    "Pending recovery fall remains purely downward in original one-metre segments");
                if(!clearAltarGroundSegment(previous,next)){
                    observeGroundRecoveryDescent(next,descent,"pending_fall_original_sweep_refused");
                    altarGroundWait("pending_fall_original_sweep_refused",now);retainGroundRecoveryRejection("pending_fall_original_sweep_refused");return;
                }
                previous=next;
            }
            var next=fall.segments.get(fall.next);var beforeBounds=hunter.player.getBoundingBox();
            var npcPosition=raidBody.position();var npcMotion=raidBody.getDeltaMovement();var npcTarget=raidBody.getTarget();boolean npcNoAi=raidBody.isNoAi();
            boolean fromSupported=altarGroundSupport(from)!=null;moveWithinOriginalParty(next,false);var after=hunter.player.position();
            if(after.equals(from)){altarGroundWait("pending_fall_original_navigation_wait",now);retainGroundRecoveryRejection("pending_fall_original_navigation_wait");return;}
            helper.assertTrue(after.distanceToSqr(next)<=ALTAR_SUPPORT_EPS*ALTAR_SUPPORT_EPS&&after.x==from.x&&after.z==from.z
                    &&from.y-after.y>0&&from.y-after.y<=1+ALTAR_SUPPORT_EPS,
                "Recovery falls through exactly one validated downward segment using the original player-only mover");
            helper.assertTrue(raidBody.position().equals(npcPosition)&&raidBody.getDeltaMovement().equals(npcMotion)
                    &&raidBody.getTarget()==npcTarget&&raidBody.isNoAi()==npcNoAi,
                "Recovery falling does not move, retarget, stop or change the original NPC");
            boolean complete=fall.next+1==fall.segments.size();boolean supported=altarGroundSupport(after)!=null;
            helper.assertTrue(!complete||supported&&after.distanceToSqr(fall.landing)<=ALTAR_SUPPORT_EPS*ALTAR_SUPPORT_EPS,
                "Recovery falling completes only at its actual native collision-supported landing");
            if(lastGroundFallMove!=Long.MIN_VALUE){
                helper.assertTrue(now>lastGroundFallMove,"Recovery falling executes at most one segment per tick");
                minimumGroundFallMove=Math.min(minimumGroundFallMove,now-lastGroundFallMove);
            }
            helper.assertTrue(lastGroundMoveTick==Long.MIN_VALUE||now>lastGroundMoveTick,
                "Recovery falling does not share a turn with a standing route segment");
            lastGroundFallMove=now;groundFallMoves++;double distance=after.distanceTo(from);
            groundFallMaximumSegment=Math.max(groundFallMaximumSegment,distance);
            var row=new LinkedHashMap<String,Object>();row.put("sequence",groundFallMoves);row.put("fall",fall.id);row.put("search",fall.search);
            row.put("segment",fall.next+1);row.put("segments",fall.segments.size());row.put("complete",complete);
            row.put("game_time",now);row.put("combat_elapsed_ticks",now-stageTick);
            row.put("start",coordinates(fall.start));row.put("landing",coordinates(fall.landing));row.put("landing_support",boxCoordinates(landing.shape()));
            row.put("from",coordinates(from));row.put("to",coordinates(after));row.put("player_bounds_before",boxCoordinates(beforeBounds));
            row.put("from_supported",fromSupported);row.put("to_supported",supported);row.put("displacement",distance);
            row.put("remaining_original_sweeps_revalidated",true);row.put("actual_landing_revalidated",true);
            row.put("npc_displacement",raidBody.position().distanceTo(npcPosition));row.put("npc_motion_target_ai_unchanged",true);row.put("ticket_count",tickets.size());
            if(firstGroundFallSegment.isEmpty())firstGroundFallSegment=row;lastGroundFallSegment=row;
            if(complete){groundFallCompleted++;altarFallRecovery=null;groundRecoveryRequired=false;}else fall.next++;
        }
        void advanceAltarGroundTransition(long now)throws Exception{
            var step=altarGroundTransition;if(step==null||lastNavigationTick==now)return;
            var from=hunter.player.position();var next=step.segments.get(step.next);
            var originalStartSupport=step.projection()?null:altarGroundSupport(step.from);
            var originalEndSupport=altarGroundSupport(step.to);double actualMaxUpStep=hunter.player.maxUpStep();
            boolean endpoints=originalEndSupport!=null&&(step.projection()||originalStartSupport!=null);
            boolean dimensions=step.projection()?step.to.x==step.from.x&&step.to.z==step.from.z
                    &&step.from.y-step.to.y>0&&step.from.y-step.to.y<=1+ALTAR_SUPPORT_EPS
                :step.to.y-step.from.y<=Math.min(step.maxUpStep,actualMaxUpStep)+ALTAR_SUPPORT_EPS
                    &&step.to.y-step.from.y>=-1-ALTAR_SUPPORT_EPS;
            if(from.distanceToSqr(step.expected())>ALTAR_SUPPORT_EPS*ALTAR_SUPPORT_EPS||!endpoints||!dimensions){
                invalidateAltarGroundTransition("original_transition_endpoints_or_position_changed",now);return;
            }
            Vec3 previous=from;
            for(int i=step.next;i<step.segments.size();i++){
                if(!clearAltarGroundSegment(previous,step.segments.get(i))){
                    invalidateAltarGroundTransition("remaining_original_segment_not_clear_or_ready",now);return;
                }
                previous=step.segments.get(i);
            }
            var npcPosition=raidBody.position();var npcMotion=raidBody.getDeltaMovement();var npcTarget=raidBody.getTarget();boolean npcNoAi=raidBody.isNoAi();
            var beforeBounds=hunter.player.getBoundingBox();boolean fromSupported=altarGroundSupport(from)!=null;
            moveWithinOriginalParty(next,false);var after=hunter.player.position();
            if(after.equals(from))return;
            helper.assertTrue(after.distanceToSqr(next)<=ALTAR_SUPPORT_EPS*ALTAR_SUPPORT_EPS&&after.distanceTo(from)<=4+ALTAR_SUPPORT_EPS,
                "Ground navigation executes exactly one validated segment through the original four-metre player mover");
            helper.assertTrue(raidBody.position().equals(npcPosition)&&raidBody.getDeltaMovement().equals(npcMotion)
                    &&raidBody.getTarget()==npcTarget&&raidBody.isNoAi()==npcNoAi,
                "Ground navigation does not move, retarget, stop or change the original NPC");
            boolean toSupported=altarGroundSupport(after)!=null;boolean complete=step.next+1==step.segments.size();
            helper.assertTrue(!complete||toSupported,"Every completed ground transition ends on an actual native block collision support");
            double distance=after.distanceTo(from),rise=step.to.y-step.from.y;
            if(lastGroundMoveTick!=Long.MIN_VALUE){
                helper.assertTrue(now>lastGroundMoveTick,"Ground route executes at most one original movement segment per tick");
                minimumGroundMoveInterval=Math.min(minimumGroundMoveInterval,now-lastGroundMoveTick);
            }
            lastGroundMoveTick=now;groundMoves++;groundMaxSegment=Math.max(groundMaxSegment,distance);
            groundMaxRise=Math.max(groundMaxRise,Math.max(0,rise));groundMaxDrop=Math.max(groundMaxDrop,Math.max(0,-rise));
            double finderDisplacement=raidBody.position().distanceTo(npcPosition);
            groundMaxFinderDisplacement=Math.max(groundMaxFinderDisplacement,finderDisplacement);
            var row=new LinkedHashMap<String,Object>();row.put("sequence",groundMoves);row.put("plan",step.plan);row.put("transition",step.id);
            row.put("kind",step.kind);row.put("invalidations_before",groundInvalidations);row.put("segment",step.next+1);row.put("segments",step.segments.size());row.put("complete",complete);
            row.put("game_time",now);row.put("combat_elapsed_ticks",now-stageTick);row.put("from",coordinates(from));row.put("to",coordinates(after));
            row.put("transition_start",coordinates(step.from));row.put("transition_end",coordinates(step.to));row.put("from_supported",fromSupported);row.put("to_supported",toSupported);
            row.put("start_support",originalStartSupport==null?List.of():boxCoordinates(originalStartSupport.shape()));
            row.put("end_support",boxCoordinates(originalEndSupport.shape()));row.put("player_bounds_before",boxCoordinates(beforeBounds));
            row.put("displacement",distance);row.put("native_max_up_step",actualMaxUpStep);row.put("captured_max_up_step",step.maxUpStep);
            row.put("remaining_sweeps_revalidated",true);row.put("standing_endpoints_revalidated",endpoints);
            row.put("npc_displacement",finderDisplacement);row.put("npc_motion_target_ai_unchanged",true);row.put("ticket_count",tickets.size());
            altarGroundSegments.add(java.util.Map.copyOf(row));if(altarGroundSegments.size()>ALTAR_ROUTE_ROWS)altarGroundSegments.remove(4);
            if(complete){
                groundCompletedTransitions++;if(step.projection())groundProjections++;
                altarGroundTransition=null;groundRecoveryRequired=false;
            }else step.next++;
        }
        void ordinaryAltarGroundRoute(DungeonMobEntity god,List<AltarTarget> altars,long now)throws Exception{
            if(altars.isEmpty()||DivineAltars.isOpen(god)||lastNavigationTick==now)return;
            if(!recoverAltarGroundStart(now,"start_projection"))return;
            if(altarGroundPath.isEmpty()){
                if(lastGroundPlanTick!=Long.MIN_VALUE&&now-lastGroundPlanTick<20)return;
                planAltarGroundRoute(god,altars,now);
            }
            if(altarGroundPath.isEmpty())return;
            var from=hunter.player.position();var destination=altarGroundPath.removeFirst();double maxUpStep=hunter.player.maxUpStep();
            var segments=altarGroundSegments(from,destination.point(),maxUpStep);
            if(segments.isEmpty()){altarGroundPath.clear();altarGroundWait("next_standing_edge_not_clear",now);return;}
            altarGroundTransition=new GroundTransition(++groundTransitionSequence,groundPlans,from,destination.point(),maxUpStep,segments,"standing_edge");
            advanceAltarGroundTransition(now);
        }
        void beginGroundRecoveryObservation(long now,String kind){
            groundRecoveryAttempts++;
            try{
                var row=new GroundRecoveryObservation();row.facts.put("attempt",groundRecoveryAttempts);
                row.facts.put("game_time",now);row.facts.put("combat_elapsed_ticks",now-stageTick);row.facts.put("kind",kind);
                row.facts.put("player",coordinates(hunter.player.position()));row.facts.put("player_bounds",boxCoordinates(hunter.player.getBoundingBox()));
                row.facts.put("pending_transition",altarGroundTransition!=null);row.facts.put("invalidations",groundInvalidations);
                row.facts.put("transitions_started",groundTransitionSequence);row.facts.put("completed_transitions",groundCompletedTransitions);
                row.facts.put("recovery_required_on_entry",groundRecoveryRequired);groundRecoveryObservation=row;
            }catch(Exception failure){groundRecoveryObservationErrors++;groundRecoveryObservation=null;}
        }
        boolean observeGroundRecoveryGuard(String guard,net.minecraft.world.phys.AABB volume,long chunk,boolean result){
            if(nativeInputGuards!=null)nativeInputGuards.observe(guard,result);
            var row=groundRecoveryObservation;
            if(row!=null)try{
                row.guards.merge(guard+":"+result,1,Integer::sum);
                if(!result){
                    var facts=new LinkedHashMap<String,Object>();facts.put("guard",guard);facts.put("original_return",false);
                    facts.put("volume",boxCoordinates(volume));if(guard.contains("loaded")||guard.contains("ticking"))facts.put("chunk",chunk);
                    if(row.firstFailure.isEmpty())row.firstFailure=facts;row.lastFailure=facts;
                }
            }catch(Exception failure){groundRecoveryObservationErrors++;}
            return result;
        }
        boolean observeGroundRecoveryCollision(Entity moving,net.minecraft.world.phys.AABB volume,boolean result){
            observeGroundRecoveryGuard("native_no_collision",volume,0,result);
            var row=groundRecoveryObservation;
            if(row!=null&&!result&&!row.blockQueryUsed)try{
                row.blockQueryUsed=true;var samples=new ArrayList<List<Double>>();int seen=0;boolean complete=true;
                // One extra read-only shape enumeration on the first original collision
                // refusal per attempt. It is diagnostic, never used by a movement guard.
                outer:for(var shape:dungeon.getBlockCollisions(moving,volume))for(var part:shape.toAabbs()){
                    if(seen==GROUND_RECOVERY_FACE_LIMIT){complete=false;break outer;}seen++;
                    if(samples.size()<GROUND_RECOVERY_SAMPLE_LIMIT)samples.add(boxCoordinates(part));
                }
                row.blockFaces=java.util.Map.of("additional_read_only_query",true,"volume",boxCoordinates(volume),
                    "faces_examined",seen,"count_complete",complete,"samples",samples,"omitted_from_examined",seen-samples.size());
            }catch(Exception failure){groundRecoveryObservationErrors++;}
            return result;
        }
        boolean observeGroundRecoveryPickables(net.minecraft.world.phys.AABB volume,List<Entity> overlaps){
            boolean result=overlaps.isEmpty();observeGroundRecoveryGuard("original_pickable_query_empty",volume,0,result);
            var row=groundRecoveryObservation;
            if(row!=null&&!result)try{
                var samples=new ArrayList<java.util.Map<String,Object>>();
                for(var other:overlaps){if(samples.size()==GROUND_RECOVERY_SAMPLE_LIMIT)break;
                    samples.add(java.util.Map.of("uuid",other.getStringUUID(),"type",other.getType().toString(),
                        "bounds",boxCoordinates(other.getBoundingBox())));}
                row.pickables=java.util.Map.of("original_query",true,"snapshot","last_nonempty_original_query","volume",boxCoordinates(volume),
                    "total",overlaps.size(),"samples",samples,"omitted",overlaps.size()-samples.size());
            }catch(Exception failure){groundRecoveryObservationErrors++;}
            return result;
        }
        List<GroundSupport> observeGroundRecoverySupports(double minimum,double maximum,net.minecraft.world.phys.AABB probe,
                String outcome,int faces,List<GroundSupport> result){
            var row=groundRecoveryObservation;
            if(row!=null)try{
                row.supportQueries++;var samples=new ArrayList<java.util.Map<String,Object>>();
                for(int i=0;i<result.size();i++){if(i!=0&&i!=result.size()-1)continue;var value=result.get(i);
                    samples.add(java.util.Map.of("point",coordinates(value.point()),"shape",boxCoordinates(value.shape()),
                        "descent_from_actual_player",hunter.player.getY()-value.point().y));}
                var facts=new LinkedHashMap<String,Object>();facts.put("query",row.supportQueries);facts.put("minimum",minimum);facts.put("maximum",maximum);
                facts.put("probe",probe==null?List.of():boxCoordinates(probe));facts.put("outcome",outcome);facts.put("faces_examined",faces);
                facts.put("returned_levels",result.size());facts.put("samples",samples);facts.put("omitted_levels",result.size()-samples.size());
                retainGroundRecoverySample(row.supports,facts);
            }catch(Exception failure){groundRecoveryObservationErrors++;}
            return result;
        }
        void observeGroundRecoveryDescent(Vec3 to,double descent,String outcome){
            var row=groundRecoveryObservation;
            if(row!=null)try{
                row.descentCandidates++;retainGroundRecoverySample(row.descents,java.util.Map.of("candidate",row.descentCandidates,
                    "to",coordinates(to),"descent",descent,"outcome",outcome));
            }catch(Exception failure){groundRecoveryObservationErrors++;}
        }
        void retainGroundRecoverySample(List<java.util.Map<String,Object>> rows,java.util.Map<String,Object> facts){
            if(rows.size()==GROUND_RECOVERY_SAMPLE_LIMIT)rows.remove(1);rows.add(facts);
        }
        void retainGroundRecoveryRejection(){retainGroundRecoveryRejection("no_clear_supported_descent_within_one_metre");}
        void retainGroundRecoveryRejection(String outcome){
            groundRecoveryRejections++;var row=groundRecoveryObservation;if(row==null)return;
            try{
                row.facts.put("rejection",groundRecoveryRejections);row.facts.put("outcome",outcome);
                row.facts.put("original_guard_counts",row.guards);row.facts.put("first_original_false_guard",row.firstFailure);
                row.facts.put("last_original_false_guard",row.lastFailure);row.facts.put("support_queries",row.supportQueries);
                row.facts.put("support_samples",row.supports);row.facts.put("support_queries_omitted",row.supportQueries-row.supports.size());
                row.facts.put("descent_candidates",row.descentCandidates);row.facts.put("descent_samples",row.descents);
                row.facts.put("descent_candidates_omitted",row.descentCandidates-row.descents.size());
                row.facts.put("original_pickable_overlap",row.pickables);row.facts.put("diagnostic_block_faces",row.blockFaces);
                row.facts.put("pickable_query_evaluated",row.guards.containsKey("original_pickable_query_empty:true")
                    ||row.guards.containsKey("original_pickable_query_empty:false"));
                if(firstGroundRecoveryRejection.isEmpty())firstGroundRecoveryRejection=row.facts;
                lastGroundRecoveryRejection=row.facts;
            }catch(Exception failure){groundRecoveryObservationErrors++;}
        }
        java.util.Map<String,Object> boundedGroundRecovery(java.util.Map<String,Object> original){
            if(original.isEmpty())return original;
            var facts=new LinkedHashMap<>(original);var gson=new GsonBuilder().setPrettyPrinting().create();
            if((gson.toJson(facts)+"\n").getBytes(java.nio.charset.StandardCharsets.UTF_8).length>GROUND_RECOVERY_BYTES){
                facts.remove("diagnostic_block_faces");facts.remove("original_pickable_overlap");
                facts.put("optional_collision_samples_omitted_for_byte_cap",true);
            }
            if((gson.toJson(facts)+"\n").getBytes(java.nio.charset.StandardCharsets.UTF_8).length>GROUND_RECOVERY_BYTES)
                throw new IllegalStateException("bounded recovery observation exceeds "+GROUND_RECOVERY_BYTES+" bytes");
            return facts;
        }
        void logAltarGroundRoute(){
            if(altarGroundLogged||stage<4)return;altarGroundLogged=true;
            try{
                var facts=new LinkedHashMap<String,Object>();facts.put("schema",1);facts.put("policy","supported_block_waypoints_then_original_altar_scan");
                facts.put("source_commit",System.getenv().getOrDefault("EXACT_SOURCE",System.getenv().getOrDefault("GITHUB_SHA","local")));facts.put("fresh_world_run",runId.toString());
                facts.put("scope","original_native_altar_ground_route");facts.put("diagnostic_only",true);facts.put("stage",stage);
                facts.put("first_unready_original_altar_set",firstUnreadyAltarSet);facts.put("last_unready_original_altar_set",lastUnreadyAltarSet);
                facts.put("instance",instance.id().toString());facts.put("player",hunter.player.getStringUUID());facts.put("finder",raidBody.getStringUUID());
                facts.put("lair_min",List.of(lair.bounds().min().getX(),lair.bounds().min().getY(),lair.bounds().min().getZ()));
                facts.put("lair_max",List.of(lair.bounds().max().getX(),lair.bounds().max().getY(),lair.bounds().max().getZ()));
                facts.put("caps",java.util.Map.of("nodes",ALTAR_ROUTE_NODES,"edges",ALTAR_ROUTE_EDGES,"waypoints",ALTAR_ROUTE_WAYPOINTS,
                    "support_faces_per_probe",ALTAR_ROUTE_FACES,"support_levels_per_probe",ALTAR_ROUTE_LEVELS,"rows",ALTAR_ROUTE_ROWS,
                    "player_segment",4,"drop",1,"replan_ticks",20,"bytes",32768));
                facts.put("original_scan_positions_per_altar",49);facts.put("original_scan_ray_pairs",392);facts.put("route_prospective_pick_rays",0);
                facts.put("plans",groundPlans);facts.put("moves",groundMoves);facts.put("invalidations",groundInvalidations);
                facts.put("minimum_replan_interval",groundPlans<2?0:minimumGroundPlanInterval);
                facts.put("minimum_move_interval",groundMoves<2?0:minimumGroundMoveInterval);
                facts.put("transitions_started",groundTransitionSequence);facts.put("completed_transitions",groundCompletedTransitions);facts.put("downward_projections",groundProjections);facts.put("waits",groundWaits);
                facts.put("maximum_nodes",groundMaxNodes);facts.put("maximum_edges",groundMaxEdges);facts.put("maximum_neighbor_support_probes",groundMaxProbes);
                facts.put("maximum_waypoints",groundMaxWaypoints);facts.put("maximum_segment",groundMaxSegment);
                facts.put("maximum_rise",groundMaxRise);facts.put("maximum_drop",groundMaxDrop);facts.put("maximum_finder_displacement",groundMaxFinderDisplacement);
                facts.put("first_plan",firstGroundPlan);facts.put("last_plan",lastGroundPlan);facts.put("last_wait",lastGroundWait);
                facts.put("pending_transition",altarGroundTransition!=null);facts.put("recovery_required",groundRecoveryRequired);
                var falling=new LinkedHashMap<String,Object>();
                falling.put("caps",java.util.Map.of("support_windows",ALTAR_FALL_WINDOWS,"segments_per_landing",ALTAR_FALL_SEGMENTS,"downward_segment",1,"search_ticks",20,"rows",2));
                falling.put("searches",groundFallSearches);falling.put("support_windows",groundFallQueries);falling.put("maximum_support_windows",groundFallMaxQueries);
                falling.put("started",groundFallStarted);falling.put("completed",groundFallCompleted);falling.put("invalidations",groundFallInvalidations);
                falling.put("pending",altarFallRecovery!=null);falling.put("moves",groundFallMoves);
                falling.put("minimum_search_interval",groundFallSearches<2?0:minimumGroundFallSearch);
                falling.put("minimum_move_interval",groundFallMoves<2?0:minimumGroundFallMove);
                falling.put("maximum_segment",groundFallMaximumSegment);falling.put("maximum_descent",groundFallMaximumDistance);
                falling.put("first_search",firstGroundFallSearch);falling.put("last_search",lastGroundFallSearch);
                falling.put("first_segment",firstGroundFallSegment);falling.put("last_segment",lastGroundFallSegment);facts.put("vertical_recovery",falling);
                facts.put("recovery_attempts",groundRecoveryAttempts);facts.put("recovery_rejections",groundRecoveryRejections);
                facts.put("recovery_observation_errors",groundRecoveryObservationErrors);
                facts.put("recovery_observation_caps",java.util.Map.of("samples",GROUND_RECOVERY_SAMPLE_LIMIT,
                    "diagnostic_faces_per_attempt",GROUND_RECOVERY_FACE_LIMIT,"bytes_per_rejection",GROUND_RECOVERY_BYTES));
                facts.put("first_recovery_rejection",boundedGroundRecovery(firstGroundRecoveryRejection));
                facts.put("last_recovery_rejection",boundedGroundRecovery(lastGroundRecoveryRejection));
                facts.put("segments",altarGroundSegments);facts.put("omitted_segments",groundMoves-altarGroundSegments.size());
                String text=new GsonBuilder().setPrettyPrinting().create().toJson(facts)+"\n";
                while(text.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>32768&&altarGroundSegments.size()>5){
                    altarGroundSegments.remove(4);facts.put("omitted_segments",groundMoves-altarGroundSegments.size());
                    text=new GsonBuilder().setPrettyPrinting().create().toJson(facts)+"\n";
                }
                if(text.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>32768)throw new IllegalStateException("ground route receipt exceeds 32768 bytes");
                Files.writeString(Path.of("npc-altar-ground-route-observation.json"),text,java.nio.charset.StandardCharsets.UTF_8);
                LogUtils.getLogger().info("HG_NPC_ALTAR_GROUND_ROUTE_OBSERVATION {}",text);
            }catch(Exception failure){LogUtils.getLogger().warn("HG_NPC_ALTAR_GROUND_ROUTE_UNAVAILABLE {}",failure.toString());}
        }
        void logAltarNavigation(){
            if(altarNavigationLogged||stage<4)return;altarNavigationLogged=true;
            try{
                var facts=new LinkedHashMap<String,Object>();facts.put("source_commit",System.getenv().getOrDefault("EXACT_SOURCE",System.getenv().getOrDefault("GITHUB_SHA","local")));
                facts.put("fresh_world_run",runId==null?"":runId.toString());facts.put("scope","original_native_altar_navigation");
                facts.put("unavailable_observations",unavailableAltarObservations);facts.put("recoveries",altarGeometryRecoveries);
                facts.put("stand_off_moves",altarStandOffMoves);facts.put("maximum_player_stand_off_step",largestAltarStandOffPlayerStep);
                facts.put("maximum_finder_stand_off_step",largestAltarStandOffFinderStep);
                facts.put("first_unavailable",firstUnavailableAltarGeometry);facts.put("first_stand_off",firstAltarStandOff);facts.put("last_stand_off",lastAltarStandOff);
                String text=new GsonBuilder().setPrettyPrinting().create().toJson(facts);
                if(text.getBytes(java.nio.charset.StandardCharsets.UTF_8).length<=32768)LogUtils.getLogger().info("HG_NPC_ALTAR_NAVIGATION_OBSERVATION {}",text);
                else LogUtils.getLogger().warn("HG_NPC_ALTAR_NAVIGATION_UNAVAILABLE payload_exceeds_32768_bytes");
            }catch(RuntimeException failure){LogUtils.getLogger().warn("HG_NPC_ALTAR_NAVIGATION_UNAVAILABLE {}",failure.toString());}
        }
        record MeleeApproach(Vec3 npc,Vec3 player){}
        MeleeApproach npcMeleeApproach(){
            var candidates=new ArrayList<MeleeApproach>();
            int[] counts=new int[8];
            for(double height:new double[]{0,.75,1.5})for(var offset:List.of(
                    new Vec3(2.2,0,0),new Vec3(-2.2,0,0),new Vec3(0,0,2.2),new Vec3(0,0,-2.2),
                    new Vec3(1.55,0,1.55),new Vec3(-1.55,0,1.55),new Vec3(1.55,0,-1.55),new Vec3(-1.55,0,-1.55))){
                Vec3 npc=boss.position().add(offset).add(0,height,0);
                if(!lair.bounds().contains(BlockPos.containing(npc))){counts[0]++;continue;}
                if(npc.distanceToSqr(boss.position())>=9){counts[1]++;continue;}
                if(!dungeon.noCollision(raidBody,raidBody.getBoundingBox().move(npc.subtract(raidBody.position())))){counts[2]++;continue;}
                var sight=dungeon.clip(new net.minecraft.world.level.ClipContext(npc.add(0,raidBody.getEyeHeight(),0),boss.getEyePosition(),
                    net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,raidBody));
                if(sight.getType()!=net.minecraft.world.phys.HitResult.Type.MISS){counts[3]++;continue;}
                counts[4]++;
                for(var playerOffset:List.of(new Vec3(1,0,0),new Vec3(-1,0,0),new Vec3(0,0,1),new Vec3(0,0,-1),
                        new Vec3(.71,0,.71),new Vec3(-.71,0,.71),new Vec3(.71,0,-.71),new Vec3(-.71,0,-.71))){
                    var player=npc.add(playerOffset);
                    if(!lair.bounds().contains(BlockPos.containing(player))){counts[5]++;continue;}
                    if(!dungeon.noCollision(hunter.player,hunter.player.getBoundingBox().move(player.subtract(hunter.player.position())))){counts[6]++;continue;}
                    // The native block collision query alone can admit a point inside
                    // a pickable boss or Interaction. Use the original altar body
                    // clearance on the planned point and the actual bounded next point.
                    // This is a stricter endpoint filter, not an exemption from the
                    // existing ground-recovery sweep or any native combat guard.
                    var delta=player.subtract(hunter.player.position());double distance=delta.length();
                    var next=distance<.001?hunter.player.position():hunter.player.position().add(delta.scale(Math.min(4,distance)/distance));
                    if(!clearAltarPlayerPoint(altarGroundBox(player),null)
                            ||(distance>4&&!clearAltarPlayerPoint(altarGroundBox(next),null))){
                        counts[6]++;counts[7]++;continue;
                    }
                    candidates.add(new MeleeApproach(npc,player));
                }
            }
            // Native altar sets are raised around the boss's current position.
            // Prefer an inward ordinary melee stance from the already guarded
            // pairs, rather than following the last altar toward the room edge.
            // Rank only X/Z so this tactic does not favor higher standing points.
            double centerX=(lair.bounds().min().getX()+lair.bounds().max().getX()+1)*.5;
            double centerZ=(lair.bounds().min().getZ()+lair.bounds().max().getZ()+1)*.5;
            var selected=candidates.stream().min(java.util.Comparator.<MeleeApproach>comparingDouble(candidate->
                    candidate.npc().distanceToSqr(centerX,candidate.npc().y,centerZ)
                    +candidate.player().distanceToSqr(centerX,candidate.player().y,centerZ))
                .thenComparingDouble(candidate->candidate.player().distanceToSqr(hunter.player.position())))
                .orElse(null);
            if(selected==null){
                unavailableMeleeObservations++;waitingForMeleeGeometry=true;
                if(firstUnavailableMeleeGeometry.isEmpty()){
                    var facts=new LinkedHashMap<String,Object>();
                    facts.put("elapsed_ticks",home.getGameTime()-startedTick);facts.put("combat_elapsed_ticks",home.getGameTime()-stageTick);
                    facts.put("npc_body",raidBody.getStringUUID());facts.put("boss",boss.getStringUUID());
                    facts.put("npc_position",coordinates(raidBody.position()));facts.put("player_position",coordinates(hunter.player.position()));
                    facts.put("boss_position",coordinates(boss.position()));facts.put("boss_eye",coordinates(boss.getEyePosition()));
                    facts.put("npc_eye_height",raidBody.getEyeHeight());facts.put("player_eye_height",hunter.player.getEyeHeight());
                    facts.put("lair_min",List.of(lair.bounds().min().getX(),lair.bounds().min().getY(),lair.bounds().min().getZ()));
                    facts.put("lair_max",List.of(lair.bounds().max().getX(),lair.bounds().max().getY(),lair.bounds().max().getZ()));
                    facts.put("boss_alive",boss.isAlive());facts.put("boss_no_ai",boss instanceof Mob mob&&mob.isNoAi());
                    facts.put("npc_body_loaded",dungeon.getEntity(raidBody.getUUID())==raidBody);
                    facts.put("altar_open",DivineAltars.isOpen((DungeonMobEntity)boss));
                    facts.put("native_protected",GodDominion.refuses((DungeonMobEntity)boss,raidBody.damageSources().mobAttack(raidBody)));
                    facts.put("candidates",java.util.Map.of("npc_positions",24,"npc_outside_room",counts[0],"npc_outside_reach",counts[1],
                        "npc_collision",counts[2],"npc_eye_ray_blocked",counts[3],"npc_positions_clear",counts[4],
                        "player_outside_room",counts[5],"player_collision",counts[6],"candidate_pairs",0,
                        "player_endpoint_clearance_refused_within_collision",counts[7]));
                    firstUnavailableMeleeGeometry=java.util.Map.copyOf(facts);
                    LogUtils.getLogger().info("HG_NPC_FIRST_UNAVAILABLE_MELEE_GEOMETRY {}",
                        new GsonBuilder().setPrettyPrinting().create().toJson(firstUnavailableMeleeGeometry));
                }
                // No movement or attack is issued without an actual valid
                // pair. Ordinary native ticks/AI may make one available later;
                // fight() still enforces its unchanged tick and attack bounds.
                return null;
            }
            if(waitingForMeleeGeometry){
                waitingForMeleeGeometry=false;meleeGeometryRecoveries++;
                if(firstMeleeGeometryRecovery<0)firstMeleeGeometryRecovery=home.getGameTime()-startedTick;
                LogUtils.getLogger().info("HG_NPC_MELEE_GEOMETRY_AVAILABLE observations={} recoveries={} elapsed_ticks={}",
                    unavailableMeleeObservations,meleeGeometryRecoveries,home.getGameTime()-startedTick);
            }
            return selected;
        }
        static List<Double> coordinates(Vec3 position){return List.of(position.x,position.y,position.z);}
        static List<Double> boxCoordinates(net.minecraft.world.phys.AABB box){
            return List.of(box.minX,box.minY,box.minZ,box.maxX,box.maxY,box.maxZ);
        }
        boolean approachForNpcMelee(boolean expectProtected)throws Exception{
            var god=(DungeonMobEntity)boss;
            boolean protectedBefore=GodDominion.refuses(god,raidBody.damageSources().mobAttack(raidBody));
            boolean openBefore=DivineAltars.isOpen(god);
            Vec3 priorPlayer=hunter.player.position(),priorNpc=raidBody.position();
            var approach=npcMeleeApproach();
            if(approach==null)return false;
            if(!moveWithinOriginalParty(approach.player()))return false;
            raidBody.teleportTo(approach.npc().x,approach.npc().y,approach.npc().z);raidBody.setDeltaMovement(Vec3.ZERO);
            if(!clearAltarPlayerPoint(hunter.player.getBoundingBox(),null))return false;
            String positions="npc="+raidBody.position()+" player="+hunter.player.position()+" boss="+boss.position()+" "+status();
            boolean inside=lair.bounds().contains(raidBody.blockPosition())&&lair.bounds().contains(hunter.player.blockPosition());
            boolean visible=raidBody.hasLineOfSight(boss),withinReach=raidBody.distanceToSqr(boss)<9;
            var actualParty=NativeAegisDiscovery.npcParty(raidBody,instance.id());
            boolean admitted=admittedParty.equals(actualParty);
            boolean protectedNow=GodDominion.refuses(god,raidBody.damageSources().mobAttack(raidBody));
            if(firstMeleeGuardFailure.isEmpty()&&(!inside||!visible||!withinReach||!admitted||protectedNow!=expectProtected)){
                var facts=new LinkedHashMap<String,Object>();
                facts.put("inside_original_room",inside);facts.put("actual_helper_line_of_sight",visible);
                facts.put("actual_distance_squared",raidBody.distanceToSqr(boss));facts.put("actual_native_admission",admitted);
                facts.put("expected_protected",expectProtected);facts.put("native_protected",protectedNow);
                facts.put("altar_open",DivineAltars.isOpen(god));facts.put("prior_native_protected",protectedBefore);facts.put("prior_altar_open",openBefore);
                facts.put("prior_player",priorPlayer.toString());facts.put("prior_npc",priorNpc.toString());
                facts.put("npc_position",raidBody.position().toString());facts.put("player_position",hunter.player.position().toString());
                facts.put("boss_position",boss.position().toString());facts.put("fixture_status",status());
                facts.put("actual_party",String.valueOf(actualParty));facts.put("native_profile_status",finderProfile.status.name());
                facts.put("native_operational_state",finderProfile.operationalState.name());facts.put("helper_no_ai",raidBody.isNoAi());
                firstMeleeGuardFailure=java.util.Map.copyOf(facts);
                LogUtils.getLogger().info("HG_NPC_FIRST_MELEE_GUARD_FAILURE {}",new GsonBuilder().setPrettyPrinting().create().toJson(firstMeleeGuardFailure));
            }
            helper.assertTrue(inside,
                "Both real original party bodies remain inside the actual boss room: "+positions);
            helper.assertTrue(visible,"The actual original NPC has unchanged native melee line of sight: "+positions);
            helper.assertTrue(withinReach,"The actual original NPC remains within unchanged three-block melee reach: "+positions);
            helper.assertTrue(admitted,
                "Actual original native helper admission remains valid immediately before melee: "+positions);
            return true;
        }
        // Fixed-cardinality, test-only counters: no retained per-tick timeline or extra world reads.
        private final java.util.Map<String,Integer> fightDispositions=new LinkedHashMap<>();
        private int altarPickRefusals,nativeTargetSelections;
        private java.util.Map<String,Object> pendingNativeImpulse;
        private long pendingNativeImpulseTick;
        private java.util.Map<String,Object> lastAltarPickRefusal=java.util.Map.of();
        private void countFightDisposition(String reason){fightDispositions.merge(reason,1,Integer::sum);}
        @Override void fight(long now)throws Exception{
            if(pendingNativeImpulse!=null&&now>pendingNativeImpulseTick){
                pendingNativeImpulse.put("next_tick",now);pendingNativeImpulse.put("boss_position_next",coordinates(boss.position()));
                pendingNativeImpulse.put("boss_delta_next",coordinates(boss.getDeltaMovement()));
                LogUtils.getLogger().info("HG_NPC_NATIVE_MELEE_IMPULSE {}",new GsonBuilder().create().toJson(pendingNativeImpulse));
                pendingNativeImpulse=null;
            }
            helper.assertTrue(incomingEvents<400,"Actual native NPC incoming attacks, including ordinary AI, retain the original four-hundred bound");
            boolean withinBounds=now-stageTick<10_000&&attacks<400&&raidBody.isAlive();
            if(!withinBounds)LogUtils.getLogger().info("HG_NPC_COMBAT_BOUND_DISPOSITIONS elapsed_ticks={} counts={}",now-stageTick,fightDispositions);
            if(!withinBounds&&!lastAltarPickRefusal.isEmpty())LogUtils.getLogger().info("HG_NPC_ALTAR_PICK_LAST_REFUSAL {}",new GsonBuilder().create().toJson(lastAltarPickRefusal));
            if(!withinBounds){
                var facts=new LinkedHashMap<String,Object>();facts.put("player",coordinates(hunter.player.position()));
                facts.put("finder",coordinates(raidBody.position()));facts.put("boss",coordinates(boss.position()));
                facts.put("room_min",lair.bounds().min().toShortString());facts.put("room_max",lair.bounds().max().toShortString());
                facts.put("live_altars",originalLiveAltars((DungeonMobEntity)boss).stream().map(a->java.util.Map.of(
                    "index",a.index(),"position",coordinates(a.body().position()),"bounds",boxCoordinates(a.body().getBoundingBox()),
                    "ready",originalAltarReady((DungeonMobEntity)boss,a))).toList());
                facts.put("last_route",lastGroundPlan);facts.put("player_delta",coordinates(hunter.player.getDeltaMovement()));
                LogUtils.getLogger().info("HG_NPC_COMBAT_BOUND_GEOMETRY {}",new GsonBuilder().create().toJson(facts));
            }
            helper.assertTrue(withinBounds,"Real native NPC combat is finite: "+status());
            helper.assertTrue(originalGateUnloaded&&gateAbsent(),"The real NPC fight never reloads or force-loads its original remote gate");
            if(discoveryEncounterControls.isEmpty())verifyOriginalDiscoveryEncounters();
            var god=(DungeonMobEntity)boss;
            prepareOriginalAltarTickets();
            // BossArrival owns its temporary native NoAI hold. Let its ordinary
            // release tick run; neither alter the hold nor reset the combat clock.
            if(god.isNoAi()){nativeCinematicWaits++;countFightDisposition("cinematic_hold");return;}
            if(!ordinaryMeleeRefused){
                if(!GodDominion.refuses(god,raidBody.damageSources().mobAttack(raidBody))){countFightDisposition("initial_protection_open");return;}
                if(!approachForNpcMelee(true)){countFightDisposition("initial_melee_approach");return;}
                helper.assertTrue(GodDominion.refuses(god,raidBody.damageSources().mobAttack(raidBody)),
                    "The actual native God protection is still closed at the original refused NPC attack");
                raidBody.doHurtTarget(boss);npcRefusals++;
                helper.assertTrue(boss.getHealth()==initialBossHealth&&nativeHits==0
                    &&dungeon.getGameRules().getBoolean(SlrGameRules.GOD_INVINCIBLE),
                    "The real native God protection refuses NPC melee; no divine licence or weapon exception is granted");
                ordinaryMeleeRefused=true;countFightDisposition("initial_refusal_exercised");return;
            }
            // Keep this controlled fight in its original room. Native defense
            // may retain a real original hostile while it actually overlaps the
            // entrant, matching the unchanged defense guard below. Continuing
            // to follow it after that overlap ends can pull the boss far enough
            // to raise its next real altar beyond the original room.
            // The original player room/reach/ray predicates still decide access.
            boolean roomDefense=false;
            if(!DivineAltars.isOpen(god)&&raidBody.getTarget()!=null&&raidBody.getTarget()!=boss){
                var facts=entrantTarget(raidBody.getTarget(),true).facts();roomDefense=true;
                for(String key:List.of("pre_boss_altar_defense","nonboss","current_finder_target","alive","exact_loaded",
                        "entity_ticking","same_lair","overlaps_original_player","native_hostile","instance_matches","origin_encounter_present","origin_marker_unique"))
                    roomDefense&=Boolean.TRUE.equals(facts.get(key));
            }
            if(!roomDefense&&raidBody.getTarget()!=boss){
                var prior=raidBody.getTarget();
                if(++nativeTargetSelections<=8)LogUtils.getLogger().info("HG_NPC_NATIVE_TARGET_SELECTION selection={} game_time={} helper={} previous_target={} previous_type={} previous_position={} original_boss={} boss_position={} altar_open={} previous_overlaps_entrant={}",
                    nativeTargetSelections,now,raidBody.position(),prior==null?"none":prior.getStringUUID(),
                    prior==null?"none":prior.getType().toString(),prior==null?"none":prior.position(),boss.getStringUUID(),boss.position(),DivineAltars.isOpen(god),
                    prior!=null&&prior.getBoundingBox().intersects(hunter.player.getBoundingBox()));
                raidBody.setTarget(boss);
                helper.assertTrue(raidBody.getTarget()==boss,"The native target API retains the actual original admitted opponent for this controlled helper");
            }
            if(defendOriginalAltarOverlap(now)){countFightDisposition("overlap_defence");return;}
            if(altarGroundTransition!=null){advanceAltarGroundTransition(now);countFightDisposition("ground_transition");return;}
            if(altarFallRecovery!=null||groundRecoveryRequired){
                if(altarFallRecovery==null&&!continueNativeRecoveryInput(now)){countFightDisposition("native_recovery_input");return;}
                recoverAltarGroundStart(now,"recovery_projection");countFightDisposition("ground_recovery_projection");return;
            }
            if(!DivineAltars.isOpen(god)){
                if(now%2!=0){countFightDisposition("altar_scan_cadence");return;}
                var altars=originalLiveAltars(god);var choice=altarApproach(god,altars);
                if(choice==null){ordinaryAltarGroundRoute(god,altars,now);countFightDisposition("altar_route_search");return;}
                altarGroundPath.clear(); // Native scan recovery supersedes a plan, never an unfinished step.
                if(!moveToOriginalAltar(choice)){countFightDisposition("altar_approach");return;}
                if(!originalAltarReady(god,choice.target())){countFightDisposition("altar_not_ready");return;}
                var altar=choice.target().body();
                if(!clearAltarPlayerPoint(hunter.player.getBoundingBox(),altar)){countFightDisposition("altar_body_clearance");return;}
                var selected=originalAltarRay(altar,hunter.player.position(),choice.centerAim(),true);
                boolean reachable=hunter.player.canInteractWithEntity(altar,0);
                if(!reachable||!selected.selectable()){
                    var facts=new LinkedHashMap<String,Object>();facts.put("refusal",++altarPickRefusals);
                    facts.put("combat_elapsed_ticks",now-stageTick);facts.put("reachable",reachable);
                    facts.put("player",coordinates(hunter.player.position()));facts.put("candidate",coordinates(choice.position()));
                    facts.put("native_yaw",hunter.player.getYRot());facts.put("native_pitch",hunter.player.getXRot());
                    facts.put("native_direction",coordinates(hunter.player.getViewVector(1)));
                    facts.put("predicted",altarRayFacts(choice.target(),hunter.player.position(),choice.centerAim(),
                        originalAltarRay(altar,hunter.player.position(),choice.centerAim(),false)));
                    facts.put("actual",altarRayFacts(choice.target(),hunter.player.position(),choice.centerAim(),selected));
                    lastAltarPickRefusal=java.util.Map.copyOf(facts);
                    if(altarPickRefusals<=4)LogUtils.getLogger().info("HG_NPC_ALTAR_PICK_REFUSAL {}",new GsonBuilder().create().toJson(facts));
                    countFightDisposition("altar_reach_or_ray");return;
                }
                helper.assertTrue(reachable&&selected.selectable()&&DivineAltars.interaction(god,choice.target().index())==altar,
                    "Every native altar strike comes from a real player in unchanged reach and selects the exact original interaction body before any native block or entity obstruction");
                hunter.player.attack(altar);altarStrikes++;countFightDisposition("altar_strike");return;
            }
            if(lastAttack!=Long.MIN_VALUE&&now-lastAttack<20){countFightDisposition("npc_melee_cadence");return;}
            if(!approachForNpcMelee(false)){countFightDisposition("npc_melee_approach");return;}
            helper.assertTrue(!GodDominion.refuses(god,raidBody.damageSources().mobAttack(raidBody)),
                "The untouched native altar window permits this actual original NPC melee: open="+DivineAltars.isOpen(god)+" "+status());
            java.util.Map<String,Object> impulse=null;
            if(attacks<8){
                impulse=new LinkedHashMap<>();impulse.put("attack",attacks+1);impulse.put("game_tick",now);
                impulse.put("boss_position_before",coordinates(boss.position()));impulse.put("boss_delta_before",coordinates(boss.getDeltaMovement()));
                impulse.put("finder_position",coordinates(raidBody.position()));impulse.put("player_position",coordinates(hunter.player.position()));
                var nativeTarget=((Mob)boss).getTarget();impulse.put("boss_target",nativeTarget==null?"none":nativeTarget.getStringUUID());
                impulse.put("boss_targets_player",nativeTarget==hunter.player);impulse.put("boss_targets_finder",nativeTarget==raidBody);
                impulse.put("room_center",List.of((lair.bounds().min().getX()+lair.bounds().max().getX()+1)*.5,
                    (lair.bounds().min().getZ()+lair.bounds().max().getZ()+1)*.5));
                impulse.put("native_knockback_resistance",boss.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE));
            }
            lastAttack=now;attacks++;raidBody.doHurtTarget(boss);countFightDisposition("npc_melee_submitted");
            if(impulse!=null){impulse.put("boss_delta_after",coordinates(boss.getDeltaMovement()));pendingNativeImpulse=impulse;pendingNativeImpulseTick=now;}
        }
        List<CompoundTag> nativeRewardState(){
            return List.of(UniqueAegisLedger.get(server).save(new CompoundTag(),server.registryAccess()),
                ExceptionalCrystalLedger.get(server).save(new CompoundTag(),server.registryAccess()),
                ExceptionalTreasureLedger.get(server).save(new CompoundTag(),server.registryAccess()));
        }
        void verifyOriginalDiscoveryEncounters()throws Exception{
            // Read the actual private authorization boundary without dispatching
            // death/drop events or reserving a reward. Both bodies already came
            // from the unchanged native generator and remain alive and untouched.
            LivingEntity normal=null;
            net.solocraft.dungeon.runtime.DungeonInstanceSavedData.EncounterState normalEncounter=null;
            String normalMarker="";
            for(var candidate:instance.encounters()){
                if(candidate.boss()||!candidate.activated()||candidate.completed())continue;
                for(var id:candidate.trackedMobs()){
                    if(!(dungeon.getEntity(id) instanceof DungeonMobEntity body)||!body.isAlive()
                            ||body.tier()==MobTier.BOSS||!lair.bounds().contains(body.blockPosition()))continue;
                    var tag=body.getPersistentData();var markerId=tag.getString(DungeonMobLevelAdapter.MARKER_TAG);
                    if(!tag.getBoolean(DungeonMobLevelAdapter.RUNTIME_SPAWN_TAG)
                            ||!instance.id().toString().equals(tag.getString(DungeonMobLevelAdapter.INSTANCE_TAG))
                            ||!candidate.key().equals(tag.getString(DungeonMobLevelAdapter.ENCOUNTER_TAG))
                            ||candidate.markers().stream().filter(value->markerId.equals(value.id())
                                &&lair.bounds().contains(value.position())).count()!=1)continue;
                    normal=body;normalEncounter=candidate;normalMarker=markerId;break;
                }
                if(normal!=null)break;
            }
            // Its separate native wave may still be pending. Continue the same
            // combat tick unchanged, retrying this read only within its old bound.
            if(normal==null)return;
            var authorize=NativeAegisDiscovery.class.getDeclaredMethod("authorize",LivingEntity.class,LivingEntity.class);
            authorize.setAccessible(true);
            var before=nativeRewardState();
            boolean bossPlayer=authorize.invoke(null,boss,hunter.player)!=null;
            boolean bossNpc=authorize.invoke(null,boss,raidBody)!=null;
            helper.assertTrue(encounter.boss()&&bossPlayer&&bossNpc,
                "The original live native boss remains eligible for both real admitted actor kinds before death");
            boolean normalPlayer=authorize.invoke(null,normal,hunter.player)!=null;
            boolean normalNpc=authorize.invoke(null,normal,raidBody)!=null;
            helper.assertTrue(!normalPlayer&&!normalNpc&&nativeRewardState().equals(before),
                "The exact original normal wave refuses both admitted actors without reserving any of the three rewards");
            var row=new LinkedHashMap<String,Object>();row.put("scope","read_only_original_native_authorization");
            row.put("instance",instance.id().toString());row.put("boss",boss.getStringUUID());
            row.put("boss_encounter",encounter.key());row.put("boss_native_role",encounter.boss());
            row.put("boss_player_authorized",bossPlayer);row.put("boss_npc_authorized",bossNpc);
            row.put("normal",normal.getStringUUID());row.put("normal_encounter",normalEncounter.key());
            row.put("normal_marker",normalMarker);row.put("normal_native_role",normalEncounter.boss());
            row.put("normal_player_authorized",normalPlayer);row.put("normal_npc_authorized",normalNpc);
            row.put("reward_ledgers_unchanged",true);discoveryEncounterControls=java.util.Map.copyOf(row);
        }
        boolean defendOriginalAltarOverlap(long now){
            // A native hostile can walk into a stationary entrant. Such an
            // overlap is not missing floor support and cannot be escaped by a
            // collision-free sweep. Defend in place through the ordinary native
            // player attack; never clear an actor, bypass a sweep or move the NPC.
            var overlaps=dungeon.getEntitiesOfClass(LivingEntity.class,hunter.player.getBoundingBox(),
                body->body.getBoundingBox().intersects(hunter.player.getBoundingBox())).stream()
                .sorted(java.util.Comparator.comparing(Entity::getStringUUID)).limit(16).toList();
            for(var target:overlaps){
                var guard=entrantTarget(target,true);if(!guard.eligible())continue;
                if(!hunter.player.canInteractWithEntity(target,0)||!hunter.player.hasLineOfSight(target))continue;
                AltarRay selected=null;
                for(boolean center:new boolean[]{false,true}){
                    var ray=originalAltarRay(target,hunter.player.position(),center,true);
                    if(ray.selectable()){selected=ray;break;}
                }
                if(selected==null)continue;
                float charge=hunter.player.getAttackStrengthScale(.5F);long tick=dungeon.getGameTime();
                if(!Float.isFinite(charge)||charge<1||tick<=lastAltarDefenseAttack)return true;
                helper.assertTrue(hunter.player.getMainHandItem().is(ArtifactContent.GUARDIAN_PENDANT.get())
                        &&ItemStack.matches(prerequisiteFrame,hunter.player.getOffhandItem())
                        &&hunter.player.getInventory().countItem(ArtifactContent.AEGIS_CORE.get())==0
                        &&attackEvents==0&&!UniqueAegisLedger.get(server).discovered(),
                    "Stationary altar defense uses the entrant's original hands before discovery and never attacks the original boss");
                var playerBefore=hunter.player.position();var finderBefore=raidBody.position();var finderMotion=raidBody.getDeltaMovement();
                var finderTarget=raidBody.getTarget();boolean finderNoAi=raidBody.isNoAi();float bossHealth=boss.getHealth();
                var row=new LinkedHashMap<String,Object>();row.put("attempt",++altarDefenseAttempts);row.put("game_time",tick);
                row.put("combat_elapsed_ticks",now-stageTick);row.put("ticks_since_previous_attempt",lastAltarDefenseAttack<0?-1:tick-lastAltarDefenseAttack);
                row.put("native_attack_strength",charge);row.put("native_target_guard",guard.facts());
                row.put("player_bounds",boxCoordinates(hunter.player.getBoundingBox()));row.put("target_bounds",boxCoordinates(target.getBoundingBox()));
                row.put("native_reach",true);row.put("native_selected_original_target",selected.selectable());row.put("line_of_sight",true);
                row.put("boss_no_ai",((Mob)boss).isNoAi());row.put("boss_health_before",bossHealth);
                row.put("target_health_before",target.getHealth());int hitsBefore=altarDefenseHits;double damageBefore=altarDefenseDamage;
                var rewardsBefore=nativeRewardState();
                var nativeRecord=instance.encounter(target.getPersistentData().getString(DungeonMobLevelAdapter.ENCOUNTER_TAG)).orElse(null);
                boolean trackedNormal=nativeRecord!=null&&!nativeRecord.boss()&&nativeRecord.activated()&&!nativeRecord.completed()
                    &&nativeRecord.trackedMobs().contains(target.getUUID())
                    &&target.getPersistentData().getBoolean(DungeonMobLevelAdapter.RUNTIME_SPAWN_TAG);
                lastAltarDefenseAttack=tick;altarDefenseTarget=target;
                try{hunter.player.attack(target);}finally{altarDefenseTarget=null;}
                helper.assertTrue(nativeRewardState().equals(rewardsBefore),
                    "An actual pre-boss nonboss attack or death cannot reserve the unique core, crystal or treasure reward: "+guard.facts());
                altarDefenseLedgerChecks++;
                helper.assertTrue(hunter.player.position().equals(playerBefore)&&raidBody.position().equals(finderBefore)
                        &&raidBody.getDeltaMovement().equals(finderMotion)&&raidBody.getTarget()==finderTarget&&raidBody.isNoAi()==finderNoAi
                        &&boss.getHealth()==bossHealth&&attackEvents==0&&realDeaths==0&&realDrops==0,
                    "Native defense leaves the original finder, original boss and sole NPC boss attribution untouched");
                altarDefenseInvariantChecks++;
                row.put("stationary_player_and_unchanged_finder",true);row.put("original_boss_health_and_attribution_unchanged",true);
                row.put("target_health_after",target.getHealth());row.put("native_damage_hits",altarDefenseHits-hitsBefore);
                row.put("native_damage",altarDefenseDamage-damageBefore);row.put("boss_health_after",boss.getHealth());
                row.put("reward_ledgers_unchanged",true);
                if(trackedNormal&&target.isDeadOrDying()){
                    var death=new LinkedHashMap<String,Object>();death.put("number",++altarDefenseNativeNormalDeaths);
                    death.put("attempt",altarDefenseAttempts);death.put("game_time",tick);death.put("target",target.getStringUUID());
                    death.put("instance",instance.id().toString());death.put("encounter",nativeRecord.key());
                    death.put("marker",target.getPersistentData().getString(DungeonMobLevelAdapter.MARKER_TAG));
                    death.put("native_encounter_boss",nativeRecord.boss());death.put("tracked_before_attack",true);
                    death.put("native_damage_hits",altarDefenseHits-hitsBefore);death.put("reward_ledgers_unchanged",true);
                    death.put("original_boss_alive",boss.isAlive());death.put("boss_health_before",bossHealth);
                    death.put("boss_health_after",boss.getHealth());lastAltarNormalDeath=java.util.Map.copyOf(death);
                    if(firstAltarNormalDeath.isEmpty())firstAltarNormalDeath=lastAltarNormalDeath;
                }
                lastAltarDefense=java.util.Map.copyOf(row);if(firstAltarDefense.isEmpty())firstAltarDefense=lastAltarDefense;
                return true;
            }
            return false;
        }
        java.util.Map<String,Object> altarDefenseFacts(){
            var row=new LinkedHashMap<String,Object>();row.put("schema",1);row.put("scope","original_native_stationary_altar_defense");
            row.put("source_commit",System.getenv().getOrDefault("EXACT_SOURCE",System.getenv().getOrDefault("GITHUB_SHA","local")));
            row.put("fresh_world_run",runId==null?"":runId.toString());row.put("full_acceptance",false);
            row.put("native_combat_tick_limit",10_000);row.put("native_cinematic_wait_ticks",nativeCinematicWaits);
            row.put("attempts",altarDefenseAttempts);row.put("completed_invariant_checks",altarDefenseInvariantChecks);
            row.put("native_damage_hits",altarDefenseHits);row.put("native_damage",altarDefenseDamage);
            row.put("discovery_encounter_controls",discoveryEncounterControls);row.put("reward_ledger_checks",altarDefenseLedgerChecks);
            row.put("native_normal_deaths",altarDefenseNativeNormalDeaths);
            row.put("first_native_normal_death",firstAltarNormalDeath);row.put("last_native_normal_death",lastAltarNormalDeath);
            row.put("first_attack",firstAltarDefense);row.put("last_attack",lastAltarDefense);return row;
        }
        void logAltarDefense(){
            if(altarDefenseLogged||stage<4)return;altarDefenseLogged=true;
            try{
                var text=new GsonBuilder().setPrettyPrinting().create().toJson(altarDefenseFacts())+"\n";
                helper.assertTrue(text.getBytes(java.nio.charset.StandardCharsets.UTF_8).length<=16384,"Stationary altar defense evidence stays within sixteen KiB");
                Files.writeString(Path.of("npc-altar-defense-observation.json"),text,java.nio.charset.StandardCharsets.UTF_8);
                LogUtils.getLogger().info("HG_NPC_ALTAR_DEFENSE_OBSERVATION {}",text);
            }catch(Exception failure){LogUtils.getLogger().warn("HG_NPC_ALTAR_DEFENSE_UNAVAILABLE {}",failure.toString());}
        }
        boolean horizontallyClearOfOriginalCore(net.minecraft.world.phys.AABB playerBounds,net.minecraft.world.phys.AABB dropBounds){
            var pickup=playerBounds.inflate(1,.5,1);
            // Ignore transient falling height and keep one block beyond the
            // actual horizontal pickup prism while the native drop settles.
            return pickup.maxX+1<=dropBounds.minX||pickup.minX-1>=dropBounds.maxX
                ||pickup.maxZ+1<=dropBounds.minZ||pickup.minZ-1>=dropBounds.maxZ;
        }
        void keepPlayerClearOfOriginalCore(ItemEntity drop)throws Exception{
            helper.assertTrue(hunter.player.getInventory().countItem(ArtifactContent.AEGIS_CORE.get())==0,
                "The original NPC-first core has not already entered the player's inventory; custody is never repaired");
            if(drop.isRemoved())return;
            helper.assertTrue(!hunter.player.isPassenger(),"Original NPC-first pickup uses the entrant's actual unmounted pickup volume");
            // Prepare during the unchanged original delay, then maintain that
            // horizontal separation without changing pickup or native combat.
            if(!playerCoreClearancePrepared)helper.assertTrue(drop.hasPickUpDelay(),
                "Initial player clearance precedes expiry of the original delay: player="+hunter.player.position()
                    +" drop="+drop.position()+" age="+drop.tickCount+" bodyTick="+raidBody.tickCount);
            var pickup=hunter.player.getBoundingBox().inflate(1,.5,1);
            if(horizontallyClearOfOriginalCore(hunter.player.getBoundingBox(),drop.getBoundingBox())){
                playerCoreClearancePrepared=true;return;
            }
            helper.assertTrue(drop.hasPickUpDelay()||!pickup.intersects(drop.getBoundingBox()),
                "Bounded clearance maintenance precedes actual pickup overlap after the original delay: player="+hunter.player.position()
                    +" drop="+drop.position()+" age="+drop.tickCount+" bodyTick="+raidBody.tickCount);
            var before=hunter.player.position();var bodyBefore=raidBody.position();var targetBefore=raidBody.getTarget();
            var candidates=new ArrayList<Vec3>();
            for(var offset:List.of(new Vec3(3,0,0),new Vec3(-3,0,0),new Vec3(0,0,3),new Vec3(0,0,-3),
                    new Vec3(2,0,2),new Vec3(-2,0,2),new Vec3(2,0,-2),new Vec3(-2,0,-2))){
                var position=new Vec3(drop.getX()+offset.x,before.y,drop.getZ()+offset.z);
                if(position.distanceToSqr(before)>16||position.distanceToSqr(drop.position())>16
                        ||!lair.bounds().contains(BlockPos.containing(position)))continue;
                var moved=hunter.player.getBoundingBox().move(position.subtract(before));
                if(!horizontallyClearOfOriginalCore(moved,drop.getBoundingBox())||!dungeon.noCollision(hunter.player,moved))continue;
                long chunk=new ChunkPos(BlockPos.containing(position)).toLong();
                if(dungeon.areEntitiesLoaded(chunk)&&dungeon.isPositionEntityTicking(BlockPos.containing(position)))candidates.add(position);
            }
            var clear=candidates.stream().min(java.util.Comparator.comparingDouble(position->position.distanceToSqr(before)))
                .orElse(null);
            helper.assertTrue(clear!=null&&moveWithinOriginalParty(clear,false),
                "An original ready collision-free room point clears player pickup in one existing bounded step without moving its native combatant: player="
                    +before+" drop="+drop.position()+" age="+drop.tickCount);
            helper.assertTrue(horizontallyClearOfOriginalCore(hunter.player.getBoundingBox(),drop.getBoundingBox())
                    &&dungeon.noCollision(hunter.player,hunter.player.getBoundingBox())
                    &&lair.bounds().contains(hunter.player.blockPosition())&&hunter.player.distanceToSqr(drop)<=16
                    &&raidBody.position().equals(bodyBefore)&&raidBody.getTarget()==targetBefore,
                "Actual player pickup stays horizontally clear while the exact original native body and combat target remain unchanged");
            playerCoreClearancePrepared=true;
        }
        record EntrantTargetCheck(boolean eligible,java.util.Map<String,Object> facts){}
        EntrantTargetCheck entrantTarget(LivingEntity target){
            return entrantTarget(target,false);
        }
        EntrantTargetCheck entrantTarget(LivingEntity target,boolean altarDefense){
            var tag=target.getPersistentData();String nativeInstance=tag.getString(DungeonMobLevelAdapter.INSTANCE_TAG);
            String nativeEncounter=tag.getString(DungeonMobLevelAdapter.ENCOUNTER_TAG);
            String nativeMarker=tag.getString(DungeonMobLevelAdapter.MARKER_TAG);
            boolean runtimeSpawn=tag.getBoolean(DungeonMobLevelAdapter.RUNTIME_SPAWN_TAG);
            boolean abilityAdd=tag.getBoolean("slrdungeons_ability_add");
            var nativeRecord=instance.encounter(nativeEncounter).orElse(null);
            boolean tracked=nativeRecord!=null&&nativeRecord.trackedMobs().contains(target.getUUID());
            // Completion clears live tracking, while the pinned native KEEP_FLOOR
            // policy can retain these original tagged bodies. Retain the actual
            // instance/encounter/marker provenance; never recreate live tracking.
            var witness=spawnProvenance.lookup(target);
            boolean scopeHealthy=Boolean.TRUE.equals(witness.facts().get("scope_healthy"));
            boolean untaggedAdd=abilityAdd&&!runtimeSpawn&&nativeInstance.isBlank()
                &&nativeEncounter.isBlank()&&nativeMarker.isBlank();
            var captured=witness.rootOrigin();
            boolean witnessedAdd=untaggedAdd&&witness.observed()&&captured!=null&&captured.runtimeSpawn();
            String originInstance=runtimeSpawn?nativeInstance:witnessedAdd?captured.instance():"";
            String originEncounter=runtimeSpawn?nativeEncounter:witnessedAdd?captured.encounter():"";
            String originMarker=runtimeSpawn?nativeMarker:witnessedAdd?captured.marker():"";
            boolean originalInstance=instance.id().toString().equals(originInstance);
            var originalRecord=instance.encounter(originEncounter).orElse(null);
            var originalMarkers=originalRecord==null?List.<net.solocraft.dungeon.runtime.DungeonInstanceSavedData.EncounterMarker>of():
                originalRecord.markers().stream().filter(value->value.id().equals(originMarker)).toList();
            boolean markerPresent=originalMarkers.size()==1;
            // Original same-instance hallway bodies can enter this lair after the boss dies.
            // Keep their unique native origin marker as provenance; its original position is
            // diagnostic for those entrants. Only the separate stationary overlap
            // exception below requires the original encounter to belong to this lair.
            boolean markerInLair=markerPresent&&lair.bounds().contains(originalMarkers.getFirst().position());
            boolean postBoss=stage==5&&afterPhase==0&&realDeaths==1&&realDrops==1&&boss.isDeadOrDying()&&companionsResumed;
            boolean altarPhase=stage==4&&ordinaryMeleeRefused&&realDeaths==0&&realDrops==0&&boss.isAlive()&&!((Mob)boss).isNoAi();
            boolean overlapping=target.getBoundingBox().intersects(hunter.player.getBoundingBox());
            boolean nonboss=target instanceof DungeonMobEntity nativeMob&&nativeMob.tier()!=MobTier.BOSS
                &&target!=boss&&!originalNativeBosses.contains(target);
            boolean current=raidBody.getTarget()==target,alive=target.isAlive()&&!target.isRemoved();
            boolean loaded=target.level()==dungeon&&dungeon.getEntity(target.getUUID())==target;
            boolean ready=dungeon.areEntitiesLoaded(target.chunkPosition().toLong())&&dungeon.isPositionEntityTicking(target.blockPosition());
            boolean sameLair=lair.bounds().contains(target.blockPosition());
            var player=hunter.player;var playerBox=player.getBoundingBox();
            boolean originalPlayerLoaded=player.serverLevel()==dungeon&&dungeon.getEntity(player.getUUID())==player;
            boolean playerBodyInLair=lair.bounds().contains(BlockPos.containing(playerBox.minX,playerBox.minY,playerBox.minZ))
                &&lair.bounds().contains(BlockPos.containing(Math.nextDown(playerBox.maxX),Math.nextDown(playerBox.maxY),Math.nextDown(playerBox.maxZ)));
            boolean originalLairEncounter=markerInLair&&originalRecord!=null&&originalRecord.activated()
                &&originalRecord.markers().stream().allMatch(value->lair.bounds().contains(value.position()));
            boolean originalFactoryBody=!nativeDefenseOriginUnavailable&&nativeDefenseBodies.containsKey(target)
                &&nativeDefenseBodies.get(target).equals(defenseOrigin(target));
            boolean originalBodyBound=runtimeSpawn?tracked&&originalFactoryBody:witnessedAdd;
            // A wide original lair hostile can overlap the entrant while its feet
            // centre is just outside the room. Only stationary pre-boss defence
            // may admit it, with a fully contained original entrant and this lair's
            // actual tracked body or captured original insertion chain. The NPC's
            // independent same_lair follow guard and all native attack guards remain.
            boolean outsideLairDefense=altarDefense&&altarPhase&&!sameLair&&overlapping
                &&originalPlayerLoaded&&playerBodyInLair&&originalLairEncounter&&originalBodyBound;
            boolean hostile=HunterThreatRules.isHostile(raidBody,target)&&!hunter.player.isAlliedTo(target)&&target.isAttackable();
            String phaseReason=altarDefense?!altarPhase?"not_original_altar_defense_phase":!overlapping?"not_overlapping_original_player":"eligible"
                :!postBoss?"not_original_post_boss_phase":!current?"not_current_finder_target":"eligible";
            String reason=!phaseReason.equals("eligible")?phaseReason:!nonboss?"not_native_nonboss":
                !alive?"not_live_target":!loaded?"not_exact_loaded_target":!ready?"target_not_ticking":!sameLair&&!outsideLairDefense?"outside_original_lair":
                !hostile?"not_native_hostile":!scopeHealthy?"native_spawn_observer_unhealthy":
                !runtimeSpawn&&!witnessedAdd?"no_original_native_spawn_provenance":
                !originalInstance?"wrong_or_absent_native_instance":originalRecord==null?"no_original_native_encounter":
                !markerPresent?"no_unique_original_native_marker":"eligible";
            var facts=new LinkedHashMap<String,Object>();facts.put("eligible",reason.equals("eligible"));facts.put("reason",reason);
            facts.put("target",target.getStringUUID());facts.put("type",target.getType().toString());facts.put("position",coordinates(target.position()));
            facts.put("tier",target instanceof DungeonMobEntity mob?mob.tier().name():"not_dungeon_mob");
            facts.put("native_instance",nativeInstance);facts.put("native_encounter",nativeEncounter);facts.put("native_marker",nativeMarker);
            facts.put("native_runtime_spawn",runtimeSpawn);facts.put("native_ability_add",abilityAdd);
            facts.put("origin_kind",runtimeSpawn?"native_runtime_spawn":witnessedAdd?"observed_original_native_add":"unproved");
            facts.put("origin_instance",originInstance);facts.put("origin_encounter",originEncounter);facts.put("origin_marker",originMarker);
            facts.put("instance_matches",originalInstance);facts.put("origin_encounter_present",originalRecord!=null);
            facts.put("origin_marker_unique",markerPresent);facts.put("origin_marker_in_original_lair",markerInLair);
            facts.put("instance_completed",instance.completed());facts.put("origin_encounter_completed",originalRecord!=null&&originalRecord.completed());
            facts.put("native_keep_floor_after_boss",dungeon.getGameRules().getBoolean(SlrGameRules.KEEP_FLOOR));
            facts.put("native_spawn_witness",compactSpawnWitness(witness));facts.put("encounter_present",nativeRecord!=null);
            facts.put("tracked_membership_evaluated",nativeRecord!=null);facts.put("tracked_original_uuid",tracked);
            facts.put("tracking_is_post_boss_origin_requirement",false);facts.put("post_boss",postBoss);facts.put("nonboss",nonboss);
            facts.put("pre_boss_altar_defense",altarDefense&&altarPhase);facts.put("overlaps_original_player",overlapping);
            facts.put("current_finder_target",current);facts.put("alive",alive);facts.put("exact_loaded",loaded);
            facts.put("entity_ticking",ready);facts.put("same_lair",sameLair);facts.put("native_hostile",hostile);
            facts.put("outside_lair_stationary_defense",outsideLairDefense);
            if(outsideLairDefense){
                facts.put("original_player_exact_loaded",originalPlayerLoaded);facts.put("original_player_body_in_lair",playerBodyInLair);
                facts.put("original_lair_encounter",originalLairEncounter);facts.put("native_origin_body_bound",originalBodyBound);
                facts.put("original_runtime_factory_body",originalFactoryBody);
                facts.put("original_lair_boundary",java.util.Map.of(
                    "min",List.of(lair.bounds().min().getX(),lair.bounds().min().getY(),lair.bounds().min().getZ()),
                    "max",List.of(lair.bounds().max().getX(),lair.bounds().max().getY(),lair.bounds().max().getZ()),
                    "origin_marker",List.of(originalMarkers.getFirst().position().getX(),originalMarkers.getFirst().position().getY(),originalMarkers.getFirst().position().getZ())));
            }
            return new EntrantTargetCheck(reason.equals("eligible"),facts);
        }
        java.util.Map<String,Object> compactSpawnWitness(NpcNativeSpawnProvenanceObservation.Witness witness){
            var facts=new LinkedHashMap<String,Object>();
            for(var key:List.of("observed","reason","scope_healthy","overflowed","observer_errors","first_scope_failure",
                    "successful_original_insertion_observed","original_insertion_outcome","exact_child_reference","attempt","chain_depth"))
                if(witness.facts().containsKey(key))facts.put(key,witness.facts().get(key));
            var chain=new ArrayList<java.util.Map<String,Object>>();
            if(witness.facts().get("observed_parent_chain") instanceof List<?> rows)for(var value:rows)
                if(value instanceof java.util.Map<?,?> edge)chain.add(java.util.Map.of(
                    "attempt",edge.get("attempt"),"caster",edge.get("caster"),"child",edge.get("child"),"original_return",edge.get("original_return")));
            facts.put("observed_parent_chain",chain);facts.put("raw_origin_details_omitted_from_summary",true);
            facts.put("full_observer_receipt","npc-native-spawn-provenance-observation.json");return facts;
        }
        boolean clearEntrantVolume(net.minecraft.world.phys.AABB volume,ItemEntity drop){
            var min=BlockPos.containing(volume.minX,volume.minY,volume.minZ);
            var max=BlockPos.containing(Math.nextDown(volume.maxX),Math.nextDown(volume.maxY),Math.nextDown(volume.maxZ));
            if(!observeEntrantApproachGuard("room_min",0,lair.bounds().contains(min))
                    ||!observeEntrantApproachGuard("room_max",0,lair.bounds().contains(max))
                    ||!observeEntrantApproachGuard("core_clear",0,horizontallyClearOfOriginalCore(volume,drop.getBoundingBox())))return false;
            for(int x=min.getX()>>4;x<=max.getX()>>4;x++)for(int z=min.getZ()>>4;z<=max.getZ()>>4;z++)
                if(!observeEntrantApproachGuard("entities_loaded",ChunkPos.asLong(x,z),dungeon.areEntitiesLoaded(ChunkPos.asLong(x,z)))
                        ||!observeEntrantApproachGuard("entity_ticking",ChunkPos.asLong(x,z),dungeon.isPositionEntityTicking(new BlockPos(x<<4,min.getY(),z<<4))))return false;
            return observeEntrantApproachGuard("no_collision",0,dungeon.noCollision(hunter.player,volume));
        }
        Vec3 entrantApproach(LivingEntity target,ItemEntity drop,long now){
            var before=hunter.player.position();var bounds=target.getBoundingBox();
            double radius=Math.max(bounds.getXsize(),bounds.getZsize())*.5+hunter.player.getBbWidth()*.5+.5;
            double range=hunter.player.entityInteractionRange();var candidates=new ArrayList<Vec3>();
            beginEntrantApproachObservation(target,drop,now,before,bounds,radius,range);
            try{
                for(double height:new double[]{0,.75,1.5})for(var offset:List.of(
                        new Vec3(radius,0,0),new Vec3(-radius,0,0),new Vec3(0,0,radius),new Vec3(0,0,-radius),
                        new Vec3(radius,0,radius),new Vec3(-radius,0,radius),new Vec3(radius,0,-radius),new Vec3(-radius,0,-radius))){
                    var candidate=target.position().add(offset).add(0,height,0);var delta=candidate.subtract(before);
                    var eye=candidate.add(0,hunter.player.getEyeHeight(),0);double distanceSquared=bounds.distanceToSqr(eye);
                    boolean outside=distanceSquared>=range*range;beginEntrantApproachCandidate(candidate,eye,distanceSquared,outside);
                    if(outside){finishEntrantApproachCandidate("outside_native_reach");continue;}
                    if(!observedEntrantApproachVolume("endpoint",hunter.player.getBoundingBox().move(delta),drop)){
                        finishEntrantApproachCandidate("endpoint_volume_refused");continue;
                    }
                    if(!observedEntrantApproachVolume("sweep",hunter.player.getBoundingBox().expandTowards(delta),drop)){
                        finishEntrantApproachCandidate("full_sweep_refused");continue;
                    }
                    var targetEye=target.getEyePosition();
                    var sight=dungeon.clip(new net.minecraft.world.level.ClipContext(eye,targetEye,
                        net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,hunter.player));
                    boolean visible=sight.getType()==net.minecraft.world.phys.HitResult.Type.MISS;
                    observeEntrantApproachClip(eye,targetEye,sight);
                    finishEntrantApproachCandidate(visible?"eligible":"native_clip_blocked");
                    if(visible)candidates.add(candidate);
                }
                var selected=candidates.stream().min(java.util.Comparator.comparingDouble(value->value.distanceToSqr(before))).orElse(null);
                finishEntrantApproachObservation(selected);return selected;
            }finally{if(entrantApproachObservation!=null&&!entrantApproachObservation.completed)entrantApproachAborted++;entrantApproachObservation=null;}
        }
        void beginEntrantApproachObservation(LivingEntity target,ItemEntity drop,long now,Vec3 before,
                net.minecraft.world.phys.AABB bounds,double radius,double range){
            entrantApproachCalls++;
            try{
                var row=new EntrantApproachObservation();row.facts.put("call",entrantApproachCalls);row.facts.put("game_time",now);
                row.facts.put("custody_elapsed_ticks",now-stageTick);row.facts.put("player",hunter.player.getStringUUID());
                row.facts.put("target",target.getStringUUID());row.facts.put("original_drop",drop.getStringUUID());
                row.facts.put("player_position",coordinates(before));row.facts.put("player_bounds",boxCoordinates(hunter.player.getBoundingBox()));
                row.facts.put("player_eye_height",hunter.player.getEyeHeight());row.facts.put("target_position",coordinates(target.position()));
                row.facts.put("target_bounds",boxCoordinates(bounds));row.facts.put("target_type",target.getType().toString());
                row.facts.put("core_position",coordinates(drop.position()));row.facts.put("core_bounds",boxCoordinates(drop.getBoundingBox()));
                row.facts.put("native_range",range);row.facts.put("radius",radius);entrantApproachObservation=row;
            }catch(Exception failure){entrantApproachObservationErrors++;entrantApproachObservation=null;}
        }
        void beginEntrantApproachCandidate(Vec3 candidate,Vec3 eye,double distanceSquared,boolean outside){
            var row=entrantApproachObservation;if(row==null)return;
            try{
                row.candidates++;row.candidate=new LinkedHashMap<>();row.candidate.put("index",row.candidates);
                row.candidate.put("position",coordinates(candidate));row.candidate.put("eye",coordinates(eye));
                row.candidate.put("range_distance_squared",distanceSquared);row.candidate.put("range_rejected",outside);
                row.candidate.put("endpoint_evaluated",false);row.candidate.put("sweep_evaluated",false);row.candidate.put("clip_evaluated",false);
            }catch(Exception failure){entrantApproachObservationErrors++;row.candidate=null;}
        }
        boolean observedEntrantApproachVolume(String scope,net.minecraft.world.phys.AABB volume,ItemEntity drop){
            var row=entrantApproachObservation;
            if(row!=null&&row.candidate!=null)try{
                row.volume=new LinkedHashMap<>();row.volumeChecks=new LinkedHashMap<>();row.volumeScope=scope;
                row.volume.put("volume",boxCoordinates(volume));row.volume.put("checks",row.volumeChecks);
                row.volume.put("first_false_guard",java.util.Map.of());row.candidate.put(scope+"_evaluated",true);row.candidate.put(scope,row.volume);
            }catch(Exception failure){entrantApproachObservationErrors++;row.volume=null;row.volumeChecks=null;row.volumeScope=null;}
            try{
                boolean result=clearEntrantVolume(volume,drop);
                if(row!=null&&row.volume!=null)try{row.volume.put("original_return",result);}catch(Exception failure){entrantApproachObservationErrors++;}
                return result;
            }finally{if(row!=null){row.volume=null;row.volumeChecks=null;row.volumeScope=null;}}
        }
        boolean observeEntrantApproachGuard(String guard,long chunk,boolean result){
            var row=entrantApproachObservation;
            if(row!=null&&row.volume!=null&&row.volumeChecks!=null)try{
                row.volumeChecks.merge(guard+":"+result,1,Integer::sum);
                if(!result){row.falseGuards.merge(row.volumeScope+"."+guard,1,Integer::sum);
                    var facts=new LinkedHashMap<String,Object>();facts.put("guard",guard);facts.put("original_return",false);
                    if(guard.equals("entities_loaded")||guard.equals("entity_ticking"))facts.put("chunk",chunk);
                    row.volume.put("first_false_guard",facts);}
            }catch(Exception failure){entrantApproachObservationErrors++;}
            return result;
        }
        void observeEntrantApproachClip(Vec3 from,Vec3 to,net.minecraft.world.phys.BlockHitResult hit){
            var row=entrantApproachObservation;if(row==null||row.candidate==null)return;
            try{
                var block=hit.getBlockPos();row.candidate.put("clip_evaluated",true);
                var facts=java.util.Map.of("from",coordinates(from),"to",coordinates(to),"type",hit.getType().name(),
                    "hit",coordinates(hit.getLocation()),"block",List.of(block.getX(),block.getY(),block.getZ()),
                    "face",hit.getDirection().name(),"inside",hit.isInside());
                row.candidate.put("clip",facts);
                if(hit.getType()!=net.minecraft.world.phys.HitResult.Type.MISS&&row.firstBlockedClip.isEmpty())
                    row.firstBlockedClip=java.util.Map.of("index",row.candidates,"position",row.candidate.get("position"),"clip",facts);
            }catch(Exception failure){entrantApproachObservationErrors++;}
        }
        void finishEntrantApproachCandidate(String outcome){
            var row=entrantApproachObservation;if(row==null||row.candidate==null)return;
            try{
                row.counts.merge(outcome,1,Integer::sum);row.candidate.put("outcome",outcome);
                if(!outcome.equals("eligible")){if(row.firstRejected.isEmpty())row.firstRejected=row.candidate;row.lastRejected=row.candidate;}
            }catch(Exception failure){entrantApproachObservationErrors++;}
        }
        void finishEntrantApproachObservation(Vec3 selected){
            var row=entrantApproachObservation;if(row==null)return;
            try{
                row.completed=true;entrantApproachCompleted++;
                for(var entry:row.counts.entrySet())entrantApproachCounts.merge(entry.getKey(),entry.getValue(),Integer::sum);
                for(var entry:row.falseGuards.entrySet())entrantApproachFalseGuards.merge(entry.getKey(),entry.getValue(),Integer::sum);
                if(selected!=null){entrantApproachSelected++;return;}
                entrantApproachFailed++;row.facts.put("failed_call",entrantApproachFailed);row.facts.put("candidate_counts",row.counts);
                row.facts.put("false_guards",row.falseGuards);row.facts.put("first_blocked_clip",row.firstBlockedClip);
                row.facts.put("first_rejected",row.firstRejected);row.facts.put("last_rejected",row.lastRejected);
                if(firstEntrantApproachFailure.isEmpty())firstEntrantApproachFailure=row.facts;lastEntrantApproachFailure=row.facts;
            }catch(Exception failure){entrantApproachObservationErrors++;}
        }
        void logEntrantApproachObservation(){
            if(entrantApproachLogged||stage<4)return;entrantApproachLogged=true;
            try{
                var facts=new LinkedHashMap<String,Object>();facts.put("schema",1);facts.put("scope","original_native_entrant_approach");
                String source=System.getenv("EXACT_SOURCE");if(source==null||source.isBlank())source=System.getenv("GITHUB_SHA");
                facts.put("source_commit",source==null||source.isBlank()?"local":source);facts.put("fresh_world_run",runId.toString());
                facts.put("diagnostic_only",true);facts.put("stage",stage);facts.put("instance",instance.id().toString());
                facts.put("player",hunter.player.getStringUUID());facts.put("finder",raidBody.getStringUUID());
                facts.put("lair_min",List.of(lair.bounds().min().getX(),lair.bounds().min().getY(),lair.bounds().min().getZ()));
                facts.put("lair_max",List.of(lair.bounds().max().getX(),lair.bounds().max().getY(),lair.bounds().max().getZ()));
                facts.put("caps",java.util.Map.of("bytes",16384,"positions_per_call",24,"failed_call_samples",2,"rejected_candidate_samples_per_call",2,
                    "blocked_clip_samples_per_failed_call",1,"false_guard_keys",12));
                facts.put("calls",entrantApproachCalls);facts.put("completed_calls",entrantApproachCompleted);facts.put("aborted_calls",entrantApproachAborted);
                facts.put("no_candidate_calls",entrantApproachFailed);facts.put("selected_calls",entrantApproachSelected);
                facts.put("candidate_counts",entrantApproachCounts);facts.put("false_guards",entrantApproachFalseGuards);
                facts.put("observation_errors",entrantApproachObservationErrors);
                facts.put("first_no_candidate",firstEntrantApproachFailure);facts.put("last_no_candidate",lastEntrantApproachFailure);
                String text=new GsonBuilder().create().toJson(facts)+"\n";
                if(text.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>16384)throw new IllegalStateException("entrant approach observation exceeds16384 bytes");
                Files.writeString(Path.of("npc-entrant-approach-observation.json"),text,java.nio.charset.StandardCharsets.UTF_8);
                LogUtils.getLogger().info("HG_NPC_ENTRANT_APPROACH_OBSERVATION {}",new GsonBuilder().setPrettyPrinting().create().toJson(facts));
            }catch(Exception failure){LogUtils.getLogger().warn("HG_NPC_ENTRANT_APPROACH_UNAVAILABLE {}",failure.toString());}
        }
        boolean clearEntrantDetourSegment(Vec3 from,Vec3 to,ItemEntity drop){
            var delta=to.subtract(from);
            return clearAltarGroundSegment(from,to)
                &&clearEntrantVolume(altarGroundBox(to),drop)
                &&clearEntrantVolume(altarGroundBox(from).expandTowards(delta),drop);
        }
        void entrantDetourWait(String reason,long now){
            entrantDetourWaits++;lastEntrantDetourWait=java.util.Map.of("reason",reason,"game_time",now,
                "custody_elapsed_ticks",now-stageTick,"player",coordinates(hunter.player.position()),
                "pending_fall",entrantDetourFall!=null);
        }
        void planEntrantDetour(LivingEntity target,ItemEntity drop,long now){
            if(lastEntrantDetourPlan!=Long.MIN_VALUE){
                helper.assertTrue(now-lastEntrantDetourPlan>=20,"Entrant detour replanning preserves the original twenty-tick navigation cadence");
                entrantDetourMinPlan=Math.min(entrantDetourMinPlan,now-lastEntrantDetourPlan);
            }
            lastEntrantDetourPlan=now;entrantDetourPlans++;var search=new GroundSearch();
            var start=hunter.player.position();var support=altarGroundSupport(start);
            var bounds=target.getBoundingBox();double range=hunter.player.entityInteractionRange();
            java.util.function.ToDoubleFunction<Vec3> distance=value->bounds.distanceToSqr(value.add(0,hunter.player.getEyeHeight(),0));
            String result="no_route";GroundNode goal=null;
            if(support==null||!clearEntrantVolume(altarGroundBox(start),drop))result="unsupported_or_unclear_start";
            else if(entrantDetourTriedGoals.size()>=ALTAR_ROUTE_WAYPOINTS)result="goal_budget";
            else{
                if(distance.applyAsDouble(start)<range*range)entrantDetourTriedGoals.add(altarGroundKey(start));
                var open=new java.util.PriorityQueue<GroundNode>(java.util.Comparator
                    .comparingDouble((GroundNode value)->distance.applyAsDouble(value.support().point())).thenComparingInt(GroundNode::length));
                var seen=new java.util.HashSet<String>();open.add(new GroundNode(support,null,0));seen.add(altarGroundKey(start));search.nodes=1;
                searchLoop:while(!open.isEmpty()&&search.expanded<ALTAR_ROUTE_NODES&&!search.limited){
                    var node=open.remove();search.expanded++;var at=node.support().point();
                    if(node.parent()!=null&&!entrantDetourTriedGoals.contains(altarGroundKey(at))&&distance.applyAsDouble(at)<range*range){
                        goal=node;result="found_supported_waypoint_route";break;
                    }
                    if(node.length()>=ALTAR_ROUTE_WAYPOINTS)continue;
                    for(var column:NpcGroundColumns.neighbors(at.x,at.z)){
                        for(var next:altarGroundSupports(column.x(),column.z(),at.y,at.y,search)){
                            if(search.edges>=ALTAR_ROUTE_EDGES){search.limited=true;break searchLoop;}search.edges++;
                            var key=altarGroundKey(next.point());if(seen.contains(key))continue;
                            // Same-height edges need no unsupported rise corner or new step state.
                            if(Math.abs(next.point().y-at.y)>ALTAR_SUPPORT_EPS
                                    ||!clearEntrantDetourSegment(at,next.point(),drop)){search.blocked++;continue;}
                            if(search.nodes>=ALTAR_ROUTE_NODES){search.limited=true;break searchLoop;}
                            seen.add(key);search.nodes++;open.add(new GroundNode(next,node,node.length()+1));
                        }
                        if(search.limited)break searchLoop;
                    }
                }
                if(goal==null&&search.limited)result="search_budget";
            }
            entrantDetourPath.clear();
            if(goal!=null)for(var node=goal;node.parent()!=null;node=node.parent())entrantDetourPath.addFirst(node.support());
            entrantDetourMaxNodes=Math.max(entrantDetourMaxNodes,search.nodes);entrantDetourMaxEdges=Math.max(entrantDetourMaxEdges,search.edges);
            entrantDetourMaxProbes=Math.max(entrantDetourMaxProbes,search.probes);entrantDetourMaxWaypoints=Math.max(entrantDetourMaxWaypoints,entrantDetourPath.size());
            var facts=new LinkedHashMap<String,Object>();facts.put("plan",entrantDetourPlans);facts.put("game_time",now);
            facts.put("custody_elapsed_ticks",now-stageTick);facts.put("target",target.getStringUUID());facts.put("target_bounds",boxCoordinates(bounds));
            facts.put("start",coordinates(start));facts.put("native_range",range);facts.put("player_eye_height",hunter.player.getEyeHeight());facts.put("result",result);
            facts.put("nodes",search.nodes);facts.put("expanded_nodes",search.expanded);facts.put("edge_candidates",search.edges);
            facts.put("neighbor_support_probes",search.probes);facts.put("support_faces_examined",search.faces);
            facts.put("blocked_edges",search.blocked);facts.put("waypoints",entrantDetourPath.size());facts.put("tried_goals",entrantDetourTriedGoals.size());
            facts.put("goal",goal==null?List.of():coordinates(goal.support().point()));facts.put("goal_is_attack_authority",false);
            if(firstEntrantDetourPlan.isEmpty())firstEntrantDetourPlan=facts;lastEntrantDetourPlanFacts=facts;
        }
        boolean prepareEntrantDetourFall(ItemEntity drop,long now){
            if(lastEntrantDetourFallSearch!=Long.MIN_VALUE&&now-lastEntrantDetourFallSearch<20)return false;
            if(lastEntrantDetourFallSearch!=Long.MIN_VALUE)
                entrantDetourMinFallSearch=Math.min(entrantDetourMinFallSearch,now-lastEntrantDetourFallSearch);
            lastEntrantDetourFallSearch=now;entrantDetourFallSearches++;var from=hunter.player.position();
            GroundSupport landing=null;int queries=0;double upper=from.y;
            while(queries<ALTAR_FALL_WINDOWS&&upper>lair.bounds().min().getY()){
                double lower=Math.max(lair.bounds().min().getY(),upper-1);
                var supports=altarGroundSupports(from.x,from.z,lower,upper,null);queries++;
                if(!supports.isEmpty()){landing=supports.getFirst();break;} // Never pass through a nearer actual support.
                upper=lower;
            }
            entrantDetourFallWindows+=queries;entrantDetourFallMaxWindows=Math.max(entrantDetourFallMaxWindows,queries);
            var facts=new LinkedHashMap<String,Object>();facts.put("search",entrantDetourFallSearches);facts.put("game_time",now);
            facts.put("custody_elapsed_ticks",now-stageTick);facts.put("from",coordinates(from));facts.put("player_bounds",boxCoordinates(hunter.player.getBoundingBox()));
            facts.put("support_windows",queries);facts.put("window_height",1);facts.put("room_min_y",lair.bounds().min().getY());
            String result="no_landing";
            if(landing!=null){
                var to=landing.point();double descent=from.y-to.y;var segments=new ArrayList<Vec3>();
                if(descent>ALTAR_SUPPORT_EPS&&descent<=ALTAR_FALL_SEGMENTS+ALTAR_SUPPORT_EPS){
                    for(int index=1;index<=ALTAR_FALL_SEGMENTS;index++){
                        double nextY=Math.max(to.y,from.y-index);segments.add(new Vec3(from.x,nextY,from.z));if(nextY==to.y)break;
                    }
                    Vec3 previous=from;boolean clear=clearEntrantVolume(altarGroundBox(from),drop);
                    for(var next:segments){if(!clearEntrantDetourSegment(previous,next,drop)){clear=false;break;}previous=next;}
                    if(clear&&!segments.isEmpty()&&segments.getLast().equals(to)){
                        result="supported_landing_found";entrantDetourFall=new GroundFallRecovery(++entrantDetourFalls,entrantDetourFallSearches,from,to,segments);
                        entrantDetourPath.clear();entrantDetourMaxFall=Math.max(entrantDetourMaxFall,descent);
                    }else result="original_core_or_segment_refused";
                    facts.put("landing",coordinates(to));facts.put("landing_support",boxCoordinates(landing.shape()));facts.put("segments",segments.size());
                }else result="landing_outside_original_finite_descent";
            }
            facts.put("result",result);if(firstEntrantDetourFallSearch.isEmpty())firstEntrantDetourFallSearch=facts;lastEntrantDetourFallSearchFacts=facts;
            return entrantDetourFall!=null;
        }
        boolean moveEntrantDetourSegment(Vec3 next,ItemEntity drop,long now,String kind,GroundSupport destination,boolean complete)throws Exception{
            var from=hunter.player.position();var delta=next.subtract(from);boolean fall=kind.equals("supported_downward_recovery");
            helper.assertTrue(lastNavigationTick!=now&&(fall||entrantDetourTarget!=null&&raidBody.getTarget()==entrantDetourTarget)
                    &&clearEntrantVolume(hunter.player.getBoundingBox(),drop)&&clearEntrantDetourSegment(from,next,drop)
                    &&(fall?delta.x==0&&delta.z==0&&delta.y<0&&delta.y>=-1-ALTAR_SUPPORT_EPS
                        :Math.abs(delta.y)<=ALTAR_SUPPORT_EPS&&delta.length()<=Math.sqrt(2)+ALTAR_SUPPORT_EPS&&altarGroundSupport(from)!=null),
                "Entrant detours retain actual support, original core clearance and every native-ready collision-qualified bounded segment");
            var bodyPosition=raidBody.position();var bodyMotion=raidBody.getDeltaMovement();var bodyTarget=raidBody.getTarget();boolean bodyNoAi=raidBody.isNoAi();
            var beforeBounds=hunter.player.getBoundingBox();moveWithinOriginalParty(next,false);var after=hunter.player.position();
            if(after.equals(from))return false;
            var actualSupport=altarGroundSupport(after);
            helper.assertTrue(after.distanceToSqr(next)<=ALTAR_SUPPORT_EPS*ALTAR_SUPPORT_EPS&&after.distanceTo(from)<=4+ALTAR_SUPPORT_EPS
                    &&clearEntrantVolume(hunter.player.getBoundingBox(),drop)&&(!complete||actualSupport!=null)
                    &&raidBody.position().equals(bodyPosition)&&raidBody.getDeltaMovement().equals(bodyMotion)
                    &&raidBody.getTarget()==bodyTarget&&raidBody.isNoAi()==bodyNoAi,
                "Only the original player moves; completed detour edges and falls end on actual support without moving or changing the native NPC");
            if(lastEntrantDetourMove!=Long.MIN_VALUE){
                helper.assertTrue(now>lastEntrantDetourMove,"Entrant detour executes at most one original movement segment per tick");
                entrantDetourMinMove=Math.min(entrantDetourMinMove,now-lastEntrantDetourMove);
            }
            lastEntrantDetourMove=now;entrantDetourMoves++;if(fall)entrantDetourFallMoves++;else entrantDetourLevelMoves++;
            double distance=after.distanceTo(from),finderDistance=raidBody.position().distanceTo(bodyPosition);
            entrantDetourMaxSegment=Math.max(entrantDetourMaxSegment,distance);entrantDetourMaxFinderDisplacement=Math.max(entrantDetourMaxFinderDisplacement,finderDistance);
            var facts=new LinkedHashMap<String,Object>();facts.put("sequence",entrantDetourMoves);facts.put("game_time",now);facts.put("custody_elapsed_ticks",now-stageTick);
            facts.put("kind",kind);facts.put("from",coordinates(from));facts.put("to",coordinates(after));facts.put("player_bounds_before",boxCoordinates(beforeBounds));
            facts.put("core_bounds",boxCoordinates(drop.getBoundingBox()));facts.put("displacement",distance);facts.put("complete",complete);
            facts.put("destination",coordinates(destination.point()));facts.put("destination_support",boxCoordinates(destination.shape()));
            facts.put("to_supported",actualSupport!=null);facts.put("actual_support",actualSupport==null?List.of():boxCoordinates(actualSupport.shape()));
            facts.put("original_endpoint_and_sweep_revalidated",true);facts.put("npc_displacement",finderDistance);facts.put("npc_motion_target_ai_unchanged",true);
            facts.put("ticket_count",tickets.size());facts.put("attack_authorized",false);
            facts.put("planned_target",entrantDetourTarget==null?"none":entrantDetourTarget.getStringUUID());
            facts.put("current_target",raidBody.getTarget()==null?"none":raidBody.getTarget().getStringUUID());
            facts.put("fall",fall?java.util.Map.of("id",entrantDetourFall.id,"search",entrantDetourFall.search,
                "start",coordinates(entrantDetourFall.start),"landing",coordinates(entrantDetourFall.landing),
                "segment",entrantDetourFall.next+1,"segments",entrantDetourFall.segments.size()):java.util.Map.of());
            if(firstEntrantDetourMove.isEmpty())firstEntrantDetourMove=facts;lastEntrantDetourMoveFacts=facts;entrantCombatObservation.moved(distance);return true;
        }
        void advanceEntrantDetourFall(ItemEntity drop,long now)throws Exception{
            var fall=entrantDetourFall;if(fall==null||lastNavigationTick==now)return;
            var from=hunter.player.position();var landing=altarGroundSupport(fall.landing);
            if(from.distanceToSqr(fall.expected())>ALTAR_SUPPORT_EPS*ALTAR_SUPPORT_EPS||landing==null){
                entrantDetourFallsInvalidated++;entrantDetourFall=null;entrantDetourWait("actual_fall_position_or_support_changed",now);return;
            }
            Vec3 previous=from;
            for(int i=fall.next;i<fall.segments.size();i++){
                if(!clearEntrantDetourSegment(previous,fall.segments.get(i),drop)){entrantDetourWait("original_remaining_fall_sweep_refused",now);return;}
                previous=fall.segments.get(i);
            }
            boolean complete=fall.next+1==fall.segments.size();
            if(!moveEntrantDetourSegment(fall.segments.get(fall.next),drop,now,"supported_downward_recovery",landing,complete))return;
            if(complete){entrantDetourFallsCompleted++;entrantDetourFall=null;}else fall.next++;
        }
        void ordinaryEntrantDetour(LivingEntity target,ItemEntity drop,long now)throws Exception{
            if(lastNavigationTick==now)return;
            if(entrantDetourTarget!=target){entrantDetourTarget=target;entrantDetourPath.clear();entrantDetourTriedGoals.clear();}
            var from=hunter.player.position();
            if(!clearEntrantVolume(hunter.player.getBoundingBox(),drop)){entrantDetourWait("original_start_volume_refused",now);return;}
            if(altarGroundSupport(from)==null){
                if(prepareEntrantDetourFall(drop,now))advanceEntrantDetourFall(drop,now);
                else entrantDetourWait("no_clear_supported_downward_start",now);
                return;
            }
            if(!entrantDetourPath.isEmpty()){
                var goal=entrantDetourPath.getLast().point();double range=hunter.player.entityInteractionRange();
                if(target.getBoundingBox().distanceToSqr(goal.add(0,hunter.player.getEyeHeight(),0))>=range*range)entrantDetourPath.clear();
            }
            if(entrantDetourPath.isEmpty()){
                if(lastEntrantDetourPlan!=Long.MIN_VALUE&&now-lastEntrantDetourPlan<20){entrantDetourWait("original_replan_cadence",now);return;}
                planEntrantDetour(target,drop,now);
            }
            if(entrantDetourPath.isEmpty()){entrantDetourWait("no_supported_core_clear_route",now);return;}
            var next=entrantDetourPath.getFirst();var currentSupport=altarGroundSupport(next.point());var delta=next.point().subtract(from);
            if(currentSupport==null||Math.abs(delta.y)>ALTAR_SUPPORT_EPS||delta.length()>Math.sqrt(2)+ALTAR_SUPPORT_EPS
                    ||!clearEntrantDetourSegment(from,next.point(),drop)){
                entrantDetourInvalidations++;entrantDetourPath.clear();entrantDetourWait("actual_supported_edge_changed",now);return;
            }
            if(moveEntrantDetourSegment(next.point(),drop,now,"supported_horizontal_waypoint",currentSupport,true))entrantDetourPath.removeFirst();
        }
        void logEntrantDetourObservation(){
            if(entrantDetourLogged||stage<4)return;entrantDetourLogged=true;
            try{
                var facts=new LinkedHashMap<String,Object>();facts.put("schema",1);facts.put("scope","original_native_entrant_supported_detour");
                String source=System.getenv("EXACT_SOURCE");if(source==null||source.isBlank())source=System.getenv("GITHUB_SHA");
                facts.put("source_commit",source==null||source.isBlank()?"local":source);facts.put("fresh_world_run",runId.toString());
                facts.put("diagnostic_only",true);facts.put("stage",stage);facts.put("instance",instance.id().toString());facts.put("player",hunter.player.getStringUUID());
                facts.put("finder",raidBody.getStringUUID());facts.put("original_drop",originalDrop==null?"none":originalDrop.toString());
                facts.put("lair_min",List.of(lair.bounds().min().getX(),lair.bounds().min().getY(),lair.bounds().min().getZ()));
                facts.put("lair_max",List.of(lair.bounds().max().getX(),lair.bounds().max().getY(),lair.bounds().max().getZ()));
                facts.put("caps",java.util.Map.of("bytes",16384,"nodes",ALTAR_ROUTE_NODES,"edges",ALTAR_ROUTE_EDGES,"waypoints",ALTAR_ROUTE_WAYPOINTS,
                    "replan_ticks",20,"fall_windows",ALTAR_FALL_WINDOWS,"fall_segments",ALTAR_FALL_SEGMENTS,"fall_step",1,"samples_per_kind",2));
                facts.put("direct_scan_positions",24);facts.put("direct_scan_failures",entrantApproachFailed);facts.put("prospective_pick_rays",0);
                facts.put("plans",entrantDetourPlans);facts.put("moves",entrantDetourMoves);facts.put("horizontal_moves",entrantDetourLevelMoves);
                facts.put("fall_moves",entrantDetourFallMoves);facts.put("invalidations",entrantDetourInvalidations);facts.put("waits",entrantDetourWaits);
                facts.put("maximum_nodes",entrantDetourMaxNodes);facts.put("maximum_edges",entrantDetourMaxEdges);facts.put("maximum_support_probes",entrantDetourMaxProbes);
                facts.put("maximum_waypoints",entrantDetourMaxWaypoints);facts.put("maximum_segment",entrantDetourMaxSegment);
                facts.put("maximum_finder_displacement",entrantDetourMaxFinderDisplacement);
                facts.put("minimum_replan_interval",entrantDetourMinPlan==Long.MAX_VALUE?0:entrantDetourMinPlan);
                facts.put("minimum_move_interval",entrantDetourMinMove==Long.MAX_VALUE?0:entrantDetourMinMove);
                facts.put("fall_searches",entrantDetourFallSearches);facts.put("fall_support_windows",entrantDetourFallWindows);facts.put("maximum_fall_windows",entrantDetourFallMaxWindows);
                facts.put("falls_started",entrantDetourFalls);facts.put("falls_completed",entrantDetourFallsCompleted);facts.put("falls_invalidated",entrantDetourFallsInvalidated);
                facts.put("pending_fall",entrantDetourFall!=null);facts.put("maximum_fall_descent",entrantDetourMaxFall);
                facts.put("minimum_fall_search_interval",entrantDetourMinFallSearch==Long.MAX_VALUE?0:entrantDetourMinFallSearch);
                facts.put("first_plan",firstEntrantDetourPlan);facts.put("last_plan",lastEntrantDetourPlanFacts);
                facts.put("first_move",firstEntrantDetourMove);facts.put("last_move",lastEntrantDetourMoveFacts);
                facts.put("first_fall_search",firstEntrantDetourFallSearch);facts.put("last_fall_search",lastEntrantDetourFallSearchFacts);facts.put("last_wait",lastEntrantDetourWait);
                String text=new GsonBuilder().create().toJson(facts)+"\n";
                if(text.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>16384)throw new IllegalStateException("entrant detour observation exceeds16384 bytes");
                Files.writeString(Path.of("npc-entrant-detour-observation.json"),text,java.nio.charset.StandardCharsets.UTF_8);
                LogUtils.getLogger().info("HG_NPC_ENTRANT_DETOUR_OBSERVATION {}",new GsonBuilder().setPrettyPrinting().create().toJson(facts));
            }catch(Exception failure){LogUtils.getLogger().warn("HG_NPC_ENTRANT_DETOUR_UNAVAILABLE {}",failure.toString());}
        }
        void assistOriginalNonbossCombat(LivingEntity target,ItemEntity drop,long now)throws Exception{
            // This is the already-qualified entrant's ordinary public-party role after
            // the sole NPC boss kill. It is not evidence of a player-free autonomous raid.
            var guard=entrantTarget(target);
            if(!guard.eligible()){entrantCombatObservation.ineligible(guard.facts());return;}
            if(drop.isRemoved()||!drop.isAlive()){
                entrantCombatObservation.waiting("no_eligible_original_finder_target");return;
            }
            if(!hunter.player.canInteractWithEntity(target,0)||!hunter.player.hasLineOfSight(target)
                    ||!clearEntrantVolume(hunter.player.getBoundingBox(),drop)){
                var candidate=entrantApproach(target,drop,now);
                if(candidate==null){ordinaryEntrantDetour(target,drop,now);entrantCombatObservation.waiting("no_safe_player_approach");return;}
                entrantDetourPath.clear();
                if(lastNavigationTick==now){entrantCombatObservation.waiting("original_one_step_per_tick");return;}
                var before=hunter.player.position();var delta=candidate.subtract(before);double distance=delta.length();
                if(distance<.001){entrantCombatObservation.waiting("native_reach_or_sight_unavailable");return;}
                var step=delta.scale(Math.min(4,distance)/distance);var next=before.add(step);
                // Check the actual bounded next step and its entire swept pickup/collision
                // volume as well as the destination; an admissible endpoint is not enough.
                helper.assertTrue(clearEntrantVolume(hunter.player.getBoundingBox().move(step),drop)
                        &&clearEntrantVolume(hunter.player.getBoundingBox().expandTowards(step),drop)
                        &&clearEntrantVolume(hunter.player.getBoundingBox().move(delta),drop),
                    "Ordinary entrant assistance advances only through ready collision-free lair space horizontally clear of the original core");
                var bodyPosition=raidBody.position();var bodyMotion=raidBody.getDeltaMovement();var bodyTarget=raidBody.getTarget();
                boolean bodyNoAi=raidBody.isNoAi();moveWithinOriginalParty(candidate,false);
                if(hunter.player.position().equals(before)){entrantCombatObservation.waiting("original_navigation_wait");return;}
                helper.assertTrue(hunter.player.position().distanceToSqr(next)<1.0E-10
                        &&hunter.player.position().distanceToSqr(before)<=16.000001
                        &&clearEntrantVolume(hunter.player.getBoundingBox(),drop)
                        &&raidBody.position().equals(bodyPosition)&&raidBody.getDeltaMovement().equals(bodyMotion)
                        &&raidBody.getTarget()==bodyTarget&&raidBody.isNoAi()==bodyNoAi,
                    "The actual at-most-four-metre player-only step preserves original NPC movement, target, AI and core clearance");
                entrantCombatObservation.moved(hunter.player.position().distanceTo(before));
            }
            guard=entrantTarget(target);
            if(!guard.eligible()){entrantCombatObservation.ineligible(guard.facts());return;}
            if(!hunter.player.canInteractWithEntity(target,0)||!hunter.player.hasLineOfSight(target)
                    ||!clearEntrantVolume(hunter.player.getBoundingBox(),drop)){
                entrantCombatObservation.waiting("native_attack_geometry_not_ready");return;
            }
            // The native charge remains authoritative; the former extra 20-tick
            // fixture throttle was not a donor combat admission requirement.
            float nativeCharge=hunter.player.getAttackStrengthScale(.5F);
            long nativeAttackTick=hunter.player.level().getGameTime();
            if(!Float.isFinite(nativeCharge)||nativeCharge<1){
                entrantCombatObservation.waiting("native_attack_not_fully_charged");return;
            }
            if(lastEntrantAttack>=0&&nativeAttackTick<=lastEntrantAttack){
                entrantCombatObservation.waiting("original_server_tick_not_advanced");return;
            }
            helper.assertTrue(hunter.player.getInventory().countItem(ArtifactContent.AEGIS_CORE.get())==0
                    &&hunter.player.getMainHandItem().is(ArtifactContent.GUARDIAN_PENDANT.get())
                    &&ItemStack.matches(prerequisiteFrame,hunter.player.getOffhandItem()),
                "Post-boss assistance uses only the entrant's existing pendant and prerequisite frame without taking the original core");
            entrantCombatObservation.begin(target,now-stageTick,lastEntrantAttack<0?-1:nativeAttackTick-lastEntrantAttack,
                nativeCharge,nativeAttackTick,guard.facts(),
                horizontallyClearOfOriginalCore(hunter.player.getBoundingBox(),drop.getBoundingBox()));
            lastEntrantAttack=nativeAttackTick;
            try{hunter.player.attack(target);}finally{entrantCombatObservation.end();}
        }
        boolean originalPublicPartyPresent(HunterEntity body,OriginalHelper original){
            var expected=original.party();var active=hunter.player.getPersistentData();var tags=body.getPersistentData();
            var helpers=active.getList("hs_active_gate_helpers",Tag.TAG_COMPOUND);
            var bodies=active.getList("hs_active_gate_npcs",Tag.TAG_COMPOUND);
            int helperRows=0,bodyRows=0,profileRows=0,exactRows=0;
            for(int i=0;i<helpers.size();i++){
                var row=helpers.getCompound(i);
                if(row.hasUUID("id")&&expected.finder().equals(row.getUUID("id")))helperRows++;
            }
            for(int i=0;i<bodies.size();i++){
                var row=bodies.getCompound(i);boolean sameBody=row.hasUUID("id")&&expected.body().equals(row.getUUID("id"));
                boolean sameProfile=row.hasUUID("profile")&&expected.finder().equals(row.getUUID("profile"));
                if(sameBody)bodyRows++;if(sameProfile)profileRows++;if(sameBody&&sameProfile&&!row.getBoolean("dead"))exactRows++;
            }
            return helperRows==1&&bodyRows==1&&profileRows==1&&exactRows==1
                &&expected.player().equals(hunter.player.getUUID())&&server.getPlayerList().getPlayer(expected.player())==hunter.player
                &&hunter.player.level()==dungeon&&body.level()==dungeon&&expected.gate().equals(gate.getUUID())
                &&expected.party().equals(admittedParty.party())&&expected.instance().equals(instance.id())
                &&active.getBoolean("hs_active_gate_entered")&&active.getString("hs_active_gate_party_type").equals("PUBLIC_PARTY")
                &&active.hasUUID("hs_active_gate")&&expected.gate().equals(active.getUUID("hs_active_gate"))
                &&active.hasUUID("hs_active_gate_party_id")&&expected.party().equals(active.getUUID("hs_active_gate_party_id"))
                &&expected.instance().toString().equals(active.getString("slr_dungeon_instance"))
                &&tags.getBoolean("hs_raid_helper")&&tags.hasUUID("hs_party_owner")&&expected.player().equals(tags.getUUID("hs_party_owner"))
                &&HunterPresenceManager.profileFor(civic.data,body)==original.profile()
                &&original.profile().status==HunterLifeStatus.ACTIVE&&!original.profile().retirementRequested
                &&original.profile().operationalState==HunterOperationalState.RAIDING
                &&instance.participants().contains(expected.player())
                &&instance.rooms().stream().anyMatch(room->room.bounds().contains(body.blockPosition()))
                &&instance.rooms().stream().anyMatch(room->room.bounds().contains(hunter.player.blockPosition()));
        }
        void resumeOriginalCompanions(ItemEntity drop)throws Exception{
            var discovery=UniqueAegisLedger.get(server).discovery().orElseThrow();
            var originalOwner=NativeAegisDiscovery.npcCoreOwner(raidBody,drop);
            helper.assertTrue(!companionsResumed&&companionsPausedForBoss&&stage==5&&afterPhase==0
                    &&boss.isDeadOrDying()&&realDeaths==1&&realDrops==1&&nativeDropJoined
                    &&drop.getUUID().equals(originalDrop)&&discovery.finder().equals(finder())
                    &&discovery.instance().equals(instance.id())&&finder().equals(originalOwner),
                "Companions resume only after the original witnessed boss death fixes the sole physical core to its original finder");
            var companions=originalHelpers.keySet().stream().filter(body->body!=raidBody&&body!=discardedControlHelper)
                .sorted(java.util.Comparator.comparing(Entity::getStringUUID)).toList();
            helper.assertTrue(originalHelpers.size()==8&&companions.size()==6&&authorityControlHelpers.size()==4&&authorityControlHelpers.contains(discardedControlHelper)
                    &&discardedControlHelper.isRemoved()&&discardedControlHelper.getRemovalReason()==Entity.RemovalReason.DISCARDED
                    &&dungeon.getEntity(discardedControlHelper.getUUID())==null
                    &&companions.stream().filter(authorityControlHelpers::contains).count()==3
                    &&authorityControlHelpers.stream().allMatch(body->body.isRemoved()||body.isNoAi()),
                "All six surviving native companions may resume ordinary combat; the discarded lifetime-control original stays absent");
            for(var body:companions)helper.assertTrue(nativeHelpers.contains(body)&&body.level()==dungeon
                    &&body.isAlive()&&!body.isRemoved()&&body.isNoAi()&&dungeon.getEntity(body.getUUID())==body
                    &&body.getOwner()==hunter.player&&originalHelpers.get(body).party().body().equals(body.getUUID())
                    &&civic.data.getHunterProfile(originalHelpers.get(body).profile().hunterId)==originalHelpers.get(body).profile(),
                "Resumption requires the same loaded original body, owner, profile object and pre-pause identity");
            var resumed=new ArrayList<java.util.Map<String,Object>>();
            try{
                for(var body:companions){
                    body.setNoAi(false); // End only the fixture's boss-attribution pause; native follow/combat owns all movement and damage.
                    var original=originalHelpers.get(body);boolean revoked=authorityControlHelpers.contains(body);
                    helper.assertTrue(originalPublicPartyPresent(body,original),
                        "Every resumed original retains its actual public-party roster, owner, profile and instance independently of private Aegis authority");
                    var live=NativeAegisDiscovery.npcParty(body,instance.id());
                    var coreOwner=NativeAegisDiscovery.npcCoreOwner(body,drop);
                    helper.assertTrue((revoked?live==null:original.party().equals(live))&&coreOwner==null
                            &&!original.party().finder().equals(finder()),
                        "After ordinary AI resumes, revoked private admissions remain absent and every other companion still refuses the finder's original core");
                    var observed=new LinkedHashMap<String,Object>();var party=original.party();
                    observed.put("body",body.getStringUUID());observed.put("profile",party.finder().toString());
                    observed.put("player",party.player().toString());observed.put("gate",party.gate().toString());
                    observed.put("party",party.party().toString());observed.put("instance",party.instance().toString());
                    observed.put("position",coordinates(body.position()));observed.put("no_ai",body.isNoAi());
                    observed.put("public_party_verified",true);observed.put("private_aegis_admission",revoked?"revoked":"original");
                    observed.put("original_core_denied",true);resumed.add(observed);
                }
                var finderOwnerAfter=NativeAegisDiscovery.npcCoreOwner(raidBody,drop);
                helper.assertTrue(finder().equals(finderOwnerAfter)&&admittedParty.equals(NativeAegisDiscovery.npcParty(raidBody,instance.id())),
                    "Ordinary party combat restoration preserves the original finder's exact private admission and sole core ownership");
                var row=new LinkedHashMap<String,Object>();row.put("schema",1);row.put("scope","original_native_companions_after_discovery");
                row.put("source_commit",System.getenv().getOrDefault("EXACT_SOURCE",System.getenv().getOrDefault("GITHUB_SHA","local")));
                row.put("fresh_world_run",runId.toString());row.put("instance",instance.id().toString());
                row.put("status","restoration_guards_passed");row.put("full_acceptance",false);row.put("native_tick",home.getGameTime());
                row.put("stage",stage);row.put("boss_dead",boss.isDeadOrDying());row.put("original_deaths",realDeaths);row.put("original_drops",realDrops);
                row.put("finder",finder().toString());row.put("finder_body",raidBody.getStringUUID());row.put("original_drop",originalDrop.toString());
                row.put("original_core_owner",originalOwner.toString());row.put("finder_core_owner_after",finderOwnerAfter.toString());row.put("resumed",resumed);
                row.put("excluded",List.of(java.util.Map.of("body",discardedControlHelper.getStringUUID(),
                    "profile",originalHelpers.get(discardedControlHelper).profile().hunterId.toString(),"removed",true,"reason","DISCARDED")));
                var json=new GsonBuilder().setPrettyPrinting().create().toJson(row)+"\n";
                var bytes=json.getBytes(java.nio.charset.StandardCharsets.UTF_8);
                helper.assertTrue(bytes.length<=8192,"The one original companion restoration observation stays within eight KiB");
                Files.write(Path.of("npc-companion-restoration.json"),bytes);
                LogUtils.getLogger().info("HG_NPC_ORIGINAL_COMPANIONS_RESUMED {}",json);
                companionsResumed=true;
            }finally{if(!companionsResumed)for(var body:companions)body.setNoAi(true);}
        }
        @Override boolean afterDrops(long now)throws Exception{
            helper.assertTrue(altarGroundTransition==null&&altarFallRecovery==null&&!groundRecoveryRequired,
                "The original boss custody starts without an unfinished ground navigation transition");
            if(custodyDiagnosticStarted<0)custodyDiagnosticStarted=System.nanoTime();
            if(now-stageTick>=4000)custodySnapshot(now,true);
            helper.assertTrue(now-stageTick<4000,"Native post-discovery custody completes within its bounded journey: "+status());
            if(afterPhase==0){
                prepareOriginalPostCombatTickets();
                helper.assertTrue(originalGateUnloaded&&gateAbsent(),"Both original boss death and delayed core pickup occur with the real source gate chunk still unloaded");
                var drop=originalDrops.stream().filter(value->value.getUUID().equals(originalDrop)
                    ||value.getItem().is(ArtifactContent.AEGIS_CORE.get())).findFirst().orElseThrow();
                custodyObservedDrop=drop;
                if(originalDrop==null){
                    originalDrop=drop.getUUID();
                    helper.assertTrue(dungeon.getEntity(originalDrop)==drop,"The witnessed original core joined the native level");
                    nativeDropJoined=true;
                    var copied=new ItemEntity(dungeon,drop.getX(),drop.getY(),drop.getZ(),drop.getItem().copy());
                    copied.getPersistentData().merge(drop.getPersistentData().copy());copied.setNoPickUpDelay();
                    helper.assertTrue(dungeon.addFreshEntity(copied),"Negative duplicate has its own physical entity identity");
                    copiedDropDenied=NativeAegisDiscovery.npcCoreOwner(raidBody,copied)==null&&!NpcAegisEscrow.collectCore(raidBody,copied);
                    copied.discard();
                    var active=hunter.player.getPersistentData();var exact=active.getList("hs_active_gate_npcs",Tag.TAG_COMPOUND).copy();
                    active.remove("hs_active_gate_npcs");
                    missingRosterDenied=NativeAegisDiscovery.npcParty(raidBody,instance.id())==null
                        &&!NpcAegisEscrow.collectCore(raidBody,drop);
                    active.put("hs_active_gate_npcs",exact);
                    helper.assertTrue(copiedDropDenied&&missingRosterDenied&&NativeAegisDiscovery.npcParty(raidBody,instance.id())!=null,
                        "Copied drop identity and absent original body membership fail closed; restoring the exact native record restores only existing authority");
                    resumeOriginalCompanions(drop);
                    coreCollectionObservation=NpcCoreCollectionObservation.watch(raidBody,drop,finder());
                    var observation=new LinkedHashMap<String,Object>();observation.put("fresh_world_run",runId.toString());
                    observation.put("player",hunter.player.getStringUUID());observation.put("finder",finder().toString());
                    observation.put("finder_body",raidBody.getStringUUID());observation.put("original_boss",boss.getStringUUID());
                    observation.put("original_drop",originalDrop.toString());observation.put("instance",instance.id().toString());
                    observation.put("stage",stage);observation.put("original_deaths",realDeaths);observation.put("original_drops",realDrops);
                    observation.put("custody_tick_bound",4000);entrantCombatObservation=NpcEntrantCombatObservation.watch(hunter.player,observation);
                }
                core=commerce.lot(originalDrop);
                if(entrantDetourFall!=null){
                    if(core==null)keepPlayerClearOfOriginalCore(drop);
                    advanceEntrantDetourFall(drop,now);observeCustodyWait("original_supported_player_descent",now);return false;
                }
                if(core==null){
                    keepPlayerClearOfOriginalCore(drop);
                    var nativeTarget=raidBody.getTarget();
                    boolean nativeCombatActive=nativeTarget!=null&&nativeTarget.isAlive();
                    if(nativeCombatActive)assistOriginalNonbossCombat(nativeTarget,drop,now);
                    // Nearby pickup may occur during combat; preserve the native target and chase.
                    // Only an idle body can be positioned at the original drop by this fixture.
                    if(!nativeCombatActive&&!drop.isRemoved()&&drop.isAlive()){
                        raidBody.setTarget(null);raidBody.teleportTo(drop.getX(),drop.getY(),drop.getZ());
                    }
                    observeCustodyWait(nativeCombatActive?"original_native_combat":"original_core_escrow",now);
                    return false; // The production native entity tick performs collection.
                }
                helper.assertTrue(drop.isRemoved()&&drop.getItem().isEmpty()&&core.owner.equals(Owner.hunter(finder()))
                    &&ItemStack.matches(originalCore,read(core))&&hunter.player.getInventory().countItem(ArtifactContent.AEGIS_CORE.get())==0
                    &&!UniqueAegisLedger.get(server).issued(),
                    "The NPC physically collects the sole original before the player; the raid body cannot restore it from a nonexistent home lease");
                entrantDetourPath.clear();entrantCombatObservation.close();
                if(corePickupTick==0)corePickupTick=home.getGameTime();
                custodyPortalQueryBounds=hunter.player.getBoundingBox().inflate(192);
                var portals=dungeon.getEntitiesOfClass(Portal12Entity.class,custodyPortalQueryBounds,
                    value->value.getPersistentData().getString("slr_dungeon_instance").equals(instance.id().toString()));
                custodyPortalQueryTick=now;custodyScopedPortalCount=portals.size();
                custodyPortalSample=portals.stream().limit(2).toList();
                if(portals.isEmpty()){
                    var recordedExit=instance.exit().orElse(null);
                    if(recordedExit!=null&&!custodyPortalQueryBounds.contains(Vec3.atCenterOf(recordedExit))){
                        // Approach only the original native exit in existing bounded party steps;
                        // retain the same local portal query, real interaction and custody deadline.
                        moveWithinOriginalParty(Vec3.atBottomCenterOf(recordedExit));
                        observeCustodyWait("original_recorded_exit_approach",now);return false;
                    }
                    observeCustodyWait("original_scoped_return_portal",now);return false;
                }
                helper.assertTrue(portals.size()==1,"Native boss completion creates one original scoped return portal");
                if(!moveWithinOriginalParty(portals.getFirst().position())){observeCustodyWait("original_party_navigation",now);return false;}
                portals.getFirst().mobInteract(hunter.player,InteractionHand.MAIN_HAND);
                afterPhase=1;return false;
            }
            if(afterPhase==1){
                if(hunter.player.serverLevel()!=home||hunter.player.getPersistentData().hasUUID("hs_active_gate"))return false;
                if(hunter.player.isChangingDimension())SanctuaryRecoveryControls.acknowledgeTravel(helper,hunter.player);
                nativeReturn=true;
                recoverNativeReturn();
                if(homeBody==null){
                    HunterPresenceManager.materializeNearPlayer(hunter.player,finderProfile);
                    if(finderProfile.presenceEntityId!=null&&home.getEntity(finderProfile.presenceEntityId) instanceof HunterEntity body)homeBody=body;
                    if(homeBody==null)return false;
                    helper.assertTrue(homeBody!=raidBody&&raidBody.isRemoved()&&HunterPresenceManager.profileFor(civic.data,homeBody)==finderProfile,
                        "The native return retires the raid body and the donor materializes the same profile's canonical presence");
                    retiredOriginalDenied=NativeAegisDiscovery.npcParty(raidBody,instance.id())==null;
                    helper.assertTrue(retiredOriginalDenied,"The exact retired raid body loses admission rather than lending it to the returning presence");
                    homeBody.setInvulnerable(true);
                    originalFrameHeldUntilRecovery=hunter.player.getOffhandItem()==prerequisiteFrame
                        &&prerequisiteFrame.is(ArtifactContent.AEGIS_FRAME.get())&&prerequisiteFrame.getCount()==1;
                    var originalNecklace=hunter.player.getMainHandItem();
                    helper.assertTrue(originalFrameHeldUntilRecovery&&originalNecklace.is(ArtifactContent.GUARDIAN_PENDANT.get()),
                        "The same pre-encounter frame and alternative remain in actual player custody through native return and any recovery");
                    var expectedFrame=prerequisiteFrame.copy();
                    hunter.player.setItemInHand(InteractionHand.MAIN_HAND,prerequisiteFrame);
                    hunter.player.setItemInHand(InteractionHand.OFF_HAND,originalNecklace);
                    frameListedCycle=civic.data.getSimulationCycle();
                    var listed=CommerceService.openAuction(hunter.player,civic.data,commerce,20,7);
                    helper.assertTrue(listed.ok()&&hunter.player.getMainHandItem().isEmpty(),
                        "The held original frame enters the real auction only after native recovery, preserving the normal seven-cycle offer");
                    frame=commerce.lot(listed.id());
                    helper.assertTrue(frame!=null&&ItemStack.matches(expectedFrame,read(frame)),"Native escrow holds the same original frame stack");
                    hunter.player.setItemInHand(InteractionHand.MAIN_HAND,originalNecklace);
                    hunter.player.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
                    npcGoldBeforeBid=finderProfile.marketGold;
                    civic.data.nextSimulationCycle();
                }
                if(!Owner.hunter(finder()).equals(frame.bidder))return false;
                framePaid=frame.bid;
                helper.assertTrue(framePaid>=20&&finderProfile.marketGold==npcGoldBeforeBid-framePaid
                    &&frame.owner.equals(Owner.player(hunter.player.getUUID()))&&!UniqueAegisLedger.get(server).issued(),
                    "The production NPC decision debits its native funds for the original frame, without granting an unpaid item");
                var fundedCore=read(core).copy();
                var purchase=fundedCore.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag()
                    .getCompound("huntersgates:aegis_frame_purchase");
                helper.assertTrue(purchase.hasUUID("lot")&&purchase.getUUID("lot").equals(frame.id)
                        &&purchase.getLong("funded")==framePaid&&purchase.getLong("cycle")<=civic.data.getSimulationCycle(),
                    "The original NPC core records its exact funded frame lot and actual native wallet debit before save");
                restoreNativeServices(Path.of("npc-aegis-funded-escrow.nbt"));
                long fundedWallet=finderProfile.marketGold;NpcAegisEscrow.tick(homeBody);
                fundedEscrowReloaded=ItemStack.matches(fundedCore,read(core))
                    &&NativeAegisDiscovery.authentic(UniqueAegisLedger.get(server).discovery().orElseThrow(),finder(),read(core))
                    &&frame.status==LotStatus.AUCTION&&frame.bid==framePaid&&frame.bidder.equals(Owner.hunter(finder()))
                    &&finderProfile.marketGold==fundedWallet&&!UniqueAegisLedger.get(server).issued()
                    &&commerce.lots().stream().filter(l->NativeAegisDiscovery.authentic(
                        UniqueAegisLedger.get(server).discovery().orElseThrow(),finder(),read(l))).count()==1;
                helper.assertTrue(fundedEscrowReloaded,"Ordinary native services reload keeps the sole NPC core and paid-frame provenance without a duplicate bid or debit");
                // Also acquire an actual replacement reserve for the later
                // existing seven-day resale preference; no replacement is minted.
                helper.assertTrue(hunter.player.getMainHandItem().is(ArtifactContent.GUARDIAN_PENDANT.get()),
                    "The original pre-encounter replacement prerequisite is still held by its real seller");
                var necklace=CommerceService.openAuction(hunter.player,civic.data,commerce,10,1);
                helper.assertTrue(necklace.ok()&&hunter.player.getMainHandItem().isEmpty(),"The replacement original enters native escrow once");
                alternative=commerce.lot(necklace.id());
                helper.assertTrue(CommerceService.bidHunter(server,civic.data,commerce,finder(),alternative.id,10).ok(),
                    "The same native wallet funds the existing original alternative necklace");
                while(civic.data.getSimulationCycle()<frame.endsCycle)civic.data.nextSimulationCycle();
                drain();afterPhase=2;return false;
            }
            if(afterPhase==2){
                if(!UniqueAegisLedger.get(server).issued())return false;
                var claim=UniqueAegisLedger.get(server).current().orElseThrow();
                helper.assertTrue(claim.owner().equals(finder())&&claim.revision()==0&&claim.identity().equals(UniqueAegisLedger.get(server).discovery().orElseThrow().identity())
                    &&frame.uniqueAegis&&frame.owner.equals(Owner.hunter(finder()))&&frame.reserve==framePaid
                    &&core.status==LotStatus.CLAIMED&&core.stack.isEmpty()&&alternative.owner.equals(Owner.hunter(finder()))
                    &&UniqueAegisService.authorized(claim,finder(),read(frame))&&soleUnique()==1,
                    "One original core plus the funded original frame becomes the same globally unique NPC-owned relic; the actual input cost is retained");
                restoreNativeServices(Path.of("npc-aegis-restored-escrow.nbt"));
                var storage=home.getDataStorage();storage.save();IOUtilities.waitUntilIOWorkerComplete();
                Path ledgerFile=server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT)
                    .resolve("data").resolve(UniqueAegisLedger.NAME+".dat");
                Files.copy(ledgerFile,Path.of("npc-aegis-restored-ledger.dat"));
                int version=SharedConstants.getCurrentVersion().getDataVersion().getVersion();
                var ledger=UniqueAegisLedger.load(storage.readTagFromDisk(UniqueAegisLedger.NAME,null,version).getCompound("data"),server.registryAccess());
                npcLedgerReloaded=ledger.healthy()&&ledger.current().filter(claim::equals).isPresent()
                    &&ledger.discovery().filter(UniqueAegisLedger.get(server).discovery().orElseThrow()::equals).isPresent();
                helper.assertTrue(npcLedgerReloaded,"The production unique ledger disk load still records this original NPC as first owner before any use or player handoff");
                storage.set(UniqueAegisLedger.NAME,ledger);NpcAegisEscrow.tick(homeBody);
                restoredEscrowReloaded=ledger.current().filter(claim::equals).isPresent()
                    &&frame.uniqueAegis&&frame.owner.equals(Owner.hunter(finder()))&&frame.reserve==framePaid
                    &&core.status==LotStatus.CLAIMED&&core.stack.isEmpty()&&soleUnique()==1
                    &&UniqueAegisService.authorized(claim,finder(),read(frame));
                helper.assertTrue(restoredEscrowReloaded,"Native commerce and unique ledger reload preserve the consumed core tombstone, funded input price and sole NPC bearer without minting again");
                threat=EntityType.ZOMBIE.create(home);helper.assertTrue(threat!=null,"Native hostile fixture exists");
                threat.setPos(homeBody.getX()+2,homeBody.getY(),homeBody.getZ());threat.setNoAi(true);
                helper.assertTrue(home.addFreshEntity(threat),"Real hostile body joins the same level");
                homeBody.setHealth(homeBody.getMaxHealth()*.4F);homeBody.setTarget(threat);
                helper.assertTrue(NpcArtifactUse.tick(homeBody),"The real NPC decision uses its own original first-discovered relic");
                var used=UniqueAegisLedger.get(server).current().orElseThrow();usedBearer=read(frame).copy();
                usedAt=home.getGameTime();readyAt=used.readyAt();uniqueRevision=used.revision();
                wardObserved=homeBody.hasEffect(MobEffects.ABSORPTION)&&homeBody.getAbsorptionAmount()>0;
                helper.assertTrue(wardObserved&&used.revision()==1&&readyAt==usedAt+UniqueAegisService.COOLDOWN
                    &&frame.accessorySlot.equals("necklace")&&UniqueAegisService.authorized(used,finder(),usedBearer),
                    "Actual NPC ward application rotates the sole bearer token and establishes the full world cooldown");
                threat.discard();homeBody.setTarget(null);homeBody.setHealth(homeBody.getMaxHealth());
                afterPhase=3;return false;
            }
            if(afterPhase==3){
                if(home.getGameTime()-usedAt<=220||homeBody.hasEffect(MobEffects.ABSORPTION))return false;
                helper.assertTrue(homeBody.getAbsorptionAmount()==0&&homeBody.getTarget()==null,"The original finite ward expires normally before idle resale");
                while(civic.data.getSimulationCycle()<Math.max(frame.ownedSinceCycle,frame.endsCycle)+7)civic.data.nextSimulationCycle();
                drain();
                if(frame.status!=LotStatus.AUCTION)return false;
                var listed=UniqueAegisLedger.get(server).current().orElseThrow();
                helper.assertTrue(frame.accessorySlot.isEmpty()&&alternative.status==LotStatus.STORED
                    &&frame.reserve==framePaid&&listed.readyAt()==readyAt&&listed.revision()==uniqueRevision+1,
                    "The existing seven-day native decision lists the exact used relic only with an actual replacement and preserves cooldown/input price floor");
                staleBearerDenied=!UniqueAegisService.authorized(listed,finder(),usedBearer);
                helper.assertTrue(staleBearerDenied&&CommerceService.bid(hunter.player,civic.data,commerce,frame.id,frame.reserve).ok(),
                    "An actual funded buyer can bid on the NPC's first-discovered original while the stale held token is rejected");
                while(civic.data.getSimulationCycle()<frame.endsCycle)civic.data.nextSimulationCycle();
                drain();
                helper.assertTrue(frame.owner.equals(Owner.player(hunter.player.getUUID()))
                    &&CommerceService.claimLot(hunter.player,civic.data,commerce,frame.id).ok(),
                    "Normal native settlement and inventory claim transfers the same original to the player after NPC discovery, use and sale");
                tradeObserved=true;reloadAndVerify();writeNpcEvidence();return true;
            }
            throw new IllegalStateException("Unexpected NPC custody phase "+afterPhase);
        }
        void recoverNativeReturn(){
            if(returnRecoveryChecked)return;
            helper.assertTrue(finderProfile.wins==1&&finderProfile.losses==0,
                "The actual native return records this helper's one successful raid before any controlled recovery");
            returnInjuryDays=finderProfile.injuryDaysRemaining;
            returnInjured=finderProfile.status==HunterLifeStatus.INJURED;
            helper.assertTrue(returnInjuryDays>=0&&returnInjuryDays<=MAX_NATIVE_RETURN_RECOVERY_DAYS
                    &&(returnInjuryDays==0||returnInjured),
                "The actual successful native raid injury stays within the pinned maximum seven-day severe injury");
            recoveryCycleBefore=civic.data.getSimulationCycle();
            while(finderProfile.status==HunterLifeStatus.INJURED||finderProfile.injuryDaysRemaining>0){
                helper.assertTrue(returnInjured&&recoveryCycles<MAX_NATIVE_RETURN_RECOVERY_DAYS,
                    "Only an actually injured native return receives finitely bounded independent recovery cycles");
                int previousDays=finderProfile.injuryDaysRemaining;
                civic.data.nextSimulationCycle();
                IndependentHunterPopulation.advanceDay(civic.data,home.getSeed(),civic.data.getSimulationCycle(),home.getGameTime());
                recoveryCycles++;
                helper.assertTrue(finderProfile.injuryDaysRemaining==Math.max(0,previousDays-1),
                    "Only the pinned native independent recovery owner decrements the original injury clock");
            }
            recoveryCycleAfter=civic.data.getSimulationCycle();
            helper.assertTrue(finderProfile.status==HunterLifeStatus.ACTIVE&&finderProfile.injuryDaysRemaining==0
                    &&recoveryCycleAfter-recoveryCycleBefore==recoveryCycles
                    &&recoveryCycles==(returnInjured?Math.max(1,returnInjuryDays):0),
                "The same native profile completes only its actual conditional injury recovery without resetting injury fields");
            returnRecoveryChecked=true;
        }
        void drain(){for(int i=0;i<64;i++)CommerceService.advance(server,civic.data,commerce,civic.data.getSimulationCycle(),32);}
        ItemStack read(Lot lot){return ItemStack.parseOptional(server.registryAccess(),lot.stack);}
        long soleUnique(){return commerce.lots().stream().filter(l->l.uniqueAegis&&l.status!=LotStatus.CLAIMED).count();}
        void restoreNativeServices(Path file)throws Exception{
            UUID frameId=frame.id,coreId=core.id,alternativeId=alternative==null?null:alternative.id;
            var original=commerce.toTag();
            var nativeRoot=civic.data.save(new CompoundTag(),server.registryAccess());
            helper.assertTrue(nativeRoot.contains(SocietyServicesStorage.TAG_KEY,Tag.TAG_COMPOUND),
                "The donor's real save callback writes the complete services envelope");
            var originalProfiles=civic.data.allHunterProfiles().stream().map(profile->profile.hunterId)
                .collect(java.util.stream.Collectors.toSet());
            NbtIo.writeCompressed(nativeRoot,file);
            long inputBytes=Files.size(file);
            helper.assertTrue(inputBytes>0&&inputBytes<=CHECKPOINT_FILE_LIMIT,
                "The complete compressed native checkpoint stays within the unchanged eight-MiB receipt limit");
            var accounter=NbtAccounter.create(CHECKPOINT_NBT_BUDGET);
            var fromDisk=NbtIo.readCompressed(file,accounter);
            helper.assertTrue(nativeRoot.equals(fromDisk),"Every original native tag round-trips from the bounded compressed checkpoint");
            var method=HunterSocietySavedData.class.getDeclaredMethod("load",CompoundTag.class,HolderLookup.Provider.class);
            method.setAccessible(true);
            var loaded=(HunterSocietySavedData)method.invoke(null,fromDisk,server.registryAccess());
            var loadedCarrier=(SocietyServicesCarrier)(Object)loaded;
            var restored=loadedCarrier.hg$getServices();
            helper.assertTrue(restored!=null&&loadedCarrier.hg$getQuarantinedServices()==null
                    &&original.equals(restored.commerce().toTag())
                    &&originalProfiles.equals(loaded.allHunterProfiles().stream().map(profile->profile.hunterId)
                        .collect(java.util.stream.Collectors.toSet()))
                    &&loaded.getHunterProfile(finder()).marketGold==finderProfile.marketGold,
                "The actual donor loader validates and decodes complete native commerce and its exact NPC wallet from original compressed bytes");
            var reencoded=new CompoundTag();SocietyServicesStorage.write(loadedCarrier,reencoded);
            helper.assertTrue(nativeRoot.getCompound(SocietyServicesStorage.TAG_KEY).equals(reencoded.getCompound(SocietyServicesStorage.TAG_KEY)),
                "Every services domain round-trips with the NPC escrow, preserving the full original envelope");
            checkpointReads.put(file.getFileName().toString(),java.util.Map.of("compressed_bytes",inputBytes,
                "nbt_accounted_bytes",accounter.getUsage(),"native_hunter_profiles",(long)originalProfiles.size()));
            LogUtils.getLogger().info("HG_NPC_NATIVE_CHECKPOINT file={} bytes={} accounted={} budget={} native_profiles={}",
                file,inputBytes,accounter.getUsage(),CHECKPOINT_NBT_BUDGET,originalProfiles.size());
            civic.carrier.hg$setServices(restored);civic.data.setDirty();
            commerce=SocietyServices.state(server).commerce();
            frame=commerce.lot(frameId);core=commerce.lot(coreId);alternative=alternativeId==null?null:commerce.lot(alternativeId);
            helper.assertTrue(frame!=null&&core!=null&&(alternativeId==null||alternative!=null)
                    &&commerce==restored.commerce()&&HunterPresenceManager.profileFor(civic.data,homeBody)==finderProfile,
                "Production work resumes with the decoded lot objects while retaining the actual live native profile/body");
        }
        void reloadAndVerify()throws Exception{
            var before=UniqueAegisLedger.get(server);var claim=before.current().orElseThrow();var discovery=before.discovery().orElseThrow();
            var original=hunter.player.getInventory().items.stream().filter(s->s.is(ArtifactContent.ETERNAL_AEGIS.get())).findFirst().orElseThrow().copy();
            helper.assertTrue(claim.owner().equals(hunter.player.getUUID())&&claim.identity().equals(discovery.identity())
                &&claim.readyAt()==readyAt&&UniqueAegisService.authorized(claim,hunter.player.getUUID(),original)
                &&!UniqueAegisService.authorized(claim,finder(),usedBearer)&&soleUnique()==0,
                "Final owner has the only valid original; NPC-held and auction tokens are stale and the world cooldown never shortened");
            var inventory=new CompoundTag();inventory.put("inventory",hunter.player.getInventory().save(new net.minecraft.nbt.ListTag()));
            Path inventoryFile=Path.of("npc-aegis-acquired-inventory.nbt");NbtIo.writeCompressed(inventory,inventoryFile);
            hunter.player.getInventory().load(NbtIo.readCompressed(inventoryFile,NbtAccounter.create(1_048_576)).getList("inventory",Tag.TAG_COMPOUND));
            var storage=home.getDataStorage();storage.save();IOUtilities.waitUntilIOWorkerComplete();
            int version=SharedConstants.getCurrentVersion().getDataVersion().getVersion();
            var loaded=UniqueAegisLedger.load(storage.readTagFromDisk(UniqueAegisLedger.NAME,null,version).getCompound("data"),server.registryAccess());
            helper.assertTrue(loaded.healthy()&&loaded.current().filter(claim::equals).isPresent()
                &&loaded.discovery().filter(discovery::equals).isPresent(),"Production disk reload retains the exact NPC discovery and final bearer/cooldown");
            storage.set(UniqueAegisLedger.NAME,loaded);
            int count=observedDrops.getDrops().size();
            NativeAegisDiscovery.beforeDeath(observedDeath);NativeAegisDiscovery.drops(observedDrops);NativeAegisDiscovery.drops(observedDrops);
            NpcAegisEscrow.tick(homeBody);
            helper.assertTrue(realDeaths==1&&realDrops==1&&observedDrops.getDrops().size()==count
                &&loaded.current().filter(claim::equals).isPresent()&&loaded.discovery().filter(discovery::equals).isPresent()
                &&hunter.player.getInventory().countItem(ArtifactContent.ETERNAL_AEGIS.get())==1
                &&hunter.player.getInventory().countItem(ArtifactContent.AEGIS_CORE.get())==0&&core.stack.isEmpty()
                &&UniqueAegisService.authorized(claim,hunter.player.getUUID(),hunter.player.getInventory().items.stream()
                    .filter(s->s.is(ArtifactContent.ETERNAL_AEGIS.get())).findFirst().orElseThrow()),
                "Original-event redelivery after native disk reload cannot rediscover, restore, copy or reclaim the transferred lineage");
        }
        void writeNpcEvidence()throws Exception{
            helper.assertTrue(!discoveryEncounterControls.isEmpty(),
                "The original native boss and normal-wave discovery controls must both be observed before acceptance");
            var claim=UniqueAegisLedger.get(server).current().orElseThrow();var discovery=UniqueAegisLedger.get(server).discovery().orElseThrow();
            var row=new LinkedHashMap<String,Object>();
            row.put("schema",1);row.put("test",TEST);row.put("scope","native_npc_first_aegis_acquisition");row.put("status","pass");
            row.put("fresh_world_run",runId.toString());row.put("world_directory",runDirectory());
            row.put("native_public_party_admission",true);row.put("native_helper_spawn_observed",nativeHelpers.contains(raidBody));
            row.put("native_player_participant",hunter.player.getStringUUID());row.put("npc_profile",finder().toString());row.put("npc_raid_body",raidBody.getStringUUID());
            row.put("npc_rank",finderProfile.rank);row.put("npc_power",finderProfile.power);row.put("npc_system_or_god_access_granted",false);
            row.put("controlled_entrant_and_helpers",true);row.put("nonwinning_helpers_ai_paused",companionsPausedForBoss);
            row.put("nonwinning_helpers_ai_pause_scope","through_original_attributed_boss_death");
            row.put("original_public_companions_resumed",companionsResumed);row.put("resumed_original_companion_count",companionsResumed?6:0);
            row.put("revoked_private_companion_admissions_retained",companionsResumed?3:0);
            row.put("helper_survival_control","exact_native_body_incoming_damage_cancellation");
            row.put("helper_survival_interventions",protectedIncomingHits);row.put("helper_survival_damage_types",List.copyOf(protectedDamageTypes));
            row.put("fixture_loaded_chunks",tickets.size());
            row.put("peak_fixture_loaded_chunks",peakFixtureTickets);row.put("original_helper_entry_chunks",originalEntryChunks.size());
            row.put("navigation_tickets_released",navigationTicketsReleased);
            row.put("original_helper_preserved_during_navigation",admittedParty.body().equals(raidBody.getUUID()));
            row.put("controlled_navigation_steps",navigationSteps);row.put("maximum_player_navigation_step",largestNavigationStep);
            row.put("npc_melee_geometry_policy","recheck_native_geometry_within_original_combat_budget");
            row.put("npc_melee_geometry_unavailable_observations",unavailableMeleeObservations);row.put("npc_melee_geometry_recoveries",meleeGeometryRecoveries);
            row.put("first_unavailable_melee_geometry",firstUnavailableMeleeGeometry);row.put("first_melee_geometry_recovery_elapsed_ticks",firstMeleeGeometryRecovery);
            row.put("npc_altar_geometry_policy","original_native_body_pick_and_bounded_ordinary_navigation");
            row.put("npc_altar_stand_off_moves",altarStandOffMoves);row.put("maximum_altar_player_stand_off_step",largestAltarStandOffPlayerStep);
            row.put("maximum_altar_finder_stand_off_step",largestAltarStandOffFinderStep);
            row.put("first_altar_stand_off",firstAltarStandOff);row.put("last_altar_stand_off",lastAltarStandOff);
            row.put("npc_altar_geometry_unavailable_observations",unavailableAltarObservations);row.put("npc_altar_geometry_recoveries",altarGeometryRecoveries);
            row.put("first_unavailable_altar_geometry",firstUnavailableAltarGeometry);row.put("first_altar_geometry_recovery_elapsed_ticks",firstAltarGeometryRecovery);
            row.put("native_combat_tick_limit",10_000);row.put("native_npc_attack_limit",400);
            row.put("native_altar_defense",altarDefenseFacts());
            row.put("native_spawn_admission_witness",admittedParty!=null);row.put("original_source_gate",gate.getStringUUID());
            row.put("original_gate_chunk_unloaded",originalGateUnloaded);row.put("gate_unloaded_through_original_pickup",corePickupTick>gateUnloadTick);
            row.put("gate_unload_elapsed_ticks",gateUnloadTick-startedTick);row.put("core_pickup_elapsed_ticks",corePickupTick-startedTick);
            row.put("loaded_gate_contradiction_denied",loadedGateContradictionDenied);row.put("missing_private_body_witness_denied",missingWitnessDenied);
            row.put("copied_native_body_tags_denied",copiedBodyDenied);row.put("discarded_body_uuid_replacement_denied",discardedBodyWitnessDenied);
            row.put("dead_native_body_row_denied",deadRosterDenied);row.put("duplicate_native_body_row_denied",duplicateRosterDenied);
            row.put("missing_native_player_participant_denied",missingParticipantDenied);row.put("stale_native_session_witness_denied",staleSessionDenied);
            row.put("retired_original_body_denied",retiredOriginalDenied);
            row.put("boss_health_unmodified",true);row.put("boss_ai_unmodified",true);row.put("boss_initial_health",initialBossHealth);
            row.put("native_god_protection_unchanged",dungeon.getGameRules().getBoolean(SlrGameRules.GOD_INVINCIBLE));
            row.put("native_npc_refusals",npcRefusals);row.put("actual_player_altar_strikes",altarStrikes);row.put("native_npc_attacks",attacks);
            row.put("native_npc_damage_hits",nativeHits);row.put("native_npc_damage",damage);row.put("actual_death_events",realDeaths);row.put("actual_drop_events",realDrops);
            row.put("instance",instance.id().toString());row.put("boss",boss.getStringUUID());row.put("encounter",encounter.key());row.put("marker",marker.id());
            row.put("original_core_drop",originalDrop.toString());row.put("core_collected_before_player",true);row.put("copied_drop_denied",copiedDropDenied);
            row.put("missing_native_body_membership_denied",missingRosterDenied);row.put("native_return",nativeReturn);row.put("native_returning_presence",homeBody.getStringUUID());
            row.put("prerequisite_stock_preprovisioned",true);row.put("actual_funded_frame_price",framePaid);row.put("original_frame_lot",frame.id.toString());
            row.put("original_core_and_frame_consumed",true);row.put("npc_first_owner",true);row.put("actual_npc_ward",wardObserved);
            row.put("actual_replacement_original",alternative.id.toString());row.put("native_seven_day_resale",tradeObserved);
            row.put("controlled_native_simulation_cycles",true);row.put("seven_elapsed_gameplay_days",false);
            row.put("native_resale_cycle_threshold",7);row.put("native_cycle_before",openingCycle);
            row.put("native_cycle_after",civic.data.getSimulationCycle());
            row.put("cycle_control","HunterSocietySavedData.nextSimulationCycle + existing CommerceService.advance");
            row.put("conditional_native_return_recovery",returnRecoveryChecked);row.put("native_return_injured",returnInjured);
            row.put("native_return_injury_days",returnInjuryDays);row.put("native_return_recovery_cycles",recoveryCycles);
            row.put("native_recovery_cycle_before",recoveryCycleBefore);row.put("native_recovery_cycle_after",recoveryCycleAfter);
            row.put("native_return_recovery_owner","IndependentHunterPopulation.advanceDay");
            row.put("original_frame_held_until_recovery",originalFrameHeldUntilRecovery);row.put("native_frame_listing_cycle",frameListedCycle);
            row.put("stale_bearer_denied",staleBearerDenied);row.put("cooldown_preserved",claim.readyAt()==readyAt);row.put("final_owner",claim.owner().toString());
            row.put("unique_identity",claim.identity().toString());row.put("discovery_finder",discovery.finder().toString());row.put("final_revision",claim.revision());
            row.put("production_ledger_reloaded_from_disk",true);row.put("inventory_reloaded_from_disk",true);row.put("original_event_replay_denied",true);
            row.put("funded_npc_escrow_reloaded",fundedEscrowReloaded);row.put("restored_npc_escrow_reloaded",restoredEscrowReloaded);
            row.put("npc_ledger_reloaded_before_use",npcLedgerReloaded);
            row.put("native_checkpoint_file_limit",CHECKPOINT_FILE_LIMIT);row.put("native_checkpoint_nbt_budget",CHECKPOINT_NBT_BUDGET);
            row.put("native_checkpoint_reads",checkpointReads);
            row.put("sole_final_original",true);row.put("native_elapsed_ticks",home.getGameTime()-startedTick);
            row.put("inventory_sha256",sha256(Path.of("npc-aegis-acquired-inventory.nbt")));
            row.put("funded_escrow_sha256",sha256(Path.of("npc-aegis-funded-escrow.nbt")));
            row.put("restored_escrow_sha256",sha256(Path.of("npc-aegis-restored-escrow.nbt")));
            row.put("npc_ledger_checkpoint_sha256",sha256(Path.of("npc-aegis-restored-ledger.dat")));
            row.put("unique_ledger_sha256",sha256(server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT)
                .resolve("data").resolve(UniqueAegisLedger.NAME+".dat")));
            Files.writeString(EVIDENCE,new GsonBuilder().setPrettyPrinting().create().toJson(row)+"\n");
            LogUtils.getLogger().info("HG_NPC_AEGIS_ACQUISITION_PASS {}",row);
        }
        /** Bounded observations only; authority lookups can revoke witnesses and are deliberately not called here. */
        void observeCustodyWait(String branch,long now){
            custodyWait=branch;custodyObservedTick=now;
            int milestone=now-stageTick>=3000?2:now-stageTick>=1000?1:0;
            if(custodyDiagnosticSnapshots<MAX_CUSTODY_DIAGNOSTIC_SNAPSHOTS-1
                    &&(!branch.equals(custodyLoggedWait)||milestone>custodyLoggedMilestone)){
                custodyLoggedWait=branch;custodyLoggedMilestone=milestone;custodySnapshot(now,false);
            }
        }
        void custodySnapshot(long now,boolean terminal){
            if(custodyDiagnosticSnapshots>=MAX_CUSTODY_DIAGNOSTIC_SNAPSHOTS)return;
            int snapshot=++custodyDiagnosticSnapshots;
            try{
            var row=new LinkedHashMap<String,Object>();
            row.put("kind","read_only_native_npc_custody_wait_v1");row.put("diagnostic_only",true);
            row.put("snapshot",snapshot);row.put("snapshot_limit",MAX_CUSTODY_DIAGNOSTIC_SNAPSHOTS);
            row.put("before_original_bound_assertion",terminal);row.put("after_phase",afterPhase);
            row.put("phase0_last_wait",custodyWait);row.put("wait_observed_tick",custodyObservedTick);
            row.put("sample_tick",now);row.put("stage_elapsed_ticks",now-stageTick);row.put("original_stage_tick_limit",4000);
            row.put("stage_wall_elapsed_nanos",System.nanoTime()-custodyDiagnosticStarted);
            row.put("original_instance",instance.id().toString());row.put("original_drop",String.valueOf(originalDrop));
            row.put("player",custodyEntity(hunter.player));row.put("raid_body",custodyEntity(raidBody));
            if(afterPhase>0){
                row.put("home_body",custodyEntity(homeBody));row.put("home_game_time",home.getGameTime());
                row.put("ward_used_at",usedAt);row.put("world_cooldown_ready_at",readyAt);
                if(homeBody!=null){
                    var ward=homeBody.getEffect(MobEffects.ABSORPTION);
                    row.put("home_ward_present",ward!=null);row.put("home_ward_duration",ward==null?0:ward.getDuration());
                    row.put("home_absorption",homeBody.getAbsorptionAmount());
                    row.put("home_body_entity_ticking",home.isPositionEntityTicking(homeBody.blockPosition()));
                }
                row.put("native_simulation_cycle",civic.data.getSimulationCycle());
                if(frame!=null){
                    row.put("frame_status",frame.status.name());row.put("frame_last_action_cycle",frame.lastActionCycle);
                    row.put("frame_owned_since_cycle",frame.ownedSinceCycle);row.put("frame_ends_cycle",frame.endsCycle);
                    row.put("frame_accessory_slot",frame.accessorySlot);row.put("frame_accessory_selected_at",frame.accessorySelectedAt);
                }
                if(alternative!=null){row.put("alternative_status",alternative.status.name());row.put("alternative_accessory_slot",alternative.accessorySlot);}
            }
            row.put("drop",custodyEntity(custodyObservedDrop));
            if(custodyObservedDrop!=null){
                var item=custodyObservedDrop.getItem();
                row.put("drop_is_core",item.is(ArtifactContent.AEGIS_CORE.get()));row.put("drop_item_count",item.getCount());
                row.put("drop_has_pickup_delay",custodyObservedDrop.hasPickUpDelay());
                row.put("body_drop_distance_squared",raidBody.distanceToSqr(custodyObservedDrop));
            }
            row.put("core_present_at_existing_lookup",core!=null);
            if(core!=null){
                row.put("core_lot",core.id.toString());row.put("core_status",core.status.name());
                row.put("core_owner_kind",core.owner.kind().name());row.put("core_owner",core.owner.id().toString());
                row.put("core_stack_count",core.stack.isEmpty()?0:core.stack.contains("count")?core.stack.getInt("count"):1);
            }
            row.put("player_core_count",hunter.player.getInventory().countItem(ArtifactContent.AEGIS_CORE.get()));
            row.put("finder_status",String.valueOf(finderProfile.status));row.put("finder_operation",String.valueOf(finderProfile.operationalState));
            row.put("finder_retirement_requested",finderProfile.retirementRequested);
            row.put("portal_query_tick",custodyPortalQueryTick);row.put("original_portal_query_radius",192);
            if(custodyPortalQueryBounds!=null){
                var bounds=custodyPortalQueryBounds;
                row.put("original_portal_query_min",List.of(bounds.minX,bounds.minY,bounds.minZ));
                row.put("original_portal_query_max",List.of(bounds.maxX,bounds.maxY,bounds.maxZ));
            }
            row.put("original_scoped_portal_count",custodyScopedPortalCount);
            row.put("portal_sample_limit",2);row.put("portal_sample",custodyPortalSample.stream().map(this::custodyEntity).toList());
            var storedExit=instance.exit().orElse(null);
            row.put("stored_instance_exit_present",storedExit!=null);
            if(storedExit!=null){
                long exitChunk=new ChunkPos(storedExit).toLong();
                row.put("stored_instance_exit_block",List.of(storedExit.getX(),storedExit.getY(),storedExit.getZ()));
                row.put("stored_instance_exit_chunk",exitChunk);
                row.put("stored_exit_listed_in_fixture_tickets",tickets.containsKey(exitChunk));
                row.put("stored_exit_entities_loaded_at_sample",dungeon.areEntitiesLoaded(exitChunk));
                row.put("stored_exit_entity_ticking_at_sample",dungeon.isPositionEntityTicking(storedExit));
            }
            row.put("next_chunk_observed_tick",custodyNavigationObservedTick);row.put("navigation_wait",custodyNavigationWait);
            if(custodyNavigationNext!=null){
                row.put("observed_next_position",coordinates(custodyNavigationNext));
                row.put("observed_next_chunk",new ChunkPos(BlockPos.containing(custodyNavigationNext)).toLong());
                row.put("observed_entities_loaded",custodyNavigationEntitiesLoaded);
                row.put("position_entity_ticking_was_checked",custodyNavigationTickingObserved);
                if(custodyNavigationTickingObserved)row.put("observed_position_entity_ticking",custodyNavigationTicking);
            }
            row.put("held_fixture_ticket_count",tickets.size());row.put("original_fixture_ticket_limit",16);
            row.put("navigation_steps",navigationSteps);row.put("maximum_navigation_step",largestNavigationStep);
            // Pretty-print keeps each fixed-size field below the existing 1024-character retained-log line limit.
            LogUtils.getLogger().info("HG_NPC_CUSTODY_WAIT_DIAGNOSTIC {}",new GsonBuilder().setPrettyPrinting().create().toJson(row));
            }catch(RuntimeException failure){
                // Diagnostics must never replace the original custody assertion or consume an unbounded retry budget.
                LogUtils.getLogger().warn("HG_NPC_CUSTODY_WAIT_DIAGNOSTIC_UNAVAILABLE snapshot={} after_phase={} wait={} cause={}",
                    snapshot,afterPhase,custodyWait,failure.getClass().getSimpleName());
            }
        }
        java.util.Map<String,Object> custodyEntity(Entity entity){
            var row=new LinkedHashMap<String,Object>();row.put("present",entity!=null);if(entity==null)return row;
            row.put("uuid",entity.getStringUUID());row.put("position",coordinates(entity.position()));row.put("ticks",entity.tickCount);
            row.put("dimension",entity.level().dimension().location().toString());row.put("removed",entity.isRemoved());
            row.put("removal_reason",String.valueOf(entity.getRemovalReason()));
            row.put("loaded_identity",entity.level() instanceof net.minecraft.server.level.ServerLevel level&&level.getEntity(entity.getUUID())==entity);
            if(entity instanceof LivingEntity living){row.put("alive",living.isAlive());row.put("health",living.getHealth());}
            if(entity instanceof Mob mob){
                row.put("no_ai",mob.isNoAi());var target=mob.getTarget();row.put("target",target==null?"none":target.getStringUUID());
                row.put("target_alive",target!=null&&target.isAlive());
            }
            return row;
        }
        @Override String status(){return super.status()+" npcPhase="+afterPhase+" altarStrikes="+altarStrikes+" helpers="+nativeHelpers.size()
            +" altarGeometryUnavailable="+unavailableAltarObservations+" altarGeometryRecoveries="+altarGeometryRecoveries
            +" raidBody="+(raidBody==null?"none":raidBody.getStringUUID()+" health="+raidBody.getHealth()+" removed="+raidBody.getRemovalReason())
            +" nativeBodyLoaded="+(raidBody!=null&&dungeon!=null&&dungeon.getEntity(raidBody.getUUID())==raidBody);}
        @Override public void close(){
            if(nativeMotionObservation!=null)nativeMotionObservation.close();
            logAltarNavigation();logAltarGroundRoute();logEntrantApproachObservation();logEntrantDetourObservation();
            logAltarDefense();
            if(spawnProvenance!=null)spawnProvenance.close();
            if(entrantCombatObservation!=null)entrantCombatObservation.close();
            if(coreCollectionObservation!=null)coreCollectionObservation.close();
            if(helperObserver!=null)NeoForge.EVENT_BUS.unregister(helperObserver);
            if(helperRemovalObserver!=null)NeoForge.EVENT_BUS.unregister(helperRemovalObserver);
            if(helperSurvivalControl!=null)NeoForge.EVENT_BUS.unregister(helperSurvivalControl);
            if(altarDefenseDamageObserver!=null)NeoForge.EVENT_BUS.unregister(altarDefenseDamageObserver);
            if(threat!=null&&!threat.isRemoved())threat.discard();
            for(var p:profiles){HunterPresenceManager.clearProfile(server,p);civic.data.allHunterProfiles().remove(p);}
            super.close();
        }
        private static String sha256(Path file)throws Exception{
            return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file)));
        }
    }
    private NativeSocietyNpcAegisAcquisitionGameTests(){}
}
