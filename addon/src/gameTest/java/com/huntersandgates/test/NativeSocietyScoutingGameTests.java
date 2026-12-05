package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.evolution.EvolutionPolicy;
import com.huntersandgates.evolution.EvolutionPolicyServer;
import com.huntersandgates.immersion.GateScannerService;
import com.huntersandgates.immersion.ProfessionDutyService;
import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.NativeGrowthState;
import com.huntersandgates.society.NativeSocietyGrowthBridge;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.huntersandgates.society.SocietyServicesState;
import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.life.LifeState;
import com.huntersandgates.society.mixin.WorkshopDataStorageAccessor;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.guild.NpcGuildBootstrap;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import com.nexshey.huntersociety.reputation.HunterReputationManager;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.common.IOUtilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.entity.HunterEntity;
import net.solocraft.init.SololevelingModEntities;

/**
 * Native local survey component acceptance. A controlled original Association
 * inspector, office assignment, four real portal factories and a clear local
 * workspace are prerequisites. Each later work opportunity advances the real
 * native cycle once through nextSimulationCycle; this is not elapsed-day,
 * autonomous regional discovery, first-ever Gate discovery, or restart proof.
 * No work count, survey receipt, XP or native progression award is assigned.
 */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyScoutingGameTests {
    private static final String BATCH = "huntersgates_native_scouting";
    private static final List<Fixture> ACTIVE = new ArrayList<>();

    @BeforeBatch(batch = BATCH)
    public static void prepare(ServerLevel level) {
        NativeSocietyGateRightsGameTests.loadTheActualCivicFixtureRegion(level);
    }

    @AfterBatch(batch = BATCH)
    public static void cleanup(ServerLevel level) {
        for (var fixture : List.copyOf(ACTIVE)) fixture.closeUnchecked();
        NativeSocietyGateRightsGameTests.restoreTheFixtureRegionTickets(level);
    }

    @GameTest(template = "empty", batch = BATCH, timeoutTicks = 12_000)
    public static void actualLocalInspectorWorkRetainsDistinctPausedAndReloadedGateSurveys(GameTestHelper helper) {
        open(helper, 9_000);
    }

    private static void open(GameTestHelper helper, int remaining) {
        var level = helper.getLevel();
        var data = HunterSocietySavedData.get(level.getServer().overworld());
        var countries = new CountryState(56, new CountryConfig(1, 65_536, 0));
        var city = countries.country(0).cities().getFirst();
        var center = new ChunkPos(new BlockPos(city.x(), 80, city.z()));
        boolean ready = true;
        for (int x = center.x - 1; x <= center.x + 1; x++)
            for (int z = center.z - 1; z <= center.z + 1; z++)
                ready &= level.areEntitiesLoaded(ChunkPos.asLong(x, z))
                        && level.isPositionEntityTicking(new ChunkPos(x, z).getMiddleBlockPosition(80));
        if (!ready || !NpcGuildBootstrap.isComplete(level.getServer())
                || !data.isWorldAgeInitialized() || data.getInitialWorldDay() != -1) {
            helper.assertTrue(remaining > 0, "Native owners and actual entity-ticking chunks settle before survey setup");
            helper.runAfterDelay(1, () -> open(helper, remaining - 1));
            return;
        }
        try {
            var fixture = new Fixture(helper);
            ACTIVE.add(fixture);
            fixture.start();
            fixture.awaitAdoption(1_000);
        } catch (Exception failure) {
            throw new IllegalStateException(failure);
        }
    }

    private static final class Fixture implements AutoCloseable {
        final GameTestHelper helper;
        final NativeSocietyGateRightsGameTests.Fixture base;
        final Path directory;
        final Map<String, Object> report = new LinkedHashMap<>();
        final Map<String, Object> phases = new LinkedHashMap<>();
        final Map<EvolutionPolicy.Feature, Boolean> previous = new EnumMap<>(EvolutionPolicy.Feature.class);
        final UUID hunter = newInspectorIdentity();
        HunterEntity body;
        TestHunters viewer;
        boolean closed;

        private static UUID newInspectorIdentity() {
            // The original civic reconciler assigns Association departments by
            // this native identity rule. Supply a compatible new fixture actor;
            // the ordinary reconciliation during growth adoption remains active.
            for (int attempt = 0; attempt < 128; attempt++) {
                var id = UUID.randomUUID();
                if (Math.floorMod(id.hashCode(), 5) == 2) return id;
            }
            throw new IllegalStateException("No original Gate-inspection fixture identity was selected within the bound");
        }

        Fixture(GameTestHelper helper) throws Exception {
            this.helper = helper;
            base = new NativeSocietyGateRightsGameTests.Fixture(helper);
            directory = Path.of("native-scouting-evidence", "inspector-" + hunter).toAbsolutePath();
            Files.createDirectories(directory);
            for (var feature : List.of(EvolutionPolicy.Feature.NPC_GROWTH, EvolutionPolicy.Feature.NPC_SCOUTING))
                previous.put(feature, EvolutionPolicyServer.enabled(base.server, feature));
            report.put("schema", 1);
            report.put("status", "running");
            report.put("kind", "original-native-file-snapshots");
            report.put("hunter", hunter.toString());
            report.put("pid", ProcessHandle.current().pid());
            report.put("natural_society_cycle_cadence_qualified", false);
            report.put("process_restart_claimed", false);
            report.put("first_world_discovery_claimed", false);
            report.put("phases", phases);
            report.put("setup", "Controlled original Association inspector, real active public office, original portal entities and a cleared local workspace. Body gravity and AI are disabled only as disclosed fixture prerequisites; no survey, work count or XP is assigned.");
            report.put("consumer_prerequisite", "Each later opportunity calls the original nextSimulationCycle once. All observations use the actual original professional-work owner and real native body/Gate lookup; this does not qualify elapsed native daily scheduling or autonomous regional travel.");
            write();
        }

        SocietyServicesState services() { return ((SocietyServicesCarrier) (Object) base.data).hg$getServices(); }
        SocietyHunterProfile profile() { return base.data.getHunterProfile(hunter); }
        NativeGrowthState growth() { return ((NativeGrowthCarrier) (Object) profile()).hg$getGrowth(); }
        long now() { return base.server.overworld().getGameTime(); }
        void check(boolean good, String message) { helper.assertTrue(good, message); }
        void option(EvolutionPolicy.Feature feature, boolean enabled) {
            var view = EvolutionPolicyServer.snapshot(base.server);
            if (view.policy().enabled(feature) != enabled)
                EvolutionPolicyServer.edit(base.server.createCommandSourceStack().withPermission(4),
                        view.policy().revision(), feature, enabled);
        }

        void start() {
            option(EvolutionPolicy.Feature.NPC_GROWTH, true);
            option(EvolutionPolicy.Feature.NPC_SCOUTING, true);
            var p = new SocietyHunterProfile(hunter, null, "Native survey inspector", "E", "Fighter");
            p.createdCycle = base.cycle();
            p.level = 1; p.potential = 50; p.awakeningPower = 100; p.powerCeiling = 200;
            HunterReputationManager.ensureNpcDossier(p);
            p.markIndependent();
            HunterProgressionRules.recalculatePower(p);
            base.data.putHunterProfile(p);
            NativeSocietyGrowthBridge.enroll(p);
            services().life().enroll(hunter, LifeState.Career.ASSOCIATION, LifeState.Specialty.GENERAL,
                    "Local survey fixture", false, 25, false, base.cycle(), 0, 0);
            base.countries.enroll(hunter, false, "", base.fixtureOrigin.getX(), base.fixtureOrigin.getZ(),
                    true, null, base.cycle());
            base.state.observe(hunter, false, p.name, 0, "E", CivicState.LicenseStatus.ACTIVE, base.cycle());
            check(base.state.assignStaff(0, CivicState.Department.GATES, hunter), "The actual original office assigns this inspector");
            ProfessionDutyService.observeDaily(base.server, base.data, hunter, base.cycle());
            check(services().life().person(hunter).workDays() == 0,
                    "An offscreen inspector has no completed physical assessment");
            base.data.setDirty();
        }

        void awaitAdoption(int remaining) {
            helper.runAfterDelay(1, () -> {
                if (closed) return;
                try {
                    if (growth() == null || growth().evolution() == null) {
                        check(remaining > 0, "The ordinary bounded reconciliation adopts this settled native actor");
                        awaitAdoption(remaining - 1);
                        return;
                    }
                    exercise();
                    report.put("status", "passed"); write(); close(); helper.succeed();
                } catch (Throwable failure) {
                    report.put("status", "failed"); report.put("failure", failure.toString());
                    try { if (body != null) snapshot("failure-native"); }
                    catch (Exception observation) { failure.addSuppressed(observation); }
                    try { write(); close(); } catch (Exception cleanup) { failure.addSuppressed(cleanup); }
                    throw failure instanceof RuntimeException r ? r : new IllegalStateException(failure);
                }
            });
        }

        void exercise() throws Exception {
            check(NativeSocietyGrowthBridge.evolutionGrowthActive(base.server, profile()),
                    "Original native settings and the adopted NPC option admit this real actor");
            check(growth().evolution().scouting() == null && profile().level == 1 && profile().xp == 0,
                    "The settled native baseline contains no survey or credited inspection");
            var level = base.server.overworld();
            for (int x = -2; x <= 9; x++) for (int z = -3; z <= 3; z++) for (int y = -1; y <= 4; y++)
                level.setBlockAndUpdate(base.fixtureOrigin.offset(x, y, z),
                        y == -1 ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState());
            var gates = new ArrayList<Entity>();
            for (int i = 0; i < 4; i++) gates.add(base.gate());
            body = (HunterEntity) SololevelingModEntities.HUNTER.get().create(level);
            check(body != null, "The original native inspector entity factory is available");
            body.setNoGravity(true); body.setNoAi(true); body.setPersistenceRequired();
            near(gates.getFirst());
            HunterPresenceManager.syncIdentity(profile(), body, now());
            check(level.addFreshEntity(body), "The original body enters the real native entity lookup");
            profile().presenceEntityId = body.getUUID();
            profile().presenceAnchored = true; profile().presenceAmbient = false;
            profile().presenceX = body.getX(); profile().presenceY = body.getY(); profile().presenceZ = body.getZ();
            profile().presenceLastSeenTick = now(); profile().presenceExpiresTick = 0;
            viewer = base.player(false);
            report.put("body", body.getUUID().toString());
            report.put("gates", gates.stream().map(e -> e.getUUID().toString()).toList());
            var nativeGateTags = gates.stream().map(e -> e.getPersistentData().copy()).toList();
            var initial = growth();
            var reading = GateScannerService.readTarget(viewer.player, gates.getFirst());
            NativeSocietyGrowthBridge.gateSurveyStatus(base.server, hunter);
            var scan = new LinkedHashMap<String, Object>();
            scan.put("reading", reading); scan.put("growth_unchanged", growth().equals(initial));
            scan.put("work_days", services().life().person(hunter).workDays());
            scan.put("viewer_alive", viewer.player.isAlive()); scan.put("viewer_removed", viewer.player.isRemoved());
            scan.put("viewer_spectator", viewer.player.isSpectator());
            scan.put("viewer_dimension", viewer.player.level().dimension().location().toString());
            scan.put("gate_dimension", gates.getFirst().level().dimension().location().toString());
            scan.put("same_level", viewer.player.level() == gates.getFirst().level());
            scan.put("distance_squared", viewer.player.distanceToSqr(gates.getFirst()));
            scan.put("viewer_position", List.of(viewer.player.getX(), viewer.player.getY(), viewer.player.getZ()));
            scan.put("gate_position", List.of(gates.getFirst().getX(), gates.getFirst().getY(), gates.getFirst().getZ()));
            scan.put("gate_removed", gates.getFirst().isRemoved());
            scan.put("gate_current", level.getEntity(gates.getFirst().getUUID()) == gates.getFirst());
            scan.put("gate_deployable", net.solocraft.guild.GuildGateHelper.isDeployableGate(gates.getFirst()));
            int nativeGateRank = com.nexshey.huntersociety.compat.DungeonExpansionCompatibility.gateRank(gates.getFirst());
            scan.put("native_gate_rank", nativeGateRank);
            report.put("read_only_scan", scan);
            snapshot("baseline");
            check(nativeGateRank == 3 && reading.equals("Gate scanner: estimated C-rank.") && growth().equals(initial)
                            && services().life().person(hunter).workDays() == 0,
                    "Read-only scanner and owner status do not consume work or grant learning: " + scan);

            inspect(gates.get(0), false, 1, 1, 4, 200); snapshot("inspected-a");
            var first = growth();
            ProfessionDutyService.observeDaily(base.server, base.data, hunter, base.cycle());
            check(growth().equals(first) && services().life().person(hunter).workDays() == 1,
                    "The original work cursor rejects a repeated observation in the same cycle");
            snapshot("same-cycle-replay");
            inspect(gates.get(0), true, 2, 1, 4, 200); snapshot("revisited-a");
            inspect(gates.get(1), true, 3, 2, 8, 400); snapshot("inspected-b");
            inspect(gates.get(0), true, 4, 2, 8, 400); snapshot("revisited-a-again");
            option(EvolutionPolicy.Feature.NPC_SCOUTING, false);
            inspect(gates.get(2), true, 5, 3, 8, 400); snapshot("paused-c");
            option(EvolutionPolicy.Feature.NPC_SCOUTING, true);
            inspect(gates.get(2), true, 6, 3, 8, 400); snapshot("resumed-c");
            inspect(gates.get(3), true, 7, 4, 12, 600); snapshot("inspected-d");
            reopen("inspected-d"); snapshot("file-reopened");
            inspect(gates.get(3), true, 8, 4, 12, 600); snapshot("replayed-after-reopen");

            for (int i = 0; i < gates.size(); i++)
                check(nativeGateTags.get(i).equals(gates.get(i).getPersistentData()),
                        "A local survey never modifies the original Gate, custody, entry permission or rewards");
            check(services().civic().news().isEmpty(), "Private survey history does not invent public news");
            var before = growth(); int work = services().life().person(hunter).workDays();
            services().civic().removeStaff(hunter); base.data.nextSimulationCycle();
            ProfessionDutyService.observeDaily(base.server, base.data, hunter, base.cycle());
            check(growth().equals(before) && services().life().person(hunter).workDays() == work,
                    "A revoked native office cannot retain survey authority");
            snapshot("revoked-office");
        }

        void near(Entity gate) {
            body.setPos(gate.getX(), gate.getY(), gate.getZ() - 1);
        }

        void inspect(Entity gate, boolean nextCycle, int work, int count, long xp, int fraction) {
            if (nextCycle) base.data.nextSimulationCycle();
            near(gate);
            check(base.server.overworld().getEntity(body.getUUID()) == body
                            && HunterPresenceManager.profileFor(base.data, body) == profile()
                            && body.hasLineOfSight(gate)
                            && base.server.overworld().isPositionEntityTicking(body.blockPosition())
                            && base.server.overworld().isPositionEntityTicking(gate.blockPosition()),
                    "The original current body can actually observe the original ticking local Gate");
            ProfessionDutyService.observeDaily(base.server, base.data, hunter, base.cycle());
            var source = growth().evolution().scouting();
            check(source != null && source.gates().size() == count && source.latest().gate().equals(gate.getUUID())
                            && source.latest().body().equals(body.getUUID()) && source.latest().cycle() == base.cycle()
                            && source.latest().threat() == 3
                            && services().life().person(hunter).workDays() == work
                            && services().life().person(hunter).lastWorkCycle() == base.cycle(),
                    "Only completed original inspector work records this actual Gate identity");
            check(profile().level == 1 && profile().xp == xp
                            && growth().evolution().progress().xp().longValueExact() == xp
                            && growth().evolution().progress().fractionalXp() == fraction
                            && profile().trainingSessions == 0 && profile().raids == 0 && profile().wins == 0,
                    "Distinct prospective enabled surveys use the sole original XP owner without invented training or raid counters");
        }

        @SuppressWarnings("unchecked")
        void reopen(String phase) throws Exception {
            var expected = growth(); var old = profile();
            var field = HunterSocietySavedData.class.getDeclaredField("FACTORY"); field.setAccessible(true);
            var factory = (SavedData.Factory<HunterSocietySavedData>) field.get(null);
            var storage = new DimensionDataStorage(directory.resolve(phase).resolve("data").toFile(),
                    DataFixers.getDataFixer(), base.server.registryAccess());
            var reopened = storage.get(factory, "hunter_society");
            check(reopened != null && reopened.getSimulationCycle() == base.cycle()
                            && ((SocietyServicesCarrier) (Object) reopened).hg$getQuarantinedServices() == null,
                    "The actual original SavedData factory accepts the saved owner and work cursor");
            var restored = reopened.getHunterProfile(hunter);
            check(restored != null && restored != old && expected.equals(((NativeGrowthCarrier) (Object) restored).hg$getGrowth())
                            && ((NativeGrowthCarrier) (Object) restored).hg$getQuarantinedGrowth() == null,
                    "The original file loader preserves exact progression, distinct Gate history and consumed pause");
            base.data.putHunterProfile(restored);
            ((SocietyServicesCarrier) (Object) base.data).hg$setServices(((SocietyServicesCarrier) (Object) reopened).hg$getServices());
            base.data.setDirty();
            check(HunterPresenceManager.profileFor(base.data, body) == restored,
                    "The actual native identity lookup resolves the reloaded canonical owner");
        }

        void snapshot(String name) throws Exception {
            base.data.setDirty(); CountryServer.data(base.server).setDirty();
            base.server.saveEverything(false, true, true); IOUtilities.waitUntilIOWorkerComplete();
            var destination = directory.resolve(name); Files.createDirectory(destination);
            var files = new LinkedHashMap<String, String>();
            var world = base.server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
            copy(world, world.resolve("level.dat"), destination, files);
            copy(world, ownerFile(base.data), destination, files);
            copy(world, world.resolve("data/huntersgates_evolution_policy.dat"), destination, files);
            var regions = new java.util.TreeSet<String>();
            for (Entity gate : base.gates) {
                var chunk = new ChunkPos(gate.blockPosition());
                regions.add("r." + chunk.getRegionX() + "." + chunk.getRegionZ() + ".mca");
            }
            for (String region : regions) {
                copy(world, world.resolve("region").resolve(region), destination, files);
                copy(world, world.resolve("entities").resolve(region), destination, files);
            }
            var row = new LinkedHashMap<String, Object>();
            row.put("game_time", now()); row.put("cycle", base.cycle()); row.put("native_files", files);
            phases.put(name, row); write();
        }

        Path ownerFile(Object owner) {
            var storage = (WorkshopDataStorageAccessor) (Object) base.server.overworld().getDataStorage();
            var names = storage.huntersgates$cachedData().entrySet().stream()
                    .filter(e -> e.getValue() == owner).map(Map.Entry::getKey).toList();
            check(names.size() == 1, "One original native SavedData filename owns the current profile and work history");
            return storage.huntersgates$dataFile(names.getFirst()).toPath().toAbsolutePath().normalize();
        }

        void copy(Path world, Path source, Path destination, Map<String, String> files) throws Exception {
            check(Files.isRegularFile(source) && source.startsWith(world), "The original save supplies the native file: " + source);
            String name = world.relativize(source).toString().replace('\\', '/');
            var target = destination.resolve(name); Files.createDirectories(target.getParent());
            Files.copy(source, target, StandardCopyOption.COPY_ATTRIBUTES);
            files.put(name, HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(target))));
        }

        void write() throws Exception {
            Files.writeString(directory.resolve("result.json"),
                    new GsonBuilder().setPrettyPrinting().serializeNulls().create().toJson(report) + "\n");
        }

        @Override public void close() throws Exception {
            if (closed) return;
            closed = true; ACTIVE.remove(this);
            try {
                if (body != null) body.discard();
                base.data.allHunterProfiles().removeIf(p -> p.hunterId.equals(hunter));
            } finally {
                previous.forEach(this::option); base.close();
            }
        }

        void closeUnchecked() {
            try { close(); } catch (Exception failure) { throw new IllegalStateException(failure); }
        }
    }
}
