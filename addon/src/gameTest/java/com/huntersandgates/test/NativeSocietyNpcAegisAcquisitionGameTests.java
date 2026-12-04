package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.equipment.ArtifactContent;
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
        java.util.Map<String,Object> firstUnavailableAltarGeometry=java.util.Map.of();
        int unavailableAltarObservations,altarGeometryRecoveries;
        long firstAltarGeometryRecovery=-1;
        boolean waitingForAltarGeometry;
        long lastAltarStandOffTick=Long.MIN_VALUE;
        int altarStandOffMoves;
        double largestAltarStandOffPlayerStep,largestAltarStandOffFinderStep;
        boolean altarNavigationLogged;
        java.util.Map<String,Object> firstAltarStandOff=java.util.Map.of(),lastAltarStandOff=java.util.Map.of();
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
        long lastEntrantAttack=-1;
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
            var retained=new java.util.HashSet<Long>(originalEntryChunks);
            retained.add(destination);retained.add(hunter.player.chunkPosition().toLong());retained.add(raidBody.chunkPosition().toLong());
            if(lair!=null)for(int x=lair.bounds().min().getX()>>4;x<=lair.bounds().max().getX()>>4;x++)
                for(int z=lair.bounds().min().getZ()>>4;z<=lair.bounds().max().getZ()>>4;z++)retained.add(ChunkPos.asLong(x,z));
            helper.assertTrue(retained.size()<=16,"The complete original entry, boss and next-move footprints fit the unchanged sixteen-ticket bound");
            for(long key:List.copyOf(tickets.keySet()))if(!retained.contains(key)&&!tickets.get(key)){
                var old=new ChunkPos(key);dungeon.setChunkForced(old.x,old.z,false);tickets.remove(key);navigationTicketsReleased++;
            }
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
            return !altar.isRemoved()&&altar.level()==dungeon&&dungeon.getEntity(altar.getUUID())==altar
                &&DivineAltars.interaction(god,target.index())==altar
                &&dungeon.areEntitiesLoaded(altar.chunkPosition().toLong())&&dungeon.isPositionEntityTicking(altar.blockPosition());
        }
        boolean clearAltarVolume(Entity moving,net.minecraft.world.phys.AABB volume){
            var min=BlockPos.containing(volume.minX,volume.minY,volume.minZ);
            var max=BlockPos.containing(Math.nextDown(volume.maxX),Math.nextDown(volume.maxY),Math.nextDown(volume.maxZ));
            if(!lair.bounds().contains(min)||!lair.bounds().contains(max))return false;
            for(int x=min.getX()>>4;x<=max.getX()>>4;x++)for(int z=min.getZ()>>4;z<=max.getZ()>>4;z++)
                if(!dungeon.areEntitiesLoaded(ChunkPos.asLong(x,z))
                        ||!dungeon.isPositionEntityTicking(new BlockPos(x<<4,min.getY(),z<<4)))return false;
            return dungeon.noCollision(moving,volume);
        }
        boolean clearAltarPlayerPoint(net.minecraft.world.phys.AABB volume,Entity originalAltar){
            if(!clearAltarVolume(hunter.player,volume))return false;
            return dungeon.getEntities(hunter.player,volume,other->other!=originalAltar&&!other.isSpectator()
                &&other.isPickable()&&other.getBoundingBox().intersects(volume)).isEmpty();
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
            var aim=altarAim(altar,eyes,center);var direction=aim.subtract(eyes).normalize();
            net.minecraft.world.phys.BlockHitResult block;Vec3 end;
            if(actualPlayerAim){
                hunter.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,aim);
                eyes=hunter.player.getEyePosition();direction=hunter.player.getViewVector(1);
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
                if(!clearAltarPlayerPoint(moved,altar)){counts[2]++;local[2]++;continue;}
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
            var before=hunter.player.position();var delta=choice.position().subtract(before);double distance=delta.length();
            var next=distance<.001?before:before.add(delta.scale(Math.min(4,distance)/distance));var step=next.subtract(before);
            if(!clearAltarPlayerPoint(hunter.player.getBoundingBox().move(step),choice.target().body())
                    ||!clearAltarVolume(hunter.player,hunter.player.getBoundingBox().expandTowards(step)))return false;
            var bodyBefore=raidBody.position();var targetBefore=raidBody.getTarget();boolean aiBefore=raidBody.isNoAi();
            boolean arrived=moveWithinOriginalParty(choice.position(),false);
            helper.assertTrue(raidBody.position().equals(bodyBefore)&&raidBody.getTarget()==targetBefore&&raidBody.isNoAi()==aiBefore,
                "Ordinary altar aiming and player-only movement leave the original native finder position, target and AI unchanged");
            return arrived;
        }
        double altarStandOffScore(Vec3 position,List<AltarTarget> altars){
            return altars.stream().mapToDouble(value->value.body().getBoundingBox().distanceToSqr(position)).min().orElse(0);
        }
        void ordinaryAltarStandOff(DungeonMobEntity god,List<AltarTarget> altars,long now)throws Exception{
            if(altars.isEmpty()||DivineAltars.isOpen(god)||(lastAltarStandOffTick!=Long.MIN_VALUE&&now-lastAltarStandOffTick<20)
                    ||lastNavigationTick==now)return;
            var playerBefore=hunter.player.position();var finderBefore=raidBody.position();
            double currentScore=altarStandOffScore(playerBefore,altars),currentBossDistance=boss.getBoundingBox().distanceToSqr(playerBefore);
            Vec3 selected=null;double bestScore=currentScore,bestBossDistance=currentBossDistance;
            for(var offset:List.of(new Vec3(1,0,0),new Vec3(-1,0,0),new Vec3(0,0,1),new Vec3(0,0,-1),
                    new Vec3(1,0,1),new Vec3(-1,0,1),new Vec3(1,0,-1),new Vec3(-1,0,-1))){
                var desired=playerBefore.add(offset.normalize().scale(4));var delta=desired.subtract(playerBefore);double distance=delta.length();
                var next=playerBefore.add(delta.scale(Math.min(4,distance)/distance));
                var playerDelta=next.subtract(playerBefore);var finderDelta=next.subtract(finderBefore);
                var playerBox=hunter.player.getBoundingBox().move(playerDelta);var finderBox=raidBody.getBoundingBox().move(finderDelta);
                if(!clearAltarPlayerPoint(playerBox,null)||!clearAltarVolume(hunter.player,hunter.player.getBoundingBox().expandTowards(playerDelta))
                        ||!clearAltarVolume(raidBody,finderBox)||!clearAltarVolume(raidBody,raidBody.getBoundingBox().expandTowards(finderDelta))
                        ||finderBox.intersects(boss.getBoundingBox()))continue;
                double score=altarStandOffScore(next,altars),bossDistance=boss.getBoundingBox().distanceToSqr(next);
                if(score<=currentScore||bossDistance<=currentBossDistance)continue;
                if(selected==null||score>bestScore||(score==bestScore&&bossDistance>bestBossDistance)){
                    selected=desired;bestScore=score;bestBossDistance=bossDistance;
                }
            }
            if(selected==null)return;
            moveWithinOriginalParty(selected,true);
            if(hunter.player.position().equals(playerBefore))return;
            double playerStep=hunter.player.position().distanceTo(playerBefore),finderStep=raidBody.position().distanceTo(finderBefore);
            lastAltarStandOffTick=now;altarStandOffMoves++;
            largestAltarStandOffPlayerStep=Math.max(largestAltarStandOffPlayerStep,playerStep);
            largestAltarStandOffFinderStep=Math.max(largestAltarStandOffFinderStep,finderStep);
            var facts=new LinkedHashMap<String,Object>();facts.put("game_time",now);facts.put("move",altarStandOffMoves);
            facts.put("elapsed_ticks",now-startedTick);facts.put("combat_elapsed_ticks",now-stageTick);
            facts.put("instance",instance.id().toString());facts.put("player",hunter.player.getStringUUID());
            facts.put("npc_body",raidBody.getStringUUID());facts.put("boss",boss.getStringUUID());
            facts.put("player_before",coordinates(playerBefore));facts.put("player_after",coordinates(hunter.player.position()));
            facts.put("finder_before",coordinates(finderBefore));facts.put("finder_after",coordinates(raidBody.position()));
            facts.put("player_displacement",playerStep);facts.put("finder_displacement",finderStep);
            facts.put("player_step_cap",4);facts.put("finder_step_claimed_to_obey_player_cap",false);
            facts.put("altar_distance_score_before",currentScore);facts.put("altar_distance_score_after",altarStandOffScore(hunter.player.position(),altars));
            facts.put("boss_position",coordinates(boss.position()));facts.put("boss_alive",boss.isAlive());
            facts.put("native_window_open",DivineAltars.isOpen(god));facts.put("ticket_count",tickets.size());
            lastAltarStandOff=java.util.Map.copyOf(facts);if(firstAltarStandOff.isEmpty())firstAltarStandOff=lastAltarStandOff;
        }
        void logAltarNavigation(){
            if(altarNavigationLogged||stage<4)return;altarNavigationLogged=true;
            try{
                var facts=new LinkedHashMap<String,Object>();facts.put("source_commit",System.getenv().getOrDefault("GITHUB_SHA","local"));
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
                var altars=originalLiveAltars(god);var choice=altarApproach(god,altars);
                if(choice==null){ordinaryAltarStandOff(god,altars,now);return;}
                if(!moveToOriginalAltar(choice)||!originalAltarReady(god,choice.target()))return;
                var altar=choice.target().body();
                if(!clearAltarPlayerPoint(hunter.player.getBoundingBox(),altar))return;
                var selected=originalAltarRay(altar,hunter.player.position(),choice.centerAim(),true);
                boolean reachable=hunter.player.canInteractWithEntity(altar,0);
                if(!reachable||!selected.selectable())return;
                helper.assertTrue(reachable&&selected.selectable()&&DivineAltars.interaction(god,choice.target().index())==altar,
                    "Every native altar strike comes from a real player in unchanged reach and selects the exact original interaction body before any native block or entity obstruction");
                hunter.player.attack(altar);altarStrikes++;return;
            }
            if(lastAttack!=Long.MIN_VALUE&&now-lastAttack<20)return;
            if(!approachForNpcMelee(false))return;
            helper.assertTrue(!GodDominion.refuses(god,raidBody.damageSources().mobAttack(raidBody)),
                "The untouched native altar window permits this actual original NPC melee: open="+DivineAltars.isOpen(god)+" "+status());
            lastAttack=now;attacks++;raidBody.doHurtTarget(boss);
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
            boolean markerInLair=markerPresent&&lair.bounds().contains(originalMarkers.getFirst().position());
            boolean postBoss=stage==5&&afterPhase==0&&realDeaths==1&&realDrops==1&&boss.isDeadOrDying()&&companionsResumed;
            boolean nonboss=target instanceof DungeonMobEntity nativeMob&&nativeMob.tier()!=MobTier.BOSS
                &&target!=boss&&!originalNativeBosses.contains(target);
            boolean current=raidBody.getTarget()==target,alive=target.isAlive()&&!target.isRemoved();
            boolean loaded=target.level()==dungeon&&dungeon.getEntity(target.getUUID())==target;
            boolean ready=dungeon.areEntitiesLoaded(target.chunkPosition().toLong())&&dungeon.isPositionEntityTicking(target.blockPosition());
            boolean sameLair=lair.bounds().contains(target.blockPosition());
            boolean hostile=HunterThreatRules.isHostile(raidBody,target)&&!hunter.player.isAlliedTo(target)&&target.isAttackable();
            String reason=!postBoss?"not_original_post_boss_phase":!nonboss?"not_native_nonboss":!current?"not_current_finder_target":
                !alive?"not_live_target":!loaded?"not_exact_loaded_target":!ready?"target_not_ticking":!sameLair?"outside_original_lair":
                !hostile?"not_native_hostile":!scopeHealthy?"native_spawn_observer_unhealthy":
                !runtimeSpawn&&!witnessedAdd?"no_original_native_spawn_provenance":
                !originalInstance?"wrong_or_absent_native_instance":originalRecord==null?"no_original_native_encounter":
                !markerPresent?"no_unique_original_native_marker":!markerInLair?"original_marker_outside_lair":"eligible";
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
            facts.put("current_finder_target",current);facts.put("alive",alive);facts.put("exact_loaded",loaded);
            facts.put("entity_ticking",ready);facts.put("same_lair",sameLair);facts.put("native_hostile",hostile);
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
            if(!lair.bounds().contains(min)||!lair.bounds().contains(max)
                    ||!horizontallyClearOfOriginalCore(volume,drop.getBoundingBox()))return false;
            for(int x=min.getX()>>4;x<=max.getX()>>4;x++)for(int z=min.getZ()>>4;z<=max.getZ()>>4;z++)
                if(!dungeon.areEntitiesLoaded(ChunkPos.asLong(x,z))
                        ||!dungeon.isPositionEntityTicking(new BlockPos(x<<4,min.getY(),z<<4)))return false;
            return dungeon.noCollision(hunter.player,volume);
        }
        Vec3 entrantApproach(LivingEntity target,ItemEntity drop){
            var before=hunter.player.position();var bounds=target.getBoundingBox();
            double radius=Math.max(bounds.getXsize(),bounds.getZsize())*.5+hunter.player.getBbWidth()*.5+.5;
            double range=hunter.player.entityInteractionRange();var candidates=new ArrayList<Vec3>();
            for(double height:new double[]{0,.75,1.5})for(var offset:List.of(
                    new Vec3(radius,0,0),new Vec3(-radius,0,0),new Vec3(0,0,radius),new Vec3(0,0,-radius),
                    new Vec3(radius,0,radius),new Vec3(-radius,0,radius),new Vec3(radius,0,-radius),new Vec3(-radius,0,-radius))){
                var candidate=target.position().add(offset).add(0,height,0);var delta=candidate.subtract(before);
                var eye=candidate.add(0,hunter.player.getEyeHeight(),0);
                if(bounds.distanceToSqr(eye)>=range*range||!clearEntrantVolume(hunter.player.getBoundingBox().move(delta),drop)
                        ||!clearEntrantVolume(hunter.player.getBoundingBox().expandTowards(delta),drop))continue;
                var sight=dungeon.clip(new net.minecraft.world.level.ClipContext(eye,target.getEyePosition(),
                    net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,hunter.player));
                if(sight.getType()==net.minecraft.world.phys.HitResult.Type.MISS)candidates.add(candidate);
            }
            return candidates.stream().min(java.util.Comparator.comparingDouble(value->value.distanceToSqr(before))).orElse(null);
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
                var candidate=entrantApproach(target,drop);
                if(candidate==null){entrantCombatObservation.waiting("no_safe_player_approach");return;}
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
            if(hunter.player.getAttackStrengthScale(.5F)<1||lastEntrantAttack>=0&&now-lastEntrantAttack<20){
                entrantCombatObservation.waiting("original_attack_cooldown");return;
            }
            helper.assertTrue(hunter.player.getInventory().countItem(ArtifactContent.AEGIS_CORE.get())==0
                    &&hunter.player.getMainHandItem().is(ArtifactContent.GUARDIAN_PENDANT.get())
                    &&ItemStack.matches(prerequisiteFrame,hunter.player.getOffhandItem()),
                "Post-boss assistance uses only the entrant's existing pendant and prerequisite frame without taking the original core");
            entrantCombatObservation.begin(target,now-stageTick,lastEntrantAttack<0?-1:now-lastEntrantAttack,
                guard.facts(),horizontallyClearOfOriginalCore(hunter.player.getBoundingBox(),drop.getBoundingBox()));
            lastEntrantAttack=now;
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
                row.put("source_commit",System.getenv("GITHUB_SHA")==null?"local":System.getenv("GITHUB_SHA"));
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
            if(custodyDiagnosticStarted<0)custodyDiagnosticStarted=System.nanoTime();
            if(now-stageTick>=4000)custodySnapshot(now,true);
            helper.assertTrue(now-stageTick<4000,"Native post-discovery custody completes within its bounded journey: "+status());
            if(afterPhase==0){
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
                if(core==null){
                    keepPlayerClearOfOriginalCore(drop);
                    var nativeTarget=raidBody.getTarget();
                    boolean nativeCombatActive=nativeTarget!=null&&nativeTarget.isAlive();
                    if(nativeCombatActive)assistOriginalNonbossCombat(nativeTarget,drop,now);
                    // The original collector refuses live combat. Let its unchanged native AI
                    // finish that combat instead of clearing the target and undoing its chase.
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
                entrantCombatObservation.close();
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
            logAltarNavigation();
            if(spawnProvenance!=null)spawnProvenance.close();
            if(entrantCombatObservation!=null)entrantCombatObservation.close();
            if(coreCollectionObservation!=null)coreCollectionObservation.close();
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
