package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonParser;
import com.huntersandgates.monster.MonsterSocietySavedData;
import com.huntersandgates.monster.MonsterSocietyState;
import com.huntersandgates.monster.EliteObjectives;
import com.huntersandgates.monster.intelligence.group.ColonyIntelligence;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.IOUtilities;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Test-only native disk migration. Aliases isolate these historical owner fixtures
 * from the live world's ecology; they are not a claim about a player's whole save. */
@EventBusSubscriber(modid = HuntersGatesTestMod.MOD_ID, value = Dist.DEDICATED_SERVER)
public final class MonsterSaveMigrationServer {
    private static final List<String> CASES = List.of("schema10-objectives", "schema10-intelligence", "schema11-both",
            "future-inner-schema", "truncated-inner-state");
    private static final Map<String, String> GOLDENS = Map.of(
            "schema10-objectives", "813821775f0caa7454902f1ba117dab43a4938629a1deb36c33b8386a103cff9",
            "schema10-intelligence", "924a962d978f80f85d7c0bd5078a2e3c10cb0fdbb58af9756706925f7c1269b0",
            "schema11-both", "864136625ec28672d786bdf6a0c03d33ddfbca571a05666bd534af0c6cf36cb5");
    private static final MonsterSocietyState.Region HOME = new MonsterSocietyState.Region(0, 0);
    private static final UUID COLONY = UUID.fromString("4c2224dd-2622-3554-8fc2-daca438e01df");
    private static final UUID INDIVIDUAL = UUID.fromString("1304f9da-d7c1-313c-8647-35be4023190f");
    private static final UUID LEASE = UUID.fromString("c319bff3-0a8b-3e9b-a03f-02525cc34a7a");
    private static final UUID MISSION = UUID.fromString("8436a284-5011-31e5-b30d-fca399763a22");
    private static final UUID EVENT = new UUID(76, 2), TARGET = new UUID(75, 1);
    private static final long OBSERVED = 1_752_100;
    private static Scenario active;
    private MonsterSaveMigrationServer() {}

    @SubscribeEvent public static void started(ServerStartedEvent event) {
        if (!Boolean.getBoolean("huntersgates.monsterSaveMigration")) return;
        try { active = new Scenario(event.getServer()); }
        catch (Throwable failure) { fail(failure); }
    }

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        if (active == null || active.finished || event.getServer() != active.server) return;
        try { active.tick(); }
        catch (Throwable failure) { fail(failure); }
    }

    private static void fail(Throwable failure) {
        failure.printStackTrace();
        try {
            Path directory = FMLPaths.GAMEDIR.get();
            String stage = System.getProperty("huntersgates.monsterSaveMigrationStage", "startup");
            Map<String, Object> result = active == null ? new LinkedHashMap<>() : active.report;
            result.put("status", "failed"); result.put("failure", failure.toString());
            result.put("stage", stage); result.put("pid", ProcessHandle.current().pid());
            write(directory.resolve(stage + "-result.json"), result);
        } catch (Exception secondary) { failure.addSuppressed(secondary); }
        Runtime.getRuntime().halt(74);
    }

    private static final class Scenario {
        final MinecraftServer server;
        final ServerLevel level;
        final Path directory, world;
        final String stage, run, source;
        final Map<String, Object> report = new LinkedHashMap<>();
        boolean seeded, finished;

        Scenario(MinecraftServer server) throws Exception {
            this.server = server; level = server.overworld();
            check(server.isSameThread(), "Native owner thread required");
            check(!Boolean.getBoolean("huntersgates.workshopRestart"), "Original workshop fixture must remain inactive");
            stage = System.getProperty("huntersgates.monsterSaveMigrationStage", "");
            run = System.getProperty("huntersgates.monsterSaveMigrationRun", "");
            source = System.getProperty("huntersgates.monsterSaveMigrationSource", "");
            check(List.of("seed", "migrate", "reopen").contains(stage), "Exact migration stage required");
            check(UUID.fromString(run).toString().equals(run) && source.matches("[0-9a-f]{40}"), "Exact run/source required");
            directory = FMLPaths.GAMEDIR.get().toAbsolutePath().normalize();
            world = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
            check(world.getParent().equals(directory) && world.getFileName().toString().equals("native-world"),
                    "Only the host's disposable native-world is in scope");
            check(Files.readString(directory.resolve("monster-migration-run.marker")).trim().equals(run), "Host run marker required");
            check(level.getSeed() == 107, "Historical fixtures use the actual native seed 107");
            var mods = new TreeMap<String, String>();
            ModList.get().getMods().forEach(mod -> mods.put(mod.getModId(), mod.getVersion().toString()));
            check(mods.keySet().containsAll(List.of("huntersgates", "huntersgates_test", "slrforge", "hunter_society")),
                    "Prepared full native owners must actually be loaded");
            report.put("schema", 1); report.put("stage", stage); report.put("run", run); report.put("source", source);
            report.put("pid", ProcessHandle.current().pid());
            report.put("process_started", ProcessHandle.current().info().startInstant().orElseThrow().toString());
            report.put("provider", world.getFileSystem().provider().getClass().getName());
            report.put("file_store", Files.getFileStore(world).type()); report.put("os", System.getProperty("os.name"));
            report.put("java", System.getProperty("java.version")); report.put("native_seed", level.getSeed());
            report.put("world", world.toString()); report.put("boot_time", level.getGameTime()); report.put("loaded_mods", mods);
            report.put("owner_scope", "fixture-only aliases through native overworld DimensionDataStorage and MonsterSocietySavedData");
            report.put("fixture_origin", "unchanged old-code serialized payloads wrapped by this test's native writer; not an old Minecraft world");
            report.put("golden_sha256", GOLDENS);
            for (var entry : GOLDENS.entrySet()) check(sha(golden(entry.getKey())).equals(entry.getValue()), "Original golden bytes required");
        }

        void tick() throws Exception {
            if (stage.equals("seed")) {
                if (!seeded) {
                    for (String name : CASES) {
                        check(!Files.exists(owner(name)), "Cannot reseed an existing native owner");
                        CompoundTag payload = legacyTag(name);
                        SavedData original = new SavedData() {
                            @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) { return payload.copy(); }
                        };
                        original.setDirty(); level.getDataStorage().set(alias(name), original);
                    }
                    save(); seeded = true;
                    report.put("status", "holding_actual_minecraft_lock"); report.put("owners", snapshots());
                    write(directory.resolve("seed-ready.json"), report);
                }
                Path stop = directory.resolve("stop-after-lock-check.marker");
                if (!Files.exists(stop)) return;
                check(Files.readString(stop).trim().equals(run), "Only the matching host may release the lock check");
                finish();
                return;
            }
            var input = JsonParser.parseString(Files.readString(directory.resolve(stage + "-input.json"))).getAsJsonObject();
            check(input.get("source").getAsString().equals(source) && input.get("run").getAsString().equals(run)
                    && input.get("stage").getAsString().equals(stage), "Exact original phase input required");
            var expected = input.getAsJsonObject("owner_sha256");
            check(expected.size() == CASES.size(), "Every original owner is required");
            Map<String, Object> checks = new LinkedHashMap<>();
            Map<String, String> inputs = new LinkedHashMap<>();
            for (String name : CASES) {
                String originalHash = sha(Files.readAllBytes(owner(name)));
                check(expected.get(name).getAsString().equals(originalHash), "Native owner changed before loader admission: " + name);
                inputs.put(name, originalHash);
                CompoundTag original = disk(name);
                byte[] prior = original.getByteArray("state");
                if (stage.equals("migrate")) check(original.equals(legacyTag(name)), "Original native legacy payload was replaced");
                else if (GOLDENS.containsKey(name)) check(ByteBuffer.wrap(prior).getInt() == 12, "Reopen requires actual schema 12 on disk");
                var loaded = level.getDataStorage().get(new SavedData.Factory<>(MonsterSocietySavedData::unreadable,
                        MonsterSocietySavedData::load, null), alias(name));
                check(loaded != null, "The native loader must open the existing owner, never create a replacement");
                if (GOLDENS.containsKey(name)) {
                    check(loaded.healthy(level.getSeed()) && !loaded.healthy(level.getSeed() ^ 1L), "Original world identity must remain healthy");
                    checks.put(name, historical(loaded.state(), name));
                } else {
                    check(!loaded.healthy(level.getSeed()), "Future/corrupt owner must stay quarantined");
                    boolean refused = false;
                    try { loaded.state(); } catch (IllegalStateException expectedFailure) { refused = true; }
                    check(refused && loaded.save(new CompoundTag(), level.registryAccess()).equals(original),
                            "Quarantine must preserve the complete original payload and refuse mutable state");
                    checks.put(name, Map.of("quarantined", true, "state_access_refused", true, "complete_payload_preserved", true));
                }
                loaded.setDirty();
            }
            report.put("input_owner_sha256", inputs); report.put("checks", checks);
            save();
            for (String name : CASES) {
                if (GOLDENS.containsKey(name)) {
                    byte[] stored = disk(name).getByteArray("state");
                    @SuppressWarnings("unchecked") var proof = (Map<String, Object>) checks.get(name);
                    check(ByteBuffer.wrap(stored).getInt() == 12 && sha(stored).equals(proof.get("canonical_state_sha256")),
                            "Actual native disk owner must contain the checked schema 12 state");
                } else check(disk(name).equals(legacyTag(name)), "Explicit native resave changed quarantined original data");
            }
            finish();
        }

        Map<String, Object> historical(MonsterSocietyState state, String name) throws Exception {
            boolean objectives = !name.equals("schema10-intelligence"), intelligence = !name.equals("schema10-objectives");
            check(state.seed() == 107 && state.completedDay() == 73 && state.colony(HOME).orElseThrow().id().equals(COLONY),
                    "Original colony, world and ecology day must survive");
            check(state.elite(HOME).orElseThrow().id().equals(INDIVIDUAL) && state.presence(HOME).orElseThrow().id().equals(LEASE),
                    "Original exceptional identity and presence lease must survive");
            check(state.objectives().individuals() == (objectives ? 1 : 0) && state.intelligence().groups() == (intelligence ? 1 : 0),
                    "Both divergent schema 10 layouts and the combined schema 11 ledger retain their own contents");
            if (objectives) check(state.objectives().current(INDIVIDUAL).orElseThrow().equals(
                    new EliteObjectives.Plan(INDIVIDUAL, HOME, 1, EliteObjectives.Goal.PURSUE_INTRUDER, EliteObjectives.Status.ACTIVE,
                            TARGET, new EliteObjectives.Point(8, 70, 8), OBSERVED, OBSERVED, OBSERVED, 225, 225, 1, 1, 0, -1))
                    && state.objectives().history(INDIVIDUAL).isEmpty(), "Every original objective field and its history must survive");
            var mission = state.expedition(HOME).orElseThrow();
            check(mission.id().equals(MISSION) && mission.departed() == 73 && mission.due() == 74
                    && mission.status().name().equals("OUTBOUND") && mission.departureElapsedTick() == 1_752_000,
                    "Original expedition and conservative legacy departure cutoff must survive");
            byte[] before = state.encode();
            // This is the fixture's persisted observation sample, not a claim that
            // native Living Time has been reconstructed from historical days.
            state.configureIntelligenceClock(Optional.of(new ColonyIntelligence.Clock(OBSERVED, 73)));
            if (intelligence) {
                var knowledge = state.groupKnowledge(HOME, OBSERVED).getFirst();
                check(state.groupKnowledge(HOME, OBSERVED).size() == 1 && knowledge.equals(new ColonyIntelligence.Knowledge(
                        EVENT, INDIVIDUAL, INDIVIDUAL, TARGET, "attack:beam", OBSERVED, 73, OBSERVED, 90, 1, 1, true,
                        ColonyIntelligence.Origin.LIVE_WITNESS)),
                        "Original fact, observation, delivery and exposure must survive");
                check(state.groupKnowledge(HOME, OBSERVED - 1).isEmpty(), "Migration cannot make knowledge visible earlier");
                check(!state.reportPresenceKnowledge(HOME, LEASE, INDIVIDUAL,
                        new ColonyIntelligence.Report(EVENT, INDIVIDUAL, TARGET, "attack:beam", OBSERVED, 90, true), OBSERVED),
                        "Original replay receipt must still refuse the duplicate");
            }
            var control = MonsterSocietyState.decode(state.encode());
            control.configureIntelligenceClock(Optional.of(new ColonyIntelligence.Clock(OBSERVED, 73)));
            check(control.reportPresenceKnowledge(HOME, LEASE, INDIVIDUAL,
                    new ColonyIntelligence.Report(new UUID(76, 3), INDIVIDUAL, TARGET, "another:fact", OBSERVED, 90, true), OBSERVED),
                    "Replay refusal must not be a vacuous unavailable-clock or broken-owner pass");
            check(Arrays.equals(before, state.encode()) && ByteBuffer.wrap(before).getInt() == 12,
                    "Read/replay checks must not rewrite any historical state");
            Map<String, Object> proof = new LinkedHashMap<>();
            proof.put("healthy", true); proof.put("colony", COLONY.toString()); proof.put("individual", INDIVIDUAL.toString());
            proof.put("lease", LEASE.toString()); proof.put("mission", MISSION.toString()); proof.put("completed_day", 73);
            proof.put("mission_status", "OUTBOUND"); proof.put("mission_departed_day", 73); proof.put("mission_due_day", 74);
            proof.put("departure_elapsed_tick", 1_752_000); proof.put("objectives", objectives); proof.put("intelligence", intelligence);
            proof.put("original_objective_exact", objectives); proof.put("original_fact_exact", intelligence);
            proof.put("duplicate_refused", intelligence); proof.put("fresh_report_control", true); proof.put("serialized_state_unchanged", true);
            proof.put("clock_scope", "original golden observation sample; live Living Time behavior has separate native coverage");
            if (intelligence) {
                proof.put("event", EVENT.toString()); proof.put("observed_tick", OBSERVED); proof.put("delivered_tick", OBSERVED);
                proof.put("delivered_day", 73); proof.put("exposures", 1);
            }
            proof.put("canonical_state_sha256", sha(before));
            return proof;
        }

        byte[] golden(String name) throws Exception {
            Path path = directory.resolve("golden-inputs").resolve(name + ".bin");
            check(Files.isRegularFile(path) && !Files.isSymbolicLink(path) && Files.size(path) <= 1024,
                    "Bounded original golden input required");
            return Files.readAllBytes(path);
        }
        CompoundTag legacyTag(String name) throws Exception {
            byte[] bytes = golden(GOLDENS.containsKey(name) ? name : "schema11-both");
            if (name.equals("future-inner-schema")) ByteBuffer.wrap(bytes).putInt(13);
            if (name.equals("truncated-inner-state")) bytes = Arrays.copyOf(bytes, bytes.length - 1);
            CompoundTag tag = new CompoundTag(); tag.putInt("schema", 1); tag.putByteArray("state", bytes);
            if (!GOLDENS.containsKey(name)) tag.putString("unknown_owner_field", "preserve-entire-original-" + name);
            return tag;
        }
        Path owner(String name) { return world.resolve("data").resolve(alias(name) + ".dat"); }
        CompoundTag disk(String name) throws Exception {
            return level.getDataStorage().readTagFromDisk(alias(name), null,
                    SharedConstants.getCurrentVersion().getDataVersion().getVersion()).getCompound("data");
        }
        Map<String, Object> snapshots() throws Exception {
            Map<String, Object> result = new LinkedHashMap<>();
            for (String name : CASES) {
                byte[] payload = disk(name).getByteArray("state");
                result.put(name, Map.of("alias", alias(name), "file", "data/" + alias(name) + ".dat",
                        "file_sha256", sha(Files.readAllBytes(owner(name))), "payload_sha256", sha(payload),
                        "payload_size", payload.length, "inner_schema", ByteBuffer.wrap(payload).getInt(), "outer_schema", disk(name).getInt("schema")));
            }
            return result;
        }
        void save() { server.saveEverything(true, true, true); IOUtilities.waitUntilIOWorkerComplete(); }
        void finish() throws Exception {
            save(); report.put("owners", snapshots()); report.put("finished_tick", level.getGameTime());
            report.put("status", "passed"); report.put("finished", Instant.now().toString());
            write(directory.resolve(stage + "-result.json"), report); finished = true; server.halt(false);
        }
    }

    private static String alias(String name) { return "huntersgates_migration_" + name.replace('-', '_'); }
    private static String sha(byte[] bytes) throws Exception { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)); }
    private static void check(boolean success, String message) { if (!success) throw new IllegalStateException(message); }
    private static void write(Path path, Map<String, ?> report) throws Exception {
        Path temporary = path.resolveSibling(path.getFileName() + ".tmp");
        Files.writeString(temporary, new GsonBuilder().setPrettyPrinting().create().toJson(report) + "\n");
        try (var channel = FileChannel.open(temporary, StandardOpenOption.WRITE)) { channel.force(true); }
        Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
    }
}
