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
import net.minecraft.world.entity.item.ItemEntity;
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
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.entity.HunterEntity;
import net.solocraft.entity.Portal12Entity;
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
        final Set<HunterEntity> nativeHelpers=java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        final Set<Long> originalEntryChunks=new java.util.HashSet<>();
        Consumer<EntityJoinLevelEvent> helperObserver;
        Consumer<EntityLeaveLevelEvent> helperRemovalObserver;
        Consumer<ItemEntityPickupEvent.Post> originalPickupObserver;
        UUID originalCorePlayerPicker;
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
        boolean entryTicketsReleased,originalGateUnloaded,loadedGateContradictionDenied,missingWitnessDenied;
        boolean copiedBodyDenied,discardedBodyWitnessDenied,deadRosterDenied,duplicateRosterDenied,missingParticipantDenied,staleSessionDenied;
        boolean fundedEscrowReloaded,restoredEscrowReloaded,npcLedgerReloaded,retiredOriginalDenied;
        HunterEntity revokedHelper;
        long gateUnloadTick,corePickupTick;
        long recoveryCycleBefore,recoveryCycleAfter,frameListedCycle;
        int returnInjuryDays,recoveryCycles;
        boolean returnInjured,returnRecoveryChecked,originalFrameHeldUntilRecovery;
        ItemStack usedBearer,prerequisiteFrame;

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
                if(event.getLevel()==dungeon&&event.getEntity() instanceof ItemEntity drop
                        &&originalDrops.stream().anyMatch(original->original==drop)
                        &&(drop.getUUID().equals(originalDrop)||drop.getItem().is(ArtifactContent.AEGIS_CORE.get())))
                    observeOriginalCustody("original_drop_leaving",drop,java.util.Map.of());
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,EntityLeaveLevelEvent.class,helperRemovalObserver);
            originalPickupObserver=event->{
                var drop=event.getItemEntity();
                if(drop.level()==dungeon&&originalDrops.stream().anyMatch(original->original==drop)
                        &&event.getOriginalStack().is(ArtifactContent.AEGIS_CORE.get())){
                    originalCorePlayerPicker=event.getPlayer().getUUID();
                    observeOriginalCustody("original_drop_player_pickup",drop,java.util.Map.of(
                        "picker",event.getPlayer().getUUID(),"picker_is_original_entrant",event.getPlayer()==hunter.player,
                        "picked_original_item",net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(event.getOriginalStack().getItem()).toString(),
                        "picked_original_count",event.getOriginalStack().getCount()));
                }
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,ItemEntityPickupEvent.Post.class,originalPickupObserver);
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
            admittedParty=NativeAegisDiscovery.npcParty(raidBody,instance.id());
            helper.assertTrue(admittedParty!=null
                    &&!instance.participants().contains(finderProfile.hunterId),
                "The exact helper is authorized through the actual player participant and native roster, without adding an NPC participant");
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
            long now=home.getGameTime();if(lastNavigationTick==now)return false;
            double step=Math.min(4,distance);
            Vec3 next=hunter.player.position().add(delta.scale(step/distance));
            var chunk=new ChunkPos(BlockPos.containing(next));releaseOldNavigationTickets(chunk.toLong());force(chunk.x,chunk.z);
            if(!dungeon.areEntitiesLoaded(chunk.toLong())||!dungeon.isPositionEntityTicking(BlockPos.containing(next)))return false;
            super.move(next);
            // Keep this exact original body in the prepared footprint, so its
            // ordinary FollowOwnerGoal never jumps into an untracked section.
            // This is navigation only: no body recreation, AI privilege or
            // native transition-state override is used.
            raidBody.getNavigation().stop();raidBody.teleportTo(next.x,next.y,next.z);raidBody.setDeltaMovement(Vec3.ZERO);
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
        boolean observedMissingReturn,observedUncollectedCore,observedMissingCoreWaitingGeometry;
        boolean observedCoreWaitingRejection,observedCoreWaitingSelection;
        int coreWaitingMoves,coreOutsidePlayerPickupChecks;
        final List<java.util.Map<String,Object>> postDiscoveryObservations=new ArrayList<>();
        final List<java.util.Map<String,Object>> originalCustodyObservations=new ArrayList<>();
        final List<java.util.Map<String,Object>> coreWaitingObservations=new ArrayList<>();
        int omittedOriginalCustodyObservations;

        /** Only actual original-core events are retained, including collection
         * that empties the stack before removal. Never alter pickup or custody. */
        void observeOriginalCustody(String trigger,ItemEntity drop,java.util.Map<String,Object> event){
            try{
                if(originalCustodyObservations.size()>=16){omittedOriginalCustodyObservations++;writePostDiscoveryObservations();return;}
                var row=new LinkedHashMap<String,Object>();row.put("trigger",trigger);row.put("event",event);
                row.put("world_tick",home.getGameTime());row.put("stage",stage);row.put("npc_phase",afterPhase);
                row.put("drop_uuid",drop.getUUID());row.put("original_core_uuid",originalDrop);
                row.put("drop_position",coordinates(drop.position()));row.put("drop_tick_count",drop.tickCount);
                row.put("removed",drop.isRemoved());row.put("removal_reason",String.valueOf(drop.getRemovalReason()));
                row.put("registered_same_entity",dungeon.getEntity(drop.getUUID())==drop);
                row.put("remaining_item",net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(drop.getItem().getItem()).toString());
                row.put("remaining_count",drop.getItem().getCount());row.put("matches_original_core",originalCore!=null&&ItemStack.matches(drop.getItem(),originalCore));
                var nativeItem=new CompoundTag();drop.addAdditionalSaveData(nativeItem);
                row.put("native_item_health",nativeItem.getShort("Health"));row.put("native_item_age",nativeItem.getShort("Age"));
                row.put("native_pickup_delay",nativeItem.getShort("PickupDelay"));row.put("native_item_lifespan",nativeItem.getInt("Lifespan"));
                var services=SocietyServices.state(server);
                row.put("fixture_commerce_is_current",services!=null&&services.commerce()==commerce);
                row.put("lot_exists_at_event",services!=null&&services.commerce().lot(drop.getUUID())!=null);
                row.put("player_core_inventory",playerCoreInventory());row.put("native_helper_equipment",helperEquipment());
                row.put("caller",StackWalker.getInstance().walk(frames->frames.limit(40).map(Object::toString).toList()));
                originalCustodyObservations.add(row);
                LogUtils.getLogger().info("HG_NPC_ORIGINAL_CUSTODY_OBSERVATION {}",new GsonBuilder().create().toJson(row));
                writePostDiscoveryObservations();
            }catch(Exception failure){LogUtils.getLogger().error("Could not observe original native item custody",failure);}
        }
        java.util.Map<String,Object> playerCoreInventory(){
            var rows=new ArrayList<java.util.Map<String,Object>>();int total=0;var inventory=hunter.player.getInventory();
            for(int slot=0;slot<inventory.getContainerSize();slot++){
                var stack=inventory.getItem(slot);if(!stack.is(ArtifactContent.AEGIS_CORE.get()))continue;
                total+=stack.getCount();rows.add(java.util.Map.of("slot",slot,"count",stack.getCount(),
                    "matches_original_core",originalCore!=null&&ItemStack.matches(stack,originalCore)));
            }
            return java.util.Map.of("player",hunter.player.getUUID(),"position",coordinates(hunter.player.position()),"count",total,"slots",rows);
        }
        List<java.util.Map<String,Object>> helperEquipment(){
            var rows=new ArrayList<java.util.Map<String,Object>>();
            for(var body:nativeHelpers.stream().sorted(java.util.Comparator.comparing(Entity::getUUID)).limit(8).toList()){
                var equipment=new ArrayList<java.util.Map<String,Object>>();
                for(var slot:net.minecraft.world.entity.EquipmentSlot.values()){
                    var stack=body.getItemBySlot(slot);if(stack.isEmpty())continue;
                    equipment.add(java.util.Map.of("slot",slot.name(),"item",net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(),
                        "count",stack.getCount(),"matches_original_core",originalCore!=null&&ItemStack.matches(stack,originalCore)));
                }
                rows.add(java.util.Map.of("body",body.getUUID(),"finder_body",body==raidBody,"alive",body.isAlive(),
                    "removed",body.isRemoved(),"no_ai",body.isNoAi(),"can_pick_up_loot",body.canPickUpLoot(),
                    "position",coordinates(body.position()),"equipment",equipment));
            }
            return rows;
        }
        /** The NPC-first fixture keeps the original survival player outside
         * ordinary player pickup reach while the original native delay elapses.
         * Choose only existing supported lair geometry reachable by one of the
         * unchanged four-block party-navigation steps; never move the item. */
        boolean keepPlayerOutsideCorePickup(ItemEntity drop)throws Exception{
            helper.assertTrue(!hunter.player.isPassenger(),"The original survival entrant waits on foot for native NPC core pickup");
            if(coreWaitingGeometry(hunter.player.position(),hunter.player.getBoundingBox())
                    &&outsideHorizontalCorePickup(hunter.player.getBoundingBox(),drop)){
                coreOutsidePlayerPickupChecks++;return true;
            }
            if(!observedCoreWaitingRejection){observedCoreWaitingRejection=true;observeCoreWaiting("first_rejected_waiting_stance",drop);}
            var candidates=new ArrayList<Vec3>();double floor=Math.floor(drop.getY());
            for(double y:new double[]{hunter.player.getY(),floor-1,floor,floor+1,floor+2})for(var offset:List.of(
                    new Vec3(2.5,0,0),new Vec3(-2.5,0,0),new Vec3(0,0,2.5),new Vec3(0,0,-2.5),
                    new Vec3(2,0,2),new Vec3(-2,0,2),new Vec3(2,0,-2),new Vec3(-2,0,-2),
                    new Vec3(3.5,0,0),new Vec3(-3.5,0,0),new Vec3(0,0,3.5),new Vec3(0,0,-3.5))){
                var position=new Vec3(drop.getX()+offset.x,y,drop.getZ()+offset.z);
                var box=hunter.player.getBoundingBox().move(position.subtract(hunter.player.position()));
                if(position.distanceToSqr(hunter.player.position())>16||!coreWaitingGeometry(position,box)
                        ||!outsideHorizontalCorePickup(box,drop))continue;
                candidates.add(position);
            }
            var position=candidates.stream().min(java.util.Comparator.comparingDouble(value->value.distanceToSqr(hunter.player.position()))).orElse(null);
            if(position==null){
                if(!observedMissingCoreWaitingGeometry){observedMissingCoreWaitingGeometry=true;observeMissingReturn("no_supported_original_core_waiting_stance");}
                return false;
            }
            if(!moveWithinOriginalParty(position))return false;
            helper.assertTrue(coreWaitingGeometry(hunter.player.position(),hunter.player.getBoundingBox())
                    &&outsideHorizontalCorePickup(hunter.player.getBoundingBox(),drop),
                "The same original player waits on loaded native room support horizontally outside the original core's pickup sweep");
            coreWaitingMoves++;coreOutsidePlayerPickupChecks++;
            if(!observedCoreWaitingSelection){observedCoreWaitingSelection=true;observeCoreWaiting("first_selected_waiting_stance",drop);}
            return true;
        }
        boolean coreWaitingChunksLoaded(AABB box){
            // Collision and support probes may inspect neighbouring block cells;
            // admit only their already-loaded footprint, without requesting IO.
            return dungeon.hasChunksAt(BlockPos.containing(box.minX-1,box.minY-1,box.minZ-1),
                    BlockPos.containing(box.maxX+1,box.maxY+1,box.maxZ+1));
        }
        boolean coreWaitingGeometry(Vec3 position,AABB box){
            return lair.bounds().contains(BlockPos.containing(position))&&coreWaitingChunksLoaded(box)
                    &&dungeon.noCollision(hunter.player,box)
                    &&dungeon.getBlockCollisions(hunter.player,box.move(0,-.05,0)).iterator().hasNext();
        }
        boolean outsideHorizontalCorePickup(AABB box,ItemEntity drop){
            return horizontalCorePickupClear(box,hunter.player.getDeltaMovement(),drop.getBoundingBox(),drop.getDeltaMovement());
        }
        static boolean horizontalCorePickupClear(AABB box,Vec3 motion,AABB itemBounds,Vec3 itemMotion){
            // ServerGamePacketListenerImpl restores the observed position after
            // doTick; native movement and pickup happen at the transient pose.
            // Vertical separation alone cannot establish a safe waiting stance.
            var pickup=box.expandTowards(motion.x,0,motion.z).inflate(1,0,1);
            var core=itemBounds.expandTowards(itemMotion.x,0,itemMotion.z).inflate(.5,0,.5);
            return pickup.maxX<=core.minX||pickup.minX>=core.maxX||pickup.maxZ<=core.minZ||pickup.minZ>=core.maxZ;
        }
        void observeCoreWaiting(String trigger,ItemEntity drop){
            try{
                if(coreWaitingObservations.size()>=2)return;
                var box=hunter.player.getBoundingBox();boolean loaded=coreWaitingChunksLoaded(box);
                var row=new LinkedHashMap<String,Object>();row.put("trigger",trigger);
                row.put("world_tick",home.getGameTime());row.put("elapsed_native_ticks",home.getGameTime()-stageTick);
                row.put("player",hunter.player.getUUID());row.put("player_position",coordinates(hunter.player.position()));
                row.put("player_velocity",coordinates(hunter.player.getDeltaMovement()));row.put("player_bounds",boxCoordinates(box));
                row.put("original_core",drop.getUUID());row.put("core_position",coordinates(drop.position()));
                row.put("core_velocity",coordinates(drop.getDeltaMovement()));row.put("core_bounds",boxCoordinates(drop.getBoundingBox()));
                row.put("native_pickup_delay",drop.hasPickUpDelay());row.put("inside_original_lair",lair.bounds().contains(hunter.player.blockPosition()));
                row.put("loaded_collision_footprint",loaded);row.put("no_collision",loaded&&dungeon.noCollision(hunter.player,box));
                row.put("native_support",loaded&&dungeon.getBlockCollisions(hunter.player,box.move(0,-.05,0)).iterator().hasNext());
                row.put("old_vertical_separation_accepted",!box.inflate(1,.5,1).intersects(drop.getBoundingBox().inflate(.5,0,.5)));
                row.put("horizontal_sweep_clear",outsideHorizontalCorePickup(box,drop));row.put("waiting_moves",coreWaitingMoves);
                coreWaitingObservations.add(row);writePostDiscoveryObservations();
                LogUtils.getLogger().info("HG_NPC_CORE_WAITING_OBSERVATION {}",new GsonBuilder().create().toJson(row));
            }catch(Exception failure){LogUtils.getLogger().error("Could not observe original core waiting geometry",failure);}
        }
        /** A controlled approach to the original delayed entity, never a direct
         * collection call. Preserve native distance/LOS/AI/ownership admission. */
        Vec3 coreApproach(ItemEntity drop){
            var candidates=new ArrayList<Vec3>();
            for(double height:new double[]{0,.5,1})for(var offset:List.of(
                    Vec3.ZERO,new Vec3(.8,0,0),new Vec3(-.8,0,0),new Vec3(0,0,.8),new Vec3(0,0,-.8),
                    new Vec3(1.5,0,0),new Vec3(-1.5,0,0),new Vec3(0,0,1.5),new Vec3(0,0,-1.5),
                    new Vec3(1,0,1),new Vec3(-1,0,1),new Vec3(1,0,-1),new Vec3(-1,0,-1))){
                var position=drop.position().add(offset).add(0,height,0);
                if(position.distanceToSqr(drop.position())>4||!dungeon.hasChunkAt(BlockPos.containing(position))
                        ||!originalInstancePosition(BlockPos.containing(position))
                        ||!dungeon.noCollision(raidBody,raidBody.getBoundingBox().move(position.subtract(raidBody.position()))))continue;
                var sight=dungeon.clip(new net.minecraft.world.level.ClipContext(position.add(0,raidBody.getEyeHeight(),0),drop.getEyePosition(),
                    net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,raidBody));
                if(sight.getType()==net.minecraft.world.phys.HitResult.Type.MISS)candidates.add(position);
            }
            return candidates.stream().min(java.util.Comparator.comparingDouble(position->position.distanceToSqr(raidBody.position()))).orElse(null);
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
            row.put("npc_same_loaded_body",dungeon.getEntity(raidBody.getUUID())==raidBody);
            row.put("npc_entity_ticking",dungeon.isPositionEntityTicking(raidBody.blockPosition()));
            row.put("npc_in_original_instance",originalInstancePosition(raidBody.blockPosition()));
            row.put("player_in_original_instance",originalInstancePosition(hunter.player.blockPosition()));
            row.put("npc_inside_native_party_room",instance.rooms().stream().anyMatch(room->room.bounds().contains(raidBody.blockPosition())));
            row.put("player_inside_native_party_room",instance.rooms().stream().anyMatch(room->room.bounds().contains(hunter.player.blockPosition())));
            row.put("player_same_native_level",hunter.player.level()==dungeon);
            row.put("finder_profile_status",finderProfile.status.name());
            row.put("finder_operational_state",finderProfile.operationalState.name());
            row.put("finder_retirement_requested",finderProfile.retirementRequested);
            row.put("finder_is_current_profile",civic.data.getHunterProfile(finder())==finderProfile);
            row.put("native_helper_roster_rows",hunter.player.getPersistentData().getList("hs_active_gate_helpers",Tag.TAG_COMPOUND).size());
            row.put("native_active_roster_rows",hunter.player.getPersistentData().getList("hs_active_gate_npcs",Tag.TAG_COMPOUND).size());
            row.put("player_core_inventory",playerCoreInventory());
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
            // Keep the original read-only operands outside the bounded log-line
            // scrubber too. These are diagnostic rows, never an acceptance
            // receipt or a replacement for the native acquisition verdict.
            if(postDiscoveryObservations.size()==4)postDiscoveryObservations.remove(3);
            postDiscoveryObservations.add(row);
            writePostDiscoveryObservations();
            for(var entry:row.entrySet()){
                var value=new GsonBuilder().create().toJson(entry.getValue());
                if(value.length()<=768)LogUtils.getLogger().info("HG_RETURN_PORTAL_OPERAND trigger={} key={} value={}",trigger,entry.getKey(),value);
            }
        }
        void writePostDiscoveryObservations(){
            try{
                Files.writeString(Path.of("npc-aegis-post-discovery-observations.json"),
                    new GsonBuilder().setPrettyPrinting().create().toJson(java.util.Map.of(
                        "schema",1,"scope","OBSERVATION_ONLY_NO_ACCEPTANCE","observations",postDiscoveryObservations,
                        "original_item_event_limit",16,"helper_equipment_limit",8,
                        "original_item_events",originalCustodyObservations,"omitted_original_item_events",omittedOriginalCustodyObservations,
                        "core_waiting_observation_limit",2,"core_waiting_observations",coreWaitingObservations))+"\n");
            }catch(java.io.IOException failure){
                LogUtils.getLogger().error("Could not retain original post-discovery observations",failure);
            }
        }
        @Override boolean afterDrops(long now)throws Exception{
            if(afterPhase==0&&now-stageTick>=4000)observeMissingReturn("original_post_discovery_deadline");
            helper.assertTrue(now-stageTick<4000,"Native post-discovery custody completes within its bounded journey: "+status());
            if(afterPhase==0){
                helper.assertTrue(originalGateUnloaded&&gateAbsent(),"Both original boss death and delayed core pickup occur with the real source gate chunk still unloaded");
                var drop=originalDrops.stream().filter(value->value.getUUID().equals(originalDrop)
                    ||value.getItem().is(ArtifactContent.AEGIS_CORE.get())).findFirst().orElseThrow();
                if(originalCorePlayerPicker!=null||hunter.player.getInventory().countItem(ArtifactContent.AEGIS_CORE.get())!=0){
                    observeMissingReturn("original_core_acquired_by_player_before_npc");
                    helper.assertTrue(false,"The original NPC must acquire the authentic core before any player pickup: "+status());
                }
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
                raidBody.setTarget(null);
                core=commerce.lot(originalDrop);
                if(core==null&&!keepPlayerOutsideCorePickup(drop))return false;
                var pickup=coreApproach(drop);
                if(pickup!=null)raidBody.teleportTo(pickup.x,pickup.y,pickup.z);
                core=commerce.lot(originalDrop);
                if(core==null){
                    if(!observedUncollectedCore&&now-stageTick>=40){observedUncollectedCore=true;observeMissingReturn("first_uncollected_original_core");}
                    return false; // The production native entity tick performs collection.
                }
                helper.assertTrue(drop.isRemoved()&&drop.getItem().isEmpty()&&core.owner.equals(Owner.hunter(finder()))
                    &&ItemStack.matches(originalCore,read(core))&&hunter.player.getInventory().countItem(ArtifactContent.AEGIS_CORE.get())==0
                    &&originalCorePlayerPicker==null&&coreOutsidePlayerPickupChecks>0
                    &&!UniqueAegisLedger.get(server).issued(),
                    "The NPC physically collects the sole original before the player; the raid body cannot restore it from a nonexistent home lease");
                if(corePickupTick==0)corePickupTick=home.getGameTime();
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
            var claim=UniqueAegisLedger.get(server).current().orElseThrow();var discovery=UniqueAegisLedger.get(server).discovery().orElseThrow();
            var row=new LinkedHashMap<String,Object>();
            row.put("schema",1);row.put("test",TEST);row.put("scope","native_npc_first_aegis_acquisition");row.put("status","pass");
            row.put("fresh_world_run",runId.toString());row.put("world_directory",runDirectory());
            row.put("original_native_spawn_observed",originalNativeBosses.contains(boss)||reloadedNativeBosses.contains(boss));
            row.put("original_native_body_reloaded",reloadedNativeBosses.contains(boss));
            row.put("native_keepalive_responses",nativeKeepAliveResponses);
            row.put("native_public_party_admission",true);row.put("native_helper_spawn_observed",nativeHelpers.contains(raidBody));
            row.put("native_player_participant",hunter.player.getStringUUID());row.put("npc_profile",finder().toString());row.put("npc_raid_body",raidBody.getStringUUID());
            row.put("npc_rank",finderProfile.rank);row.put("npc_power",finderProfile.power);row.put("npc_system_or_god_access_granted",false);
            row.put("controlled_entrant_and_helpers",true);row.put("nonwinning_helpers_ai_paused",true);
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
            row.put("core_waiting_player_moves",coreWaitingMoves);row.put("core_outside_player_pickup_checks",coreOutsidePlayerPickupChecks);
            row.put("core_player_waiting_policy","original_supported_lair_geometry_within_existing_four_block_party_navigation");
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
        @Override String status(){return super.status()+" npcPhase="+afterPhase+" altarStrikes="+altarStrikes+" helpers="+nativeHelpers.size()
            +" altarGeometryUnavailable="+unavailableAltarObservations+" altarGeometryRecoveries="+altarGeometryRecoveries
            +" raidBody="+(raidBody==null?"none":raidBody.getStringUUID()+" health="+raidBody.getHealth()+" removed="+raidBody.getRemovalReason())
            +" nativeBodyLoaded="+(raidBody!=null&&dungeon!=null&&dungeon.getEntity(raidBody.getUUID())==raidBody);}
        @Override public void close(){
            if(helperObserver!=null)NeoForge.EVENT_BUS.unregister(helperObserver);
            if(helperRemovalObserver!=null)NeoForge.EVENT_BUS.unregister(helperRemovalObserver);
            if(originalPickupObserver!=null)NeoForge.EVENT_BUS.unregister(originalPickupObserver);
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
