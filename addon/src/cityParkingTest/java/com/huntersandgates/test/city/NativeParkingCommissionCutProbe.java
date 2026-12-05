package com.huntersandgates.test.city;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureSavedData;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.citylife.CityLifeCodec;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.integration.SaveCheckpointGuard;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.SocietyServicesStorage;
import com.huntersandgates.worldgen.provider.CityProviderServer;
import com.nexshey.huntersociety.market.PlayerGuildFunds;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.zip.GZIPInputStream;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.fml.loading.FMLPaths;

/**
 * Disposable cityParkingTest fault observer. Production saves, registration,
 * recovery and publication run unchanged. Only this explicit test runtime can
 * halt after their successful durable boundaries; no checkpoint is fabricated,
 * copied over another owner, or restored from a fixture snapshot.
 */
public final class NativeParkingCommissionCutProbe {
    public static final String PROPERTY = "huntersgates.cityParkingCommissionPhase";
    public static final String START = "city-parking-commission-start.json";
    public static final String PREPARED = "city-parking-commission-prepared.json";
    public static final String ECONOMICS = "city-parking-commission-economics.json";
    public static final String RECOVERED = "city-parking-commission-recovered.json";
    private static final int MAX_RECORD_BYTES = 4 * 1024 * 1024;
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().serializeNulls().create();
    private static final String SESSION = UUID.randomUUID().toString();
    private static final long PID = ProcessHandle.current().pid();
    private static JsonObject armed;
    private static ServerLevel armedLevel;
    private static boolean recoveryResumeObserved;
    private static boolean recoveredHandoffComplete;
    private static String inputInfrastructure;
    private static String inputSociety;
    private static Startup startup;

    private NativeParkingCommissionCutProbe() {}

    public record Recovery(UUID actor, String origin, String destination, List<ChunkPos> chunks,
                           String manifest, Map<String, Object> receipt) {
        public Recovery { chunks = List.copyOf(chunks); receipt = Map.copyOf(receipt); }
    }

    private record Startup(String phase, String launchSha256, String inputLevelSha256,
                           String inputPlayerSha256, String levelSha256) {}

    /** Called by the actual fixture after player login and endpoint review,
     * immediately before its original level-four commission command. */
    public static void arm(ServerLevel level, InfrastructurePlan plan, UUID actor, String origin,
                           String destination, List<ChunkPos> chunks) {
        if (!mode().equals("prepared")) return;
        try {
            Context context = context(level);
            require(armed == null && armedLevel == null, "A commission cut was already armed");
            require(!SaveCheckpointGuard.mayExist(context.directory().resolve(START))
                    && !SaveCheckpointGuard.mayExist(context.directory().resolve(PREPARED))
                    && !SaveCheckpointGuard.mayExist(context.directory().resolve(ECONOMICS))
                    && !SaveCheckpointGuard.mayExist(context.directory().resolve(RECOVERED)), "Cut evidence already exists");
            require(plan != null && plan.nativePlan() && plan.facilities().size() == 2
                    && plan.seed() == level.getSeed() && !origin.equals(destination)
                    && plan.facility(origin).isPresent() && plan.facility(destination).isPresent(),
                    "The exact two-endpoint native manifest is required");
            require(plan.nativeBinding().filter(binding -> CityProviderServer.bindingFor(level)
                    .filter(binding::equals).isPresent()).isPresent(), "Native provider binding changed before cut");
            require(InfrastructureServer.planFor(level).isEmpty()
                    && !SaveCheckpointGuard.mayHaveCheckpoint(context.world().resolve("data"), InfrastructureSavedData.NAME),
                    "Prepared cut cannot replace an existing infrastructure owner");
            require(chunks != null && chunks.size() == 49 && new HashSet<>(chunks).size() == 49
                    && chunks.stream().allMatch(cp -> level.getChunkSource().getChunkNow(cp.x, cp.z) != null
                    && level.getForcedChunks().contains(cp.toLong())), "The original 49 loaded fixture chunks are required");
            var player = level.getServer().getPlayerList().getPlayer(actor);
            require(player != null && player.serverLevel() == level && PlayerGuildFunds.balance(player) == 0,
                    "The authenticated original player must still have zero pre-funding gold");
            var services = SocietyServices.state(level.getServer());
            require(services != null, "The original Society owner is unavailable");
            var before = services.cityLife();
            String beforeJson = CityLifeCodec.encode(before);
            require(before.infrastructureFingerprint().isEmpty() && before.properties().isEmpty()
                    && before.initialCapital() == 0 && before.businesses().isEmpty()
                    && before.households().isEmpty() && before.civilians().isEmpty() && before.parcels().isEmpty(),
                    "The cut fixture requires the original uncommissioned CityLife state");
            // This detached value is an expected result only. It is never
            // installed into a save/cache or used as runtime authority.
            var expected = CityLifeCodec.decode(beforeJson);
            require(expected.bind(plan.fingerprint()), "Expected property binding failed");
            for (var facility : plan.facilities())
                require(expected.registerFacility(facility.id(), facility.kind().name(), facility.countryId(),
                        facility.cityId(), facility.address()), "Expected original property was already registered");
            require(expected.initialCapital() == plan.facilities().stream().map(InfrastructurePlan.Facility::countryId)
                    .distinct().count() * 1_000_000L && expected.properties().size() == 2,
                    "The original one-million-per-country bootstrap policy changed");
            String expectedJson = CityLifeCodec.encode(expected);

            // Native commissioning barriers save SavedData. Before an abrupt
            // test cut the fixture also needs actual level/player/chunk files.
            // Save them before the production transaction, never after a cut.
            require(level.getServer().saveEverything(true, true, true), "Native pre-commission world save failed");
            net.neoforged.neoforge.common.IOUtilities.waitUntilIOWorkerComplete();
            require(readCity(context).equals(beforeJson), "Native Society save differs from pre-commission CityLife");
            require(!SaveCheckpointGuard.mayHaveCheckpoint(context.world().resolve("data"), InfrastructureSavedData.NAME),
                    "The native full save created an infrastructure owner before authorization");

            JsonObject record = header(context, "prepared", "armed", plan.fingerprint());
            record.addProperty("actor", actor.toString());
            record.addProperty("origin", origin); record.addProperty("destination", destination);
            var coordinates = new JsonArray();
            for (var cp : chunks) { var pair = new JsonArray(); pair.add(cp.x); pair.add(cp.z); coordinates.add(pair); }
            record.add("chunks", coordinates);
            record.addProperty("player_balance", PlayerGuildFunds.balance(player));
            record.addProperty("citylife_before", beforeJson); record.addProperty("citylife_expected", expectedJson);
            record.addProperty("citylife_before_sha256", digest(beforeJson));
            record.addProperty("citylife_expected_sha256", digest(expectedJson));
            record.add("before_economy", economy(before)); record.add("expected_economy", economy(expected));
            record.addProperty("society_sha256", hash(societyPath(context)));
            record.addProperty("level_sha256", hash(context.world().resolve("level.dat")));
            record.addProperty("player_sha256", hash(playerPath(context, actor)));
            retain(context, "start", record, actor, false);
            write(context.directory().resolve(START), record);
            armed = record; armedLevel = level;
        } catch (IOException failure) { throw new IllegalStateException("Cannot arm actual native commissioning cut", failure); }
    }

    /** A non-cancelling HEAD observer, before the original recovery mutates
     * CityLife. The economic-cut JVM must start from the prepared cut's bytes. */
    public static void beforeResume(ServerLevel level, InfrastructureSavedData saved) {
        String phase = mode();
        if (!phase.equals("economics") && !phase.equals("recovered")) return;
        // Later exact repeat commands remain the main fixture's independent
        // idempotency assertion after this startup handoff has been preserved.
        if (phase.equals("recovered") && recoveredHandoffComplete) return;
        try {
            Context context = context(level);
            require(!recoveryResumeObserved, "The original startup recovery ran more than once");
            JsonObject start = start(context), prior = phase.equals("economics")
                    ? cut(context, PREPARED, "prepared", 86) : cut(context, ECONOMICS, "economics", 87);
            require(!SaveCheckpointGuard.mayExist(context.directory().resolve(RECOVERED))
                    && (!phase.equals("economics") || !SaveCheckpointGuard.mayExist(context.directory().resolve(ECONOMICS))),
                    "Economic or recovered evidence already exists");
            requireDifferentProcess(prior);
            require(hash(context.directory().resolve(phase.equals("economics") ? START : PREPARED))
                    .equals(text(prior, "predecessor_sha256"))
                    && hash(context.directory().resolve(START)).equals(text(prior, "start_sha256")),
                    "The preceding cut did not retain its exact authorization chain");
            requireSaved(saved, start, false); requireSaved(readInfrastructure(context), start, false);
            require(hash(infrastructurePath(context)).equals(text(prior, "infrastructure_sha256"))
                    && hash(societyPath(context)).equals(text(prior, "society_sha256")),
                    "An original prepared owner file changed before recovery");
            require(readCity(context).equals(text(start, phase.equals("economics") ? "citylife_before" : "citylife_expected")),
                    "Cold recovery did not start from the exact original CityLife cut state");
            Startup observed = observeStartup(context, start, prior, phase);
            requireFrozenWorld(context, start, observed);
            retainFiles(context, phase + "-startup", Map.of("level.dat", observed.levelSha256(),
                    "level.dat_old", observed.inputLevelSha256()));
            startup = observed;
            armed = start; armedLevel = level; recoveryResumeObserved = true;
            inputInfrastructure = hash(infrastructurePath(context));
            inputSociety = hash(societyPath(context));
        } catch (IOException failure) { throw new IllegalStateException("Cannot observe original prepared recovery", failure); }
    }

    /** A successful production return is required; the injection does not
     * replace, redirect or cancel the durability method. */
    public static void infrastructureDurable(ServerLevel level, InfrastructureSavedData saved) {
        if (!mode().equals("prepared")) return;
        try {
            Context context = context(level);
            require(armedLevel == level && armed != null, "Prepared barrier returned without the actual fixture arm");
            requireSaved(saved, armed, false); requireSaved(readInfrastructure(context), armed, false);
            require(InfrastructureServer.planFor(level).isEmpty(), "Prepared manifest was published before economics");
            require(readCity(context).equals(text(armed, "citylife_before"))
                    && CityLifeCodec.encode(SocietyServices.state(level.getServer()).cityLife()).equals(text(armed, "citylife_before")),
                    "The first durable PREPARED barrier already mutated original CityLife");
            require(hash(societyPath(context)).equals(text(armed, "society_sha256")),
                    "The unchanged original Society owner was rewritten before economics");
            requireFrozenWorld(context, armed, null);
            halt(context, saved, "prepared", 86, START, text(armed, "citylife_before"));
        } catch (IOException failure) { throw new IllegalStateException("Cannot preserve PREPARED cut evidence", failure); }
    }

    /** Actual original CityLife is now durable, while the infrastructure owner
     * remains PREPARED. A cold restart must preserve these exact economics. */
    public static void societyDurable(ServerLevel level, CityLifeState city) {
        if (!mode().equals("economics")) return;
        try {
            Context context = context(level);
            require(recoveryResumeObserved && armedLevel == level && armed != null,
                    "Economic barrier returned without original prepared startup recovery");
            var saved = readInfrastructure(context); requireSaved(saved, armed, false);
            var cached = level.getDataStorage().get(new SavedData.Factory<InfrastructureSavedData>(
                    InfrastructureSavedData::unreadableFile, InfrastructureSavedData::load, null), InfrastructureSavedData.NAME);
            requireSaved(cached, armed, false);
            require(hash(infrastructurePath(context)).equals(inputInfrastructure),
                    "The infrastructure checkpoint changed before COMMITTED");
            require(InfrastructureServer.planFor(level).isEmpty(), "Economic state was published before COMMITTED");
            String expected = text(armed, "citylife_expected");
            require(CityLifeCodec.encode(city).equals(expected) && readCity(context).equals(expected),
                    "Original CityLife did not durably retain exactly one authorized public bootstrap");
            require(startup != null && startup.phase().equals("economics"), "Economic startup observation is missing");
            requireFrozenWorld(context, armed, startup);
            halt(context, saved, "economics", 87, PREPARED, expected);
        } catch (IOException failure) { throw new IllegalStateException("Cannot preserve economic cut evidence", failure); }
    }

    /** Explicit third-process handoff, before ordinary fixture ticks/payments.
     * The production startup owner has already recovered and committed. */
    public static Optional<Recovery> recover(MinecraftServer server) {
        if (!mode().equals("recovered")) return Optional.empty();
        try {
            var level = server.overworld(); Context context = context(level);
            JsonObject start = start(context), prepared = cut(context, PREPARED, "prepared", 86),
                    economics = cut(context, ECONOMICS, "economics", 87);
            require(recoveryResumeObserved && armedLevel == level && armed != null && !recoveredHandoffComplete
                    && !SaveCheckpointGuard.mayExist(context.directory().resolve(RECOVERED)),
                    "Recovered handoff requires its actual observed production startup recovery");
            requireDifferentProcess(prepared); requireDifferentProcess(economics);
            require(prepared.get("process_id").getAsLong() != economics.get("process_id").getAsLong()
                    && !text(prepared, "session").equals(text(economics, "session")), "The two native cuts used one process");
            require(hash(context.directory().resolve(START)).equals(text(prepared, "predecessor_sha256"))
                    && hash(context.directory().resolve(PREPARED)).equals(text(economics, "predecessor_sha256")),
                    "The actual cut receipt chain changed");
            require(text(prepared, "infrastructure_sha256").equals(text(economics, "input_infrastructure_sha256"))
                    && text(prepared, "society_sha256").equals(text(economics, "input_society_sha256")),
                    "Economic recovery did not consume the prepared process's exact owner files");
            require(inputInfrastructure.equals(text(economics, "infrastructure_sha256"))
                    && inputSociety.equals(text(economics, "society_sha256")),
                    "Committed recovery did not consume the economic cut's exact owner files");
            var published = InfrastructureServer.checkpointFor(level).orElseThrow();
            requireSaved(published, start, true); requireSaved(readInfrastructure(context), start, true);
            require(published.plan().fingerprint().equals(InfrastructureServer.planFor(level).orElseThrow().fingerprint()),
                    "The original recovered manifest was not published");
            String expected = text(start, "citylife_expected");
            require(readCity(context).equals(expected)
                    && CityLifeCodec.encode(SocietyServices.state(server).cityLife()).equals(expected),
                    "Cold recovery duplicated bootstrap, recreated property or changed original economic data");
            require(startup != null && startup.phase().equals("recovered"), "Recovered startup observation is missing");
            requireFrozenWorld(context, start, startup);
            JsonObject receipt = snapshot(context, published, "recovered", "recovered", expected);
            receipt.addProperty("predecessor_sha256", hash(context.directory().resolve(ECONOMICS)));
            receipt.addProperty("start_sha256", hash(context.directory().resolve(START)));
            receipt.addProperty("prepared_sha256", hash(context.directory().resolve(PREPARED)));
            receipt.addProperty("economics_sha256", hash(context.directory().resolve(ECONOMICS)));
            receipt.addProperty("input_infrastructure_sha256", inputInfrastructure);
            receipt.addProperty("input_society_sha256", inputSociety);
            retain(context, "recovered", receipt, UUID.fromString(text(start, "actor")), true);
            write(context.directory().resolve(RECOVERED), receipt);
            recoveredHandoffComplete = true;
            var summary = new LinkedHashMap<String, Object>();
            summary.put("receipt_file", RECOVERED); summary.put("receipt_sha256", hash(context.directory().resolve(RECOVERED)));
            summary.put("start_sha256", hash(context.directory().resolve(START)));
            summary.put("prepared_sha256", hash(context.directory().resolve(PREPARED)));
            summary.put("economics_sha256", hash(context.directory().resolve(ECONOMICS)));
            summary.put("process_id", PID); summary.put("session", SESSION);
            summary.put("manifest", text(start, "manifest")); summary.put("citylife_sha256", digest(expected));
            summary.put("initial_capital", CityLifeCodec.decode(expected).initialCapital());
            System.out.println("HG_NATIVE_PARKING_COMMISSION_RECOVERED source=" + context.source() + " run_id="
                    + context.run() + " session=" + SESSION + " pid=" + PID + " manifest=" + text(start, "manifest"));
            return Optional.of(new Recovery(UUID.fromString(text(start, "actor")), text(start, "origin"),
                    text(start, "destination"), chunks(start), text(start, "manifest"), summary));
        } catch (IOException failure) { throw new IllegalStateException("Cannot prove original commissioning recovery", failure); }
    }

    private static void halt(Context context, InfrastructureSavedData saved, String phase, int code,
                             String predecessor, String city) throws IOException {
        JsonObject receipt = snapshot(context, saved, phase, "interrupted", city);
        receipt.addProperty("exit_code", code);
        receipt.addProperty("boundary", phase.equals("prepared") ? "durableInfrastructure:RETURN/PREPARED" : "durableSociety:RETURN");
        receipt.addProperty("predecessor_sha256", hash(context.directory().resolve(predecessor)));
        receipt.addProperty("start_sha256", hash(context.directory().resolve(START)));
        if (phase.equals("economics")) {
            receipt.addProperty("input_infrastructure_sha256", inputInfrastructure);
            receipt.addProperty("input_society_sha256", inputSociety);
        }
        Path destination = context.directory().resolve(phase.equals("prepared") ? PREPARED : ECONOMICS);
        retain(context, phase, receipt, UUID.fromString(text(start(context), "actor")), true);
        write(destination, receipt);
        System.out.println("HG_NATIVE_PARKING_COMMISSION_CUT phase=" + phase + " exit_code=" + code
                + " source=" + context.source() + " run_id=" + context.run() + " session=" + SESSION
                + " pid=" + PID + " manifest=" + saved.plan().fingerprint() + " receipt_sha256=" + hash(destination));
        System.out.flush(); System.err.flush();
        Runtime.getRuntime().halt(code); // deliberately no Minecraft save/stop hooks
        throw new AssertionError("The actual native process returned from Runtime.halt");
    }

    private static JsonObject snapshot(Context context, InfrastructureSavedData saved, String phase, String status,
                                       String city) throws IOException {
        JsonObject receipt = header(context, phase, status, saved.plan().fingerprint());
        receipt.addProperty("committed", saved.nativeCommitted());
        receipt.addProperty("commissioner", saved.nativeCommissioner().orElseThrow().toString());
        receipt.addProperty("infrastructure_sha256", hash(infrastructurePath(context)));
        receipt.addProperty("society_sha256", hash(societyPath(context)));
        receipt.addProperty("citylife_sha256", digest(city)); receipt.add("economy", economy(CityLifeCodec.decode(city)));
        receipt.addProperty("level_sha256", hash(context.world().resolve("level.dat")));
        receipt.addProperty("player_sha256", hash(playerPath(context, UUID.fromString(text(start(context), "actor")))));
        if (phase.equals("economics") || phase.equals("recovered")) {
            require(startup != null && phase.equals(startup.phase())
                    && text(receipt, "level_sha256").equals(startup.levelSha256()),
                    "The actual startup level checkpoint changed before its durable boundary");
            receipt.addProperty("launch_sha256", startup.launchSha256());
            receipt.addProperty("input_level_sha256", startup.inputLevelSha256());
            receipt.addProperty("input_player_sha256", startup.inputPlayerSha256());
            receipt.addProperty("startup_level_sha256", startup.levelSha256());
        }
        return receipt;
    }

    private record Context(ServerLevel level, Path directory, Path world, String source, String run) {}
    private static Context context(ServerLevel level) throws IOException {
        try { NativeParkingPackagedRuntime.level(level); }
        catch (Exception failure) { throw new IOException("Actual packaged runtime/generator was not established before owner recovery", failure); }
        CountryServer.requireThread(level.getServer());
        require(level == level.getServer().overworld() && level.getServer().isDedicatedServer()
                && System.getProperty("huntersgates.cityParkingNativePhase", "").equals("fresh"),
                "Commission cuts require the explicit dedicated parking fixture");
        Path directory = FMLPaths.GAMEDIR.get().toAbsolutePath().normalize();
        Path world = level.getServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        require(world.startsWith(directory) && !world.equals(directory), "Cut world is outside its owned runtime directory");
        String source = System.getProperty("huntersgates.cityParkingNativeSource", "");
        Path marker = regular(directory.resolve("city-parking-native.marker"));
        require(Files.size(marker) <= 64, "Unbounded parking runtime marker");
        String run = Files.readString(marker).trim();
        require(source.matches("[a-f0-9]{40}") && UUID.fromString(run).toString().equals(run), "Invalid source/run identity");
        JsonObject manifest = read(directory.resolve("city-parking-source.json"));
        require(source.equals(text(manifest, "source_commit")) && run.equals(text(manifest, "run_id")),
                "Cut runtime does not match its exact frozen source manifest");
        return new Context(level, directory, world, source, run);
    }
    private static String mode() {
        String mode = System.getProperty(PROPERTY, "none");
        require(List.of("none", "prepared", "economics", "recovered").contains(mode), "Unknown commissioning proof phase");
        return mode;
    }
    private static JsonObject header(Context context, String phase, String status, String manifest) {
        var value = new JsonObject(); value.addProperty("schema", 1); value.addProperty("status", status);
        value.addProperty("phase", phase); value.addProperty("source", context.source()); value.addProperty("run_id", context.run());
        value.addProperty("session", SESSION); value.addProperty("process_id", PID); value.addProperty("captured_utc", Instant.now().toString());
        value.addProperty("world_relative", context.directory().relativize(context.world()).toString().replace('\\', '/'));
        value.addProperty("manifest", manifest); value.addProperty("game_time", context.level().getGameTime());
        value.addProperty("day_time", context.level().getDayTime());
        value.addProperty("native_rate_bits", Float.floatToIntBits(context.level().getDayTimePerTick()));
        value.addProperty("native_fraction_bits", Float.floatToIntBits(context.level().getDayTimeFraction()));
        try { NativeParkingPackagedRuntime.attach(value); }
        catch (Exception failure) { throw new IllegalStateException("Cannot bind original cut to its actual packaged process", failure); }
        return value;
    }
    private static JsonObject start(Context context) throws IOException {
        JsonObject start = read(context.directory().resolve(START)); verifyHeader(context, start, "prepared", "armed");
        require(digest(text(start, "citylife_before")).equals(text(start, "citylife_before_sha256"))
                && digest(text(start, "citylife_expected")).equals(text(start, "citylife_expected_sha256")), "CityLife handoff text was altered");
        require(CityLifeCodec.encode(CityLifeCodec.decode(text(start, "citylife_before"))).equals(text(start, "citylife_before"))
                && CityLifeCodec.encode(CityLifeCodec.decode(text(start, "citylife_expected"))).equals(text(start, "citylife_expected")),
                "CityLife handoff is not an original canonical owner value");
        require(chunks(start).size() == 49 && start.get("player_balance").getAsLong() == 0,
                "Original bounded zero-funded player handoff is missing");
        return start;
    }
    private static JsonObject cut(Context context, String filename, String phase, int code) throws IOException {
        JsonObject receipt = read(context.directory().resolve(filename)); verifyHeader(context, receipt, phase, "interrupted");
        require(receipt.get("exit_code").getAsInt() == code && !receipt.get("committed").getAsBoolean(),
                "The receipt is not the required pre-COMMITTED actual process cut");
        return receipt;
    }
    private static void verifyHeader(Context context, JsonObject receipt, String phase, String status) {
        require(receipt.get("schema").getAsInt() == 1 && phase.equals(text(receipt, "phase"))
                && status.equals(text(receipt, "status")) && context.source().equals(text(receipt, "source"))
                && context.run().equals(text(receipt, "run_id")) && text(receipt, "manifest").matches("[a-f0-9]{64}")
                && context.directory().resolve(text(receipt, "world_relative")).normalize().equals(context.world())
                && receipt.get("process_id").getAsLong() > 0
                && UUID.fromString(text(receipt, "session")).toString().equals(text(receipt, "session")),
                "Foreign or incomplete commissioning receipt");
    }
    private static void requireDifferentProcess(JsonObject prior) {
        require(prior.get("process_id").getAsLong() != PID && !text(prior, "session").equals(SESSION),
                "Commissioning recovery requires a distinct real process");
    }
    private static void requireSaved(InfrastructureSavedData saved, JsonObject start, boolean committed) {
        require(saved != null && saved.healthy() && saved.plan().nativePlan() && saved.nativeCommitted() == committed
                && saved.plan().facilities().size() == 2 && saved.plan().fingerprint().equals(text(start, "manifest"))
                && saved.nativeCommissioner().filter(UUID.fromString(text(start, "actor"))::equals).isPresent()
                && saved.plan().facility(text(start, "origin")).isPresent() && saved.plan().facility(text(start, "destination")).isPresent(),
                "Original typed manifest, actor or transaction phase changed");
    }
    /** Main saves level.dat before MinecraftServer creates levels. Its native
     * safe replacement preserves the exact launch input in level.dat_old. The
     * host binds that input before launch; only the native LastPlayed write is
     * permitted between that observation and this pre-recovery hook. */
    private static Startup observeStartup(Context context, JsonObject start, JsonObject prior, String phase) throws IOException {
        Path launchPath = launchPath(context, phase);
        String launchHash = hash(launchPath);
        JsonObject launch = read(launchPath);
        require(launch.keySet().equals(Set.of("schema", "status", "phase", "source", "run_id", "world_relative",
                        "manifest", "actor", "predecessor_sha256", "captured_utc", "host_process_id", "level_sha256",
                        "player_sha256", "society_sha256", "infrastructure_sha256"))
                && launch.get("schema").getAsInt() == 1 && text(launch, "status").equals("verified")
                && text(launch, "phase").equals(phase) && text(launch, "source").equals(context.source())
                && text(launch, "run_id").equals(context.run()) && text(launch, "world_relative").equals("world")
                && context.directory().resolve("world").equals(context.world())
                && text(launch, "manifest").equals(text(start, "manifest"))
                && text(launch, "manifest").equals(text(prior, "manifest"))
                && text(launch, "actor").equals(text(start, "actor")) && launch.get("host_process_id").getAsLong() > 0
                && text(launch, "predecessor_sha256").equals(hash(context.directory().resolve(
                        phase.equals("economics") ? PREPARED : ECONOMICS))),
                "Missing exact host pre-launch native checkpoint observation");
        Instant launched = Instant.parse(text(launch, "captured_utc"));
        require(!launched.isBefore(Instant.parse(text(prior, "captured_utc"))), "Host launch observation predates its native cut");
        for (String field : List.of("level_sha256", "player_sha256", "society_sha256", "infrastructure_sha256"))
            require(text(launch, field).matches("[a-f0-9]{64}") && text(launch, field).equals(text(prior, field)),
                    "The raw pre-launch owner differs from the original cut: " + field);
        Path primary = context.world().resolve("level.dat"), backup = context.world().resolve("level.dat_old");
        String levelHash = hash(primary), inputLevel = hash(backup);
        String playerHash = hash(playerPath(context, UUID.fromString(text(start, "actor"))));
        require(inputLevel.equals(text(launch, "level_sha256")), "Native startup did not retain its exact pre-launch level bytes");
        require(playerHash.equals(text(launch, "player_sha256"))
                && hash(societyPath(context)).equals(text(launch, "society_sha256"))
                && hash(infrastructurePath(context)).equals(text(launch, "infrastructure_sha256")),
                "A raw player or economic owner changed before original recovery");
        verifyStartupLevel(backup, primary, launched, Instant.now());
        require(hash(primary).equals(levelHash) && hash(backup).equals(inputLevel) && hash(launchPath).equals(launchHash),
                "Native startup evidence changed while being observed");
        return new Startup(phase, launchHash, inputLevel, playerHash, levelHash);
    }
    private static Path launchPath(Context context, String phase) {
        require(phase.equals("economics") || phase.equals("recovered"), "Unknown original commissioning relaunch");
        return context.directory().resolve("city-parking-commission-launch-" + phase + ".json");
    }
    private static void requireFrozenWorld(Context context, JsonObject start, Startup observed) throws IOException {
        require(hash(context.world().resolve("level.dat")).equals(observed == null
                ? text(start, "level_sha256") : observed.levelSha256()), "The actual primary level checkpoint changed within its process");
        if (observed != null) {
            require(hash(context.world().resolve("level.dat_old")).equals(observed.inputLevelSha256()),
                    "The exact native startup backup changed within its process");
            require(hash(launchPath(context, observed.phase())).equals(observed.launchSha256()),
                    "The immutable host launch observation changed within its process");
            require(observed.inputPlayerSha256().equals(text(start, "player_sha256")),
                    "The pre-launch player differs from the original zero-funded actor");
        }
        require(hash(playerPath(context, UUID.fromString(text(start, "actor")))).equals(text(start, "player_sha256")),
                "The original player checkpoint changed before paid gameplay");
        require(context.level().getGameTime() == start.get("game_time").getAsLong(), "The pre-tick native elapsed clock changed");
        require(context.level().getDayTime() == start.get("day_time").getAsLong(), "The pre-tick native solar clock changed");
        require(Float.floatToRawIntBits(context.level().getDayTimePerTick()) == start.get("native_rate_bits").getAsInt(),
                "The pre-tick native solar rate changed");
        require(Float.floatToRawIntBits(context.level().getDayTimeFraction()) == start.get("native_fraction_bits").getAsInt(),
                "The pre-tick native solar fraction changed");
    }

    // NbtIo materializes FloatTag/DoubleTag through valueOf, which collapses
    // negative zero. This bounded evidence-only reader preserves every raw
    // scalar bit and list element type; it never becomes a runtime owner.
    private record RawTag(int type, Object value) {}
    private record RawList(int elementType, List<RawTag> values) {}
    private record RawRoot(String name, RawTag value) {}
    static void verifyStartupLevel(Path previous, Path current, Instant launched, Instant observed) throws IOException {
        RawRoot before = readTypedLevel(previous), after = readTypedLevel(current);
        var beforeRoot = new TreeMap<>(compound(before.value()));
        var afterRoot = new TreeMap<>(compound(after.value()));
        var beforeData = new TreeMap<>(compound(beforeRoot.get("Data")));
        var afterData = new TreeMap<>(compound(afterRoot.get("Data")));
        RawTag oldPlayed = beforeData.remove("LastPlayed"), newPlayed = afterData.remove("LastPlayed");
        require(oldPlayed != null && newPlayed != null && oldPlayed.type() == Tag.TAG_LONG && newPlayed.type() == Tag.TAG_LONG,
                "Native startup LastPlayed must remain an original LONG tag");
        long oldTime = (Long) oldPlayed.value(), newTime = (Long) newPlayed.value();
        Instant written = Instant.ofEpochMilli(newTime);
        require(oldTime >= 0 && newTime > oldTime && !written.isBefore(launched) && !written.isAfter(observed),
                "Native startup LastPlayed is outside its original launch/observation interval");
        beforeRoot.put("Data", new RawTag(Tag.TAG_COMPOUND, beforeData));
        afterRoot.put("Data", new RawTag(Tag.TAG_COMPOUND, afterData));
        require(before.name().equals(after.name()) && beforeRoot.equals(afterRoot),
                "Native startup changed a typed level field besides Data.LastPlayed");
    }
    @SuppressWarnings("unchecked")
    private static Map<String, RawTag> compound(RawTag value) {
        require(value != null && value.type() == Tag.TAG_COMPOUND, "Missing original level NBT compound");
        return (Map<String, RawTag>) value.value();
    }
    private static RawRoot readTypedLevel(Path file) throws IOException {
        require(Files.size(regular(file)) <= MAX_RECORD_BYTES, "Unbounded compressed native level evidence");
        byte[] bytes;
        try (var input = new GZIPInputStream(Files.newInputStream(regular(file)))) { bytes = input.readNBytes(MAX_RECORD_BYTES + 1); }
        require(bytes.length <= MAX_RECORD_BYTES, "Unbounded decoded native level evidence");
        try (var input = new DataInputStream(new ByteArrayInputStream(bytes))) {
            require(input.readUnsignedByte() == Tag.TAG_COMPOUND, "Original native level root is not a compound");
            String name = input.readUTF();
            var result = new RawRoot(name, rawTag(input, Tag.TAG_COMPOUND, 0, new int[1]));
            require(input.available() == 0, "Trailing native level evidence bytes");
            return result;
        }
    }
    private static RawTag rawTag(DataInputStream input, int type, int depth, int[] nodes) throws IOException {
        require(depth <= 512 && ++nodes[0] <= MAX_RECORD_BYTES / 32, "Unbounded native level evidence tree");
        Object value = switch (type) {
            case Tag.TAG_BYTE -> input.readByte();
            case Tag.TAG_SHORT -> input.readShort();
            case Tag.TAG_INT, Tag.TAG_FLOAT -> input.readInt();
            case Tag.TAG_LONG, Tag.TAG_DOUBLE -> input.readLong();
            case Tag.TAG_STRING -> input.readUTF();
            case Tag.TAG_BYTE_ARRAY, Tag.TAG_INT_ARRAY, Tag.TAG_LONG_ARRAY -> {
                int width = type == Tag.TAG_BYTE_ARRAY ? 1 : type == Tag.TAG_INT_ARRAY ? 4 : 8;
                int count = input.readInt();
                require(count >= 0 && count <= input.available() / width, "Invalid native NBT array bound");
                yield ByteBuffer.wrap(input.readNBytes(count * width)).asReadOnlyBuffer();
            }
            case Tag.TAG_LIST -> {
                int element = input.readUnsignedByte(), count = input.readInt();
                require(element <= Tag.TAG_LONG_ARRAY && count >= 0 && count <= input.available()
                        && (element != Tag.TAG_END || count == 0), "Invalid native NBT list bound");
                var values = new ArrayList<RawTag>();
                for (int i = 0; i < count; i++) values.add(rawTag(input, element, depth + 1, nodes));
                yield new RawList(element, List.copyOf(values));
            }
            case Tag.TAG_COMPOUND -> {
                var values = new TreeMap<String, RawTag>();
                for (int nested; (nested = input.readUnsignedByte()) != Tag.TAG_END;) {
                    String name = input.readUTF();
                    require(values.put(name, rawTag(input, nested, depth + 1, nodes)) == null,
                            "Duplicate original NBT compound key");
                }
                yield Map.copyOf(values);
            }
            default -> throw new IllegalStateException("Native commissioning cut proof: Invalid native NBT tag " + type);
        };
        return new RawTag(type, value);
    }
    private static List<ChunkPos> chunks(JsonObject start) {
        JsonArray values = start.getAsJsonArray("chunks"); require(values.size() == 49, "The original chunk bound changed");
        var chunks = new ArrayList<ChunkPos>();
        for (var value : values) { JsonArray pair = value.getAsJsonArray(); require(pair.size() == 2, "Invalid original chunk coordinate");
            chunks.add(new ChunkPos(pair.get(0).getAsInt(), pair.get(1).getAsInt())); }
        require(new HashSet<>(chunks).size() == 49, "Repeated original chunk coordinate"); return List.copyOf(chunks);
    }
    private static JsonObject economy(CityLifeState city) {
        var data = JsonParser.parseString(CityLifeCodec.encode(city)).getAsJsonObject();
        var funds = new TreeMap<String, Long>();
        for (var raw : data.getAsJsonArray("publicFunds")) { var row = raw.getAsJsonObject(); funds.put(Integer.toString(row.get("country").getAsInt()), row.get("amount").getAsLong()); }
        var result = new JsonObject(); result.addProperty("initial_capital", city.initialCapital());
        result.addProperty("property_count", city.properties().size());
        result.add("property_ids", JSON.toJsonTree(city.properties().stream().map(CityLifeState.Property::id).sorted().toList()));
        result.add("public_funds", JSON.toJsonTree(funds)); return result;
    }
    private static InfrastructureSavedData readInfrastructure(Context context) throws IOException {
        var root = NbtIo.readCompressed(regular(infrastructurePath(context)), NbtAccounter.create(MAX_RECORD_BYTES));
        require(root.contains("data", Tag.TAG_COMPOUND), "Missing actual infrastructure data envelope");
        return InfrastructureSavedData.load(root.getCompound("data"), context.level().registryAccess());
    }
    private static String readCity(Context context) throws IOException {
        var root = NbtIo.readCompressed(regular(societyPath(context)), NbtAccounter.create(128L * 1024 * 1024));
        var nativeData = root.getCompound("data");
        require(nativeData.contains(SocietyServicesStorage.TAG_KEY, Tag.TAG_COMPOUND), "Original Society extension is missing");
        var services = nativeData.getCompound(SocietyServicesStorage.TAG_KEY);
        require(services.contains("citylife", Tag.TAG_BYTE_ARRAY), "Original CityLife payload is missing");
        byte[] bytes = services.getByteArray("citylife"); require(bytes.length > 0 && bytes.length < MAX_RECORD_BYTES, "Unbounded CityLife cut fixture");
        String city = new String(bytes, StandardCharsets.UTF_8);
        require(CityLifeCodec.encode(CityLifeCodec.decode(city)).equals(city), "Native CityLife bytes are not canonical"); return city;
    }
    private static Path infrastructurePath(Context context) { return context.world().resolve("data/" + InfrastructureSavedData.NAME + ".dat"); }
    private static Path societyPath(Context context) { return context.world().resolve("data/hunter_society.dat"); }
    private static Path playerPath(Context context, UUID actor) { return context.world().resolve("playerdata/" + actor + ".dat"); }
    private static Path regular(Path file) {
        require(Files.isRegularFile(file) && !Files.isSymbolicLink(file), "Actual native file is missing or linked: " + file); return file;
    }
    private static JsonObject read(Path file) throws IOException {
        require(Files.size(regular(file)) > 0 && Files.size(file) <= MAX_RECORD_BYTES, "Unbounded commissioning receipt");
        return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
    }
    /** Evidence copies are outside the save root, create-new and never restored
     * into any native owner. They let the independent verifier inspect real
     * intermediate bytes after later ordinary paid gameplay has changed them. */
    private static void retain(Context context, String phase, JsonObject receipt, UUID actor, boolean infrastructure) throws IOException {
        require(List.of("start", "prepared", "economics", "recovered").contains(phase), "Unknown evidence stage");
        var files = new LinkedHashMap<String, String>();
        files.put("level.dat", text(receipt, "level_sha256")); files.put("data/hunter_society.dat", text(receipt, "society_sha256"));
        files.put("playerdata/" + actor + ".dat", text(receipt, "player_sha256"));
        if (infrastructure) files.put("data/" + InfrastructureSavedData.NAME + ".dat", text(receipt, "infrastructure_sha256"));
        retainFiles(context, phase, files);
    }
    private static void retainFiles(Context context, String phase, Map<String, String> files) throws IOException {
        require(List.of("start", "prepared", "economics", "recovered", "economics-startup", "recovered-startup").contains(phase),
                "Unknown native evidence stage");
        Path root = context.directory().resolve("commission-native-owners");
        directory(root);
        Path stage = root.resolve(phase);
        require(!SaveCheckpointGuard.mayExist(stage), "Native evidence stage already exists");
        Files.createDirectory(stage);
        for (var entry : files.entrySet()) {
            Path source = regular(context.world().resolve(entry.getKey())), target = stage.resolve(entry.getKey());
            directory(target.getParent());
            Files.copy(source, target, LinkOption.NOFOLLOW_LINKS);
            try (var output = FileChannel.open(regular(target), StandardOpenOption.WRITE)) { output.force(true); }
            require(hash(source).equals(entry.getValue()) && hash(target).equals(entry.getValue()),
                    "Actual native evidence bytes changed while being retained");
        }
    }
    private static void directory(Path path) throws IOException {
        if (SaveCheckpointGuard.mayExist(path))
            require(Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS) && !Files.isSymbolicLink(path), "Linked native evidence directory");
        else Files.createDirectory(path);
    }
    private static void write(Path file, JsonObject receipt) throws IOException {
        require(!SaveCheckpointGuard.mayExist(file), "A commissioning receipt cannot be replaced: " + file);
        byte[] bytes = (JSON.toJson(receipt) + "\n").getBytes(StandardCharsets.UTF_8);
        require(bytes.length <= MAX_RECORD_BYTES, "Unbounded commissioning receipt output");
        Path temporary = file.resolveSibling(file.getFileName() + ".tmp-" + SESSION);
        try (var channel = FileChannel.open(temporary, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) {
            var buffer = ByteBuffer.wrap(bytes); while (buffer.hasRemaining()) channel.write(buffer); channel.force(true);
        }
        Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE);
    }
    private static String hash(Path path) throws IOException {
        try (var stream = Files.newInputStream(regular(path))) {
            var hash = sha256(); var buffer = new byte[65536]; int read;
            while ((read = stream.read(buffer)) >= 0) if (read > 0) hash.update(buffer, 0, read);
            return HexFormat.of().formatHex(hash.digest());
        }
    }
    private static String digest(String value) { return HexFormat.of().formatHex(sha256().digest(value.getBytes(StandardCharsets.UTF_8))); }
    private static MessageDigest sha256() {
        try { return MessageDigest.getInstance("SHA-256"); }
        catch (java.security.NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
    }
    private static String text(JsonObject value, String key) {
        require(value.has(key) && value.get(key).isJsonPrimitive() && value.getAsJsonPrimitive(key).isString(), "Missing receipt text: " + key);
        return value.get(key).getAsString();
    }
    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalStateException("Native commissioning cut proof: " + message);
    }
}
