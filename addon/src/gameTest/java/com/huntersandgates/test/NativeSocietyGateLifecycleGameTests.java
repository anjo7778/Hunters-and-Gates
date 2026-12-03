package com.huntersandgates.test;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.nexshey.huntersociety.compat.GateTimeCompatibility;
import com.nexshey.huntersociety.data.GuildOperationRecord;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.gate.GateBreakResponseManager;
import com.nexshey.huntersociety.gate.GateEntryManager;
import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.monster.MonsterSocietySavedData;
import com.huntersandgates.monster.MonsterSocietyServer;
import com.huntersandgates.monster.MonsterSocietyState;
import com.huntersandgates.monster.NativeMonsterGateBridge;
import fr.saruki.slrdungeons.config.SlrGameRules;
import fr.saruki.slrdungeons.dungeon.definition.ContentIndex;
import fr.saruki.slrdungeons.world.event.SurpriseRedGates;
import java.lang.reflect.Field;
import java.util.*;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.progress.LoggerChunkProgressListener;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DerivedLevelData;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.dungeon.DatapackDungeonGateHandler;
import net.solocraft.dungeon.ProceduralDungeonRank;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.dungeon.runtime.DungeonReturnPortalSpawner;
import net.solocraft.entity.DatapackGateEntity;
import net.solocraft.entity.Portal1Entity;
import net.solocraft.entity.Portal12Entity;
import net.solocraft.init.SololevelingModEntities;
import net.solocraft.init.SololevelingModGameRules;
import net.solocraft.guild.GuildGateHelper;
import net.solocraft.network.SololevelingModVariables;
import net.solocraft.util.GateCompletionTokens;

/**
 * Actual native lifecycle owners, with bounded fixture preparation. The deadline
 * starts from saved native age; the red encounter uses the native chance gamerule.
 * No fixture calls a completion setter or creates an escaped monster. The red
 * journey also leaves its instance, ownership and exit to the native owner. The
 * neighboring-gate variant adds real native portal controls to the expiry scan.
 */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyGateLifecycleGameTests {
    private static final String DEADLINE = "huntersgates_native_gate_deadline";
    private static final String NEIGHBORS = "huntersgates_native_gate_neighbors";
    private static final String RED = "huntersgates_native_red_gate_journey";
    private static final ResourceLocation DUNGEON = ResourceLocation.parse("slrdungeons:blood_catacombs");
    private static final ResourceKey<Level> DESTINATION = ResourceKey.create(Registries.DIMENSION,
            ResourceLocation.parse("sololeveling:dungeon_dimension_d"));

    @BeforeBatch(batch = DEADLINE)
    public static void prepareDeadlineRegion(ServerLevel level) { NativeSocietyGateRightsGameTests.loadTheActualCivicFixtureRegion(level); }
    @AfterBatch(batch = DEADLINE)
    public static void restoreDeadlineRegion(ServerLevel level) { NativeSocietyGateRightsGameTests.restoreTheFixtureRegionTickets(level); }
    @BeforeBatch(batch = NEIGHBORS)
    public static void prepareNeighborRegion(ServerLevel level) { NativeSocietyGateRightsGameTests.loadTheActualCivicFixtureRegion(level); }
    @AfterBatch(batch = NEIGHBORS)
    public static void restoreNeighborRegion(ServerLevel level) { NativeSocietyGateRightsGameTests.restoreTheFixtureRegionTickets(level); }
    @BeforeBatch(batch = RED)
    public static void prepareRedRegion(ServerLevel level) { NativeSocietyGateRightsGameTests.loadTheActualCivicFixtureRegion(level); }
    @AfterBatch(batch = RED)
    public static void restoreRedRegion(ServerLevel level) { NativeSocietyGateRightsGameTests.restoreTheFixtureRegionTickets(level); }

    @GameTest(template = "empty", batch = DEADLINE, timeoutTicks = 12_000)
    public static void savedNativeDeadlineExpiresOnNativeTicksAndSpawnsOneRealBreak(GameTestHelper helper) {
        run(helper, false, false);
    }

    @GameTest(template = "empty", batch = NEIGHBORS, timeoutTicks = 12_000)
    public static void nativeExpiryExcludesAdjacentYoungGateAndReturnPortalBodies(GameTestHelper helper) {
        run(helper, false, true);
    }

    @GameTest(template = "empty", batch = RED, timeoutTicks = 30_000)
    public static void nativeSurpriseRedGatePersistsLockoutAndReturnsOnlyAfterActualBossDeath(GameTestHelper helper) {
        run(helper, true, false);
    }

    private static final String COLLECTOR="huntersgates_native_collector_post_admission";
    @BeforeBatch(batch=COLLECTOR)
    public static void prepareCollectorRegion(ServerLevel level){NativeSocietyGateRightsGameTests.loadTheActualCivicFixtureRegion(level);}
    @AfterBatch(batch=COLLECTOR)
    public static void restoreCollectorRegion(ServerLevel level){NativeSocietyGateRightsGameTests.restoreTheFixtureRegionTickets(level);}

    /** Controlled post-admission fixture. The native generator/entry and encounter
     * activation remain player-specific; do not count this as an autonomous raid. */
    @GameTest(template="empty",batch=COLLECTOR,timeoutTicks=12_000)
    public static void admittedCollectorTransfersExactOriginalDropAndDeniesReplay(GameTestHelper helper){
        Fixture[] current={null};boolean[] done={false};long started=System.nanoTime();
        BlockPos origin=new BlockPos(26_008,81,26_008);
        Runnable close=()->{
            if(done[0])return;done[0]=true;
            if(current[0]!=null)current[0].close();
        };
        helper.testInfo.addListener(new GameTestListener(){
            public void testStructureLoaded(GameTestInfo info){}
            public void testPassed(GameTestInfo info,GameTestRunner runner){close.run();}
            public void testFailed(GameTestInfo info,GameTestRunner runner){close.run();}
            public void testAddedForRerun(GameTestInfo old,GameTestInfo next,GameTestRunner runner){close.run();}
        });
        helper.onEachTick(()->{
            if(done[0])return;
            try{
                helper.assertTrue(System.nanoTime()-started<TimeUnit.SECONDS.toNanos(90),"Bounded post-admission fixture preparation");
                if(current[0]==null){
                    if(!capitalReady(helper.getLevel()))return;
                    current[0]=new Fixture(helper);
                    current[0].dungeon=current[0].nativeDungeonLevel();
                    current[0].force(origin);
                    return;
                }
                Fixture f=current[0];var chunk=new ChunkPos(origin);
                if(!f.dungeon.areEntitiesLoaded(chunk.toLong())||!f.dungeon.isPositionEntityTicking(origin))return;
                checkCollectorBridge(f,origin);
                close.run();helper.succeed();
            }catch(Throwable failure){
                try{close.run();}catch(Throwable cleanup){failure.addSuppressed(cleanup);}
                if(failure instanceof RuntimeException runtime)throw runtime;
                if(failure instanceof Error fatal)throw fatal;
                throw new IllegalStateException("Native collector fixture failed",failure);
            }
        });
    }

    private static void checkCollectorBridge(Fixture f,BlockPos origin)throws Exception{
        var helper=f.helper;var c=f.civic;var level=f.dungeon;
        var registry=DungeonInstanceSavedData.get(level);UUID id=UUID.randomUUID();
        var guild=c.guilds.createGuild("Collector fixture "+id.toString().substring(0,8),UUID.randomUUID(),"Autonomous collector fixture");
        helper.assertTrue(guild!=null,"Actual native guild exists");
        c.createdGuilds.add(guild);guild.level=10;
        var guildProfile=new com.nexshey.huntersociety.data.SocietyGuildProfile(guild.id,"hg_collector_"+id,
                com.nexshey.huntersociety.data.GuildStrategy.ECONOMIC,1_000_000,90);
        guildProfile.targetRosterSize=50;c.data.putProfile(guildProfile);c.countries.registerGuild(guild.id,0);
        c.data.getOrCreateGuildEconomyAccount(guild.id).treasury=1_000_000;
        Entity nativeGate=c.gate();
        helper.assertTrue(com.nexshey.huntersociety.gate.GateOperationsManager.claimForNpc(f.server,guild,guildProfile,nativeGate),
                "Native guild claim exists on the actual loaded Gate");
        nativeGate.getPersistentData().putString("slr_datapack_gate_instance",id.toString());
        var life=com.huntersandgates.society.SocietyServices.state(f.server).life();
        var profiles=new ArrayList<com.nexshey.huntersociety.data.SocietyHunterProfile>();
        var bodies=new ArrayList<Entity>();var blocks=new LinkedHashMap<BlockPos,BlockState>();
        try{
            for(int x=-4;x<=4;x++)for(int z=-4;z<=4;z++)for(int y=-1;y<=3;y++){
                BlockPos pos=origin.offset(x,y,z);blocks.put(pos,level.getBlockState(pos));
                level.setBlock(pos,y==-1?Blocks.STONE.defaultBlockState():Blocks.AIR.defaultBlockState(),3);
            }
            for(int i=0;i<2;i++){
                var profile=new com.nexshey.huntersociety.data.SocietyHunterProfile(UUID.randomUUID(),null,
                        i==0?"Collector fixture fighter":"Collector fixture worker","E","Fighter");
                profile.joinGuild(guild.id,0);profiles.add(profile);c.data.putHunterProfile(profile);
                guild.hunters.add(new net.solocraft.guild.GuildHunter(profile.hunterId,profile.name,profile.rank,profile.hunterClass));
                life.enroll(profile.hunterId,i==0?com.huntersandgates.society.life.LifeState.Career.HUNTER:
                                com.huntersandgates.society.life.LifeState.Career.MATERIAL_COLLECTOR,
                        com.huntersandgates.society.life.LifeState.Specialty.GENERAL,"Work",false,25,false,c.cycle(),0,0);
                life.observe(profile.hunterId,c.cycle(),0,0,true,false,0,com.huntersandgates.society.life.LifeState.Routine.AVAILABLE);
                c.countries.enroll(profile.hunterId,false,"",c.fixtureOrigin.getX(),c.fixtureOrigin.getZ(),true,null,c.cycle());
                c.state.observe(profile.hunterId,false,profile.name,0,"E",com.huntersandgates.society.civic.CivicState.LicenseStatus.ACTIVE,c.cycle());
                var body=SololevelingModEntities.HUNTER.get().create(level);
                helper.assertTrue(body!=null,"Actual native Hunter body factory");
                body.setPos(Vec3.atBottomCenterOf(origin.offset(i==0?-2:1,0,0)));
                body.setNoAi(true);body.setNoGravity(true);
                com.nexshey.huntersociety.presence.HunterPresenceManager.syncIdentity(profile,body,level.getGameTime());
                helper.assertTrue(level.addFreshEntity(body),"Real native worker body is loaded");
                profile.presenceEntityId=body.getUUID();bodies.add(body);
            }
            var fighter=(net.solocraft.entity.HunterEntity)bodies.get(0);
            var worker=(net.solocraft.entity.HunterEntity)bodies.get(1);
            var workerProfile=profiles.get(1);
            var creation=registry.create(id,DUNGEON,level.dimension(),7L,10,level.getGameTime());
            helper.assertTrue(creation.success(),"Native SavedData admits controlled post-entry fixture record");
            var instance=registry.getInstance(id).orElseThrow();
            helper.assertTrue(instance.addRoom("fixture",DUNGEON,net.minecraft.world.level.block.Rotation.NONE,
                    new DungeonInstanceSavedData.Bounds(origin.offset(-4,-1,-4),origin.offset(4,3,4))),
                    "Native room record bounds the physical test area");
            for(var profile:profiles)helper.assertTrue(instance.addParticipant(profile.hunterId),"Controlled native roster has exact guild member");
            helper.assertTrue(guild.id.equals(com.huntersandgates.immersion.NativeDungeonMaterialWork.guildForInstance(level,id)),
                    "Actual native roster and claim prove one autonomous guild");
            var encounterResult=instance.createEncounter("fixture",ResourceLocation.parse("minecraft:skeleton"),false,1,0);
            helper.assertTrue(encounterResult.success(),"Native encounter record created for the controlled fixture");
            var encounter=instance.encounter("fixture").orElseThrow();
            var mob=net.minecraft.world.entity.EntityType.SKELETON.create(level);
            helper.assertTrue(mob!=null,"Actual native living body available");
            mob.setPos(Vec3.atBottomCenterOf(origin));mob.setNoAi(true);mob.setNoGravity(true);
            mob.getPersistentData().putString("slr_dungeon_instance",id.toString());
            mob.getPersistentData().putString("slr_dungeon_encounter","fixture");
            helper.assertTrue(level.addFreshEntity(mob),"Native tracked mob body loaded");bodies.add(mob);
            encounter.activate();helper.assertTrue(encounter.trackMob(mob.getUUID()),"Native encounter tracks exact original body");
            var damage=level.damageSources().mobAttack(fighter);
            // Explicit post-entry fixture event inputs, not a claim of native
            // NPC-only encounter generation, actual combat, or automatic exit.
            com.huntersandgates.immersion.NativeDungeonMaterialWork.beforeNativeDeath(
                    new net.neoforged.neoforge.event.entity.living.LivingDeathEvent(mob,damage));
            var original=new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BONE,3);
            original.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal("Exact collector fixture stock"));
            var drop=new net.minecraft.world.entity.item.ItemEntity(level,origin.getX()+.5,origin.getY()+.25,origin.getZ()+.5,original.copy());
            drop.setNoGravity(true);
            com.huntersandgates.immersion.NativeDungeonMaterialWork.observeDrops(
                    new net.neoforged.neoforge.event.entity.living.LivingDropsEvent(mob,damage,List.of(drop),true));
            helper.assertTrue(level.addFreshEntity(drop),"Original fixture drop joins the real native level");bodies.add(drop);
            var services=com.huntersandgates.society.SocietyServices.state(f.server);var commerce=services.commerce();
            var lotId=com.huntersandgates.society.commerce.CommerceState.materialLotId(drop.getUUID());
            helper.assertTrue(!com.huntersandgates.society.commerce.CommerceService.collectDungeonMaterial(worker,drop)
                    &&commerce.lot(lotId)==null,"An uncleared instance never authorizes collection");
            // The fixture supplies the native post-completion boundary. The
            // production collector never calls these setters.
            encounter.markCompleted();instance.setCompleted(true);
            c.state.conceal(workerProfile.hunterId,true);
            helper.assertTrue(!com.huntersandgates.society.commerce.CommerceService.collectDungeonMaterial(worker,drop)
                    &&!drop.isRemoved(),"Concealed worker cannot acquire the stock");
            c.state.conceal(workerProfile.hunterId,false);
            UUID foreign=UUID.randomUUID();instance.addParticipant(foreign);
            helper.assertTrue(!com.huntersandgates.society.commerce.CommerceService.collectDungeonMaterial(worker,drop)
                    &&!drop.isRemoved(),"An unproven participant invalidates the guild-only work boundary");
            instance.removeParticipant(foreign);
            helper.assertTrue(com.huntersandgates.society.commerce.CommerceService.collectDungeonMaterial(worker,drop),
                    "Admitted active licensed collector moves the exact original local drop into native guild escrow");
            var lot=commerce.lot(lotId);
            helper.assertTrue(drop.isRemoved()&&lot!=null
                    &&lot.owner.equals(com.huntersandgates.society.commerce.CommerceState.Owner.guild(guild.id))
                    &&lot.dungeonMaterialSource.equals(drop.getUUID())
                    &&net.minecraft.world.item.ItemStack.matches(original,net.minecraft.world.item.ItemStack.parseOptional(f.server.registryAccess(),lot.stack))
                    &&life.person(workerProfile.hunterId).workDays()==1,
                    "Exactly one original count, component identity and work receipt survive collection");
            helper.assertTrue(!com.huntersandgates.society.commerce.CommerceService.collectDungeonMaterial(worker,drop)
                    &&commerce.lots().size()==1&&life.person(workerProfile.hunterId).workDays()==1,
                    "Replaying the removed original cannot duplicate stock or work");
            var restored=com.huntersandgates.society.commerce.CommerceState.fromTag(commerce.toTag());
            helper.assertTrue(restored.materialRecovered(drop.getUUID())&&restored.lot(lotId).stack.equals(lot.stack),
                    "Exact native escrow and source receipt survive codec reload");
        }finally{
            for(Entity body:bodies)if(!body.isRemoved())body.discard();
            registry.remove(id);
            for(var profile:profiles)c.data.allHunterProfiles().remove(profile);
            blocks.forEach((pos,state)->level.setBlock(pos,state,3));
        }
    }

    private static void run(GameTestHelper helper, boolean red, boolean neighbors) {
        Fixture[] current = {null};
        boolean[] closed = {false};
        long started = System.nanoTime();
        Runnable close = () -> {
            if (closed[0]) return;
            closed[0] = true;
            if (current[0] != null) current[0].close();
        };
        helper.testInfo.addListener(new GameTestListener() {
            public void testStructureLoaded(GameTestInfo info) {}
            public void testPassed(GameTestInfo info, GameTestRunner runner) { close.run(); }
            public void testFailed(GameTestInfo info, GameTestRunner runner) { close.run(); }
            public void testAddedForRerun(GameTestInfo old, GameTestInfo next, GameTestRunner runner) { close.run(); }
        });
        // Register once: adding callbacks while GameTest iterates them is unsafe.
        helper.onEachTick(() -> {
            if (closed[0]) return;
            try {
                helper.assertTrue(System.nanoTime() - started < TimeUnit.SECONDS.toNanos(red ? 120 : 45),
                        "The real native lifecycle finishes within its wall-clock bound; stage="
                                + (current[0] == null ? "preparation" : current[0].stage));
                if (current[0] == null) {
                    if (!capitalReady(helper.getLevel())) return;
                    current[0] = new Fixture(helper);
                    if (red) current[0].startRed(); else current[0].startDeadline();
                    if (neighbors) current[0].addYoungGateNeighbors();
                    return;
                }
                if (red ? current[0].tickRed() : current[0].tickDeadline()) {
                    close.run();
                    helper.succeed();
                }
            } catch (Throwable failure) {
                try { close.run(); } catch (Throwable cleanupFailure) { failure.addSuppressed(cleanupFailure); }
                if (failure instanceof RuntimeException runtime) throw runtime;
                throw new IllegalStateException("Native gate lifecycle fixture failed", failure);
            }
        });
    }

    private static boolean capitalReady(ServerLevel level) {
        var city = new CountryState(56, new CountryConfig(1, 65_536, 0)).country(0).cities().getFirst();
        ChunkPos center = new ChunkPos(new BlockPos(city.x(), 80, city.z()));
        for (int x = center.x - 1; x <= center.x + 1; x++) for (int z = center.z - 1; z <= center.z + 1; z++) {
            if (!level.areEntitiesLoaded(ChunkPos.asLong(x, z))
                    || !level.isPositionEntityTicking(new ChunkPos(x, z).getMiddleBlockPosition(80))) return false;
        }
        return true;
    }

    private static final class Fixture implements AutoCloseable {
        final GameTestHelper helper;
        final NativeSocietyGateRightsGameTests.Fixture civic;
        final ServerLevel overworld;
        final MinecraftServer server;
        final List<Runnable> cleanup = new ArrayList<>();
        final Map<BlockPos, BlockState> floor = new LinkedHashMap<>();
        final Map<Long, Boolean> dungeonTickets = new LinkedHashMap<>();
        final Set<UUID> killed = new HashSet<>();
        final Set<UUID> previousInstances = new HashSet<>();
        final List<Mob> youngGateNeighbors = new ArrayList<>();
        final Set<UUID> fixtureIncidents = new HashSet<>();
        TestHunters hunter;
        Entity gate;
        Portal1Entity activeGate;
        ServerLevel dungeon;
        UUID instanceId;
        DungeonInstanceSavedData.Instance observedInstance;
        CompoundTag decisionBefore;
        double lifetime;
        long tickStarted;
        int stage;
        boolean closed;
        boolean nativeClearReceiptObserved;

        Fixture(GameTestHelper helper) throws Exception {
            this.helper = helper;
            NativeSocietyEncounterGameTests.prepareNativeBridge(helper);
            civic = new NativeSocietyGateRightsGameTests.Fixture(helper);
            overworld = helper.getLevel(); server = overworld.getServer();
        }

        void player() throws Exception {
            hunter = civic.player(true);
            hunter.player.getAbilities().invulnerable = true;
            civic.online(hunter.player);
            for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) for (int y = -1; y <= 3; y++) {
                BlockPos p = civic.fixtureOrigin.offset(x, y, z);
                floor.put(p, overworld.getBlockState(p));
                overworld.setBlock(p, y == -1 ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
            }
            overworld.addNewPlayer(hunter.player);
        }

        void startDeadline() throws Exception {
            player();
            isolateServerMap(MonsterSocietyServer.class, "ACTIVE",
                    new MonsterSocietySavedData(new MonsterSocietyState(overworld.getSeed(), overworld.getGameTime() / 24_000)));
            for (String name : List.of("WATCHED", "DEATHS", "REINFORCEMENT", "LOADED_THREATS"))
                isolateServerMap(NativeMonsterGateBridge.class, name, null);
            booleanRule(overworld, SololevelingModGameRules.SOLO_DUNGEON_BREAK, true);
            booleanRule(overworld, SololevelingModGameRules.SOLO_LEVELING_STORY_MODE, false);
            var variables = SololevelingModVariables.MapVariables.get(overworld);
            boolean reset = variables.portalreset; variables.portalreset = false;
            cleanup.add(() -> variables.portalreset = reset);
            // Existing guilds cannot interfere with this exact expiry observation.
            for (var profile : civic.data.allProfiles()) {
                int previous = profile.recoveryDaysRemaining;
                profile.recoveryDaysRemaining = 1;
                cleanup.add(() -> profile.recoveryDaysRemaining = previous);
            }
            gate = civic.gate();
            lifetime = GateTimeCompatibility.gateLifetimeTicks();
            helper.assertTrue(lifetime > 2, "The pinned native ten-day deadline is available");
            gate.getPersistentData().putDouble("PortalLife", lifetime - 2);
            CompoundTag saved = gate.saveWithoutId(new CompoundTag());
            UUID id = gate.getUUID();
            gate.setRemoved(Entity.RemovalReason.UNLOADED_TO_CHUNK);
            gate = SololevelingModEntities.PORTAL_1.get().create(overworld);
            helper.assertTrue(gate != null, "The real native portal restore factory exists");
            gate.load(saved); civic.gates.add(gate);
            helper.assertTrue(overworld.addFreshEntity(gate) && id.equals(gate.getUUID())
                            && gate.getPersistentData().getDouble("PortalLife") == lifetime - 2
                            && !gate.getPersistentData().getBoolean("hs_force_gate_break"),
                    "Actual entity save/load preserves its original identity and near-deadline age without a forced-break flag");
            activeGate = (Portal1Entity) civic.gate();
            // Keep this separate age-pausing control outside the expiry scan;
            // the neighboring-gate regression supplies its own young controls.
            activeGate.setPos(Vec3.atBottomCenterOf(civic.fixtureOrigin.offset(0, 0, 23)));
            civic.near(hunter.player, gate);
            activeGate.getEntityData().set(Portal1Entity.DATA_usedbefore, true);
            activeGate.getPersistentData().putDouble("PortalLife", lifetime - 1);
            helper.assertTrue(!incidents().containsKey(id), "No native break exists before the saved deadline");
            tickStarted = overworld.getGameTime();
        }

        void addYoungGateNeighbors() {
            Mob entrance = SololevelingModEntities.PORTAL_1.get().create(overworld);
            Mob datapack = SololevelingModEntities.DATAPACK_GATE.get().create(overworld);
            helper.assertTrue(entrance != null && datapack != null, "Both native entrance factories exist");
            Mob[] entrances = {entrance, datapack};
            for (int i = 0; i < entrances.length; i++) {
                Mob neighbor = entrances[i];
                civic.gates.add(neighbor);
                neighbor.setPos(Vec3.atBottomCenterOf(civic.fixtureOrigin.offset(i == 0 ? 2 : -2, 0, 2)));
                neighbor.setNoGravity(true); neighbor.setNoAi(true);
                if (neighbor instanceof DatapackGateEntity nativeGate) {
                    DatapackDungeonGateHandler.initializeSpawn(nativeGate, MobSpawnType.COMMAND);
                    helper.assertTrue(DatapackDungeonGateHandler.bind(nativeGate, DUNGEON, ProceduralDungeonRank.D),
                            "The young native datapack control is bound to real shipped content before admission");
                }
                helper.assertTrue(overworld.addFreshEntity(neighbor), "The actual native entrance joins the server entity lookup");
                youngGateNeighbors.add(neighbor);
            }
            Entity exit = DungeonReturnPortalSpawner.spawnUnscoped(overworld, civic.fixtureOrigin.offset(0, 0, -4), "");
            helper.assertTrue(exit instanceof Portal12Entity, "The native return-portal owner creates its actual portal type");
            civic.gates.add(exit);
            ((Mob) exit).setNoAi(true);
            youngGateNeighbors.add((Mob) exit);
            helper.assertTrue(youngGateNeighbors.stream().allMatch(mob -> mob.tickCount == 0 && mob.isAlive()
                            && mob.getType().is(GuildGateHelper.PORTAL_TAG)
                            && new AABB(gate.blockPosition()).inflate(18).intersects(mob.getBoundingBox())
                            && overworld.getEntity(mob.getUUID()) == mob),
                    "All three real native portal controls satisfy the original young-Mob scan age and area");
            helper.assertTrue(!GuildGateHelper.isDeployableGate(exit),
                    "The native return portal is a portal-tagged Mob even though it is not a deployable entrance");
        }

        boolean tickDeadline() throws Exception {
            if (!gate.isRemoved()) {
                helper.assertTrue(gate.getPersistentData().getDouble("PortalLife") < lifetime
                                && !incidents().containsKey(gate.getUUID()),
                        "Native ticks keep the unexpired gate alive without an early incident");
                stage = 1;
                return false;
            }
            UUID id = gate.getUUID();
            var escaped = overworld.getEntitiesOfClass(Mob.class, new AABB(civic.fixtureOrigin).inflate(24),
                    mob -> mob.getPersistentData().hasUUID("hs_gate_break_id")
                            && id.equals(mob.getPersistentData().getUUID("hs_gate_break_id")));
            helper.assertTrue(stage == 1 && gate.getPersistentData().getDouble("PortalLife") == lifetime
                            && overworld.getGameTime() - tickStarted == 2 && escaped.size() == 8,
                    "Exactly two real entity ticks reach the saved native deadline and spawn all eight actual native escapees; elapsed="
                            + (overworld.getGameTime() - tickStarted) + ", mobs=" + escaped.size());
            helper.assertTrue(incidents().containsKey(id) && operationCount(id) == 1,
                    "The actual expiry-tail observer records one native incident and operation for those spawned bodies");
            Object original = incidents().get(id);
            GateBreakResponseManager.observeExpiredGate(overworld, gate, gate.blockPosition());
            helper.assertTrue(incidents().get(id) == original && operationCount(id) == 1,
                    "Reobserving the same expired native gate cannot duplicate its incident or operation");
            helper.assertTrue(!activeGate.isRemoved()
                            && activeGate.getPersistentData().getDouble("PortalLife") == lifetime - 1
                            && !activeGate.getPersistentData().hasUUID("hs_gate_break_id"),
                    "An already-started ordinary native gate pauses its deadline instead of producing a second break");
            if (!youngGateNeighbors.isEmpty()) verifyYoungGateNeighbors(escaped, id);
            com.mojang.logging.LogUtils.getLogger().info(
                    "HG_NATIVE_GATE_DEADLINE lifetime={} savedAge={} elapsedNativeTicks=2 escaped={} incidents=1 operations=1 activeGatePaused=true controlType={} controlDistance=23",
                    lifetime, lifetime - 2, escaped.size(), BuiltInRegistries.ENTITY_TYPE.getKey(activeGate.getType()));
            return true;
        }

        void verifyYoungGateNeighbors(List<Mob> escaped, UUID id) throws Exception {
            Set<UUID> escapedIds = new HashSet<>();
            for (Mob mob : escaped) {
                helper.assertTrue(mob.isAlive() && !mob.getType().is(GuildGateHelper.PORTAL_TAG)
                                && overworld.getEntity(mob.getUUID()) == mob,
                        "Every retained escapee is an actual living native monster body");
                escapedIds.add(mob.getUUID());
            }
            var saved = MonsterSocietyServer.existingData(server);
            helper.assertTrue(saved != null, "The real expiry observer maintains the isolated ecology checkpoint");
            var outbreak = saved.state().disasters().incident(id).orElseThrow();
            Set<UUID> recordedIds = new HashSet<>();
            for (var member : outbreak.members()) recordedIds.add(member.id());
            helper.assertTrue(escapedIds.size() == 8 && recordedIds.equals(escapedIds) && outbreak.tracked() == 8,
                    "The native producer's exact eight identities are retained once by the actual ecology observer");
            for (Mob neighbor : youngGateNeighbors) {
                helper.assertTrue(neighbor.isAlive() && !neighbor.isRemoved() && neighbor.tickCount > 0 && neighbor.tickCount <= 10
                                && overworld.getEntity(neighbor.getUUID()) == neighbor
                                && !neighbor.getPersistentData().hasUUID("hs_gate_break_id")
                                && !recordedIds.contains(neighbor.getUUID()),
                        "Each adjacent young native entrance/return portal stays live without an escape tag or ecology member: "
                                + BuiltInRegistries.ENTITY_TYPE.getKey(neighbor.getType()));
            }
            // Simulate a real portal carrying an old native provenance tag on
            // admission. The observer must leave that portal and its tag alone;
            // historical ecology members are not rewritten or declared dead.
            Portal12Entity restored = SololevelingModEntities.PORTAL_12.get().create(overworld);
            helper.assertTrue(restored != null, "The native saved return-portal type can be restored");
            civic.gates.add(restored);
            restored.setPos(Vec3.atBottomCenterOf(civic.fixtureOrigin.offset(-4, 0, -4)));
            restored.setNoAi(true);
            UUID oldIncident = UUID.randomUUID();
            fixtureIncidents.add(oldIncident);
            helper.assertTrue(!incidents().containsKey(oldIncident) && saved.state().disasters().incident(oldIncident).isEmpty(),
                    "The old portal provenance has no current native or ecology incident");
            restored.getPersistentData().putUUID("hs_gate_break_id", oldIncident);
            restored.getPersistentData().putInt("hs_gate_break_rank", 3);
            restored.getPersistentData().putInt("hs_gate_break_origin_x", civic.fixtureOrigin.getX());
            restored.getPersistentData().putInt("hs_gate_break_origin_y", civic.fixtureOrigin.getY());
            restored.getPersistentData().putInt("hs_gate_break_origin_z", civic.fixtureOrigin.getZ());
            CompoundTag portalData = restored.getPersistentData().copy();
            Vec3 portalPosition = restored.position();
            helper.assertTrue(overworld.addFreshEntity(restored), "A previously tagged portal is admitted by the actual native join event");
            NativeMonsterGateBridge.observed(restored, oldIncident, 3, "Saved native portal", gate.blockPosition());
            var escapedTagged = GateBreakResponseManager.class.getDeclaredMethod("isEscapedTagged", Mob.class);
            escapedTagged.setAccessible(true);
            var incidentThreat = GateBreakResponseManager.class.getDeclaredMethod("isIncidentThreat", Entity.class, UUID.class);
            incidentThreat.setAccessible(true);
            helper.assertTrue(Boolean.FALSE.equals(escapedTagged.invoke(null, restored))
                            && Boolean.FALSE.equals(incidentThreat.invoke(null, restored, oldIncident)),
                    "The actual native persisted-body and retained-combat-target predicates reject the old tagged portal");
            for (Mob mob : escaped) helper.assertTrue(Boolean.TRUE.equals(escapedTagged.invoke(null, mob))
                            && Boolean.TRUE.equals(incidentThreat.invoke(null, mob, id)),
                    "The native persisted-body and combat predicates still recognize every real escapee");
            Object originalIncident = incidents().get(id);
            var discover = GateBreakResponseManager.class.getDeclaredMethod("discoverPersistedBreaks",
                    MinecraftServer.class, ServerLevel.class, long.class);
            discover.setAccessible(true);
            discover.invoke(null, server, overworld, overworld.getGameTime());
            helper.assertTrue(!incidents().containsKey(oldIncident) && operationCount(oldIncident) == 0
                            && saved.state().disasters().incident(oldIncident).isEmpty()
                            && incidents().get(id) == originalIncident && operationCount(id) == 1,
                    "Actual native rediscovery ignores the saved portal without rebuilding an incident or changing the real outbreak");
            Set<UUID> afterJoin = new HashSet<>();
            for (var member : outbreak.members()) afterJoin.add(member.id());
            helper.assertTrue(restored.isAlive() && !restored.isRemoved()
                            && overworld.getEntity(restored.getUUID()) == restored
                            && restored.position().equals(portalPosition) && restored.getPersistentData().equals(portalData)
                            && !NativeMonsterGateBridge.rejectStaleJoin(restored) && afterJoin.equals(escapedIds),
                    "Native join and escape observation preserve a previously tagged portal without adopting, discarding or changing it");
            var method = GateBreakResponseManager.class.getDeclaredMethod("escapedMobsNear",
                    ServerLevel.class, BlockPos.class, double.class, UUID.class);
            method.setAccessible(true);
            @SuppressWarnings("unchecked") List<Mob> subsequent = (List<Mob>) method.invoke(null, overworld, gate.blockPosition(), 18.0, id);
            Set<UUID> subsequentIds = new HashSet<>();
            for (Mob mob : subsequent) subsequentIds.add(mob.getUUID());
            helper.assertTrue(subsequent.size() == 8 && subsequentIds.equals(escapedIds),
                    "The later native incident query preserves every real escapee and no portal");
            com.mojang.logging.LogUtils.getLogger().info(
                    "HG_NATIVE_GATE_NEIGHBORS escaped={} tracked={} youngPortals={} returnPortalDeployable=false nativeTicks={} escapeTags=false oldTaggedPortalPreserved=true nativeRediscoveryIgnoredPortal=true",
                    escapedIds.size(), outbreak.tracked(), youngGateNeighbors.stream()
                            .map(mob -> BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).toString()).toList(),
                    overworld.getGameTime() - tickStarted);
        }

        long operationCount(UUID id) {
            return civic.data.operationHistory().stream().filter(record -> id.equals(record.gateId) && "GATE_BREAK".equals(record.type)).count();
        }

        void startRed() throws Exception {
            player();
            hunter.state().golds = 1_000_000;
            dungeon = nativeDungeonLevel();
            for (var instance : DungeonInstanceSavedData.get(dungeon).listInstances()) previousInstances.add(instance.id());
            booleanRule(overworld, SololevelingModGameRules.SOLO_LEVELING_STORY_MODE, false);
            booleanRule(dungeon, SlrGameRules.DUNGEONS, true);
            booleanRule(dungeon, SlrGameRules.GOLDEN_GATES, false);
            booleanRule(dungeon, SlrGameRules.SURPRISE_RED_GATES, true);
            int percent = dungeon.getGameRules().getInt(SlrGameRules.SURPRISE_RED_GATE_PERCENT);
            dungeon.getGameRules().getRule(SlrGameRules.SURPRISE_RED_GATE_PERCENT).set(100, server);
            cleanup.add(() -> dungeon.getGameRules().getRule(SlrGameRules.SURPRISE_RED_GATE_PERCENT).set(percent, server));
            DatapackGateEntity nativeGate = SololevelingModEntities.DATAPACK_GATE.get().create(overworld);
            helper.assertTrue(nativeGate != null, "The actual native datapack gate factory exists");
            gate = nativeGate; civic.gates.add(gate);
            gate.setPos(Vec3.atBottomCenterOf(civic.fixtureOrigin.offset(1, 0, 0)));
            gate.setNoGravity(true); nativeGate.setNoAi(true);
            DatapackDungeonGateHandler.initializeSpawn(nativeGate, MobSpawnType.COMMAND);
            helper.assertTrue(DatapackDungeonGateHandler.bind(nativeGate, DUNGEON, ProceduralDungeonRank.D),
                    "The native owner validates and binds the shipped ordinary D-rank dungeon");
            // Only choose a disposable fixture site; native entry owns planning,
            // structures, instance IDs, participants, encounters and the exit.
            gate.getPersistentData().putDouble("tpx", 24_000);
            gate.getPersistentData().putDouble("tpy", 80);
            gate.getPersistentData().putDouble("tpz", 24_000);
            helper.assertTrue(overworld.addFreshEntity(gate), "The native gate joins the actual capital entity lookup");
            civic.near(hunter.player, gate);
            nativeGate.mobInteract(hunter.player, InteractionHand.MAIN_HAND);
            CompoundTag snapshot = GateEntryManager.buildSnapshot(hunter.player, gate, "");
            String action = snapshot.getBoolean("soloAllowed") ? "solo" : "solo_permit";
            GateEntryManager.handleAction(hunter.player, gate.getStringUUID(), action);
            helper.assertTrue(hunter.player.getPersistentData().hasUUID("hs_active_gate")
                            && gate.getUUID().equals(hunter.player.getPersistentData().getUUID("hs_active_gate")),
                    "The real native entry action authorizes this registered survival Hunter: " + action + ", snapshot=" + snapshot);
            tickStarted = overworld.getGameTime();
        }

        boolean tickRed() throws Exception {
            if (stage == 0) {
                if (hunter.player.serverLevel() != dungeon) return false;
                String id = hunter.player.getPersistentData().getString("slr_dungeon_instance");
                if (id.isBlank()) return false;
                instanceId = UUID.fromString(id);
                var instance = DungeonInstanceSavedData.get(dungeon).getInstance(instanceId).orElseThrow();
                observedInstance = instance;
                helper.assertTrue(hunter.state().dungeoning && instance.participants().contains(hunter.player.getUUID())
                                && id.equals(gate.getPersistentData().getString("slr_datapack_gate_instance"))
                                && instance.dungeonId().equals(DUNGEON) && !instance.completed(),
                        "Actual gate entry teleports the Hunter into one native generated instance with matching ownership and participants");
                helper.assertTrue(DungeonInstanceSavedData.get(dungeon).listInstances().stream()
                                .filter(value -> !previousInstances.contains(value.id())).map(DungeonInstanceSavedData.Instance::id)
                                .toList().equals(List.of(instanceId)),
                        "The real gate entry creates exactly one native instance");
                helper.assertTrue(com.huntersandgates.immersion.NativeDungeonMaterialWork.guildForInstance(dungeon,instanceId)==null,
                        "A real player-participating native dungeon cannot grant autonomous guild material collection");
                for (var encounter : instance.encounters()) {
                    for (var marker : encounter.markers()) force(marker.position());
                    encounter.triggerBounds().ifPresent(bounds -> force(center(bounds)));
                }
                instance.exit().ifPresent(this::force); instance.playerStart().ifPresent(this::force);
                helper.assertTrue(dungeonTickets.size() <= 64, "The native dungeon fixture has a finite, bounded chunk footprint");
                stage = 1;
            }
            var instance = observedInstance;
            if (stage < 3) helper.assertTrue(DungeonInstanceSavedData.get(dungeon).getInstance(instanceId).orElse(null) == instance,
                    "The native entry retains the same authoritative instance until its return");
            if (dungeonTickets.keySet().stream().anyMatch(key -> !dungeon.areEntitiesLoaded(key)
                    || !dungeon.isPositionEntityTicking(new ChunkPos(key).getMiddleBlockPosition(80)))) return false;
            if (stage == 1) {
                if (!SurpriseRedGates.holds(hunter.player)) {
                    enterNextEncounter(instance);
                    return false;
                }
                decisionBefore = decision(instanceId);
                helper.assertTrue(decisionBefore.getBoolean("surprise") && !decisionBefore.getBoolean("released")
                                && ContentIndex.dungeon(decisionBefore.getString("dungeon")).orElseThrow().id().equals(DUNGEON.getPath())
                                && exits().isEmpty(),
                        "The real arrival/spawn events choose and persist a red instance before any return portal exists; decision="
                                + decisionBefore + ", exits=" + exits().size());
                SavedData answers = answers();
                var load = answers.getClass().getDeclaredMethod("load", CompoundTag.class, HolderLookup.Provider.class);
                load.setAccessible(true);
                SavedData restored = (SavedData) load.invoke(null, answers.save(new CompoundTag(), dungeon.registryAccess()), dungeon.registryAccess());
                helper.assertTrue(restored.save(new CompoundTag(), dungeon.registryAccess()).equals(answers.save(new CompoundTag(), dungeon.registryAccess())),
                        "The native red-gate Answers save/load round trip preserves its decision and lockout");
                dungeon.getGameRules().getRule(SlrGameRules.SURPRISE_RED_GATE_PERCENT).set(0, server);
                server.getCommands().performPrefixedCommand(hunter.player.createCommandSourceStack(), "slr escape");
                helper.assertTrue(hunter.player.serverLevel() == dungeon && SurpriseRedGates.holds(hunter.player)
                                && decisionBefore.equals(decision(instanceId)),
                        "The native red-gate command hook blocks early escape and does not reroll an existing instance when the chance changes");
                stage = 2;
            }
            if (stage == 2) {
                if (!instance.completed()) {
                    enterNextEncounter(instance);
                    for (var encounter : instance.encounters()) for (UUID mob : List.copyOf(encounter.trackedMobs())) {
                        Entity entity = dungeon.getEntity(mob);
                        if (!(entity instanceof LivingEntity body) || !body.isAlive()) continue;
                        if (body instanceof Mob nativeMob) nativeMob.setNoAi(true);
                        body.invulnerableTime = 0; body.setHealth(1);
                        helper.assertTrue(body.hurt(dungeon.damageSources().genericKill(), Float.MAX_VALUE),
                                "Actual native encounter bodies accept a real lethal damage event");
                        killed.add(mob);
                    }
                    return false;
                }
                helper.assertTrue(!killed.isEmpty() && decision(instanceId).getBoolean("released")
                                && !SurpriseRedGates.holds(hunter.player) && hunter.state().BossKilled,
                        "Actual native boss deaths complete the one instance and release its persisted red lockout");
                List<Portal12Entity> portals = exits();
                if (portals.isEmpty()) return false;
                helper.assertTrue(portals.size() == 1, "Native completion creates exactly one scoped actual return portal");
                hunter.player.setPos(portals.getFirst().position());
                portals.getFirst().mobInteract(hunter.player, InteractionHand.MAIN_HAND);
                // Pinned SLR 1.3.3 writes this receipt synchronously in
                // DungeonDimensionPlayerLeavesDimensionProcedure.execute.
                // IsGateClearedProcedure.onEntityTick then discards the source
                // gate and consumes its token with GateCompletionTokens.remove
                // every 20 entity ticks. Observe the authentic receipt before
                // waiting for Hunter Society's later session cleanup.
                String receipt = SololevelingModVariables.MapVariables.get(overworld).GatesCleared;
                nativeClearReceiptObserved = GateCompletionTokens.contains(receipt, gate.getStringUUID())
                        && receipt.indexOf(gate.getStringUUID()) == receipt.lastIndexOf(gate.getStringUUID());
                helper.assertTrue(nativeClearReceiptObserved,
                        "The actual scoped return emits exactly one native clear receipt for the original Gate UUID");
                stage = 3;
            }
            if (stage == 3) {
                if (hunter.player.serverLevel() != overworld || hunter.player.getPersistentData().hasUUID("hs_active_gate")) return false;
                String cleared = SololevelingModVariables.MapVariables.get(overworld).GatesCleared;
                boolean receiptPending = GateCompletionTokens.contains(cleared, gate.getStringUUID());
                boolean receiptConsumed = gate.isRemoved() && !cleared.contains(gate.getStringUUID());
                helper.assertTrue(!hunter.state().dungeoning
                                && hunter.player.getPersistentData().getString("slr_dungeon_instance").isEmpty()
                                && !instance.participants().contains(hunter.player.getUUID())
                                && hunter.player.distanceToSqr(Vec3.atCenterOf(civic.fixtureOrigin)) < 100
                                && nativeClearReceiptObserved && (receiptPending || receiptConsumed)
                                && cleared.indexOf(gate.getStringUUID()) == cleared.lastIndexOf(gate.getStringUUID())
                                && DungeonInstanceSavedData.get(dungeon).getInstance(instanceId).isEmpty()
                                && !GateEntryManager.isOccupied(gate),
                        "The actual scoped native return restores the original world and clears the same native session once"
                                +"; dungeoning="+hunter.state().dungeoning
                                +" nativeInstanceTag="+hunter.player.getPersistentData().getString("slr_dungeon_instance")
                                +" participant="+instance.participants().contains(hunter.player.getUUID())
                                +" distanceSquared="+hunter.player.distanceToSqr(Vec3.atCenterOf(civic.fixtureOrigin))
                                +" receiptObserved="+nativeClearReceiptObserved
                                +" receiptPending="+receiptPending
                                +" receiptConsumed="+receiptConsumed
                                +" sourceGateRemoved="+gate.isRemoved()
                                +" uniqueClear="+(cleared.indexOf(gate.getStringUUID())==cleared.lastIndexOf(gate.getStringUUID()))
                                +" instanceRetired="+DungeonInstanceSavedData.get(dungeon).getInstance(instanceId).isEmpty()
                                +" occupied="+GateEntryManager.isOccupied(gate));
                com.mojang.logging.LogUtils.getLogger().info(
                        "HG_NATIVE_RED_GATE_JOURNEY dungeon={} instance={} chunks={} killedNativeBodies={} entry=true persistedDecision=true earlyEscapeBlocked=true nativeBossRelease=true nativeReturn=true nativeClearReceiptObserved={} nativeClearReceiptConsumed={} sourceGateRemoved={} elapsedNativeTicks={}",
                        DUNGEON, instanceId, dungeonTickets.size(), killed.size(), nativeClearReceiptObserved,
                        receiptConsumed, gate.isRemoved(), overworld.getGameTime() - tickStarted);
                return true;
            }
            return false;
        }

        void enterNextEncounter(DungeonInstanceSavedData.Instance instance) {
            instance.encounters().stream().filter(encounter -> !encounter.completed())
                    .sorted(Comparator.comparing(DungeonInstanceSavedData.EncounterState::boss)
                            .thenComparingInt(DungeonInstanceSavedData.EncounterState::sequenceOrder))
                    .findFirst().ifPresent(encounter -> {
                        BlockPos target = encounter.triggerBounds().map(NativeSocietyGateLifecycleGameTests::center)
                                .orElseGet(() -> encounter.markers().getFirst().position());
                        hunter.player.setPos(Vec3.atBottomCenterOf(target));
                    });
        }

        List<Portal12Entity> exits() {
            return dungeon.getEntitiesOfClass(Portal12Entity.class, new AABB(23_000, -64, 23_000, 25_000, 400, 25_000),
                    portal -> instanceId.toString().equals(portal.getPersistentData().getString("slr_dungeon_instance")));
        }

        void force(BlockPos position) {
            ChunkPos chunk = new ChunkPos(position);
            if (!dungeonTickets.containsKey(chunk.toLong())) {
                helper.assertTrue(dungeonTickets.size() < 64, "The fixture refuses to load beyond its 64-chunk bound");
                dungeonTickets.put(chunk.toLong(), dungeon.getForcedChunks().contains(chunk.toLong()));
                dungeon.setChunkForced(chunk.x, chunk.z, true); dungeon.getChunk(chunk.x, chunk.z);
            }
        }

        void booleanRule(ServerLevel level, GameRules.Key<GameRules.BooleanValue> key, boolean value) {
            boolean previous = level.getGameRules().getBoolean(key);
            level.getGameRules().getRule(key).set(value, server);
            cleanup.add(() -> level.getGameRules().getRule(key).set(previous, server));
        }

        ServerLevel nativeDungeonLevel() throws Exception {
            ServerLevel existing = server.getLevel(DESTINATION);
            if (existing != null) return existing;
            // GameTestServer deliberately bakes FLAT against an empty LevelStem
            // registry. Decode the shipped native dimension, then use Minecraft's
            // ordinary secondary-level constructor; no substitute dungeon world.
            LevelStem stem;
            try (var reader = server.getResourceManager().getResource(ResourceLocation.parse(
                    "sololeveling:dimension/dungeon_dimension_d.json")).orElseThrow().openAsReader()) {
                stem = LevelStem.CODEC.parse(RegistryOps.create(JsonOps.INSTANCE, server.registryAccess()),
                        JsonParser.parseReader(reader)).getOrThrow();
            }
            var world = server.getWorldData();
            ServerLevel nativeLevel = new ServerLevel(server, (Executor) field(server, MinecraftServer.class, "executor"),
                    (LevelStorageSource.LevelStorageAccess) field(server, MinecraftServer.class, "storageSource"),
                    new DerivedLevelData(world, world.overworldData()), DESTINATION, stem,
                    LoggerChunkProgressListener.createCompleted(), world.isDebugWorld(), BiomeManager.obfuscateSeed(world.worldGenOptions().seed()),
                    List.of(), false, overworld.getRandomSequences());
            @SuppressWarnings("unchecked") var levels = (Map<ResourceKey<Level>, ServerLevel>) field(server, MinecraftServer.class, "levels");
            cleanup.add(() -> {
                levels.remove(DESTINATION, nativeLevel); server.markWorldsDirty();
                try { NeoForge.EVENT_BUS.post(new LevelEvent.Unload(nativeLevel)); }
                finally {
                    try { nativeLevel.close(); } catch (java.io.IOException failure) { throw new IllegalStateException(failure); }
                }
            });
            levels.put(DESTINATION, nativeLevel); server.markWorldsDirty();
            NeoForge.EVENT_BUS.post(new LevelEvent.Load(nativeLevel));
            return nativeLevel;
        }

        @SuppressWarnings("unchecked")
        void isolateServerMap(Class<?> type, String name, Object replacement) throws Exception {
            var values = (Map<MinecraftServer, Object>) field(null, type, name);
            boolean had = values.containsKey(server);
            Object previous = values.get(server);
            if (replacement == null) values.remove(server); else values.put(server, replacement);
            cleanup.add(() -> { if (had) values.put(server, previous); else values.remove(server); });
        }

        SavedData answers() throws Exception {
            Class<?> type = Class.forName("fr.saruki.slrdungeons.world.event.SurpriseRedGates$Answers");
            var get = type.getDeclaredMethod("get", ServerLevel.class); get.setAccessible(true);
            return (SavedData) get.invoke(null, dungeon);
        }

        CompoundTag decision(UUID id) throws Exception {
            var entries = answers().save(new CompoundTag(), dungeon.registryAccess()).getList("instances", Tag.TAG_COMPOUND);
            for (int i = 0; i < entries.size(); i++) if (id.toString().equals(entries.getCompound(i).getString("instance"))) return entries.getCompound(i).copy();
            throw new AssertionError("The native red-gate decision is missing: " + id);
        }

        @Override public void close() {
            if (closed) return;
            closed = true;
            List<Throwable> failures = new ArrayList<>();
            // Native session cleanup still has its real instance available, even
            // after an assertion/timeout. Every independent restoration runs.
            clean(failures, civic::close);
            clean(failures, () -> {
                if (gate != null) fixtureIncidents.add(gate.getUUID());
                for (UUID id : fixtureIncidents) {
                    for (Mob mob : overworld.getEntitiesOfClass(Mob.class, new AABB(civic.fixtureOrigin).inflate(256),
                            mob -> mob.getPersistentData().hasUUID("hs_gate_break_id")
                                    && id.equals(mob.getPersistentData().getUUID("hs_gate_break_id")))) mob.discard();
                    incidents().remove(id);
                    @SuppressWarnings("unchecked") var history = (Collection<GuildOperationRecord>) field(
                            civic.data, HunterSocietySavedData.class, "operationHistory");
                    history.removeIf(record -> id.equals(record.gateId) && "GATE_BREAK".equals(record.type));
                }
            });
            clean(failures, () -> {
                if (instanceId != null) {
                    var registry = DungeonInstanceSavedData.get(dungeon);
                    registry.getInstance(instanceId).ifPresent(instance -> {
                        for (var encounter : instance.encounters()) for (UUID mob : List.copyOf(encounter.trackedMobs())) {
                            Entity body = dungeon.getEntity(mob); if (body != null) body.discard();
                        }
                    });
                    for (var portal : exits()) portal.discard();
                    registry.remove(instanceId);
                    @SuppressWarnings("unchecked") var decisions = (Map<String, ?>) field(answers(), answers().getClass(), "decisions");
                    decisions.remove(instanceId.toString()); answers().setDirty();
                }
            });
            clean(failures, () -> {
                if (hunter != null) {
                    for (String name : List.of("TOLD", "ALLOW"))
                        ((Map<?, ?>) field(null, SurpriseRedGates.class, name)).remove(hunter.player.getUUID());
                    ((Set<?>) field(null, SurpriseRedGates.class, "ARMED")).remove(hunter.player.getUUID());
                }
            });
            clean(failures, () -> {
                for (var entry : dungeonTickets.entrySet()) if (!entry.getValue()) dungeon.setChunkForced(
                        ChunkPos.getX(entry.getKey()), ChunkPos.getZ(entry.getKey()), false);
            });
            clean(failures, () -> floor.forEach((position, state) -> overworld.setBlock(position, state, 3)));
            for (int i = cleanup.size() - 1; i >= 0; i--) clean(failures, cleanup.get(i)::run);
            if (!failures.isEmpty()) {
                var failure = new IllegalStateException("Native lifecycle cleanup failed", failures.getFirst());
                failures.stream().skip(1).forEach(failure::addSuppressed);
                throw failure;
            }
        }
    }

    @FunctionalInterface private interface Cleanup { void run() throws Exception; }
    private static void clean(List<Throwable> failures, Cleanup action) {
        try { action.run(); } catch (Throwable failure) { failures.add(failure); }
    }

    private static BlockPos center(DungeonInstanceSavedData.Bounds bounds) {
        return new BlockPos((bounds.min().getX() + bounds.max().getX()) / 2, bounds.min().getY() + 1,
                (bounds.min().getZ() + bounds.max().getZ()) / 2);
    }

    private static Object field(Object owner, Class<?> type, String name) throws ReflectiveOperationException {
        Field field = type.getDeclaredField(name); field.setAccessible(true); return field.get(owner);
    }

    @SuppressWarnings("unchecked")
    private static Map<UUID, Object> incidents() throws ReflectiveOperationException {
        return (Map<UUID, Object>) field(null, GateBreakResponseManager.class, "INCIDENTS");
    }
}
