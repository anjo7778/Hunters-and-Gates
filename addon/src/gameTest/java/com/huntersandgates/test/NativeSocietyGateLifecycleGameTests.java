package com.huntersandgates.test;
import com.huntersandgates.citylife.ArchipelagoRecovery.Kind;
import com.huntersandgates.citylife.ArchipelagoRecovery.Site;
import com.huntersandgates.society.gate.NativeGateNavigation;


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
import net.minecraft.world.level.ForcedChunksSavedData;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DerivedLevelData;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.world.chunk.ForcedChunkManager;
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
    private static final String HANDOFF = "huntersgates_native_gate_clear_handoff";
    private static final String HIDDEN = "huntersgates_native_hidden_annex_journey";
    private static final ResourceLocation DUNGEON = ResourceLocation.parse("slrdungeons:blood_catacombs");
    private static final ResourceLocation ANNEX = com.huntersandgates.society.gate.HiddenDungeonService.DUNGEON;
    private static final ResourceKey<Level> DESTINATION = ResourceKey.create(Registries.DIMENSION,
            ResourceLocation.parse("sololeveling:dungeon_dimension_d"));
    // Disposable fresh-test-server scope only: a new server/JVM starts a new allocation sequence.
    // This is not persistent ownership of a reopened world. Never release a slot while native terrain remains.
    private static final Map<MinecraftServer, Integer> NEXT_DUNGEON_SITE = new WeakHashMap<>();
    private static final List<Integer> DUNGEON_SITE_AXIS = List.of(24_000, 23_488, 24_512);
    private static final int DUNGEON_SITE_LIMIT = 9, DUNGEON_SITE_HALF_SPAN = 160;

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
    @BeforeBatch(batch = HIDDEN)
    public static void prepareHiddenRegion(ServerLevel level) { NativeSocietyGateRightsGameTests.loadTheActualCivicFixtureRegion(level); }
    @AfterBatch(batch = HIDDEN)
    public static void restoreHiddenRegion(ServerLevel level) { NativeSocietyGateRightsGameTests.restoreTheFixtureRegionTickets(level); }

    @BeforeBatch(batch = HANDOFF)
    public static void prepareHandoffRegion(ServerLevel level) { NativeSocietyGateRightsGameTests.loadTheActualCivicFixtureRegion(level); }
    @AfterBatch(batch = HANDOFF)
    public static void restoreHandoffRegion(ServerLevel level) { NativeSocietyGateRightsGameTests.restoreTheFixtureRegionTickets(level); }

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

    @GameTest(template = "empty", batch = HANDOFF, timeoutTicks = 30_000)
    public static void nativeCompletionSignalSurvivesCleanupUntilTheReturningRaidSettles(GameTestHelper helper) {
        run(helper, true, false, true, false);
    }

    @GameTest(template = "empty", batch = HIDDEN, timeoutTicks = 30_000)
    public static void nativeBuriedAnnexRevealsAndCompletesPrivateObjectiveThroughRealBossDeaths(GameTestHelper helper) {
        run(helper, false, false, false, true);
    }

    private static final String CREDIT = "huntersgates_alpha21_independent_return";
    private static final String BELOW = "huntersgates_alpha21_independent_ordinary";
    @BeforeBatch(batch = CREDIT)
    public static void creditStart(ServerLevel level) { prepareRedRegion(level); }
    @AfterBatch(batch = CREDIT)
    public static void creditStop(ServerLevel level) { restoreRedRegion(level); }
    @BeforeBatch(batch = BELOW)
    public static void ordinaryStart(ServerLevel level) { prepareHiddenRegion(level); }
    @AfterBatch(batch = BELOW)
    public static void ordinaryStop(ServerLevel level) { restoreHiddenRegion(level); }

    // Separate controlled acquisition cases. Reuse the actual raid machine
    // including its original boss fixture and preserve all three earlier cases.
    @net.minecraft.gametest.framework.GameTestGenerator
    public static java.util.Collection<net.minecraft.gametest.framework.TestFunction> independentReturns() {
        if (!Boolean.getBoolean("huntersgates.alpha2MonarchAdmissionTests")) return List.of();
        return List.of(
                new net.minecraft.gametest.framework.TestFunction(CREDIT, "huntersgates:alpha21_red_career",
                        "huntersgates:empty", 30_000, 0, true, h -> run(h, true, false, false, false, true)),
                new net.minecraft.gametest.framework.TestFunction(BELOW, "huntersgates:alpha21_ordinary_career",
                        "huntersgates:empty", 30_000, 0, true, h -> run(h, false, false, false, true, true)));
    }

    private static void run(GameTestHelper helper, boolean red, boolean neighbors) {
        run(helper, red, neighbors, false, false);
    }
    private static void run(GameTestHelper helper, boolean red, boolean neighbors, boolean forceNativeConsumption, boolean hidden) {
        run(helper, red, neighbors, forceNativeConsumption, hidden, false);
    }
    private static void run(GameTestHelper helper, boolean red, boolean neighbors, boolean forceNativeConsumption,
                            boolean hidden, boolean independent) {
        run(helper, red, neighbors, forceNativeConsumption, hidden, independent, false);
    }

    @GameTest(template = "empty", batch = RED, timeoutTicks = 30_000)
    public static void archipelagoEnteredDungeonDeathUsesEntranceAndAwardsNoClear(GameTestHelper helper) {
        run(helper,true,false,false,false,false,true);
    }

    private static void run(GameTestHelper helper, boolean red, boolean neighbors, boolean forceNativeConsumption,
                            boolean hidden, boolean independent, boolean recoveryTrial) {
        Fixture[] current = {null};
        boolean[] closed = {false};
        long started = System.nanoTime();
        var beforeDeadline = new java.util.concurrent.atomic.AtomicReference<Map<String, ?>>();
        var failureTrace = new NativeFailureObservation(helper.testInfo.getTestName(), line ->
                org.slf4j.LoggerFactory.getLogger(NativeFailureObservation.class).info(line));
        java.util.function.Consumer<Throwable> observeFailure = failure -> failureTrace.capture(() -> {
            var facts = new LinkedHashMap<String, Object>(beforeDeadline.get() == null
                    ? failureFacts(helper, current[0], started) : beforeDeadline.get());
            facts.put("failure_type", failure == null ? "unknown" : failure.getClass().getName());
            facts.put("failure_message", failure == null ? "" : String.valueOf(failure.getMessage()));
            return facts;
        });
        Runnable close = () -> {
            if (closed[0]) return;
            closed[0] = true;
            if (current[0] != null) current[0].close();
        };
        helper.testInfo.addListener(new GameTestListener() {
            public void testStructureLoaded(GameTestInfo info) {}
            public void testPassed(GameTestInfo info, GameTestRunner runner) { close.run(); }
            public void testFailed(GameTestInfo info, GameTestRunner runner) {
                if (hidden && current[0] != null && !closed[0]) current[0].observeHiddenStall("failure");
                observeFailure.accept(info.getError()); close.run();
            }
            public void testAddedForRerun(GameTestInfo old, GameTestInfo next, GameTestRunner runner) { close.run(); }
        });
        // Register once: adding callbacks while GameTest iterates them is unsafe.
        helper.onEachTick(() -> {
            if (closed[0]) return;
            try {
                helper.assertTrue(System.nanoTime() - started < TimeUnit.SECONDS.toNanos(red || hidden ? 120 : 45),
                        "The real native lifecycle finishes within its wall-clock bound; stage="
                                + (current[0] == null ? "preparation" : current[0].stage));
                if (current[0] == null) {
                    if (!capitalReady(helper.getLevel())) return;
                    current[0] = new Fixture(helper);
                    current[0].independent = independent;
                    current[0].recoveryTrial = recoveryTrial;
                    current[0].forceNativeConsumption = forceNativeConsumption;
                    if (red || hidden) current[0].startDungeon(hidden); else current[0].startDeadline();
                    if (neighbors) current[0].addYoungGateNeighbors();
                    return;
                }
                if (hidden) current[0].observeHiddenProgress();
                if (recoveryTrial ? current[0].testDeathReturn() : (red || hidden) ? current[0].tickDungeon() : current[0].tickDeadline()) {
                    if (independent) current[0].confirmCredit();
                    close.run();
                    helper.succeed();
                }
            } catch (Throwable failure) {
                observeFailure.accept(failure);
                if (hidden && current[0] != null && !closed[0]) current[0].observeHiddenStall("exception");
                try { close.run(); } catch (Throwable cleanupFailure) { failure.addSuppressed(cleanupFailure); }
                if (failure instanceof RuntimeException runtime) throw runtime;
                throw new IllegalStateException("Native gate lifecycle fixture failed", failure);
            } finally {
                // The runner clears forced chunks before later failure listeners.
                // Retain the final permitted callback's loaded-only facts, and
                // emit them only if the original native test actually fails.
                if (!closed[0] && !helper.testInfo.isDone() && beforeDeadline.get() == null
                        && helper.getTick() >= helper.testInfo.getTimeoutTicks() - 1L) {
                    try { beforeDeadline.set(failureFacts(helper, current[0], started)); }
                    catch (RuntimeException unavailable) {
                        beforeDeadline.set(Map.of("observation_read_failure", unavailable.getClass().getName()));
                    }
                }
            }
        });
    }

    private static Map<String, ?> failureFacts(GameTestHelper helper, Fixture fixture, long started) {
        var facts = new LinkedHashMap<String, Object>();
        facts.put("captured_test_tick", helper.getTick());
        facts.put("original_timeout_ticks", helper.testInfo.getTimeoutTicks());
        facts.put("elapsed_wall_ms", (System.nanoTime() - started) / 1_000_000);
        facts.put("server_tick", helper.getLevel().getServer().getTickCount());
        facts.put("overworld_clocks", clocks(helper.getLevel()));
        facts.put("capital_entity_chunks_ready", capitalReady(helper.getLevel()));
        facts.put("stage", fixture == null ? "preparation" : fixture.stage);
        if (fixture != null) fixture.failureFacts(facts);
        return facts;
    }

    private static Map<String, ?> clocks(ServerLevel level) {
        return Map.of("game_time", level.getGameTime(), "day_time", level.getDayTime(),
                "rate_bits", Float.floatToRawIntBits(level.getDayTimePerTick()),
                "fraction_bits", Float.floatToRawIntBits(level.getDayTimeFraction()),
                "daylight_cycle", level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT));
    }

    static boolean capitalReady(ServerLevel level) {
        var city = new CountryState(56, new CountryConfig(1, 65_536, 0)).country(0).cities().getFirst();
        ChunkPos center = new ChunkPos(new BlockPos(city.x(), 80, city.z()));
        for (int x = center.x - 1; x <= center.x + 1; x++) for (int z = center.z - 1; z <= center.z + 1; z++) {
            if (!level.areEntitiesLoaded(ChunkPos.asLong(x, z))
                    || !level.isPositionEntityTicking(new ChunkPos(x, z).getMiddleBlockPosition(80))) return false;
        }
        return true;
    }

    static final class Fixture implements AutoCloseable, NativeGateClearObservation.Listener {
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
        String actorTagBeforeReturn, portalTagBeforeReturn, clearsBeforeReturn;
        int nativeMarkCalls, nativePublications, nativeConsumptions;
        long nativeProfileClearsBefore;
        int careerCallbacks;
        boolean independent;
        com.huntersandgates.monarch.MonarchEncounters originalPath;
        boolean exactCareer;
        boolean forceNativeConsumption, attemptedEarlyNativeCleanup;
        long stableReturnAfter = -1;
        Portal1Entity activeGate;
        ServerLevel dungeon;
        UUID instanceId;
        DungeonInstanceSavedData.Instance observedInstance;
        CompoundTag decisionBefore;
        boolean hidden, objectiveAccepted, nativeReturnClearObserved;
        ResourceLocation selectedDungeon=DUNGEON;
        double lifetime;
        long tickStarted;
        BlockPos dungeonSite;
        int dungeonSiteOrdinal;
        int stage;
        int hiddenFullDependencies;
        boolean closed;

        Fixture(GameTestHelper helper) throws Exception {
            this.helper = helper;
            NativeSocietyEncounterGameTests.prepareNativeBridge(helper);
            civic = new NativeSocietyGateRightsGameTests.Fixture(helper);
            overworld = helper.getLevel(); server = overworld.getServer();
        }

        /** Inspect retained native objects and loaded entity/chunk lookups only.
         * No SavedData getter, native transition, force ticket or chunk load. */
        void failureFacts(Map<String, Object> facts) {
            facts.put("selected_dungeon", selectedDungeon.toString());
            facts.put("hidden", hidden); facts.put("forced_consumption_fixture", forceNativeConsumption);
            facts.put("journey_start_game_tick", tickStarted); facts.put("stable_return_after", stableReturnAfter);
            facts.put("native_clear_counts", List.of(nativeMarkCalls, nativePublications, nativeConsumptions));
            facts.put("native_bodies_killed", killed.size()); facts.put("cleanup_started", closed);
            if (gate != null) {
                facts.put("gate", Map.of("id", gate.getStringUUID(), "removed", gate.isRemoved(),
                        "loaded_original", overworld.getEntity(gate.getUUID()) == gate, "ticks", gate.tickCount));
                facts.put("gate_native_instance", gate.getPersistentData().getString("slr_datapack_gate_instance"));
            }
            if (hunter != null) {
                var actor = hunter.player; var tags = actor.getPersistentData();
                facts.put("actor", Map.of("id", actor.getStringUUID(), "dimension", actor.serverLevel().dimension().location().toString(),
                        "alive", actor.isAlive(), "removed", actor.isRemoved()));
                facts.put("actor_position", List.of(actor.getX(), actor.getY(), actor.getZ()));
                facts.put("actor_native_instance", tags.getString("slr_dungeon_instance"));
                facts.put("actor_native_gate", tags.getString("dungeon_tag"));
                facts.put("actor_active_gate", tags.hasUUID("hs_active_gate") ? tags.getUUID("hs_active_gate").toString() : "none");
                var nativeState = actor.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY, null).orElse(null);
                facts.put("actor_native_state", nativeState == null ? "unavailable"
                        : Map.of("dungeoning", nativeState.dungeoning, "boss_killed", nativeState.BossKilled));
            }
            if (dungeon != null) {
                facts.put("dungeon_dimension", dungeon.dimension().location().toString());
                facts.put("dungeon_clocks", clocks(dungeon));
                int loaded = 0, ticking = 0; var unavailable = new ArrayList<List<Integer>>();
                int inspected = 0;
                for (long key : dungeonTickets.keySet()) {
                    if (inspected++ >= 64) break;
                    var chunk = new ChunkPos(key);
                    boolean io = dungeon.areEntitiesLoaded(key);
                    boolean active = dungeon.isPositionEntityTicking(chunk.getMiddleBlockPosition(80));
                    if (io) loaded++; if (active) ticking++;
                    if ((!io || !active) && unavailable.size() < 8) unavailable.add(List.of(chunk.x, chunk.z));
                }
                facts.put("dungeon_ticket_readiness", Map.of("total", dungeonTickets.size(), "inspected", Math.min(inspected, 64),
                        "entity_loaded", loaded, "entity_ticking", ticking, "first_unavailable", unavailable));
                if (instanceId != null) {
                    var portals = new ArrayList<Portal12Entity>();
                    dungeon.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(Portal12Entity.class),
                            new AABB(23_000, -64, 23_000, 25_000, 400, 25_000),
                            portal -> instanceId.toString().equals(portal.getPersistentData().getString("slr_dungeon_instance")), portals, 16);
                    facts.put("loaded_scoped_exits", Map.of("count_capped_16", portals.size(),
                            "first_ids", portals.stream().limit(4).map(Entity::getStringUUID).toList()));
                }
            }
            facts.put("observed_instance", instanceId == null ? "none" : instanceId.toString());
            if (observedInstance != null) {
                facts.put("retained_instance_completed", observedInstance.completed());
                facts.put("retained_participant", hunter != null && observedInstance.participants().contains(hunter.player.getUUID()));
                facts.put("encounter_count", observedInstance.encounters().size());
                int index = 0, bodiesInspected = 0;
                for (var encounter : observedInstance.encounters()) {
                    if (index >= 8) break;
                    int bodyCount = 0, loadedAlive = 0;
                    for (UUID id : encounter.trackedMobs()) {
                        if (bodiesInspected >= 16 || dungeon == null) break;
                        bodiesInspected++; bodyCount++;
                        var body = dungeon.getEntity(id);
                        if (body != null && body.isAlive()) loadedAlive++;
                    }
                    facts.put("encounter_" + index++, Map.of("key", encounter.key(), "activated", encounter.activated(),
                            "completed", encounter.completed(), "tracked", encounter.trackedMobs().size(),
                            "bodies_inspected", bodyCount, "loaded_alive", loadedAlive));
                }
            }
        }

        boolean recoveryTrial;
        java.util.Optional<BlockPos> observedEntrance = java.util.Optional.empty();
        com.huntersandgates.citylife.RecoveryHold held;
        java.util.Optional<com.huntersandgates.citylife.ArchipelagoRecovery.Site> accepted = java.util.Optional.empty();
        int deathCount, returnCount;
        long diedTick = -1;
        net.minecraft.server.level.ServerPlayer recovered;
        int returnedAt;
        java.util.List<com.huntersandgates.citylife.ArchipelagoRecovery.Site> choices;

        void listenRecovery() {
            var origin = civic.fixtureOrigin;
            choices=List.of(
                    new Site("opposite", Kind.HOSPITAL, origin.offset(-5,0,3)),
                    new Site("near", Kind.HOSPITAL, origin.offset(2,0,3)),
                    new Site("fallback", Kind.PUBLIC, origin.offset(4,0,-4)));
            var bus = net.neoforged.neoforge.common.NeoForge.EVENT_BUS;
            java.util.function.Consumer<net.neoforged.neoforge.event.entity.living.LivingDeathEvent> death = event -> {
                if (event.getEntity()!=hunter.player || ++deathCount!=1) return;
                observedEntrance=NativeGateNavigation.enteredOrigin(hunter.player);
                held=com.huntersandgates.citylife.RecoveryHold.begin(hunter.player,choices,observedEntrance);
                com.mojang.logging.LogUtils.getLogger().info("HG_RECOVERY_DEATH dimension={} origin={} active={} pos={} gate={}",
                        hunter.player.serverLevel().dimension(),observedEntrance,hunter.player.getPersistentData().getBoolean("hs_active_gate_entered"),
                        hunter.player.position(),gate.blockPosition());
            };
            java.util.function.Consumer<net.neoforged.neoforge.event.entity.player.PlayerRespawnPositionEvent> respawn = event -> {
                if (event.getEntity()!=hunter.player || ++returnCount!=1 || held==null) return;
                try {
                    accepted=com.huntersandgates.citylife.ArchipelagoRecovery.apply(event,choices,observedEntrance,
                            (original,world,site)->world==overworld && choices.contains(site));
                } finally { held.close(); }
            };
            bus.addListener(net.neoforged.bus.api.EventPriority.HIGHEST,false,
                    net.neoforged.neoforge.event.entity.living.LivingDeathEvent.class,death);
            cleanup.add(()->bus.unregister(death));
            bus.addListener(net.neoforged.bus.api.EventPriority.LOWEST,false,
                    net.neoforged.neoforge.event.entity.player.PlayerRespawnPositionEvent.class,respawn);
            cleanup.add(()->bus.unregister(respawn));
            cleanup.add(()->{if(held!=null)held.close();});
        }

        boolean testDeathReturn() {
            helper.assertTrue(hunter.ownsNativeConnectionTicking(),"Original server connection must remain active");
            hunter.acknowledgeNativeKeepAlives();
            if (diedTick<0) {
                var who=hunter.player;
                if (who.serverLevel()!=dungeon || who.getPersistentData().getString("slr_dungeon_instance").isBlank()) return false;
                hunter.acknowledgeNativeTeleports();
                if (!who.getPersistentData().getBoolean("hs_active_gate_entered")) {
                    helper.assertTrue(overworld.getGameTime()-tickStarted<800,"Actual entry must confirm for the paid session");
                    return false;
                }
                var id=UUID.fromString(who.getPersistentData().getString("slr_dungeon_instance"));
                var instance=DungeonInstanceSavedData.get(dungeon).getInstance(id).orElseThrow();
                helper.assertTrue(hunter.state().dungeoning && instance.participants().contains(who.getUUID())
                        && id.toString().equals(gate.getPersistentData().getString("slr_datapack_gate_instance"))
                        && gate.getUUID().equals(who.getPersistentData().getUUID("hs_active_gate"))
                        && !instance.completed() && !instance.rooms().isEmpty(),"Live participant in this uncleared native dungeon");
                helper.assertTrue(!who.isCreative()&&!who.isSpectator()&&!who.getAbilities().invulnerable,
                    "Only a vulnerable Survival Hunter can exercise recovery");
                if(overworld.getGameTime()-tickStarted<80 || who.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE)) {
                    helper.assertTrue(overworld.getGameTime()-tickStarted<500, "Entry resistance must expire via ordinary ticks");
                    return false;
                }
                helper.assertTrue(NativeGateNavigation.enteredOrigin(who).filter(gate.blockPosition()::equals).isPresent(),
                        "Native entered anchor matches the actual Overworld Gate");
                instanceId=id;
                observedInstance=instance;
                diedTick=overworld.getGameTime();
                com.mojang.logging.LogUtils.getLogger().info("HG_RECOVERY_INPUT current={} max={} invulnerable={} tick={} invulTicks={} abilities={} effects={}",
                        who.getHealth(),who.getMaxHealth(),who.isInvulnerable(),who.tickCount,who.invulnerableTime,who.getAbilities().invulnerable,who.getActiveEffects());
                boolean hit=who.hurt(who.damageSources().generic(),Math.max(5000f,4*who.getMaxHealth()));
                helper.assertTrue(hit && who.isDeadOrDying() && deathCount==1,
                        "Controlled generic damage must actually kill the dungeon participant, hp="+who.getHealth()+" hit="+hit+" deaths="+deathCount);
                return false;
            }
            if (overworld.getGameTime()<=diedTick) return false;
            helper.assertTrue(observedEntrance.filter(gate.blockPosition()::equals).isPresent(),
                    "Original Gate entrance observed at the death event");
            if(recovered!=null){
                hunter.acknowledgeNativeTeleports();
                if(recovered.tickCount - returnedAt < 40)return false;
                var tags=recovered.getPersistentData();
                var status=recovered.getCapability(net.solocraft.network.SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElseThrow();
                com.mojang.logging.LogUtils.getLogger().info("HG_RECOVERY_LATER alive={} pos={} dim={} ticks={} entered={} tagged={} dungeon={} native={} deaths={} returns={} originalHeld={}",
                        recovered.isAlive(),recovered.position(),recovered.level().dimension(),recovered.tickCount-returnedAt,
                        tags.getBoolean("hs_active_gate_entered"),tags.contains("hs_active_gate"),tags.getString("slr_dungeon_instance"),
                        status.dungeoning,deathCount,returnCount,held.count());
                helper.assertTrue(recovered.isAlive() && recovered.server.getPlayerList().getPlayer(recovered.getUUID())==recovered
                        && recovered.serverLevel()==overworld && recovered.blockPosition().equals(choices.get(1).feet())
                        && !tags.getBoolean("hs_active_gate_entered") && !tags.contains("hs_active_gate")
                        && tags.getString("slr_dungeon_instance").isBlank() && !status.dungeoning
                        && NativeGateNavigation.enteredOrigin(recovered).isEmpty(),
                        "Ordinary native ticks must not restore a stale dungeon or Gate session");
                helper.assertTrue(deathCount==1 && returnCount==1 && held.count()==0 && nativeProfileClears()==nativeProfileClearsBefore
                        && nativePublications==0 && careerCallbacks==0 && !observedInstance.completed(),
                        "No late settlement, ghost holds or duplicate events after the dead Hunter returned");
                return true;
            }
            var after=hunter.respawnDuringJourney();
            helper.assertTrue(returnCount==1 && accepted.isPresent() && accepted.get().id().equals("near")
                    && held.count()==0 && after.level()==overworld && after.blockPosition().equals(choices.get(1).feet())
                    && after.getUUID().equals(hunter.player.getUUID()) && after.isAlive(),
                    "Same account returned to nearer controlled hospital at original Gate, actual="+after.position()+" chosen="+accepted);
            helper.assertTrue(nativeProfileClears()==nativeProfileClearsBefore && nativePublications==0 && careerCallbacks==0,
                    "Death cannot earn a completion or career credit");
            com.mojang.logging.LogUtils.getLogger().info("HG_RECOVERY_RETURN location={} player={} death={} returned={} earned=0",
                    after.blockPosition(),after.getUUID(),deathCount,returnCount);
            recovered=after;
            returnedAt=after.tickCount;
            return false;
        }

        void player() throws Exception {
            hunter = civic.player(true);
            if (recoveryTrial) {
                hunter.observeNativePresences();
                hunter.player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                hunter.enableNativeConnectionTicking();
                listenRecovery();
            } else {
                if (!independent) hunter.player.getAbilities().invulnerable = true;
                civic.online(hunter.player);
            }
            for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) for (int y = -1; y <= 3; y++) {
                BlockPos p = civic.fixtureOrigin.offset(x, y, z);
                floor.put(p, overworld.getBlockState(p));
                overworld.setBlock(p, y == -1 ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
            }
            if (!recoveryTrial) overworld.addNewPlayer(hunter.player);
            if (independent) chooseIndependent();
        }

        void chooseIndependent() throws Exception {
            var p = hunter.player;
            p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            net.minecraft.world.level.GameType.SURVIVAL.updatePlayerAbilities(p.getAbilities());
            p.onUpdateAbilities();
            var state = hunter.state();
            state.Player = true;
            state.Level = state.prevLevel = Math.max(100, overworld.getGameRules().getInt(
                    SololevelingModGameRules.SOLO_LEVELING_JOB_CHANGE_LEVEL));
            net.solocraft.util.JobChangeQuestManager.unlockIfEligible(overworld, p, (int)state.Level);
            var ledger = net.solocraft.util.VesselClaimSavedData.get(overworld);
            cleanup.add(() -> ledger.release(p.getUUID()));
            helper.assertTrue(server.getCommands().getDispatcher().execute("huntermonarch path iron_body confirm",
                    p.createCommandSourceStack().withPermission(0)) == 1
                    && com.huntersandgates.monarch.NaturalMonarchProgress.observing(p),
                    "Controlled eligible Survival player selects the real independent path before any raid");
            originalPath = com.huntersandgates.policy.PowerPolicyServer.encounters(p, "iron_body");
            helper.assertTrue(originalPath != null && originalPath.gates().isEmpty(),
                    "New registered actor must have no previous Gate credit");
        }

        void confirmCredit() {
            var p = hunter.player;
            var path = com.huntersandgates.policy.PowerPolicyServer.encounters(p, "iron_body");
            var expected = hidden ? List.<UUID>of() : List.of(gate.getUUID());
            helper.assertTrue(path != null && path.registration().equals(originalPath.registration())
                    && path.owner().equals(p.getUUID()) && path.gates().equals(expected)
                    && path.elites().isEmpty() && path.apex().isEmpty() && path.stage(true).isEmpty()
                    && com.huntersandgates.monarch.NaturalMonarchProgress.observing(p),
                    "Only the released Red D raid may count once, with no synthetic elite, mastery or Authority");
            com.huntersandgates.monarch.NaturalMonarchProgress.cleared(p, UUID.randomUUID(), 9, true);
            helper.assertTrue(path.equals(com.huntersandgates.policy.PowerPolicyServer.encounters(p, "iron_body"))
                    && com.huntersandgates.policy.PowerPolicyServer.checkpointAuthority(server),
                    "A copied clear cannot add evidence and original world data must checkpoint");
            com.mojang.logging.LogUtils.getLogger().info(
                    "HG_INDEPENDENT_GATE owner={} gate={} red={} retained={} registration={}",
                    p.getUUID(), gate.getUUID(), !hidden, path.gates().size(), path.registration());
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

        void startDungeon(boolean hidden) throws Exception {
            selectDungeonSite(); // Cancelled and failed native attempts retain their allocation too.
            this.hidden=hidden;selectedDungeon=hidden?ANNEX:DUNGEON;
            player();
            if(hidden)hunter.state().Player=true; // Native System unlock is fixture setup only.
            hunter.state().golds = 1_000_000;
            dungeon = nativeDungeonLevel();
            for (var instance : DungeonInstanceSavedData.get(dungeon).listInstances()) previousInstances.add(instance.id());
            booleanRule(overworld, SololevelingModGameRules.SOLO_LEVELING_STORY_MODE, false);
            booleanRule(dungeon, SlrGameRules.DUNGEONS, true);
            booleanRule(dungeon, SlrGameRules.GOLDEN_GATES, false);
            booleanRule(dungeon, SlrGameRules.SURPRISE_RED_GATES, !hidden);
            int percent = dungeon.getGameRules().getInt(SlrGameRules.SURPRISE_RED_GATE_PERCENT);
            dungeon.getGameRules().getRule(SlrGameRules.SURPRISE_RED_GATE_PERCENT).set(hidden?0:100, server);
            cleanup.add(() -> dungeon.getGameRules().getRule(SlrGameRules.SURPRISE_RED_GATE_PERCENT).set(percent, server));
            DatapackGateEntity nativeGate = SololevelingModEntities.DATAPACK_GATE.get().create(overworld);
            helper.assertTrue(nativeGate != null, "The actual native datapack gate factory exists");
            gate = nativeGate; civic.gates.add(gate);
            nativeProfileClearsBefore = nativeProfileClears();
            NativeGateClearObservation.watch(this);
            gate.setPos(Vec3.atBottomCenterOf(civic.fixtureOrigin.offset(1, 0, 0)));
            gate.setNoGravity(true); nativeGate.setNoAi(true);
            DatapackDungeonGateHandler.initializeSpawn(nativeGate, MobSpawnType.COMMAND);
            helper.assertTrue(DatapackDungeonGateHandler.bind(nativeGate, selectedDungeon, ProceduralDungeonRank.D),
                    "The native owner validates and binds the actual selected D-rank dungeon");
            // Only choose a disposable fixture site; native entry owns planning,
            // structures, instance IDs, participants, encounters and the exit.
            gate.getPersistentData().putDouble("tpx", dungeonSite.getX());
            gate.getPersistentData().putDouble("tpy", 80);
            gate.getPersistentData().putDouble("tpz", dungeonSite.getZ());
            new NativeFailureObservation(helper.testInfo.getTestName()+"/site/"+dungeonSiteOrdinal,
                    line->org.slf4j.LoggerFactory.getLogger(NativeFailureObservation.class).info(line)).capture(()->Map.of(
                    "allocation",Map.of("ordinal",dungeonSiteOrdinal,"limit",DUNGEON_SITE_LIMIT,
                            "origin",List.of(dungeonSite.getX(),dungeonSite.getY(),dungeonSite.getZ()),
                            "horizontal_half_span",DUNGEON_SITE_HALF_SPAN,"shell_y_bounds",List.of(79,90),"scope","fresh_test_server_only"),
                    "native_gate_input",Map.of("gate",gate.getStringUUID(),"dungeon",selectedDungeon.toString(),
                            "target",List.of(gate.getPersistentData().getDouble("tpx"),gate.getPersistentData().getDouble("tpy"),
                                    gate.getPersistentData().getDouble("tpz")))));
            helper.assertTrue(overworld.addFreshEntity(gate), "The native gate joins the actual capital entity lookup");
            civic.near(hunter.player, gate);
            nativeGate.mobInteract(hunter.player, InteractionHand.MAIN_HAND);
            CompoundTag snapshot = GateEntryManager.buildSnapshot(hunter.player, gate, "");
            String action = snapshot.getBoolean("soloAllowed") ? "solo" : "solo_permit";
            GateEntryManager.handleAction(hunter.player, gate.getStringUUID(), action);
            helper.assertTrue(hunter.player.getPersistentData().hasUUID("hs_active_gate")
                            && gate.getUUID().equals(hunter.player.getPersistentData().getUUID("hs_active_gate")),
                    "The real native entry action authorizes this registered survival Hunter: " + action + ", snapshot=" + snapshot);
            com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_RED_ENTRY_SNAPSHOT gate={} actorTag={} instance={} procedural={}",
                    gate.getUUID(), hunter.player.getPersistentData().getString("dungeon_tag"),
                    hunter.player.getPersistentData().getString("slr_dungeon_instance"),
                    hunter.player.getPersistentData().getBoolean("slr_procedural_dungeon"));
            if(recoveryTrial) helper.assertTrue(NativeGateNavigation.enteredOrigin(hunter.player).isEmpty(),
                    "A pending selection cannot establish a death origin");
            tickStarted = overworld.getGameTime();
        }

        private void selectDungeonSite() {
            helper.assertTrue(server.isSameThread(),"Native dungeon fixture allocation stays on its owning server thread");
            int next=NEXT_DUNGEON_SITE.getOrDefault(server,0);
            helper.assertTrue(next<DUNGEON_SITE_LIMIT,"The fresh test server refuses to reuse any of its nine native dungeon sites");
            NEXT_DUNGEON_SITE.put(server,next+1);dungeonSiteOrdinal=next+1;
            dungeonSite=new BlockPos(DUNGEON_SITE_AXIS.get(next%3),80,DUNGEON_SITE_AXIS.get(next/3));
        }

        // Read-only bounded diagnostic for the original full-suite timeout.
        // No entry retry, clock change, chunk ticket, teleport, spawn or completion.
        final Set<Long> hiddenObservationTicks = new HashSet<>();
        void observeHiddenProgress() {
            long elapsed = overworld.getGameTime() - tickStarted;
            if ((elapsed == 5 || elapsed == 20 || elapsed == 100 || elapsed == 1000
                    || elapsed == 10000 || elapsed == 29000) && hiddenObservationTicks.add(elapsed)) {
                observeHiddenStall("checkpoint");
            }
        }

        void observeHiddenStall(String reason) {
            var log = com.mojang.logging.LogUtils.getLogger();
            try {
                if (hunter == null || gate == null || dungeon == null) {
                    log.info("HG_HIDDEN_STALL reason={} stage={} preparationIncomplete=true", reason, stage);
                    return;
                }
                var actor = hunter.player;
                var actorData = actor.getPersistentData();
                var gateData = gate.getPersistentData();
                log.info("HG_HIDDEN_STALL reason={} stage={} elapsed={} actorWorld={} actorRemoved={} actorPos={} dungeoning={} actorTag={} actorInstance={} entryGeneration={} gate={} gateRemoved={} gatePresent={} gateTicks={} generating={} generated={} gateInstance={}",
                        reason, stage, overworld.getGameTime() - tickStarted, actor.serverLevel().dimension().location(),
                        actor.isRemoved(), actor.position(), hunter.state().dungeoning, actorData.getString("dungeon_tag"),
                        actorData.getString("slr_dungeon_instance"), actorData.getLong("slr_player_entry_generation"),
                        gate.getUUID(), gate.isRemoved(), overworld.getEntity(gate.getUUID()) == gate, gate.tickCount,
                        gateData.getBoolean("slr_datapack_gate_generating"),
                        DatapackDungeonGateHandler.isGenerated((DatapackGateEntity) gate),
                        gateData.getString("slr_datapack_gate_instance"));
                if (stage == 3) {
                    var session = hunter.player.getPersistentData();
                    log.info("HG_HIDDEN_RETURN_SESSION reason={} activeGate={} entered={} occupied={} marks={} publications={} consumptions={} profileClearsBefore={} profileClearsNow={} queuedOriginal={}",
                            reason, session.hasUUID("hs_active_gate") ? session.getUUID("hs_active_gate") : null,
                            session.getBoolean("hs_active_gate_entered"), GateEntryManager.isOccupied(gate),
                            nativeMarkCalls, nativePublications, nativeConsumptions, nativeProfileClearsBefore,
                            nativeProfileClears(), net.solocraft.util.GateCompletionTokens.contains(
                                    SololevelingModVariables.MapVariables.get(overworld).GatesCleared, gate.getStringUUID()));
                }
                var registry = DungeonInstanceSavedData.get(dungeon);
                var newInstances = registry.listInstances().stream()
                        .filter(value -> !previousInstances.contains(value.id())).limit(4).toList();
                long entityReady = dungeonTickets.keySet().stream().filter(dungeon::areEntitiesLoaded).count();
                long ticking = dungeonTickets.keySet().stream()
                        .filter(key -> dungeon.isPositionEntityTicking(new ChunkPos(key).getMiddleBlockPosition(80))).count();
                log.info("HG_HIDDEN_STALL_STATE reason={} stage={} newInstancesSample={} tickets={} entityReady={} ticking={} fullDependencies={} killed={} objectiveAccepted={}",
                        reason, stage, newInstances.stream().map(value -> value.id() + ":" + value.dungeonId()).toList(),
                        dungeonTickets.size(), entityReady, ticking, hiddenFullDependencies, killed.size(), objectiveAccepted);
                // Observe only the existing bounded ticket footprint. getChunkNow
                // neither loads a missing dependency nor makes an entity tick.
                for (long key : dungeonTickets.keySet().stream().limit(64).toList()) {
                    ChunkPos chunk = new ChunkPos(key);
                    int nearbyFull = 0;
                    for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++)
                        if (dungeon.getChunkSource().getChunkNow(chunk.x + dx, chunk.z + dz) != null) nearbyFull++;
                    log.info("HG_HIDDEN_STALL_CHUNK reason={} stage={} key={} x={} z={} forcedBefore={} forcedNow={} full={} radiusTwoFull={}/25 entityReady={} entityTicking={}",
                            reason, stage, key, chunk.x, chunk.z, dungeonTickets.get(key),
                            dungeon.getForcedChunks().contains(key),
                            dungeon.getChunkSource().getChunkNow(chunk.x, chunk.z) != null, nearbyFull,
                            dungeon.areEntitiesLoaded(key), dungeon.isPositionEntityTicking(chunk.getMiddleBlockPosition(80)));
                }
                var instance = observedInstance;
                if (instance == null && newInstances.size() == 1) instance = newInstances.getFirst();
                if (instance != null) {
                    for (String id : List.of("r0:outer:guards", "r0:outer:warden", "r0:inner:guards", "r0:inner:keeper")) {
                        var encounter = instance.encounter(id).orElse(null);
                        if (encounter == null) continue;
                        long live = encounter.trackedMobs().stream().map(dungeon::getEntity)
                                .filter(body -> body instanceof LivingEntity living && living.isAlive()).count();
                        log.info("HG_HIDDEN_STALL_ENCOUNTER reason={} id={} completed={} tracked={} live={} instanceComplete={}",
                                reason, id, encounter.completed(), encounter.trackedMobs().size(), live, instance.completed());
                    }
                }
            } catch (RuntimeException observationFailure) {
                // A failed diagnostic must never replace or hide the original test result.
                log.warn("HG_HIDDEN_STALL observation failed", observationFailure);
            }
        }

        boolean tickDungeon() throws Exception {
            if (stage == 0) {
                if (hunter.player.serverLevel() != dungeon) return false;
                String id = hunter.player.getPersistentData().getString("slr_dungeon_instance");
                if (id.isBlank()) return false;
                instanceId = UUID.fromString(id);
                var instance = DungeonInstanceSavedData.get(dungeon).getInstance(instanceId).orElseThrow();
                observedInstance = instance;
                // Blood Catacombs has <=7 rooms of side <=21 with adjacent sockets: its shell fits -127..147 from the anchor.
                // The annex preset shell fits -1..29 by -1..47. Both remain inside the selected site's +/-160 envelope.
                helper.assertTrue(!instance.rooms().isEmpty()&&instance.rooms().size()<=7,"The actual native layout fits the reviewed seven-room fixture bound");
                for(var room:instance.rooms()){
                    var bounds=room.bounds();
                    helper.assertTrue(bounds.min().getX()-1>=dungeonSite.getX()-DUNGEON_SITE_HALF_SPAN
                                    &&bounds.max().getX()+1<=dungeonSite.getX()+DUNGEON_SITE_HALF_SPAN
                                    &&bounds.min().getZ()-1>=dungeonSite.getZ()-DUNGEON_SITE_HALF_SPAN
                                    &&bounds.max().getZ()+1<=dungeonSite.getZ()+DUNGEON_SITE_HALF_SPAN
                                    &&bounds.min().getY()-1>=79&&bounds.max().getY()+1<=90,
                            "Actual generated room and native protective shell stay inside this fixture's disjoint site; origin="+dungeonSite+", room="+bounds);
                }
                helper.assertTrue(hunter.state().dungeoning && instance.participants().contains(hunter.player.getUUID())
                                && id.equals(gate.getPersistentData().getString("slr_datapack_gate_instance"))
                                && instance.dungeonId().equals(selectedDungeon) && !instance.completed(),
                        "Actual gate entry teleports the Hunter into one native generated instance with matching ownership and participants");
                helper.assertTrue(DungeonInstanceSavedData.get(dungeon).listInstances().stream()
                                .filter(value -> !previousInstances.contains(value.id())).map(DungeonInstanceSavedData.Instance::id)
                                .toList().equals(List.of(instanceId)),
                        "The real gate entry creates exactly one native instance");
                helper.assertTrue(com.huntersandgates.immersion.NativeDungeonMaterialWork.guildForInstance(dungeon,instanceId)==null,
                        "A real player-participating native dungeon cannot grant autonomous guild material collection");
                boolean originalSystem = hunter.state().Player;
                hunter.state().Player = true; // Controlled fixture unlock only, not a production grant.
                try {
                    helper.assertTrue(!com.huntersandgates.endgame.PrivateSystemArchive.observe(hunter.player)
                        &&com.huntersandgates.endgame.PrivateSystemArchive.ownEntries(hunter.player).orElseThrow().isEmpty(),
                        "Actual active native instance is not yet a System clear");
                } finally { hunter.state().Player = originalSystem; }
                for (var encounter : instance.encounters()) {
                    for (var marker : encounter.markers()) force(marker.position());
                    encounter.triggerBounds().ifPresent(bounds -> force(center(bounds)));
                }
                instance.exit().ifPresent(this::force); instance.playerStart().ifPresent(this::force);
                if(hidden){
                    helper.assertTrue(instance.rooms().size()==1,"Actual authored annex room");
                    var origin=instance.rooms().getFirst().bounds().min();
                    for(int x=13;x<=15;x++)force(origin.offset(x,1,19));
                    helper.assertTrue(!com.huntersandgates.endgame.PrivateSystemObjectives.accept(hunter.player,
                        com.huntersandgates.endgame.SystemObjectiveState.Kind.HIDDEN),
                        "Actual native arrival cannot accept the secret before the first boss falls");
                }
                helper.assertTrue(dungeonTickets.size() <= 64, "The native dungeon fixture has a finite, bounded chunk footprint");
                if (hidden) completeHiddenChunkDependencies();
                stage = 1;
            }
            var instance = observedInstance;
            if (stage < 3) helper.assertTrue(DungeonInstanceSavedData.get(dungeon).getInstance(instanceId).orElse(null) == instance,
                    "The native entry retains the same authoritative instance until its return");
            // The real return retires the instance and may stop its chunks ticking.
            // Keep the original readiness guard until the actual overworld return;
            // afterward verify the original session, token and stability assertions.
            if ((stage < 3 || hunter.player.serverLevel() != overworld)
                    && dungeonTickets.keySet().stream().anyMatch(key -> !dungeon.areEntitiesLoaded(key)
                    || !dungeon.isPositionEntityTicking(new ChunkPos(key).getMiddleBlockPosition(80)))) return false;
            if(stage==1&&hidden){
                var origin=instance.rooms().getFirst().bounds().min();
                for(int x=13;x<=15;x++)for(int y=1;y<=4;y++)
                    helper.assertTrue(dungeon.getBlockState(origin.offset(x,y,19)).is(Blocks.POLISHED_DEEPSLATE),
                        "Native generated annex physically seals its second chamber");
                helper.assertTrue(!SurpriseRedGates.holds(hunter.player),"Ordinary hidden gate is not a surprise red fixture");
                stage=2;
            }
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
                com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_RED_BLOCKED_ESCAPE_SNAPSHOT gate={} actorTag={} instance={} procedural={}",
                        gate.getUUID(), hunter.player.getPersistentData().getString("dungeon_tag"),
                        hunter.player.getPersistentData().getString("slr_dungeon_instance"),
                        hunter.player.getPersistentData().getBoolean("slr_procedural_dungeon"));
                helper.assertTrue(hunter.player.serverLevel() == dungeon && SurpriseRedGates.holds(hunter.player)
                                && decisionBefore.equals(decision(instanceId)),
                        "The native red-gate command hook blocks early escape and does not reroll an existing instance when the chance changes");
                stage = 2;
            }
            if (stage == 2) {
                if (!instance.completed()) {
                    if(hidden){
                        if(instance.encounter("r0:outer:warden").filter(DungeonInstanceSavedData.EncounterState::completed).isPresent()
                                &&!objectiveAccepted){
                            var origin=instance.rooms().getFirst().bounds().min();
                            for(int x=13;x<=15;x++)for(int y=1;y<=4;y++)
                                helper.assertTrue(dungeon.getBlockState(origin.offset(x,y,19)).isAir(),
                                    "The actual first native boss callback opens the authored hidden seal");
                            var kind=com.huntersandgates.endgame.SystemObjectiveState.Kind.HIDDEN;
                            helper.assertTrue(com.huntersandgates.endgame.PrivateSystemObjectives.accept(hunter.player,kind)
                                    &&!com.huntersandgates.endgame.PrivateSystemObjectives.accept(hunter.player,kind),
                                "Only the actual revealed native hidden chamber offers one optional objective");
                            objectiveAccepted=true;
                        }
                        var next=nextAnnexEncounter(instance);
                        if(next==null)return false;
                        moveToEncounter(next);
                        // Trigger the actual native waves in their authored order.
                        for(UUID id:List.copyOf(next.trackedMobs())){
                            Entity entity=dungeon.getEntity(id);
                            if(!(entity instanceof LivingEntity body)||!body.isAlive())continue;
                            if(body instanceof Mob nativeMob)nativeMob.setNoAi(true);
                            body.invulnerableTime=0;body.setHealth(1);
                            helper.assertTrue(body.hurt(dungeon.damageSources().genericKill(),Float.MAX_VALUE),
                                "Actual native annex encounter death");
                            killed.add(id);
                        }
                        return false;
                    }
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
                helper.assertTrue(!killed.isEmpty() && (hidden||decision(instanceId).getBoolean("released"))
                                && !SurpriseRedGates.holds(hunter.player) && hunter.state().BossKilled,
                        "Actual native boss deaths complete the one instance and release any persisted red lockout");
                List<Portal12Entity> portals = exits();
                if (portals.isEmpty()) return false;
                helper.assertTrue(portals.size() == 1, "Native completion creates exactly one scoped actual return portal");
                if (forceNativeConsumption) {
                    // Wait for the original gate owner's actual 20-tick cleanup
                    // cadence before beginning the real return. No clock/body
                    // state is changed to make the native consumer eligible.
                    Entity originalGate = overworld.getEntity(gate.getUUID());
                    if (originalGate == null || originalGate.tickCount % 20 != 0) return false;
                    gate = originalGate;
                }
                // Native gameplay above, not a completion setter, owns the actual clear.
                // Unlock only the fixture's native System capability for the archive acceptance.
                boolean originalSystem = hunter.state().Player;
                try {
                    hunter.state().Player = false;
                    helper.assertTrue(com.huntersandgates.endgame.PrivateSystemArchive.ownEntries(hunter.player).isEmpty()
                        &&!com.huntersandgates.endgame.PrivateSystemArchive.observe(hunter.player),
                        "Locked native System cannot view or create private entries");
                    hunter.state().Player = true;
                    var entryBefore = com.huntersandgates.endgame.PrivateSystemArchive.ownEntries(hunter.player).orElseThrow();
                    com.huntersandgates.endgame.PrivateSystemArchive.observe(hunter.player);
                    var archive = com.huntersandgates.endgame.PrivateSystemArchive.ownEntries(hunter.player).orElseThrow();
                    helper.assertTrue(archive.size()==1&&archive.getFirst().instance().equals(instanceId)
                            &&archive.getFirst().dungeon().equals(selectedDungeon.toString())
                            &&archive.getFirst().completedBosses()>0
                            &&(entryBefore.isEmpty()||entryBefore.equals(archive))
                            &&!com.huntersandgates.endgame.PrivateSystemArchive.observe(hunter.player),
                        "Actual native clear recorded once; no repeated achievement");
                    if(hidden){
                        var kind=com.huntersandgates.endgame.SystemObjectiveState.Kind.HIDDEN;
                        var entries=com.huntersandgates.endgame.PrivateSystemObjectives.own(hunter.player).orElseThrow().entries();
                        helper.assertTrue(objectiveAccepted&&entries.size()==1
                                &&entries.getFirst().key().target().equals(instanceId)
                                &&entries.getFirst().status()==com.huntersandgates.endgame.SystemObjectiveState.Status.COMPLETED
                                &&archive.getFirst().completedBosses()==2
                                &&!com.huntersandgates.endgame.PrivateSystemObjectives.accept(hunter.player,kind),
                            "Actual second native boss and same-instance archive complete the accepted secret exactly once");
                    }
                    try(var outsider=TestHunters.awakened(helper)){
                        outsider.state().Player=true;
                        helper.assertTrue(com.huntersandgates.endgame.PrivateSystemArchive.ownEntries(outsider.player)
                                .orElseThrow().isEmpty(),
                            "An unrelated native System owner cannot read the other participant's archive");
                    }
                } finally {hunter.state().Player=originalSystem;}
                String beforeReturn = SololevelingModVariables.MapVariables.get(overworld).GatesCleared;
                helper.assertTrue(!beforeReturn.contains(gate.getStringUUID()),
                        "The original gate has no completion token before its actual return interaction");
                hunter.player.setPos(portals.getFirst().position());
                actorTagBeforeReturn = hunter.player.getPersistentData().getString("dungeon_tag");
                portalTagBeforeReturn = portals.getFirst().getPersistentData().getString("dungeon_tag");
                clearsBeforeReturn = SololevelingModVariables.MapVariables.get(overworld).GatesCleared;
                com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_RED_RETURN_BEFORE gate={} instance={} actorTag={} portalTag={} nativeCompleted={} nativeBoss={} priorClears={}",
                        gate.getUUID(), instanceId, actorTagBeforeReturn, portalTagBeforeReturn, instance.completed(), hunter.state().BossKilled, clearsBeforeReturn);
                portals.getFirst().mobInteract(hunter.player, InteractionHand.MAIN_HAND);
                String nativeClear = SololevelingModVariables.MapVariables.get(overworld).GatesCleared;
                nativeReturnClearObserved = nativeClear.contains(gate.getStringUUID())
                        && nativeClear.indexOf(gate.getStringUUID()) == nativeClear.lastIndexOf(gate.getStringUUID());
                helper.assertTrue(nativeReturnClearObserved,
                        "The actual scoped native return emits the original gate's completion token exactly once");
                stage = 3;
            }
            if (stage == 3) {
                if (hunter.player.serverLevel() != overworld || hunter.player.getPersistentData().hasUUID("hs_active_gate")) return false;
                String cleared = SololevelingModVariables.MapVariables.get(overworld).GatesCleared;
                com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_RED_RETURN_AFTER gate={} marks={} publications={} consumptions={} removed={} profileClears={}/{} queued={}",
                        gate.getUUID(), nativeMarkCalls, nativePublications, nativeConsumptions, gate.isRemoved(), nativeProfileClearsBefore, nativeProfileClears(), cleared);
                var returnTarget = BlockPos.containing(hunter.state().DunX + 3,
                        hunter.state().DunY, hunter.state().DunZ);
                String returnState = "dungeoning=" + hunter.state().dungeoning
                        + ", instanceTag=" + hunter.player.getPersistentData().getString("slr_dungeon_instance")
                        + ", retainedParticipant=" + instance.participants().contains(hunter.player.getUUID())
                        + ", position=" + hunter.player.position() + ", fixture=" + civic.fixtureOrigin
                        + ", savedReturn=" + returnTarget
                        + ", standingBlocks=" + List.of(overworld.getBlockState(returnTarget.below()),
                                overworld.getBlockState(returnTarget), overworld.getBlockState(returnTarget.above()))
                        + ", clearedFirst=" + cleared.indexOf(gate.getStringUUID())
                        + ", clearedLast=" + cleared.lastIndexOf(gate.getStringUUID())
                        + ", registeredInstance=" + DungeonInstanceSavedData.get(dungeon).getInstance(instanceId).isPresent()
                        + ", occupied=" + GateEntryManager.isOccupied(gate);
                helper.assertTrue(!hunter.state().dungeoning
                                && hunter.player.getPersistentData().getString("slr_dungeon_instance").isEmpty()
                                && !instance.participants().contains(hunter.player.getUUID())
                                && hunter.player.distanceToSqr(Vec3.atCenterOf(civic.fixtureOrigin)) < 100
                                && nativeMarkCalls == 1 && nativePublications == 1
                                && nativeProfileClears() == nativeProfileClearsBefore + 1
                                && careerCallbacks == 1 && exactCareer
                                && DungeonInstanceSavedData.get(dungeon).getInstance(instanceId).isEmpty()
                                && !GateEntryManager.isOccupied(gate),
                        "The actual scoped native return restores the original world and clears the same native session once; "
                                + "dungeoning=" + hunter.state().dungeoning
                                + ", instanceTag=" + hunter.player.getPersistentData().getString("slr_dungeon_instance")
                                + ", participant=" + instance.participants().contains(hunter.player.getUUID())
                                + ", distanceSquared=" + hunter.player.distanceToSqr(Vec3.atCenterOf(civic.fixtureOrigin))
                                + ", clearOccurrences=" + (cleared.contains(gate.getStringUUID())
                                        ? cleared.indexOf(gate.getStringUUID()) + "/" + cleared.lastIndexOf(gate.getStringUUID()) : "none")
                                + ", instancePresent=" + DungeonInstanceSavedData.get(dungeon).getInstance(instanceId).isPresent()
                                + ", occupied=" + GateEntryManager.isOccupied(gate)
                                + ", actorTagBeforeReturn=" + actorTagBeforeReturn
                                + ", portalTagBeforeReturn=" + portalTagBeforeReturn
                                + ", clearsBeforeReturn=" + clearsBeforeReturn
                                + ", clearsAfterReturn=" + cleared
                                + ", nativeMarkCalls=" + nativeMarkCalls + ", nativePublications=" + nativePublications
                                + ", nativeConsumptions=" + nativeConsumptions + ", gateRemoved=" + gate.isRemoved()
                                + ", nativeProfileClears=" + nativeProfileClearsBefore + "/" + nativeProfileClears()
                                + ", returnState=" + returnState);
                if (nativeConsumptions == 0) {
                    Entity actualGate = overworld.getEntity(gate.getUUID());
                    if (actualGate == null || actualGate.tickCount % 20 != 0) return false;
                    helper.assertTrue(net.solocraft.util.GateCompletionTokens.contains(cleared, gate.getStringUUID()),
                            "The real completion signal remains until its original native consumer accepts it");
                    net.solocraft.procedures.IsGateClearedProcedure.execute(overworld, actualGate);
                    return false; // Observe the original removal on the next real tick.
                }
                helper.assertTrue(nativeConsumptions == 1 && nativeReturnClearObserved && gate.isRemoved()
                                && !net.solocraft.util.GateCompletionTokens.contains(SololevelingModVariables.MapVariables.get(overworld).GatesCleared, gate.getStringUUID())
                                && overworld.getEntity(gate.getUUID()) == null
                                && (!forceNativeConsumption || attemptedEarlyNativeCleanup),
                        "Exactly one original native consumer retires the settled source, without a leaked token or duplicate credit");
                if (stableReturnAfter < 0) stableReturnAfter = overworld.getGameTime() + 20;
                if (overworld.getGameTime() < stableReturnAfter) return false;
                com.mojang.logging.LogUtils.getLogger().info(
                        hidden?"HG_NATIVE_HIDDEN_GATE_JOURNEY dungeon={} instance={} chunks={} killedNativeBodies={} entry=true nativeSeal=true objective=true nativeReturn=true nativeClearOnce=true nativeClearConsumed=true elapsedNativeTicks={}":
                            "HG_NATIVE_RED_GATE_JOURNEY dungeon={} instance={} chunks={} killedNativeBodies={} entry=true persistedDecision=true earlyEscapeBlocked=true nativeBossRelease=true nativeReturn=true nativeClearOnce=true nativeClearConsumed=true elapsedNativeTicks={}",
                        selectedDungeon, instanceId, dungeonTickets.size(), killed.size(), overworld.getGameTime() - tickStarted);
                return true;
            }
            return false;
        }

        private long nativeProfileClears() {
            var profile = civic.data.getPlayerProfile(hunter.player.getUUID());
            return profile == null ? -1 : (long)Math.max(0, profile.soloGateClears) + Math.max(0, profile.partyGateClears);
        }
        @Override public void career(net.minecraft.server.level.ServerPlayer player, UUID observed, int rank, boolean red) {
            if (hunter == null || gate == null || player == null
                    || (player != hunter.player && !(recoveryTrial && player.getUUID().equals(hunter.player.getUUID())))) return;
            var session = player.getPersistentData();
            careerCallbacks++;
            exactCareer = gate.getUUID().equals(observed) && red == !hidden
                    && rank >= 1 && rank <= 9 && rank == session.getInt("hs_active_gate_rank")
                    && session.hasUUID("hs_active_gate") && gate.getUUID().equals(session.getUUID("hs_active_gate"))
                    && session.getBoolean("hs_active_gate_entered");
            com.mojang.logging.LogUtils.getLogger().info(
                    "HG_NATIVE_GATE_CAREER gate={} observed={} rank={} expectedRed={} red={} exact={} calls={}",
                    gate.getUUID(), observed, rank, !hidden, red, exactCareer, careerCallbacks);
        }

        @Override public void published(net.minecraft.world.level.LevelAccessor world, String tag, String queued) {
            if (!(world instanceof net.minecraft.world.level.ServerLevelAccessor access) || access.getLevel().getServer() != server
                    || gate == null || !gate.getStringUUID().equals(tag)) return;
            nativeMarkCalls++;
            if (net.solocraft.util.GateCompletionTokens.contains(queued, tag)) nativePublications++;
            com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_GATE_PUBLICATION gate={} calls={} publications={} queued={}", tag, nativeMarkCalls, nativePublications, queued);
            if (forceNativeConsumption && !attemptedEarlyNativeCleanup) {
                attemptedEarlyNativeCleanup = true;
                // The exact native cleanup operation at the observed vulnerable
                // interleaving, after real boss/return publication and before return.
                // This neither writes a token nor awards completion/rewards.
                net.solocraft.procedures.IsGateClearedProcedure.execute(overworld, gate);
            }
        }
        @Override public void consumed(net.minecraft.world.level.LevelAccessor world, Entity body, String before, String after) {
            if (!(world instanceof net.minecraft.world.level.ServerLevelAccessor access) || access.getLevel().getServer() != server
                    || gate == null || !gate.getUUID().equals(body.getUUID())) return;
            if (net.solocraft.util.GateCompletionTokens.contains(before, gate.getStringUUID())
                    && !net.solocraft.util.GateCompletionTokens.contains(after, gate.getStringUUID())) nativeConsumptions++;
            com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_GATE_CONSUMPTION gate={} count={} removed={} before={} after={} actorWorld={} dungeoning={} entered={}",
                    gate.getUUID(), nativeConsumptions, body.isRemoved(), before, after, hunter.player.serverLevel().dimension().location(), hunter.state().dungeoning,
                    hunter.player.getPersistentData().getBoolean("hs_active_gate_entered"));
        }

        DungeonInstanceSavedData.EncounterState nextAnnexEncounter(DungeonInstanceSavedData.Instance instance){
            for(String id:List.of("r0:outer:guards","r0:outer:warden","r0:inner:guards","r0:inner:keeper")){
                var encounter=instance.encounter(id).orElseThrow();
                if(!encounter.completed())return encounter;
            }
            return null;
        }
        void moveToEncounter(DungeonInstanceSavedData.EncounterState encounter){
            BlockPos target=encounter.triggerBounds().map(NativeSocietyGateLifecycleGameTests::center)
                .orElseGet(()->encounter.markers().getFirst().position());
            hunter.player.setPos(Vec3.atBottomCenterOf(target));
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

        void completeHiddenChunkDependencies() {
            // Prepare once, after all authored annex markers/start/exit/seal
            // tickets are collected in stage zero. A forced central FULL chunk
            // alone can still wait on its native radius-two FULL prerequisites.
            // Keep the original ticket set and entity-ticking readiness guard;
            // this adds no forced ticket, entity tick, death or completion.
            Set<Long> required = new TreeSet<>();
            for (long key : dungeonTickets.keySet()) {
                ChunkPos chunk = new ChunkPos(key);
                for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++)
                    required.add(ChunkPos.asLong(chunk.x + dx, chunk.z + dz));
            }
            for (long key : required)
                dungeon.getChunk(ChunkPos.getX(key), ChunkPos.getZ(key), ChunkStatus.FULL, true);
            hiddenFullDependencies = required.size();
            com.mojang.logging.LogUtils.getLogger().info(
                    "HG_HIDDEN_CHUNK_PREPARATION stage={} tickets={} nativeFullDependencies={} elapsed={}",
                    stage, dungeonTickets.size(), hiddenFullDependencies, overworld.getGameTime() - tickStarted);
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
            // MinecraftServer.prepareLevels normally restores these live tickets
            // after level creation. A saved forced bit alone does not re-add its
            // loading/ticking ticket when setChunkForced(true) is a no-op.
            var savedForcedChunks = nativeLevel.getDataStorage().get(ForcedChunksSavedData.factory(), "chunks");
            if (savedForcedChunks != null) {
                for (long key : savedForcedChunks.getChunks())
                    nativeLevel.getChunkSource().updateChunkForced(new ChunkPos(key), true);
                ForcedChunkManager.reinstatePersistentChunks(nativeLevel, savedForcedChunks);
            }
            com.mojang.logging.LogUtils.getLogger().info(
                    "HG_NATIVE_DUNGEON_LEVEL_RESTORED dimension={} savedForcedChunks={} persistentOwnerRestoration={} sampledKeys={}",
                    DESTINATION.location(), savedForcedChunks == null ? 0 : savedForcedChunks.getChunks().size(),
                    savedForcedChunks != null, savedForcedChunks == null ? List.of()
                            : savedForcedChunks.getChunks().stream().limit(64).toList());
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
            NativeGateClearObservation.clear(this);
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
