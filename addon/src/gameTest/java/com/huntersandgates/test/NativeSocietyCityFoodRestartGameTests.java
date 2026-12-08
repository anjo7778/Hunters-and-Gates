package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonParser;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureSavedData;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernWorldSavedData;
import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.citylife.CityLifeCodec;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.food.FoodRuntime;
import com.huntersandgates.food.FoodSavedData;
import com.huntersandgates.food.economy.CitySupplyCoordinator;
import com.huntersandgates.food.economy.CitySupplyRecovery;
import com.huntersandgates.food.economy.CitySupplySchedule;
import com.huntersandgates.food.economy.FoodEconomy;
import com.huntersandgates.food.world.FoodDistrictPlan;
import com.huntersandgates.food.world.FoodProductionSites;
import com.huntersandgates.food.world.FoodWorldActors;
import com.huntersandgates.integration.SaveCheckpointGuard;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesStorage;
import com.huntersandgates.society.mixin.WorkshopDataStorageAccessor;
import com.huntersandgates.test.NativeSocietyCityFoodPilotGameTests.Journey;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestBatchFactory;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.gametest.framework.GlobalTestReporter;
import net.minecraft.gametest.framework.StructureGridSpawner;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.IOUtilities;

/**
 * One commissioned local cut: an explicit full native checkpoint after the
 * receiver saved its receipt, followed by abrupt process exit before source ACK.
 * This qualifies reopening that checkpoint, not a mid-write or power-loss cut.
 * The second process never constructs a Fixture, owner, courier or physical site.
 */
public final class NativeSocietyCityFoodRestartGameTests {
    private static final String CUT = "receipt_saved_before_ack";
    private static final String BREAD = "minecraft:bread";
    private static final long NBT_BUDGET = 768L * 1024 * 1024;
    private static Scenario active;
    private NativeSocietyCityFoodRestartGameTests() {}

    public static void start(MinecraftServer server) throws Exception {
        check(server.isDedicatedServer() && !(server instanceof GameTestServer),
                "Restart qualification requires the normal dedicated loader of existing level.dat");
        check(active == null && Boolean.getBoolean("huntersgates.cityFoodLocalPilot"),
                "One scenario per JVM requires the original pilot flag at process startup");
        active = new Scenario(server);
        // Run all native ticks, including entity navigation, at the same logical
        // 20/200-tick cadence. No world/economy clock is assigned or advanced here.
        server.tickRateManager().setTickRate(100F);
        var test = new TestFunction("city_food_restart", "huntersgates:city_food_restart_" + active.mode,
                "huntersgates:empty", 6000, 0, true, helper -> active.run(helper));
        var runner = GameTestRunner.Builder.fromBatches(GameTestBatchFactory.fromTestFunction(List.of(test), server.overworld()),
                server.overworld()).newStructureSpawner(new StructureGridSpawner(new BlockPos(0, 80, 0), 1, false)).build();
        // Native batch completion clears its vanilla forced-chunk set. Install
        // our completion observer afterward so it records that real cleanup;
        // it neither suppresses cleanup nor recreates any tickets on resume.
        runner.start();
        for (var info : runner.getTestInfos()) info.addListener(new GameTestListener() {
            @Override public void testStructureLoaded(GameTestInfo value) {}
            @Override public void testPassed(GameTestInfo value, GameTestRunner owner) {
                try {
                    check(active.mode.equals("resume") && active.finished, "Only verified recovery may succeed");
                    active.runnerCompleted();
                    GlobalTestReporter.finish(); server.halt(false);
                } catch (Throwable failure) { active.fail(failure); }
            }
            @Override public void testFailed(GameTestInfo value, GameTestRunner owner) { active.fail(value.getError()); }
            @Override public void testAddedForRerun(GameTestInfo old, GameTestInfo next, GameTestRunner owner) {
                active.fail(new AssertionError("A process restart case cannot rerun or replace its original evidence"));
            }
        });
    }

    private static final class Scenario {
        final MinecraftServer server;
        final ServerLevel level;
        final Path directory, world;
        final String mode, run, sourceSha;
        final long bootTime;
        final Map<String, Object> report = new LinkedHashMap<>();
        final Map<String, String> ownerPaths = new LinkedHashMap<>();
        final TreeSet<String> checkpointPaths = new TreeSet<>();
        final List<Journey> journeys = new ArrayList<>();
        NativeSocietyCityFoodPilotGameTests.Fixture preparation;
        GameTestHelper helper;
        CompoundTag fixture, fault;
        FoodSavedData foodOwner;
        HunterSocietySavedData societyOwner;
        InfrastructureSavedData infrastructureOwner;
        CityLifeState city;
        FoodDistrictPlan.Site source;
        InfrastructurePlan.Facility shop;
        UUID driver;
        Villager body;
        CityFoodRestartServer.Motion motion;
        Path foodPath, cityPath;
        long began = -1, lastCheckpoint = -1, lastDiagnostic = -1;
        long initialFoodMoney, initialCityMoney;
        double walked;
        int originalAckCount, secondAckCount;
        boolean bodyLoaded, finished;

        Scenario(MinecraftServer server) throws Exception {
            this.server = server; level = server.overworld(); bootTime = level.getGameTime();
            directory = FMLPaths.GAMEDIR.get().toAbsolutePath().normalize();
            world = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
            mode = System.getProperty("huntersgates.cityFoodRestartStage", "");
            run = System.getProperty("huntersgates.cityFoodRestartRun", "");
            sourceSha = System.getProperty("huntersgates.roadHandlingSource", "local");
            check(List.of("fault", "resume").contains(mode) && CUT.equals(System.getProperty("huntersgates.cityFoodRestartCut")),
                    "The host must select the exact stage and single commissioned cut");
            check(UUID.fromString(run).toString().equals(run), "A canonical host run UUID is required");
            var marker = directory.resolve("city-food-restart-run.marker");
            check(Files.isRegularFile(marker, LinkOption.NOFOLLOW_LINKS) && Files.readString(marker).trim().equals(run)
                            && world.equals(directory.resolve("native-world")) && !Files.isSymbolicLink(world),
                    "Only the marked disposable native-world is in scope");
            report.put("schema", 1); report.put("run", run); report.put("cut", CUT); report.put("stage", mode);
            report.put("source_sha", sourceSha); report.put("scenario", "commissioned_local_checkpoint_restart");
            report.put("checkpoint_kind", "explicit_full_native_checkpoint_before_abrupt_process_exit");
            report.put("pilot_enabled", Boolean.getBoolean("huntersgates.cityFoodLocalPilot"));
            report.put("pid", ProcessHandle.current().pid());
            report.put("process_started", ProcessHandle.current().info().startInstant().orElseThrow().toString());
            report.put("started", Instant.now().toString()); report.put("provider", world.getFileSystem().provider().getClass().getName());
            report.put("file_store", Files.getFileStore(world).type()); report.put("os", System.getProperty("os.name"));
            report.put("java", System.getProperty("java.version")); report.put("world", world.toString());
            report.put("boot_time", bootTime); report.put("native_seed", level.getSeed());
            report.put("scheduler_interval_ticks", CitySupplySchedule.INTERVAL_TICKS);
            if (mode.equals("fault")) {
                check(!Files.exists(directory.resolve("fixture.nbt")) && !Files.exists(directory.resolve("fault.nbt"))
                                && !Files.exists(directory.resolve("fault-result.json")),
                        "First-process setup refuses any existing fixture or interruption verdict");
            } else loadResume();
        }

        void run(GameTestHelper helper) {
            this.helper = helper;
            try {
                if (mode.equals("fault")) {
                    var policy = establishControlledGenerationPolicy();
                    level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
                    preparation = new NativeSocietyCityFoodPilotGameTests.Fixture(helper, directory.resolve("unused-pilot-result.json"));
                    preparation.requestChunks();
                    helper.startSequence().thenWaitUntil(() -> helper.assertTrue(preparation.ready(), preparation.diagnostic()))
                            .thenExecute(() -> {
                                try { prepare(policy); } catch (Throwable failure) { fail(failure); }
                            }).thenExecuteFor(5500, this::observeSafely)
                            .thenExecute(() -> fail(new AssertionError("The commissioned native receipt cut was not reached")));
                } else {
                    began = level.getGameTime();
                    helper.onEachTick(this::observeSafely);
                }
            } catch (Throwable failure) { fail(failure); }
        }

        ModernWorldSavedData establishControlledGenerationPolicy() throws Exception {
            var factory = new SavedData.Factory<ModernWorldSavedData>(ModernWorldSavedData::unreadableFile, ModernWorldSavedData::load, null);
            check(level.getDataStorage().get(factory, ModernWorldSavedData.NAME) == null
                            && !SaveCheckpointGuard.mayHaveCheckpoint(world.resolve("data"), ModernWorldSavedData.NAME)
                            && !SaveCheckpointGuard.hasModernDependents(world.resolve("data")) && !ModernWorldServer.enabled(level),
                    "Fresh commissioned setup cannot replace existing, unreadable or orphaned modern generation owners");
            var policy = ModernWorldSavedData.disabled();
            level.getDataStorage().set(ModernWorldSavedData.NAME, policy);
            policy.save(ownerFile(ModernWorldSavedData.NAME).toFile(), level.registryAccess());
            IOUtilities.waitUntilIOWorkerComplete();
            check(read(ownerFile(ModernWorldSavedData.NAME)).getCompound("data").equals(policy.save(new CompoundTag(), level.registryAccess())),
                    "The explicit disabled generation policy is durable before physical fixture setup");
            return policy;
        }

        void prepare(ModernWorldSavedData policy) throws Exception {
            preparation.begin();
            foodOwner = preparation.foodOwner; societyOwner = preparation.societyOwner; city = preparation.city;
            source = preparation.source; shop = preparation.shop; driver = preparation.driver; body = preparation.body;
            infrastructureOwner = InfrastructureServer.checkpointFor(level).orElseThrow();
            initialFoodMoney = preparation.initialFoodMoney; initialCityMoney = preparation.initialCityMoney;
            check(initialFoodMoney == 1100 && initialCityMoney == 1_000_000, "The shared original finite-stock fixture retains its funded accounts");
            var baselineChunks = Arrays.stream(level.getForcedChunks().toLongArray()).sorted().toArray();
            var sceneChunks = preparation.tickets.stream().mapToLong(ChunkPos::toLong).sorted().toArray();
            var ownedChunks = Arrays.stream(sceneChunks).filter(chunk -> Arrays.binarySearch(baselineChunks, chunk) < 0).toArray();
            for (long coordinate : ownedChunks) { var chunk = new ChunkPos(coordinate); level.setChunkForced(chunk.x, chunk.z, true); }
            // Region tickets from the regular test are transient. These native
            // saved scene tickets, added only when absent, survive process exit.
            // StructureUtils already forces the GameTest origin; retain every
            // baseline entry and distinguish it from the fixture-owned subset.
            resolveOwnerPaths();
            fixture = new CompoundTag(); fixture.putString("run", run); fixture.putString("cut", CUT); fixture.putString("source_sha", sourceSha);
            fixture.putLong("seed", level.getSeed()); fixture.putLong("baseline_time", level.getGameTime()); fixture.putUUID("driver", driver);
            fixture.putString("source", source.id()); fixture.putString("destination", shop.id()); fixture.putString("society_name", societyName());
            fixture.putString("district", preparation.district.id); fixture.putString("district_fingerprint", preparation.district.fingerprint);
            fixture.putLong("dock", source.loadingDock().asLong()); fixture.putLong("counter", source.counter().asLong());
            fixture.putLong("door", shop.entrance().asLong()); fixture.putLong("food_initial", initialFoodMoney); fixture.putLong("city_initial", initialCityMoney);
            fixture.putLong("source_balance_initial", foodOwner.economy().business(source.id()).balance());
            fixture.putLong("driver_balance_initial", foodOwner.economy().balance(driver)); fixture.putLong("receiver_balance_initial", city.business(shop.id()).cash());
            fixture.put("infrastructure", infrastructureOwner.save(new CompoundTag(), level.registryAccess()));
            fixture.put("modern_policy", policy.save(new CompoundTag(), level.registryAccess()));
            fixture.putLongArray("baseline_forced_chunks", baselineChunks); fixture.putLongArray("scene_forced_chunks", sceneChunks);
            fixture.putLongArray("owned_forced_chunks", ownedChunks);
            fixture.putLongArray("forced_chunks", Arrays.stream(level.getForcedChunks().toLongArray()).sorted().toArray());
            fixture.putLongArray("movement_chunks", preparation.movementChunks.stream().mapToLong(Long::longValue).sorted().toArray());
            assertCheckpointForcedChunks();
            server.saveEverything(true, true, true); IOUtilities.waitUntilIOWorkerComplete();
            checkpointPaths.add("level.dat"); checkpointPaths.addAll(ownerPaths.values());
            for (var chunk : preparation.tickets) checkpointPaths.add("region/" + regionFile(chunk));
            checkpointPaths.add("entities/" + regionFile(body.chunkPosition()));
            forceCheckpoint();
            check(foodOwner.economy().pendingCitySupply(shop.id()) == null && foodOwner.economy().completedDeliveries() == 0,
                    "Setup cannot create a shipment or supplier acknowledgement");
            writeNbt(directory.resolve("fixture.nbt"), fixture);
            began = level.getGameTime();
            report.put("baseline_time", fixture.getLong("baseline_time")); report.put("baseline_owner_sha256", ownerHashes());
            report.put("modern_generation_policy", policyObservation(policy)); report.put("modern_policy_saved_before_work", true);
            identityReport();
        }

        @SuppressWarnings("unchecked")
        void loadResume() throws Exception {
            fixture = read(directory.resolve("fixture.nbt")); fault = read(directory.resolve("fault.nbt"));
            check(run.equals(fixture.getString("run")) && run.equals(fault.getString("run"))
                            && CUT.equals(fixture.getString("cut")) && CUT.equals(fault.getString("cut"))
                            && sourceSha.equals(fixture.getString("source_sha")) && sourceSha.equals(fault.getString("source_sha")),
                    "The same host run, source and interrupted checkpoint must reopen");
            check(bootTime == fault.getLong("cut_time") && level.getSeed() == fixture.getLong("seed"),
                    "Normal dedicated startup must load the full checkpoint's exact world clock and seed");
            verifyInterruptedFiles(); verifyStartupLevelData();
            var factory = new SavedData.Factory<ModernWorldSavedData>(ModernWorldSavedData::unreadableFile, ModernWorldSavedData::load, null);
            var policy = level.getDataStorage().get(factory, ModernWorldSavedData.NAME);
            check(policy != null && policy.healthy() && !policy.enabled() && !ModernWorldServer.enabled(level)
                            && policy.save(new CompoundTag(), level.registryAccess()).equals(fixture.getCompound("modern_policy")),
                    "Resume requires the exact original healthy disabled generation policy");
            foodOwner = FoodRuntime.existingData(server);
            check(foodOwner != null && foodOwner.healthy() && foodOwner.settings().enabled() && FoodRuntime.data(server) == foodOwner,
                    "The original enabled Food owner must load without replacement or quarantine");
            societyOwner = SocietyServices.nativeData(server);
            check(societyOwner != null && ((SocietyServicesCarrier) (Object) societyOwner).hg$getQuarantinedServices() == null,
                    "The original native Society owner must load without quarantine");
            city = SocietyServices.publishedCityState(server).orElseThrow();
            check(societyName().equals(fixture.getString("society_name")), "The native receiver keeps its original actual storage identity");
            var infrastructureFactory = new SavedData.Factory<InfrastructureSavedData>(InfrastructureSavedData::unreadableFile, InfrastructureSavedData::load, null);
            infrastructureOwner = level.getDataStorage().get(infrastructureFactory, InfrastructureSavedData.NAME);
            check(infrastructureOwner != null && infrastructureOwner.healthy()
                            && infrastructureOwner.save(new CompoundTag(), level.registryAccess()).equals(fixture.getCompound("infrastructure")),
                    "Resume requires the actual original infrastructure checkpoint, not a rebuilt plan");
            // The commissioned fixture uses an explicitly disabled generation
            // policy. Re-publish only its exact existing loaded SavedData object.
            var field = InfrastructureServer.class.getDeclaredField("ACTIVE"); field.setAccessible(true);
            var published = (Map<ServerLevel, InfrastructureSavedData>) field.get(null);
            check(published.get(level) == null || published.get(level) == infrastructureOwner, "No foreign infrastructure publication may be replaced");
            published.put(level, infrastructureOwner);
            driver = fixture.getUUID("driver"); initialFoodMoney = fixture.getLong("food_initial"); initialCityMoney = fixture.getLong("city_initial");
            check(foodOwner.districts().size() == 1, "The original commissioned district is the only Food district");
            var district = foodOwner.districts().getFirst();
            check(district.id.equals(fixture.getString("district")) && district.fingerprint.equals(fixture.getString("district_fingerprint"))
                            && district.commissioned && district.nextBlock == district.plan().placements().size(),
                    "Resume retains the original completed district without commissioning or rebuilding it");
            source = district.plan().sites().stream().filter(site -> site.id().equals(fixture.getString("source"))).findFirst().orElseThrow();
            shop = infrastructureOwner.plan().facilities().stream().filter(site -> site.id().equals(fixture.getString("destination"))).findFirst().orElseThrow();
            check(source.loadingDock().asLong() == fixture.getLong("dock") && source.counter().asLong() == fixture.getLong("counter")
                            && shop.entrance().asLong() == fixture.getLong("door"), "All real endpoint coordinates retain their original identities");
            resolveOwnerPaths();
            var diskFood = FoodSavedData.readPrimary(foodPath.getParent(), level.registryAccess()).orElseThrow();
            var diskCity = SocietyServicesStorage.readPrimaryCity(cityPath).orElseThrow();
            check(read(foodPath).getCompound("data").equals(fault.getCompound("food")), "The unchanged original Food primary owns the interrupted cargo");
            // Startup legitimately refreshes recipe catalogs on a detached
            // candidate. Compare every custody/account view and all non-economy
            // owner fields, rather than falsely requiring old catalog bytes live.
            var liveEnvelope = foodOwner.save(new CompoundTag(), level.registryAccess());
            var savedEnvelope = fault.getCompound("food").copy(); liveEnvelope.remove("economy"); savedEnvelope.remove("economy");
            check(liveEnvelope.equals(savedEnvelope) && foodOwner.economy().businesses().equals(diskFood.economy().businesses())
                            && foodOwner.economy().citizens().equals(diskFood.economy().citizens())
                            && foodOwner.economy().shipments().equals(diskFood.economy().shipments())
                            && foodOwner.economy().now() == diskFood.economy().now()
                            && CityLifeCodec.encode(city).equals(CityLifeCodec.encode(diskCity)),
                    "Catalog refresh cannot change original native custody, accounts, district, materialization or receiver state");
            var manifest = readManifest(fault.getCompound("manifest"));
            var first = new Journey(manifest, fault.getLong("admitted_tick"));
            first.arrived = fault.getLong("arrival_tick"); first.readySaved = fault.getLong("ready_saved_tick");
            first.receivedSaved = fault.getLong("received_saved_tick"); first.arrivalPosition = savedBodyPosition(); journeys.add(first);
            assertUnpaidCut(manifest, diskFood, diskCity);
            assertCheckpointForcedChunks();
            var expectedChunks = fixture.getLongArray("forced_chunks");
            for (long coordinate : expectedChunks) { var chunk = new ChunkPos(coordinate); level.getChunk(chunk.x, chunk.z); }
            check(Arrays.stream(fixture.getLongArray("scene_forced_chunks")).allMatch(coordinate ->
                            checkpointPaths.contains("region/" + regionFile(new ChunkPos(coordinate)))),
                    "Every claimed delivery-scene region is retained independently of the runner's baseline chunks");
            check(FoodProductionSites.ready(level, source) && InfrastructureServer.isReady(level, shop.id()),
                    "Both actual original physical endpoints reopen from existing regions");
            report.put("same_native_world", true); report.put("exact_native_owners_loaded", true);
            report.put("modern_generation_policy", policyObservation(policy)); report.put("modern_policy_loaded_exactly", true);
            report.put("baseline_time", fixture.getLong("baseline_time")); report.put("interruption_time", fault.getLong("cut_time"));
            report.put("saved_world_tick", fault.getLong("cut_time")); report.put("resume_owner_sha256", ownerHashes());
            identityReport();
        }

        void observeSafely() {
            try { observe(); } catch (Throwable failure) { fail(failure); }
        }

        void observe() throws Exception {
            if (finished || began < 0) return;
            if (mode.equals("fault")) {
                // Shared observation checks real pickup, walking, timer, source
                // READY and exact saved receipt; it creates no domain work.
                preparation.observe();
                if (preparation.journeys.size() == 1 && preparation.journeys.getFirst().receivedSaved >= 0) {
                    interruptAtReceipt(preparation.journeys.getFirst());
                }
                return;
            }
            long now = level.getGameTime();
            check(now - began < 5500, "Automatic recovery exceeded its native tick budget");
            check(FoodRuntime.data(server) == foodOwner && SocietyServices.publishedNativeOwner(server).orElseThrow() == societyOwner
                            && SocietyServices.publishedCityState(server).orElseThrow() == city
                            && InfrastructureServer.checkpointFor(level).orElseThrow() == infrastructureOwner,
                    "Recovery must retain all original loaded and published owner identities");
            var food = foodOwner.economy();
            if (!bodyLoaded) {
                check(food.latestCitySupplyAcknowledgement(shop.id()) == null,
                        "The original persisted city-side body must be observed before its first recovered acknowledgement");
                var loadObservation = CityFoodRestartServer.motion(server, driver);
                var loaded = level.getEntity(driver);
                if (loaded == null || !NativeFixtureReadiness.ready(level,
                        Arrays.stream(fixture.getLongArray("movement_chunks")).boxed().toList(), source.loadingDock().getY())) {
                    if (loadObservation != null) loadObservation.observe();
                    check(now - bootTime < 150, "Resume waits boundedly for the original saved courier and native ticking chunks without creating either");
                    return;
                }
                check(loaded instanceof Villager && FoodWorldActors.isFoodActor(loaded)
                                && source.id().equals(FoodWorldActors.businessId(loaded)) && "DRIVER".equals(FoodWorldActors.role(loaded)),
                        "The original saved entity reloads with its native Food ownership and DRIVER role");
                body = (Villager) loaded;
                check(loadObservation != null && loadObservation.entity == body && loadObservation.loadedFromDisk
                                && loadObservation.loadEvents == 1 && loadObservation.loadedTick >= bootTime
                                && source.id().equals(loadObservation.loadedBusiness) && "DRIVER".equals(loadObservation.loadedRole),
                        "The original body requires one actual loaded-from-disk entity event before ordinary AI ticks: " + CityFoodRestartServer.motionDiagnostic(driver));
                motion = loadObservation; motion.observe();
                check(motion.loadedPosition.distanceTo(savedBodyPosition()) < .25
                                && motion.loadedPosition.distanceToSqr(Vec3.atBottomCenterOf(shop.entrance())) <= FoodWorldActors.CITY_ARRIVAL_RADIUS * FoodWorldActors.CITY_ARRIVAL_RADIUS
                                && motion.loadedPosition.distanceToSqr(Vec3.atBottomCenterOf(source.loadingDock())) > 25,
                        "The actual disk-load event must reopen the unchanged body at the receiver: saved=" + savedBodyPosition()
                                + ", loaded=" + motion.loadedPosition + ", helper=" + body.position() + ", loadTick=" + motion.loadedTick + ", helperTick=" + now);
                bodyLoaded = true;
                report.put("original_body_loaded", true); report.put("saved_materialization_marker_loaded", true);
                report.put("original_body_position_loaded", position(motion.loadedPosition)); report.put("original_body_loaded_tick", motion.loadedTick);
                report.put("original_body_loaded_from_disk", motion.loadedFromDisk); report.put("original_body_load_event_count", motion.loadEvents);
                report.put("helper_attachment_tick", now); report.put("original_body_position_at_helper", position(body.position()));
                report.put("walked_before_helper", motion.walked);
            }
            check(level.getEntity(driver) == body && body.isAlive() && !body.isNoAi() && !body.isPassenger(),
                    "All recovery legs retain the same original living native body");
            motion.observe(); walked = motion.walked;
            check(food.citizens().size() == 1, "Recovery cannot adopt or issue another courier");
            boolean docked = FoodWorldActors.cityCourierAtDock(level, driver, source.id(), source.loadingDock(), shop.entrance());
            for (var journey : journeys) if (journey.paidSaved >= 0 && journey.returned < 0 && docked) {
                check(now > journey.paidSaved && body.position().distanceToSqr(journey.arrivalPosition) > 25,
                        "The paid original courier must physically return from the receiver to its real dock");
                journey.returned = now;
            }
            var pending = food.pendingCitySupply(shop.id());
            if (pending != null && journeys.stream().noneMatch(journey -> journey.manifest.equals(pending))) {
                check(journeys.size() == 1 && journeys.getFirst().paidSaved >= 0 && journeys.getFirst().returned >= 0
                                && originalAckCount == 1 && docked && food.now() % CitySupplySchedule.INTERVAL_TICKS == 0,
                        "Only a later normal scheduler visit after saved payment and actual return may admit the second shipment");
                var first = journeys.getFirst().manifest;
                check(pending.sequence() == first.sequence() + 1 && pending.source().equals(first.source())
                                && pending.destination().equals(first.destination()) && pending.commodity().equals(BREAD)
                                && pending.quantity() == 8 && pending.payment() == 32 && pending.position().equals(first.position())
                                && food.shipments().size() == 1 && food.shipments().getFirst().courier().equals(driver)
                                && food.shipments().getFirst().status() == FoodEconomy.ShipmentStatus.WAITING_FOR_PICKUP
                                && FoodSavedData.primaryCitySupplyEvidence(foodPath.getParent(), level.registryAccess(), pending) == CitySupplyRecovery.Source.RESERVED,
                        "The subsequent original eight-loaf cargo must already be durably reserved before pickup");
                journeys.add(new Journey(pending, now));
            }
            for (var journey : journeys) if (journey.manifest.equals(pending) && journey.arrived < 0
                    && body.distanceToSqr(Vec3.atBottomCenterOf(shop.entrance())) <= FoodWorldActors.CITY_ARRIVAL_RADIUS * FoodWorldActors.CITY_ARRIVAL_RADIUS) {
                check(body.distanceToSqr(Vec3.atBottomCenterOf(source.loadingDock())) > 25, "The second native delivery physically leaves the real dock");
                journey.arrived = now; journey.arrivalPosition = body.position();
            }
            if (lastCheckpoint != food.now()) { lastCheckpoint = food.now(); checkSavedStages(now); }
            long received = journeys.stream().filter(journey -> journey.receivedSaved >= 0).mapToLong(journey -> journey.manifest.payment()).sum();
            long paid = journeys.stream().filter(journey -> journey.paidSaved >= 0).mapToLong(journey -> journey.manifest.payment()).sum();
            int units = journeys.stream().filter(journey -> journey.receivedSaved >= 0).mapToInt(journey -> journey.manifest.quantity()).sum();
            check(sourceStock(food) == 16 - journeys.size() * 8 && receiverStock(city) == 16 + units
                            && food.totalMoney() == initialFoodMoney + paid && city.totalGold() == initialCityMoney - received
                            && city.externalOutflow() == received && food.completedDeliveries() == originalAckCount + secondAckCount,
                    "Original stock, receipts, wages and exactly observed acknowledgements account for every loaf and Credit");
            if ((now - began) / 200 != lastDiagnostic) {
                lastDiagnostic = (now - began) / 200;
                com.mojang.logging.LogUtils.getLogger().info("HG_CITY_FOOD_RESTART_PROGRESS tick={} body={} shipments={} journeys={}",
                        now, body.position(), food.shipments(), journeys.stream().map(journey -> journey.json().toString()).toList());
            }
            if (journeys.size() == 2 && journeys.getLast().returned >= 0 && now - journeys.getLast().paidSaved >= 220) finish();
        }

        void interruptAtReceipt(Journey journey) throws Exception {
            var manifest = journey.manifest;
            assertCheckpointForcedChunks();
            check(journey.arrived >= 0 && journey.readySaved >= journey.arrived && journey.receivedSaved >= journey.readySaved
                            && journey.paidSaved < 0 && body == preparation.body && level.getEntity(driver) == body,
                    "The interruption follows observed actual arrival and both native primary checkpoints, before any source ACK");
            assertUnpaidCut(manifest, FoodSavedData.readPrimary(foodPath.getParent(), level.registryAccess()).orElseThrow(),
                    SocietyServicesStorage.readPrimaryCity(cityPath).orElseThrow());
            // This is an explicitly complete checkpoint, not an injected save
            // failure. Saving does not advance either domain or an entity tick.
            server.saveEverything(true, true, true); IOUtilities.waitUntilIOWorkerComplete();
            checkpointPaths.add("entities/" + regionFile(body.chunkPosition())); forceCheckpoint();
            assertUnpaidCut(manifest, FoodSavedData.readPrimary(foodPath.getParent(), level.registryAccess()).orElseThrow(),
                    SocietyServicesStorage.readPrimaryCity(cityPath).orElseThrow());
            check(body.isAlive() && body.distanceToSqr(Vec3.atBottomCenterOf(shop.entrance()))
                            <= FoodWorldActors.CITY_ARRIVAL_RADIUS * FoodWorldActors.CITY_ARRIVAL_RADIUS,
                    "The full checkpoint retains the original living body at the actual receiver");
            long savedTick = read(world.resolve("level.dat")).getCompound("Data").getLong("Time");
            check(savedTick == level.getGameTime(), "The native full checkpoint saves the exact interruption clock");
            fault = new CompoundTag(); fault.putString("run", run); fault.putString("cut", CUT); fault.putString("source_sha", sourceSha);
            fault.putLong("cut_time", savedTick); fault.put("manifest", manifestTag(manifest));
            fault.putLong("admitted_tick", journey.admitted); fault.putLong("arrival_tick", journey.arrived);
            fault.putLong("ready_saved_tick", journey.readySaved); fault.putLong("received_saved_tick", journey.receivedSaved);
            fault.put("food", read(foodPath).getCompound("data")); fault.put("body", body.saveWithoutId(new CompoundTag()));
            var hashes = ownerHashes(); var hashTag = new CompoundTag(); hashes.forEach(hashTag::putString); fault.put("world_files", hashTag);
            writeNbt(directory.resolve("fault.nbt"), fault);
            report.put("status", "interrupted_at_verified_barrier"); report.put("halt_code", 73); report.put("graceful_shutdown", false);
            report.put("interruption_time", savedTick); report.put("saved_world_tick", savedTick);
            report.put("source_state", "READY"); report.put("receiver_state", "APPLIED"); report.put("source_ack_present", false);
            report.put("manifest", manifestJson(manifest)); report.put("fault_owner_sha256", hashes);
            report.put("fault_nbt_sha256", sha(directory.resolve("fault.nbt"))); report.put("original_driver_preserved", true);
            report.put("original_body_checkpoint_position", position(body.position()));
            report.put("arrival_observed", true); report.put("arrival_tick", journey.arrived);
            report.put("receiver_saved_observed_tick", journey.receivedSaved); report.put("full_checkpoint_verified", true);
            accountingReport(manifest.payment()); writeReport();
            // Bypass shutdown saves, fixture cleanup, listeners and finalizers.
            // The host must start a distinct JVM directly on these same files.
            Runtime.getRuntime().halt(73);
        }

        void assertUnpaidCut(FoodEconomy.CitySupplyManifest manifest, FoodSavedData diskFood, CityLifeState diskCity) {
            var food = foodOwner.economy(); var disk = diskFood.economy(); var receipt = CitySupplyCoordinator.receipt(manifest);
            check(manifest.source().equals(source.id()) && manifest.destination().equals(shop.id()) && manifest.commodity().equals(BREAD)
                            && manifest.quantity() == 8 && manifest.payment() == 32 && manifest.position().equals(FoodRuntime.position(level, shop.entrance()))
                            && manifest.equals(food.pendingCitySupply(shop.id())) && manifest.equals(disk.pendingCitySupply(shop.id()))
                            && food.citySupplyEvidence(manifest) == CitySupplyRecovery.Source.READY && disk.citySupplyEvidence(manifest) == CitySupplyRecovery.Source.READY
                            && food.latestCitySupplyAcknowledgement(shop.id()) == null && disk.latestCitySupplyAcknowledgement(shop.id()) == null
                            && receipt.equals(city.business(shop.id()).lastFoodIntake()) && receipt.equals(diskCity.business(shop.id()).lastFoodIntake())
                            && food.shipments().size() == 1 && food.shipments().getFirst().courier().equals(driver)
                            && food.shipments().getFirst().status() == FoodEconomy.ShipmentStatus.WAITING_FOR_CITY_RECEIPT
                            && food.completedDeliveries() == 0 && disk.completedDeliveries() == 0
                            && sourceStock(food) == 8 && sourceStock(disk) == 8 && receiverStock(city) == 24 && receiverStock(diskCity) == 24
                            && food.totalMoney() == initialFoodMoney && disk.totalMoney() == initialFoodMoney
                            && city.totalGold() == initialCityMoney - 32 && diskCity.totalGold() == initialCityMoney - 32
                            && city.externalOutflow() == 32 && diskCity.externalOutflow() == 32,
                    "Exact live and primary READY cargo plus one saved receiver receipt must retain the unpaid 32-Credit invoice");
            var materialized = foodOwner.save(new CompoundTag(), level.registryAccess()).getList("materialized", Tag.TAG_STRING);
            check(materialized.size() == 1 && materialized.getString(0).equals(driver.toString()),
                    "The original saved materialization marker forbids production from creating a replacement courier");
        }

        void checkSavedStages(long now) {
            var food = foodOwner.economy(); var diskFood = FoodSavedData.readPrimary(foodPath.getParent(), level.registryAccess()).orElseThrow().economy();
            var diskCity = SocietyServicesStorage.readPrimaryCity(cityPath).orElseThrow();
            for (var journey : journeys) {
                var manifest = journey.manifest; var receipt = CitySupplyCoordinator.receipt(manifest); var evidence = diskFood.citySupplyEvidence(manifest);
                if (journey.readySaved < 0 && evidence == CitySupplyRecovery.Source.READY) {
                    check(journey.arrived >= 0 && now >= journey.arrived && manifest.equals(food.readyCitySupply(manifest.shipmentId())),
                            "Second cargo becomes durably READY only after observed actual arrival and the original travel timer");
                    journey.readySaved = now;
                }
                if (journey.receivedSaved < 0 && receipt.equals(city.business(shop.id()).lastFoodIntake())) {
                    // These are first-observed ticks. Native autosave can make
                    // durable READY and receipt first visible in one observation.
                    check(journey.readySaved >= 0 && now >= journey.readySaved && journey.arrived >= 0
                                    && receipt.equals(diskCity.business(shop.id()).lastFoodIntake()) && evidence == CitySupplyRecovery.Source.READY,
                            "Second receiver stock/debit/receipt follows exact primary READY evidence and actual arrival");
                    journey.receivedSaved = now;
                }
                if (journey.paidSaved < 0 && manifest.equals(food.latestCitySupplyAcknowledgement(shop.id()))) {
                    check(bodyLoaded && journey.receivedSaved >= 0 && now > journey.receivedSaved
                                    && receipt.equals(diskCity.business(shop.id()).lastFoodIntake()) && evidence == CitySupplyRecovery.Source.RETIRED
                                    && food.pendingCitySupply(shop.id()) == null,
                            "Each automatic source ACK must retire and save the original cargo after its exact saved receiver receipt");
                    journey.paidSaved = now;
                    if (journey == journeys.getFirst()) originalAckCount++; else secondAckCount++;
                    check(originalAckCount == 1 && secondAckCount <= 1 && food.completedDeliveries() == originalAckCount + secondAckCount,
                            "The first invoice is acknowledged once, followed by at most one second acknowledgement");
                }
            }
        }

        void finish() throws Exception {
            var food = foodOwner.economy(); var last = journeys.getLast();
            assertCheckpointForcedChunks();
            check(mode.equals("resume") && bodyLoaded && originalAckCount == 1 && secondAckCount == 1 && food.completedDeliveries() == 2
                            && food.pendingCitySupply(shop.id()) == null && food.shipments().isEmpty()
                            && sourceStock(food) == 0 && receiverStock(city) == 32
                            && food.totalMoney() == initialFoodMoney + 64 && city.totalGold() == initialCityMoney - 64
                            && journeys.stream().allMatch(journey -> journey.returned >= 0) && walked > 24,
                    "Independent-process recovery completes the original invoice, two real returns and exactly one subsequent original delivery");
            server.saveEverything(true, true, true); IOUtilities.waitUntilIOWorkerComplete(); forceCheckpoint();
            var diskFood = FoodSavedData.readPrimary(foodPath.getParent(), level.registryAccess()).orElseThrow().economy();
            var diskCity = SocietyServicesStorage.readPrimaryCity(cityPath).orElseThrow();
            check(diskFood.completedDeliveries() == 2 && sourceStock(diskFood) == 0 && receiverStock(diskCity) == 32
                            && diskFood.totalMoney() == initialFoodMoney + 64 && diskCity.totalGold() == initialCityMoney - 64
                            && diskFood.pendingCitySupply(shop.id()) == null && last.manifest.equals(diskFood.latestCitySupplyAcknowledgement(shop.id()))
                            && CitySupplyCoordinator.receipt(last.manifest).equals(diskCity.business(shop.id()).lastFoodIntake()),
                    "Actual final native primaries retain the complete stock and monetary conservation proof");
            var result = new CompoundTag(); result.putString("run", run); result.putString("cut", CUT); result.putString("source_sha", sourceSha);
            result.put("food", read(foodPath).getCompound("data")); result.put("society", read(cityPath).getCompound("data"));
            result.put("body", body.saveWithoutId(new CompoundTag())); result.putLong("finished_tick", level.getGameTime());
            writeNbt(directory.resolve("result.nbt"), result);
            report.put("status", "passed"); report.put("outcome", "original_ack_return_and_second_delivery_exactly_once");
            report.put("manifest", manifestJson(journeys.getFirst().manifest)); report.put("second_manifest", manifestJson(last.manifest));
            report.put("original_ack_observed", true); report.put("original_ack_count", originalAckCount); report.put("second_ack_count", secondAckCount);
            report.put("original_driver_preserved", level.getEntity(driver) == body); report.put("actual_return_observed", true);
            report.put("second_delivery_observed", true); report.put("finished_tick", level.getGameTime());
            report.put("observed_resume_ticks", level.getGameTime() - began); report.put("no_replay_ticks", level.getGameTime() - last.paidSaved);
            motion.finish(); walked = motion.walked;
            report.put("walked_distance_after_restart", walked); report.put("checkpoint_tick_semantics", "first_observed_world_ticks_not_write_timestamps");
            report.put("motion_observation_started_tick", motion.loadedTick); report.put("motion_observation_finished_tick", motion.lastTick);
            report.put("motion_observed_ticks", motion.observedTicks); report.put("max_observed_tick_displacement", motion.maxTickDisplacement);
            report.put("motion_server_post_samples", motion.serverPostSamples);
            report.put("movement_observation_policy", "disk_join_each_server_post_and_helper_observation");
            report.put("journeys", journeys.stream().map(Journey::json).toList());
            report.put("verified_pre_shutdown_owner_sha256", ownerHashes()); report.put("result_nbt_sha256", sha(directory.resolve("result.nbt")));
            report.put("disposable_world_retained", true); accountingReport(0);
            finished = true; writeReport(); helper.succeed();
        }

        void runnerCompleted() throws Exception {
            check(level.getForcedChunks().isEmpty(), "The native successful batch must perform its ordinary vanilla forced-chunk cleanup");
            report.put("runner_forced_chunks_cleared", true);
            report.put("forced_chunk_cleanup_policy", "native_gametest_batch_completion_clears_vanilla_forced_only");
            writeReport();
        }

        void assertCheckpointForcedChunks() {
            var baseline = fixture.getLongArray("baseline_forced_chunks"); var scene = fixture.getLongArray("scene_forced_chunks");
            var owned = fixture.getLongArray("owned_forced_chunks"); var all = fixture.getLongArray("forced_chunks");
            var union = new TreeSet<Long>(); Arrays.stream(baseline).forEach(union::add); Arrays.stream(scene).forEach(union::add);
            check(scene.length > 0 && Arrays.equals(baseline, Arrays.stream(baseline).distinct().sorted().toArray())
                            && Arrays.equals(scene, Arrays.stream(scene).distinct().sorted().toArray())
                            && Arrays.equals(owned, Arrays.stream(scene).filter(chunk -> Arrays.binarySearch(baseline, chunk) < 0).toArray())
                            && Arrays.equals(all, union.stream().mapToLong(Long::longValue).toArray())
                            && level.getForcedChunks().size() == all.length && Arrays.stream(all).allMatch(level.getForcedChunks()::contains),
                    "The exact original baseline plus only the owned missing scene tickets must survive until native batch completion");
        }

        void verifyInterruptedFiles() throws Exception {
            var prior = JsonParser.parseString(Files.readString(directory.resolve("fault-result.json"))).getAsJsonObject();
            check(prior.get("run").getAsString().equals(run) && prior.get("cut").getAsString().equals(CUT)
                            && prior.get("source_sha").getAsString().equals(sourceSha)
                            && prior.get("status").getAsString().equals("interrupted_at_verified_barrier")
                            && prior.get("fault_nbt_sha256").getAsString().equals(sha(directory.resolve("fault.nbt"))),
                    "The exact first process interruption report and NBT must be retained");
            var hashes = fault.getCompound("world_files");
            check(!hashes.isEmpty() && hashes.getAllKeys().equals(prior.getAsJsonObject("fault_owner_sha256").keySet()),
                    "Every original checkpoint path is retained in both independent fault witnesses");
            for (String relative : hashes.getAllKeys()) {
                String expected = hashes.getString(relative);
                check(expected.matches("[a-f0-9]{64}") && expected.equals(prior.getAsJsonObject("fault_owner_sha256").get(relative).getAsString()),
                        "Every exact original checkpoint checksum agrees across retained fault witnesses");
                var path = worldFile(relative);
                var retainedRoot = directory.resolve("interrupted-native-files");
                var retained = retainedRoot.resolve(relative).normalize();
                check(retained.startsWith(retainedRoot) && Files.isRegularFile(retained, LinkOption.NOFOLLOW_LINKS)
                                && sha(retained).equals(expected), "The host retained exact original native checkpoint bytes: " + relative);
                if (!relative.equals("level.dat")) check(sha(path).equals(expected), "Dedicated startup changed an original checkpoint before recovery: " + relative);
                checkpointPaths.add(relative);
            }
            check(checkpointPaths.contains("level.dat") && checkpointPaths.stream().anyMatch(path -> path.startsWith("region/"))
                            && checkpointPaths.stream().anyMatch(path -> path.startsWith("entities/")),
                    "The native level, original scene regions and original entity checkpoint must all be retained");
        }

        void verifyStartupLevelData() throws Exception {
            var originalPath = directory.resolve("interrupted-native-files/level.dat"); var loadedPath = world.resolve("level.dat");
            var original = read(originalPath); var loaded = read(loadedPath);
            var originalData = original.getCompound("Data"); var loadedData = loaded.getCompound("Data");
            check(originalData.getLong("Time") == fault.getLong("cut_time") && loadedData.getLong("Time") == bootTime
                            && originalData.contains("LastPlayed", Tag.TAG_LONG) && loadedData.contains("LastPlayed", Tag.TAG_LONG),
                    "Both actual native level.dat files retain the saved interruption clock and last-played field");
            long oldLastPlayed = originalData.getLong("LastPlayed"), newLastPlayed = loadedData.getLong("LastPlayed");
            check(oldLastPlayed > 0 && newLastPlayed >= oldLastPlayed, "Native startup may advance only its last-played timestamp");
            originalData.remove("LastPlayed"); loadedData.remove("LastPlayed");
            check(original.equals(loaded), "Dedicated startup preserves every original level.dat field except Data.LastPlayed");
            var retained = directory.resolve("startup-level.nbt"); Files.copy(loadedPath, retained); force(retained);
            check(sha(retained).equals(sha(loadedPath)), "Retain exact post-startup level.dat bytes");
            report.put("level_dat_startup", Map.of("original_sha256", sha(originalPath), "loaded_sha256", sha(loadedPath),
                    "original_last_played", oldLastPlayed, "loaded_last_played", newLastPlayed, "native_data_unchanged", true));
        }

        void resolveOwnerPaths() {
            foodPath = ownerFile(FoodSavedData.NAME); cityPath = ownerFile(societyName());
            check(foodPath.getParent().equals(world.resolve("data")), "Native pickup and settlement must read the actual same Food primary");
            var cache = ((WorkshopDataStorageAccessor) (Object) level.getDataStorage()).huntersgates$cachedData();
            check(cache.get(FoodSavedData.NAME) == foodOwner && cache.get(InfrastructureSavedData.NAME) == infrastructureOwner,
                    "The loaded Food and infrastructure owners retain their actual native DataStorage identities");
            ownerPaths.put("food", relative(foodPath)); ownerPaths.put("society", relative(cityPath));
            ownerPaths.put("infrastructure", relative(ownerFile(InfrastructureSavedData.NAME)));
            ownerPaths.put("modern_policy", relative(ownerFile(ModernWorldSavedData.NAME))); ownerPaths.put("forced_chunks", relative(ownerFile("chunks")));
            if (mode.equals("resume")) check(checkpointPaths.containsAll(ownerPaths.values()),
                    "The exact interrupted file set must include all actual Food, Society, infrastructure, policy and forced-chunk owners");
        }

        String societyName() {
            var names = ((WorkshopDataStorageAccessor) (Object) level.getDataStorage()).huntersgates$cachedData().entrySet().stream()
                    .filter(entry -> entry.getValue() == societyOwner).map(Map.Entry::getKey).toList();
            check(names.size() == 1, "Exactly one actual native Society storage path owns this receiver"); return names.getFirst();
        }
        Path ownerFile(String name) {
            return ((WorkshopDataStorageAccessor) (Object) level.getDataStorage()).huntersgates$dataFile(name).toPath().toAbsolutePath().normalize();
        }
        String relative(Path path) {
            check(path.startsWith(world) && !path.equals(world), "Checkpoint owner paths cannot escape the disposable native-world");
            return world.relativize(path).toString().replace('\\', '/');
        }
        Path worldFile(String relative) {
            var path = world.resolve(relative).normalize();
            check(!Path.of(relative).isAbsolute() && !relative.contains("..") && !relative.contains("\\")
                            && path.startsWith(world) && Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS),
                    "Every original checkpoint must be a real bounded native-world file: " + relative);
            return path;
        }
        Map<String, String> ownerHashes() throws Exception {
            var result = new LinkedHashMap<String, String>();
            for (String relative : checkpointPaths) result.put(relative, sha(worldFile(relative)));
            return result;
        }
        void forceCheckpoint() throws Exception {
            for (String relative : checkpointPaths) force(worldFile(relative));
        }
        int sourceStock(FoodEconomy food) { return food.business(source.id()).stock().getOrDefault(BREAD, 0); }
        int receiverStock(CityLifeState receiver) { return receiver.business(shop.id()).stock().getOrDefault(CityLifeState.Good.BREAD, 0); }
        Vec3 savedBodyPosition() {
            var saved = fault.getCompound("body"); var coordinates = saved.getList("Pos", Tag.TAG_DOUBLE);
            check(saved.hasUUID("UUID") && saved.getUUID("UUID").equals(driver) && coordinates.size() == 3,
                    "The original native entity checkpoint owns the exact driver UUID and position");
            return new Vec3(coordinates.getDouble(0), coordinates.getDouble(1), coordinates.getDouble(2));
        }

        void identityReport() {
            report.put("owner_paths", ownerPaths); report.put("original_driver_uuid", driver.toString());
            report.put("source_business", source.id()); report.put("receiver_business", shop.id());
            report.put("source_counter", blockPosition(source.counter())); report.put("source_dock", blockPosition(source.loadingDock()));
            report.put("receiver_entrance", blockPosition(shop.entrance()));
            report.put("district_fingerprint", fixture.getString("district_fingerprint"));
            report.put("infrastructure_fingerprint", infrastructureOwner.plan().fingerprint());
            report.put("baseline_forced_chunks", fixture.getLongArray("baseline_forced_chunks"));
            report.put("scene_forced_chunks", fixture.getLongArray("scene_forced_chunks"));
            report.put("owned_forced_chunks", fixture.getLongArray("owned_forced_chunks"));
            report.put("checkpoint_forced_chunks", fixture.getLongArray("forced_chunks"));
        }
        void accountingReport(long inFlight) {
            var food = foodOwner.economy();
            report.put("source_initial", 16); report.put("source_final", sourceStock(food));
            report.put("receiver_initial", 16); report.put("receiver_final", receiverStock(city));
            report.put("food_initial", initialFoodMoney); report.put("food_final", food.totalMoney());
            report.put("city_initial", initialCityMoney); report.put("city_final", city.totalGold()); report.put("in_flight_payment", inFlight);
            report.put("money_initial", initialFoodMoney + initialCityMoney); report.put("money_final", food.totalMoney() + city.totalGold() + inFlight);
            report.put("completed_deliveries", food.completedDeliveries()); report.put("receiver_external_outflow", city.externalOutflow());
            report.put("source_balance_initial", fixture.getLong("source_balance_initial")); report.put("source_balance_final", food.business(source.id()).balance());
            report.put("driver_balance_initial", fixture.getLong("driver_balance_initial")); report.put("driver_balance_final", food.balance(driver));
            report.put("receiver_balance_initial", fixture.getLong("receiver_balance_initial")); report.put("receiver_balance_final", city.business(shop.id()).cash());
        }
        Map<String, Object> policyObservation(ModernWorldSavedData policy) {
            var tag = policy.save(new CompoundTag(), level.registryAccess());
            return Map.of("schema", tag.getInt("schema"), "policy", tag.getString("policy"), "enabled", policy.enabled(), "healthy", policy.healthy(),
                    "cities", tag.getString("cities"), "roads", tag.getString("roads"), "facilities", tag.getString("facilities"),
                    "construction", tag.getString("construction"), "rail", tag.getString("rail"));
        }
        void writeReport() throws Exception {
            report.put("reported_at", Instant.now().toString());
            var path = directory.resolve(mode + "-result.json");
            Files.writeString(path, new GsonBuilder().setPrettyPrinting().create().toJson(report) + "\n"); force(path);
        }
        void fail(Throwable failure) {
            if (failure == null) failure = new AssertionError("Unknown city-food restart failure");
            failure.printStackTrace(); report.put("status", "failed"); report.put("failure", failure.toString());
            report.put("failure_tick", level.getGameTime());
            if (driver != null) {
                report.put("failure_motion_observation", CityFoodRestartServer.motionDiagnostic(driver));
                var actualBody = level.getEntity(driver);
                if (actualBody != null) report.put("failure_body_position", position(actualBody.position()));
            }
            try { writeReport(); } catch (Exception error) { failure.addSuppressed(error); }
            Runtime.getRuntime().halt(74);
        }
    }

    private static String regionFile(ChunkPos chunk) { return "r." + chunk.getRegionX() + "." + chunk.getRegionZ() + ".mca"; }
    private static Map<String, Object> manifestJson(FoodEconomy.CitySupplyManifest manifest) {
        var value = new LinkedHashMap<String, Object>(); value.put("shipment_id", manifest.shipmentId()); value.put("sequence", manifest.sequence());
        value.put("source", manifest.source()); value.put("destination", manifest.destination()); value.put("commodity", manifest.commodity());
        value.put("quantity", manifest.quantity()); value.put("payment", manifest.payment()); return value;
    }
    private static CompoundTag manifestTag(FoodEconomy.CitySupplyManifest manifest) {
        var tag = new CompoundTag(); tag.putLong("sequence", manifest.sequence()); tag.putString("source", manifest.source());
        tag.putString("destination", manifest.destination()); tag.putString("commodity", manifest.commodity()); tag.putInt("quantity", manifest.quantity());
        tag.putLong("payment", manifest.payment()); tag.putString("dimension", manifest.position().dimension());
        tag.putInt("x", manifest.position().x()); tag.putInt("y", manifest.position().y()); tag.putInt("z", manifest.position().z()); return tag;
    }
    private static FoodEconomy.CitySupplyManifest readManifest(CompoundTag tag) {
        return new FoodEconomy.CitySupplyManifest(tag.getLong("sequence"), tag.getString("source"), tag.getString("destination"),
                tag.getString("commodity"), tag.getInt("quantity"), tag.getLong("payment"),
                new FoodEconomy.Position(tag.getString("dimension"), tag.getInt("x"), tag.getInt("y"), tag.getInt("z")));
    }
    private static Map<String, Integer> blockPosition(BlockPos pos) { return Map.of("x", pos.getX(), "y", pos.getY(), "z", pos.getZ()); }
    private static Map<String, Double> position(Vec3 pos) { return Map.of("x", pos.x, "y", pos.y, "z", pos.z); }
    private static CompoundTag read(Path path) throws Exception {
        check(Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS) && Files.size(path) <= NBT_BUDGET, "Readable bounded native checkpoint required: " + path);
        return NbtIo.readCompressed(path, NbtAccounter.create(NBT_BUDGET));
    }
    private static void writeNbt(Path path, CompoundTag tag) throws Exception { NbtIo.writeCompressed(tag, path); force(path); }
    private static void force(Path path) throws Exception { try (var channel = FileChannel.open(path, StandardOpenOption.WRITE)) { channel.force(true); } }
    private static String sha(Path path) throws Exception {
        var digest = MessageDigest.getInstance("SHA-256");
        try (var input = Files.newInputStream(path)) { byte[] block = new byte[128 * 1024]; int size; while ((size = input.read(block)) >= 0) digest.update(block, 0, size); }
        return HexFormat.of().formatHex(digest.digest());
    }
    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); }
}
