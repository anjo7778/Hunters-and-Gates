package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.equipment.ArtifactContent;
import com.huntersandgates.equipment.NativeAegisDiscovery;
import com.huntersandgates.equipment.UniqueAegisLedger;
import com.huntersandgates.equipment.UniqueAegisService;
import com.huntersandgates.integration.NativeEntityRegistration;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesStorage;
import com.huntersandgates.society.commerce.CommerceService;
import com.huntersandgates.society.commerce.CommerceState;
import com.huntersandgates.society.commerce.NpcAegisEscrow;
import com.huntersandgates.society.commerce.NpcArtifactUse;
import com.mojang.logging.LogUtils;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.gate.GateEntryManager;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.hunter.IndependentHunterPopulation;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import fr.saruki.slrdungeons.config.SlrGameRules;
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
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.IOUtilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.entity.HunterEntity;
import net.solocraft.entity.Portal12Entity;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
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
        static final double CORE_OBSERVER_COLUMN_MARGIN=.5;
        static final int CORE_ASSISTANCE_LIMIT=200,CORE_ASSISTANCE_INTERVAL=20,CORE_ASSISTANCE_DAMAGE_LIMIT=8;
        static final int CORE_ORIGIN_LIMIT=64,CORE_ORIGIN_ENCOUNTER_LIMIT=64,CORE_ORIGIN_TRACKED_LIMIT=256;
        static final int ABILITY_ROOT_LIMIT=64,ABILITY_EDGE_LIMIT=128,ABILITY_DEPTH_LIMIT=32,ABILITY_CALL_LIMIT=256;
        static final int CORE_APPROACH_CANDIDATES=224,CORE_APPROACH_MOVE_LIMIT=256,CORE_APPROACH_SEARCH_LIMIT=4000;
        static final List<Vec3> CORE_APPROACH_DIRECTIONS=List.of(new Vec3(1,0,0),new Vec3(-1,0,0),
            new Vec3(0,0,1),new Vec3(0,0,-1),new Vec3(1,0,1).normalize(),new Vec3(-1,0,1).normalize(),
            new Vec3(1,0,-1).normalize(),new Vec3(-1,0,-1).normalize());
        static final List<Double> CORE_APPROACH_RADII=List.of(1.5,3.0);
        static final List<String> CORE_ORIGIN_TAGS=List.of("slr_dungeon_spawned","slr_dungeon_instance",
            "slr_dungeon_encounter","slr_dungeon_marker","slr_dungeon_pending_track","slrdungeons_ability_add");
        static final List<Vec3> CORE_OBSERVER_COLUMNS=List.of(new Vec3(3,0,0),new Vec3(-3,0,0),
            new Vec3(0,0,3),new Vec3(0,0,-3),new Vec3(3,0,3),new Vec3(-3,0,3),
            new Vec3(3,0,-3),new Vec3(-3,0,-3));
        final List<SocietyHunterProfile> profiles=new ArrayList<>();
        List<String> preparedNativeClasses=List.of();
        final java.util.Map<String,java.util.Map<String,Long>> checkpointReads=new LinkedHashMap<>();
        java.util.Map<String,Object> firstMeleeGuardFailure=java.util.Map.of();
        java.util.Map<String,Object> firstUnavailableMeleeGeometry=java.util.Map.of();
        int unavailableMeleeObservations,meleeGeometryRecoveries;
        long firstMeleeGeometryRecovery=-1;
        boolean waitingForMeleeGeometry;
        java.util.Map<String,Object> firstUnavailableAltarGeometry=java.util.Map.of();
        int unavailableAltarObservations,altarGeometryRecoveries;
        long firstAltarGeometryRecovery=-1;
        boolean waitingForAltarGeometry;
        int combatNativePostTicks;
        java.util.Map<String,Object> firstCombatPostTicks=java.util.Map.of(),lastCombatPostTicks=java.util.Map.of();
        java.util.Map<String,Object> firstCombatPostTargetTicks=java.util.Map.of(),lastCombatPostTargetTicks=java.util.Map.of();
        String combatTickReadFailure="none";
        final Set<HunterEntity> nativeHelpers=java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        record PausedHelper(HunterEntity body,UUID bodyId,SocietyHunterProfile profile,UUID profileId,boolean priorNoAi,boolean fixtureCreated){}
        final java.util.Map<HunterEntity,PausedHelper> pausedHelpers=new java.util.IdentityHashMap<>();
        static final class CustodyDamageTotals {
            final UUID bodyId;
            long events,positiveEvents,directEvents,directPositiveEvents,invalidAmounts,firstTick=-1,lastTick=-1;
            double positiveDamage,directPositiveDamage;
            UUID lastTarget;
            String lastTargetType="none";
            boolean lastTargetTypeTruncated;
            CustodyDamageTotals(UUID bodyId){this.bodyId=bodyId;}
        }
        final java.util.Map<HunterEntity,CustodyDamageTotals> custodyDamageTotals=new java.util.IdentityHashMap<>();
        boolean custodyDamageSourcesCaptured;
        String custodyCombatObservationFailure="none";
        Consumer<LivingDamageEvent.Post> custodyHelperDamageObserver;
        final List<java.util.Map<String,Object>> helperAiRestoration=new ArrayList<>();
        long helperAiPausedAt=-1,helperAiRestoredAt=-1;
        int helperChunkMaintenanceTicks,helperChunkAcquisitions;
        boolean bossHelperIsolationConfirmed;
        UUID capturedHelperParty;
        HunterEntity retiredOriginalHelper;
        final Set<Long> originalEntryChunks=new java.util.HashSet<>();
        Consumer<EntityJoinLevelEvent> helperObserver;
        Consumer<EntityLeaveLevelEvent> helperRemovalObserver;
        Consumer<LivingIncomingDamageEvent> helperSurvivalControl;
        Consumer<LivingDropsEvent> coreDropObserver;
        Consumer<EntityLeaveLevelEvent> coreRemovalObserver;
        Consumer<ItemEntityPickupEvent.Pre> corePickupPreObserver;
        Consumer<ItemEntityPickupEvent.Post> corePickupPostObserver;
        Consumer<EntityTickEvent.Post> coreTickObserver;
        NativeOriginalCoreTrace coreTrace;
        ItemEntity observedCoreDrop;
        ItemStack observedCoreStack=ItemStack.EMPTY;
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
        boolean entryTicketsReleased,originalGateUnloaded,loadedGateContradictionDenied,missingWitnessDenied;
        boolean copiedBodyDenied,discardedBodyWitnessDenied,deadRosterDenied,duplicateRosterDenied,missingParticipantDenied,staleSessionDenied;
        boolean fundedEscrowReloaded,restoredEscrowReloaded,npcLedgerReloaded,retiredOriginalDenied;
        HunterEntity revokedHelper;
        long gateUnloadTick,corePickupTick;
        long recoveryCycleBefore,recoveryCycleAfter,frameListedCycle;
        int returnInjuryDays,recoveryCycles;
        boolean returnInjured,returnRecoveryChecked,originalFrameHeldUntilRecovery;
        ItemStack usedBearer,prerequisiteFrame;
        ItemStack assistanceOriginalMain=ItemStack.EMPTY,assistanceOriginalOff=ItemStack.EMPTY;
        java.util.Map<String,Object> assistanceOriginalPlayerStats=java.util.Map.of();
        final List<java.util.Map<String,Object>> assistanceRecords=new ArrayList<>();
        int assistanceAttempts,assistanceAttackEvents,assistanceCanceledInputs,assistanceDamageEvents,assistanceTargetDeaths;
        double assistanceAttributedDamage;
        long lastAssistanceTick=Long.MIN_VALUE;
        // BEGIN NPC_ASSISTANCE_DECISION_DIAGNOSTIC
        /** Passive first-return accounting only. Thirty-two scalar buckets and
         * eight summary fields emit once: <=40 rows, each under the existing
         * 640-byte payload/1,024-byte retained-line bounds (<=40KiB). No list of
         * per-tick records, new world reads or acceptance fields is introduced. */
        enum AssistanceDecision {
            PHASE_CLOCK_CAP,ORIGINAL_DEATH,HELPER_RESTORE,LIVE_CORE_PARTY,HELD_ORIGINALS,INSTANCE_IDENTITY,
            ORIGIN_CAPTURE,COMPLETED_KEEP_FLOOR,NATIVE_GRAPH_HEALTH,TARGET_BASE,TARGET_PENDING,
            COMMITTED_BINDING,MARKER_BINDING,ABILITY_BINDING,ABILITY_ANCESTRY,ACTORS_INSIDE_LAIR,
            OBSERVER_SUPPORT_COLLISION,CORE_CLEARANCE,OBSERVER_NPC_OVERLAP,APPROACH_MOVE_LIMIT,
            APPROACH_NO_ENDPOINT,APPROACH_REVALIDATION,APPROACH_NAVIGATION_DEFERRED,APPROACH_MOVED,
            PLAYER_CHARGE,INPUT_INTERVAL,PRE_ATTACK_RECHECK,ATTACK_INVOKED,NO_LIVE_TARGET,
            OBSERVER_RETREAT,ORIGINAL_CORE_EARLY,UNCLASSIFIED_FAULT
        }
        static final AssistanceDecision[] ASSISTANCE_DECISIONS=AssistanceDecision.values();
        final int[] assistanceDecisionCounts=new int[32],assistanceDecisionFirstAttempts=new int[32],
            assistanceDecisionFirstDetail=new int[32],assistanceDecisionFirstEvaluated=new int[32],
            assistanceDecisionFirstTrue=new int[32];
        final long[] assistanceDecisionFirstTick=new long[32],assistanceDecisionLastTick=new long[32],
            assistanceDecisionFirstInputTick=new long[32];
        final float[] assistanceDecisionFirstCharge=new float[32];
        int assistanceDecisionCalls,assistanceDecisionRecorded,assistanceDecisionEvaluated,assistanceDecisionTrue;
        long assistanceDecisionTick,assistanceDecisionInputTick;
        float assistanceDecisionCharge;
        boolean assistanceDecisionOpen,assistanceDecisionEmitted,assistanceTargetRevalidation,assistanceNavigationObservation;
        String assistanceDecisionFault="none";

        void beginAssistanceDecision(long now){
            if(assistanceDecisionOpen){
                recordAssistanceDecision(AssistanceDecision.UNCLASSIFIED_FAULT);
                if(assistanceDecisionFault.equals("none"))assistanceDecisionFault="unclosed_prior_decision";
            }
            assistanceTargetRevalidation=false;assistanceNavigationObservation=false;
            assistanceDecisionTick=now-stageTick;
            assistanceDecisionInputTick=lastAssistanceTick==Long.MIN_VALUE?-1:lastAssistanceTick-stageTick;
            assistanceDecisionEvaluated=assistanceDecisionTrue=0;assistanceDecisionCharge=0;
            if(assistanceDecisionCalls>=4000||assistanceDecisionTick<0||assistanceDecisionTick>=4000){
                if(assistanceDecisionFault.equals("none"))assistanceDecisionFault="observation_bound";
                assistanceDecisionOpen=false;return;
            }
            assistanceDecisionCalls++;assistanceDecisionOpen=true;
        }
        void recordAssistanceDecision(AssistanceDecision reason){
            if(!assistanceDecisionOpen)return;
            int detail=reason.ordinal();
            if(assistanceTargetRevalidation)reason=AssistanceDecision.APPROACH_REVALIDATION;
            int index=reason.ordinal();assistanceDecisionOpen=false;
            if(assistanceDecisionRecorded>=4000){
                if(assistanceDecisionFault.equals("none"))assistanceDecisionFault="record_bound";return;
            }
            if(assistanceDecisionCounts[index]++==0){
                assistanceDecisionFirstTick[index]=assistanceDecisionTick;
                assistanceDecisionFirstAttempts[index]=assistanceAttempts;
                assistanceDecisionFirstInputTick[index]=assistanceDecisionInputTick;
                assistanceDecisionFirstDetail[index]=detail;
                assistanceDecisionFirstEvaluated[index]=assistanceDecisionEvaluated;
                assistanceDecisionFirstTrue[index]=assistanceDecisionTrue;
                assistanceDecisionFirstCharge[index]=assistanceDecisionCharge;
            }
            assistanceDecisionLastTick[index]=assistanceDecisionTick;assistanceDecisionRecorded++;
        }
        /** Returns its already evaluated argument unchanged; never evaluates a skipped term. */
        boolean assistanceDenied(AssistanceDecision reason,boolean denied){
            if(denied)recordAssistanceDecision(reason);return denied;
        }
        boolean assistanceObservedPredicate(int bit,boolean value){
            if(assistanceDecisionOpen){assistanceDecisionEvaluated|=1<<bit;if(value)assistanceDecisionTrue|=1<<bit;}
            return value;
        }
        float assistanceObservedCharge(float value){
            if(assistanceDecisionOpen){assistanceDecisionEvaluated|=1<<8;assistanceDecisionCharge=value;}
            return value;
        }
        void assistanceObservedGeometry(boolean inside,boolean supported,boolean collision,boolean column,
                boolean separate,boolean loadedSight,boolean sight){
            assistanceObservedPredicate(0,inside);assistanceObservedPredicate(1,supported);
            assistanceObservedPredicate(2,collision);assistanceObservedPredicate(3,column);
            assistanceObservedPredicate(4,separate);assistanceObservedPredicate(5,loadedSight);
            assistanceObservedPredicate(6,sight);
        }
        boolean assistanceNavigationBusy(boolean busy){
            if(assistanceNavigationObservation){
                assistanceObservedPredicate(9,busy);
                if(busy)recordAssistanceDecision(AssistanceDecision.APPROACH_NAVIGATION_DEFERRED);
            }
            return busy;
        }
        boolean assistanceNavigationReady(int bit,boolean ready){
            if(assistanceNavigationObservation){
                assistanceObservedPredicate(bit,ready);
                if(!ready)recordAssistanceDecision(AssistanceDecision.APPROACH_NAVIGATION_DEFERRED);
            }
            return ready;
        }
        void observeAssistanceDecisions(long now){
            if(assistanceDecisionEmitted)return;assistanceDecisionEmitted=true;
            new NativeFailureObservation("npc_assistance_decisions",line->LogUtils.getLogger().info(line)).capture(()->{
                var facts=new LinkedHashMap<String,Object>();
                facts.put("bounds",java.util.Map.of("reasons",32,"fields",40,"decision_calls",4000,
                    "payload_bytes",640,"retained_line_bytes",1024,"maximum_added_retained_bytes",40960));
                facts.put("coverage",java.util.Map.of("calls",assistanceDecisionCalls,"recorded",assistanceDecisionRecorded,
                    "unclosed",assistanceDecisionOpen,"fault",assistanceDecisionFault));
                facts.put("clock",java.util.Map.of("custody_tick",now-stageTick,"after_phase",afterPhase,
                    "last_input_tick",lastAssistanceTick==Long.MIN_VALUE?-1:lastAssistanceTick-stageTick));
                facts.put("inputs",java.util.Map.of("attempts",assistanceAttempts,"attack_events",assistanceAttackEvents,
                    "canceled",assistanceCanceledInputs,"damage_events",assistanceDamageEvents));
                facts.put("approach",java.util.Map.of("searches",playerApproachSearches,"unavailable",playerApproachUnavailable,
                    "deferred",playerApproachDeferred,"moves",playerApproachMoves.size(),"max_candidates",playerApproachMaxCandidates));
                facts.put("retreat",java.util.Map.of("searches",observerRetreatSearches,"unavailable",observerRetreatUnavailable,
                    "deferred",observerRetreatDeferred,"moves",observerRetreatMoves.size(),"max_candidates",observerRetreatMaxCandidates));
                facts.put("mask_legend",List.of("0inside","1supported","2collision","3column","4separate","5loaded_sight",
                    "6player_sight","7native_reach","8charge_observed","9navigation_busy","10destination_loaded",
                    "11destination_ticking","12approach_valid"));
                facts.put("control_scope","original predicates once in original short-circuit order; no extra native queries; no acceptance");
                for(var reason:ASSISTANCE_DECISIONS){
                    int i=reason.ordinal(),count=assistanceDecisionCounts[i];var row=new LinkedHashMap<String,Object>();
                    row.put("count",count);row.put("first_tick",count==0?-1:assistanceDecisionFirstTick[i]);
                    row.put("last_tick",count==0?-1:assistanceDecisionLastTick[i]);
                    row.put("first_attempts",count==0?-1:assistanceDecisionFirstAttempts[i]);
                    row.put("first_last_input_tick",count==0?-1:assistanceDecisionFirstInputTick[i]);
                    row.put("first_detail",count==0?-1:assistanceDecisionFirstDetail[i]);
                    int evaluated=count==0?0:assistanceDecisionFirstEvaluated[i];
                    row.put("first_evaluated_mask",evaluated);row.put("first_true_mask",count==0?0:assistanceDecisionFirstTrue[i]);
                    row.put("first_charge",(evaluated&(1<<8))==0?"unobserved":Float.isFinite(assistanceDecisionFirstCharge[i])
                        ?assistanceDecisionFirstCharge[i]:"nonfinite");
                    facts.put(reason.name().toLowerCase(java.util.Locale.ROOT),row);
                }
                return facts;
            });
        }
        // END NPC_ASSISTANCE_DECISION_DIAGNOSTIC
        AssistanceInput activeAssistance;
        Consumer<AttackEntityEvent> assistanceAttackObserver;
        Consumer<LivingDamageEvent.Post> assistanceDamageObserver;
        Consumer<LivingDeathEvent> assistanceOriginObserver;
        LivingDeathEvent assistanceOriginDeath;
        long assistanceOriginTick=-1;
        int assistanceOriginCaptures,assistanceOriginEncounters,assistanceOriginTracked;
        boolean assistanceOriginOverflow,assistanceOriginIncomplete,assistanceOriginKeepFloor;
        record CommittedTarget(int ordinal,LivingEntity body,UUID id,EntityType<?> type,
                DungeonInstanceSavedData.Instance instance,DungeonInstanceSavedData.EncounterState encounter,
                DungeonInstanceSavedData.EncounterMarker marker,CompoundTag tags,java.util.Map<String,Object> receipt){}
        final java.util.Map<LivingEntity,CommittedTarget> assistanceOrigins=new java.util.IdentityHashMap<>();
        NativeNpcAbilitySpawnObservation.Scope abilitySpawnScope;
        boolean abilityOriginOverflow;
        String abilityOriginFault="none";
        int abilityCompletedCalls,abilitySuccessfulCalls,abilityFailedCalls;
        record AbilityRoot(int ordinal,LivingEntity body,UUID id,EntityType<?> type,
                DungeonInstanceSavedData.Instance instance,DungeonInstanceSavedData.EncounterState encounter,
                DungeonInstanceSavedData.EncounterMarker marker,CompoundTag tags,boolean boss,
                java.util.Map<String,Object> receipt){}
        record AbilityEdge(int ordinal,int call,AbilityRoot root,AbilityEdge parent,int depth,
                LivingEntity owner,LivingEntity body,UUID id,EntityType<?> type,CompoundTag tags,
                java.util.Map<String,Object> receipt){}
        record RootAuthority(String mode,CommittedTarget committed){}
        record AbilityCall(AbilityRoot root,AbilityEdge parent,DungeonMobEntity owner,Entity child,
                UUID childId,EntityType<?> childType,CompoundTag childTags,
                java.util.Map<String,Object> receipt){}
        final java.util.Map<LivingEntity,AbilityRoot> abilityRoots=new java.util.IdentityHashMap<>();
        final java.util.Map<LivingEntity,AbilityEdge> abilityEdges=new java.util.IdentityHashMap<>();
        final List<java.util.Map<String,Object>> abilityCalls=new ArrayList<>();
        int playerApproachSearches,playerApproachUnavailable,playerApproachDeferred,playerApproachMaxCandidates;
        final List<java.util.Map<String,Object>> playerApproachMoves=new ArrayList<>();
        static final class AssistanceInput {
            final LivingEntity target;
            final List<java.util.Map<String,Object>> damage=new ArrayList<>();
            AttackEntityEvent event;
            int attackEvents;
            boolean nativeFrame,damageOverflow;
            AssistanceInput(LivingEntity target){this.target=target;}
        }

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
        @Override void observe(){
            super.observe();
            abilitySpawnScope=NativeNpcAbilitySpawnObservation.open(dungeon,new NativeNpcAbilitySpawnObservation.Listener(){
                public Object before(String callsite,Object ability,String abilityId,DungeonMobEntity owner,ServerLevel level,Entity child){
                    return beforeNativeAbilitySpawn(callsite,ability,abilityId,owner,level,child);
                }
                public void after(Object proof,boolean added){afterNativeAbilitySpawn((AbilityCall)proof,added);}
            });
            // Observe only the synchronous native input below. Never post,
            // cancel, replace or infer damage events from a health difference.
            assistanceAttackObserver=event->{
                var input=activeAssistance;
                if(input==null||event.getEntity()!=hunter.player||event.getTarget()!=input.target)return;
                input.attackEvents++;
                if(input.event==null){input.event=event;input.nativeFrame=nativePlayerAttackOnStack();}
            };
            assistanceDamageObserver=event->{
                var input=activeAssistance;
                if(input==null||event.getEntity()!=input.target||event.getSource().getEntity()!=hunter.player
                        ||event.getSource().getDirectEntity()!=hunter.player||!event.getSource().is(DamageTypes.PLAYER_ATTACK))return;
                if(input.damage.size()>=CORE_ASSISTANCE_DAMAGE_LIMIT){input.damageOverflow=true;return;}
                var damage=new LinkedHashMap<String,Object>();
                damage.put("target",event.getEntity().getStringUUID());damage.put("source",hunter.player.getStringUUID());
                damage.put("direct_source",event.getSource().getDirectEntity().getStringUUID());
                damage.put("damage_type",event.getSource().typeHolder().unwrapKey().orElseThrow().location().toString());
                double amount=event.getNewDamage();damage.put("amount",amount);
                damage.put("native_player_attack_frame",nativePlayerAttackOnStack());
                input.damage.add(damage);
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,true,AttackEntityEvent.class,assistanceAttackObserver);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,LivingDamageEvent.Post.class,assistanceDamageObserver);
            custodyHelperDamageObserver=this::observeCustodyHelperDamage;
            try{NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,LivingDamageEvent.Post.class,custodyHelperDamageObserver);}
            catch(RuntimeException failure){custodyCombatObservationFailed("register",failure.getClass().getName());}
            assistanceOriginObserver=event->{
                if(event.getEntity()==boss&&event.getSource().getEntity()==raidBody
                        &&event.getSource().getDirectEntity()==raidBody&&event.getSource().is(DamageTypes.MOB_ATTACK))
                    captureCommittedTargets(event);
            };
            // The native completion listener is LOWEST. This read-only HIGHEST
            // observation sees committed tracking before KEEP_FLOOR preserves
            // living bodies while native completion clears those tracking sets.
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,false,LivingDeathEvent.class,assistanceOriginObserver);
            // Observe the original native drop before any pickup tick. These listeners
            // never cancel, retarget, preserve, replace or collect an item.
            coreDropObserver=event->{
                if(event!=observedDrops||event.getEntity()!=boss||coreTrace!=null)return;
                var cores=originalDrops.stream().filter(drop->drop.getItem().is(ArtifactContent.AEGIS_CORE.get())).toList();
                if(cores.size()!=1)return;
                var original=cores.getFirst();
                observedCoreDrop=original;
                observedCoreStack=original.getItem().copy();
                coreTrace=new NativeOriginalCoreTrace(original,original.getUUID(),line->
                    org.slf4j.LoggerFactory.getLogger(NativeOriginalCoreTrace.class).info(line));
                observeCore(original,"observed",null,null);
            };
            coreRemovalObserver=event->{
                if(event.getLevel()==dungeon&&event.getEntity() instanceof ItemEntity drop)
                    observeCore(drop,"leave",null,null);
            };
            corePickupPreObserver=event->observeCore(event.getItemEntity(),"pickup_pre",event.getPlayer(),event.canPickup().name());
            corePickupPostObserver=event->{
                if(coreTrace!=null&&coreTrace.matches(event.getItemEntity()))observeCore(event.getItemEntity(),"pickup_post",event.getPlayer(),
                    ItemStack.matches(event.getOriginalStack(),observedCoreStack)?"original_stack":"different_stack");
            };
            coreTickObserver=event->{
                if(event.getEntity()==raidBody&&stage==4){
                    combatNativePostTicks++;
                    try{
                        var bodyTicks=nativeCombatTickState(raidBody);
                        var targetTicks=nativeCombatTickState(raidBody.getTarget());
                        if(firstCombatPostTicks.isEmpty()){
                            firstCombatPostTicks=bodyTicks;firstCombatPostTargetTicks=targetTicks;
                        }
                        lastCombatPostTicks=bodyTicks;lastCombatPostTargetTicks=targetTicks;
                    }catch(RuntimeException failure){combatTickReadFailure=failure.getClass().getName();}
                }
                if(event.getEntity()==raidBody&&raidBody.tickCount%20==0&&originalDrop!=null
                        &&coreTrace!=null&&coreTrace.accepts(observedCoreDrop,"native_tick"))observeCoreEligibility();
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,LivingDropsEvent.class,coreDropObserver);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,EntityLeaveLevelEvent.class,coreRemovalObserver);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,ItemEntityPickupEvent.Pre.class,corePickupPreObserver);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,ItemEntityPickupEvent.Post.class,corePickupPostObserver);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,EntityTickEvent.Post.class,coreTickObserver);
        }
        /** Passive raw predicates after the ordinary production pickup cadence. */
        void observeCoreEligibility(){
            try{
                var row=new LinkedHashMap<String,Object>();
                var drop=observedCoreDrop;var body=raidBody.getPersistentData();var active=hunter.player.getPersistentData();
                row.put("native_tick",home.getGameTime());row.put("npc_tick",raidBody.tickCount);row.put("drop_ticks",drop.tickCount);
                row.put("npc_position",coordinates(raidBody.position()));row.put("player_position",coordinates(hunter.player.position()));
                row.put("drop_position",coordinates(drop.position()));row.put("npc_velocity",coordinates(raidBody.getDeltaMovement()));
                row.put("npc_on_ground",raidBody.onGround());row.put("npc_distance_squared",raidBody.distanceToSqr(drop));
                row.put("npc_line_of_sight",raidBody.hasLineOfSight(drop));row.put("pickup_delay",drop.hasPickUpDelay());
                row.put("original_drop_loaded",dungeon.getEntity(drop.getUUID())==drop);row.put("original_drop_removed",drop.isRemoved());
                row.put("drop_matches_original",ItemStack.matches(observedCoreStack,drop.getItem()));
                row.put("npc_inside_room",instance.rooms().stream().anyMatch(room->room.bounds().contains(raidBody.blockPosition())));
                row.put("player_inside_room",instance.rooms().stream().anyMatch(room->room.bounds().contains(hunter.player.blockPosition())));
                row.put("npc_inside_connection",instance.carvedConnections().stream().anyMatch(bounds->bounds.contains(raidBody.blockPosition())));
                row.put("player_inside_connection",instance.carvedConnections().stream().anyMatch(bounds->bounds.contains(hunter.player.blockPosition())));
                row.put("npc_no_ai",raidBody.isNoAi());row.put("npc_has_live_target",raidBody.getTarget()!=null&&raidBody.getTarget().isAlive());
                var target=raidBody.getTarget();
                row.put("npc_target_uuid",target==null?"none":target.getStringUUID());
                row.put("npc_target_type",target==null?"none":net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()).toString());
                row.put("npc_target_position",target==null?java.util.List.of():coordinates(target.position()));
                row.put("npc_target_is_observer",target==hunter.player);row.put("npc_target_is_original_helper",nativeHelpers.contains(target));
                row.put("npc_target_health",target==null?java.util.List.of():java.util.List.of(target.getHealth(),target.getMaxHealth()));
                row.put("npc_target_ability_add",target!=null&&target.getPersistentData().getBoolean("slrdungeons_ability_add"));
                var targetProfile=target instanceof HunterEntity targetHunter?HunterPresenceManager.profileFor(civic.data,targetHunter):null;
                row.put("npc_target_profile",targetProfile==null?"none":targetProfile.hunterId.toString());
                row.put("npc_is_native_combatant",HunterPresenceManager.isSocietyCombatant(raidBody));
                row.put("profile_is_original",HunterPresenceManager.profileFor(civic.data,raidBody)==finderProfile);
                row.put("profile_status",finderProfile.status.name());row.put("profile_operational_state",finderProfile.operationalState.name());
                row.put("profile_retirement_requested",finderProfile.retirementRequested);
                row.put("body_raid_helper",body.getBoolean("hs_raid_helper"));
                row.put("body_party_owner",body.hasUUID("hs_party_owner")?body.getUUID("hs_party_owner").toString():"none");
                row.put("active_entered",active.getBoolean("hs_active_gate_entered"));
                row.put("active_gate",active.hasUUID("hs_active_gate")?active.getUUID("hs_active_gate").toString():"none");
                row.put("active_party",active.hasUUID("hs_active_gate_party_id")?active.getUUID("hs_active_gate_party_id").toString():"none");
                row.put("active_instance",active.getString("slr_dungeon_instance"));
                row.put("native_participant",instance.participants().contains(hunter.player.getUUID()));
                row.put("original_gate_removed",gate.isRemoved());row.put("original_gate_removal_reason",String.valueOf(gate.getRemovalReason()));
                row.put("original_gate_loaded",home.getEntity(gate.getUUID())==gate);
                var roster=active.getList("hs_active_gate_npcs",Tag.TAG_COMPOUND);int bodyRows=0,profileRows=0,liveExactRows=0;
                for(int i=0;i<roster.size();i++){
                    var entry=roster.getCompound(i);boolean exactBody=entry.hasUUID("id")&&entry.getUUID("id").equals(raidBody.getUUID());
                    boolean exactProfile=entry.hasUUID("profile")&&entry.getUUID("profile").equals(finderProfile.hunterId);
                    if(exactBody)bodyRows++;if(exactProfile)profileRows++;if(exactBody&&exactProfile&&!entry.getBoolean("dead"))liveExactRows++;
                }
                row.put("native_body_rows",bodyRows);row.put("native_profile_rows",profileRows);row.put("native_live_exact_rows",liveExactRows);
                row.put("original_core_lot_present",commerce.lot(drop.getUUID())!=null);
                row.put("player_core_count",hunter.player.getInventory().countItem(ArtifactContent.AEGIS_CORE.get()));
                coreTrace.observe(drop,"native_tick",row);
            }catch(RuntimeException failure){
                // A failed passive read consumes one of the same six attempts.
                coreTrace.observe(observedCoreDrop,"native_tick",java.util.Map.of("observation_error",failure.getClass().getName()));
                coreTrace.observe(observedCoreDrop,"read_failure",java.util.Map.of("event","native_tick","exception",failure.getClass().getName()));
            }
        }
        void observeCore(ItemEntity drop,String event,net.minecraft.world.entity.player.Player pickupActor,String pickupResult){
            if(coreTrace==null||!coreTrace.accepts(drop,event))return;
            try{
                var row=new LinkedHashMap<String,Object>();
                row.put("native_tick",home.getGameTime());row.put("drop_ticks",drop.tickCount);row.put("drop_age",drop.getAge());
                row.put("removal_reason",String.valueOf(drop.getRemovalReason()));row.put("removed",drop.isRemoved());
                row.put("loaded_original",dungeon.getEntity(drop.getUUID())==drop);row.put("pickup_delay",drop.hasPickUpDelay());
                row.put("drop_count",drop.getItem().getCount());row.put("drop_matches_original",ItemStack.matches(drop.getItem(),observedCoreStack));
                row.put("position",coordinates(drop.position()));row.put("velocity",coordinates(drop.getDeltaMovement()));
                row.put("drop_box",boxCoordinates(drop.getBoundingBox()));
                row.put("player_box",boxCoordinates(hunter.player.getBoundingBox()));
                row.put("player_core_count",hunter.player.getInventory().countItem(ArtifactContent.AEGIS_CORE.get()));
                int matches=0;
                for(int i=0;i<hunter.player.getInventory().getContainerSize();i++)
                    if(ItemStack.matches(observedCoreStack,hunter.player.getInventory().getItem(i)))matches++;
                row.put("player_original_stack_slots",matches);
                row.put("pickup_actor",pickupActor==null?"none":pickupActor.getStringUUID());
                row.put("pickup_result",pickupResult==null?"none":pickupResult);
                row.put("pickup_actor_core_count",pickupActor==null?0:pickupActor.getInventory().countItem(ArtifactContent.AEGIS_CORE.get()));
                row.put("npc_can_pick_up_loot",raidBody!=null&&raidBody.canPickUpLoot());
                var equipped=new ArrayList<String>();
                if(raidBody!=null)for(var slot:net.minecraft.world.entity.EquipmentSlot.values())
                    if(ItemStack.matches(observedCoreStack,raidBody.getItemBySlot(slot)))equipped.add(slot.getName());
                row.put("original_npc_equipment",equipped);
                // Entity queries inspect only already loaded bodies; no native owner is opened.
                var nearby=new ArrayList<String>();var nearbyBodies=new ArrayList<Mob>();
                dungeon.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(Mob.class),
                    drop.getBoundingBox().inflate(3),body->true,nearbyBodies,16);
                for(var body:nearbyBodies){
                    for(var slot:net.minecraft.world.entity.EquipmentSlot.values())
                        if(ItemStack.matches(observedCoreStack,body.getItemBySlot(slot)))
                            nearby.add(body.getStringUUID()+"/"+slot.getName());
                }
                row.put("nearby_equipment_bodies_inspected",nearbyBodies.size());row.put("nearby_original_equipment",nearby);
                var lot=commerce==null?null:commerce.lot(drop.getUUID());
                row.put("fixture_core_lot_present",lot!=null);
                row.put("fixture_core_lot_owner",lot==null?"none":lot.owner.toString());
                if(event.equals("leave")){
                    var callers=StackWalker.getInstance().walk(frames->frames.limit(48)
                        .filter(frame->!frame.getClassName().startsWith("net.neoforged.bus.")
                            &&!frame.getClassName().equals(Fixture.class.getName()))
                        .limit(16).map(frame->frame.getClassName()+"."+frame.getMethodName()+":"+frame.getLineNumber()).toList());
                    for(int i=0;i<callers.size();i++)row.put("caller_"+i,callers.get(i));
                }
                coreTrace.observe(drop,event,row);
            }catch(RuntimeException failure){
                coreTrace.observe(drop,"read_failure",java.util.Map.of("event",event,"exception",failure.getClass().getName()));
            }
        }
        @Override void beforeEntry(){
            commerce=SocietyServices.state(server).commerce();openingCycle=civic.data.getSimulationCycle();
            var classInputs=List.of("Fighter","Fighter","Fighter","Mage","Ranger","Assassin","Healer","Tanker");
            var preparedClasses=new ArrayList<String>();
            for(int i=0;i<8;i++){
                var p=new SocietyHunterProfile(UUID.randomUUID(),null,"Native Aegis party "+i,"S",classInputs.get(i));
                p.markIndependent();p.level=HunterProgressionRules.naturalMaxLevel(p.rank);p.potential=100;
                HunterProgressionRules.ensureAwakeningPowerModel(p);HunterProgressionRules.recalculatePower(p);
                p.marketGold=100_000;p.greed=20;p.aggression=0;
                preparedClasses.add(p.hunterClass);
                civic.data.putHunterProfile(p);profiles.add(p);
                civic.countries.enroll(p.hunterId,false,"",hunter.player.getX(),hunter.player.getZ(),true,null,openingCycle);
                helper.assertTrue(p.isAvailableForPublicContract(home.getGameTime())&&HunterProgressionRules.rankScore(p.rank)==6,
                    "Each controlled helper stays within the real human S licence and native public-contract policy");
                observeNativePartyProfile("prepared",i,8,p,null);
            }
            preparedNativeClasses=List.copyOf(preparedClasses);
            // Ordinary prerequisite stock only, explicitly provisioned before
            // any encounter. Actual escrow/payment transfers these originals.
            prerequisiteFrame=new ItemStack(ArtifactContent.AEGIS_FRAME.get());
            hunter.player.setItemInHand(InteractionHand.OFF_HAND,prerequisiteFrame);
            hunter.player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(ArtifactContent.GUARDIAN_PENDANT.get()));
            assistanceOriginalMain=hunter.player.getMainHandItem().copy();
            assistanceOriginalOff=hunter.player.getOffhandItem().copy();
            assistanceOriginalPlayerStats=assistancePlayerStats();
            helperObserver=event->{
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
            var rows=hunter.player.getPersistentData().getList("hs_active_gate_npcs",Tag.TAG_COMPOUND);
            if(rows.size()<8)return false;
            if(raidBody!=null)return true;
            for(int i=0;i<rows.size();i++){
                var row=rows.getCompound(i);
                if(!row.hasUUID("id")||!row.hasUUID("profile")||!(dungeon.getEntity(row.getUUID("id")) instanceof HunterEntity body))return false;
                helper.assertTrue(nativeHelpers.contains(body),"Only the donor's observed actual helper spawn supplies raid bodies");
                var p=civic.data.getHunterProfile(row.getUUID("profile"));
                if(raidBody==null&&profiles.contains(p)&&"Fighter".equals(p.hunterClass)){raidBody=body;finderProfile=p;}
                // The fixture moves directly to the original boss room. Keep
                // these same native bodies loaded until their own combat move;
                // never recreate a helper after chunk unload or native removal.
                force(body.chunkPosition().x,body.chunkPosition().z);
                originalEntryChunks.add(body.chunkPosition().toLong());
                body.setInvulnerable(true); // Controlled helper survival, never boss state or damage.
            }
            helper.assertTrue(raidBody!=null,"A controlled naturally bounded S helper was selected by native matchmaking");
            helper.assertTrue(profiles.contains(finderProfile)&&"Fighter".equals(finderProfile.hunterClass),
                "The actual admitted controlled finder retains the original native Fighter class");
            helper.assertTrue(originalEntryChunks.size()<=4,"The native radius-bounded helper entry occupies at most four pinned chunks");
            helper.assertTrue(pausedHelpers.isEmpty(),"Original helper AI is captured once before fixture boss isolation");
            capturedHelperParty=hunter.player.getPersistentData().getUUID("hs_active_gate_party_id");
            helperAiPausedAt=home.getGameTime();
            for(var body:nativeHelpers)if(body!=raidBody){
                var profile=HunterPresenceManager.profileFor(civic.data,body);
                boolean controlled=profile!=null&&profiles.contains(profile);
                boolean canonical=profile!=null&&civic.data.getHunterProfile(profile.hunterId)==profile;
                boolean loaded=dungeon.getEntity(body.getUUID())==body;
                boolean uniqueRow=profile!=null&&exactHelperRow(rows,body.getUUID(),profile.hunterId);
                // Native public matchmaking also selects canonical population
                // profiles for class diversity. Only the winning finder above
                // must belong to the fixture-created profiles.
                boolean captured=profile!=null&&canonical&&loaded&&uniqueRow;
                if(!captured)new NativeFailureObservation("npc_original_helper_ai_capture",line->
                    org.slf4j.LoggerFactory.getLogger(NativeFailureObservation.class).info(line)).capture(()->{
                    var facts=new LinkedHashMap<String,Object>();
                    facts.put("elapsed_native_ticks",home.getGameTime()-startedTick);
                    facts.put("body",body.getStringUUID());facts.put("body_position",coordinates(body.position()));
                    facts.put("original_spawn_observed",nativeHelpers.contains(body));facts.put("same_loaded_original",loaded);
                    facts.put("body_alive",body.isAlive());facts.put("body_removed",body.isRemoved());facts.put("body_no_ai",body.isNoAi());
                    facts.put("profile_present",profile!=null);facts.put("profile_controlled",controlled);
                    facts.put("canonical_profile_same_reference",canonical);facts.put("unique_original_roster_row",uniqueRow);
                    facts.put("profile",profile==null?"none":profile.hunterId.toString());
                    facts.put("body_profile_tag",String.valueOf(body.getPersistentData().get("hs_profile_id")));
                    facts.put("body_party_owner_tag",String.valueOf(body.getPersistentData().get("hs_party_owner")));
                    facts.put("original_helper_count",nativeHelpers.size());facts.put("already_captured_count",pausedHelpers.size());
                    facts.put("roster_size",rows.size());
                    int bodyMatches=0,profileMatches=0;boolean matchingDead=false;
                    for(int i=0;i<Math.min(64,rows.size());i++){
                        var row=rows.getCompound(i);
                        if(profile!=null&&row.hasUUID("profile")&&profile.hunterId.equals(row.getUUID("profile")))profileMatches++;
                        if(row.hasUUID("id")&&body.getUUID().equals(row.getUUID("id"))){
                            bodyMatches++;matchingDead|=row.getBoolean("dead");
                            facts.put("body_row_profile",row.hasUUID("profile")?row.getUUID("profile").toString():"missing");
                        }
                    }
                    facts.put("roster_body_matches",bodyMatches);facts.put("roster_profile_matches",profileMatches);
                    facts.put("matching_body_row_dead",matchingDead);facts.put("roster_scan_complete",rows.size()<=64);
                    for(int i=0;i<Math.min(8,profiles.size());i++)facts.put("controlled_profile_"+i,profiles.get(i).hunterId.toString());
                    return facts;
                });
                helper.assertTrue(captured,
                    "Boss isolation captures only each exact original loaded native helper and its unique canonical profile row");
                pausedHelpers.put(body,new PausedHelper(body,body.getUUID(),profile,profile.hunterId,body.isNoAi(),controlled));
                body.setNoAi(true);
            }
            helper.assertTrue(pausedHelpers.size()==7,"The original eight-body party isolates exactly seven nonwinning helpers");
            for(int i=0;i<Math.min(8,rows.size());i++){
                var row=rows.getCompound(i);
                observeNativePartyProfile("admitted",i,rows.size(),civic.data.getHunterProfile(row.getUUID("profile")),
                    (HunterEntity)dungeon.getEntity(row.getUUID("id")));
            }
            admittedParty=NativeAegisDiscovery.npcParty(raidBody,instance.id());
            helper.assertTrue(admittedParty!=null
                    &&!instance.participants().contains(finderProfile.hunterId),
                "The exact helper is authorized through the actual player participant and native roster, without adding an NPC participant");
            captureCustodyDamageSources();
            revokedHelper=nativeHelpers.stream().filter(body->body!=raidBody).findFirst().orElseThrow();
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
        /** At most eight prepared and eight admitted profile observations.
         * Only existing fields and exact references are read; native selection
         * and the original acceptance checks do not depend on these logs. */
        void observeNativePartyProfile(String phase,int ordinal,int count,SocietyHunterProfile profile,HunterEntity body){
            new NativeFailureObservation("npc_native_party_"+phase+"_"+ordinal,line->LogUtils.getLogger().info(line)).capture(()->{
                var facts=new LinkedHashMap<String,Object>();
                facts.put("phase",phase);facts.put("ordinal",ordinal);facts.put("entry_limit",8);
                facts.put("entry_count",count);facts.put("entries_truncated",count>8);
                facts.put("elapsed_native_ticks",home.getGameTime()-startedTick);
                facts.put("profile",profile==null?"missing":java.util.Map.of(
                    "id",profile.hunterId.toString(),"name",String.valueOf(profile.name),
                    "class",String.valueOf(profile.hunterClass),"rank",String.valueOf(profile.rank),
                    "level",profile.level,"potential",profile.potential,"power",profile.power));
                int preparedIndex=-1;
                for(int i=0;i<Math.min(8,profiles.size());i++)if(profiles.get(i)==profile){preparedIndex=i;break;}
                facts.put("prepared_profile_index",preparedIndex);
                facts.put("profile_created_by_fixture",preparedIndex>=0);
                facts.put("canonical_profile_same_reference",profile!=null&&civic.data.getHunterProfile(profile.hunterId)==profile);
                facts.put("body",body==null?"none":java.util.Map.of("id",body.getStringUUID(),
                    "profile_tag",String.valueOf(body.getPersistentData().get("hs_profile_id")),
                    "original_native_spawn",nativeHelpers.contains(body),"same_loaded_original",dungeon.getEntity(body.getUUID())==body));
                return facts;
            });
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
            retired.setNoAi(false);
            helper.assertTrue(NativeAegisDiscovery.npcParty(retired,instance.id())!=null,
                "The lifetime negative control begins with another real native admitted body");
            retiredOriginalHelper=retired;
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
        static boolean exactHelperRow(ListTag rows,UUID body,UUID profile){
            if(rows.isEmpty()||rows.size()>64)return false;
            int bodyRows=0,profileRows=0;boolean exact=false;
            for(int i=0;i<rows.size();i++){
                var row=rows.getCompound(i);
                if(row.hasUUID("profile")&&profile.equals(row.getUUID("profile")))profileRows++;
                if(row.hasUUID("id")&&body.equals(row.getUUID("id"))){
                    bodyRows++;exact=!row.getBoolean("dead")&&row.hasUUID("profile")&&profile.equals(row.getUUID("profile"));
                }
            }
            return bodyRows==1&&profileRows==1&&exact;
        }
        void restoreOriginalHelperAi(){
            if(helperAiRestoredAt>=0)return;
            helper.assertTrue(stage==5&&realDeaths==1&&realDrops==1&&!boss.isAlive()&&!originalCore.isEmpty()
                    &&copiedDropDenied&&missingRosterDenied&&loadedGateContradictionDenied&&missingWitnessDenied
                    &&copiedBodyDenied&&discardedBodyWitnessDenied&&deadRosterDenied&&duplicateRosterDenied
                    &&missingParticipantDenied&&staleSessionDenied&&pausedHelpers.size()==7,
                "Original helper AI can resume only after attributed boss death and every original authority control");
            bossHelperIsolationConfirmed=pausedHelpers.values().stream()
                .filter(saved->saved.body().isAlive()&&!saved.body().isRemoved()).allMatch(saved->saved.body().isNoAi());
            helper.assertTrue(bossHelperIsolationConfirmed,"Surviving original nonwinning helpers stayed paused through original boss combat");
            var active=hunter.player.getPersistentData();
            var rows=active.getList("hs_active_gate_npcs",Tag.TAG_COMPOUND);
            boolean originalParty=active.getBoolean("hs_active_gate_entered")&&active.hasUUID("hs_active_gate")
                &&gate.getUUID().equals(active.getUUID("hs_active_gate"))&&active.hasUUID("hs_active_gate_party_id")
                &&capturedHelperParty.equals(active.getUUID("hs_active_gate_party_id"))
                &&capturedHelperParty.equals(admittedParty.party())&&instance.id().toString().equals(active.getString("slr_dungeon_instance"))
                &&hunter.player.level()==dungeon&&instance.participants().contains(hunter.player.getUUID());
            helperAiRestoredAt=home.getGameTime();
            for(var saved:pausedHelpers.values().stream().sorted(java.util.Comparator.comparing(value->value.bodyId().toString())).toList()){
                var body=saved.body();var tag=body.getPersistentData();
                boolean alive=body.isAlive()&&!body.isRemoved();
                boolean sameLoaded=body.level()==dungeon&&dungeon.getEntity(saved.bodyId())==body
                    &&saved.bodyId().equals(body.getUUID())&&nativeHelpers.contains(body);
                boolean canonical=HunterPresenceManager.profileFor(civic.data,body)==saved.profile()
                    &&saved.profileId().equals(saved.profile().hunterId)&&civic.data.getHunterProfile(saved.profileId())==saved.profile();
                boolean party=originalParty&&tag.getBoolean("hs_raid_helper")&&tag.hasUUID("hs_party_owner")
                    &&hunter.player.getUUID().equals(tag.getUUID("hs_party_owner"));
                boolean rowMatches=exactHelperRow(rows,saved.bodyId(),saved.profileId());
                boolean before=body.isNoAi();
                String result=!alive?"retired_original":!sameLoaded?"original_unavailable":
                    !canonical||!party||!rowMatches?"canonical_identity_changed":"restored_original_state";
                // Do not call admission or escrow here: synchronous negative
                // controls revoked other private witnesses permanently. Only
                // the same native object's previously captured AI flag returns.
                if(result.equals("restored_original_state"))body.setNoAi(saved.priorNoAi());
                var observed=new LinkedHashMap<String,Object>();
                observed.put("body",saved.bodyId().toString());observed.put("profile",saved.profileId().toString());
                observed.put("profile_created_by_fixture",saved.fixtureCreated());
                observed.put("prior_no_ai",saved.priorNoAi());observed.put("before_restore_no_ai",before);
                observed.put("after_restore_no_ai",body.isNoAi());observed.put("alive",alive);
                observed.put("same_loaded_original",sameLoaded);observed.put("canonical_profile",canonical);
                observed.put("original_party",party);observed.put("unique_original_roster_row",rowMatches);
                observed.put("result",result);helperAiRestoration.add(observed);
                LogUtils.getLogger().info("HG_NPC_ORIGINAL_HELPER_AI body={} profile={} prior_no_ai={} after_no_ai={} result={} elapsed_ticks={}",
                    saved.bodyId(),saved.profileId(),saved.priorNoAi(),body.isNoAi(),result,helperAiRestoredAt-startedTick);
            }
        }
        boolean moveWithinOriginalParty(Vec3 position)throws Exception{
            return moveWithinOriginalParty(position,true);
        }
        boolean moveObserverWithinOriginalParty(Vec3 position)throws Exception{
            return moveWithinOriginalParty(position,false);
        }
        private boolean moveWithinOriginalParty(Vec3 position,boolean carryHelper)throws Exception{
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
            long now=home.getGameTime();if(assistanceNavigationBusy(lastNavigationTick==now))return false;
            double step=Math.min(4,distance);
            Vec3 next=hunter.player.position().add(delta.scale(step/distance));
            var chunk=new ChunkPos(BlockPos.containing(next));releaseOldNavigationTickets(chunk.toLong());force(chunk.x,chunk.z);
            if(!assistanceNavigationReady(10,dungeon.areEntitiesLoaded(chunk.toLong()))||!assistanceNavigationReady(11,dungeon.isPositionEntityTicking(BlockPos.containing(next))))return false;
            super.move(next);
            // Keep this exact original body in the prepared footprint, so its
            // ordinary FollowOwnerGoal never jumps into an untracked section.
            // This is navigation only: no body recreation, AI privilege or
            // native transition-state override is used.
            if(carryHelper){
                raidBody.getNavigation().stop();raidBody.teleportTo(next.x,next.y,next.z);raidBody.setDeltaMovement(Vec3.ZERO);
            }else custodyObserverSteps++;
            lastNavigationTick=now;navigationSteps++;largestNavigationStep=Math.max(largestNavigationStep,step);
            return distance<=4;
        }
        @Override void force(int x,int z){
            super.force(x,z);peakFixtureTickets=Math.max(peakFixtureTickets,tickets.size());
        }
        /** Scheduling coverage follows only the same eight admitted objects.
         * This never creates or revives their private Aegis admission. */
        boolean originalHelperTicketSession(){
            if(stage!=5||afterPhase!=0||helperAiRestoredAt<stageTick||pausedHelpers.size()!=7
                    ||instance==null||admittedParty==null||capturedHelperParty==null
                    ||DungeonInstanceSavedData.get(server).getInstance(instance.id()).orElse(null)!=instance)return false;
            var active=hunter.player.getPersistentData();
            return admittedParty.player().equals(hunter.player.getUUID())&&admittedParty.instance().equals(instance.id())
                &&hunter.player.level()==dungeon&&instance.participants().contains(hunter.player.getUUID())
                &&active.getBoolean("hs_active_gate_entered")&&active.hasUUID("hs_active_gate")
                &&gate.getUUID().equals(active.getUUID("hs_active_gate"))&&active.hasUUID("hs_active_gate_party_id")
                &&capturedHelperParty.equals(active.getUUID("hs_active_gate_party_id"))
                &&capturedHelperParty.equals(admittedParty.party())
                &&instance.id().toString().equals(active.getString("slr_dungeon_instance"));
        }
        boolean originalHelperTicketEligible(HunterEntity body,UUID bodyId,SocietyHunterProfile profile,UUID profileId){
            if(!originalHelperTicketSession()||body==null||profile==null||!body.isAlive()||body.isRemoved()
                    ||body.level()!=dungeon||!bodyId.equals(body.getUUID())||!nativeHelpers.contains(body)
                    ||dungeon.getEntity(bodyId)!=body||!NativeEntityRegistration.contains(dungeon,body)
                    ||!profileId.equals(profile.hunterId)||civic.data.getHunterProfile(profileId)!=profile)return false;
            var tag=body.getPersistentData();var chunk=body.chunkPosition();
            return tag.getBoolean("hs_raid_helper")&&profileId.toString().equals(tag.getString("hs_profile_id"))
                &&tag.hasUUID("hs_party_owner")&&hunter.player.getUUID().equals(tag.getUUID("hs_party_owner"))
                &&exactHelperRow(hunter.player.getPersistentData().getList("hs_active_gate_npcs",Tag.TAG_COMPOUND),bodyId,profileId)
                &&dungeon.hasChunk(chunk.x,chunk.z)&&dungeon.areEntitiesLoaded(chunk.toLong());
        }
        Set<Long> currentOriginalHelperChunks(){
            var chunks=new java.util.HashSet<Long>();
            if(!originalHelperTicketSession())return chunks;
            if(originalHelperTicketEligible(raidBody,admittedParty.body(),finderProfile,admittedParty.finder()))
                chunks.add(raidBody.chunkPosition().toLong());
            for(var saved:pausedHelpers.values())
                if(originalHelperTicketEligible(saved.body(),saved.bodyId(),saved.profile(),saved.profileId()))
                    chunks.add(saved.body().chunkPosition().toLong());
            return chunks;
        }
        void maintainOriginalHelperChunks(){
            helperChunkMaintenanceTicks++;
            var chunks=currentOriginalHelperChunks();
            releaseOldNavigationTickets(hunter.player.chunkPosition().toLong(),chunks);
            for(long key:chunks){
                var chunk=new ChunkPos(key);
                helper.assertTrue(dungeon.hasChunk(chunk.x,chunk.z)&&dungeon.areEntitiesLoaded(key),
                    "Original helper scheduling pins only its already-loaded current chunk");
                boolean acquired=!tickets.containsKey(key);
                force(chunk.x,chunk.z);
                if(acquired)helperChunkAcquisitions++;
            }
            // The next ordinary native chunk update applies FORCED ticking;
            // do not drive a tick manager or claim synchronous readiness here.
        }
        void releaseOldNavigationTickets(long destination){
            releaseOldNavigationTickets(destination,currentOriginalHelperChunks());
        }
        void releaseOldNavigationTickets(long destination,Set<Long> helperChunks){
            var retained=new java.util.HashSet<Long>(originalEntryChunks);
            retained.add(destination);retained.add(hunter.player.chunkPosition().toLong());retained.add(raidBody.chunkPosition().toLong());
            retained.addAll(helperChunks);
            for(var entry:tickets.entrySet())if(entry.getValue())retained.add(entry.getKey());
            if(lair!=null)for(int x=lair.bounds().min().getX()>>4;x<=lair.bounds().max().getX()>>4;x++)
                for(int z=lair.bounds().min().getZ()>>4;z<=lair.bounds().max().getZ()>>4;z++)retained.add(ChunkPos.asLong(x,z));
            helper.assertTrue(retained.size()<=16,"The complete original entry, boss and next-move footprints fit the unchanged sixteen-ticket bound");
            for(long key:List.copyOf(tickets.keySet()))if(!retained.contains(key)&&!tickets.get(key)){
                var old=new ChunkPos(key);dungeon.setChunkForced(old.x,old.z,false);tickets.remove(key);navigationTicketsReleased++;
            }
        }
        /** Loaded physical room/corridor geometry belongs to this same native instance.
         * Native altars may stand in a connected passage beyond the boss room;
         * the original boss and the killing NPC must still remain in the lair. */
        boolean originalInstancePosition(BlockPos position){
            return instance.rooms().stream().anyMatch(room->room.bounds().contains(position))
                ||instance.carvedConnections().stream().anyMatch(bounds->bounds.contains(position));
        }
        Vec3 altarApproach(Entity altar,int altarIndex){
            var candidates=new ArrayList<Vec3>();
            int[] counts=new int[5];
            for(double height:new double[]{0,.75,1.5})for(var offset:List.of(
                    Vec3.ZERO,new Vec3(1.2,0,0),new Vec3(-1.2,0,0),new Vec3(0,0,1.2),new Vec3(0,0,-1.2),
                    new Vec3(1.2,0,1.2),new Vec3(-1.2,0,1.2),new Vec3(1.2,0,-1.2),new Vec3(-1.2,0,-1.2))){
                var position=altar.position().add(offset).add(0,height,0);
                var eyes=position.add(0,hunter.player.getEyeHeight(),0);
                if(!dungeon.hasChunkAt(BlockPos.containing(position))||!originalInstancePosition(BlockPos.containing(position))){counts[0]++;continue;}
                if(eyes.distanceToSqr(altar.getEyePosition())>9){counts[1]++;continue;}
                if(!dungeon.noCollision(hunter.player,hunter.player.getBoundingBox().move(position.subtract(hunter.player.position())))){counts[2]++;continue;}
                var sight=dungeon.clip(new net.minecraft.world.level.ClipContext(eyes,altar.getEyePosition(),
                    net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,hunter.player));
                if(sight.getType()!=net.minecraft.world.phys.HitResult.Type.MISS){counts[3]++;continue;}
                counts[4]++;candidates.add(position);
            }
            var selected=candidates.stream().min(java.util.Comparator.comparingDouble(position->position.distanceToSqr(hunter.player.position())))
                .orElse(null);
            if(selected==null){
                unavailableAltarObservations++;waitingForAltarGeometry=true;
                if(firstUnavailableAltarGeometry.isEmpty()){
                    var god=(DungeonMobEntity)boss;
                    var facts=new LinkedHashMap<String,Object>();
                    facts.put("elapsed_ticks",home.getGameTime()-startedTick);facts.put("combat_elapsed_ticks",home.getGameTime()-stageTick);
                    facts.put("instance",instance.id().toString());facts.put("npc_body",raidBody.getStringUUID());
                    facts.put("player",hunter.player.getStringUUID());facts.put("boss",boss.getStringUUID());facts.put("altar",altar.getStringUUID());
                    facts.put("altar_index",altarIndex);facts.put("altar_count",DivineAltars.altarCount(god));
                    facts.put("original_altar",DivineAltars.interaction(god,altarIndex)==altar);
                    facts.put("altar_loaded",dungeon.getEntity(altar.getUUID())==altar);facts.put("altar_removed",altar.isRemoved());
                    facts.put("npc_position",coordinates(raidBody.position()));facts.put("player_position",coordinates(hunter.player.position()));
                    facts.put("boss_position",coordinates(boss.position()));facts.put("altar_position",coordinates(altar.position()));
                    facts.put("npc_eye",coordinates(raidBody.getEyePosition()));facts.put("player_eye",coordinates(hunter.player.getEyePosition()));
                    facts.put("boss_eye",coordinates(boss.getEyePosition()));facts.put("altar_eye",coordinates(altar.getEyePosition()));
                    facts.put("npc_bounds",boxCoordinates(raidBody.getBoundingBox()));facts.put("player_bounds",boxCoordinates(hunter.player.getBoundingBox()));
                    facts.put("boss_bounds",boxCoordinates(boss.getBoundingBox()));facts.put("altar_bounds",boxCoordinates(altar.getBoundingBox()));
                    facts.put("player_pose",hunter.player.getPose().name());
                    facts.put("npc_eye_height",raidBody.getEyeHeight());facts.put("player_eye_height",hunter.player.getEyeHeight());
                    facts.put("lair_min",List.of(lair.bounds().min().getX(),lair.bounds().min().getY(),lair.bounds().min().getZ()));
                    facts.put("lair_max",List.of(lair.bounds().max().getX(),lair.bounds().max().getY(),lair.bounds().max().getZ()));
                    facts.put("boss_alive",boss.isAlive());facts.put("boss_no_ai",boss instanceof Mob mob&&mob.isNoAi());
                    facts.put("npc_body_loaded",dungeon.getEntity(raidBody.getUUID())==raidBody);
                    facts.put("altar_open",DivineAltars.isOpen(god));facts.put("native_window_ticks_left",DivineAltars.windowTicksLeft(god));
                    facts.put("candidates",java.util.Map.of("positions",27,"outside_room",counts[0],"outside_eye_reach",counts[1],
                        "player_collision",counts[2],"eye_ray_blocked",counts[3],"clear",counts[4]));
                    firstUnavailableAltarGeometry=java.util.Map.copyOf(facts);
                    LogUtils.getLogger().info("HG_NPC_FIRST_UNAVAILABLE_ALTAR_GEOMETRY {}",
                        new GsonBuilder().setPrettyPrinting().create().toJson(firstUnavailableAltarGeometry));
                }
                // Recheck original native altar geometry on a later ordinary tick,
                // without moving or striking until the original geometry
                // predicates pass. The original fight budgets still apply.
                return null;
            }
            if(waitingForAltarGeometry){
                waitingForAltarGeometry=false;altarGeometryRecoveries++;
                if(firstAltarGeometryRecovery<0){
                    firstAltarGeometryRecovery=home.getGameTime()-startedTick;
                    LogUtils.getLogger().info("HG_NPC_ALTAR_GEOMETRY_AVAILABLE observations={} recoveries={} elapsed_ticks={}",
                        unavailableAltarObservations,altarGeometryRecoveries,firstAltarGeometryRecovery);
                }
            }
            return selected;
        }
        record MeleeApproach(Vec3 npc,Vec3 player){}
        MeleeApproach npcMeleeApproach(){
            var candidates=new ArrayList<MeleeApproach>();
            int[] counts=new int[7];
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
                    candidates.add(new MeleeApproach(npc,player));
                }
            }
            var selected=candidates.stream().min(java.util.Comparator.comparingDouble(candidate->candidate.player().distanceToSqr(hunter.player.position())))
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
                        "player_outside_room",counts[5],"player_collision",counts[6],"candidate_pairs",0));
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
        /** Failure-only reads of the seven already captured objects. No native
         * profile/admission lookup, entity scan, or replacement is performed. */
        void originalHelperFailureFacts(LinkedHashMap<String,Object> facts){
            facts.put("captured_helper_count",pausedHelpers.size());
            int index=0;
            for(var saved:pausedHelpers.values().stream().sorted(java.util.Comparator.comparing(value->value.bodyId().toString())).limit(7).toList()){
                var body=saved.body();var target=body.getTarget();var tag=body.getPersistentData();
                var state=new LinkedHashMap<String,Object>();
                state.put("body",saved.bodyId().toString());state.put("profile",saved.profileId().toString());
                state.put("loaded",dungeon.getEntity(saved.bodyId())==body);state.put("same_uuid",saved.bodyId().equals(body.getUUID()));
                state.put("alive",body.isAlive());state.put("removed",String.valueOf(body.getRemovalReason()));
                state.put("no_ai",body.isNoAi());state.put("position",coordinates(body.position()));
                state.put("health",List.of(body.getHealth(),body.getMaxHealth()));
                facts.put("helper_"+index+"_body",state);
                var combat=new LinkedHashMap<String,Object>();
                combat.put("uuid",target==null?"none":target.getStringUUID());
                combat.put("type",target==null?"none":net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()).toString());
                combat.put("alive",target!=null&&target.isAlive());
                combat.put("position",target==null?List.of():coordinates(target.position()));
                combat.put("health",target==null?List.of():List.of(target.getHealth(),target.getMaxHealth()));
                combat.put("last_decision",tag.contains("hs_ai_last_decision",Tag.TAG_LONG)?tag.getLong("hs_ai_last_decision"):"missing");
                combat.put("global_ready",tag.contains("hs_ai_global_ready",Tag.TAG_LONG)?tag.getLong("hs_ai_global_ready"):"missing");
                facts.put("helper_"+index+"_target",combat);index++;
            }
        }
        void finderGeometryFailureFacts(LinkedHashMap<String,Object> facts,LivingEntity target){
            facts.put("target_distance_squared",target==null?"none":raidBody.distanceToSqr(target));
            facts.put("target_line_of_sight",target==null?"none":
                loadedCoreFootprint(new AABB(raidBody.getEyePosition(),target.getEyePosition()))
                    ?raidBody.hasLineOfSight(target):"unobserved_unloaded_or_wide");
            var path=raidBody.getNavigation().getPath();var end=path==null?null:path.getEndNode();
            facts.put("npc_path_end",end==null?List.of():List.of(end.x,end.y,end.z));
        }
        /** Passive reads of the exact original objects. No chunk load, ticket,
         * movement, AI, target, native clock or cooldown is changed. The first
         * and last Post snapshots prove actual native body-tick delivery. */
        java.util.Map<String,Object> nativeCombatTickState(Entity body){
            if(body==null)return java.util.Map.of();
            var chunk=body.chunkPosition();var row=new LinkedHashMap<String,Object>();
            row.put("body",body.getStringUUID());row.put("ticks",body.tickCount);
            row.put("home_tick",home.getGameTime());row.put("dungeon_tick",dungeon.getGameTime());
            row.put("position",coordinates(body.position()));row.put("chunk",List.of(chunk.x,chunk.z));
            row.put("entity_ticking",dungeon.isPositionEntityTicking(body.blockPosition()));
            row.put("entities_loaded",dungeon.areEntitiesLoaded(chunk.toLong()));
            row.put("forced",dungeon.getForcedChunks().contains(chunk.toLong()));
            row.put("fixture_ticket",tickets.containsKey(chunk.toLong()));
            row.put("inside_lair",lair!=null&&lair.bounds().contains(body.blockPosition()));
            return java.util.Map.copyOf(row);
        }
        void observeCombatTickDeadline(long now){
            new NativeFailureObservation("npc_original_boss_native_ticks",line->
                org.slf4j.LoggerFactory.getLogger(NativeFailureObservation.class).info(line)).capture(()->{
                    var facts=new LinkedHashMap<String,Object>();var tag=raidBody.getPersistentData();
                    facts.put("home_game_time",now);facts.put("dungeon_game_time",dungeon.getGameTime());
                    facts.put("actual_finder_post_ticks",combatNativePostTicks);
                    facts.put("first_finder_post",firstCombatPostTicks);facts.put("last_finder_post",lastCombatPostTicks);
                    facts.put("first_post_target",firstCombatPostTargetTicks);facts.put("last_post_target",lastCombatPostTargetTicks);
                    facts.put("deadline_finder",nativeCombatTickState(raidBody));
                    facts.put("deadline_target",nativeCombatTickState(raidBody.getTarget()));
                    facts.put("lair_min",List.of(lair.bounds().min().getX(),lair.bounds().min().getY(),lair.bounds().min().getZ()));
                    facts.put("lair_max",List.of(lair.bounds().max().getX(),lair.bounds().max().getY(),lair.bounds().max().getZ()));
                    facts.put("fixture_ticket_count",tickets.size());facts.put("tick_read_failure",combatTickReadFailure);
                    for(String key:List.of("hs_ai_last_decision","hs_ai_global_ready","hs_move_next_think",
                            "hs_move_next_attack","hs_move_attack_commit_until","hs_move_last_attack"))
                        facts.put(key,tag.contains(key,Tag.TAG_LONG)?tag.getLong(key):"missing");
                    String intent=tag.getString("hs_move_intent");
                    facts.put("hs_move_intent",intent.substring(0,Math.min(64,intent.length())));
                    return facts;
                });
        }
        void observeCombatDeadline(long now){
            observeCombatTickDeadline(now);
            new NativeFailureObservation("npc_original_boss_combat",line->
                org.slf4j.LoggerFactory.getLogger(NativeFailureObservation.class).info(line)).capture(()->{
                    var facts=new LinkedHashMap<String,Object>();var target=raidBody.getTarget();
                    facts.put("elapsed_native_ticks",now-stageTick);facts.put("total_elapsed_ticks",now-startedTick);
                    facts.put("npc_uuid",raidBody.getStringUUID());facts.put("npc_position",coordinates(raidBody.position()));
                    facts.put("npc_loaded",dungeon.getEntity(raidBody.getUUID())==raidBody);facts.put("npc_no_ai",raidBody.isNoAi());
                    facts.put("npc_health",List.of(raidBody.getHealth(),raidBody.getMaxHealth()));
                    facts.put("npc_navigation_done",raidBody.getNavigation().isDone());
                    facts.put("boss_uuid",boss.getStringUUID());facts.put("boss_health",List.of(boss.getHealth(),boss.getMaxHealth()));
                    facts.put("target_uuid",target==null?"none":target.getStringUUID());
                    facts.put("target_type",target==null?"none":net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()).toString());
                    facts.put("target_position",target==null?List.of():coordinates(target.position()));
                    facts.put("target_health",target==null?List.of():List.of(target.getHealth(),target.getMaxHealth()));
                    facts.put("ordinary_refusal_observed",ordinaryMeleeRefused);facts.put("controlled_attacks",attacks);
                    facts.put("altar_open",DivineAltars.isOpen((DungeonMobEntity)boss));
                    facts.put("altar_window_ticks",DivineAltars.windowTicksLeft((DungeonMobEntity)boss));
                    facts.put("native_hits",nativeHits);facts.put("altar_strikes",altarStrikes);
                    finderGeometryFailureFacts(facts,target);originalHelperFailureFacts(facts);return facts;
                });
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
        @Override void fight(long now)throws Exception{
            if(now-stageTick>=10_000)observeCombatDeadline(now);
            helper.assertTrue(now-stageTick<10_000&&attacks<400&&raidBody.isAlive(),"Real native NPC combat is finite: "+status());
            helper.assertTrue(originalGateUnloaded&&gateAbsent(),"The real NPC fight never reloads or force-loads its original remote gate");
            var god=(DungeonMobEntity)boss;
            if(!ordinaryMeleeRefused){
                if(!GodDominion.refuses(god,raidBody.damageSources().mobAttack(raidBody)))return;
                if(!approachForNpcMelee(true))return;
                helper.assertTrue(GodDominion.refuses(god,raidBody.damageSources().mobAttack(raidBody)),
                    "The actual native God protection is still closed at the original refused NPC attack");
                raidBody.doHurtTarget(boss);npcRefusals++;
                helper.assertTrue(boss.getHealth()==initialBossHealth&&nativeHits==0
                    &&dungeon.getGameRules().getBoolean(SlrGameRules.GOD_INVINCIBLE),
                    "The real native God protection refuses NPC melee; no divine licence or weapon exception is granted");
                ordinaryMeleeRefused=true;return;
            }
            if(!DivineAltars.isOpen(god)){
                if(now%2!=0)return;
                for(int i=0;i<DivineAltars.altarCount(god);i++){
                    var altar=DivineAltars.interaction(god,i);if(altar==null||altar.isRemoved())continue;
                    var approach=altarApproach(altar,i);
                    if(approach==null||!moveWithinOriginalParty(approach))return;
                    helper.assertTrue(hunter.player.canInteractWithEntity(altar,0)&&hunter.player.hasLineOfSight(altar),
                        "Every native altar strike comes from a real player in reach of the original interaction body");
                    hunter.player.attack(altar);altarStrikes++;return;
                }
                return;
            }
            if(lastAttack!=Long.MIN_VALUE&&now-lastAttack<20)return;
            if(!approachForNpcMelee(false))return;
            helper.assertTrue(!GodDominion.refuses(god,raidBody.damageSources().mobAttack(raidBody)),
                "The untouched native altar window permits this actual original NPC melee: open="+DivineAltars.isOpen(god)+" "+status());
            lastAttack=now;attacks++;raidBody.doHurtTarget(boss);
        }
        boolean observedMissingReturn,observedUncollectedCore;
        int custodyObserverSteps,custodyCollectionApproaches;
        int observerRetreatSearches,observerRetreatUnavailable,observerRetreatDeferred,observerRetreatMaxCandidates;
        final List<java.util.Map<String,Object>> observerRetreatMoves=new ArrayList<>();
        long custodyCombatTicks;
        int custodyDiagnosticSnapshots,custodyDiagnosticTargetRecords,custodyDiagnosticTargetChanges;
        int custodyDiagnosticHealthDecreases,custodyDiagnosticHealthIncreases;
        long custodyDiagnosticTicks,lastCustodyDiagnosticTick=Long.MIN_VALUE,lastCustodyDiagnosticSnapshot=Long.MIN_VALUE;
        double custodyDiagnosticObservedHealthLoss,custodyDiagnosticObservedHealthGain;
        float custodyDiagnosticPreviousHealth;
        LivingEntity custodyDiagnosticPreviousTarget;
        net.minecraft.world.level.pathfinder.Path custodyDiagnosticPreviousPath;
        boolean custodyDiagnosticInitialized,custodyDiagnosticReadFailure;
        java.lang.reflect.Field custodyTickListField;
        String custodyTickListReadFailure="none";
        record ObserverRetreat(Vec3 position,int column,int depth,int checked){}
        record CoreApproach(Vec3 npc,Vec3 observer){}
        /** Bounded copies of existing scalar tags. Never invokes a native
         * decision, authority lookup, profile initializer or power helper. */
        java.util.Map<String,Object> custodyStoredTags(CompoundTag tag,String... keys){
            var row=new LinkedHashMap<String,Object>();
            for(String key:keys){
                Object value="missing";
                if(tag.hasUUID(key))value=tag.getUUID(key).toString();
                else if(tag.get(key) instanceof net.minecraft.nbt.NumericTag number)value=number.getAsNumber();
                else if(tag.contains(key,Tag.TAG_STRING)){
                    String text=tag.getString(key);value=text.substring(0,Math.min(96,text.length()));
                    if(text.length()>96)row.put(key+"_truncated",true);
                }
                row.put(key,value);
            }
            return row;
        }
        java.util.Map<String,Object> custodyProfileState(SocietyHunterProfile profile){
            var row=new LinkedHashMap<String,Object>();
            row.put("profile",profile.hunterId.toString());row.put("canonical",civic.data.getHunterProfile(profile.hunterId)==profile);
            row.put("status",String.valueOf(profile.status));row.put("operational_state",String.valueOf(profile.operationalState));
            row.put("class",String.valueOf(profile.hunterClass));row.put("rank",String.valueOf(profile.rank));
            row.put("fatigue",profile.combatFatigue);row.put("aggression",profile.aggression);
            row.put("strategy",String.valueOf(profile.combatStrategy));row.put("personality",String.valueOf(profile.combatPersonality));
            return row;
        }
        void custodyCombatObservationFailed(String site,String reason){
            if(custodyCombatObservationFailure.equals("none")){
                String value=site+":"+reason;
                custodyCombatObservationFailure=value.substring(0,Math.min(96,value.length()));
            }
        }
        /** Fixed original source references only. No target collection, new
         * admission, native initializer or per-event logging is introduced. */
        void captureCustodyDamageSources(){
            if(custodyDamageSourcesCaptured)return;
            custodyDamageSourcesCaptured=true;
            try{
                if(raidBody==null||admittedParty==null||pausedHelpers.size()!=7
                        ||!nativeHelpers.contains(raidBody)||!admittedParty.body().equals(raidBody.getUUID())){
                    custodyCombatObservationFailed("capture","original_sources_unavailable");return;
                }
                var captured=new java.util.IdentityHashMap<HunterEntity,CustodyDamageTotals>();
                captured.put(raidBody,new CustodyDamageTotals(admittedParty.body()));
                for(var saved:pausedHelpers.values()){
                    if(!nativeHelpers.contains(saved.body())||!saved.bodyId().equals(saved.body().getUUID())
                            ||captured.put(saved.body(),new CustodyDamageTotals(saved.bodyId()))!=null){
                        custodyCombatObservationFailed("capture","original_source_identity_mismatch");return;
                    }
                }
                if(captured.size()!=8){custodyCombatObservationFailed("capture","original_source_count_mismatch");return;}
                custodyDamageTotals.putAll(captured);
            }catch(RuntimeException failure){custodyCombatObservationFailed("capture",failure.getClass().getName());}
        }
        /** Actual Post amounts, including overkill, are not HP differences.
         * Target scope is native nonboss bodies in this same dungeon; this
         * observation does not establish their instance/ancestry authority. */
        void observeCustodyHelperDamage(LivingDamageEvent.Post event){
            try{
                if(stage!=5||afterPhase!=0||realDeaths!=1||realDrops!=1||boss==null||boss.isAlive()
                        ||!(event.getEntity() instanceof DungeonMobEntity target)
                        ||target instanceof fr.saruki.slrdungeons.entity.boss.DungeonBossEntity
                        ||target==boss||target.getUUID().equals(boss.getUUID())||target.level()!=dungeon
                        ||!(event.getSource().getEntity() instanceof HunterEntity source))return;
                var totals=custodyDamageTotals.get(source);
                if(totals==null||source.level()!=dungeon)return;
                if(!totals.bodyId.equals(source.getUUID())){
                    custodyCombatObservationFailed("damage","original_source_uuid_changed");return;
                }
                long tick=home.getGameTime()-stageTick;
                if(tick<0||tick>4000)return;
                String type=net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()).toString();
                double amount=event.getNewDamage();boolean direct=event.getSource().getDirectEntity()==source;
                totals.events++;if(direct)totals.directEvents++;
                if(totals.firstTick<0)totals.firstTick=tick;
                totals.lastTick=tick;totals.lastTarget=target.getUUID();
                totals.lastTargetType=type.substring(0,Math.min(96,type.length()));totals.lastTargetTypeTruncated=type.length()>96;
                if(!Double.isFinite(amount)||amount<0){
                    totals.invalidAmounts++;custodyCombatObservationFailed("damage","invalid_post_amount");return;
                }
                if(amount>0){
                    totals.positiveEvents++;totals.positiveDamage+=amount;
                    if(direct){totals.directPositiveEvents++;totals.directPositiveDamage+=amount;}
                }
            }catch(RuntimeException failure){custodyCombatObservationFailed("damage",failure.getClass().getName());}
        }
        /** Existing snapshot cadence only; every new component is separately
         * bounded by the unchanged per-field payload and field-count caps. */
        void appendCustodyCombatFacts(LinkedHashMap<String,Object> facts,HunterEntity body,
                                      SocietyHunterProfile profile,boolean helperDetails){
            try{
                var tag=body.getPersistentData();var attack=body.getAttribute(Attributes.ATTACK_DAMAGE);
                double amount=attack==null?Double.NaN:attack.getValue();
                String skill=tag.getString("hs_ai_last_skill");
                facts.put("helper_combat_dispatch",java.util.Map.of("attack_damage",Double.isFinite(amount)?amount:"unobserved",
                    "native_skills_used",profile.combatSkillsUsed,"native_major_skills_used",profile.combatMajorSkillsUsed,
                    "last_skill",skill.substring(0,Math.min(96,skill.length())),"last_skill_truncated",skill.length()>96));
                if(!Double.isFinite(amount))custodyCombatObservationFailed("snapshot","attack_attribute_unavailable");
                facts.put("native_backline_clocks",custodyStoredTags(tag,"hs_move_last_backline_attack","hs_move_next_backline_attack"));
                if(helperDetails){
                    var target=body.getTarget();
                    double distance=target==null?-1:body.distanceToSqr(target);
                    var eye=body.getEyePosition();var targetEye=target==null?null:target.getEyePosition();
                    double sightDistance=targetEye==null?-1:eye.distanceTo(targetEye);
                    boolean withinNativeSight=target!=null&&body.level()==dungeon&&target.level()==dungeon
                        &&Double.isFinite(sightDistance)&&sightDistance<=128;
                    boolean loadedSight=withinNativeSight&&loadedCoreFootprint(new AABB(eye,targetEye));
                    facts.put("helper_target_geometry",java.util.Map.of("distance_squared",Double.isFinite(distance)?distance:"unobserved",
                        "eye_distance",Double.isFinite(sightDistance)?sightDistance:"unobserved",
                        "within_native_sight_range",withinNativeSight,"loaded_sight_footprint",loadedSight,
                        "line_of_sight",loadedSight?body.hasLineOfSight(target):"unobserved"));
                    var path=body.getNavigation().getPath();var next=path==null||path.isDone()?null:path.getNextNode();
                    var end=path==null?null:path.getEndNode();
                    facts.put("helper_native_path",java.util.Map.of("present",path!=null,"navigation_done",body.getNavigation().isDone(),
                        "node_count",path==null?-1:path.getNodeCount(),"next_node_index",path==null?-1:path.getNextNodeIndex(),
                        "can_reach",path!=null&&path.canReach(),"next_node",next==null?List.of():List.of(next.x,next.y,next.z),
                        "end_node",end==null?List.of():List.of(end.x,end.y,end.z)));
                    var powers=((com.huntersandgates.society.NativeGrowthCarrier)(Object)profile).hg$getPowers();
                    facts.put("helper_power_state",powers==null?java.util.Map.of("present",false):java.util.Map.of("present",true,
                        "family",powers.familyId().substring(0,Math.min(96,powers.familyId().length())),"family_truncated",powers.familyId().length()>96,
                        "global_ready_at",powers.globalReadyAt(),"cooldown_count",powers.readyAt().size(),"deadline_limit",4));
                    if(powers!=null){
                        int index=0;
                        for(var entry:powers.readyAt().entrySet().stream().sorted(java.util.Map.Entry.comparingByKey()).limit(4).toList()){
                            String id=entry.getKey();
                            facts.put("helper_power_deadline_"+index++,java.util.Map.of("ability",id.substring(0,Math.min(96,id.length())),
                                "ability_truncated",id.length()>96,"ready_at",entry.getValue()));
                        }
                    }
                }
            }catch(RuntimeException failure){custodyCombatObservationFailed("snapshot",failure.getClass().getName());}
            var totals=custodyDamageTotals.get(body);
            facts.put("custody_damage_totals",totals==null?java.util.Map.of("observed_source",false):java.util.Map.of(
                "events",totals.events,"positive_events",totals.positiveEvents,"positive_damage",totals.positiveDamage,
                "direct_events",totals.directEvents,"direct_positive_events",totals.directPositiveEvents,
                "direct_positive_damage",totals.directPositiveDamage,"invalid_amounts",totals.invalidAmounts,
                "first_custody_tick",totals.firstTick,"last_custody_tick",totals.lastTick));
            facts.put("custody_damage_last_target",totals==null?java.util.Map.of():java.util.Map.of(
                "target",totals.lastTarget==null?"none":totals.lastTarget.toString(),"type",totals.lastTargetType,"type_truncated",totals.lastTargetTypeTruncated));
            facts.put("custody_combat_observation",java.util.Map.of("sources",custodyDamageTotals.size(),"source_limit",8,
                "source",totals==null?"unobserved":totals.bodyId.toString(),"target_scope","same_dungeon_native_nonboss",
                "failure",custodyCombatObservationFailure));
        }
        /** The native EntityTickList predicate is numeric-ID membership. Keep
         * that observation distinct from exact native registration and latch
         * read failures as unknown; this reflection never changes the list. */
        Object custodyTickListContainsId(Entity body){
            if(!custodyTickListReadFailure.equals("none"))return "unobserved";
            try{
                if(custodyTickListField==null){
                    custodyTickListField=ServerLevel.class.getDeclaredField("entityTickList");
                    custodyTickListField.setAccessible(true);
                }
                return ((net.minecraft.world.level.entity.EntityTickList)custodyTickListField.get(dungeon)).contains(body);
            }catch(ReflectiveOperationException|RuntimeException failure){
                custodyTickListReadFailure=failure.getClass().getName();return "unobserved";
            }
        }
        Object custodyEntityFrozen(Entity body){
            var manager=dungeon.tickRateManager();
            // Native isEntityFrozen short-circuits while running. During a
            // freeze, never walk an unbounded indirect passenger tree here.
            return manager.runsNormally()||body.getPassengers().isEmpty()
                ?manager.isEntityFrozen(body):"unobserved_passenger_tree";
        }
        java.util.Map<String,Object> custodyDispatchState(Entity body){
            var row=new LinkedHashMap<String,Object>();
            row.put("same_level",body.level()==dungeon);row.put("registered_exact_body",NativeEntityRegistration.contains(dungeon,body));
            row.put("tick_list_contains_id",custodyTickListContainsId(body));
            row.put("distance_entity_ticking",dungeon.getChunkSource().chunkMap.getDistanceManager().inEntityTickingRange(body.chunkPosition().toLong()));
            row.put("entity_frozen",custodyEntityFrozen(body));
            row.put("global_frozen",dungeon.tickRateManager().isFrozen());row.put("runs_normally",dungeon.tickRateManager().runsNormally());
            row.put("part_entity",body instanceof net.neoforged.neoforge.entity.PartEntity);
            row.put("tick_list_read_failure",custodyTickListReadFailure);return row;
        }
        java.util.Map<String,Object> custodyRideState(Entity body){
            var row=new LinkedHashMap<String,Object>();var vehicle=body.getVehicle();
            row.put("passenger",body.isPassenger());row.put("vehicle",body.isVehicle());row.put("passenger_count",body.getPassengers().size());
            row.put("vehicle_id",vehicle==null?"none":vehicle.getStringUUID());
            if(vehicle!=null){
                row.put("vehicle_removed",vehicle.isRemoved());row.put("vehicle_same_level",vehicle.level()==dungeon);
                row.put("vehicle_has_passenger",vehicle.hasPassenger(body));row.put("vehicle_ticks",vehicle.tickCount);
                row.put("vehicle_chunk",List.of(vehicle.chunkPosition().x,vehicle.chunkPosition().z));
                row.put("vehicle_tick_list_contains_id",custodyTickListContainsId(vehicle));
                row.put("vehicle_distance_entity_ticking",dungeon.getChunkSource().chunkMap.getDistanceManager().inEntityTickingRange(vehicle.chunkPosition().toLong()));
                row.put("vehicle_frozen",custodyEntityFrozen(vehicle));
            }
            return row;
        }
        /** Same existing <=22 custody snapshots, at most16 ticket coordinates;
         * every call below reads an existing object or loaded scheduler state. */
        void observeCustodyGeometry(int snapshot){
            new NativeFailureObservation("npc_custody_geometry_"+snapshot,line->LogUtils.getLogger().info(line)).capture(()->{
                var facts=new LinkedHashMap<String,Object>();
                facts.put("snapshot",snapshot);facts.put("snapshot_limit",22);facts.put("custody_elapsed_ticks",home.getGameTime()-stageTick);
                facts.put("instance",instance.id().toString());
                facts.put("lair_min",List.of(lair.bounds().min().getX(),lair.bounds().min().getY(),lair.bounds().min().getZ()));
                facts.put("lair_max",List.of(lair.bounds().max().getX(),lair.bounds().max().getY(),lair.bounds().max().getZ()));
                facts.put("ticket_limit",16);facts.put("fixture_ticket_count",tickets.size());facts.put("fixture_tickets_truncated",tickets.size()>16);
                facts.put("helper_chunk_maintenance_ticks",helperChunkMaintenanceTicks);
                facts.put("helper_chunk_acquisitions",helperChunkAcquisitions);
                facts.put("eligible_original_helper_chunks",currentOriginalHelperChunks().stream().sorted()
                    .map(key->List.of(ChunkPos.getX(key),ChunkPos.getZ(key))).toList());
                var held=tickets.entrySet().stream().sorted(java.util.Map.Entry.comparingByKey()).limit(16).toList();
                facts.put("fixture_ticket_chunks",held.stream().map(entry->List.of(ChunkPos.getX(entry.getKey()),ChunkPos.getZ(entry.getKey()))).toList());
                facts.put("fixture_ticket_prior_forced",held.stream().map(java.util.Map.Entry::getValue).toList());
                facts.put("fixture_ticket_currently_forced",held.stream().map(entry->dungeon.getForcedChunks().contains(entry.getKey())).toList());
                facts.put("entry_chunk_count",originalEntryChunks.size());facts.put("entry_chunks_truncated",originalEntryChunks.size()>16);
                facts.put("entry_chunks",originalEntryChunks.stream().sorted().limit(16).map(key->List.of(ChunkPos.getX(key),ChunkPos.getZ(key))).toList());
                facts.put("player_native_ticks",nativeCombatTickState(hunter.player));facts.put("finder_dispatch",custodyDispatchState(raidBody));
                facts.put("core_native_ticks",nativeCombatTickState(observedCoreDrop));
                facts.put("gate",java.util.Map.of("body",gate.getStringUUID(),"dimension",gate.level().dimension().location().toString(),
                    "chunk",List.of(gate.chunkPosition().x,gate.chunkPosition().z),"original_unloaded",originalGateUnloaded));
                return facts;
            });
        }
        void observeCustodyHelpers(int snapshot){
            observeCustodyGeometry(snapshot);
            int index=0;
            for(var saved:pausedHelpers.values().stream().sorted(java.util.Comparator.comparing(value->value.bodyId().toString())).limit(7).toList()){
                new NativeFailureObservation("npc_custody_"+snapshot+"_helper_"+index++,line->LogUtils.getLogger().info(line)).capture(()->{
                    var facts=new LinkedHashMap<String,Object>();var body=saved.body();var target=body.getTarget();
                    facts.put("snapshot",snapshot);facts.put("helper_limit",7);facts.put("body",saved.bodyId().toString());
                    facts.put("native_ticks",body.tickCount);facts.put("loaded",dungeon.getEntity(saved.bodyId())==body);
                    facts.put("alive",body.isAlive());facts.put("removed",String.valueOf(body.getRemovalReason()));
                    facts.put("no_ai",body.isNoAi());facts.put("position",coordinates(body.position()));
                    facts.put("body_dimension",body.level().dimension().location().toString());
                    facts.put("native_tick_state",nativeCombatTickState(body));facts.put("tick_dispatch",custodyDispatchState(body));
                    facts.put("current_chunk_retention_eligible",originalHelperTicketEligible(body,saved.bodyId(),saved.profile(),saved.profileId()));
                    facts.put("ride_state",custodyRideState(body));
                    facts.put("health",List.of(body.getHealth(),body.getMaxHealth()));facts.put("profile",custodyProfileState(saved.profile()));
                    facts.put("stored_ai",custodyStoredTags(body.getPersistentData(),"hs_ai_fatigue","hs_ai_last_decision",
                        "hs_ai_global_ready","hs_move_intent","hs_move_last_attack"));
                    facts.put("target",target==null?"none":target.getStringUUID());
                    facts.put("target_type",target==null?"none":net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()).toString());
                    facts.put("target_position",target==null?List.of():coordinates(target.position()));
                    facts.put("target_health",target==null?List.of():List.of(target.getHealth(),target.getMaxHealth()));
                    appendCustodyCombatFacts(facts,body,saved.profile(),true);
                    return facts;
                });
            }
        }
        /** At most 22 passive snapshots: first, every 200 original custody
         * ticks, and the existing deadline. Target changes have a separate
         * sixteen-record cap. Health differences are observations, not damage
         * attribution. Nothing here changes native combat or acceptance. */
        void observeCustodyCombat(long now){
            if(lastCustodyDiagnosticTick==now)return;
            lastCustodyDiagnosticTick=now;
            try{
                long elapsed=now-stageTick;var target=raidBody.getTarget();custodyDiagnosticTicks++;
                float health=target==null?0:target.getHealth();
                if(custodyDiagnosticInitialized&&target==custodyDiagnosticPreviousTarget&&target!=null){
                    if(health<custodyDiagnosticPreviousHealth){custodyDiagnosticHealthDecreases++;custodyDiagnosticObservedHealthLoss+=custodyDiagnosticPreviousHealth-health;}
                    if(health>custodyDiagnosticPreviousHealth){custodyDiagnosticHealthIncreases++;custodyDiagnosticObservedHealthGain+=health-custodyDiagnosticPreviousHealth;}
                }
                boolean changed=custodyDiagnosticInitialized&&target!=custodyDiagnosticPreviousTarget;
                if(changed)custodyDiagnosticTargetChanges++;
                if((!custodyDiagnosticInitialized||changed)&&custodyDiagnosticTargetRecords<16){
                    int record=++custodyDiagnosticTargetRecords;
                    new NativeFailureObservation("npc_custody_target_"+record,line->LogUtils.getLogger().info(line)).capture(()->{
                        var facts=new LinkedHashMap<String,Object>();facts.put("record",record);facts.put("record_limit",16);
                        facts.put("transition",custodyDiagnosticInitialized?"actual_reference_change":"first_observation");
                        facts.put("custody_elapsed_ticks",elapsed);facts.put("dungeon_game_time",dungeon.getGameTime());
                        facts.put("previous",custodyDiagnosticPreviousTarget==null?"none":custodyDiagnosticPreviousTarget.getStringUUID());
                        facts.put("previous_health_at_prior_tick",custodyDiagnosticPreviousHealth);
                        facts.put("current",target==null?"none":target.getStringUUID());facts.put("current_health",health);
                        facts.put("current_type",target==null?"none":net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()).toString());
                        return facts;
                    });
                }
                custodyDiagnosticInitialized=true;custodyDiagnosticPreviousTarget=target;custodyDiagnosticPreviousHealth=health;
                if(custodyDiagnosticSnapshots>=22||lastCustodyDiagnosticSnapshot==now
                        ||custodyDiagnosticSnapshots>0&&elapsed%200!=0&&elapsed<4000)return;
                int snapshot=++custodyDiagnosticSnapshots;lastCustodyDiagnosticSnapshot=now;
                var path=raidBody.getNavigation().getPath();boolean samePath=path==custodyDiagnosticPreviousPath;
                new NativeFailureObservation("npc_original_custody_snapshot_"+snapshot,line->LogUtils.getLogger().info(line)).capture(()->{
                    var facts=new LinkedHashMap<String,Object>();var tag=raidBody.getPersistentData();
                    facts.put("snapshot",snapshot);facts.put("snapshot_limit",22);facts.put("period_ticks",200);facts.put("scalar_string_limit",96);
                    facts.put("custody_elapsed_ticks",elapsed);facts.put("total_elapsed_ticks",now-startedTick);
                    facts.put("home_game_time",now);facts.put("dungeon_game_time",dungeon.getGameTime());
                    facts.put("captured_admission",java.util.Map.of("body",admittedParty.body().toString(),"finder",admittedParty.finder().toString(),
                        "player",admittedParty.player().toString(),"party",admittedParty.party().toString(),"instance",admittedParty.instance().toString()));
                    var active=hunter.player.getPersistentData();var rows=active.getList("hs_active_gate_npcs",Tag.TAG_COMPOUND);
                    facts.put("original_identity",java.util.Map.of("same_captured_body_uuid",admittedParty.body().equals(raidBody.getUUID()),
                        "observed_original_body",nativeHelpers.contains(raidBody),"original_profile",admittedParty.finder().equals(finderProfile.hunterId),
                        "player",hunter.player.getStringUUID(),"roster_rows",rows.size(),"unique_original_row",rows.size()<=64&&exactHelperRow(rows,raidBody.getUUID(),finderProfile.hunterId)));
                    facts.put("stored_active_party",custodyStoredTags(active,"hs_active_gate_party_id","slr_dungeon_instance","hs_active_gate","hs_active_gate_entered"));
                    facts.put("npc_native_ticks",nativeCombatTickState(raidBody));facts.put("npc_no_ai",raidBody.isNoAi());
                    facts.put("npc_health",List.of(raidBody.getHealth(),raidBody.getMaxHealth()));facts.put("npc_velocity",coordinates(raidBody.getDeltaMovement()));
                    facts.put("npc_bounds",boxCoordinates(raidBody.getBoundingBox()));facts.put("npc_dimensions",List.of(raidBody.getBbWidth(),raidBody.getBbHeight(),raidBody.getEyeHeight()));
                    facts.put("npc_profile",custodyProfileState(finderProfile));
                    facts.put("stored_native_ai",custodyStoredTags(tag,"hs_ai_fatigue","hs_ai_initialized","hs_ai_last_decision","hs_ai_global_ready","hs_ai_combat_started"));
                    facts.put("stored_native_skill",custodyStoredTags(tag,"hs_ai_last_skill","hs_ai_personality","hs_ai_strategy"));
                    var carrier=(com.huntersandgates.society.NativeGrowthCarrier)(Object)finderProfile;var powers=carrier.hg$getPowers();
                    facts.put("stored_power_state",powers==null?java.util.Map.of("present",false):java.util.Map.of("present",true,
                        "profile",powers.hunterId().toString(),"family",powers.familyId(),"global_ready_at",powers.globalReadyAt(),
                        "earned_mastery",powers.earnedMastery().name(),"portfolio_families",powers.portfolio().families().size(),
                        "cooldown_count",powers.readyAt().size(),"observed_cooldown_limit",4));
                    var deadlines=new LinkedHashMap<String,Long>();
                    if(powers!=null)powers.readyAt().entrySet().stream().sorted(java.util.Map.Entry.comparingByKey()).limit(4)
                        .forEach(entry->deadlines.put(entry.getKey(),entry.getValue()));
                    facts.put("stored_power_deadlines",deadlines);
                    facts.put("stored_movement_clocks",custodyStoredTags(tag,"hs_move_next_think","hs_move_next_attack","hs_move_last_attack","hs_move_attack_commit_until","hs_move_last_fatigue"));
                    facts.put("stored_movement_destination",custodyStoredTags(tag,"hs_move_intent","hs_move_target","hs_move_intent_until","hs_move_last_command","hs_move_dest_x","hs_move_dest_y","hs_move_dest_z"));
                    facts.put("stored_attack_check",custodyStoredTags(tag,"hs_move_pending_attack_check","hs_move_pending_attack_hp","hs_move_pending_attack_frontal"));
                    facts.put("stored_reasoning",custodyStoredTags(tag,"hs_reason_last_opening_score","hs_reason_last_opening","hs_reason_target","hs_reason_successful_attacks","hs_reason_missed_attacks","hs_reason_frontal_failures"));
                    var pathFacts=new LinkedHashMap<String,Object>();pathFacts.put("present",path!=null);pathFacts.put("navigation_done",raidBody.getNavigation().isDone());
                    pathFacts.put("reference_identity_hash",path==null?0:System.identityHashCode(path));
                    pathFacts.put("same_reference_as_prior_snapshot",snapshot==1?"unobserved":samePath);
                    pathFacts.put("node_count",path==null?-1:path.getNodeCount());pathFacts.put("next_node_index",path==null?-1:path.getNextNodeIndex());
                    pathFacts.put("can_reach",path!=null&&path.canReach());
                    var next=path==null||path.isDone()?null:path.getNextNode();var end=path==null?null:path.getEndNode();
                    pathFacts.put("next_node",next==null?List.of():List.of(next.x,next.y,next.z));
                    pathFacts.put("end_node",end==null?List.of():List.of(end.x,end.y,end.z));
                    pathFacts.put("target",path==null?List.of():List.of(path.getTarget().getX(),path.getTarget().getY(),path.getTarget().getZ()));facts.put("native_path",pathFacts);
                    facts.put("target_native_ticks",nativeCombatTickState(target));facts.put("target_uuid",target==null?"none":target.getStringUUID());
                    facts.put("target_type",target==null?"none":net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()).toString());
                    facts.put("target_alive",target!=null&&target.isAlive());facts.put("target_health",target==null?List.of():List.of(target.getHealth(),target.getMaxHealth()));
                    facts.put("target_velocity",target==null?List.of():coordinates(target.getDeltaMovement()));
                    facts.put("target_native_state",target instanceof DungeonMobEntity mob?String.valueOf(mob.state()):"not_dungeon_mob");
                    facts.put("target_bounds",target==null?List.of():boxCoordinates(target.getBoundingBox()));
                    facts.put("target_dimensions",target==null?List.of():List.of(target.getBbWidth(),target.getBbHeight(),target.getEyeHeight()));
                    facts.put("target_current_enemy",target instanceof Mob mob&&mob.getTarget()!=null?mob.getTarget().getStringUUID():"none");
                    facts.put("target_provenance",target==null?java.util.Map.of():custodyStoredTags(target.getPersistentData(),
                        "slr_dungeon_instance","slr_dungeon_encounter","slr_dungeon_marker","slr_dungeon_pending_track","slrdungeons_ability_add"));
                    boolean loadedSight=target!=null&&target.level()==dungeon&&loadedCoreFootprint(new AABB(raidBody.getEyePosition(),target.getEyePosition()));
                    facts.put("target_geometry",java.util.Map.of("distance_squared",target==null?-1:raidBody.distanceToSqr(target),
                        "basic_reach_from_native_widths",target==null?-1:1.25+.5*raidBody.getBbWidth()+.5*target.getBbWidth(),
                        "loaded_sight_footprint",loadedSight,"line_of_sight",loadedSight?raidBody.hasLineOfSight(target):"unobserved"));
                    facts.put("observed_health_changes",java.util.Map.of("ticks",custodyDiagnosticTicks,"target_changes",custodyDiagnosticTargetChanges,
                        "target_records",custodyDiagnosticTargetRecords,"target_record_limit",16,"health_decrease_observations",custodyDiagnosticHealthDecreases,
                        "health_increase_observations",custodyDiagnosticHealthIncreases,"health_decreases",custodyDiagnosticObservedHealthLoss,"health_increases",custodyDiagnosticObservedHealthGain));
                    appendCustodyCombatFacts(facts,raidBody,finderProfile,false);
                    return facts;
                });
                custodyDiagnosticPreviousPath=path;observeCustodyHelpers(snapshot);
            }catch(RuntimeException failure){
                if(custodyDiagnosticReadFailure)return;custodyDiagnosticReadFailure=true;
                new NativeFailureObservation("npc_custody_diagnostic_read",line->LogUtils.getLogger().info(line))
                    .capture(()->java.util.Map.of("observation_read_failure",failure.getClass().getName()));
            }
        }
        boolean liveOriginalCoreForObserver(ItemEntity drop){
            return drop==observedCoreDrop&&originalDrop!=null&&originalDrop.equals(drop.getUUID())
                &&originalDrops.stream().anyMatch(original->original==drop)&&drop.level()==dungeon
                &&drop.isAlive()&&!drop.isRemoved()&&dungeon.getEntity(originalDrop)==drop
                &&ItemStack.matches(originalCore,drop.getItem())&&drop.getItem().getCount()==1
                &&raidBody.isAlive()&&!raidBody.isRemoved()&&raidBody.level()==dungeon
                &&dungeon.getEntity(raidBody.getUUID())==raidBody&&nativeHelpers.contains(raidBody)
                &&hunter.player.isAlive()&&!hunter.player.isRemoved()&&hunter.player.serverLevel()==dungeon
                &&admittedParty.body().equals(raidBody.getUUID())&&admittedParty.player().equals(hunter.player.getUUID())
                &&admittedParty.finder().equals(finderProfile.hunterId)&&admittedParty.instance().equals(instance.id())
                &&admittedParty.equals(NativeAegisDiscovery.npcParty(raidBody,instance.id()));
        }
        /** Independent observer search: eight columns and fourteen floor levels,
         * never the NPC's thirty-nine pickup slots or an item-physics control. */
        ObserverRetreat coreObserverRetreat(ItemEntity drop){
            Vec3 selected=null;int column=-1,depth=-1,checked=0;
            double closest=Double.POSITIVE_INFINITY;
            int top=BlockPos.containing(drop.position()).getY();
            for(int index=0;index<CORE_OBSERVER_COLUMNS.size();index++)for(int down=0;down<14;down++){
                checked++;var offset=CORE_OBSERVER_COLUMNS.get(index);
                var position=new Vec3(drop.getX()+offset.x,top-down,drop.getZ()+offset.z);
                double distance=hunter.player.position().distanceToSqr(position);
                if(distance>16||!lair.bounds().contains(BlockPos.containing(position))
                        ||!supportedCorePosition(hunter.player,position))continue;
                var box=hunter.player.getBoundingBox().move(position.subtract(hunter.player.position()));
                if(raidBody.getBoundingBox().intersects(box)||!outsideCorePickup(box,drop.getBoundingBox())
                        ||!outsideCorePickupColumn(box,drop.getBoundingBox()))continue;
                if(distance<closest){selected=position;closest=distance;column=index;depth=down;}
            }
            return new ObserverRetreat(selected,column,depth,checked);
        }
        java.util.Map<String,Object> observerNpcState(){
            var target=raidBody.getTarget();var path=raidBody.getNavigation().getPath();var row=new LinkedHashMap<String,Object>();
            row.put("position",coordinates(raidBody.position()));row.put("velocity",coordinates(raidBody.getDeltaMovement()));
            row.put("bounds",boxCoordinates(raidBody.getBoundingBox()));
            row.put("target",target==null?"none":target.getStringUUID());row.put("target_alive",target!=null&&target.isAlive());
            row.put("no_ai",raidBody.isNoAi());row.put("health",raidBody.getHealth());
            row.put("path_node_count",path==null?-1:path.getNodeCount());row.put("path_next_node",path==null?-1:path.getNextNodeIndex());
            row.put("path_target",path==null?List.of():List.of(path.getTarget().getX(),path.getTarget().getY(),path.getTarget().getZ()));
            return java.util.Map.copyOf(row);
        }
        java.util.Map<String,Object> observerCoreState(ItemEntity drop){
            var row=new LinkedHashMap<String,Object>();
            row.put("position",coordinates(drop.position()));row.put("velocity",coordinates(drop.getDeltaMovement()));
            row.put("bounds",boxCoordinates(drop.getBoundingBox()));
            row.put("age",drop.getAge());row.put("ticks",drop.tickCount);
            row.put("pickup_delay",(int)drop.saveWithoutId(new CompoundTag()).getShort("PickupDelay"));
            row.put("count",drop.getItem().getCount());row.put("stack_matches_original",ItemStack.matches(originalCore,drop.getItem()));
            return java.util.Map.copyOf(row);
        }
        static boolean nativePlayerAttackOnStack(){
            return StackWalker.getInstance().walk(frames->frames.anyMatch(frame->
                frame.getClassName().equals(Player.class.getName())&&frame.getMethodName().equals("attack")));
        }
        java.util.Map<String,Object> assistancePlayerStats(){
            var state=hunter.state();
            return java.util.Map.of("level",state.Level,"strength",state.Strength,"vitality",state.Vitality,
                "intelligence",state.Intelligence,"speed",state.Speed,"perception",state.perception);
        }
        java.util.Map<String,Object> assistancePlayerState(){
            var player=hunter.player;var state=new LinkedHashMap<String,Object>();
            state.put("position",coordinates(player.position()));state.put("eye",coordinates(player.getEyePosition()));
            state.put("bounds",boxCoordinates(player.getBoundingBox()));state.put("velocity",coordinates(player.getDeltaMovement()));
            state.put("attack_damage",player.getAttributeValue(Attributes.ATTACK_DAMAGE));
            state.put("attack_speed",player.getAttributeValue(Attributes.ATTACK_SPEED));
            state.put("entity_range",player.entityInteractionRange());
            state.put("attack_scale",player.getAttackStrengthScale(.5F));state.put("attack_delay",player.getCurrentItemAttackStrengthDelay());
            state.put("primary_stats",assistancePlayerStats());return java.util.Map.copyOf(state);
        }
        static java.util.Map<String,Object> assistanceTargetState(LivingEntity target){
            var state=new LinkedHashMap<String,Object>();
            state.put("position",coordinates(target.position()));state.put("bounds",boxCoordinates(target.getBoundingBox()));
            state.put("velocity",coordinates(target.getDeltaMovement()));state.put("health",target.getHealth());
            state.put("max_health",target.getMaxHealth());state.put("alive",target.isAlive());
            state.put("removed",target.isRemoved());state.put("ticks",target.tickCount);return java.util.Map.copyOf(state);
        }
        boolean assistanceHeldOriginals(){
            return ItemStack.matches(assistanceOriginalMain,hunter.player.getMainHandItem())
                &&ItemStack.matches(assistanceOriginalOff,hunter.player.getOffhandItem());
        }
        static boolean absentOrNativeFalse(CompoundTag tag,String key){
            return !tag.contains(key)||tag.contains(key,Tag.TAG_BYTE)&&tag.getByte(key)==0;
        }
        static CompoundTag assistanceOriginTags(LivingEntity body){
            var original=body.getPersistentData();var copy=new CompoundTag();
            for(String key:CORE_ORIGIN_TAGS)if(original.contains(key))copy.put(key,original.get(key).copy());
            return copy;
        }
        static String entityType(Entity body){return net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(body.getType()).toString();}
        boolean abilityOriginsHealthy(){
            return !abilityOriginOverflow&&abilityOriginFault.equals("none")&&abilitySpawnScope!=null&&!abilitySpawnScope.failed()
                &&abilityCompletedCalls==abilityCalls.size();
        }
        void abilityFault(String reason){if(abilityOriginFault.equals("none"))abilityOriginFault=reason;}
        boolean sameRootIdentity(AbilityRoot root){
            if(root.instance()!=instance||DungeonInstanceSavedData.get(server).getInstance(instance.id()).orElse(null)!=instance
                    ||root.body().getType()!=root.type()||!root.id().equals(root.body().getUUID())
                    ||!root.tags().equals(assistanceOriginTags(root.body()))
                    ||instance.encounter(root.encounter().key()).orElse(null)!=root.encounter())return false;
            var markers=root.encounter().markers();
            if(markers.size()>CORE_ORIGIN_TRACKED_LIMIT)return false;
            var exact=markers.stream().filter(value->value.id().equals(root.marker().id())).toList();
            return exact.size()==1&&exact.getFirst()==root.marker()
                &&(!root.boss()||(boss==null||root.body()==boss)
                    &&(originalNativeBosses.contains(root.body())||reloadedNativeBosses.contains(root.body())));
        }
        RootAuthority rootAuthority(AbilityRoot root){
            if(!sameRootIdentity(root)||!SlrGameRules.enabled(dungeon,SlrGameRules.KEEP_FLOOR,true))return null;
            var body=root.body();var nativeEncounter=root.encounter();
            if(!body.isAlive()||body.isRemoved()||body.level()!=dungeon||!NativeEntityRegistration.contains(dungeon,body)
                    ||!lair.bounds().contains(body.blockPosition()))return null;
            if(!instance.completed()&&nativeEncounter.activated()&&!nativeEncounter.completed()
                    &&nativeEncounter.trackedMobs().contains(body.getUUID()))return new RootAuthority("live_tracked",null);
            var committed=assistanceOrigins.get(body);
            if(instance.completed()&&nativeEncounter.completed()&&!root.boss()&&committed!=null
                    &&committed.body()==body&&committed.instance()==root.instance()&&committed.encounter()==nativeEncounter
                    &&committed.marker()==root.marker()&&committed.tags().equals(root.tags())
                    &&assistanceOriginCaptures==1&&!assistanceOriginOverflow&&assistanceOriginDeath!=null
                    &&assistanceOriginDeath==observedDeath&&!assistanceOriginDeath.isCanceled())
                return new RootAuthority("completed_keep_floor",committed);
            return null;
        }
        boolean sameAbilityAncestry(AbilityEdge edge){
            if(!sameRootIdentity(edge.root()))return false;
            AbilityEdge current=edge;
            for(int remaining=edge.depth();remaining>0&&remaining<=ABILITY_DEPTH_LIMIT;remaining--){
                if(current==null||current.depth()!=remaining||current.root()!=edge.root()
                        ||current.body().getType()!=current.type()||!current.id().equals(current.body().getUUID())
                        ||!current.tags().equals(assistanceOriginTags(current.body())))return false;
                var parent=current.parent();
                if(parent==null)return remaining==1&&current.owner()==edge.root().body();
                if(parent.ordinal()>=current.ordinal()||current.owner()!=parent.body())return false;
                current=parent;
            }
            return false;
        }
        AbilityRoot originalAbilityRoot(DungeonMobEntity body){
            var existing=abilityRoots.get(body);if(existing!=null)return rootAuthority(existing)==null?null:existing;
            var tag=body.getPersistentData();
            if(!body.isAlive()||body.isRemoved()||body.level()!=dungeon||!NativeEntityRegistration.contains(dungeon,body)
                    ||!lair.bounds().contains(body.blockPosition())||!SlrGameRules.enabled(dungeon,SlrGameRules.KEEP_FLOOR,true)
                    ||!tag.contains("slr_dungeon_spawned",Tag.TAG_BYTE)||tag.getByte("slr_dungeon_spawned")!=1
                    ||!absentOrNativeFalse(tag,"slr_dungeon_pending_track")||!absentOrNativeFalse(tag,"slrdungeons_ability_add")
                    ||!instance.id().toString().equals(tag.getString("slr_dungeon_instance")))return null;
            var nativeEncounter=instance.encounter(tag.getString("slr_dungeon_encounter")).orElse(null);
            if(nativeEncounter==null||nativeEncounter.markers().size()>CORE_ORIGIN_TRACKED_LIMIT)return null;
            var matches=nativeEncounter.markers().stream().filter(value->value.id().equals(tag.getString("slr_dungeon_marker"))).toList();
            if(matches.size()!=1||!lair.bounds().contains(matches.getFirst().position()))return null;
            boolean originalBoss=nativeEncounter.boss();
            if(originalBoss&&(boss!=null&&body!=boss||nativeEncounter!=encounter||matches.getFirst()!=marker
                    ||!(originalNativeBosses.contains(body)||reloadedNativeBosses.contains(body))))return null;
            var provisional=new AbilityRoot(abilityRoots.size()+1,body,body.getUUID(),body.getType(),instance,nativeEncounter,
                matches.getFirst(),assistanceOriginTags(body),originalBoss,java.util.Map.of());
            var authority=rootAuthority(provisional);if(authority==null)return null;
            if(abilityRoots.size()>=ABILITY_ROOT_LIMIT){abilityOriginOverflow=true;return null;}
            if(abilityRoots.values().stream().anyMatch(value->value.id().equals(body.getUUID()))){abilityFault("duplicate_root_uuid");return null;}
            var receipt=new LinkedHashMap<String,Object>();
            receipt.put("ordinal",provisional.ordinal());receipt.put("target",body.getStringUUID());receipt.put("target_type",entityType(body));
            receipt.put("instance",instance.id().toString());receipt.put("encounter",nativeEncounter.key());receipt.put("marker",matches.getFirst().id());
            receipt.put("captured_elapsed_ticks",home.getGameTime()-startedTick);receipt.put("authority",authority.mode());
            receipt.put("committed_witness",authority.committed()==null?0:authority.committed().ordinal());receipt.put("boss",originalBoss);
            receipt.put("registered_before",true);receipt.put("alive_before",true);receipt.put("instance_incomplete",!instance.completed());
            receipt.put("encounter_activated",nativeEncounter.activated());receipt.put("encounter_completed",nativeEncounter.completed());
            receipt.put("tracked_before",nativeEncounter.trackedMobs().contains(body.getUUID()));receipt.put("unique_marker",true);
            receipt.put("native_spawned",true);receipt.put("pending_track",false);receipt.put("ability_add",false);
            receipt.put("inside_original_lair",true);receipt.put("keep_floor",true);receipt.put("same_original_boss",originalBoss);
            var root=new AbilityRoot(provisional.ordinal(),body,body.getUUID(),body.getType(),instance,nativeEncounter,
                matches.getFirst(),provisional.tags(),originalBoss,java.util.Map.copyOf(receipt));
            abilityRoots.put(body,root);
            LogUtils.getLogger().info("HG_NPC_NATIVE_ABILITY_ROOT {}",new GsonBuilder().create().toJson(receipt));
            return root;
        }
        Object beforeNativeAbilitySpawn(String callsite,Object ability,String abilityId,DungeonMobEntity owner,ServerLevel level,Entity child){
            if(level!=dungeon||instance==null||lair==null||core!=null||stage>5||stage==5&&afterPhase!=0
                    ||abilityOriginOverflow||!abilityOriginFault.equals("none"))return null;
            var parent=abilityEdges.get(owner);AbilityRoot root;RootAuthority authority=null;
            if(parent==null){root=originalAbilityRoot(owner);if(root==null)return null;authority=rootAuthority(root);if(authority==null)return null;}
            else{
                root=parent.root();
                if(!sameAbilityAncestry(parent)||parent.body()!=owner||parent.type()!=owner.getType()||!parent.id().equals(owner.getUUID())
                        ||!parent.tags().equals(assistanceOriginTags(owner))||!owner.isAlive()||owner.isRemoved()
                        ||owner.level()!=dungeon||!NativeEntityRegistration.contains(dungeon,owner))return null;
            }
            int depth=parent==null?1:parent.depth()+1;
            if(abilityCalls.size()>=ABILITY_CALL_LIMIT||depth>ABILITY_DEPTH_LIMIT){abilityOriginOverflow=true;return null;}
            String nativeClass=switch(callsite){case "SummonAbility.onExecute"->"fr.saruki.slrdungeons.combat.ability.common.SummonAbility";
                case "RallyAbility.onExecute"->"fr.saruki.slrdungeons.combat.ability.common.RallyAbility";default->"invalid";};
            if(ability==null||!ability.getClass().getName().equals(nativeClass)||abilityId==null||abilityId.isEmpty()||abilityId.length()>160
                    ||!(child instanceof DungeonMobEntity)||child==owner||child.level()!=dungeon){abilityFault("invalid_native_spawn_arguments");return null;}
            var body=(DungeonMobEntity)child;var tags=assistanceOriginTags(body);
            if(NativeEntityRegistration.contains(dungeon,child)){abilityFault("child_already_registered");return null;}
            var receipt=new LinkedHashMap<String,Object>();
            receipt.put("ordinal",abilityCalls.size()+1);receipt.put("elapsed_ticks",home.getGameTime()-startedTick);
            receipt.put("root",root.ordinal());receipt.put("parent_edge",parent==null?0:parent.ordinal());receipt.put("depth",depth);
            receipt.put("owner",owner.getStringUUID());receipt.put("owner_type",entityType(owner));receipt.put("child",child.getStringUUID());
            receipt.put("child_type",entityType(child));receipt.put("callsite",callsite);receipt.put("ability_id",abilityId);
            receipt.put("owner_authority",parent==null?authority.mode():"native_child");
            receipt.put("committed_witness",authority==null||authority.committed()==null?0:authority.committed().ordinal());
            receipt.put("owner_registered_before",true);receipt.put("owner_alive_before",true);receipt.put("owner_tags_unchanged",true);
            receipt.put("same_level",true);receipt.put("child_registered_before",false);receipt.put("paired",false);receipt.put("native_result",false);
            receipt.put("registered_after",false);receipt.put("child_identity_unchanged",false);receipt.put("child_tags_unchanged",false);
            receipt.put("child_ability_add",false);receipt.put("child_pending_track",false);receipt.put("edge",0);
            abilityCalls.add(receipt);
            return new AbilityCall(root,parent,owner,child,child.getUUID(),child.getType(),tags,receipt);
        }
        void afterNativeAbilitySpawn(AbilityCall call,boolean added){
            var receipt=call.receipt();
            if(Boolean.TRUE.equals(receipt.get("paired"))){abilityFault("duplicate_native_return");return;}
            abilityCompletedCalls++;if(added)abilitySuccessfulCalls++;else abilityFailedCalls++;
            var child=call.child();var body=(LivingEntity)child;var tag=child.getPersistentData();
            boolean registered=NativeEntityRegistration.contains(dungeon,child);
            boolean identity=child.getUUID().equals(call.childId())&&child.getType()==call.childType()&&child.level()==dungeon;
            boolean tags=call.childTags().equals(assistanceOriginTags(body));
            boolean ability=tag.contains("slrdungeons_ability_add",Tag.TAG_BYTE)&&tag.getByte("slrdungeons_ability_add")==1;
            boolean pending=!absentOrNativeFalse(tag,"slr_dungeon_pending_track");
            receipt.put("paired",true);receipt.put("native_result",added);receipt.put("registered_after",registered);
            receipt.put("child_identity_unchanged",identity);receipt.put("child_tags_unchanged",tags);
            receipt.put("child_ability_add",ability);receipt.put("child_pending_track",pending);
            if(!added){LogUtils.getLogger().info("HG_NPC_NATIVE_ABILITY_ORIGIN {}",new GsonBuilder().create().toJson(receipt));return;}
            if(!registered||!identity||!tags||!ability||pending||abilityEdges.containsKey(body)
                    ||abilityEdges.values().stream().anyMatch(value->value.id().equals(child.getUUID()))
                    ||abilityRoots.values().stream().anyMatch(value->value.id().equals(child.getUUID()))){abilityFault("unproved_successful_native_child");return;}
            if(abilityEdges.size()>=ABILITY_EDGE_LIMIT){abilityOriginOverflow=true;return;}
            var edgeReceipt=new LinkedHashMap<String,Object>();int ordinal=abilityEdges.size()+1;
            edgeReceipt.put("ordinal",ordinal);edgeReceipt.put("call",receipt.get("ordinal"));edgeReceipt.put("root",call.root().ordinal());
            edgeReceipt.put("parent_edge",call.parent()==null?0:call.parent().ordinal());edgeReceipt.put("depth",receipt.get("depth"));
            edgeReceipt.put("owner",call.owner().getStringUUID());edgeReceipt.put("child",child.getStringUUID());edgeReceipt.put("child_type",entityType(child));
            edgeReceipt.put("elapsed_ticks",receipt.get("elapsed_ticks"));
            var edge=new AbilityEdge(ordinal,((Number)receipt.get("ordinal")).intValue(),call.root(),call.parent(),
                ((Number)receipt.get("depth")).intValue(),call.owner(),body,child.getUUID(),child.getType(),call.childTags(),java.util.Map.copyOf(edgeReceipt));
            abilityEdges.put(body,edge);receipt.put("edge",ordinal);
            LogUtils.getLogger().info("HG_NPC_NATIVE_ABILITY_ORIGIN {}",new GsonBuilder().create().toJson(receipt));
        }
        java.util.Map<String,Object> abilityOriginReceipt(){
            var receipt=new LinkedHashMap<String,Object>();receipt.put("policy","exact_successful_native_spawn_parent_lineage");
            receipt.put("root_limit",ABILITY_ROOT_LIMIT);receipt.put("edge_limit",ABILITY_EDGE_LIMIT);
            receipt.put("depth_limit",ABILITY_DEPTH_LIMIT);receipt.put("call_limit",ABILITY_CALL_LIMIT);
            receipt.put("rooted_calls",abilityCalls.size());receipt.put("completed_calls",abilityCompletedCalls);
            receipt.put("successful_calls",abilitySuccessfulCalls);receipt.put("failed_calls",abilityFailedCalls);
            receipt.put("pending_calls",abilityCalls.size()-abilityCompletedCalls);receipt.put("overflow",abilityOriginOverflow);
            receipt.put("fault",!abilityOriginFault.equals("none")?abilityOriginFault:abilitySpawnScope==null?"scope_missing":abilitySpawnScope.failure());
            receipt.put("roots",abilityRoots.values().stream().sorted(java.util.Comparator.comparingInt(AbilityRoot::ordinal)).map(AbilityRoot::receipt).toList());
            receipt.put("calls",List.copyOf(abilityCalls));
            receipt.put("edges",abilityEdges.values().stream().sorted(java.util.Comparator.comparingInt(AbilityEdge::ordinal)).map(AbilityEdge::receipt).toList());
            return receipt;
        }
        void overflowAssistanceOrigin(){assistanceOriginOverflow=true;assistanceOrigins.clear();}
        void captureCommittedTargets(LivingDeathEvent event){
            assistanceOriginCaptures++;
            if(assistanceOriginCaptures!=1){assistanceOrigins.clear();return;}
            assistanceOriginDeath=event;assistanceOriginTick=home.getGameTime();
            try{
            assistanceOriginIncomplete=instance!=null&&!instance.completed();
            assistanceOriginKeepFloor=SlrGameRules.enabled(dungeon,SlrGameRules.KEEP_FLOOR,true);
            if(stage!=4||!originalGateUnloaded||assistanceOriginTick<=gateUnloadTick||!assistanceOriginIncomplete
                    ||!assistanceOriginKeepFloor||lair==null
                    ||DungeonInstanceSavedData.get(server).getInstance(instance.id()).orElse(null)!=instance)return;
            var nativeEncounters=instance.encounters();
            if(nativeEncounters.size()>CORE_ORIGIN_ENCOUNTER_LIMIT){overflowAssistanceOrigin();return;}
            for(var nativeEncounter:nativeEncounters){
                assistanceOriginEncounters++;
                if(nativeEncounter.boss()||!nativeEncounter.activated()||nativeEncounter.completed())continue;
                if(nativeEncounter.markers().size()>CORE_ORIGIN_ENCOUNTER_LIMIT){overflowAssistanceOrigin();return;}
                if(nativeEncounter.markers().stream().noneMatch(value->lair.bounds().contains(value.position())))continue;
                var tracked=nativeEncounter.trackedMobs();
                if(tracked.size()>CORE_ORIGIN_TRACKED_LIMIT-assistanceOriginTracked){overflowAssistanceOrigin();return;}
                for(UUID id:tracked.stream().sorted().toList()){
                    assistanceOriginTracked++;
                    if(!(dungeon.getEntity(id) instanceof DungeonMobEntity body)||body==boss||id.equals(boss.getUUID())
                            ||!body.isAlive()||body.isRemoved()||body.level()!=dungeon||!id.equals(body.getUUID())
                            ||!lair.bounds().contains(body.blockPosition()))continue;
                    var tag=body.getPersistentData();
                    if(!tag.contains("slr_dungeon_spawned",Tag.TAG_BYTE)||tag.getByte("slr_dungeon_spawned")!=1
                            ||!absentOrNativeFalse(tag,"slr_dungeon_pending_track")||!absentOrNativeFalse(tag,"slrdungeons_ability_add")
                            ||!instance.id().toString().equals(tag.getString("slr_dungeon_instance"))
                            ||!nativeEncounter.key().equals(tag.getString("slr_dungeon_encounter")))continue;
                    var matching=nativeEncounter.markers().stream()
                        .filter(value->value.id().equals(tag.getString("slr_dungeon_marker"))).toList();
                    if(matching.size()!=1||!lair.bounds().contains(matching.getFirst().position()))continue;
                    if(assistanceOrigins.containsKey(body)||assistanceOrigins.size()>=CORE_ORIGIN_LIMIT){overflowAssistanceOrigin();return;}
                    var nativeMarker=matching.getFirst();int ordinal=assistanceOrigins.size()+1;
                    var receipt=new LinkedHashMap<String,Object>();
                    receipt.put("ordinal",ordinal);receipt.put("target",body.getStringUUID());
                    receipt.put("target_type",net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(body.getType()).toString());
                    receipt.put("instance",instance.id().toString());receipt.put("encounter",nativeEncounter.key());receipt.put("marker",nativeMarker.id());
                    receipt.put("tracked_at_capture",true);receipt.put("encounter_activated_at_capture",nativeEncounter.activated());
                    receipt.put("encounter_completed_at_capture",nativeEncounter.completed());receipt.put("unique_marker_at_capture",true);
                    receipt.put("same_loaded_body_at_capture",dungeon.getEntity(id)==body);
                    receipt.put("native_spawned_at_capture",true);receipt.put("pending_track_at_capture",tag.getBoolean("slr_dungeon_pending_track"));
                    receipt.put("ability_add_at_capture",tag.getBoolean("slrdungeons_ability_add"));receipt.put("inside_original_lair_at_capture",true);
                    assistanceOrigins.put(body,new CommittedTarget(ordinal,body,id,body.getType(),instance,nativeEncounter,
                        nativeMarker,assistanceOriginTags(body),java.util.Map.copyOf(receipt)));
                }
            }
            }finally{
                LogUtils.getLogger().info("HG_NPC_CORE_COMMITTED_ORIGIN boss={} source={} captured_elapsed_ticks={} captures={} encounters={} tracked={} witnesses={} incomplete={} keep_floor={} overflow={}",
                    boss.getStringUUID(),raidBody.getStringUUID(),assistanceOriginTick-startedTick,assistanceOriginCaptures,
                    assistanceOriginEncounters,assistanceOriginTracked,assistanceOrigins.size(),assistanceOriginIncomplete,
                    assistanceOriginKeepFloor,assistanceOriginOverflow);
            }
        }
        java.util.Map<String,Object> assistanceOriginReceipt(){
            var receipt=new LinkedHashMap<String,Object>();var captured=assistanceOriginDeath;
            receipt.put("policy","original_boss_death_before_native_completion");receipt.put("witness_limit",CORE_ORIGIN_LIMIT);
            receipt.put("encounter_scan_limit",CORE_ORIGIN_ENCOUNTER_LIMIT);receipt.put("tracked_scan_limit",CORE_ORIGIN_TRACKED_LIMIT);
            receipt.put("captures",assistanceOriginCaptures);receipt.put("captured_elapsed_ticks",assistanceOriginTick-startedTick);
            receipt.put("original_boss",captured==null?"none":captured.getEntity().getStringUUID());receipt.put("npc_body",raidBody.getStringUUID());
            receipt.put("event_source",captured==null||captured.getSource().getEntity()==null?"none":captured.getSource().getEntity().getStringUUID());
            receipt.put("event_direct_source",captured==null||captured.getSource().getDirectEntity()==null?"none":captured.getSource().getDirectEntity().getStringUUID());
            receipt.put("event_damage_type",captured==null?"none":captured.getSource().typeHolder().unwrapKey().orElseThrow().location().toString());
            receipt.put("instance",instance.id().toString());receipt.put("same_final_death_event",captured!=null&&captured==observedDeath);
            receipt.put("instance_incomplete_at_capture",assistanceOriginIncomplete);receipt.put("keep_floor_at_capture",assistanceOriginKeepFloor);
            receipt.put("encounters_checked",assistanceOriginEncounters);receipt.put("tracked_bodies_checked",assistanceOriginTracked);
            receipt.put("overflow",assistanceOriginOverflow);receipt.put("witnesses",assistanceOrigins.values().stream()
                .sorted(java.util.Comparator.comparingInt(CommittedTarget::ordinal)).map(CommittedTarget::receipt).toList());return receipt;
        }
        record AssistanceTarget(LivingEntity body,String kind,String encounter,String marker,
                java.util.Map<String,Object> committed,java.util.Map<String,Object> ability){}
        AssistanceTarget currentAssistanceTarget(){
            var target=raidBody.getTarget();
            if(assistanceDenied(AssistanceDecision.TARGET_BASE,!(target instanceof DungeonMobEntity)||target==boss||target.getUUID().equals(boss.getUUID())
                    ||!target.isAlive()||target.isRemoved()||target.level()!=dungeon||dungeon.getEntity(target.getUUID())!=target
                    ||nativeHelpers.contains(target)||!com.nexshey.huntersociety.combat.HunterThreatRules.isHostile(raidBody,target)
                    ||target.isAlliedTo(hunter.player)||hunter.player.isAlliedTo(target)||target.isAlliedTo(raidBody)||raidBody.isAlliedTo(target)))return null;
            var tag=target.getPersistentData();
            if(assistanceDenied(AssistanceDecision.TARGET_PENDING,!absentOrNativeFalse(tag,"slr_dungeon_pending_track")))return null;
            String encounterId=tag.getString("slr_dungeon_encounter"),markerId=tag.getString("slr_dungeon_marker");
            var origin=assistanceOrigins.get(target);
            if(origin!=null){
                var nativeEncounter=instance.encounter(encounterId).orElse(null);
                if(assistanceDenied(AssistanceDecision.COMMITTED_BINDING,origin.body()!=target||!origin.id().equals(target.getUUID())||origin.type()!=target.getType()
                        ||origin.instance()!=instance||nativeEncounter!=origin.encounter()||nativeEncounter.boss()
                        ||!nativeEncounter.completed()||!origin.tags().equals(assistanceOriginTags(target))
                        ||!tag.contains("slr_dungeon_spawned",Tag.TAG_BYTE)||tag.getByte("slr_dungeon_spawned")!=1
                        ||!absentOrNativeFalse(tag,"slrdungeons_ability_add")||!instance.id().toString().equals(tag.getString("slr_dungeon_instance"))))return null;
                if(assistanceDenied(AssistanceDecision.MARKER_BINDING,nativeEncounter.markers().size()>CORE_ORIGIN_TRACKED_LIMIT))return null;
                var matches=nativeEncounter.markers().stream().filter(value->markerId.equals(value.id())).toList();
                if(assistanceDenied(AssistanceDecision.MARKER_BINDING,matches.size()!=1||matches.getFirst()!=origin.marker()||!lair.bounds().contains(origin.marker().position())))return null;
                var witness=new LinkedHashMap<String,Object>();witness.put("ordinal",origin.ordinal());
                witness.put("same_death_event",assistanceOriginDeath==observedDeath);witness.put("same_body_object",origin.body()==target);
                witness.put("same_instance_object",origin.instance()==instance);witness.put("same_encounter_object",origin.encounter()==nativeEncounter);
                witness.put("same_marker_object",origin.marker()==matches.getFirst());witness.put("origin_tags_unchanged",true);
                witness.put("keep_floor_enabled",SlrGameRules.enabled(dungeon,SlrGameRules.KEEP_FLOOR,true));
                witness.put("instance_completed",instance.completed());witness.put("encounter_completed",nativeEncounter.completed());
                witness.put("currently_tracked",nativeEncounter.trackedMobs().contains(target.getUUID()));
                return new AssistanceTarget(target,"committed",encounterId,markerId,java.util.Map.copyOf(witness),java.util.Map.of());
            }
            var edge=abilityEdges.get(target);
            if(assistanceDenied(AssistanceDecision.ABILITY_BINDING,edge==null||edge.body()!=target||edge.type()!=target.getType()||!edge.id().equals(target.getUUID())
                    ||!edge.tags().equals(assistanceOriginTags(target)))||assistanceDenied(AssistanceDecision.ABILITY_ANCESTRY,!sameAbilityAncestry(edge))
                    ||assistanceDenied(AssistanceDecision.ABILITY_BINDING,!edge.root().encounter().completed()||!tag.contains("slrdungeons_ability_add",Tag.TAG_BYTE)
                    ||tag.getByte("slrdungeons_ability_add")!=1))return null;
            var witness=new LinkedHashMap<String,Object>();witness.put("edge",edge.ordinal());witness.put("root",edge.root().ordinal());
            witness.put("same_body_object",true);witness.put("origin_tags_unchanged",true);witness.put("root_authority_preserved",true);
            witness.put("same_loaded_body",true);
            return new AssistanceTarget(target,"ability",encounterId,markerId,java.util.Map.of(),java.util.Map.copyOf(witness));
        }
        /** The exact current native target needs committed or observed ancestry.
         * Player approaches yield; every actual melee input remains stationary. */
        void assistCurrentCommittedTarget(ItemEntity drop,long now)throws Exception{
            if(assistanceDenied(AssistanceDecision.PHASE_CLOCK_CAP,stage!=5||afterPhase!=0||core!=null||now-stageTick<=0||now-stageTick>=4000
                    ||assistanceAttempts>=CORE_ASSISTANCE_LIMIT))return;
            boolean death=realDeaths==1&&realDrops==1&&!boss.isAlive()&&observedDeath!=null&&observedDrops!=null
                &&observedDeath.getEntity()==boss&&observedDrops.getEntity()==boss
                &&!observedDeath.isCanceled()&&!observedDrops.isCanceled()
                &&observedDeath.getSource().getEntity()==raidBody&&observedDrops.getSource().getEntity()==raidBody
                &&observedDeath.getSource().is(DamageTypes.MOB_ATTACK)&&observedDrops.getSource().is(DamageTypes.MOB_ATTACK);
            boolean restored=helperAiRestoredAt>=stageTick&&helperAiRestoration.size()==pausedHelpers.size();
            if(assistanceDenied(AssistanceDecision.ORIGINAL_DEATH,!death)||assistanceDenied(AssistanceDecision.HELPER_RESTORE,!restored)||assistanceDenied(AssistanceDecision.LIVE_CORE_PARTY,!liveOriginalCoreForObserver(drop))||assistanceDenied(AssistanceDecision.HELD_ORIGINALS,!assistanceHeldOriginals())
                    ||assistanceDenied(AssistanceDecision.INSTANCE_IDENTITY,DungeonInstanceSavedData.get(server).getInstance(instance.id()).orElse(null)!=instance)
                    ||assistanceDenied(AssistanceDecision.ORIGIN_CAPTURE,assistanceOriginOverflow||assistanceOriginCaptures!=1||assistanceOriginDeath!=observedDeath
                    ||assistanceOriginTick<=gateUnloadTick||assistanceOriginTick>stageTick
                    ||!assistanceOriginIncomplete||!assistanceOriginKeepFloor)||assistanceDenied(AssistanceDecision.COMPLETED_KEEP_FLOOR,!instance.completed()
                    ||!SlrGameRules.enabled(dungeon,SlrGameRules.KEEP_FLOOR,true))||assistanceDenied(AssistanceDecision.NATIVE_GRAPH_HEALTH,!abilityOriginsHealthy()))return;
            var proof=currentAssistanceTarget();if(assistanceDenied(AssistanceDecision.UNCLASSIFIED_FAULT,proof==null))return;
            var target=proof.body();
            var tag=target.getPersistentData();
            boolean pending=tag.getBoolean("slr_dungeon_pending_track"),ability=tag.getBoolean("slrdungeons_ability_add");
            boolean allied=target.isAlliedTo(hunter.player)||hunter.player.isAlliedTo(target)
                ||target.isAlliedTo(raidBody)||raidBody.isAlliedTo(target);
            boolean inside=lair.bounds().contains(target.blockPosition())&&lair.bounds().contains(raidBody.blockPosition())
                &&lair.bounds().contains(hunter.player.blockPosition())&&lair.bounds().contains(drop.blockPosition());
            boolean supported=supportedCorePosition(hunter.player,hunter.player.position());
            boolean collisionFree=supported&&dungeon.noCollision(hunter.player,hunter.player.getBoundingBox());
            boolean column=outsideCorePickup(hunter.player.getBoundingBox(),drop.getBoundingBox())
                &&outsideCorePickupColumn(hunter.player.getBoundingBox(),drop.getBoundingBox());
            boolean separate=!hunter.player.getBoundingBox().intersects(raidBody.getBoundingBox());
            boolean loadedSight=loadedCoreFootprint(new AABB(hunter.player.getEyePosition(),target.getEyePosition()));
            boolean sight=loadedSight&&hunter.player.hasLineOfSight(target);
            // BEGIN NPC_ASSISTANCE_DECISION_DIAGNOSTIC
            assistanceObservedGeometry(inside,supported,collisionFree,column,separate,loadedSight,sight);
            // END NPC_ASSISTANCE_DECISION_DIAGNOSTIC
            if(assistanceDenied(AssistanceDecision.ACTORS_INSIDE_LAIR,!inside)||assistanceDenied(AssistanceDecision.OBSERVER_SUPPORT_COLLISION,!supported||!collisionFree)||assistanceDenied(AssistanceDecision.CORE_CLEARANCE,!column)||assistanceDenied(AssistanceDecision.OBSERVER_NPC_OVERLAP,!separate))return;
            if(!sight||!assistanceObservedPredicate(7,hunter.player.canInteractWithEntity(target,0))){
                approachCurrentAssistanceTarget(drop,proof,now);return;
            }
            if(assistanceDenied(AssistanceDecision.PLAYER_CHARGE,assistanceObservedCharge(hunter.player.getAttackStrengthScale(.5F))!=1.0F)
                    ||assistanceDenied(AssistanceDecision.INPUT_INTERVAL,lastAssistanceTick!=Long.MIN_VALUE&&now-lastAssistanceTick<CORE_ASSISTANCE_INTERVAL))return;
            var beforePlayer=assistancePlayerState();var beforeNpc=observerNpcState();var beforeCore=observerCoreState(drop);
            var beforeTarget=assistanceTargetState(target);var coreTag=drop.getPersistentData().copy();
            var beforePosition=hunter.player.position();int beforeNavigation=navigationSteps;
            double reachSquared=target.getBoundingBox().distanceToSqr(hunter.player.getEyePosition());
            if(assistanceDenied(AssistanceDecision.PRE_ATTACK_RECHECK,raidBody.getTarget()!=target||!target.isAlive()||!liveOriginalCoreForObserver(drop)))return;
            if(assistanceAttempts==0)helper.assertTrue(assistancePlayerStats().equals(assistanceOriginalPlayerStats),
                "The first stationary assist uses the original configured player primary stats");
            var input=new AssistanceInput(target);assistanceAttempts++;lastAssistanceTick=now;activeAssistance=input;
            // BEGIN NPC_ASSISTANCE_DECISION_DIAGNOSTIC
            recordAssistanceDecision(AssistanceDecision.ATTACK_INVOKED);
            // END NPC_ASSISTANCE_DECISION_DIAGNOSTIC
            try{hunter.player.attack(target);}finally{activeAssistance=null;}
            var afterPlayer=assistancePlayerState();var afterNpc=observerNpcState();var afterCore=observerCoreState(drop);
            var afterTarget=assistanceTargetState(target);
            boolean held=assistanceHeldOriginals();
            boolean preserved=liveOriginalCoreForObserver(drop)&&beforeCore.equals(afterCore)&&coreTag.equals(drop.getPersistentData());
            var guards=new LinkedHashMap<String,Object>();
            guards.put("boss_death_and_drops_verified",death);guards.put("helper_ai_restored",restored);
            guards.put("original_live_core_and_party",true);guards.put("committed_nonboss_target",proof.kind().equals("committed"));
            guards.put("matching_marker",proof.kind().equals("committed"));guards.put("exact_current_target",true);
            guards.put("eligible_native_target",true);
            guards.put("pending_track",pending);guards.put("ability_add",ability);guards.put("allied",allied);
            guards.put("inside_original_lair",inside);guards.put("supported",supported);guards.put("collision_free",collisionFree);
            guards.put("loaded_sight",loadedSight);guards.put("line_of_sight",sight);guards.put("column_clear",column);
            guards.put("separate_from_npc",separate);guards.put("held_originals_before",true);guards.put("held_originals_after",held);
            guards.put("original_core_preserved",preserved);
            var attackEvent=new LinkedHashMap<String,Object>();
            attackEvent.put("count",input.attackEvents);attackEvent.put("actor",input.event==null?"none":input.event.getEntity().getStringUUID());
            attackEvent.put("target",input.event==null?"none":input.event.getTarget().getStringUUID());
            attackEvent.put("canceled",input.event!=null&&input.event.isCanceled());
            attackEvent.put("native_player_attack_frame",input.nativeFrame);
            var record=new LinkedHashMap<String,Object>();
            record.put("ordinal",assistanceAttempts);record.put("elapsed_ticks",now-startedTick);record.put("custody_elapsed_ticks",now-stageTick);
            record.put("player",hunter.player.getStringUUID());record.put("npc_body",raidBody.getStringUUID());
            record.put("finder",finderProfile.hunterId.toString());record.put("original_boss",boss.getStringUUID());
            record.put("core",drop.getStringUUID());record.put("instance",instance.id().toString());
            record.put("target",target.getStringUUID());record.put("target_type",net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()).toString());
            record.put("encounter",proof.encounter());record.put("marker",proof.marker());record.put("guards",guards);
            record.put("provenance_kind",proof.kind());record.put("origin_witness",proof.committed());record.put("ability_witness",proof.ability());
            record.put("original_player_stats",assistanceOriginalPlayerStats);
            record.put("player_before",beforePlayer);record.put("player_after",afterPlayer);
            record.put("npc_before",beforeNpc);record.put("npc_after",afterNpc);record.put("core_before",beforeCore);record.put("core_after",afterCore);
            record.put("target_before",beforeTarget);record.put("target_after",afterTarget);
            record.put("navigation_steps_before",beforeNavigation);record.put("navigation_steps_after",navigationSteps);
            record.put("eye_to_target_box_distance_squared",reachSquared);record.put("attack_event",attackEvent);
            record.put("damage_records",List.copyOf(input.damage));assistanceRecords.add(record);
            assistanceAttackEvents+=input.attackEvents;
            if(input.event!=null&&input.event.isCanceled())assistanceCanceledInputs++;
            assistanceDamageEvents+=input.damage.size();
            for(var event:input.damage)assistanceAttributedDamage+=((Number)event.get("amount")).doubleValue();
            if(!target.isAlive()&&target.getHealth()<=0)assistanceTargetDeaths++;
            LogUtils.getLogger().info("HG_NPC_CORE_PLAYER_ASSISTANCE {}",new GsonBuilder().create().toJson(record));
            helper.assertTrue(!input.damageOverflow&&input.attackEvents==1&&input.nativeFrame
                    &&input.damage.stream().allMatch(event->Boolean.TRUE.equals(event.get("native_player_attack_frame"))
                        &&Double.isFinite(((Number)event.get("amount")).doubleValue())&&((Number)event.get("amount")).doubleValue()>=0),
                "Every stationary input has one native attack event and at most eight complete damage events: attackEvents="
                    +input.attackEvents+" damageOverflow="+input.damageOverflow);
            helper.assertTrue(beforePosition.equals(hunter.player.position())&&navigationSteps==beforeNavigation&&held&&preserved,
                "Stationary assistance preserves the original observer position, held components and live core without restoring native callbacks");
        }
        record PlayerApproach(Vec3 position,int direction,int radius,int depth,int checked,boolean reachable,
                boolean reachableFound,boolean sight,double distanceSquared){}
        java.util.Map<String,Object> approachPlayerState(){
            return java.util.Map.of("position",coordinates(hunter.player.position()),"eye",coordinates(hunter.player.getEyePosition()),
                "bounds",boxCoordinates(hunter.player.getBoundingBox()));
        }
        PlayerApproach playerCombatApproach(ItemEntity drop,LivingEntity target){
            Vec3 selected=null;int direction=-1,radius=-1,depth=-1,checked=0;
            boolean selectedReachable=false,reachableFound=false,selectedSight=false;
            double nearest=Double.POSITIVE_INFINITY,before=target.getBoundingBox().distanceToSqr(hunter.player.getEyePosition());
            double nativeRange=hunter.player.entityInteractionRange();int top=BlockPos.containing(hunter.player.position()).getY()+2;
            for(int d=0;d<CORE_APPROACH_DIRECTIONS.size();d++)for(int r=0;r<CORE_APPROACH_RADII.size();r++)for(int down=0;down<14;down++){
                checked++;var offset=CORE_APPROACH_DIRECTIONS.get(d).scale(CORE_APPROACH_RADII.get(r));
                var position=new Vec3(hunter.player.getX()+offset.x,top-down,hunter.player.getZ()+offset.z);
                double step=hunter.player.position().distanceToSqr(position);
                if(step>16||step<1.0E-6||!lair.bounds().contains(BlockPos.containing(position))
                        ||!supportedCorePosition(hunter.player,position))continue;
                var delta=position.subtract(hunter.player.position());var box=hunter.player.getBoundingBox().move(delta);
                if(box.intersects(raidBody.getBoundingBox())||!outsideCorePickup(box,drop.getBoundingBox())
                        ||!outsideCorePickupColumn(box,drop.getBoundingBox()))continue;
                var eyes=hunter.player.getEyePosition().add(delta);
                if(!loadedCoreFootprint(new AABB(eyes,target.getEyePosition())))continue;
                boolean sight=eyes.distanceTo(target.getEyePosition())<=128&&dungeon.clip(new net.minecraft.world.level.ClipContext(eyes,target.getEyePosition(),
                    net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,hunter.player))
                        .getType()==net.minecraft.world.phys.HitResult.Type.MISS;
                double distance=target.getBoundingBox().distanceToSqr(eyes);
                boolean reachable=sight&&distance<nativeRange*nativeRange;reachableFound|=reachable;
                if(!reachable&&distance>=before-1.0E-9)continue;
                if(selected==null||reachable&&!selectedReachable||reachable==selectedReachable&&distance<nearest){
                    selected=position;direction=d;radius=r;depth=down;nearest=distance;selectedReachable=reachable;selectedSight=sight;
                }
            }
            return new PlayerApproach(selected,direction,radius,depth,checked,selectedReachable,reachableFound,selectedSight,nearest);
        }
        void approachCurrentAssistanceTarget(ItemEntity drop,AssistanceTarget proof,long now)throws Exception{
            if(assistanceDenied(AssistanceDecision.APPROACH_MOVE_LIMIT,playerApproachMoves.size()>=CORE_APPROACH_MOVE_LIMIT))return;
            helper.assertTrue(playerApproachSearches<CORE_APPROACH_SEARCH_LIMIT,"Player combat approaches retain the original finite custody clock");
            playerApproachSearches++;var target=proof.body();var approach=playerCombatApproach(drop,target);
            playerApproachMaxCandidates=Math.max(playerApproachMaxCandidates,approach.checked());
            if(assistanceDenied(AssistanceDecision.APPROACH_NO_ENDPOINT,approach.position()==null)){playerApproachUnavailable++;return;}
            var beforePlayer=approachPlayerState();var beforeNpc=observerNpcState();var beforeCore=observerCoreState(drop);
            var beforeTarget=assistanceTargetState(target);var path=raidBody.getNavigation().getPath();
            var coreMetadata=drop.getPersistentData().copy();var targetMetadata=target.getPersistentData().copy();
            var before=hunter.player.position();double nativeRange=hunter.player.entityInteractionRange();
            double beforeDistance=target.getBoundingBox().distanceToSqr(hunter.player.getEyePosition());
            int beforeNavigation=navigationSteps,beforeObserver=custodyObserverSteps;
            // BEGIN NPC_ASSISTANCE_DECISION_DIAGNOSTIC
            assistanceTargetRevalidation=true;
            // END NPC_ASSISTANCE_DECISION_DIAGNOSTIC
            var current=currentAssistanceTarget();
            // BEGIN NPC_ASSISTANCE_DECISION_DIAGNOSTIC
            assistanceTargetRevalidation=false;
            // END NPC_ASSISTANCE_DECISION_DIAGNOSTIC
            boolean valid=current!=null&&current.body()==target&&current.kind().equals(proof.kind())&&current.committed().equals(proof.committed())
                &&current.ability().equals(proof.ability())&&abilityOriginsHealthy()&&liveOriginalCoreForObserver(drop);
            // BEGIN NPC_ASSISTANCE_DECISION_DIAGNOSTIC
            assistanceObservedPredicate(12,valid);
            if(!valid)recordAssistanceDecision(AssistanceDecision.APPROACH_REVALIDATION);
            assistanceNavigationObservation=true;
            // END NPC_ASSISTANCE_DECISION_DIAGNOSTIC
            boolean arrived=valid&&moveObserverWithinOriginalParty(approach.position());
            // BEGIN NPC_ASSISTANCE_DECISION_DIAGNOSTIC
            assistanceNavigationObservation=false;
            // END NPC_ASSISTANCE_DECISION_DIAGNOSTIC
            var after=hunter.player.position();var afterPlayer=approachPlayerState();
            var afterNpc=observerNpcState();var afterCore=observerCoreState(drop);var afterTarget=assistanceTargetState(target);
            boolean samePath=path==raidBody.getNavigation().getPath(),sameCore=coreMetadata.equals(drop.getPersistentData());
            boolean sameTarget=targetMetadata.equals(target.getPersistentData());
            if(assistanceDenied(AssistanceDecision.APPROACH_NAVIGATION_DEFERRED,!arrived||after.equals(before))){
                helper.assertTrue(beforePlayer.equals(afterPlayer)&&navigationSteps==beforeNavigation&&custodyObserverSteps==beforeObserver
                        &&beforeNpc.equals(afterNpc)&&beforeCore.equals(afterCore)&&beforeTarget.equals(afterTarget)&&samePath&&sameCore&&sameTarget,
                    "A deferred player approach cannot conceal movement or change any original native NPC, target, path or core");
                playerApproachDeferred++;return;
            }
            boolean live=liveOriginalCoreForObserver(drop),exact=raidBody.getTarget()==target&&target.isAlive()
                &&dungeon.getEntity(target.getUUID())==target;
            boolean supported=supportedCorePosition(hunter.player,after);
            boolean loaded=loadedCoreFootprint(hunter.player.getBoundingBox().minmax(hunter.player.getBoundingBox().move(0,-1.0E-4,0)));
            boolean collision=loaded&&dungeon.noCollision(hunter.player,hunter.player.getBoundingBox());
            boolean column=outsideCorePickup(hunter.player.getBoundingBox(),drop.getBoundingBox())
                &&outsideCorePickupColumn(hunter.player.getBoundingBox(),drop.getBoundingBox());
            boolean separate=!hunter.player.getBoundingBox().intersects(raidBody.getBoundingBox());
            boolean loadedSight=loadedCoreFootprint(new AABB(hunter.player.getEyePosition(),target.getEyePosition()));
            boolean sight=loadedSight&&hunter.player.hasLineOfSight(target);
            double afterDistance=target.getBoundingBox().distanceToSqr(hunter.player.getEyePosition());
            boolean inside=lair.bounds().contains(hunter.player.blockPosition())&&lair.bounds().contains(raidBody.blockPosition())
                &&lair.bounds().contains(target.blockPosition())&&lair.bounds().contains(drop.blockPosition());
            helper.assertTrue(valid&&live&&exact&&supported&&collision&&column&&separate&&inside&&loadedSight
                    &&beforeNpc.equals(afterNpc)&&beforeCore.equals(afterCore)&&beforeTarget.equals(afterTarget)&&samePath&&sameCore&&sameTarget
                    &&after.equals(approach.position())&&before.distanceToSqr(after)<=16
                    &&navigationSteps==beforeNavigation+1&&custodyObserverSteps==beforeObserver+1
                    &&approach.sight()==sight
                    &&(approach.reachable()?sight&&afterDistance<nativeRange*nativeRange:afterDistance<beforeDistance),
                "A bounded player-only combat approach preserves the exact native combat and delayed core, then yields before attacking");
            var row=new LinkedHashMap<String,Object>();
            row.put("ordinal",playerApproachMoves.size()+1);row.put("elapsed_ticks",now-startedTick);row.put("custody_elapsed_ticks",now-stageTick);
            row.put("search_ordinal",playerApproachSearches);row.put("navigation_step",navigationSteps);row.put("observer_step",custodyObserverSteps);
            row.put("player",hunter.player.getStringUUID());row.put("npc_body",raidBody.getStringUUID());row.put("core",drop.getStringUUID());
            row.put("instance",instance.id().toString());row.put("target",target.getStringUUID());row.put("target_type",entityType(target));
            row.put("provenance_kind",proof.kind());row.put("origin_witness",proof.committed());row.put("ability_witness",proof.ability());
            row.put("encounter",proof.encounter());row.put("marker",proof.marker());row.put("direction",approach.direction());
            row.put("radius_index",approach.radius());row.put("floor_depth",approach.depth());row.put("candidates_checked",approach.checked());
            row.put("reachable_candidate_found",approach.reachableFound());row.put("selected_reachable",approach.reachable());
            row.put("player_before",beforePlayer);row.put("player_after",afterPlayer);row.put("native_range",nativeRange);
            row.put("npc_before",beforeNpc);row.put("npc_after",afterNpc);row.put("core_before",beforeCore);row.put("core_after",afterCore);
            row.put("target_before",beforeTarget);row.put("target_after",afterTarget);row.put("before_eye_to_box_distance_squared",beforeDistance);
            row.put("after_eye_to_box_distance_squared",afterDistance);row.put("same_loaded_originals",live);row.put("npc_path_reference_unchanged",samePath);
            row.put("core_metadata_unchanged",sameCore);row.put("target_metadata_unchanged",sameTarget);row.put("exact_current_target",exact);
            row.put("supported",supported);row.put("collision_free",collision);row.put("loaded_footprint",loaded);row.put("loaded_sight",loadedSight);
            row.put("line_of_sight",sight);row.put("column_clear",column);row.put("separate_from_npc",separate);row.put("inside_original_lair",inside);
            playerApproachMoves.add(java.util.Map.copyOf(row));
            // BEGIN NPC_ASSISTANCE_DECISION_DIAGNOSTIC
            recordAssistanceDecision(AssistanceDecision.APPROACH_MOVED);
            // END NPC_ASSISTANCE_DECISION_DIAGNOSTIC
            LogUtils.getLogger().info("HG_NPC_CORE_PLAYER_APPROACH {}",new GsonBuilder().create().toJson(row));
        }
        void retreatCoreObserver(ItemEntity drop,long now)throws Exception{
            if(!liveOriginalCoreForObserver(drop))return;
            helper.assertTrue(observerRetreatSearches<4000&&observerRetreatMoves.size()<4000,
                "Independent observer control stays within the original custody clock");
            observerRetreatSearches++;
            var retreat=coreObserverRetreat(drop);
            observerRetreatMaxCandidates=Math.max(observerRetreatMaxCandidates,retreat.checked());
            if(retreat.position()==null){observerRetreatUnavailable++;return;}
            var before=hunter.player.position();var beforeBox=hunter.player.getBoundingBox();
            var npcBefore=observerNpcState();var coreBefore=observerCoreState(drop);
            var path=raidBody.getNavigation().getPath();var metadata=drop.getPersistentData().copy();
            int navigationBefore=navigationSteps,observerStepsBefore=custodyObserverSteps;
            boolean arrived=moveObserverWithinOriginalParty(retreat.position());
            var after=hunter.player.position();
            var npcAfter=observerNpcState();var coreAfter=observerCoreState(drop);
            boolean samePath=path==raidBody.getNavigation().getPath();
            boolean sameMetadata=metadata.equals(drop.getPersistentData());
            if(!arrived||after.equals(before)){
                helper.assertTrue(before.equals(after)&&beforeBox.equals(hunter.player.getBoundingBox())
                        &&navigationSteps==navigationBefore&&custodyObserverSteps==observerStepsBefore
                        &&npcBefore.equals(npcAfter)&&coreBefore.equals(coreAfter)&&samePath&&sameMetadata,
                    "A deferred observer retreat moves no original body or core and cannot conceal a navigation step");
                observerRetreatDeferred++;return;
            }
            boolean live=liveOriginalCoreForObserver(drop),supported=supportedCorePosition(hunter.player,after);
            boolean clear=outsideCorePickupColumn(hunter.player.getBoundingBox(),drop.getBoundingBox());
            boolean separate=!raidBody.getBoundingBox().intersects(hunter.player.getBoundingBox());
            boolean loaded=loadedCoreFootprint(hunter.player.getBoundingBox().minmax(hunter.player.getBoundingBox().move(0,-1.0E-4,0)));
            boolean collisionFree=loaded&&dungeon.noCollision(hunter.player,hunter.player.getBoundingBox());
            helper.assertTrue(live&&npcBefore.equals(npcAfter)&&coreBefore.equals(coreAfter)&&samePath&&sameMetadata
                    &&supported&&clear&&separate&&collisionFree&&after.equals(retreat.position())&&before.distanceToSqr(after)<=16
                    &&navigationSteps==navigationBefore+1&&custodyObserverSteps==observerStepsBefore+1,
                "Observer-only retreat preserves the exact native NPC, target, path reference/progress and original delayed core");
            var facts=new LinkedHashMap<String,Object>();
            facts.put("elapsed_ticks",now-startedTick);facts.put("custody_elapsed_ticks",now-stageTick);
            facts.put("search_ordinal",observerRetreatSearches);facts.put("navigation_step",navigationSteps);
            facts.put("observer_step",custodyObserverSteps);
            facts.put("player",hunter.player.getStringUUID());facts.put("npc_body",raidBody.getStringUUID());
            facts.put("core",drop.getStringUUID());facts.put("instance",instance.id().toString());
            facts.put("player_before",coordinates(before));facts.put("player_after",coordinates(after));
            facts.put("player_box_before",boxCoordinates(beforeBox));facts.put("player_box_after",boxCoordinates(hunter.player.getBoundingBox()));
            facts.put("core_box",boxCoordinates(drop.getBoundingBox()));facts.put("column",retreat.column());facts.put("floor_depth",retreat.depth());
            facts.put("candidates_checked",retreat.checked());facts.put("npc_before",npcBefore);facts.put("npc_after",npcAfter);
            facts.put("core_before",coreBefore);facts.put("core_after",coreAfter);
            facts.put("same_loaded_originals",live);facts.put("npc_path_reference_unchanged",samePath);facts.put("core_metadata_unchanged",sameMetadata);
            facts.put("supported",supported);facts.put("collision_free",collisionFree);facts.put("loaded_footprint",loaded);
            facts.put("column_clear",clear);facts.put("separate_from_npc",separate);observerRetreatMoves.add(java.util.Map.copyOf(facts));
            LogUtils.getLogger().info("HG_NPC_CORE_OBSERVER_RETREAT {}",new GsonBuilder().create().toJson(facts));
        }
        /** A controlled approach to the original delayed entity, never a direct
         * collection call. The same39 NPC slots must also preserve the native
         * room admission and leave the observer outside vanilla pickup reach. */
        CoreApproach coreApproach(ItemEntity drop){
            var candidates=new ArrayList<CoreApproach>();
            Vec3 currentObserver=hunter.player.position();
            var currentObserverBox=hunter.player.getBoundingBox();
            boolean observerReady=supportedCorePosition(hunter.player,currentObserver)
                &&outsideCorePickup(currentObserverBox,drop.getBoundingBox())&&outsideCorePickupColumn(currentObserverBox,drop.getBoundingBox());
            for(double height:new double[]{0,.5,1})for(var offset:List.of(
                    Vec3.ZERO,new Vec3(.8,0,0),new Vec3(-.8,0,0),new Vec3(0,0,.8),new Vec3(0,0,-.8),
                    new Vec3(1.5,0,0),new Vec3(-1.5,0,0),new Vec3(0,0,1.5),new Vec3(0,0,-1.5),
                    new Vec3(1,0,1),new Vec3(-1,0,1),new Vec3(1,0,-1),new Vec3(-1,0,-1))){
                var position=drop.position().add(offset).add(0,height,0);
                if(position.distanceToSqr(drop.position())>4||!supportedCorePosition(raidBody,position))continue;
                Vec3 eyes=position.add(0,raidBody.getEyeHeight(),0);
                if(!loadedCoreFootprint(new AABB(eyes,drop.getEyePosition())))continue;
                var sight=dungeon.clip(new net.minecraft.world.level.ClipContext(eyes,drop.getEyePosition(),
                    net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,raidBody));
                if(sight.getType()!=net.minecraft.world.phys.HitResult.Type.MISS)continue;
                var npcBox=raidBody.getBoundingBox().move(position.subtract(raidBody.position()));
                Vec3 observer=observerReady&&!npcBox.intersects(currentObserverBox)?currentObserver
                    :coreObserverPosition(position,drop.position(),currentObserver);
                var observerBox=hunter.player.getBoundingBox().move(observer.subtract(currentObserver));
                if(!supportedCorePosition(hunter.player,observer)||npcBox.intersects(observerBox)
                        ||!outsideCorePickup(observerBox,drop.getBoundingBox())||!outsideCorePickupColumn(observerBox,drop.getBoundingBox()))continue;
                candidates.add(new CoreApproach(position,observer));
            }
            return candidates.stream().min(java.util.Comparator.comparingDouble(candidate->candidate.npc().distanceToSqr(raidBody.position()))).orElse(null);
        }
        static boolean outsideCorePickup(AABB observer,AABB originalDrop){
            // This is the pinned ordinary Player.aiStep pickup query, not a new
            // pickup prohibition or a change to the original item's delay.
            return !observer.inflate(1,.5,1).intersects(originalDrop);
        }
        static boolean outsideCorePickupColumn(AABB observer,AABB originalDrop){
            var pickup=observer.inflate(1,.5,1);var column=originalDrop.inflate(CORE_OBSERVER_COLUMN_MARGIN,0,CORE_OBSERVER_COLUMN_MARGIN);
            return pickup.maxX<=column.minX||pickup.minX>=column.maxX||pickup.maxZ<=column.minZ||pickup.minZ>=column.maxZ;
        }
        static Vec3 coreObserverPosition(Vec3 npc,Vec3 drop,Vec3 currentObserver){
            Vec3 direction=new Vec3(npc.x-drop.x,0,npc.z-drop.z);
            if(direction.lengthSqr()<1.0E-8)direction=new Vec3(currentObserver.x-drop.x,0,currentObserver.z-drop.z);
            if(direction.lengthSqr()<1.0E-8)direction=new Vec3(1,0,0);
            // One derived observer per existing NPC slot; no Cartesian search.
            return npc.add(direction.normalize().scale(2.25));
        }
        boolean coreObserverReady(ItemEntity drop){
            return supportedCorePosition(hunter.player,hunter.player.position())
                &&outsideCorePickup(hunter.player.getBoundingBox(),drop.getBoundingBox())
                &&outsideCorePickupColumn(hunter.player.getBoundingBox(),drop.getBoundingBox());
        }
        boolean coreCollectorReady(ItemEntity drop){
            if(raidBody.distanceToSqr(drop)>4||!supportedCorePosition(raidBody,raidBody.position())
                    ||raidBody.getBoundingBox().intersects(hunter.player.getBoundingBox()))return false;
            var eyes=raidBody.getEyePosition();
            return loadedCoreFootprint(new AABB(eyes,drop.getEyePosition()))
                &&dungeon.clip(new net.minecraft.world.level.ClipContext(eyes,drop.getEyePosition(),
                    net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,raidBody))
                    .getType()==net.minecraft.world.phys.HitResult.Type.MISS;
        }
        boolean supportedCorePosition(Entity actor,Vec3 position){
            if(instance.rooms().stream().noneMatch(room->room.bounds().contains(BlockPos.containing(position))))return false;
            var body=actor.getBoundingBox().move(position.subtract(actor.position()));
            var supported=body.move(0,-1.0E-4,0);
            return loadedCoreFootprint(body.minmax(supported))&&dungeon.noCollision(actor,body)
                &&dungeon.getBlockCollisions(actor,supported).iterator().hasNext();
        }
        boolean loadedCoreFootprint(AABB box){
            int minX=((int)Math.floor(box.minX))>>4,maxX=((int)Math.floor(box.maxX))>>4;
            int minZ=((int)Math.floor(box.minZ))>>4,maxZ=((int)Math.floor(box.maxZ))>>4;
            if(maxX-minX>1||maxZ-minZ>1)return false;
            for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++)
                if(dungeon.getChunkSource().getChunkNow(x,z)==null)return false;
            return true;
        }
        /** Read loaded originals only; never loads a chunk or grants an exit. */
        void observeMissingReturn(String trigger){
            var row=new LinkedHashMap<String,Object>();
            row.put("scope","OBSERVATION_ONLY_NO_ACCEPTANCE");row.put("trigger",trigger);
            row.put("elapsed_native_ticks",home.getGameTime()-stageTick);
            row.put("player",coordinates(hunter.player.position()));row.put("npc",coordinates(raidBody.position()));
            row.put("native_player_has_system",net.solocraft.util.SystemPlayerAccess.hasSystem(hunter.player));
            row.put("native_exit",instance.exit().map(pos->java.util.List.of(pos.getX(),pos.getY(),pos.getZ())).orElse(java.util.List.of()));
            row.put("cached_instance_completed",instance.completed());
            row.put("cached_return_deferred",instance.returnPortalDeferred());
            row.put("cached_return_suppressed",instance.returnPortalSuppressed());
            row.put("boss_removed",boss.isRemoved());row.put("boss_alive",boss.isAlive());
            row.put("boss_tick_count",boss.tickCount);row.put("original_core_collected",core!=null);
            var original=originalDrops.stream().filter(drop->drop.getUUID().equals(originalDrop)).findFirst().orElse(null);
            var currentServices=SocietyServices.state(server);
            row.put("fixture_commerce_is_current",currentServices!=null&&currentServices.commerce()==commerce);
            row.put("actual_live_core_lot",originalDrop!=null&&currentServices!=null&&currentServices.commerce().lot(originalDrop)!=null);
            row.put("npc_no_ai",raidBody.isNoAi());row.put("npc_tick_count",raidBody.tickCount);
            row.put("npc_velocity",coordinates(raidBody.getDeltaMovement()));
            row.put("npc_has_live_target",raidBody.getTarget()!=null&&raidBody.getTarget().isAlive());
            row.put("native_active_roster_rows",hunter.player.getPersistentData().getList("hs_active_gate_npcs",Tag.TAG_COMPOUND).size());
            if(original!=null){
                row.put("original_drop",java.util.Map.of("position",coordinates(original.position()),"velocity",coordinates(original.getDeltaMovement()),
                    "loaded",dungeon.getEntity(original.getUUID())==original,"removed",original.isRemoved(),"alive",original.isAlive(),
                    "pickup_delay",original.hasPickUpDelay(),"npc_distance_squared",raidBody.distanceToSqr(original),
                    "npc_line_of_sight",raidBody.hasLineOfSight(original),"matches_original",ItemStack.matches(original.getItem(),originalCore)));
            }
            var portals=new ArrayList<java.util.Map<String,Object>>();var alternate=new ArrayList<java.util.List<Double>>();int inspected=0,scoped=0,total=0;
            for(var entity:dungeon.getAllEntities()){
                if(++inspected>1024)break;
                if(entity instanceof net.solocraft.entity.CartenonGateEntity&&alternate.size()<16)alternate.add(coordinates(entity.position()));
                if(entity instanceof Portal12Entity portal){
                    total++;boolean exact=portal.getPersistentData().getString("slr_dungeon_instance").equals(instance.id().toString());
                    if(exact)scoped++;
                    if(portals.size()<16)portals.add(java.util.Map.of("position",coordinates(portal.position()),
                            "same_instance",exact,"distance_squared",portal.distanceToSqr(hunter.player),
                            "removed",portal.isRemoved(),"ticks",portal.tickCount));
                }
            }
            row.put("loaded_entity_scan_limit",1024);row.put("loaded_entities_inspected",Math.min(inspected,1024));
            row.put("scan_truncated",inspected>1024);row.put("loaded_return_portals",total);
            row.put("loaded_native_cartenon_gate_positions",alternate);row.put("loaded_same_instance_portals",scoped);row.put("portal_details",portals);
            LogUtils.getLogger().info("HG_RETURN_PORTAL_OBSERVATION {}",new GsonBuilder().create().toJson(row));
        }
        @Override boolean afterDrops(long now)throws Exception{
            if(afterPhase==0)observeCustodyCombat(now);
            if(afterPhase==0&&now-stageTick>=4000){
                new NativeFailureObservation("npc_original_custody_combat",line->
                    org.slf4j.LoggerFactory.getLogger(NativeFailureObservation.class).info(line)).capture(()->{
                        var facts=new LinkedHashMap<String,Object>();var target=raidBody.getTarget();
                        facts.put("elapsed_native_ticks",now-stageTick);facts.put("native_combat_ticks",custodyCombatTicks);
                        facts.put("observer_steps",custodyObserverSteps);facts.put("collection_approaches",custodyCollectionApproaches);
                        facts.put("npc_uuid",raidBody.getStringUUID());facts.put("npc_position",coordinates(raidBody.position()));
                        facts.put("npc_health",java.util.List.of(raidBody.getHealth(),raidBody.getMaxHealth()));
                        facts.put("npc_velocity",coordinates(raidBody.getDeltaMovement()));facts.put("npc_navigation_done",raidBody.getNavigation().isDone());
                        facts.put("target_uuid",target==null?"none":target.getStringUUID());
                        facts.put("target_type",target==null?"none":net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()).toString());
                        facts.put("target_position",target==null?java.util.List.of():coordinates(target.position()));
                        facts.put("target_health",target==null?java.util.List.of():java.util.List.of(target.getHealth(),target.getMaxHealth()));
                        facts.put("target_ability_add",target!=null&&target.getPersistentData().getBoolean("slrdungeons_ability_add"));
                        facts.put("player_position",coordinates(hunter.player.position()));
                        facts.put("original_drop_uuid",originalDrop==null?"none":originalDrop.toString());
                        facts.put("original_core_lot_present",originalDrop!=null&&commerce.lot(originalDrop)!=null);
                        facts.put("navigation_steps",navigationSteps);facts.put("largest_navigation_step",largestNavigationStep);
                        facts.put("peak_fixture_tickets",peakFixtureTickets);return facts;
                    });
                observeMissingReturn("original_post_discovery_deadline");
            }
            // BEGIN NPC_ASSISTANCE_DECISION_DIAGNOSTIC
            if(now-stageTick>=4000)observeAssistanceDecisions(now);
            // END NPC_ASSISTANCE_DECISION_DIAGNOSTIC
            helper.assertTrue(now-stageTick<4000,"Native post-discovery custody completes within its bounded journey: "+status());
            if(afterPhase==0){
                helper.assertTrue(originalGateUnloaded&&gateAbsent(),"Both original boss death and delayed core pickup occur with the real source gate chunk still unloaded");
                var drop=originalDrops.stream().filter(value->value.getUUID().equals(originalDrop)
                    ||value.getItem().is(ArtifactContent.AEGIS_CORE.get())).findFirst().orElseThrow();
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
                }
                restoreOriginalHelperAi();
                maintainOriginalHelperChunks();
                core=commerce.lot(originalDrop);
                if(core==null){
                    // BEGIN NPC_ASSISTANCE_DECISION_DIAGNOSTIC
                    beginAssistanceDecision(now);
                    // END NPC_ASSISTANCE_DECISION_DIAGNOSTIC
                    if(assistanceDenied(AssistanceDecision.ORIGINAL_CORE_EARLY,!liveOriginalCoreForObserver(drop)))return false;
                    // The original native combat target must be allowed to
                    // settle. Clearing it or resetting this body every tick
                    // prevents real nearby enemies from being fought.
                    boolean fighting=raidBody.getTarget()!=null&&raidBody.getTarget().isAlive();
                    if(fighting)custodyCombatTicks++;
                    // BEGIN NPC_ASSISTANCE_DECISION_DIAGNOSTIC
                    if(!fighting)recordAssistanceDecision(AssistanceDecision.NO_LIVE_TARGET);
                    // END NPC_ASSISTANCE_DECISION_DIAGNOSTIC
                    if(assistanceDenied(AssistanceDecision.OBSERVER_RETREAT,!coreObserverReady(drop))){
                        retreatCoreObserver(drop,now);
                        return false; // The observer retreats before any NPC pickup search, even while the original is falling.
                    }
                    if(fighting)assistCurrentCommittedTarget(drop,now); // Any player approach yields until the next native tick.
                    else if(!coreCollectorReady(drop)){
                        var pickup=coreApproach(drop); // The same39 candidate slots, at most once this tick.
                        if(pickup!=null){
                            if(moveWithinOriginalParty(pickup.observer())){
                                raidBody.getNavigation().stop();
                                raidBody.teleportTo(pickup.npc().x,pickup.npc().y,pickup.npc().z);
                                raidBody.setDeltaMovement(Vec3.ZERO);custodyCollectionApproaches++;
                            }
                        }
                    }
                }
                if(core==null){
                    if(!observedUncollectedCore&&now-stageTick>=40){observedUncollectedCore=true;observeMissingReturn("first_uncollected_original_core");}
                    return false; // The production native entity tick performs collection.
                }
                helper.assertTrue(drop.isRemoved()&&drop.getItem().isEmpty()&&core.owner.equals(Owner.hunter(finder()))
                    &&ItemStack.matches(originalCore,read(core))&&hunter.player.getInventory().countItem(ArtifactContent.AEGIS_CORE.get())==0
                    &&!UniqueAegisLedger.get(server).issued(),
                    "The NPC physically collects the sole original before the player; the raid body cannot restore it from a nonexistent home lease");
                if(corePickupTick==0)corePickupTick=home.getGameTime();
                // BEGIN NPC_ASSISTANCE_DECISION_DIAGNOSTIC
                // Retain the same bounded accounting when native collection
                // succeeds before the deadline; the observer emits only once.
                observeAssistanceDecisions(now);
                // END NPC_ASSISTANCE_DECISION_DIAGNOSTIC
                // The native instance owns its exit. A generated boss room may
                // lie beyond an arbitrary player-centered 192-block query.
                var exit=instance.exit().orElseThrow();
                // Preserve the original nearby duplicate-detection scope too.
                var portals=new ArrayList<>(dungeon.getEntitiesOfClass(Portal12Entity.class,hunter.player.getBoundingBox().inflate(192),
                    value->value.getPersistentData().getString("slr_dungeon_instance").equals(instance.id().toString())));
                for(var nativeExit:dungeon.getEntitiesOfClass(Portal12Entity.class,new AABB(exit).inflate(8),
                        value->value.getPersistentData().getString("slr_dungeon_instance").equals(instance.id().toString())))
                    if(!portals.contains(nativeExit))portals.add(nativeExit);
                if(portals.isEmpty()){
                    if(!observedMissingReturn){observedMissingReturn=true;observeMissingReturn("first_empty_original_192_block_query");}
                    return false;
                }
                helper.assertTrue(portals.size()==1,"Native boss completion creates one original scoped return portal");
                if(!moveWithinOriginalParty(portals.getFirst().position()))return false;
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
            helper.assertTrue(assistanceOriginCaptures==1&&!assistanceOriginOverflow&&assistanceOriginDeath==observedDeath
                    &&assistanceOriginDeath!=null&&!assistanceOriginDeath.isCanceled()&&assistanceOriginIncomplete&&assistanceOriginKeepFloor
                    &&assistanceOriginTick>gateUnloadTick&&assistanceOriginTick<=stageTick,
                "The complete bounded committed-body capture binds the same final original death, including the zero-input case");
            helper.assertTrue(abilityOriginsHealthy()&&abilitySuccessfulCalls==abilityEdges.size()
                    &&abilityCompletedCalls==abilitySuccessfulCalls+abilityFailedCalls
                    &&abilityRoots.values().stream().allMatch(root->root.body().getType()==root.type()
                        &&root.id().equals(root.body().getUUID())&&(!root.boss()||root.body()==boss))
                    &&custodyObserverSteps==observerRetreatMoves.size()+playerApproachMoves.size(),
                "Every rooted native spawn call and every observer-only move is complete, bounded and honestly receipted");
            var claim=UniqueAegisLedger.get(server).current().orElseThrow();var discovery=UniqueAegisLedger.get(server).discovery().orElseThrow();
            var row=new LinkedHashMap<String,Object>();
            row.put("schema",1);row.put("test",TEST);row.put("scope","native_npc_first_aegis_acquisition");row.put("status","pass");
            row.put("fresh_world_run",runId.toString());row.put("world_directory",runDirectory());
            row.put("original_native_spawn_observed",originalNativeBosses.contains(boss)||reloadedNativeBosses.contains(boss));
            row.put("original_native_body_reloaded",reloadedNativeBosses.contains(boss));
            row.put("native_keepalive_responses",nativeKeepAliveResponses);
            row.put("native_public_party_admission",true);row.put("native_helper_spawn_observed",nativeHelpers.contains(raidBody));
            row.put("native_party_class_preparation",java.util.Map.of(
                "policy","eight_native_s_profiles_with_diverse_class_inputs","count",preparedNativeClasses.size(),
                "classes",preparedNativeClasses,"finder_class",finderProfile.hunterClass));
            row.put("native_player_participant",hunter.player.getStringUUID());row.put("npc_profile",finder().toString());row.put("npc_raid_body",raidBody.getStringUUID());
            row.put("npc_rank",finderProfile.rank);row.put("npc_power",finderProfile.power);row.put("npc_system_or_god_access_granted",false);
            row.put("controlled_entrant_and_helpers",true);row.put("nonwinning_helpers_ai_paused",bossHelperIsolationConfirmed);
            var helperAi=new LinkedHashMap<String,Object>();
            helperAi.put("pause_scope","original_boss_combat");
            helperAi.put("restoration_policy","captured_original_state_after_attributed_death_and_authority_controls");
            helperAi.put("captured_elapsed_ticks",helperAiPausedAt-startedTick);
            helperAi.put("verified_death_elapsed_ticks",stageTick-startedTick);
            helperAi.put("restored_elapsed_ticks",helperAiRestoredAt-startedTick);
            helperAi.put("original_party",capturedHelperParty.toString());
            helperAi.put("retired_control_body",retiredOriginalHelper.getStringUUID());
            helperAi.put("records",List.copyOf(helperAiRestoration));row.put("nonwinning_helper_ai",helperAi);
            row.put("helper_survival_control","exact_native_body_incoming_damage_cancellation");
            row.put("helper_survival_interventions",protectedIncomingHits);row.put("helper_survival_damage_types",List.copyOf(protectedDamageTypes));
            row.put("fixture_loaded_chunks",tickets.size());
            row.put("peak_fixture_loaded_chunks",peakFixtureTickets);row.put("original_helper_entry_chunks",originalEntryChunks.size());
            row.put("navigation_tickets_released",navigationTicketsReleased);
            row.put("original_helper_preserved_during_navigation",admittedParty.body().equals(raidBody.getUUID()));
            row.put("controlled_navigation_steps",navigationSteps);row.put("maximum_player_navigation_step",largestNavigationStep);
            var assistance=new LinkedHashMap<String,Object>();
            assistance.put("policy","stationary_original_player_melee_current_rooted_native_nonboss");
            assistance.put("attack_limit",CORE_ASSISTANCE_LIMIT);assistance.put("minimum_interval_ticks",CORE_ASSISTANCE_INTERVAL);
            assistance.put("custody_tick_limit",4000);assistance.put("attempts",assistanceAttempts);
            assistance.put("attack_events",assistanceAttackEvents);assistance.put("canceled_inputs",assistanceCanceledInputs);
            assistance.put("damage_events",assistanceDamageEvents);assistance.put("attributed_damage",assistanceAttributedDamage);
            assistance.put("target_deaths",assistanceTargetDeaths);assistance.put("records",List.copyOf(assistanceRecords));
            assistance.put("committed_origin",assistanceOriginReceipt());
            assistance.put("native_ability_origins",abilityOriginReceipt());
            row.put("core_player_assistance",assistance);
            var playerApproach=new LinkedHashMap<String,Object>();
            playerApproach.put("policy","bounded_player_approach_to_exact_current_rooted_target");
            playerApproach.put("directions",8);playerApproach.put("radii",CORE_APPROACH_RADII);playerApproach.put("floor_levels",14);
            playerApproach.put("candidate_limit",CORE_APPROACH_CANDIDATES);playerApproach.put("move_limit",CORE_APPROACH_MOVE_LIMIT);
            playerApproach.put("search_limit",CORE_APPROACH_SEARCH_LIMIT);playerApproach.put("custody_tick_limit",4000);
            playerApproach.put("searches",playerApproachSearches);playerApproach.put("unavailable",playerApproachUnavailable);
            playerApproach.put("deferred",playerApproachDeferred);playerApproach.put("max_candidates_checked",playerApproachMaxCandidates);
            playerApproach.put("observer_only_steps",playerApproachMoves.size());playerApproach.put("moves",List.copyOf(playerApproachMoves));
            row.put("core_player_approach",playerApproach);
            var observer=new LinkedHashMap<String,Object>();
            observer.put("policy","independent_supported_observer_retreat_from_original_core_column");
            observer.put("columns",8);observer.put("floor_levels",14);observer.put("candidate_limit",112);
            observer.put("original_npc_pickup_slots",39);observer.put("custody_tick_limit",4000);
            observer.put("horizontal_margin",CORE_OBSERVER_COLUMN_MARGIN);observer.put("searches",observerRetreatSearches);
            observer.put("unavailable",observerRetreatUnavailable);observer.put("deferred",observerRetreatDeferred);
            observer.put("max_candidates_checked",observerRetreatMaxCandidates);observer.put("observer_only_steps",custodyObserverSteps);
            observer.put("lair_min",List.of(lair.bounds().min().getX(),lair.bounds().min().getY(),lair.bounds().min().getZ()));
            observer.put("lair_max",List.of(lair.bounds().max().getX(),lair.bounds().max().getY(),lair.bounds().max().getZ()));
            observer.put("moves",List.copyOf(observerRetreatMoves));row.put("core_observer_retreat",observer);
            row.put("npc_melee_geometry_policy","recheck_native_geometry_within_original_combat_budget");
            row.put("npc_melee_geometry_unavailable_observations",unavailableMeleeObservations);row.put("npc_melee_geometry_recoveries",meleeGeometryRecoveries);
            row.put("first_unavailable_melee_geometry",firstUnavailableMeleeGeometry);row.put("first_melee_geometry_recovery_elapsed_ticks",firstMeleeGeometryRecovery);
            row.put("npc_altar_geometry_policy","recheck_native_geometry_within_original_combat_budget");
            row.put("npc_altar_geometry_unavailable_observations",unavailableAltarObservations);row.put("npc_altar_geometry_recoveries",altarGeometryRecoveries);
            row.put("first_unavailable_altar_geometry",firstUnavailableAltarGeometry);row.put("first_altar_geometry_recovery_elapsed_ticks",firstAltarGeometryRecovery);
            row.put("native_combat_tick_limit",10_000);row.put("native_npc_attack_limit",400);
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
            // Keep every bounded input receipt inside the original byte cap;
            // whitespace is not evidence and no record is truncated to fit.
            String encoded=new GsonBuilder().create().toJson(row)+"\n";
            helper.assertTrue(encoded.getBytes(java.nio.charset.StandardCharsets.UTF_8).length<=2*1024*1024,
                "Complete original NPC evidence, including every observer move, retains the existing two-MiB bound");
            Files.writeString(EVIDENCE,encoded);
            LogUtils.getLogger().info("HG_NPC_AEGIS_ACQUISITION_PASS {}",row);
        }
        @Override String status(){return super.status()+" npcPhase="+afterPhase+" altarStrikes="+altarStrikes+" helpers="+nativeHelpers.size()
            +" altarGeometryUnavailable="+unavailableAltarObservations+" altarGeometryRecoveries="+altarGeometryRecoveries
            +" playerAssistance="+assistanceAttempts+" playerApproaches="+playerApproachMoves.size()
            +" nativeAbilityCalls="+abilityCalls.size()+" nativeAbilityEdges="+abilityEdges.size()
            +" nativeAbilityPending="+(abilityCalls.size()-abilityCompletedCalls)+" nativeAbilityOverflow="+abilityOriginOverflow
            +" nativeAbilityFault="+(!abilityOriginFault.equals("none")?abilityOriginFault:abilitySpawnScope==null?"scope_missing":abilitySpawnScope.failure())
            +" raidBody="+(raidBody==null?"none":raidBody.getStringUUID()+" health="+raidBody.getHealth()+" removed="+raidBody.getRemovalReason())
            +" nativeBodyLoaded="+(raidBody!=null&&dungeon!=null&&dungeon.getEntity(raidBody.getUUID())==raidBody);}
        @Override public void close(){
            activeAssistance=null;
            if(abilitySpawnScope!=null)abilitySpawnScope.close();
            if(assistanceAttackObserver!=null)NeoForge.EVENT_BUS.unregister(assistanceAttackObserver);
            if(assistanceDamageObserver!=null)NeoForge.EVENT_BUS.unregister(assistanceDamageObserver);
            if(custodyHelperDamageObserver!=null)NeoForge.EVENT_BUS.unregister(custodyHelperDamageObserver);
            if(assistanceOriginObserver!=null)NeoForge.EVENT_BUS.unregister(assistanceOriginObserver);
            if(coreTrace!=null)coreTrace.close();
            if(coreDropObserver!=null)NeoForge.EVENT_BUS.unregister(coreDropObserver);
            if(coreRemovalObserver!=null)NeoForge.EVENT_BUS.unregister(coreRemovalObserver);
            if(corePickupPreObserver!=null)NeoForge.EVENT_BUS.unregister(corePickupPreObserver);
            if(corePickupPostObserver!=null)NeoForge.EVENT_BUS.unregister(corePickupPostObserver);
            if(coreTickObserver!=null)NeoForge.EVENT_BUS.unregister(coreTickObserver);
            if(helperObserver!=null)NeoForge.EVENT_BUS.unregister(helperObserver);
            if(helperRemovalObserver!=null)NeoForge.EVENT_BUS.unregister(helperRemovalObserver);
            if(helperSurvivalControl!=null)NeoForge.EVENT_BUS.unregister(helperSurvivalControl);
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
