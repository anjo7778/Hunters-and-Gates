package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.huntersandgates.dungeon.suppression.*;
import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.power.*;
import com.huntersandgates.society.civic.CivicService;
import com.nexshey.huntersociety.combat.HunterCombatAIManager;
import com.nexshey.huntersociety.combat.HunterSkillLibrary;
import com.nexshey.huntersociety.combat.HunterThreatRules;
import com.nexshey.huntersociety.combat.HunterVisibilityManager;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.gate.GateEntryManager;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import fr.saruki.slrdungeons.api.DungeonRank;
import fr.saruki.slrdungeons.api.MobTier;
import fr.saruki.slrdungeons.config.SlrGameRules;
import fr.saruki.slrdungeons.entity.mob.DungeonMobEntity;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.TimeUnit;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.game.GameProtocols;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.IOUtilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;
import net.solocraft.api.skill.HunterSkills;
import net.solocraft.dungeon.DatapackDungeonGateHandler;
import net.solocraft.dungeon.ProceduralDungeonRank;
import net.solocraft.dungeon.runtime.DungeonEncounterRuntime;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.dungeon.runtime.DungeonLevelHelper;
import net.solocraft.entity.DatapackGateEntity;
import net.solocraft.entity.HunterEntity;
import net.solocraft.entity.Portal12Entity;
import net.solocraft.init.SololevelingModEntities;
import net.solocraft.init.SololevelingModGameRules;
import net.solocraft.network.SololevelingModVariables;
import net.solocraft.procedures.UseSkillOnKeyPressedProcedure;
import net.solocraft.util.CooldownManager;
import net.solocraft.util.FireMageSpellManager;
import net.solocraft.util.MageSpellProgression;
import net.solocraft.util.QTEResult;
import net.solocraft.util.StormMageSpellManager;

/** Original manual entry, queued placement, native wounds/deaths/rewards and native returns. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeSocietySuppressionGateGameTests {
    private static final String CLEAR = "huntersgates_ashglass_clear", ESCAPE = "huntersgates_ashglass_escape",
            BOUNDARY = "huntersgates_ashglass_admission", INSTANCES = "sololeveling_dungeon_instances";
    private static final Map<String,Integer> ORIGINAL_POOL_XP = Map.of("slrdungeons:kobold_warrior",26,
            "slrdungeons:kobold_spearman",30,"slrdungeons:kobold_shaman",34,"slrdungeons:kargan_the_red_fang",320);
    private static final long[] MAGE_WAIT_OBSERVATIONS = {1,10,20,40,100,200,1_000,4_000,12_000};
    private enum Kind { CLEAR, ESCAPE, BOUNDARY }
    private NativeSocietySuppressionGateGameTests() {}
    @BeforeBatch(batch=CLEAR) public static void prepareClear(ServerLevel level) { region(level); }
    @AfterBatch(batch=CLEAR) public static void restoreClear(ServerLevel level) { release(level); }
    @BeforeBatch(batch=ESCAPE) public static void prepareEscape(ServerLevel level) { region(level); }
    @AfterBatch(batch=ESCAPE) public static void restoreEscape(ServerLevel level) { release(level); }
    @BeforeBatch(batch=BOUNDARY) public static void prepareBoundary(ServerLevel level) { region(level); }
    @AfterBatch(batch=BOUNDARY) public static void restoreBoundary(ServerLevel level) { release(level); }
    private static void region(ServerLevel level) { NativeSocietyGateRightsGameTests.loadTheActualCivicFixtureRegion(level); }
    private static void release(ServerLevel level) { NativeSocietyGateRightsGameTests.restoreTheFixtureRegionTickets(level); }

    @GameTest(template="empty",batch=CLEAR,timeoutTicks=16_000)
    public static void originalAshglassCombatAwardsXpAndRestoresFireAfterNativeReturn(GameTestHelper helper) { run(helper,Kind.CLEAR); }
    @GameTest(template="empty",batch=ESCAPE,timeoutTicks=16_000)
    public static void originalAshglassEscapeAndFileReopenKeepSuppressionUntilActualExit(GameTestHelper helper) { run(helper,Kind.ESCAPE); }
    @GameTest(template="empty",batch=BOUNDARY,timeoutTicks=12_000)
    public static void unadoptedForeignAndDelayedAshglassAdmissionCannotSpendOrCreateARecord(GameTestHelper helper) { run(helper,Kind.BOUNDARY); }

    private static void run(GameTestHelper helper, Kind kind) {
        Fixture[] current={null}; boolean[] closed={false}; long start=System.nanoTime();
        Runnable close=()->{if(closed[0])return;closed[0]=true;if(current[0]!=null)current[0].close();};
        helper.testInfo.addListener(new GameTestListener(){
            public void testStructureLoaded(GameTestInfo info){}
            public void testPassed(GameTestInfo info,GameTestRunner runner){close.run();}
            public void testFailed(GameTestInfo info,GameTestRunner runner){
                // Native tick-limit failure bypasses onEachTick's catch. Observe before original teardown discards the bodies.
                if(!closed[0]&&current[0]!=null)try{current[0].failure(info.getError());}
                catch(Throwable observation){com.mojang.logging.LogUtils.getLogger().error("HG_ASHGLASS_FAILURE_OBSERVATION",observation);}
                close.run();
            }
            public void testAddedForRerun(GameTestInfo old,GameTestInfo next,GameTestRunner runner){close.run();}
        });
        helper.onEachTick(()->{
            if(closed[0])return;
            try{
                helper.assertTrue(System.nanoTime()-start<TimeUnit.SECONDS.toNanos(150),
                        "Bounded original Ashglass journey: "+(current[0]==null?"initial chunk readiness":current[0].diagnostic()));
                if(current[0]==null){if(!NativeSocietyGateLifecycleGameTests.capitalReady(helper.getLevel()))return;current[0]=new Fixture(helper,kind);return;}
                if(current[0].tick()){close.run();helper.succeed();}
            }catch(Throwable failure){
                if(current[0]!=null)try{current[0].failure(failure);}catch(Throwable secondary){failure.addSuppressed(secondary);}
                try{close.run();}catch(Throwable secondary){failure.addSuppressed(secondary);}
                if(failure instanceof RuntimeException runtime)throw runtime;
                if(failure instanceof Error error)throw error;
                throw new IllegalStateException("Original Ashglass native fixture failed",failure);
            }
        });
    }

    private static final class Fixture implements AutoCloseable {
        final GameTestHelper h; final Kind kind;
        final NativeSocietyGateLifecycleGameTests.Fixture world;
        final NativeSocietyGateRightsGameTests.Fixture civic;
        final ServerLevel home,dungeon; final TestHunters hunter; final GameProfile previousOwner;
        final Map<String,SavedData> cache; final boolean hadCached; final SavedData previousPolicy;
        final Path root,evidence,policyFile; final byte[] previousPolicyFile;
        final JsonObject result=new JsonObject(); final JsonArray phases=new JsonArray(), controls=new JsonArray(), payments=new JsonArray();
        final JsonArray victimPrerequisites=new JsonArray(), mageObservations=new JsonArray(), runestonePrerequisites=new JsonArray();
        final JsonArray mageWaitObservations=new JsonArray();
        final Set<UUID> initialInstances=new HashSet<>(), savedBodies=new HashSet<>(), killed=new HashSet<>();
        final Map<UUID,Float> damage=new HashMap<>(); final Set<UUID> nativeSpawns=new HashSet<>(), deaths=new HashSet<>();
        final Observer observer;
        DatapackGateEntity gate; DungeonInstanceSavedData.Instance instance;
        SocietyHunterProfile mage; HunterEntity mageBody; Mob mageTarget;
        List<HunterSkillLibrary.Skill> originalMageSkills=List.of(); String originalMageLoadout="";
        long started,stageAt,lastAttack=Long.MIN_VALUE/2; int stage,attacks;
        int mageWaitSample;
        double wallet,xp,level; Set<String> learned; boolean closed,clearToken;
        PowerEngine.StepLease originalLease,copiedLease; UUID retainedSession;

        @SuppressWarnings("unchecked") Fixture(GameTestHelper helper,Kind kind)throws Exception{
            h=helper;this.kind=kind;world=new NativeSocietyGateLifecycleGameTests.Fixture(helper);civic=world.civic;
            home=world.overworld;dungeon=world.nativeDungeonLevel();world.dungeon=dungeon;
            for(var value:DungeonInstanceSavedData.get(dungeon).listInstances())initialInstances.add(value.id());
            world.previousInstances.addAll(initialInstances);
            for(int x=-6;x<=6;x++)for(int z=-6;z<=6;z++)for(int y=-1;y<=3;y++){
                var pos=civic.fixtureOrigin.offset(x,y,z);world.floor.put(pos,home.getBlockState(pos));
                home.setBlock(pos,y==-1?Blocks.STONE.defaultBlockState():Blocks.AIR.defaultBlockState(),3);
            }
            world.booleanRule(home,SololevelingModGameRules.SOLO_LEVELING_STORY_MODE,false);
            world.booleanRule(home,SololevelingModGameRules.SOLO_DUNGEON_PROGRESSION_ONLY,false);
            world.booleanRule(dungeon,SlrGameRules.DUNGEONS,true);world.booleanRule(dungeon,SlrGameRules.GOLDEN_GATES,false);
            world.booleanRule(dungeon,SlrGameRules.SURPRISE_RED_GATES,false);
            root=home.getServer().getWorldPath(LevelResource.ROOT);
            evidence=root.resolve("suppression-gate-evidence").resolve(kind.name().toLowerCase(Locale.ROOT));
            if(Files.exists(evidence))throw new IllegalStateException("Ashglass evidence needs a fresh native world");Files.createDirectories(evidence);
            cache=(Map<String,SavedData>)field(home.getDataStorage(),DimensionDataStorage.class,"cache");
            hadCached=cache.containsKey(SuppressionGateSavedData.NAME);previousPolicy=cache.get(SuppressionGateSavedData.NAME);
            policyFile=root.resolve("data").resolve(SuppressionGateSavedData.NAME+".dat");
            previousPolicyFile=Files.exists(policyFile)?Files.readAllBytes(policyFile):null;
            // Isolated optional-policy prerequisite, restored only after evidence. No original dungeon owner is reset.
            cache.remove(SuppressionGateSavedData.NAME);Files.deleteIfExists(policyFile);
            hunter=TestHunters.opposing(h);civic.players.add(hunter);world.hunter=hunter;
            hunter.observeNativePresences();hunter.player.setGameMode(GameType.SURVIVAL);
            var connection=hunter.player.connection.getConnection();
            connection.setupInboundProtocol(GameProtocols.SERVERBOUND_TEMPLATE.bind(
                    RegistryFriendlyByteBuf.decorator(home.getServer().registryAccess(),hunter.player.connection.getConnectionType())),hunter.player.connection);
            hunter.observeNativePlayerTicks();hunter.acknowledgeNativeTeleports();
            var state=hunter.state();state.Player=true;state.HunterRank=4;state.ranking="B";state.Level=6;state.prevLevel=6;
            state.Strength=1000;state.Vitality=1000;state.Intelligence=100;state.Speed=20;state.perception=20;state.golds=1_000_000;
            hunter.player.getAbilities().invulnerable=true; // Disclosed healthy combatant; no native enemy is weakened.
            hunter.player.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.NETHERITE_SWORD));
            civic.data.getOrCreatePlayerProfile(hunter.player.getUUID());
            civic.countries.enroll(hunter.player.getUUID(),true,"",civic.fixtureOrigin.getX(),civic.fixtureOrigin.getZ(),true,null,civic.cycle());
            teleport(Vec3.atBottomCenterOf(civic.fixtureOrigin));CivicService.registerPlayer(hunter.player);
            previousOwner=home.getServer().getSingleplayerProfile();home.getServer().setSingleplayerProfile(hunter.player.getGameProfile());
            PowerProfiles.assignForTest(hunter.player,PowerFamily.fromId("fire").orElseThrow());
            // Disclosed existing consumables use their actual native item owner. Bare skill-list grants are invalid across specializations.
            h.assertTrue(FireMageSpellManager.isFireSkill("Flame Weaving")&&StormMageSpellManager.isStormSkill("Static Needle"),
                    "The disclosed base mage prerequisites belong to their actual native spell catalogues");
            result.add("runestone_prerequisites",runestonePrerequisites);
            useNativeRunestone("sololeveling:runestone_flame_weaving","Flame Weaving","slr_runestone_skill_flame_weaving");
            useNativeRunestone("sololeveling:runestone_static_needle","Static Needle","slr_runestone_skill_static_needle");
            h.assertTrue(home.getServer().getPlayerList().getPlayer(hunter.player.getUUID())==hunter.player
                    &&civic.state.registration(hunter.player.getUUID())!=null&&!hunter.player.isCreative()
                    &&NativeHunterAccess.hasLearned(hunter.player,PowerAbilities.byId("fire_1").name()),
                    "Native login, canonical registration and disclosed existing Fire learning precede measurement");
            observer=new Observer(this);NeoForge.EVENT_BUS.register(observer);
            started=home.getGameTime();stageAt=started;
            result.addProperty("schema",1);result.addProperty("case",kind.name().toLowerCase(Locale.ROOT));
            result.addProperty("actor",hunter.player.getStringUUID());result.addProperty("world_seed",home.getSeed());
            result.addProperty("dungeon",SuppressionGateProfile.DUNGEON.toString());result.addProperty("destination",dungeon.dimension().location().toString());
            result.addProperty("fixture_prerequisites","Original B-rank level-6 native fighter; existing addon Fire; one disclosed native Flame Weaving runestone and one Static Needle runestone each genuinely used and consumed before measurement; strength/vitality 1000, intellect 100, initial gold 1000000; native invulnerable survival observer; real shipped D dimension construction only if flat GameTest omitted it; bounded placement and chunk tickets.");
            var initial=new JsonArray();initialInstances.stream().map(UUID::toString).sorted().forEach(initial::add);result.add("initial_instances",initial);
            result.add("phases",phases);result.add("controls",controls);result.add("payments",payments);
            result.add("victim_prerequisites",victimPrerequisites);
            result.add("native_npc_observations",mageObservations);
            result.add("native_npc_wait_observations",mageWaitObservations);
        }

        boolean tick()throws Exception{
            hunter.acknowledgeNativeTeleports();
            if(stage==0){
                if(elapsed()<80)return false;
                hunter.player.setHealth(hunter.player.getMaxHealth());hunter.state().MP=HunterMana.maximum(hunter.player);
                learned=Set.copyOf(HunterSkills.learned(hunter.player));wallet=hunter.state().golds;xp=hunter.state().Xp;level=hunter.state().Level;
                h.assertTrue(learned.containsAll(Set.of(PowerAbilities.byId("fire_1").name(),"Flame Weaving","Static Needle")),
                        "All disclosed original learned prerequisites survive native login initialization: "+learned);
                var persisted=hunter.player.getPersistentData().getCompound("PlayerPersisted");
                for(var nativeSkill:Map.of("Flame Weaving","slr_runestone_skill_flame_weaving",
                        "Static Needle","slr_runestone_skill_static_needle").entrySet())
                    h.assertTrue(persisted.contains(nativeSkill.getValue(),Tag.TAG_BYTE)&&persisted.getBoolean(nativeSkill.getValue())
                            &&MageSpellProgression.canCastLearnedSkill(hunter.player,nativeSkill.getKey()),
                            "The native consumable's original typed provenance and eligibility survive ordinary reconciliation: "+nativeSkill.getKey());
                var tuning=new JsonObject();tuning.addProperty("level_spread",dungeon.getGameRules().getInt(SlrGameRules.LEVEL_SPREAD));
                tuning.addProperty("boss_level_bonus",dungeon.getGameRules().getInt(SlrGameRules.BOSS_LEVEL_BONUS));
                tuning.addProperty("hunter_xp_percent",dungeon.getGameRules().getInt(SlrGameRules.HUNTER_XP));
                result.add("original_native_tuning",tuning);writeResult(false);
                h.assertTrue(tuning.get("level_spread").getAsInt()==3&&tuning.get("boss_level_bonus").getAsInt()==10
                        &&tuning.get("hunter_xp_percent").getAsInt()==100,
                        "The disclosed original default spread/bonus/reward tuning remains unchanged: "+tuning);
                h.assertTrue(!SuppressionGateSettings.status(home.getServer()).adopted()&&!Files.exists(policyFile),"Read-only policy status does not adopt a world");
                gate=createGate();result.addProperty("gate",gate.getStringUUID());snapshot("before-adoption");
                if(kind==Kind.BOUNDARY){boundaryControls();advance(40);return false;}
                command("huntergates suppression enable",1);snapshot("adopted");enter();advance(1);return false;
            }
            if(stage==1){if(!arrived())return false;snapshot("entered");deniedPlayerCasts();snapshot("suppressed");
                reopen();snapshot("reopened");
                if(kind==Kind.CLEAR){advance(10);return false;}
                command("huntergates suppression disable",1);deniedPlayerCasts();snapshot("paused-in-room");
                retainedLeaseControl();createMageControl();advance(20);return false;
            }
            if(stage==10)return fight();
            if(stage==11){
                h.assertTrue(instance.completed()&&killed.size()==3&&deaths.containsAll(killed)&&nativeSpawns.containsAll(killed)
                        &&savedBodies.containsAll(killed)&&instance.encounters().stream().allMatch(e->e.completed()&&e.trackedMobs().isEmpty())
                        &&(hunter.state().Xp>xp||hunter.state().Level>level),
                        "Only actual original activation, positive wounds and three uncancelled deaths complete the authored waves and award original XP: "+diagnostic());
                deniedPlayerCasts();snapshot("completed-still-inside");
                var exits=dungeon.getEntitiesOfClass(Portal12Entity.class,new AABB(instance.playerStart().orElseThrow()).inflate(64),
                        body->instance.id().toString().equals(body.getPersistentData().getString("slr_dungeon_instance")));
                h.assertTrue(!exits.isEmpty(),"Actual native completion created its scoped return portal");
                result.addProperty("return_portal",exits.getFirst().getStringUUID());teleport(exits.getFirst().position());
                exits.getFirst().mobInteract(hunter.player,InteractionHand.MAIN_HAND);hunter.acknowledgeNativeTeleports();
                clearToken=SololevelingModVariables.MapVariables.get(home).GatesCleared.contains(gate.getStringUUID());
                h.assertTrue(clearToken,"Original portal interaction emitted its native Gate clear token");advance(12);return false;
            }
            if(stage==12){
                if(hunter.player.serverLevel()!=home||hunter.player.getPersistentData().hasUUID("hs_active_gate")||!gate.isRemoved())return false;
                h.assertTrue(!hunter.state().dungeoning&&!instance.participants().contains(hunter.player.getUUID())
                        &&DungeonInstanceSavedData.get(dungeon).getInstance(instance.id()).isEmpty()
                        &&SuppressionGateRuntime.occupancy(hunter.player)==null&&clearToken
                        &&hunter.player.distanceToSqr(Vec3.atCenterOf(civic.fixtureOrigin))<100,
                        "Native return, participant removal, completed-empty pruning and gate closure restore ordinary availability");
                snapshot("returned");advance(30);return false;
            }
            if(stage==20){
                if(elapsed()<45)return false;
                mageObservation("suppressed");
                h.assertTrue(mageBody.isAlive()&&dungeon.getEntity(mageBody.getUUID())==mageBody&&mage.combatSkillsUsed==0
                        &&mageBody.getPersistentData().getInt("hs_ai_fatigue")==0
                        &&mageBody.getPersistentData().getLong("hs_ai_last_decision")>=stageAt
                        &&mageBody.getTarget()==mageTarget&&mageTarget.isAlive()&&!mageTarget.isRemoved()
                        &&dungeon.getEntity(mageTarget.getUUID())==mageTarget
                        &&HunterThreatRules.isHostile(mageBody,mageTarget)&&HunterVisibilityManager.canDetect(mageBody,mageTarget)
                        &&mageTarget.getHealth()==mageTarget.getMaxHealth(),
                        "Actual native Society decisions in the room consume no Fire skill, fatigue, cooldown or target health: "+mageDiagnostic());
                var row=new JsonObject();row.addProperty("mode","native-society-suppressed");row.addProperty("actor",mage.hunterId.toString());
                row.addProperty("body",mageBody.getStringUUID());row.addProperty("target",mageTarget.getStringUUID());
                row.addProperty("skills",mage.combatSkillsUsed);row.addProperty("fatigue",mage.combatFatigue);row.addProperty("decision",mageBody.getPersistentData().getLong("hs_ai_last_decision"));controls.add(row);
                snapshot("npc-suppressed");
                // Preserve the actual inside separation. Inferno Lance's native preferred range starts at eight blocks.
                Vec3 roof=roof();teleport(roof);mageBody.teleportTo(roof.x+2,roof.y,roof.z);mageTarget.teleportTo(roof.x+10,roof.y,roof.z);
                h.assertTrue(roofPrerequisite("native-roof-restored",hunter.player)
                        &&roofPrerequisite("native-roof-mage",mageBody)&&roofPrerequisite("native-roof-target",mageTarget),
                        "The same native actors stand above the original external shell with real collision-free space");
                mageBody.setTarget(mageTarget);advance(21);mageWaitObservation("roof-admission");
                h.assertTrue(outsideMagePrerequisite(),
                        "The exact live original NPC/target remain visible, canonical and eight blocks apart in a native preferred skill range outside the unchanged room: "+mageDiagnostic());
                return false;
            }
            if(stage==21){
                if(mage.combatSkillsUsed==0){
                    if(mageWaitSample<MAGE_WAIT_OBSERVATIONS.length&&elapsed()>=MAGE_WAIT_OBSERVATIONS[mageWaitSample])
                        mageWaitObservation("wait-"+MAGE_WAIT_OBSERVATIONS[mageWaitSample++]);
                    if(!outsideMagePrerequisite()){
                        mageWaitObservation("wait-prerequisite-failed");
                        h.fail("The original outside NPC/target lifetime, location or native range prerequisite changed before an observed cast: "+mageDiagnostic());
                    }
                    return false;
                }
                mageObservation("restored");
                h.assertTrue(mageBody.isAlive()&&dungeon.getEntity(mageBody.getUUID())==mageBody
                        &&civic.data.getHunterProfile(mage.hunterId)==mage&&mage.combatFatigue>0
                        &&mageBody.getPersistentData().getLong("hs_ai_global_ready")>home.getGameTime()
                        &&FireMageSpellManager.isFireSkill(mageBody.getPersistentData().getString("hs_ai_last_skill"))
                        &&SuppressionGateRuntime.allowsFamily(mageBody,"fire"),
                        "The same original NPC controller genuinely executes and pays its native fatigue after leaving the room: "+mageDiagnostic());
                var row=new JsonObject();row.addProperty("mode","native-society-restored");row.addProperty("actor",mage.hunterId.toString());
                row.addProperty("body",mageBody.getStringUUID());row.addProperty("skills",mage.combatSkillsUsed);row.addProperty("fatigue",mage.combatFatigue);
                row.addProperty("native_skill",mageBody.getPersistentData().getString("hs_ai_last_skill"));controls.add(row);
                snapshot("npc-restored");mageBody.discard();mageTarget.discard();
                teleport(Vec3.atBottomCenterOf(instance.playerStart().orElseThrow()));
                h.assertTrue(SuppressionGateRuntime.occupancy(hunter.player)!=null&&!instance.completed()&&killed.isEmpty(),"Actual unfinished original room still owns the player's restriction");
                command("huntergates escape",1);hunter.acknowledgeNativeTeleports();advance(22);return false;
            }
            if(stage==22){
                if(hunter.player.serverLevel()!=home||hunter.player.getPersistentData().hasUUID("hs_active_gate"))return false;
                h.assertTrue(!instance.completed()&&!instance.participants().contains(hunter.player.getUUID())
                        &&DungeonInstanceSavedData.get(dungeon).getInstance(instance.id()).orElse(null)==instance
                        &&killed.isEmpty()&&hunter.state().Xp==xp&&hunter.state().Level==level&&!hunter.state().BossKilled
                        &&!SololevelingModVariables.MapVariables.get(home).GatesCleared.contains(gate.getStringUUID())
                        &&SuppressionGateRuntime.occupancy(hunter.player)==null,
                        "Original emergency return removes only the real participant and grants no kill, completion or reward");
                snapshot("escaped");advance(30);return false;
            }
            if(stage==30){
                if(AbilityCooldowns.isOnCooldown(hunter.player,"huntersgates","fire_1"))return false;
                h.assertTrue(learned.equals(Set.copyOf(HunterSkills.learned(hunter.player)))&&hunter.player.getMainHandItem().is(Items.NETHERITE_SWORD),
                        "The room does not rewrite learned powers or permanent equipment");
                paidFire("after-native-return");snapshot("fresh-fire-restored");finish();return true;
            }
            if(stage==40){
                if(elapsed()<30||gate.getPersistentData().getBoolean("slr_datapack_gate_generating")
                        ||hunter.player.getPersistentData().hasUUID("hs_active_gate"))return false;
                h.assertTrue(hunter.player.serverLevel()==home&&!DatapackDungeonGateHandler.isGenerated(gate)
                        &&!hunter.state().dungeoning&&hunter.state().golds==wallet&&sameInstances()
                        &&SuppressionGateSettings.status(home.getServer()).adopted()&&!SuppressionGateSettings.status(home.getServer()).enabled(),
                        "Policy paused in the real five-tick queue uses original generation failure/reset without payment or instance: "+diagnostic());
                snapshot("delayed-native-refusal");finish();return true;
            }
            return false;
        }

        DatapackGateEntity createGate(){
            var original=SololevelingModEntities.DATAPACK_GATE.get().create(home);h.assertTrue(original!=null,"Original manual Gate factory exists");
            original.setPos(Vec3.atBottomCenterOf(civic.fixtureOrigin.offset(1,0,0)));original.setNoAi(true);original.setNoGravity(true);
            civic.gates.add(original);DatapackDungeonGateHandler.initializeSpawn(original,MobSpawnType.SPAWN_EGG);
            h.assertTrue(home.addFreshEntity(original)&&DatapackDungeonGateHandler.isManual(original)&&DatapackDungeonGateHandler.isAwaitingSelection(original),"Native manual Gate awaits selection");
            var binding=DatapackDungeonGateHandler.bindSelection(hunter.player,original,SuppressionGateProfile.DUNGEON,ProceduralDungeonRank.D);
            h.assertTrue(DatapackDungeonGateHandler.binding(original).filter(SuppressionGateProfile.DUNGEON::equals).isPresent(),"Original public selection binds loaded Ashglass: "+binding);
            int coordinate=26_000+kind.ordinal()*256;
            original.getPersistentData().putDouble("tpx",coordinate);original.getPersistentData().putDouble("tpy",80);original.getPersistentData().putDouble("tpz",coordinate);
            world.gate=original;return original;
        }
        void enter(){
            wallet=hunter.state().golds;gate.mobInteract(hunter.player,InteractionHand.MAIN_HAND);
            var original=GateEntryManager.buildSnapshot(hunter.player,gate,"");
            h.assertTrue(original.getBoolean("soloAllowed"),"Disclosed qualified native character has real free solo entry, not an invented payment: "+original);
            GateEntryManager.handleAction(hunter.player,gate.getStringUUID(),"solo");
            h.assertTrue(hunter.player.getPersistentData().hasUUID("hs_active_gate")
                    &&gate.getUUID().equals(hunter.player.getPersistentData().getUUID("hs_active_gate"))&&hunter.state().golds==wallet,
                    "Original free solo action creates its real native pending session and preserves gold");
            result.addProperty("entry_action","solo");result.addProperty("entry_fee",0);
        }
        boolean arrived(){
            if(hunter.player.serverLevel()!=dungeon||!hunter.player.getPersistentData().getBoolean("hs_active_gate_entered"))return false;
            String id=hunter.player.getPersistentData().getString("slr_dungeon_instance");if(id.isEmpty())return false;
            instance=DungeonInstanceSavedData.get(dungeon).getInstance(UUID.fromString(id)).orElseThrow();
            world.instanceId=instance.id();world.observedInstance=instance;
            h.assertTrue(instance.dungeonId().equals(SuppressionGateProfile.DUNGEON)&&instance.effectiveLevel()==22
                    &&instance.dimension().equals(dungeon.dimension())&&!instance.completed()&&instance.participants().equals(Set.of(hunter.player.getUUID()))
                    &&id.equals(gate.getPersistentData().getString("slr_datapack_gate_instance"))
                    &&SuppressionGateRuntime.room(instance)!=null&&SuppressionGateRuntime.occupancy(hunter.player).instance()==instance
                    &&hunter.state().golds==wallet,"Original native queue and generation own exact authored room, roster, level and free arrival");
            for(var encounter:instance.encounters()){for(var marker:encounter.markers())world.force(marker.position());encounter.triggerBounds().ifPresent(b->world.force(center(b)));}
            instance.playerStart().ifPresent(world::force);instance.exit().ifPresent(world::force);
            result.addProperty("instance",id);return true;
        }
        void deniedPlayerCasts(){
            var row=new JsonObject();row.addProperty("mode","player-cast-refusal");row.addProperty("tick",home.getGameTime());
            double before=HunterMana.current(hunter.player);int cooldown=AbilityCooldowns.remainingTicks(hunter.player,"huntersgates","fire_1");
            int fire=CooldownManager.isOnCooldown(hunter.player,"Flame Weaving")?1:0,storm=CooldownManager.isOnCooldown(hunter.player,"Static Needle")?1:0;
            var sources=sourceIds();var receipts=new ArrayList<NativeCastCommits.Receipt>();
            try(var watch=NativeCastCommits.observe(hunter.player,20,receipts::add).orElseThrow()){
                for(String nativeName:List.of("Flame Weaving","Static Needle")){
                    String selected=hunter.state().PselectedPower;hunter.state().PselectedPower=nativeName;
                    try{UseSkillOnKeyPressedProcedure.execute(dungeon,hunter.player.getX(),hunter.player.getY(),hunter.player.getZ(),hunter.player);}
                    finally{hunter.state().PselectedPower=selected;}
                }
                h.assertTrue(!FireMageSpellManager.cast(hunter.player,"Flame Weaving",QTEResult.MISS)
                        &&!StormMageSpellManager.cast(hunter.player,"Static Needle",QTEResult.MISS),"Actual native direct Fire and Storm APIs refuse before their state/debit");
                h.assertTrue(HunterAbilityRegistry.cast(hunter.player,PowerAbilities.byId("fire_1").name()),"Actual registered blocked skill is a handled refusal, preventing fallback reinterpretation");
                h.assertTrue(receipts.isEmpty()&&HunterMana.current(hunter.player)==before&&sourceIds().equals(sources)
                        &&AbilityCooldowns.remainingTicks(hunter.player,"huntersgates","fire_1")==cooldown
                        &&(CooldownManager.isOnCooldown(hunter.player,"Flame Weaving")?1:0)==fire
                        &&(CooldownManager.isOnCooldown(hunter.player,"Static Needle")?1:0)==storm,
                        "Blocked input/direct/registry casts consume no native mana, cooldown, paid receipt or original projectile");
            }
            row.addProperty("mana_before",before);row.addProperty("mana_after",HunterMana.current(hunter.player));row.addProperty("receipts",receipts.size());
            row.addProperty("cooldown_before",cooldown);row.addProperty("cooldown_after",AbilityCooldowns.remainingTicks(hunter.player,"huntersgates","fire_1"));
            controls.add(row);
        }
        PowerConstructEntity paidFire(String phase)throws Exception{
            double before=HunterMana.current(hunter.player);var sources=sourceIds();var receipts=new ArrayList<NativeCastCommits.Receipt>();
            try(var watch=NativeCastCommits.observe(hunter.player,20,receipts::add).orElseThrow()){
                h.assertTrue(HunterAbilityRegistry.cast(hunter.player,PowerAbilities.byId("fire_1").name()),"Actual registry recognizes the existing learned Fire power");
            }
            var made=hunter.player.serverLevel().getEntitiesOfClass(PowerConstructEntity.class,hunter.player.getBoundingBox().inflate(16),
                    body->body.ownedBy(hunter.player)&&body.sourceAbility().equals("fire_1")&&!sources.contains(body.getUUID()));
            h.assertTrue(receipts.size()==1&&receipts.getFirst().paidAmount()>0&&receipts.getFirst().paymentKind()==NativeCastCommits.PaymentKind.PLAYER_MANA
                    &&HunterMana.current(hunter.player)==before-receipts.getFirst().paidAmount()&&made.size()==1
                    &&AbilityCooldowns.isOnCooldown(hunter.player,"huntersgates","fire_1"),"One actual native paid cast creates one original finite projectile after availability is restored");
            var receipt=receipts.getFirst();var row=new JsonObject();row.addProperty("phase",phase);row.addProperty("event",receipt.eventId().toString());
            row.addProperty("session",receipt.castSession().toString());row.addProperty("body",made.getFirst().getStringUUID());
            row.addProperty("actor",receipt.actorId().toString());row.addProperty("ability",receipt.abilityId());row.addProperty("tick",receipt.tick());
            row.addProperty("mana_before",before);row.addProperty("mana_after",HunterMana.current(hunter.player));row.addProperty("paid",receipt.paidAmount());
            row.addProperty("cooldown",AbilityCooldowns.remainingTicks(hunter.player,"huntersgates","fire_1"));payments.add(row);
            return made.getFirst();
        }
        Set<UUID> sourceIds(){return hunter.player.serverLevel().getEntitiesOfClass(PowerConstructEntity.class,hunter.player.getBoundingBox().inflate(128),
                body->body.ownedBy(hunter.player)).stream().map(Entity::getUUID).collect(java.util.stream.Collectors.toSet());}
        void useNativeRunestone(String itemId,String nativeName,String provenanceKey)throws Exception{
            h.assertTrue(runestonePrerequisites.size()<2&&hunter.player.getOffhandItem().isEmpty()
                    &&!hunter.player.isCreative()&&!HunterSkills.hasLearned(hunter.player,nativeName)
                    &&!hunter.player.getPersistentData().getCompound("PlayerPersisted").getBoolean(provenanceKey)
                    &&!hunter.player.getPersistentData().getBoolean(provenanceKey),
                    "Only fresh disclosed native consumable prerequisites are supplied before measurement");
            var item=BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(itemId)).orElseThrow();
            var supplied=new ItemStack(item,1);hunter.player.setItemInHand(InteractionHand.OFF_HAND,supplied);
            int before=supplied.getCount();
            var used=hunter.player.gameMode.useItem(hunter.player,home,supplied,InteractionHand.OFF_HAND);
            var persisted=hunter.player.getPersistentData().getCompound("PlayerPersisted");
            var row=new JsonObject();row.addProperty("item",itemId);row.addProperty("skill",nativeName);
            row.addProperty("tick",home.getGameTime());row.addProperty("hand",InteractionHand.OFF_HAND.name());
            row.addProperty("native_item_class",item.getClass().getName());row.addProperty("native_use_result",used.name());
            row.addProperty("fixture_item_endowment",true);row.addProperty("creative",hunter.player.isCreative());
            row.addProperty("count_before",before);row.addProperty("count_after",supplied.getCount());
            row.addProperty("offhand_empty",hunter.player.getOffhandItem().isEmpty());
            row.addProperty("remaining_item_count",hunter.player.getInventory().countItem(item));
            row.addProperty("learned_after",HunterSkills.hasLearned(hunter.player,nativeName));
            row.addProperty("provenance_key",provenanceKey);
            row.addProperty("native_provenance",persisted.contains(provenanceKey,Tag.TAG_BYTE)&&persisted.getBoolean(provenanceKey));
            runestonePrerequisites.add(row);writeResult(false);
            com.mojang.logging.LogUtils.getLogger().info("HG_ASHGLASS_RUNESTONE {}",row);
            h.assertTrue(used.consumesAction()&&before==1&&supplied.isEmpty()&&hunter.player.getOffhandItem().isEmpty()
                    &&hunter.player.getInventory().countItem(item)==0&&HunterSkills.hasLearned(hunter.player,nativeName)
                    &&persisted.contains(provenanceKey,Tag.TAG_BYTE)&&persisted.getBoolean(provenanceKey)
                    &&MageSpellProgression.canCastLearnedSkill(hunter.player,nativeName),
                    "Actual original item use consumes one native runestone and owns persistent cross-specialization learning: "+row);
        }
        Vec3 roof(){
            var r=SuppressionGateRuntime.room(instance);var volumes=instance.occupiedVolumes();
            h.assertTrue(r!=null&&volumes.size()==1,"The actual original single-room shell has one occupied volume");
            var shell=volumes.getFirst();
            h.assertTrue(shell.min().equals(new BlockPos(r.minX()-1,r.minY()-1,r.minZ()-1))
                    &&shell.max().equals(new BlockPos(r.maxX()+1,r.maxY()+1,r.maxZ()+1)),
                    "Original native generation owns the exact one-block external shell");
            return new Vec3(r.minX()+5.5,shell.max().getY()+1,r.minZ()+5.5);
        }
        boolean roofPrerequisite(String mode,Entity body)throws Exception{
            var point=body.blockPosition();var occupancy=SuppressionGateRuntime.occupancy(body);
            boolean clear=dungeon.noCollision(body),support=dungeon.getBlockState(point.below()).is(Blocks.BEDROCK);
            var row=new JsonObject();row.addProperty("mode",mode);row.addProperty("body",body.getStringUUID());
            row.addProperty("position",body.position().toString());row.addProperty("box",body.getBoundingBox().toString());
            row.addProperty("room_max_y",SuppressionGateRuntime.room(instance).maxY());
            row.addProperty("shell_max_y",instance.occupiedVolumes().getFirst().max().getY());
            row.addProperty("feet_y",body.getY());row.addProperty("collision_free",clear);row.addProperty("native_bedrock_support",support);
            row.addProperty("feet_block",BuiltInRegistries.BLOCK.getKey(dungeon.getBlockState(point).getBlock()).toString());
            row.addProperty("head_block",BuiltInRegistries.BLOCK.getKey(dungeon.getBlockState(point.above()).getBlock()).toString());
            row.addProperty("occupancy",occupancy==null?"":occupancy.instance().id().toString());controls.add(row);writeResult(false);
            com.mojang.logging.LogUtils.getLogger().info("HG_ASHGLASS_ROOF {}",row);
            return body.level()==dungeon&&body.getY()==roof().y&&occupancy==null&&clear&&support;
        }
        void retainedLeaseControl()throws Exception{
            Vec3 inside=hunter.player.position();teleport(roof());
            h.assertTrue(roofPrerequisite("native-roof-prerequisite",hunter.player),"Disclosed same-dimension roof prerequisite is physically outside the native room and its external shell");
            var source=paidFire("same-dimension-roof-prerequisite");
            originalLease=(PowerEngine.StepLease)field(source,PowerConstructEntity.class,"lease");
            retainedSession=PowerCombat.castSession(hunter.player);copiedLease=originalLease.narrow(hunter.player,()->true);
            h.assertTrue(originalLease.valid(hunter.player)&&copiedLease!=null&&copiedLease.valid(hunter.player),"Actual paid source and its narrower copy begin eligible");
            teleport(inside);h.assertTrue(!originalLease.valid(hunter.player),"Actual current room observation retires the paid Fire lease");
            teleport(roof());h.assertTrue(retainedSession.equals(PowerCombat.castSession(hunter.player))
                    &&!originalLease.valid(hunter.player)&&!copiedLease.valid(hunter.player),"Observed denial remains latched through same-session A to B to A, including copied leases");
            teleport(inside);var row=new JsonObject();row.addProperty("mode","retained-source-denial");row.addProperty("source",source.getStringUUID());
            row.addProperty("session",retainedSession.toString());row.addProperty("same_session",true);row.addProperty("root_revived",false);row.addProperty("copy_revived",false);controls.add(row);
        }
        void createMageControl()throws Exception{
            mage=new SocietyHunterProfile(UUID.randomUUID(),null,"Ashglass native mage","B","Mage");mage.markIndependent();mage.mageSpecialization="fire";
            com.nexshey.huntersociety.reputation.HunterReputationManager.ensureNpcDossier(mage);HunterCombatAIManager.ensureCombatProfile(mage);civic.data.putHunterProfile(mage);
            var skills=HunterSkillLibrary.skillsFor(mage);h.assertTrue(!skills.isEmpty()&&skills.stream().allMatch(s->FireMageSpellManager.isFireSkill(s.name())),"Original deterministic mage repertoire contains only the disclosed suppressed Fire roster");
            originalMageSkills=List.copyOf(skills);originalMageLoadout=mage.combatSkillLoadout;
            mageBody=(HunterEntity)SololevelingModEntities.HUNTER.get().create(dungeon);
            var targetType=BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.parse("slrdungeons:kobold_warrior")).orElseThrow();
            var originalTarget=targetType.create(dungeon);
            h.assertTrue(mageBody!=null&&originalTarget instanceof DungeonMobEntity,
                    "Original NPC and native Kobold tactical-control factories exist");mageTarget=(Mob)originalTarget;
            var r=SuppressionGateRuntime.room(instance);mageBody.setPos(r.minX()+3.5,r.minY()+1,r.minZ()+5.5);
            mageTarget.setPos(r.minX()+11.5,r.minY()+1,r.minZ()+5.5);mageBody.setNoAi(true);mageTarget.setNoAi(true);
            // NoAI only holds vanilla movement for this separate tactical component. Original Society decisions still run on native ticks.
            // Original dungeon purity removes unnamed vanilla monsters. This registered native target leaves that cleanup unchanged.
            HunterPresenceManager.syncIdentity(mage,mageBody,home.getGameTime());
            h.assertTrue(dungeon.addFreshEntity(mageBody)&&dungeon.addFreshEntity(mageTarget),"Exact original NPC bodies join canonical server lookup");
            mage.presenceEntityId=mageBody.getUUID();mageBody.setTarget(mageTarget);
            mageObservation("created");
            h.assertTrue(HunterPresenceManager.profileFor(civic.data,mageBody)==mage
                    &&BuiltInRegistries.ENTITY_TYPE.getKey(mageTarget.getType()).toString().equals("slrdungeons:kobold_warrior")
                    &&dungeon.getEntity(mageTarget.getUUID())==mageTarget&&mageTarget.isAlive()
                    &&HunterThreatRules.isHostile(mageBody,mageTarget)&&HunterVisibilityManager.canDetect(mageBody,mageTarget)
                    &&!FireMageSpellManager.castNpc(mageBody,"Flame Weaving")&&!StormMageSpellManager.castNpc(mageBody,"Static Needle")
                    &&!CooldownManager.isOnCooldown(mageBody,"Flame Weaving")&&!CooldownManager.isOnCooldown(mageBody,"Static Needle"),
                    "Real NPC direct mage entry refuses in the original room before native spell timers");
        }
        boolean fight()throws Exception{
            if(instance.completed()){advance(11);return false;}
            h.assertTrue(DungeonInstanceSavedData.get(dungeon).getInstance(instance.id()).orElse(null)==instance,"Current original owner remains exact during real combat");
            var next=instance.encounters().stream().filter(e->!e.completed()).sorted(Comparator.comparing(DungeonInstanceSavedData.EncounterState::boss)
                    .thenComparingInt(DungeonInstanceSavedData.EncounterState::sequenceOrder)).findFirst().orElseThrow();
            if(next.trackedMobs().isEmpty()){
                var trigger=next.triggerBounds().map(NativeSocietySuppressionGateGameTests::center).orElseGet(()->next.markers().getFirst().position());
                world.force(trigger);if(dungeon.isPositionEntityTicking(trigger))teleport(Vec3.atBottomCenterOf(trigger));return false;
            }
            for(UUID id:List.copyOf(next.trackedMobs())){
                if(!(dungeon.getEntity(id) instanceof Mob body)||!body.isAlive())continue;
                validateNativeVictim(body);
                if(home.getGameTime()-lastAttack<25||hunter.player.getAttackStrengthScale(.5F)<.99F)break;
                for(Vec3 offset:List.of(new Vec3(-1.6,0,0),new Vec3(1.6,0,0),new Vec3(0,0,-1.6),new Vec3(0,0,1.6))){
                    var pos=body.position().add(offset);if(!dungeon.noCollision(hunter.player,hunter.player.getBoundingBox().move(pos.subtract(hunter.player.position()))))continue;
                    teleport(pos);if(!hunter.player.hasLineOfSight(body)||hunter.player.distanceToSqr(body)>9)continue;
                    lastAttack=home.getGameTime();attacks++;hunter.player.attack(body);
                    if(!body.isAlive()){h.assertTrue(deaths.contains(id)&&damage.getOrDefault(id,0F)>0,"Original Player.attack caused an actual positive native wound and uncancelled death");killed.add(id);}
                    break;
                }
                break;
            }
            return false;
        }
        void validateNativeVictim(Mob body)throws Exception{
            String type=BuiltInRegistries.ENTITY_TYPE.getKey(body.getType()).toString();var data=body.getPersistentData();
            boolean boss=type.equals("slrdungeons:kargan_the_red_fang");int poolXp=ORIGINAL_POOL_XP.getOrDefault(type,-1);
            int spread=dungeon.getGameRules().getInt(SlrGameRules.LEVEL_SPREAD),bonus=dungeon.getGameRules().getInt(SlrGameRules.BOSS_LEVEL_BONUS),
                    percent=dungeon.getGameRules().getInt(SlrGameRules.HUNTER_XP);
            // Pinned original DungeonScalingHandler, not a fixture assignment to the native body.
            int expectedLevel=boss?22+bonus:Math.max(10,Math.min(30,22+Math.floorMod(body.getUUID().getLeastSignificantBits(),7)-spread));
            int expectedXp=Math.max(0,(int)Math.round(poolXp*((percent/100.0)/(10.0/4.0))));
            if(savedBodies.add(body.getUUID())){
                h.assertTrue(savedBodies.size()<=3,"Only original two-guard/one-boss observations are retained");
                var tag=new CompoundTag();h.assertTrue(body.save(tag),"Live original body saves before prerequisite assertions");
                Path file=evidence.resolve("body-"+body.getUUID()+".nbt");NbtIo.writeCompressed(tag,file);
                var row=new JsonObject();row.addProperty("body",body.getStringUUID());row.addProperty("type",type);row.addProperty("no_ai",body.isNoAi());
                row.addProperty("native_activation",nativeSpawns.contains(body.getUUID()));row.addProperty("level",DungeonLevelHelper.levelOf(body));
                row.addProperty("expected_native_level",expectedLevel);row.addProperty("base_xp",data.getInt("slr_dungeon_base_xp"));
                row.addProperty("pool_xp",poolXp);row.addProperty("expected_native_xp",expectedXp);row.addProperty("native_tags",data.toString());
                row.addProperty("file_sha256",sha(Files.readAllBytes(file)));victimPrerequisites.add(row);writeResult(false);
                com.mojang.logging.LogUtils.getLogger().info("HG_ASHGLASS_VICTIM {}",row);
            }
            h.assertTrue(poolXp>0&&spread==3&&bonus==10&&percent==100&&nativeSpawns.contains(body.getUUID())
                    &&body instanceof DungeonMobEntity original&&original.dungeonRank()==DungeonRank.D
                    &&original.tier()==(boss?MobTier.BOSS:MobTier.NORMAL)&&!body.isNoAi()
                    &&DungeonLevelHelper.levelOf(body)==expectedLevel&&data.getDouble("Level")==expectedLevel
                    &&data.getInt("slr_dungeon_base_xp")==expectedXp&&expectedXp>0
                    &&data.getBoolean("slrdungeons_level_spread")&&data.getBoolean("slrdungeons_boss_level_raised")&&data.getBoolean("slrdungeons_xp_scaled")
                    &&instance.id().toString().equals(data.getString("slr_dungeon_instance"))
                    &&gate.getStringUUID().equals(data.getString("dungeon_tag")),
                    "Real native encounter body retains AI and exact UUID/config-derived native level/reward provenance: "+data);
        }
        void boundaryControls()throws Exception{
            deniedEntry("absent");
            h.assertTrue(!SuppressionGateSettings.status(home.getServer()).adopted()&&!Files.exists(policyFile),
                    "Denied new entry does not silently adopt the optional policy");
            var visitor=TestHunters.opposing(h);civic.players.add(visitor);visitor.observeNativePresences();visitor.acknowledgeNativeTeleports();
            var dispatcher=home.getServer().getCommands().getDispatcher();var source=visitor.player.createCommandSourceStack().withPermission(4);
            var commandNode=dispatcher.getRoot().getChild("huntergates").getChild("suppression");
            boolean canonical=home.getServer().getPlayerList().getPlayer(visitor.player.getUUID())==visitor.player;
            boolean allowed=commandNode.canUse(source),syntaxDenied=false;String command="huntergates suppression enable";
            var row=new JsonObject();row.addProperty("mode","owner-command-refusal");row.addProperty("actor",visitor.player.getStringUUID());
            row.addProperty("canonical",canonical);row.addProperty("branch_allowed",allowed);
            try{row.addProperty("returned",dispatcher.execute(command,source));}
            catch(CommandSyntaxException denied){
                syntaxDenied=denied.getType()==CommandSyntaxException.BUILT_IN_EXCEPTIONS.dispatcherUnknownArgument()
                        &&command.equals(denied.getInput())&&denied.getCursor()==12;
                row.addProperty("syntax",denied.getRawMessage().getString());row.addProperty("cursor",denied.getCursor());
            }
            row.addProperty("native_hidden_branch_denial",syntaxDenied);controls.add(row);writeResult(false);
            h.assertTrue(canonical&&!allowed&&syntaxDenied&&!SuppressionGateSettings.status(home.getServer()).adopted()&&!Files.exists(policyFile),
                    "Even an operator-level different canonical player cannot substitute for the integrated world owner");
            var raw=new CompoundTag();raw.putInt("schema",1);raw.putLong("world_seed",home.getSeed()^1L);raw.putLong("revision",1);raw.putBoolean("enabled",true);
            var foreign=SuppressionGateSavedData.load(raw,home.registryAccess());cache.put(SuppressionGateSavedData.NAME,foreign);
            deniedEntry("foreign-world");command("huntergates suppression enable",0);
            h.assertTrue(foreign.save(new CompoundTag(),home.registryAccess()).equals(raw),"Foreign optional original bytes are preserved");
            NbtIo.writeCompressed(foreign.save(new CompoundTag(),home.registryAccess()),evidence.resolve("foreign-policy-control.nbt"));
            result.addProperty("foreign_policy_sha256",sha(Files.readAllBytes(evidence.resolve("foreign-policy-control.nbt"))));
            var unknown=raw.copy();unknown.putInt("schema",2);unknown.putString("future","retain");
            var future=SuppressionGateSavedData.load(unknown,home.registryAccess());cache.put(SuppressionGateSavedData.NAME,future);
            deniedEntry("unknown-policy");command("huntergates suppression enable",0);
            h.assertTrue(future.save(new CompoundTag(),home.registryAccess()).equals(unknown),"Unknown original policy remains raw");
            NbtIo.writeCompressed(future.save(new CompoundTag(),home.registryAccess()),evidence.resolve("unknown-policy-control.nbt"));
            result.addProperty("unknown_policy_sha256",sha(Files.readAllBytes(evidence.resolve("unknown-policy-control.nbt"))));
            cache.remove(SuppressionGateSavedData.NAME);
            byte[] unreadable={1,2,3,4};Files.createDirectories(policyFile.getParent());Files.write(policyFile,unreadable);
            deniedEntry("unreadable-file");command("huntergates suppression enable",0);
            h.assertTrue(Arrays.equals(unreadable,Files.readAllBytes(policyFile)),"Unrecognized physical policy bytes are never replaced by adoption");
            Files.write(evidence.resolve("unreadable-policy-control.bin"),Files.readAllBytes(policyFile));
            result.addProperty("unreadable_policy_sha256",sha(unreadable));Files.delete(policyFile);cache.remove(SuppressionGateSavedData.NAME);
            var ordinary=SololevelingModEntities.DATAPACK_GATE.get().create(home);h.assertTrue(ordinary!=null,"Original ordinary comparison Gate exists");
            ordinary.setPos(gate.position().add(0,0,2));DatapackDungeonGateHandler.initializeSpawn(ordinary,MobSpawnType.COMMAND);
            h.assertTrue(DatapackDungeonGateHandler.bind(ordinary,ResourceLocation.parse("slrdungeons:kobold_fortress"),ProceduralDungeonRank.D)
                    &&home.addFreshEntity(ordinary),"Actual shipped ordinary identity remains independent");civic.gates.add(ordinary);
            h.assertTrue(SuppressionGateRuntime.beforeNativeEntry(hunter.player,ordinary).isEmpty()
                    &&SuppressionGateRuntime.generationBlocker(dungeon,ResourceLocation.parse("sololeveling:cartenon_temple"),null,null).isEmpty(),
                    "Original ordinary and protected dungeon IDs are not repurposed by this exact-ID boundary");
            command("huntergates suppression enable",1);command("huntergates suppression disable",1);deniedEntry("paused");
            command("huntergates suppression enable",1);snapshot("before-delayed-pause");enter();
            h.assertTrue(gate.getPersistentData().getBoolean("slr_datapack_gate_generating"),"The actual native five-tick generation queue is pending before policy changes");
            command("huntergates suppression disable",1);snapshot("paused-during-native-queue");
        }
        void deniedEntry(String reason){
            double gold=hunter.state().golds;gate.mobInteract(hunter.player,InteractionHand.MAIN_HAND);
            GateEntryManager.handleAction(hunter.player,gate.getStringUUID(),"solo");
            h.assertTrue(hunter.state().golds==gold&&!hunter.state().dungeoning&&!hunter.player.getPersistentData().hasUUID("hs_active_gate")
                    &&!gate.getPersistentData().getBoolean("slr_datapack_gate_generating")&&!DatapackDungeonGateHandler.isGenerated(gate)&&sameInstances(),
                    "Actual native admission refuses "+reason+" before fees, session or generation");
            var row=new JsonObject();row.addProperty("mode","entry-refusal");row.addProperty("reason",reason);row.addProperty("gold_before",gold);row.addProperty("gold_after",hunter.state().golds);
            row.addProperty("instances_before",initialInstances.size());row.addProperty("instances_after",DungeonInstanceSavedData.get(dungeon).size());controls.add(row);
        }
        boolean sameInstances(){return DungeonInstanceSavedData.get(dungeon).listInstances().stream().map(DungeonInstanceSavedData.Instance::id)
                .collect(java.util.stream.Collectors.toSet()).equals(initialInstances);}
        void reopen()throws Exception{
            home.getDataStorage().save();IOUtilities.waitUntilIOWorkerComplete();var original=DungeonInstanceSavedData.get(dungeon);
            var disk=home.getDataStorage().readTagFromDisk(INSTANCES,null,SharedConstants.getCurrentVersion().getDataVersion().getVersion());
            Method load=DungeonInstanceSavedData.class.getDeclaredMethod("load",CompoundTag.class,HolderLookup.Provider.class);load.setAccessible(true);
            var reopened=(DungeonInstanceSavedData)load.invoke(null,disk.getCompound("data"),home.registryAccess());
            h.assertTrue(reopened!=original&&reopened.save(new CompoundTag(),home.registryAccess()).equals(original.save(new CompoundTag(),home.registryAccess())),
                    "Actual original file factory reopens all native fields without resetting the owner");
            var next=reopened.getInstance(instance.id()).orElseThrow();h.assertTrue(next!=instance,"A distinct factory-loaded original Instance retains the same identity");
            home.getDataStorage().set(INSTANCES,reopened);instance=next;world.observedInstance=next;
            h.assertTrue(SuppressionGateRuntime.occupancy(hunter.player).instance()==next&&!SuppressionGateRuntime.allowsFamily(hunter.player,"fire"),
                    "Actual canonical disk owner replacement preserves room authority without a cached actor flag");
            var policy=home.getDataStorage().readTagFromDisk(SuppressionGateSavedData.NAME,null,SharedConstants.getCurrentVersion().getDataVersion().getVersion());
            var loaded=SuppressionGateSavedData.load(policy.getCompound("data"),home.registryAccess());
            h.assertTrue(loaded.healthy(home.getSeed())&&loaded.policy().enabled(),"Original optional policy file also reopens exactly");home.getDataStorage().set(SuppressionGateSavedData.NAME,loaded);
        }
        void snapshot(String phase)throws Exception{
            h.assertTrue(phases.size()<20,"Bounded original-file phase set");
            home.getServer().getPlayerList().saveAll();home.getServer().saveEverything(false,true,true);IOUtilities.waitUntilIOWorkerComplete();
            Path dest=evidence.resolve(phase);Files.createDirectory(dest);var row=new JsonObject();row.addProperty("phase",phase);row.addProperty("tick",home.getGameTime());
            var files=new JsonObject();for(String path:List.of("level.dat","data/"+INSTANCES+".dat","data/"+SuppressionGateSavedData.NAME+".dat","playerdata/"+hunter.player.getUUID()+".dat")){
                Path source=root.resolve(path);if(!Files.exists(source)){h.assertTrue(path.equals("data/"+SuppressionGateSavedData.NAME+".dat")&&!SuppressionGateSettings.status(home.getServer()).adopted()
                        ||path.equals("data/"+INSTANCES+".dat")&&DungeonInstanceSavedData.get(dungeon).size()==0,
                        "Only the unadopted optional policy or original empty, never-dirtied Instance owner may be absent");continue;}
                Path target=dest.resolve(path);Files.createDirectories(target.getParent());Files.copy(source,target);files.addProperty(path,sha(Files.readAllBytes(target)));
            }
            if(gate!=null&&!gate.isRemoved()){var saved=new CompoundTag();h.assertTrue(gate.save(saved),"Live original entrance body saves");NbtIo.writeCompressed(saved,dest.resolve("gate.nbt"));files.addProperty("gate.nbt",sha(Files.readAllBytes(dest.resolve("gate.nbt"))));}
            if(mageBody!=null&&!mageBody.isRemoved()){
                var tag=new CompoundTag();h.assertTrue(mageBody.save(tag),"Actual original NPC body saves");NbtIo.writeCompressed(tag,dest.resolve("npc-body.nbt"));files.addProperty("npc-body.nbt",sha(Files.readAllBytes(dest.resolve("npc-body.nbt"))));
                NbtIo.writeCompressed(mage.save(),dest.resolve("npc-profile.nbt"));files.addProperty("npc-profile.nbt",sha(Files.readAllBytes(dest.resolve("npc-profile.nbt"))));
            }
            row.add("files",files);row.addProperty("mana",HunterMana.current(hunter.player));row.addProperty("gold",hunter.state().golds);row.addProperty("xp",hunter.state().Xp);row.addProperty("level",hunter.state().Level);
            row.addProperty("actual_dimension",hunter.player.level().dimension().location().toString());row.addProperty("instance_present",instance!=null&&DungeonInstanceSavedData.get(dungeon).getInstance(instance.id()).isPresent());
            phases.add(row);writeResult(false);
        }
        void command(String command,int expected)throws Exception{int value=home.getServer().getCommands().getDispatcher().execute(command,hunter.player.createCommandSourceStack().withPermission(4));
            h.assertTrue(value==expected,"Original owner command result: "+command+" -> "+value);}
        void teleport(Vec3 position){hunter.player.connection.teleport(position.x,position.y,position.z,hunter.player.getYRot(),hunter.player.getXRot());hunter.acknowledgeNativeTeleports();}
        long elapsed(){return home.getGameTime()-stageAt;} void advance(int next){stage=next;stageAt=home.getGameTime();}
        boolean outsideMagePrerequisite(){
            double distance=mageBody.distanceTo(mageTarget);
            return mageBody.isAlive()&&!mageBody.isRemoved()&&mageTarget.isAlive()&&!mageTarget.isRemoved()
                    &&mageBody.level()==dungeon&&mageTarget.level()==dungeon
                    &&dungeon.getEntity(mageBody.getUUID())==mageBody&&dungeon.getEntity(mageTarget.getUUID())==mageTarget
                    &&civic.data.getHunterProfile(mage.hunterId)==mage&&HunterPresenceManager.profileFor(civic.data,mageBody)==mage
                    &&mageBody.getTarget()==mageTarget&&originalMageLoadout.equals(mage.combatSkillLoadout)
                    &&HunterThreatRules.isHostile(mageBody,mageTarget)&&HunterVisibilityManager.canDetect(mageBody,mageTarget)
                    &&mageBody.hasLineOfSight(mageTarget)&&distance==8.0
                    &&originalMageSkills.stream().anyMatch(skill->distance>=skill.idealMinRange()&&distance<=skill.idealMaxRange())
                    &&SuppressionGateRuntime.occupancy(mageBody)==null&&SuppressionGateRuntime.occupancy(mageTarget)==null
                    &&dungeon.isPositionEntityTicking(mageBody.blockPosition())&&dungeon.isPositionEntityTicking(mageTarget.blockPosition())
                    &&dungeon.noCollision(mageBody)&&dungeon.noCollision(mageTarget)
                    &&hunter.player.serverLevel()==dungeon&&home.getServer().getPlayerList().getPlayer(hunter.player.getUUID())==hunter.player;
        }
        void mageWaitObservation(String boundary)throws Exception{
            h.assertTrue(mageWaitObservations.size()<12,"Bounded original outside tactical wait observations");
            var row=new JsonObject();var tag=mageBody.getPersistentData();
            row.addProperty("boundary",boundary);row.addProperty("tick",home.getGameTime());row.addProperty("dungeon_tick",dungeon.getGameTime());
            row.addProperty("stage",stage);row.addProperty("stage_at",stageAt);row.addProperty("elapsed",elapsed());
            row.addProperty("profile",mage.hunterId.toString());row.addProperty("body",mageBody.getStringUUID());
            row.addProperty("current_profile",civic.data.getHunterProfile(mage.hunterId)==mage);
            row.addProperty("body_profile",HunterPresenceManager.profileFor(civic.data,mageBody)==mage);
            row.addProperty("presence_body",String.valueOf(mage.presenceEntityId));
            row.addProperty("body_alive",mageBody.isAlive());row.addProperty("body_removed",mageBody.isRemoved());
            row.addProperty("body_removal_reason",String.valueOf(mageBody.getRemovalReason()));
            row.addProperty("body_loaded",dungeon.getEntity(mageBody.getUUID())==mageBody);
            row.addProperty("body_ticks",mageBody.tickCount);row.addProperty("body_position",mageBody.position().toString());
            row.addProperty("body_motion",mageBody.getDeltaMovement().toString());row.addProperty("body_on_ground",mageBody.onGround());
            row.addProperty("body_no_ai",mageBody.isNoAi());row.addProperty("body_health",mageBody.getHealth());
            row.addProperty("body_entity_ticking",dungeon.isPositionEntityTicking(mageBody.blockPosition()));
            row.addProperty("target",mageTarget.getStringUUID());row.addProperty("current_target",mageBody.getTarget()==null?"":mageBody.getTarget().getStringUUID());
            row.addProperty("target_alive",mageTarget.isAlive());row.addProperty("target_removed",mageTarget.isRemoved());
            row.addProperty("target_removal_reason",String.valueOf(mageTarget.getRemovalReason()));
            row.addProperty("target_loaded",dungeon.getEntity(mageTarget.getUUID())==mageTarget);
            row.addProperty("target_ticks",mageTarget.tickCount);row.addProperty("target_position",mageTarget.position().toString());
            row.addProperty("target_motion",mageTarget.getDeltaMovement().toString());row.addProperty("target_no_ai",mageTarget.isNoAi());
            row.addProperty("target_health",mageTarget.getHealth());row.addProperty("target_max_health",mageTarget.getMaxHealth());
            row.addProperty("target_entity_ticking",dungeon.isPositionEntityTicking(mageTarget.blockPosition()));
            row.addProperty("distance",mageBody.distanceTo(mageTarget));row.addProperty("line_of_sight",mageBody.hasLineOfSight(mageTarget));
            row.addProperty("hostile",HunterThreatRules.isHostile(mageBody,mageTarget));row.addProperty("detectable",HunterVisibilityManager.canDetect(mageBody,mageTarget));
            row.addProperty("body_in_room",SuppressionGateRuntime.occupancy(mageBody)!=null);
            row.addProperty("target_in_room",SuppressionGateRuntime.occupancy(mageTarget)!=null);
            row.addProperty("native_fire_allowed",SuppressionGateRuntime.allowsFamily(mageBody,"fire"));
            row.addProperty("original_loadout",originalMageLoadout);row.addProperty("current_loadout",mage.combatSkillLoadout);
            row.addProperty("personality",mage.combatPersonality);row.addProperty("strategy",mage.combatStrategy);
            row.addProperty("profile_level",mage.level);row.addProperty("profile_status",String.valueOf(mage.status));
            row.addProperty("injury_days",mage.injuryDaysRemaining);row.addProperty("skills",mage.combatSkillsUsed);
            row.addProperty("profile_fatigue",mage.combatFatigue);row.addProperty("body_fatigue",tag.getInt("hs_ai_fatigue"));
            row.addProperty("last_decision",tag.getLong("hs_ai_last_decision"));row.addProperty("global_ready",tag.getLong("hs_ai_global_ready"));
            row.addProperty("last_skill",tag.getString("hs_ai_last_skill"));String tags=tag.toString();
            row.addProperty("native_body_tags",tags.substring(0,Math.min(tags.length(),8_192)));
            row.addProperty("native_body_tags_truncated",tags.length()>8_192);
            row.addProperty("player_registered",home.getServer().getPlayerList().getPlayer(hunter.player.getUUID())==hunter.player);
            row.addProperty("player_connected",hunter.player.connection.getConnection().isConnected());
            row.addProperty("player_dimension",hunter.player.serverLevel().dimension().location().toString());
            row.addProperty("player_position",hunter.player.position().toString());
            var ranges=new JsonArray();for(var skill:originalMageSkills){var value=new JsonObject();
                value.addProperty("name",skill.name());value.addProperty("kind",skill.kind().name());
                value.addProperty("minimum",skill.idealMinRange());value.addProperty("maximum",skill.idealMaxRange());
                value.addProperty("fatigue_cost",skill.fatigueCost());value.addProperty("potency",skill.potency());value.addProperty("major",skill.major());ranges.add(value);}
            row.add("original_skill_ranges",ranges);mageWaitObservations.add(row);writeResult(false);
            com.mojang.logging.LogUtils.getLogger().info("HG_ASHGLASS_NPC_WAIT {}",row);
        }
        void mageObservation(String boundary)throws Exception{
            h.assertTrue(mageObservations.size()<4&&Set.of("created","suppressed","restored","failure").contains(boundary),
                    "Bounded original tactical prerequisite observations");
            var row=new JsonObject();row.addProperty("boundary",boundary);row.addProperty("tick",home.getGameTime());
            row.addProperty("stage",stage);row.addProperty("stage_at",stageAt);row.addProperty("profile",mage.hunterId.toString());
            row.addProperty("body",mageBody.getStringUUID());row.addProperty("body_position",mageBody.position().toString());
            row.addProperty("body_alive",mageBody.isAlive());row.addProperty("body_loaded",dungeon.getEntity(mageBody.getUUID())==mageBody);
            row.addProperty("current_target",mageBody.getTarget()==null?"":mageBody.getTarget().getStringUUID());
            row.addProperty("target",mageTarget.getStringUUID());row.addProperty("target_type",BuiltInRegistries.ENTITY_TYPE.getKey(mageTarget.getType()).toString());
            row.addProperty("target_position",mageTarget.position().toString());row.addProperty("target_alive",mageTarget.isAlive());
            row.addProperty("target_removed",mageTarget.isRemoved());row.addProperty("target_removal_reason",String.valueOf(mageTarget.getRemovalReason()));
            row.addProperty("target_loaded",dungeon.getEntity(mageTarget.getUUID())==mageTarget);
            row.addProperty("target_health",mageTarget.getHealth());row.addProperty("target_max_health",mageTarget.getMaxHealth());
            row.addProperty("hostile",HunterThreatRules.isHostile(mageBody,mageTarget));
            row.addProperty("detectable",HunterVisibilityManager.canDetect(mageBody,mageTarget));
            row.addProperty("skills",mage.combatSkillsUsed);row.addProperty("profile_fatigue",mage.combatFatigue);
            row.addProperty("body_fatigue",mageBody.getPersistentData().getInt("hs_ai_fatigue"));
            row.addProperty("last_decision",mageBody.getPersistentData().getLong("hs_ai_last_decision"));
            row.addProperty("global_ready",mageBody.getPersistentData().getLong("hs_ai_global_ready"));
            row.addProperty("native_purity_enabled",dungeon.getGameRules().getBoolean(SlrGameRules.DUNGEONS_ARE_OURS));
            row.addProperty("encounter_activation",nativeSpawns.contains(mageTarget.getUUID()));
            String file="tactical-target-"+boundary+".nbt";var nativeState=mageTarget.saveWithoutId(new CompoundTag());
            NbtIo.writeCompressed(nativeState,evidence.resolve(file));row.addProperty("native_target_state_file",file);
            row.addProperty("native_target_state_sha256",sha(Files.readAllBytes(evidence.resolve(file))));
            mageObservations.add(row);writeResult(false);com.mojang.logging.LogUtils.getLogger().info("HG_ASHGLASS_NPC {}",row);
        }
        String mageDiagnostic(){return "profile="+mage.hunterId+",body="+mageBody.position()+",target="+mageBody.getTarget()
                +",targetId="+mageTarget.getUUID()+",targetAlive="+mageTarget.isAlive()+",targetRemoved="+mageTarget.isRemoved()
                +",targetRemoval="+mageTarget.getRemovalReason()+",targetLoaded="+(dungeon.getEntity(mageTarget.getUUID())==mageTarget)
                +",targetHealth="+mageTarget.getHealth()+"/"+mageTarget.getMaxHealth()
                +",used="+mage.combatSkillsUsed+",fatigue="+mage.combatFatigue+",tags="+mageBody.getPersistentData();}
        String diagnostic(){return "kind="+kind+",stage="+stage+",elapsed="+elapsed()+",total="+(home.getGameTime()-started)+",world="+hunter.player.level().dimension().location()+",player="+hunter.player.position()+",instance="+(instance==null?"none":instance.id())+",attacks="+attacks+",kills="+killed+",damage="+damage;}
        void finish()throws Exception{result.addProperty("elapsed_native_ticks",home.getGameTime()-started);result.addProperty("attacks",attacks);
            var victims=new JsonArray();for(UUID id:savedBodies){var row=new JsonObject();row.addProperty("id",id.toString());row.addProperty("file","body-"+id+".nbt");
                row.addProperty("sha256",sha(Files.readAllBytes(evidence.resolve("body-"+id+".nbt"))));row.addProperty("native_activation",nativeSpawns.contains(id));row.addProperty("damage",damage.getOrDefault(id,0F));row.addProperty("uncancelled_death",deaths.contains(id));victims.add(row);}
            result.add("victims",victims);result.addProperty("complete_native_return",clearToken);writeResult(true);
            com.mojang.logging.LogUtils.getLogger().info("HG_ASHGLASS_NATIVE {}",diagnostic());}
        void failure(Throwable failure)throws Exception{
            result.addProperty("failure",String.valueOf(failure));result.addProperty("diagnostic",diagnostic());
            if(mage!=null&&mageBody!=null&&mageTarget!=null)try{
                if(stage==21)mageWaitObservation("failure-before-teardown");mageObservation("failure");}
            catch(Throwable observation){result.addProperty("native_npc_observation_failure",observation.toString());}
            writeResult(false);
        }
        void writeResult(boolean passed)throws Exception{result.addProperty("native_assertions_passed",passed);Files.writeString(evidence.resolve("result.json"),new GsonBuilder().setPrettyPrinting().create().toJson(result));}
        @Override public void close(){
            if(closed)return;closed=true;NeoForge.EVENT_BUS.unregister(observer);var failures=new ArrayList<Throwable>();
            try{if(mageBody!=null)mageBody.discard();if(mageTarget!=null)mageTarget.discard();
                if(mage!=null)civic.data.allHunterProfiles().removeIf(profile->profile==mage);
                if(instance!=null)for(var portal:dungeon.getEntitiesOfClass(Portal12Entity.class,new AABB(instance.playerStart().orElseThrow()).inflate(64),
                        body->instance.id().toString().equals(body.getPersistentData().getString("slr_dungeon_instance"))))portal.discard();
            }catch(Throwable failure){failures.add(failure);}
            try{world.close();}catch(Throwable failure){failures.add(failure);}
            try{home.getServer().setSingleplayerProfile(previousOwner);if(hadCached)cache.put(SuppressionGateSavedData.NAME,previousPolicy);else cache.remove(SuppressionGateSavedData.NAME);
                if(previousPolicyFile==null)Files.deleteIfExists(policyFile);else Files.write(policyFile,previousPolicyFile);
            }catch(Throwable failure){failures.add(failure);}
            if(!failures.isEmpty())throw new IllegalStateException("Ashglass fixture restoration failed",failures.getFirst());
        }
    }
    public static final class Observer{
        final Fixture f;Observer(Fixture fixture){f=fixture;}
        @SubscribeEvent(priority=EventPriority.LOWEST,receiveCanceled=true)public void spawned(EntityJoinLevelEvent event){
            var body=event.getEntity();if(event.isCanceled()||body.level()!=f.dungeon||!(body instanceof Mob)||body instanceof Portal12Entity)return;
            if(StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE).walk(frames->frames.limit(40)
                    .anyMatch(frame->frame.getDeclaringClass()==DungeonEncounterRuntime.class&&frame.getMethodName().equals("activate"))))f.nativeSpawns.add(body.getUUID());
        }
        @SubscribeEvent public void damaged(LivingDamageEvent.Post event){if(event.getSource().getEntity()==f.hunter.player&&event.getNewDamage()>0)
            f.damage.merge(event.getEntity().getUUID(),event.getNewDamage(),Float::sum);}
        @SubscribeEvent(priority=EventPriority.LOWEST,receiveCanceled=true)public void died(LivingDeathEvent event){if(!event.isCanceled()&&event.getSource().getEntity()==f.hunter.player)f.deaths.add(event.getEntity().getUUID());}
    }
    private static BlockPos center(DungeonInstanceSavedData.Bounds b){return new BlockPos((b.min().getX()+b.max().getX())/2,b.min().getY()+1,(b.min().getZ()+b.max().getZ())/2);}
    private static Object field(Object owner,Class<?> type,String name)throws Exception{Field field=type.getDeclaredField(name);field.setAccessible(true);return field.get(owner);}
    private static String sha(byte[] bytes)throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));}
}
