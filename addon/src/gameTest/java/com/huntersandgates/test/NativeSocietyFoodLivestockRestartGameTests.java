package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.huntersandgates.food.FoodLivestockCustody;
import com.huntersandgates.food.FoodRuntime;
import com.huntersandgates.food.FoodSavedData;
import com.huntersandgates.food.FoodSettings;
import com.huntersandgates.food.economy.FoodCatalog;
import com.huntersandgates.food.economy.FoodEconomy;
import com.huntersandgates.food.world.FoodDistrictBuilder;
import com.huntersandgates.food.world.FoodDistrictPlan;
import com.huntersandgates.food.world.FoodProductionSites;
import com.huntersandgates.integration.NativeEntityRegistration;
import com.huntersandgates.integration.PrimarySavedDataCheckpoint;
import com.huntersandgates.mixin.NativeEntitySectionsAccessor;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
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
import net.minecraft.server.level.TicketType;
import net.minecraft.server.players.ServerOpListEntry;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.entity.ChunkEntities;
import net.minecraft.world.level.entity.EntityPersistentStorage;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.IOUtilities;
import net.neoforged.neoforge.event.EventHooks;

/**
 * An actual two-process custody cut. The first process completes the original
 * full native checkpoint, then retires one original cow through the paid job's
 * Food-only checkpoint and exits before output or another entity save. The
 * second normal loader reads those untouched files and observes the real stale
 * disk join. No copied owner, body, section or region is promoted into the world.
 * This is a completed-primary/pre-entity-save cut, not a mid-write or power-loss
 * guarantee. Domain scheduler visits isolate custody; they do not qualify live
 * worker attendance, animal navigation or regional freight.
 */
public final class NativeSocietyFoodLivestockRestartGameTests {
    private static final String CUT = "retired_food_before_entity_save";
    private static final String FOOD_PATH = "data/" + FoodSavedData.NAME + ".dat";
    private static final TicketType<UUID> TICKET = TicketType.create("hg_food_livestock_restart", UUID::compareTo);
    private static Scenario active;
    private NativeSocietyFoodLivestockRestartGameTests() {}

    public static void start(MinecraftServer server) throws Exception {
        check(active == null && server.isDedicatedServer() && !(server instanceof GameTestServer),
                "A distinct normal dedicated server must load the original level.dat");
        active = new Scenario(server);
        server.tickRateManager().setTickRate(100F);
        var test = new TestFunction("food_livestock_restart", "huntersgates:food_livestock_restart_" + active.stage,
                "huntersgates:empty", NativeFixtureReadiness.SETUP_TICK_BACKSTOP + 200, 0, true, active::run);
        var runner = GameTestRunner.Builder.fromBatches(GameTestBatchFactory.fromTestFunction(List.of(test), server.overworld()),
                server.overworld()).newStructureSpawner(new StructureGridSpawner(new BlockPos(0, 80, 0), 1, false)).build();
        runner.start();
        for (var info : runner.getTestInfos()) info.addListener(new GameTestListener() {
            @Override public void testStructureLoaded(GameTestInfo test) {}
            @Override public void testPassed(GameTestInfo test, GameTestRunner owner) {
                try {
                    check(active.stage.equals("resume") && active.finished, "Only verified cold recovery may complete this test");
                    active.runnerCompleted(); GlobalTestReporter.finish(); server.halt(false);
                } catch (Throwable failure) { active.fail(failure); }
            }
            @Override public void testFailed(GameTestInfo test, GameTestRunner owner) { active.fail(test.getError()); }
            @Override public void testAddedForRerun(GameTestInfo old, GameTestInfo next, GameTestRunner owner) {
                active.fail(new AssertionError("A process-boundary witness cannot rerun its fixture"));
            }
        });
    }

    public static void stopped(MinecraftServer server) throws Exception {
        if (active != null && active.server == server) active.stopped();
    }

    private static final class Scenario {
        final MinecraftServer server;
        final ServerLevel level;
        final Path directory, world, foodPath;
        final String stage, run, source;
        final UUID ticket = UUID.randomUUID();
        final FoodSavedData owner;
        final PersistentEntitySectionManager<Entity> entities;
        final Map<String, Object> report = new LinkedHashMap<>();
        final TreeSet<String> checkpointPaths = new TreeSet<>();
        final List<ChunkPos> chunks = new ArrayList<>();
        final long bootTime;
        final String processStarted;
        GameTestHelper helper;
        BlockPos origin;
        FoodSavedData.District district;
        FoodDistrictPlan.Site livestock, fishery;
        EntityPersistentStorage<Entity> storage;
        CompletableFuture<ChunkEntities<Entity>> oldSection;
        CompoundTag fixture, beforeFood, cutFood, savedCow;
        Map<String, String> fullHashes, cutHashes;
        Set<UUID> initialLand, initialFish;
        Mob cow;
        UUID retired;
        ChunkPos oldChunk, movedChunk;
        FoodCatalog.Recipe harvest;
        long readyAt, initialMoney, checkpointTime;
        long[] baselineForced;
        int loadedAtReady;
        boolean constructed, requested, finished, released;

        Scenario(MinecraftServer server) throws Exception {
            this.server = server; level = server.overworld(); bootTime = level.getGameTime();
            directory = FMLPaths.GAMEDIR.get().toAbsolutePath().normalize();
            world = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize(); foodPath = world.resolve(FOOD_PATH);
            stage = System.getProperty("huntersgates.foodLivestockRestartStage", "");
            run = System.getProperty("huntersgates.foodLivestockRestartRun", "");
            source = System.getProperty("huntersgates.roadHandlingSource", "");
            check(Set.of("fault", "resume").contains(stage) && CUT.equals(System.getProperty("huntersgates.foodLivestockRestartCut"))
                            && UUID.fromString(run).toString().equals(run) && source.matches("[a-f0-9]{40}"),
                    "The host must bind the exact stage, cut, run and committed source");
            var marker = directory.resolve("food-livestock-restart-run.marker");
            check(Files.isRegularFile(marker, LinkOption.NOFOLLOW_LINKS) && Files.readString(marker).trim().equals(run)
                            && world.equals(directory.resolve("native-world")) && !Files.isSymbolicLink(world) && !level.noSave(),
                    "Only the marked disposable original native-world is in scope");
            owner = FoodRuntime.existingData(server);
            check(owner != null && owner.healthy() && FoodSavedData.readExisting(level.getDataStorage(), world.resolve("data")) == owner,
                    "The normal server startup must already publish the original healthy Food owner");
            entities = ((NativeEntitySectionsAccessor) level).huntersgates$nativeEntitySections();
            processStarted = ProcessHandle.current().info().startInstant().orElseThrow().toString();
            report.put("schema", 1); report.put("scenario", "prospective_livestock_original_owner_restart");
            report.put("scope", "optional_food_absent_custody_component"); report.put("cut", CUT); report.put("stage", stage);
            report.put("run", run); report.put("source_sha", source); report.put("pid", ProcessHandle.current().pid());
            report.put("process_started", processStarted); report.put("started", Instant.now().toString());
            report.put("world", world.toString()); report.put("native_seed", level.getSeed()); report.put("boot_time", bootTime);
            report.put("food_path", FOOD_PATH); report.put("native_tick_rate", 100);
            report.put("clock_scope", "bounded_original_domain_scheduler_visits_without_world_clock_assignment");
            report.put("entity_motion_scope", "explicit_same_site_cross_chunk_move_without_navigation_claim");
            check(!Files.exists(directory.resolve("livestock-" + stage + "-result.json")), "Never overwrite an earlier stage receipt");
            if (stage.equals("fault")) {
                check(!owner.settings().enabled() && owner.districts().isEmpty() && owner.livestockRosters().isEmpty()
                                && !Files.exists(directory.resolve("livestock-fixture.nbt"))
                                && !Files.exists(directory.resolve("livestock-before-food.dat")) && !Files.exists(directory.resolve("livestock-cut-food.dat"))
                                && !Files.exists(directory.resolve("livestock-before-level.dat")) && !Files.exists(directory.resolve("livestock-startup-level.nbt")),
                        "The first process requires a genuinely unused disabled original Food owner");
                origin = new BlockPos(4096, 192, 4096); baselineForced = forced();
                check(baselineForced.length == 0, "The fresh disposable fixture starts without saved forced chunks");
            } else loadOriginal();
        }

        void run(GameTestHelper helper) {
            this.helper = helper;
            try {
                // This fixture controls native custody, not ecological spawning.
                if (stage.equals("fault")) level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
                requestChunks();
                NativeFixtureReadiness.run(helper, "food_livestock_restart_" + stage, this::prepared, 200,
                        () -> { try { if (stage.equals("fault")) interruptAfterRetirement(); else verifyResume(); }
                                catch (Throwable failure) { fail(failure); } },
                        this::releaseTickets, this::diagnostic);
            } catch (Throwable failure) { fail(failure); }
        }

        void requestChunks() {
            check(!requested, "Each process requests its one declared scene once"); requested = true;
            for (var chunk : sceneChunks()) {
                chunks.add(chunk); level.getChunkSource().addRegionTicket(TICKET, chunk, 2, ticket, true);
            }
            check(chunks.size() == 56 && Set.copyOf(chunks).size() == 56, "Exactly 56 explicit chunks cover the unrotated complete original plan");
            if (stage.equals("resume")) check(Arrays.equals(fixture.getLongArray("requested_chunks"), chunks.stream().mapToLong(ChunkPos::toLong).toArray()),
                    "The second process requests exactly the first process's declared original footprint");
            report.put("explicit_chunk_count", chunks.size()); report.put("requested_chunks", chunks.stream().map(NativeSocietyFoodLivestockRestartGameTests::chunk).toList());
        }

        List<ChunkPos> sceneChunks() {
            var declared = new ArrayList<ChunkPos>();
            for (int x = Math.floorDiv(origin.getX() - 3, 16); x <= Math.floorDiv(origin.getX() + 88, 16); x++)
                for (int z = Math.floorDiv(origin.getZ() - 5, 16); z <= Math.floorDiv(origin.getZ() + 108, 16); z++) declared.add(new ChunkPos(x, z));
            return List.copyOf(declared);
        }

        boolean prepared() {
            if (chunks.stream().anyMatch(c -> level.getChunkSource().getChunkNow(c.x, c.z) == null)
                    || !NativeFixtureReadiness.ready(level, chunks.stream().map(ChunkPos::toLong).toList(), origin.getY() + 1)) return false;
            try {
                if (stage.equals("resume")) {
                    check(FoodLivestockCustody.canObserve(level, owner, livestock) && FoodLivestockCustody.canObserve(level, owner, fishery),
                            "The original owner and all native entity sections are ready before the recovered census");
                    loadedAtReady = level.getChunkSource().getLoadedChunksCount(); return true;
                }
                if (!constructed) prepareOriginal();
                if (!oldSection.isDone()) return false;
                var section = oldSection.join(); check(section.getPos().equals(oldChunk), "The native old-section read belongs to the saved cow's original chunk");
                var bodies = section.getEntities().toList(); var old = bodies.stream().filter(body -> body.getUUID().equals(retired)).findFirst().orElseThrow();
                savedCow = new CompoundTag(); check(old != cow && old.save(savedCow) && old.chunkPosition().equals(oldChunk)
                                && FoodLivestockCustody.isStock(old) && NativeEntityRegistration.contains(level, cow),
                        "Read-only native storage supplies the actual saved old cow without replacing the live body");
                bodies.forEach(Entity::discard);
                loadedAtReady = level.getChunkSource().getLoadedChunksCount(); return true;
            } catch (Exception failure) { throw new IllegalStateException("Original livestock restart preparation failed", failure); }
        }

        void prepareOriginal() throws Exception {
            district = commission("restart_" + run.substring(0, 8)); selectSites(district.id);
            check(district.commissioned && FoodProductionSites.population(level, owner, livestock) == 8
                            && FoodProductionSites.population(level, owner, fishery) == 16,
                    "Only the normal original eight land animals and sixteen fish are founded");
            initialLand = members(livestock); initialFish = members(fishery);
            var animals = FoodProductionSites.animals(level, owner, livestock);
            check(animals.stream().filter(Cow.class::isInstance).count() == 3 && animals.stream().filter(Chicken.class::isInstance).count() == 3,
                    "The exact original grant contains three cows, three chickens and two pigs");
            for (var site : List.of(livestock, fishery)) FoodProductionSites.animals(level, owner, site).forEach(body -> body.setNoAi(true));
            cow = animals.stream().filter(Cow.class::isInstance).findFirst().orElseThrow(); retired = cow.getUUID(); oldChunk = cow.chunkPosition();
            harvest = recipe(); initialMoney = owner.economy().totalMoney();
            for (var entry : Map.copyOf(owner.economy().business(livestock.id()).stock()).entrySet())
                check(owner.economy().exportStock(livestock.id(), entry.getKey(), entry.getValue()), "The selector withdraws only actual finite commissioning inputs");
            var gate = new JobGate(); advance(owner.economy().now() + 100, gate);
            readyAt = owner.economy().productionReservationReadyAt(livestock.id(), harvest);
            check(readyAt >= 0, "The original canonical scheduler reserves the harvest without a fabricated job");
            advance(readyAt, gate);
            check(owner.economy().hasProductionReservation(livestock.id(), harvest) && owner.economy().totalMoney() == initialMoney
                            && owner.economy().business(livestock.id()).balance() < 3000 && gate.attempts == 0,
                    "The ready original reservation has its paid rancher before native consumption");
            owner.settings(new FoodSettings(false, owner.settings().hunger()));
            var field = PersistentEntitySectionManager.class.getDeclaredField("permanentStorage"); field.setAccessible(true);
            @SuppressWarnings("unchecked") var original = (EntityPersistentStorage<Entity>) field.get(entities); storage = original;
            // Complete native checkpoint while the exact cow is still alive in
            // its old section. No synthetic entity/owner file is written back.
            server.saveEverything(true, true, true); IOUtilities.waitUntilIOWorkerComplete(); storage.flush(true);
            beforeFood = rawPrimary(); check(beforeFood.getInt("schema") == 3 && primary().healthy()
                            && beforeFood.equals(owner.save(new CompoundTag(), level.registryAccess())),
                    "The completed full checkpoint contains the exact original schema-three owner");
            checkpointTime = read(world.resolve("level.dat")).getCompound("Data").getLong("Time");
            check(checkpointTime == level.getGameTime(), "The completed native checkpoint saves the actual world clock");
            collectCheckpointPaths(); for (var path : checkpointPaths) force(worldFile(path)); fullHashes = hashes();
            check(checkpointPaths.contains(entityRegion(oldChunk)), "The real original cow entity region was saved before the cut");
            Files.copy(foodPath, directory.resolve("livestock-before-food.dat")); force(directory.resolve("livestock-before-food.dat"));
            Files.copy(world.resolve("level.dat"), directory.resolve("livestock-before-level.dat")); force(directory.resolve("livestock-before-level.dat"));
            oldSection = storage.loadEntities(oldChunk); constructed = true;
            com.mojang.logging.LogUtils.getLogger().info("HG_FOOD_LIVESTOCK_RESTART_CHECKPOINT district={} cow={} old_chunk={} chunks={}", district.id, retired, oldChunk, chunks.size());
        }

        void interruptAfterRetirement() throws Exception {
            check(!finished && savedCow != null, "The original completed section must be witnessed before the sole cut");
            owner.settings(new FoodSettings(true, owner.settings().hunger()));
            cow.setPos(Vec3.atBottomCenterOf(livestock.floorOrigin().offset(1, 1, 3))); movedChunk = cow.chunkPosition();
            check(!movedChunk.equals(oldChunk) && chunks.contains(movedChunk) && livestock.contains(cow.blockPosition())
                            && level.noCollision(cow) && NativeEntityRegistration.contains(level, cow),
                    "The same actual cow crosses a loaded chunk boundary inside its unchanged premises");
            var gate = new JobGate(); gate.commit = true; gate.afterSuccess = () -> {
                try { cut(gate); } catch (Exception failure) { throw new IllegalStateException(failure); }
            };
            advance(owner.economy().now() + 100, gate);
            throw new AssertionError("The real native retirement did not reach the pre-output cut");
        }

        void cut(JobGate gate) throws Exception {
            cutFood = rawPrimary(); var saved = primary();
            check(gate.attempts == 1 && gate.successes == 1 && cow.isRemoved() && !NativeEntityRegistration.contains(level, cow)
                            && saved.livestockRoster(livestock.id()).members().keySet().equals(members(livestock))
                            && members(livestock).size() == 7 && !members(livestock).contains(retired)
                            && saved.economy().productionReservationReadyAt(livestock.id(), harvest) == readyAt
                            && owner.economy().productionReservationReadyAt(livestock.id(), harvest) == readyAt
                            && stock(saved, "minecraft:beef") == 0 && stock(saved, "minecraft:leather") == 0
                            && stock(owner, "minecraft:beef") == 0 && stock(owner, "minecraft:leather") == 0
                            && cutFood.equals(owner.save(new CompoundTag(), level.registryAccess())),
                    "The original Food primary retires the actual cow before the original pending job can credit output");
            check(FoodProductionSites.animals(level, owner, livestock).stream().filter(Cow.class::isInstance).count() == 2
                            && FoodProductionSites.population(level, owner, livestock) == 7 && FoodProductionSites.population(level, owner, fishery) == 16,
                    "The original live breeding floor and fish grant survive the one native retirement");
            cutHashes = hashes();
            check(cutHashes.keySet().equals(fullHashes.keySet()) && !cutHashes.get(FOOD_PATH).equals(fullHashes.get(FOOD_PATH))
                            && cutHashes.entrySet().stream().filter(entry -> !entry.getKey().equals(FOOD_PATH))
                            .allMatch(entry -> entry.getValue().equals(fullHashes.get(entry.getKey()))),
                    "Only the original Food primary changed after the full checkpoint; native entity and block files stayed untouched");
            check(level.getChunkSource().getLoadedChunksCount() == loadedAtReady, "The cut requests no additional native chunks");
            Files.copy(foodPath, directory.resolve("livestock-cut-food.dat")); force(directory.resolve("livestock-cut-food.dat"));
            fixture = new CompoundTag(); fixture.putString("run", run); fixture.putString("source_sha", source); fixture.putString("cut", CUT);
            fixture.putLong("pid", ProcessHandle.current().pid()); fixture.putString("process_started", processStarted);
            fixture.putString("world", world.toString()); fixture.putLong("native_seed", level.getSeed());
            fixture.putIntArray("origin", coordinates(origin)); fixture.putString("district", district.id); fixture.putString("fingerprint", district.fingerprint);
            fixture.putUUID("retired_uuid", retired); fixture.putIntArray("old_chunk", new int[]{oldChunk.x, oldChunk.z});
            fixture.putIntArray("moved_chunk", new int[]{movedChunk.x, movedChunk.z}); fixture.put("saved_cow", savedCow.copy());
            fixture.putLongArray("requested_chunks", chunks.stream().mapToLong(ChunkPos::toLong).toArray());
            fixture.putLongArray("baseline_forced_chunks", baselineForced); fixture.putLongArray("checkpoint_forced_chunks", forced());
            fixture.putLong("checkpoint_time", checkpointTime); fixture.putLong("cut_tick", level.getGameTime());
            fixture.putLong("ready_at", readyAt); fixture.putLong("total_money", initialMoney);
            fixture.put("before_food", beforeFood.copy()); fixture.put("cut_food", cutFood.copy());
            fixture.put("full_checkpoint_hashes", hashTag(fullHashes)); fixture.put("cut_hashes", hashTag(cutHashes));
            writeNbt(directory.resolve("livestock-fixture.nbt"), fixture);
            identityReport(); accountingReport(); witnessHashes();
            report.put("status", "cut_ready"); report.put("passed", false); report.put("intended_exit", 73);
            report.put("full_checkpoint_hashes", fullHashes); report.put("cut_hashes", cutHashes);
            report.put("full_checkpoint_tick", checkpointTime); report.put("cut_tick", level.getGameTime());
            report.put("original_pending_job", true); report.put("retired_before_output", true); report.put("native_region_unchanged", true);
            report.put("harvest_attempts", gate.attempts); report.put("harvest_successes", gate.successes);
            report.put("graceful_shutdown", false); writeReport();
            // No tick, normal shutdown, entity save or original job-completion
            // callback is allowed between this original Food barrier and exit.
            Runtime.getRuntime().halt(73);
        }

        void loadOriginal() throws Exception {
            fixture = read(directory.resolve("livestock-fixture.nbt"));
            check(fixture.getString("run").equals(run) && fixture.getString("source_sha").equals(source) && fixture.getString("cut").equals(CUT)
                            && fixture.getString("world").equals(world.toString()) && fixture.getLong("native_seed") == level.getSeed()
                            && fixture.getLong("pid") != ProcessHandle.current().pid() && !fixture.getString("process_started").equals(processStarted),
                    "A distinct native process must reopen the exact original run, source and world");
            var xyz = fixture.getIntArray("origin"); check(xyz.length == 3, "The original district origin has three coordinates");
            origin = new BlockPos(xyz[0], xyz[1], xyz[2]); check(origin.equals(new BlockPos(4096, 192, 4096)), "The one fixed component footprint cannot move on recovery");
            beforeFood = fixture.getCompound("before_food"); cutFood = fixture.getCompound("cut_food");
            fullHashes = NativeSocietyFoodLivestockRestartGameTests.hashes(fixture.getCompound("full_checkpoint_hashes"));
            cutHashes = NativeSocietyFoodLivestockRestartGameTests.hashes(fixture.getCompound("cut_hashes"));
            checkpointPaths.addAll(cutHashes.keySet()); check(checkpointPaths.contains(FOOD_PATH) && checkpointPaths.contains("level.dat"), "The original checkpoint owns Food and the actual world clock");
            var permittedPaths = new LinkedHashSet<>(List.of(FOOD_PATH, "level.dat", "data/chunks.dat"));
            for (var chunk : sceneChunks()) { permittedPaths.add("region/" + regionFile(chunk)); permittedPaths.add(entityRegion(chunk)); }
            check(permittedPaths.containsAll(checkpointPaths)
                            && Arrays.equals(fixture.getLongArray("requested_chunks"), sceneChunks().stream().mapToLong(ChunkPos::toLong).toArray()),
                    "Native startup checks only files belonging to the exact original fifty-six-chunk scene");
            var startupHashes = hashes();
            check(startupHashes.entrySet().stream().filter(entry -> !entry.getKey().equals("level.dat"))
                            .allMatch(entry -> entry.getValue().equals(cutHashes.get(entry.getKey())))
                            && rawPrimary().equals(cutFood) && primary().healthy()
                            && sameSnapshot(cutFood, owner.save(new CompoundTag(), level.registryAccess())),
                    "Normal startup loads the exact original Food primary before any fixture ticket or replay action");
            verifyStartupLevel(); report.put("startup_hashes", startupHashes);
            check(bootTime == fixture.getLong("checkpoint_time") && read(world.resolve("level.dat")).getCompound("Data").getLong("Time") == bootTime,
                    "The native original level.dat clock, rather than a new GameTest world, was loaded");
            check(FoodLivestockRestartServer.joins(server).isEmpty(), "The bounded far-away native stock must not load before its original owner is checked");
            check(owner.districts().size() == 1, "The second process retains exactly the first commissioned district");
            selectSites(fixture.getString("district")); check(district.commissioned && district.fingerprint.equals(fixture.getString("fingerprint")), "The original commissioned nineteen-site plan remains authoritative");
            retired = fixture.getUUID("retired_uuid"); oldChunk = readChunk(fixture, "old_chunk"); movedChunk = readChunk(fixture, "moved_chunk");
            savedCow = fixture.getCompound("saved_cow"); harvest = recipe(); readyAt = fixture.getLong("ready_at"); initialMoney = fixture.getLong("total_money");
            var original = FoodSavedData.load(beforeFood, level.registryAccess()); check(original.healthy(), "The read-only full-checkpoint witness decodes without becoming an owner");
            initialLand = Set.copyOf(original.livestockRoster(livestock.id()).members().keySet());
            initialFish = Set.copyOf(original.livestockRoster(fishery.id()).members().keySet());
            check(initialLand.size() == 8 && initialLand.contains(retired) && initialFish.size() == 16 && members(livestock).size() == 7
                            && !members(livestock).contains(retired) && initialLand.containsAll(members(livestock)) && members(fishery).equals(initialFish)
                            && owner.economy().productionReservationReadyAt(livestock.id(), harvest) == readyAt
                            && stock(owner, "minecraft:beef") == 0 && stock(owner, "minecraft:leather") == 0,
                    "The original cold owner retains the spent finite grant and unresolved original paid job");
            baselineForced = fixture.getLongArray("baseline_forced_chunks"); check(baselineForced.length == 0 && Arrays.equals(forced(), fixture.getLongArray("checkpoint_forced_chunks")),
                    "The saved native forced-chunk owner is unchanged before the second runner begins");
            report.put("original_owner_loaded", true); report.put("pre_ticket_food_sha256", sha(foodPath));
            report.put("pre_ticket_economy_now", owner.economy().now()); report.put("pre_ticket_native_tick", level.getGameTime());
            // Pausing this actual owner does not publish or restore a copy.
            // It keeps ordinary worker ticks from racing the declared cut.
            owner.settings(new FoodSettings(false, owner.settings().hunger())); report.put("food_paused_before_tickets", true);
        }

        void verifyResume() throws Exception {
            if (finished) return;
            var joins = FoodLivestockRestartServer.joins(server); var denied = joins.get(retired);
            check(denied != null && denied.events == 1 && denied.loadedFromDisk && denied.canceled && denied.level == level
                            && denied.site.equals(livestock.id()) && denied.species.equals("minecraft:cow")
                            && denied.chunkX == oldChunk.x && denied.chunkZ == oldChunk.z && !NativeEntityRegistration.contains(level, denied.body)
                            && level.getEntity(retired) == null,
                    "The original entity section actually attempts the retired cow's disk join, and production custody cancels admission");
            var activeIds = new LinkedHashSet<>(members(livestock)); activeIds.addAll(members(fishery));
            var allOriginal = new LinkedHashSet<>(initialLand); allOriginal.addAll(initialFish);
            check(joins.keySet().equals(allOriginal) && activeIds.size() == 23, "Exactly the original twenty-four saved stock identities produce native disk-load events");
            for (var id : activeIds) {
                var join = joins.get(id); var site = members(livestock).contains(id) ? livestock : fishery;
                check(join != null && join.events == 1 && join.loadedFromDisk && !join.canceled && join.level == level
                                && join.site.equals(site.id()) && FoodLivestockCustody.owns(owner, level, site.id(), (Mob) join.body)
                                && NativeEntityRegistration.contains(level, join.body) && level.getEntity(id) == join.body,
                        "Every remaining original roster member loads its own actual native body exactly once");
            }
            check(FoodProductionSites.population(level, owner, livestock) == 7 && FoodProductionSites.population(level, owner, fishery) == 16
                            && FoodProductionSites.animals(level, owner, livestock).stream().filter(Cow.class::isInstance).count() == 2,
                    "Cold native observation retains seven original land bodies, sixteen fish and two breeding cows");
            var beforeRoster = owner.livestockRosters(); var beforeNative = Set.copyOf(activeIds);
            var beforeRetry = owner.economy().toJson().deepCopy();
            owner.settings(new FoodSettings(true, owner.settings().hunger()));
            var gate = new JobGate(); gate.commit = true; advance(owner.economy().now() + 100, gate);
            var afterRetry = owner.economy().toJson().deepCopy(); verifySchedulerOnly(beforeRetry, afterRetry, livestock.id(), harvest);
            check(gate.attempts == 1 && gate.successes == 0 && owner.economy().productionReservationReadyAt(livestock.id(), harvest) == readyAt
                            && stock(owner, "minecraft:beef") == 0 && stock(owner, "minecraft:leather") == 0
                            && beforeRoster.equals(owner.livestockRosters()) && owner.economy().totalMoney() == initialMoney,
                    "The original paid job really retries once and the two-cow native floor denies duplicated output");
            check(!FoodLivestockCustody.found(level, owner, livestock) && !FoodLivestockCustody.found(level, owner, fishery)
                            && beforeRoster.equals(owner.livestockRosters()) && FoodProductionSites.population(level, owner, livestock) == 7
                            && FoodProductionSites.population(level, owner, fishery) == 16,
                    "The saved original founding grant cannot replenish either site after recovery");
            var afterNative = new LinkedHashSet<UUID>();
            for (var site : List.of(livestock, fishery)) FoodProductionSites.animals(level, owner, site).forEach(body -> afterNative.add(body.getUUID()));
            check(afterNative.equals(beforeNative) && level.getChunkSource().getLoadedChunksCount() == loadedAtReady,
                    "Replay changes neither the active original native identity set nor the prepared chunk scene");
            owner.settings(new FoodSettings(false, owner.settings().hunger()));
            identityReport(); accountingReport(); witnessHashes();
            report.put("retired_disk_join", denied.report()); report.put("active_disk_joins", activeIds.stream().sorted().map(id -> joins.get(id).report()).toList());
            report.put("stale_registered", false); report.put("harvest_attempts", gate.attempts); report.put("harvest_successes", gate.successes);
            report.put("original_pending_job", true); report.put("grant_refused", true); report.put("normal_shutdown_requested", true);
            report.put("retry_economy_now", owner.economy().now()); report.put("retry_cursor_before", beforeRetry.get("cursor").getAsInt());
            report.put("retry_cursor_after", afterRetry.get("cursor").getAsInt()); report.put("retry_visits", 4); report.put("retry_visit_budget", 128);
            report.put("retry_work_items", workItems(beforeRetry)); report.put("retry_custody_unchanged", true);
            report.put("status", "passed"); report.put("passed", true); report.put("resume_tick", level.getGameTime());
            finished = true; releaseTickets(); helper.succeed();
        }

        void runnerCompleted() throws Exception {
            check(released && Arrays.equals(forced(), baselineForced), "The actual runner completion removes its saved vanilla force and every fixture ticket is released");
            report.put("runner_completed", true); report.put("tickets_released", true); report.put("remaining_forced_chunks", forced()); writeReport();
        }

        void stopped() throws Exception {
            check(stage.equals("resume") && finished && Boolean.TRUE.equals(report.get("runner_completed")), "Only a verified resume may produce a normal-stop receipt");
            var saved = primary(); check(saved.healthy() && !saved.settings().enabled() && saved.livestockRosters().equals(owner.livestockRosters())
                            && saved.economy().productionReservationReadyAt(livestock.id(), harvest) == readyAt
                            && saved.economy().totalMoney() == initialMoney && stock(saved, "minecraft:beef") == 0 && stock(saved, "minecraft:leather") == 0,
                    "Normal shutdown persists the same original healthy roster, unresolved paid job and zero output");
            collectCheckpointPaths(); var stopped = new LinkedHashMap<String, Object>();
            stopped.put("schema", 1); stopped.put("stage", "resume"); stopped.put("status", "stopped"); stopped.put("passed", true);
            stopped.put("run", run); stopped.put("source_sha", source); stopped.put("cut", CUT); stopped.put("pid", ProcessHandle.current().pid());
            stopped.put("process_started", processStarted); stopped.put("world", world.toString()); stopped.put("native_seed", level.getSeed());
            stopped.put("original_owner_healthy", true); stopped.put("stopped_hashes", hashes());
            stopped.put("resume_report_sha256", sha(directory.resolve("livestock-resume-result.json")));
            stopped.put("fixture_sha256", sha(directory.resolve("livestock-fixture.nbt"))); stopped.put("normal_stop_tick", level.getGameTime());
            stopped.put("stopped_world_tick", read(world.resolve("level.dat")).getCompound("Data").getLong("Time"));
            writeJson(directory.resolve("livestock-resume-stopped.json"), stopped);
        }

        FoodSavedData.District commission(String id) throws Exception {
            owner.settings(new FoodSettings(true, owner.settings().hunger()));
            try (var player = TestHunters.unawakened(helper)) {
                player.player.setPos(origin.getX() - 8, origin.getY(), origin.getZ() - 8);
                var players = server.getPlayerList(); var profile = player.player.getGameProfile(); var operators = players.getOps(); var previous = operators.get(profile);
                try {
                    check(!EventHooks.onPermissionChanged(profile, 2, players), "The native permission event permits the explicit temporary fixture operator");
                    operators.add(new ServerOpListEntry(profile, 2, false));
                    check(player.player.hasPermissions(2) && FoodRuntime.operator(player.player), "The original Food command sees actual operator authority");
                    var response = FoodRuntime.commission(player.player, id);
                    check(response.startsWith("Food district queued:"), "Original operator commissioning approves the normal physical plan: " + response);
                } finally { if (previous == null) operators.remove(profile); else operators.add(previous); }
            }
            var draft = owner.districts().stream().filter(value -> value.id.equals(id)).findFirst().orElseThrow();
            check(draft.origin.equals(origin) && draft.plan().sites().size() == 19 && FoodDistrictBuilder.preflight(level, draft.plan()).allowed(),
                    "The saved original draft owns the complete physical nineteen-site plan");
            var build = FoodRuntime.class.getDeclaredMethod("buildPending", MinecraftServer.class, FoodSavedData.class); build.setAccessible(true);
            int bound = (draft.plan().placements().size() + 255) / 256 + 1;
            for (int i = 0; i < bound && draft.nextBlock < draft.plan().placements().size(); i++) {
                int before = draft.nextBlock; build.invoke(null, server, owner);
                check(draft.nextBlock > before && draft.nextBlock - before <= 256, "The original physical construction cursor advances by its bounded placements");
            }
            check(draft.commissioned && draft.nextBlock == draft.plan().placements().size(), "Original construction, founding and commissioning finish without patched state");
            return draft;
        }

        void selectSites(String id) {
            district = owner.districts().stream().filter(value -> value.id.equals(id)).findFirst().orElseThrow();
            livestock = district.plan().site(FoodEconomy.businessId(id, FoodEconomy.BusinessKind.LIVESTOCK));
            fishery = district.plan().site(FoodEconomy.businessId(id, FoodEconomy.BusinessKind.FISHERY));
        }

        FoodCatalog.Recipe recipe() { return owner.economy().recipes().stream().filter(value -> value.id().equals("huntersgates:herd_harvest")).findFirst().orElseThrow(); }
        Set<UUID> members(FoodDistrictPlan.Site site) { return Set.copyOf(owner.livestockRoster(site.id()).members().keySet()); }
        int stock(FoodSavedData saved, String item) { return saved.economy().business(livestock.id()).stock().getOrDefault(item, 0); }
        long[] forced() { return Arrays.stream(level.getForcedChunks().toLongArray()).sorted().toArray(); }
        void advance(long now, JobGate gate) {
            check(now >= owner.economy().now(), "Only forward original domain scheduler visits are permitted");
            for (int i = 0; i < 4; i++) owner.economy().tick(now, 128, gate);
        }

        final class JobGate implements FoodEconomy.WorkGate {
            boolean commit; int attempts, successes; Runnable afterSuccess = () -> {};
            public boolean workAllowed(FoodEconomy.BusinessView business) { return business.id().equals(livestock.id()); }
            public boolean canWork(FoodEconomy.WorkerView worker) { return worker.businessId().equals(livestock.id()) && worker.role() == harvest.role(); }
            public boolean requiresPhysicalDelivery(FoodEconomy.ShipmentView shipment) { return true; }
            public boolean pickupAllowed(FoodEconomy.ShipmentView shipment) { return false; }
            public boolean deliveryArrived(FoodEconomy.ShipmentView shipment) { return false; }
            public boolean customerPresent(UUID customer, String business) { return false; }
            public boolean citizenCanEat(UUID citizen) { return false; }
            public boolean commitProduction(FoodEconomy.BusinessView business, FoodCatalog.Recipe recipe) {
                if (!commit || !business.id().equals(livestock.id()) || !recipe.equals(harvest)) return false;
                attempts++; boolean result = FoodProductionSites.commitProduction(level, owner, livestock, recipe);
                if (result) { successes++; afterSuccess.run(); } return result;
            }
        }

        void identityReport() {
            report.put("origin", coordinates(origin)); report.put("district", district.id); report.put("district_fingerprint", district.fingerprint);
            report.put("livestock_site", livestock.id()); report.put("fishery_site", fishery.id()); report.put("retired_uuid", retired.toString());
            report.put("old_chunk", chunk(oldChunk)); report.put("moved_chunk", chunk(movedChunk)); report.put("old_entity_region", entityRegion(oldChunk));
            report.put("initial_land_members", ids(initialLand)); report.put("initial_fish_members", ids(initialFish));
            report.put("active_land_members", ids(members(livestock))); report.put("active_fish_members", ids(members(fishery)));
            report.put("baseline_forced_chunks", baselineForced); report.put("checkpoint_forced_chunks", fixture.getLongArray("checkpoint_forced_chunks"));
        }
        void accountingReport() {
            report.put("recipe", harvest.id()); report.put("ready_at", readyAt); report.put("economy_now", owner.economy().now());
            report.put("before_economy_now", economy(beforeFood).get("now").getAsLong());
            report.put("total_money", owner.economy().totalMoney()); report.put("beef", stock(owner, "minecraft:beef")); report.put("leather", stock(owner, "minecraft:leather"));
            report.put("model_land_population", owner.economy().business(livestock.id()).population()); report.put("business_balance", owner.economy().business(livestock.id()).balance());
            report.put("native_land_count", FoodProductionSites.population(level, owner, livestock)); report.put("native_fish_count", FoodProductionSites.population(level, owner, fishery));
            report.put("native_cow_count", FoodProductionSites.animals(level, owner, livestock).stream().filter(Cow.class::isInstance).count());
        }
        void witnessHashes() throws Exception {
            report.put("fixture_sha256", sha(directory.resolve("livestock-fixture.nbt")));
            report.put("before_food_sha256", sha(directory.resolve("livestock-before-food.dat")));
            report.put("cut_food_sha256", sha(directory.resolve("livestock-cut-food.dat")));
            report.put("before_level_sha256", sha(directory.resolve("livestock-before-level.dat")));
        }
        void verifyStartupLevel() throws Exception {
            var originalPath = directory.resolve("livestock-before-level.dat"); var loadedPath = world.resolve("level.dat");
            check(sha(originalPath).equals(cutHashes.get("level.dat")), "The read-only full-checkpoint level copy matches the untouched cut");
            var original = read(originalPath); var loaded = read(loadedPath);
            var originalData = original.getCompound("Data"); var loadedData = loaded.getCompound("Data");
            check(originalData.getLong("Time") == fixture.getLong("checkpoint_time") && loadedData.getLong("Time") == bootTime
                            && originalData.contains("LastPlayed", Tag.TAG_LONG) && loadedData.contains("LastPlayed", Tag.TAG_LONG),
                    "Both actual original level files retain the complete clock and typed last-played field");
            long before = originalData.getLong("LastPlayed"), after = loadedData.getLong("LastPlayed");
            check(before > 0 && after >= before, "Normal dedicated startup may advance its last-played timestamp");
            originalData.remove("LastPlayed"); loadedData.remove("LastPlayed");
            check(original.equals(loaded), "Every original typed level field except Data.LastPlayed survives native startup exactly");
            var retained = directory.resolve("livestock-startup-level.nbt"); check(!Files.exists(retained), "Do not replace an earlier startup witness");
            Files.copy(loadedPath, retained); force(retained); check(sha(retained).equals(sha(loadedPath)), "Retain exact original post-startup level bytes");
            report.put("startup_level_sha256", sha(retained));
            report.put("level_dat_startup", Map.of("original_sha256", sha(originalPath), "loaded_sha256", sha(loadedPath),
                    "original_last_played", before, "loaded_last_played", after, "native_data_unchanged", true));
        }
        void collectCheckpointPaths() {
            checkpointPaths.add(FOOD_PATH); checkpointPaths.add("level.dat");
            if (Files.isRegularFile(world.resolve("data/chunks.dat"), LinkOption.NOFOLLOW_LINKS)) checkpointPaths.add("data/chunks.dat");
            for (var chunk : chunks) for (String prefix : List.of("region/", "entities/")) {
                String path = prefix + regionFile(chunk);
                if (Files.isRegularFile(world.resolve(path), LinkOption.NOFOLLOW_LINKS)) checkpointPaths.add(path);
            }
        }
        Map<String, String> hashes() throws Exception {
            var result = new LinkedHashMap<String, String>();
            for (var path : checkpointPaths) result.put(path, sha(worldFile(path))); return result;
        }
        Path worldFile(String relative) {
            var path = world.resolve(relative).normalize();
            check(!Path.of(relative).isAbsolute() && !relative.contains("..") && !relative.contains("\\") && path.startsWith(world)
                            && Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS), "Every checkpoint hash names an original bounded world file: " + relative);
            return path;
        }
        FoodSavedData primary() { return FoodSavedData.readPrimary(world.resolve("data"), level.registryAccess()).orElseThrow(() -> new AssertionError("The exact original healthy Food primary is unavailable")); }
        CompoundTag rawPrimary() { return PrimarySavedDataCheckpoint.read(foodPath, 32L * 1024 * 1024).orElseThrow(() -> new AssertionError("The exact original Food primary bytes are unavailable")); }
        void releaseTickets() {
            if (released) return; released = true;
            for (var chunk : chunks) level.getChunkSource().removeRegionTicket(TICKET, chunk, 2, ticket, true);
        }
        String diagnostic() { return "stage=" + stage + ",constructed=" + constructed + ",chunks=" + chunks.size() + ",tick=" + level.getGameTime() + ",cow=" + retired; }
        void writeReport() throws Exception { report.put("reported_at", Instant.now().toString()); writeJson(directory.resolve("livestock-" + stage + "-result.json"), report); }
        void fail(Throwable failure) {
            if (failure == null) failure = new AssertionError("Unknown livestock restart failure");
            failure.printStackTrace(); report.put("status", "failed"); report.put("passed", false); report.put("failure", failure.toString());
            report.put("failure_tick", level.getGameTime()); report.put("diagnostic", diagnostic());
            try { writeReport(); } catch (Exception error) { failure.addSuppressed(error); }
            Runtime.getRuntime().halt(74);
        }
    }

    private static void check(boolean condition, String reason) { if (!condition) throw new AssertionError(reason); }
    private static int[] coordinates(BlockPos position) { return new int[]{position.getX(), position.getY(), position.getZ()}; }
    private static List<Integer> chunk(ChunkPos position) { return List.of(position.x, position.z); }
    private static List<String> ids(Set<UUID> values) { return values.stream().map(UUID::toString).sorted().toList(); }
    private static String regionFile(ChunkPos position) { return "r." + position.getRegionX() + "." + position.getRegionZ() + ".mca"; }
    private static String entityRegion(ChunkPos position) { return "entities/" + regionFile(position); }
    private static ChunkPos readChunk(CompoundTag tag, String key) { var values = tag.getIntArray(key); check(values.length == 2, "Invalid original chunk witness: " + key); return new ChunkPos(values[0], values[1]); }
    private static CompoundTag hashTag(Map<String, String> values) { var tag = new CompoundTag(); values.forEach(tag::putString); return tag; }
    private static Map<String, String> hashes(CompoundTag tag) { var values = new LinkedHashMap<String, String>(); tag.getAllKeys().stream().sorted().forEach(key -> values.put(key, tag.getString(key))); return values; }
    private static boolean sameSnapshot(CompoundTag left, CompoundTag right) {
        var a = left.copy(); var b = right.copy(); a.remove("economy"); b.remove("economy");
        return a.equals(b) && economy(left).equals(economy(right));
    }
    private static JsonObject economy(CompoundTag tag) {
        var json = tag.contains("economy", Tag.TAG_BYTE_ARRAY) ? new String(tag.getByteArray("economy"), StandardCharsets.UTF_8) : tag.getString("economy");
        return JsonParser.parseString(json).getAsJsonObject();
    }
    private static void verifySchedulerOnly(JsonObject before, JsonObject after, String business, FoodCatalog.Recipe harvest) {
        long previous = before.get("now").getAsLong(), now = after.get("now").getAsLong();
        int count = workItems(before), cursor = before.get("cursor").getAsInt();
        check(now == previous + 100 && count == workItems(after) && count > 0
                        && after.get("cursor").getAsInt() == Math.floorMod(cursor + 4 * Math.min(128, count) - 1, count) + 1,
                "The retry executes exactly four bounded original scheduler visits at the next declared domain time");
        // A detached domain expectation predicts ordinary due routines around
        // a denied callback. It is never a FoodSavedData/native owner, is never
        // published or saved, and cannot query or change an entity or block.
        // Actual native admission, consumption and the one denied attempt were
        // exercised separately through the original bound owner above.
        var expected = FoodEconomy.fromJson(before.deepCopy());
        var prediction = new FoodEconomy.WorkGate() {
            public boolean workAllowed(FoodEconomy.BusinessView value) { return value.id().equals(business); }
            public boolean canWork(FoodEconomy.WorkerView worker) { return worker.businessId().equals(business) && worker.role() == harvest.role(); }
            public boolean requiresPhysicalDelivery(FoodEconomy.ShipmentView shipment) { return true; }
            public boolean pickupAllowed(FoodEconomy.ShipmentView shipment) { return false; }
            public boolean deliveryArrived(FoodEconomy.ShipmentView shipment) { return false; }
            public boolean customerPresent(UUID customer, String site) { return false; }
            public boolean citizenCanEat(UUID citizen) { return false; }
            public boolean commitProduction(FoodEconomy.BusinessView value, FoodCatalog.Recipe recipe) { return false; }
        };
        for (int i = 0; i < 4; i++) expected.tick(now, 128, prediction);
        check(expected.toJson().equals(after), "The complete original retry snapshot matches exactly the predicted denied callback and ordinary due routines");
        var left = before.deepCopy(); var right = after.deepCopy();
        left.remove("now"); right.remove("now"); left.remove("cursor"); right.remove("cursor");
        for (var kind : Map.of("businesses", "nextWork", "citizens", "nextRoutine").entrySet()) {
            var a = left.getAsJsonObject(kind.getKey()); var b = right.getAsJsonObject(kind.getKey());
            check(a.keySet().equals(b.keySet()), "The retry preserves every original business and citizen identity");
            for (var id : a.keySet()) {
                var old = a.getAsJsonObject(id); var current = b.getAsJsonObject(id);
                long oldTime = old.get(kind.getValue()).getAsLong(), next = current.get(kind.getValue()).getAsLong();
                check(next >= oldTime && (next == oldTime || next == now + 100), "Only the original next-visit deadline may advance");
                old.remove(kind.getValue()); current.remove(kind.getValue());
                // Each allowed routine value was already checked exactly by
                // the complete expected snapshot. Removing it only here keeps
                // the separate immutable economic-custody comparison strict.
                if (kind.getKey().equals("citizens")) for (var field : List.of("hunger", "nextHunger", "activity", "targetBusiness")) {
                    old.remove(field); current.remove(field);
                }
            }
        }
        check(left.equals(right), "Every original job, stock, account, receipt, population and other economic field survives the failed native retry unchanged");
    }
    private static int workItems(JsonObject economy) {
        return List.of("businesses", "citizens", "shipments", "orders").stream().mapToInt(field -> economy.getAsJsonObject(field).size()).sum();
    }
    private static CompoundTag read(Path path) throws Exception {
        check(Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS) && Files.size(path) > 0 && Files.size(path) <= 32L * 1024 * 1024,
                "A bounded original native file or read-only witness is required: " + path.getFileName());
        try (var stream = Files.newInputStream(path, StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS)) { return NbtIo.readCompressed(stream, NbtAccounter.create(32L * 1024 * 1024)); }
    }
    private static void writeNbt(Path path, CompoundTag tag) throws Exception {
        check(!Files.exists(path), "Never replace an existing read-only witness");
        NbtIo.writeCompressed(tag, path); force(path);
    }
    private static void writeJson(Path path, Map<String, Object> value) throws Exception {
        Files.writeString(path, new GsonBuilder().setPrettyPrinting().create().toJson(value) + "\n"); force(path);
    }
    private static void force(Path path) throws Exception { try (var channel = FileChannel.open(path, StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS)) { channel.force(true); } }
    private static String sha(Path path) throws Exception { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path))); }
}
