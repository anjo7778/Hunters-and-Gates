package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.city.infrastructure.InfrastructureSavedData;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernWorldSavedData;
import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.country.CountrySavedData;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.equipment.NativeStationWorkPlan;
import com.huntersandgates.integration.SaveCheckpointGuard;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesStorage;
import com.huntersandgates.society.commerce.CommerceState;
import com.huntersandgates.society.commerce.IndustrialKnowledge;
import com.huntersandgates.society.commerce.WorkshopAccess;
import com.huntersandgates.society.commerce.WorkshopScheduler;
import com.huntersandgates.society.mixin.WorkshopDataStorageAccessor;
import com.mojang.authlib.GameProfile;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import io.netty.channel.embedded.EmbeddedChannel;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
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
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.PlayerDataStorage;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.IOUtilities;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import net.solocraft.entity.HunterEntity;

/**
 * Opt-in real-process qualification, excluded from withoutSociety compilation.
 * First launch owns controlled input setup; every subsequent write is an
 * ordinary native owner/tick. Resume never calls Fixture or rebuilds an owner.
 */
public final class NativeSocietyWorkshopRestartGameTests {
    private static final String ENABLE = "huntersgates.experimentalNativeWorkshops";
    private static final List<String> CUTS = List.of("furnishing_intent", "fuel_witness", "staged_witness",
            "collecting_intent", "capture_witness", "released_markers");
    private static final List<String> ACTIVE = List.of("workshop_jobs", "workshop_transfers", "workshop_captures",
            "workshop_closed", "workshop_fuel");
    private static final List<String> MARKERS = List.of("huntersgates_workshop_transfer", "huntersgates_workshop_staged",
            "huntersgates_workshop_capture", "huntersgates_workshop_fuel", "huntersgates_workshop_fuel_inserted");
    private static final long NBT_BUDGET = 768L * 1024 * 1024;
    private static Scenario active;
    private NativeSocietyWorkshopRestartGameTests() {}

    public static void start(MinecraftServer server) throws Exception {
        check(server.isDedicatedServer() && !(server instanceof GameTestServer),
                "Restart qualification requires the normal dedicated loader of existing level.dat");
        check(active == null, "One restart scenario per JVM");
        active = new Scenario(server);
        // Faster wall-clock execution still runs every real server/entity/block
        // tick; neither world time nor any production receipt is assigned.
        server.tickRateManager().setTickRate(100F);
        var test = new TestFunction("workshop_restart", "huntersgates:workshop_restart_" + active.mode,
                "huntersgates:empty", 6000, 0, true, helper -> active.run(helper));
        var runner = GameTestRunner.Builder.fromBatches(GameTestBatchFactory.fromTestFunction(List.of(test), server.overworld()),
                server.overworld()).newStructureSpawner(new StructureGridSpawner(new BlockPos(0, 80, 0), 1, false)).build();
        for (var info : runner.getTestInfos()) info.addListener(new GameTestListener() {
            @Override public void testStructureLoaded(GameTestInfo value) {}
            @Override public void testPassed(GameTestInfo value, GameTestRunner owner) {
                try {
                    check(active.mode.equals("resume") && active.finished, "Only verified recovery may succeed");
                    GlobalTestReporter.finish(); server.halt(false);
                } catch (Throwable failure) { active.fail(failure); }
            }
            @Override public void testFailed(GameTestInfo value, GameTestRunner owner) { active.fail(value.getError()); }
            @Override public void testAddedForRerun(GameTestInfo old, GameTestInfo next, GameTestRunner owner) {
                active.fail(new AssertionError("Restart qualification cannot rerun or reuse a failed case"));
            }
        });
        runner.start();
    }

    private static final class Scenario {
        final MinecraftServer server;
        final ServerLevel level;
        final Path directory, world;
        final String mode, cut, run;
        final List<Map<String, Object>> checkpoints = new ArrayList<>();
        final Map<String, Object> report = new LinkedHashMap<>();
        final long bootTime;
        CompoundTag fixture, fault;
        CommerceState commerce;
        NativeSocietyWorkshopSchedulerGameTests.Fixture preparation;
        GameTestHelper helper;
        ServerPlayer recoveredSeller;
        EmbeddedChannel recoveredChannel;
        BlockPos station, pylon;
        NativeStationWorkPlan.Stage stage;
        IndustrialKnowledge.Key production;
        UUID hunter, body, seller, job;
        int peakMana;
        long began, completed = -1;
        boolean armed, enabled, finished;

        Scenario(MinecraftServer server) throws Exception {
            this.server = server; level = server.overworld(); bootTime = level.getGameTime();
            directory = FMLPaths.GAMEDIR.get().toAbsolutePath().normalize();
            world = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
            mode = System.getProperty("huntersgates.workshopRestartStage", "");
            cut = System.getProperty("huntersgates.workshopRestartCut", "");
            run = System.getProperty("huntersgates.workshopRestartRun", "");
            check(List.of("fault", "resume").contains(mode) && CUTS.contains(cut), "Exact host-selected stage and cut required");
            UUID.fromString(run);
            check(Files.readString(directory.resolve("workshop-restart-run.marker")).trim().equals(run),
                    "Host run marker matches this dedicated process");
            check(world.startsWith(directory) && world.getFileName().toString().equals("native-world"),
                    "Only the host's disposable native-world is in scope");
            System.setProperty(ENABLE, "false");
            report.put("schema", 1); report.put("run", run); report.put("cut", cut); report.put("stage", mode);
            report.put("pid", ProcessHandle.current().pid()); report.put("process_started", ProcessHandle.current().info().startInstant().orElseThrow().toString());
            report.put("started", Instant.now().toString()); report.put("provider", world.getFileSystem().provider().getClass().getName());
            report.put("file_store", Files.getFileStore(world).type()); report.put("os", System.getProperty("os.name"));
            report.put("java", System.getProperty("java.version")); report.put("world", world.toString());
            report.put("boot_time", bootTime); report.put("native_seed", level.getSeed());
            report.put("checkpoint_observations", checkpoints);
            if (mode.equals("fault")) {
                check(!Files.exists(directory.resolve("fixture.nbt")) && !Files.exists(directory.resolve("fault.nbt")),
                        "Fault setup refuses an existing fixture or prior verdict");
            } else loadResume();
        }

        void run(GameTestHelper helper) {
            this.helper = helper;
            try {
                if (mode.equals("fault")) prepare();
                began = level.getGameTime();
                WorkshopRestartProbe.install(this::checkpoint);
                armed = true;
                helper.onEachTick(() -> {
                    try { observe(); } catch (Throwable failure) { fail(failure); }
                });
            } catch (Throwable failure) { fail(failure); }
        }

        void prepare() throws Exception {
            var modernPolicy = establishControlledGenerationPolicy();
            preparation = new NativeSocietyWorkshopSchedulerGameTests.Fixture(helper);
            commerce = preparation.commerce;
            station = preparation.station; pylon = preparation.pylon;
            stage = preparation.stage; production = preparation.production;
            hunter = preparation.smith.hunterId; body = preparation.actor.getUUID(); seller = preparation.seller.player.getUUID();
            // The shared fixture normally binds transient authority and restores
            // it afterward. Here, its exact original owners join native DataStorage
            // once before work starts, then survive an actual process exit.
            level.getDataStorage().set(CountrySavedData.NAME, preparation.countryCache.get(server));
            level.getDataStorage().set(InfrastructureSavedData.NAME, preparation.infrastructureCache.get(level));
            playerStorage(server).save(preparation.seller.player);
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
            server.saveEverything(true, true, true); IOUtilities.waitUntilIOWorkerComplete();
            check(Files.isRegularFile(world.resolve("level.dat")), "Native baseline level.dat exists");
            fixture = new CompoundTag(); fixture.putString("run", run); fixture.putString("cut", cut);
            fixture.putLong("seed", level.getSeed()); fixture.putLong("baseline_time", level.getGameTime());
            fixture.putUUID("hunter", hunter); fixture.putUUID("body", body); fixture.putUUID("seller", seller);
            fixture.putLong("station", station.asLong()); fixture.putLong("pylon", pylon.asLong());
            fixture.putString("recipe", stage.recipe()); fixture.putString("output", stage.output());
            fixture.putInt("mana_cost", stage.mana()); fixture.putLong("country_seed", 606);
            fixture.put("countries", preparation.countryCache.get(server).save(new CompoundTag(), level.registryAccess()));
            fixture.put("infrastructure", preparation.infrastructureCache.get(level).save(new CompoundTag(), level.registryAccess()));
            fixture.put("modern_policy", modernPolicy.save(new CompoundTag(), level.registryAccess()));
            var originals = new ListTag();
            for (var lot : preparation.originals) {
                var row = new CompoundTag(); row.putUUID("id", lot.id); row.put("stack", lot.stack.copy()); originals.add(row);
            }
            fixture.put("originals", originals);
            fixture.putString("society_name", societyName());
            fixture.putLong("hunter_gold", preparation.smith.marketGold);
            fixture.putLong("supplier_gold", PlayerGuildFunds.balance(preparation.seller.player));
            check(fixture.getLong("hunter_gold") == 997 && fixture.getLong("supplier_gold") == 503,
                    "Three paid original lots preserve the exact 1500 starting gold");
            check(read(societyPath()).getCompound("data").getCompound(SocietyServicesStorage.TAG_KEY)
                            .getCompound("commerce").equals(commerce.toTag()), "Baseline native Society disk owns the paid originals");
            check(read(ownerFile(CountrySavedData.NAME)).getCompound("data").equals(fixture.getCompound("countries"))
                            && read(ownerFile(InfrastructureSavedData.NAME)).getCompound("data").equals(fixture.getCompound("infrastructure")),
                    "Country and infrastructure owners were actually written before arming the fault");
            check(read(ownerFile(ModernWorldSavedData.NAME)).getCompound("data").equals(fixture.getCompound("modern_policy")),
                    "The original explicit disabled generation policy was durably retained before arming the fault");
            check(Files.isRegularFile(world.resolve("playerdata").resolve(seller + ".dat")), "The original supplier uses native playerdata");
            writeNbt(directory.resolve("fixture.nbt"), fixture);
            report.put("baseline_time", fixture.getLong("baseline_time"));
            report.put("setup", "Controlled paid original input setup only; subsequent processing uses ordinary native ticks");
            report.put("baseline_owner_sha256", ownerHashes());
            report.put("modern_generation_policy", policyObservation(modernPolicy));
            report.put("modern_policy_saved_before_work", true);
            System.clearProperty(ENABLE);
            check(WorkshopScheduler.enabled(), "Both native owners enable the production default without a JVM opt-in");
            enabled = true;
        }

        ModernWorldSavedData establishControlledGenerationPolicy() throws Exception {
            // This flat-world fixture owns controlled physical inputs, not a
            // generated modern city. Declare that existing disabled policy
            // before creating any dependent fixture checkpoint. The ordinary
            // orphan/corrupt-save guards remain active on the second JVM.
            var factory = new SavedData.Factory<ModernWorldSavedData>(ModernWorldSavedData::unreadableFile,
                    ModernWorldSavedData::load, null);
            check(level.getDataStorage().get(factory, ModernWorldSavedData.NAME) == null
                            && !SaveCheckpointGuard.mayHaveCheckpoint(world.resolve("data"), ModernWorldSavedData.NAME)
                            && !SaveCheckpointGuard.hasModernDependents(world.resolve("data")) && !ModernWorldServer.enabled(level),
                    "Fresh controlled setup refuses any existing, unreadable or orphaned modern generation owner");
            var policy = ModernWorldSavedData.disabled();
            level.getDataStorage().set(ModernWorldSavedData.NAME, policy);
            level.getDataStorage().save(); IOUtilities.waitUntilIOWorkerComplete();
            check(read(ownerFile(ModernWorldSavedData.NAME)).getCompound("data")
                            .equals(policy.save(new CompoundTag(), level.registryAccess())),
                    "Explicit disabled generation policy is durable before controlled physical setup");
            return policy;
        }

        Map<String, Object> policyObservation(ModernWorldSavedData policy) {
            var tag = policy.save(new CompoundTag(), level.registryAccess());
            return Map.of("schema", tag.getInt("schema"), "policy", tag.getString("policy"),
                    "enabled", policy.enabled(), "healthy", policy.healthy(),
                    "cities", tag.getString("cities"), "roads", tag.getString("roads"),
                    "facilities", tag.getString("facilities"), "construction", tag.getString("construction"),
                    "rail", tag.getString("rail"));
        }

        @SuppressWarnings("unchecked")
        void loadResume() throws Exception {
            fixture = read(directory.resolve("fixture.nbt")); fault = read(directory.resolve("fault.nbt"));
            check(run.equals(fixture.getString("run")) && run.equals(fault.getString("run"))
                            && cut.equals(fixture.getString("cut")) && cut.equals(fault.getString("cut")), "Same persisted fixture and interruption identity");
            check(bootTime == fixture.getLong("baseline_time") && level.getSeed() == fixture.getLong("seed"),
                    "Normal dedicated startup reopened the original saved level.dat clock and seed");
            var modernFactory = new SavedData.Factory<ModernWorldSavedData>(ModernWorldSavedData::unreadableFile,
                    ModernWorldSavedData::load, null);
            var modernPolicy = level.getDataStorage().get(modernFactory, ModernWorldSavedData.NAME);
            check(modernPolicy != null && modernPolicy.healthy() && !modernPolicy.enabled() && !ModernWorldServer.enabled(level)
                            && fixture.contains("modern_policy", Tag.TAG_COMPOUND)
                            && modernPolicy.save(new CompoundTag(), level.registryAccess()).equals(fixture.getCompound("modern_policy")),
                    "Reopen requires the exact original healthy disabled generation policy, never a rebuilt or enabled owner");
            report.put("modern_generation_policy", policyObservation(modernPolicy));
            report.put("modern_policy_loaded_exactly", true);
            station = BlockPos.of(fixture.getLong("station")); pylon = BlockPos.of(fixture.getLong("pylon"));
            hunter = fixture.getUUID("hunter"); body = fixture.getUUID("body"); seller = fixture.getUUID("seller");
            stage = NativeStationWorkPlan.requirements(ResourceLocation.parse(fixture.getString("recipe"))).orElseThrow();
            check(stage.output().equals(fixture.getString("output")) && stage.mana() == fixture.getInt("mana_cost"),
                    "The same reviewed native recipe contract is loaded in both JVMs");
            production = new IndustrialKnowledge.Key(fixture.getLong("country_seed"), 0, stage.recipe(), stage.output());
            if (fault.hasUUID("job")) job = fault.getUUID("job");
            peakMana = fault.getInt("peak_mana");
            var nativeData = SocietyServices.nativeData(server);
            check(nativeData != null && ((SocietyServicesCarrier) (Object) nativeData).hg$getQuarantinedServices() == null,
                    "The actual native Society owner reopened without quarantine");
            commerce = SocietyServices.state(server).commerce();
            check(societyName().equals(fixture.getString("society_name"))
                            && commerce.toTag().equals(fault.getCompound("commerce")), "Native Society loaded the exact interrupted custody checkpoint");
            var countries = CountryServer.data(server);
            check(countries.healthy() && countries.save(new CompoundTag(), level.registryAccess()).equals(fixture.getCompound("countries")),
                    "The actual saved country owner, memberships and original seed survive");
            var factory = new SavedData.Factory<InfrastructureSavedData>(InfrastructureSavedData::unreadableFile,
                    InfrastructureSavedData::load, null);
            var infrastructure = level.getDataStorage().get(factory, InfrastructureSavedData.NAME);
            check(infrastructure != null && infrastructure.healthy()
                            && infrastructure.save(new CompoundTag(), level.registryAccess()).equals(fixture.getCompound("infrastructure")),
                    "A missing, rebuilt or changed infrastructure owner fails restart qualification");
            // Controlled fixture authority binding only: use the exact loaded
            // native SavedData instance, not a newly constructed plan or receipt.
            var cacheField = InfrastructureServer.class.getDeclaredField("ACTIVE"); cacheField.setAccessible(true);
            var cache = (Map<ServerLevel, InfrastructureSavedData>) cacheField.get(null);
            check(cache.get(level) == null || cache.get(level) == infrastructure, "No foreign active infrastructure may be replaced");
            cache.put(level, infrastructure);
            for (int cx = (station.getX() - 20) >> 4; cx <= (station.getX() + 11) >> 4; cx++)
                for (int cz = (station.getZ() - 26) >> 4; cz <= (station.getZ() + 5) >> 4; cz++) {
                    check(level.getForcedChunks().contains(ChunkPos.asLong(cx, cz)), "The original saved fixture tickets survive; resume does not create tickets");
                    var chunk = level.getChunk(cx, cz);
                    check(chunk.hasData(InfrastructureServer.CHUNK_PROOF)
                                    && chunk.getData(InfrastructureServer.CHUNK_PROOF).equals(infrastructure.plan().fingerprint())
                                    && infrastructure.complete(cx, cz), "Original physical chunk proofs survive region reload");
                }
            compareReloadedController(station, fault.getCompound("disk_anvil"));
            compareReloadedController(pylon, fault.getCompound("disk_pylon"));
            var profile = new GameProfile(seller, "HG_Test");
            var initial = CommonListenerCookie.createInitial(profile, false);
            var cookie = new CommonListenerCookie(profile, 0, initial.clientInformation(), false, ConnectionType.NEOFORGE);
            recoveredSeller = new ServerPlayer(server, level, profile, cookie.clientInformation());
            var connection = new Connection(PacketFlow.SERVERBOUND);
            recoveredChannel = new EmbeddedChannel(connection);
            NetworkRegistry.configureMockConnection(connection);
            recoveredSeller.connection = new ServerGamePacketListenerImpl(server, connection, recoveredSeller, cookie);
            check(server.getPlayerList().load(recoveredSeller).isPresent(), "Original supplier playerdata must load; no fixture balance is assigned");
            check(PlayerGuildFunds.balance(recoveredSeller) == fixture.getLong("supplier_gold"), "Original native supplier gold survived process restart");
            check(!recoveredSeller.isSpectator() && recoveredSeller.distanceToSqr(station.getCenter()) < 160 * 160,
                    "The original saved supplier position provides the same native presence observer");
            // Reconnect the original saved supplier just as the first JVM added
            // that player. Native presence deliberately dematerializes workers
            // without a nearby observer; resume must not replace their bodies.
            level.addNewPlayer(recoveredSeller);
            report.put("same_native_world", true); report.put("exact_native_owners_loaded", true);
            report.put("exact_controller_checkpoint_loaded", true); report.put("supplier_playerdata_loaded", true);
            report.put("supplier_observer_loaded", level.players().contains(recoveredSeller));
            report.put("baseline_time", fixture.getLong("baseline_time")); report.put("interruption_time", fault.getLong("cut_time"));
            report.put("resume_owner_sha256", ownerHashes());
            verifyStartupLevelData();
        }

        void verifyStartupLevelData() throws Exception {
            var originalPath = directory.resolve("interrupted-native-files").resolve("level.dat");
            var loadedPath = world.resolve("level.dat");
            var original = read(originalPath); var loaded = read(loadedPath);
            var originalData = original.getCompound("Data"); var loadedData = loaded.getCompound("Data");
            check(originalData.contains("LastPlayed", Tag.TAG_LONG) && loadedData.contains("LastPlayed", Tag.TAG_LONG),
                    "Both original level.dat files retain their native last-played timestamp");
            long originalLastPlayed = originalData.getLong("LastPlayed"), loadedLastPlayed = loadedData.getLong("LastPlayed");
            check(originalLastPlayed > 0 && loadedLastPlayed >= originalLastPlayed,
                    "Dedicated startup may only advance its native last-played timestamp");
            originalData.remove("LastPlayed"); loadedData.remove("LastPlayed");
            check(original.equals(loaded), "Dedicated startup preserves every level.dat field except Data.LastPlayed");
            var retainedPath = directory.resolve("startup-level.nbt");
            Files.copy(loadedPath, retainedPath); force(retainedPath);
            check(sha(retainedPath).equals(sha(loadedPath)), "Retain the exact native post-startup level.dat bytes for review");
            report.put("level_dat_startup", Map.of("original_sha256", sha(originalPath), "loaded_sha256", sha(loadedPath),
                    "original_last_played", originalLastPlayed, "loaded_last_played", loadedLastPlayed,
                    "native_data_unchanged", true));
        }

        void compareReloadedController(BlockPos pos, CompoundTag expected) {
            var controller = level.getBlockEntity(pos);
            if (expected.isEmpty()) check(controller == null && level.getBlockState(pos).isAir(), "Uninstalled original bay stayed empty across restart");
            else check(controller != null && expected.equals(controller.saveWithFullMetadata(level.registryAccess())),
                    "Native controller reload preserves the exact persisted inventory, mana and custody markers at " + pos);
        }

        void observe() throws Exception {
            if (finished) return;
            check(SocietyServices.state(server).commerce() == commerce, "The original canonical commerce owner is never replaced");
            var data = SocietyServices.nativeData(server); var smith = data.getHunterProfile(hunter);
            check(smith != null, "The original specialist profile survives ordinary ticks");
            check(body.equals(smith.presenceEntityId), "The original specialist presence survives ordinary ticks: expected "
                    + body + ", actual " + smith.presenceEntityId);
            check(smith.marketGold == fixture.getLong("hunter_gold") && smith.xp == 0,
                    "The original specialist wallet and XP survive ordinary ticks: gold=" + smith.marketGold + ", xp=" + smith.xp);
            if (mode.equals("resume")) check(level.players().contains(recoveredSeller),
                    "The same reconnected supplier remains the ordinary native presence observer");
            var originalBody = level.getEntity(body);
            if (!(originalBody instanceof HunterEntity actor) || !actor.isAlive() || actor.isRemoved()) {
                check(!enabled && level.getGameTime() - began < 200, "Resume requires the original persisted native entity; it never spawns a replacement");
                return;
            }
            if (!enabled) {
                check(!WorkshopScheduler.enabled(), "The coordinator remains disabled until native identity reload is verified");
                report.put("original_body_loaded", true); report.put("original_body", body.toString());
                System.clearProperty(ENABLE);
                check(WorkshopScheduler.enabled(), "Original native recovery uses the production default without a JVM opt-in");
                enabled = true;
            }
            check(System.getProperty(ENABLE) == null && WorkshopScheduler.enabled(),
                    "The same original recovery continues under the production default");
            var snapshot = commerce.toTag();
            check(snapshot.getList("workshop_jobs", Tag.TAG_COMPOUND).size()
                            + snapshot.getList("workshop_closed", Tag.TAG_COMPOUND).size()
                            + snapshot.getList("workshop_fuel", Tag.TAG_COMPOUND).size() <= 4, "Existing bounded active transaction policy is unchanged");
            for (var value : snapshot.getList("workshop_transfers", Tag.TAG_COMPOUND))
                check(!((CompoundTag) value).getString("phase").equals("QUARANTINED"), "A positive native receipt must not be replaced by guessed recovery");
            for (var value : snapshot.getList("workshop_fuel", Tag.TAG_COMPOUND))
                check(!((CompoundTag) value).getString("phase").equals("QUARANTINED"), "A witnessed fuel receipt remains recoverable");
            captureJob(snapshot);
            var power = level.getBlockEntity(pylon);
            if (power != null) peakMana = Math.max(peakMana, NativeForgePowerGameTests.integer(power, "storedMana"));
            check(commerce.payments().isEmpty(), "Restart never manufactures payments or refunds");
            if (mode.equals("fault")) {
                check(level.getGameTime() - began < 2800, "The requested actual interruption boundary was not reached: " + cut);
                return;
            }
            if (cut.equals("furnishing_intent")) {
                verifyBlocked(snapshot);
                if (level.getGameTime() - began >= 400) finish("protected_incomplete_furnishing");
                return;
            }
            boolean complete = job != null && commerce.lot(job) != null && commerce.lot(job).status == CommerceState.LotStatus.STORED
                    && commerce.productionEvidence(production).isPresent() && ACTIVE.stream().noneMatch(snapshot::contains);
            if (complete) {
                verifyComplete();
                // The controller/Society checkpoint may be newer than level.dat.
                // Keep observing the exact settled originals through ordinary
                // native clock catch-up, then another full replay-control window.
                // In particular, released markers need no further work and can
                // reopen before the older world clock reaches their saved cut.
                if (completed < 0) completed = Math.max(level.getGameTime(), fault.getLong("cut_time"));
                if (level.getGameTime() - completed >= 300) finish("completed_exactly_once");
            }
            check(level.getGameTime() - began < 5500, "Native recovery deadline without setting world time: " + snapshot);
        }

        void captureJob(CompoundTag snapshot) {
            for (var key : List.of("workshop_jobs", "workshop_closed")) for (var value : snapshot.getList(key, Tag.TAG_COMPOUND)) {
                var row = (CompoundTag) value; var candidate = row.getUUID(key.equals("workshop_jobs") ? "id" : "job");
                check(row.getUUID("hunter").equals(hunter), "All work and output belong to the original specialist");
                if (job == null) job = candidate;
                else check(job.equals(candidate), "Restart never issues a second reservation identity");
            }
        }

        void checkpoint(String owner, ServerLevel at, boolean success, long nanos) {
            try {
                if (!armed || at != level || finished) return;
                check(checkpoints.size() < 256, "Bounded checkpoint observation budget");
                checkpoints.add(Map.of("owner", owner, "tick", level.getGameTime(), "success", success, "nanos", nanos));
                if (!success || !mode.equals("fault")) return;
                var snapshot = commerce.toTag(); captureJob(snapshot);
                var fuels = snapshot.getList("workshop_fuel", Tag.TAG_COMPOUND);
                var transfers = snapshot.getList("workshop_transfers", Tag.TAG_COMPOUND);
                var closed = snapshot.getList("workshop_closed", Tag.TAG_COMPOUND);
                var sites = snapshot.getList("workshop_furnishings", Tag.TAG_COMPOUND);
                var anvil = level.getBlockEntity(station); var power = level.getBlockEntity(pylon);
                var a = anvil == null ? new CompoundTag() : anvil.getPersistentData();
                var p = power == null ? new CompoundTag() : power.getPersistentData();
                boolean matches = switch (cut) {
                    case "furnishing_intent" -> owner.equals("society") && sites.size() == 1 && !sites.getCompound(0).getBoolean("complete")
                            && anvil == null && power == null && fuels.isEmpty() && transfers.isEmpty();
                    case "fuel_witness" -> owner.equals("machines") && fuels.size() == 1 && fuels.getCompound(0).getString("phase").equals("INTENT")
                            && p.hasUUID("huntersgates_workshop_fuel_inserted")
                            && p.getUUID("huntersgates_workshop_fuel_inserted").equals(fuels.getCompound(0).getUUID("id"));
                    case "staged_witness" -> owner.equals("machines") && transfers.size() == 1 && transfers.getCompound(0).getString("phase").equals("INTENT")
                            && a.hasUUID("huntersgates_workshop_staged") && a.getUUID("huntersgates_workshop_staged").equals(transfers.getCompound(0).getUUID("job"));
                    case "collecting_intent" -> owner.equals("society") && transfers.size() == 1 && transfers.getCompound(0).getString("phase").equals("COLLECTING")
                            && !a.contains("huntersgates_workshop_capture");
                    case "capture_witness" -> owner.equals("machines") && transfers.size() == 1 && transfers.getCompound(0).getString("phase").equals("COLLECTING")
                            && a.contains("huntersgates_workshop_capture", Tag.TAG_COMPOUND);
                    case "released_markers" -> owner.equals("machines") && closed.size() == 1 && anvil != null && power != null
                            && MARKERS.stream().noneMatch(a::contains) && MARKERS.stream().noneMatch(p::contains);
                    default -> false;
                };
                if (!matches) return;
                if (!transfers.isEmpty()) peakMana = Math.max(peakMana, transfers.getCompound(0).getInt("initial_mana"));
                fault = new CompoundTag(); fault.putString("run", run); fault.putString("cut", cut);
                fault.putLong("cut_time", level.getGameTime()); fault.putInt("peak_mana", peakMana);
                fault.put("commerce", snapshot); if (job != null) fault.putUUID("job", job);
                check(read(societyPath()).getCompound("data").getCompound(SocietyServicesStorage.TAG_KEY).getCompound("commerce").equals(snapshot),
                        "Interruption occurs after exact native Society readback, before publishing a later phase");
                fault.put("disk_anvil", diskController(station)); fault.put("disk_pylon", diskController(pylon));
                if (owner.equals("machines")) {
                    check(fault.getCompound("disk_anvil").equals(anvil.saveWithFullMetadata(level.registryAccess()))
                                    && fault.getCompound("disk_pylon").equals(power.saveWithFullMetadata(level.registryAccess())),
                            "The positive machine witness exists in the actual native region checkpoint");
                }
                writeNbt(directory.resolve("fault.nbt"), fault);
                report.put("status", "interrupted_at_verified_barrier"); report.put("interruption_time", level.getGameTime());
                report.put("checkpoint_owner", owner); report.put("halt_code", 73); report.put("graceful_shutdown", false);
                report.put("fault_owner_sha256", ownerHashes()); report.put("original_body", body.toString());
                report.put("original_hunter", hunter.toString()); report.put("original_supplier", seller.toString());
                if (job != null) report.put("original_job", job.toString());
                report.put("original_lots", fixture.getList("originals", Tag.TAG_COMPOUND).stream()
                        .map(row -> ((CompoundTag) row).getUUID("id").toString()).toList());
                report.put("peak_mana", peakMana); report.put("fault_nbt_sha256", sha(directory.resolve("fault.nbt")));
                writeReport();
                // Intentionally bypass all native shutdown hooks, GameTest fixture
                // teardown and final saves. The next JVM must load existing files.
                Runtime.getRuntime().halt(73);
            } catch (Throwable failure) { fail(failure); }
        }

        void verifyBlocked(CompoundTag snapshot) {
            check(level.getBlockState(station).isAir() && level.getBlockState(pylon).isAir()
                            && commerce.productionEvidence(production).isEmpty() && ACTIVE.stream().noneMatch(snapshot::contains),
                    "Incomplete furnishing never installs another bay, consumes stock or claims output after restart");
            var sites = snapshot.getList("workshop_furnishings", Tag.TAG_COMPOUND);
            check(sites.size() == 1 && !sites.getCompound(0).getBoolean("complete"), "The original incomplete installation receipt stays protected");
            check(!WorkshopScheduler.mayTransferCityWorkshop(server, "f/0/0/workshop/0") && commerce.lots().size() == 3,
                    "The incomplete civic site cannot be sold or replaced");
            for (var value : fixture.getList("originals", Tag.TAG_COMPOUND)) {
                var row = (CompoundTag) value; var lot = commerce.lot(row.getUUID("id"));
                check(lot != null && lot.owner.equals(CommerceState.Owner.hunter(hunter)) && lot.stockCountry == 0
                                && lot.status == CommerceState.LotStatus.STORED && lot.stack.equals(row.getCompound("stack")),
                        "Every exact paid original remains in its original owned lot without refund or duplication");
            }
        }

        void verifyComplete() throws Exception {
            var output = commerce.lot(job); var originals = fixture.getList("originals", Tag.TAG_COMPOUND);
            var material = commerce.lot(originals.getCompound(0).getUUID("id"));
            var pattern = commerce.lot(originals.getCompound(1).getUUID("id"));
            var expectedMaterial = ItemStack.parseOptional(level.registryAccess(), originals.getCompound(0).getCompound("stack")).copyWithCount(1);
            check(material != null && material.status == CommerceState.LotStatus.STORED
                            && ItemStack.matches(expectedMaterial, ItemStack.parseOptional(level.registryAccess(), material.stack))
                            && pattern != null && pattern.status == CommerceState.LotStatus.STORED
                            && pattern.stack.equals(originals.getCompound(1).getCompound("stack"))
                            && commerce.lot(originals.getCompound(2).getUUID("id")) == null && commerce.lots().size() == 3,
                    "Exactly two original ingots and one original crystal are consumed; surplus and reusable pattern return once");
            for (var lot : commerce.lots()) check(lot.owner.equals(CommerceState.Owner.hunter(hunter)) && lot.stockCountry == 0,
                    "All recovered lots retain their original owner and country");
            var actualOutput = ItemStack.parseOptional(level.registryAccess(), output.stack);
            check(output.status == CommerceState.LotStatus.STORED && actualOutput.getCount() == 1
                            && actualOutput.is(BuiltInRegistries.ITEM.get(ResourceLocation.parse(stage.output())))
                            && commerce.productionEvidence(production).orElseThrow().completedOrders() == 1,
                    "Only one actual native output and one original production receipt can be released");
            var power = level.getBlockEntity(pylon); var anvil = level.getBlockEntity(station);
            check(power != null && anvil != null && peakMana >= stage.mana()
                            && NativeForgePowerGameTests.integer(power, "storedMana") == peakMana - stage.mana(),
                    "Actual native mana after restart equals the single observed crystal charge minus one recipe cost");
            for (var controller : List.of(anvil, power)) {
                var inventory = NativeForgePowerGameTests.stationInventory(controller);
                for (int slot = 0; slot < inventory.getSlots(); slot++) check(inventory.getStackInSlot(slot).isEmpty(), "No original remains duplicated inside a released controller");
                check(MARKERS.stream().noneMatch(controller.getPersistentData()::contains), "Only matching native custody markers were removed");
            }
            check(!WorkshopAccess.denies(level, station, false) && !WorkshopAccess.denies(level, pylon, false)
                            && WorkshopScheduler.mayTransferCityWorkshop(server, "f/0/0/workshop/0"), "Native reconciliation reopens the original empty civic site");
        }

        void finish(String outcome) throws Exception {
            check(mode.equals("resume") && enabled, "Only a recovered original body may reach a final verdict");
            check(PlayerGuildFunds.balance(recoveredSeller) == fixture.getLong("supplier_gold"), "Supplier wallet remains original after all recovery ticks");
            SocietyServices.nativeData(server).setDirty();
            server.saveEverything(true, true, true); IOUtilities.waitUntilIOWorkerComplete();
            check(read(societyPath()).getCompound("data").getCompound(SocietyServicesStorage.TAG_KEY).getCompound("commerce").equals(commerce.toTag()),
                    "Final native Society disk records exactly the asserted custody outcome");
            var result = new CompoundTag(); result.put("commerce", commerce.toTag());
            result.put("anvil", diskController(station)); result.put("pylon", diskController(pylon));
            result.putString("run", run); result.putString("outcome", outcome); result.putLong("finished_tick", level.getGameTime());
            writeNbt(directory.resolve("result.nbt"), result);
            report.put("status", "passed"); report.put("outcome", outcome); report.put("finished_tick", level.getGameTime());
            report.put("observed_resume_ticks", level.getGameTime() - began);
            report.put("no_replay_ticks", completed < 0 ? 400 : level.getGameTime() - completed);
            report.put("original_hunter", hunter.toString()); report.put("original_supplier", seller.toString());
            if (job != null) report.put("original_job", job.toString());
            report.put("original_lots", fixture.getList("originals", Tag.TAG_COMPOUND).stream().map(row -> ((CompoundTag) row).getUUID("id").toString()).toList());
            report.put("hunter_gold", SocietyServices.nativeData(server).getHunterProfile(hunter).marketGold);
            report.put("supplier_gold", PlayerGuildFunds.balance(recoveredSeller)); report.put("combat_xp", 0);
            report.put("production_count", commerce.productionEvidence(production).map(IndustrialKnowledge.Evidence::completedOrders).orElse(0L));
            report.put("peak_mana", peakMana); report.put("recipe_mana", stage.mana());
            report.put("remaining_mana", level.getBlockEntity(pylon) == null ? 0 : NativeForgePowerGameTests.integer(level.getBlockEntity(pylon), "storedMana"));
            report.put("verified_pre_shutdown_owner_sha256", ownerHashes()); report.put("result_nbt_sha256", sha(directory.resolve("result.nbt")));
            finished = true; writeReport(); helper.succeed();
        }

        void fail(Throwable failure) {
            if (failure == null) failure = new AssertionError("Unknown restart failure");
            failure.printStackTrace(); report.put("status", "failed"); report.put("failure", failure.toString());
            report.put("failure_tick", level.getGameTime());
            try { writeReport(); } catch (Exception error) { failure.addSuppressed(error); }
            Runtime.getRuntime().halt(74);
        }

        CompoundTag diskController(BlockPos pos) throws Exception {
            var chunk = level.getChunkSource().chunkMap.read(new ChunkPos(pos)).get(10, TimeUnit.SECONDS).orElseThrow();
            CompoundTag result = null;
            for (var value : chunk.getList("block_entities", Tag.TAG_COMPOUND)) {
                var row = (CompoundTag) value;
                if (row.getInt("x") == pos.getX() && row.getInt("y") == pos.getY() && row.getInt("z") == pos.getZ()) {
                    check(result == null, "One actual native controller per saved position"); result = row.copy(); result.remove("keepPacked");
                }
            }
            return result == null ? new CompoundTag() : result;
        }

        String societyName() {
            var data = SocietyServices.nativeData(server);
            var names = ((WorkshopDataStorageAccessor) (Object) level.getDataStorage()).huntersgates$cachedData().entrySet().stream()
                    .filter(entry -> entry.getValue() == data).map(Map.Entry::getKey).toList();
            check(names.size() == 1, "Exactly one actual native Society file owns the transaction"); return names.getFirst();
        }
        Path societyPath() { return ownerFile(societyName()); }
        Path ownerFile(String name) { return ((WorkshopDataStorageAccessor) (Object) level.getDataStorage()).huntersgates$dataFile(name).toPath(); }
        Map<String, String> ownerHashes() throws Exception {
            var hashes = new LinkedHashMap<String, String>();
            for (var path : List.of(world.resolve("level.dat"), societyPath(), ownerFile(CountrySavedData.NAME),
                    ownerFile(InfrastructureSavedData.NAME), ownerFile(ModernWorldSavedData.NAME),
                    world.resolve("playerdata").resolve(seller + ".dat")))
                hashes.put(world.relativize(path.toAbsolutePath().normalize()).toString().replace('\\', '/'), sha(path));
            var chunk = new ChunkPos(station);
            String region = "r." + chunk.getRegionX() + "." + chunk.getRegionZ() + ".mca";
            for (var folder : List.of("region", "entities")) {
                var path = world.resolve(folder).resolve(region);
                hashes.put(folder + "/" + region, sha(path));
            }
            return hashes;
        }
        void writeReport() throws Exception {
            report.put("reported_at", Instant.now().toString());
            var path = directory.resolve(mode + "-result.json");
            Files.writeString(path, new GsonBuilder().setPrettyPrinting().create().toJson(report) + "\n"); force(path);
        }
    }

    private static PlayerDataStorage playerStorage(MinecraftServer server) throws Exception {
        var field = PlayerList.class.getDeclaredField("playerIo"); field.setAccessible(true); return (PlayerDataStorage) field.get(server.getPlayerList());
    }
    private static CompoundTag read(Path path) throws Exception { return NbtIo.readCompressed(path, NbtAccounter.create(NBT_BUDGET)); }
    private static void writeNbt(Path path, CompoundTag value) throws Exception { NbtIo.writeCompressed(value, path); force(path); }
    private static void force(Path path) throws Exception { try (var channel = FileChannel.open(path, StandardOpenOption.WRITE)) { channel.force(true); } }
    private static String sha(Path path) throws Exception { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path))); }
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
