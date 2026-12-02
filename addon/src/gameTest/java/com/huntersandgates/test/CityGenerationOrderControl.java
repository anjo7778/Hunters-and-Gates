package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.worldgen.CityTerrainSampler;
import com.huntersandgates.worldgen.WorldCityServer;
import com.huntersandgates.worldgen.lostcities.LostCitiesIntegration;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.dedicated.DedicatedServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.FeatureSorter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.ServerLevelData;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

/**
 * Opt-in diagnostic for ordinary dedicated servers, never a GameTest flat world.
 * Keeps the pinned runtime installed while leaving physical city generation off.
 * Each invocation uses a distinct fresh save; an external comparison examines the
 * two complete block-ID snapshots without treating differences as a passing test.
 */
@EventBusSubscriber(modid = HuntersGatesTestMod.MOD_ID, value = Dist.DEDICATED_SERVER)
public final class CityGenerationOrderControl {
    private static final Logger LOG = LogUtils.getLogger();
    private static final long SEED = 3L;
    private static final int SIZE = 98;
    private static final int MIN_COLD_DISTANCE = 64;
    private static final String SENTINEL = "huntersgates-city-order-control.started";
    private static final String HASH_SCOPE = "all block registry IDs in the complete build-height 16x16 chunk, ordered y/z/x; mutable state properties excluded";
    private static final TicketType<ChunkPos> RETAIN = TicketType.create("huntersgates_city_control", Comparator.comparingLong(ChunkPos::toLong));
    private static volatile Session active;

    private CityGenerationOrderControl() {}

    private static boolean enabled() { return Boolean.getBoolean("huntersgates.cityOrderControl"); }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void loaded(LevelEvent.Load event) {
        if (!enabled() || !(event.getLevel() instanceof ServerLevel level) || !Level.OVERWORLD.equals(level.dimension())) return;
        if (active != null) {
            active.fail(new IllegalStateException("The dedicated control received a second overworld load"));
            return;
        }
        Session session = new Session(level);
        active = session;
        try { session.bindFreshWorld(); }
        catch (Throwable error) { session.fail(error); }
    }

    @SubscribeEvent
    public static void chunkLoaded(ChunkEvent.Load event) {
        Session session = active;
        if (!enabled() || session == null || event.getLevel() != session.level) return;
        long key = event.getChunk().getPos().toLong();
        if (!session.watched.contains(key)) return;
        var observation = new Loaded(session.sequence.incrementAndGet(), event.isNewChunk());
        if (session.loads.putIfAbsent(key, observation) != null) session.repeatedLoads.add(key);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void started(ServerStartedEvent event) {
        if (!enabled()) return;
        Session session = active;
        if (session == null) {
            session = new Session(event.getServer().overworld());
            active = session;
            session.fail(new IllegalStateException("The control missed the fresh overworld Load event"));
            return;
        }
        if (session.level.getServer() != event.getServer() || session.terminal) return;
        try { session.begin(); }
        catch (Throwable error) { session.fail(error); }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void tick(ServerTickEvent.Post event) {
        Session session = active;
        if (!enabled() || session == null || session.level.getServer() != event.getServer() || !session.started || session.terminal) return;
        try { session.advance(); }
        catch (Throwable error) { session.fail(error); }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void stopping(ServerStoppingEvent event) {
        Session session = active;
        if (!enabled() || session == null || session.level.getServer() != event.getServer()) return;
        if (!session.terminal) session.fail(new IllegalStateException("The server stopped before the control completed"));
        session.releaseTickets();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void stopped(ServerStoppedEvent event) {
        Session session = active;
        if (!enabled() || session == null || session.level.getServer() != event.getServer()) return;
        session.stopped = true;
        try {
            session.levelDataSaved = Files.isRegularFile(session.root.resolve("level.dat")) && Files.size(session.root.resolve("level.dat")) > 0;
            session.savedRegionFiles = regionFiles(session.root);
            check(session.levelDataSaved && (!session.success || session.savedRegionFiles > 0), "Normal server shutdown did not leave the expected saved world");
        } catch (Throwable error) { session.recordFailure(error); }
        session.safeReport();
        LOG.info("City generation-order control {}: {}, {} requests, {} scans, {} saved region files", session.direction,
                session.success ? "completed" : "failed", session.completedRequests, session.snapshots.size(), session.savedRegionFiles);
    }

    private static final class Session {
        final ServerLevel level;
        final String direction = System.getProperty("huntersgates.cityOrderControlDirection", "");
        final String source = System.getProperty("huntersgates.cityOrderControlSource", "not_provided");
        final Path root;
        final Path output = FMLPaths.GAMEDIR.get().toAbsolutePath().normalize().resolve("city-order-control-evidence").resolve("result.json");
        final List<Target> manifest = manifest();
        final Set<Long> watched = manifest.stream().map(Target::key).collect(Collectors.toUnmodifiableSet());
        final Map<Long, Loaded> loads = new ConcurrentHashMap<>();
        final Set<Long> repeatedLoads = ConcurrentHashMap.newKeySet();
        final AtomicLong sequence = new AtomicLong();
        final List<Target> requested = new ArrayList<>();
        final List<Target> scanned = new ArrayList<>();
        final List<ChunkPos> retained = new ArrayList<>();
        final Map<String, Object> snapshots = new LinkedHashMap<>();
        final Map<Block, Identity> blockIds = new IdentityHashMap<>();
        final List<String> failures = new ArrayList<>();
        final long beganNanos = System.nanoTime();
        List<Target> order = List.of();
        Map<String, Object> pipeline = Map.of(), baseHeights = Map.of();
        String pipelineAtFinish = "";
        boolean fresh, sentinelCreated, started, coldVerified, citiesDisabledVerified, terminal, success, stopped, levelDataSaved;
        int coldFullTargets, coldLoadEvents, minimumSpawnDistance, completedRequests, peakTickets;
        long savedRegionFiles;
        String phase = "fresh_world_load";
        String nativeProfile = "not_checked";

        Session(ServerLevel level) {
            this.level = level;
            root = level.getServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        }

        void bindFreshWorld() throws IOException {
            requireThread();
            check(level.getServer() instanceof DedicatedServer, "Control requires an ordinary dedicated server, not a GameTest or integrated server");
            check(direction.equals("forward") || direction.equals("reverse"), "cityOrderControlDirection must be forward or reverse");
            check(root.getFileName().toString().equals("city-order-control-" + direction), "Unexpected disposable world path");
            check(!Files.exists(output), "A control report already exists; use a clean disposable run directory");
            fresh = !((ServerLevelData) level.getLevelData()).isInitialized();
            check(fresh, "Existing initialized worlds cannot be used for a generation-order control");
            check(regionFiles(root) == 0, "A fresh control must not contain saved region files");
            Files.writeString(root.resolve(SENTINEL), "seed=3\ndirection=" + direction + "\nsource=" + source + "\n",
                    StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
            sentinelCreated = true;
            check(level.getSeed() == SEED, "The actual normal world's seed must be 3");
            check(level.getChunkSource().getGenerator().getClass() == NoiseBasedChunkGenerator.class, "Control requires the exact vanilla noise generator");
            var generator = (NoiseBasedChunkGenerator) level.getChunkSource().getGenerator();
            check(generator.stable(NoiseGeneratorSettings.OVERWORLD), "Control requires normal Overworld noise settings");
            requireCitiesDisabled();
            var targets = new ArrayList<>(manifest);
            if (direction.equals("reverse")) Collections.reverse(targets);
            order = List.copyOf(targets);
            var rules = level.getGameRules();
            rules.getRule(GameRules.RULE_RANDOMTICKING).set(0, level.getServer());
            rules.getRule(GameRules.RULE_DOFIRETICK).set(false, level.getServer());
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, level.getServer());
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
            report();
        }

        void begin() throws IOException {
            requireThread();
            check(fresh && sentinelCreated && order.size() == SIZE, "Fresh control binding was not completed");
            check(level.getServer().getPlayerCount() == 0, "The dedicated control must have no players");
            requireCitiesDisabled();
            ChunkPos spawn = new ChunkPos(level.getSharedSpawnPos());
            minimumSpawnDistance = Integer.MAX_VALUE;
            for (Target target : manifest) {
                if (level.getChunkSource().getChunkNow(target.x(), target.z()) != null) coldFullTargets++;
                minimumSpawnDistance = Math.min(minimumSpawnDistance, Math.max(Math.abs(target.x() - spawn.x), Math.abs(target.z() - spawn.z)));
            }
            coldLoadEvents = loads.size();
            check(coldFullTargets == 0 && coldLoadEvents == 0 && repeatedLoads.isEmpty(), "A target reached FULL before the ordered control began");
            check(minimumSpawnDistance >= MIN_COLD_DISTANCE, "Comparison targets are too close to normal spawn generation");
            coldVerified = true;
            pipeline = featurePipeline(level);
            baseHeights = sampleBaseHeights(level, manifest);
            level.setDayTime(6000);
            level.setWeatherParameters(1_000_000, 0, false, false);
            started = true;
            phase = "ordered_full_generation";
            report();
        }

        void advance() throws IOException {
            requireThread();
            check(level.getServer().getPlayerCount() == 0, "A player entered the control world");
            check(WorldCityServer.planFor(level).isEmpty(), "Physical city generation became active in the disabled control");
            if (completedRequests < SIZE) {
                Target target = order.get(completedRequests);
                requested.add(target);
                ChunkAccess chunk = level.getChunk(target.x(), target.z(), ChunkStatus.FULL, true);
                check(chunk != null && chunk.getPersistedStatus().isOrAfter(ChunkStatus.FULL), "Ordered request did not return an actual FULL chunk");
                check(loads.containsKey(target.key()), "FULL target did not emit an actual chunk-load event");
                ChunkPos position = new ChunkPos(target.x(), target.z());
                level.getChunkSource().addRegionTicket(RETAIN, position, 0, position);
                retained.add(position);
                peakTickets = Math.max(peakTickets, retained.size());
                completedRequests++;
                check(retained.size() <= SIZE, "Control retention exceeded its exact manifest bound");
                if (completedRequests == SIZE) phase = "full_height_scan";
                if (completedRequests % 14 == 0) report();
                return;
            }
            if (scanned.size() < SIZE) {
                Target target = manifest.get(scanned.size());
                ChunkAccess chunk = level.getChunkSource().getChunkNow(target.x(), target.z());
                check(chunk != null, "Retained target unloaded; scanning must not make another chunk request");
                snapshots.put(target.coordinate(), scan(chunk, target));
                scanned.add(target);
                if (scanned.size() % 14 == 0) report();
                if (scanned.size() < SIZE) return;
            }
            requireCitiesDisabled();
            check(requested.size() == SIZE && completedRequests == SIZE && snapshots.size() == SIZE, "The exact manifest did not complete");
            check(loads.keySet().equals(watched) && repeatedLoads.isEmpty(), "Target FULL events are incomplete or repeated");
            check(loads.values().stream().allMatch(Loaded::newChunk), "A target loaded from an existing saved chunk");
            List<Integer> siteOrder = loads.entrySet().stream().sorted(Comparator.comparingLong(entry -> entry.getValue().sequence()))
                    .map(entry -> manifest.stream().filter(target -> target.key() == entry.getKey()).findFirst().orElseThrow().site()).distinct().toList();
            check(siteOrder.equals(direction.equals("forward") ? List.of(5, 7) : List.of(7, 5)), "Observed FULL regional order does not follow the opposite request orders");
            pipelineAtFinish = (String) featurePipeline(level).get("sha256");
            check(pipelineAtFinish.equals(pipeline.get("sha256")), "The public biome/feature index inputs changed during the control");
            success = true;
            terminal = true;
            phase = "awaiting_normal_server_stop";
            releaseTickets();
            report();
            level.getServer().halt(false);
        }

        Map<String, Object> scan(ChunkAccess chunk, Target target) {
            int minY = level.getMinBuildHeight(), maxY = level.getMaxBuildHeight() - 1;
            MessageDigest digest = sha256();
            digest.update((target.x() + ":" + target.z() + ":" + minY + ":" + maxY + "\n").getBytes(StandardCharsets.UTF_8));
            Map<String, Integer> counts = new TreeMap<>();
            var pos = new BlockPos.MutableBlockPos();
            for (int y = minY; y <= maxY; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                Block block = chunk.getBlockState(pos.set(target.x() * 16 + x, y, target.z() * 16 + z)).getBlock();
                Identity identity = blockIds.computeIfAbsent(block, value -> {
                    String id = BuiltInRegistries.BLOCK.getKey(value).toString();
                    return new Identity(id, (id + "\n").getBytes(StandardCharsets.UTF_8));
                });
                digest.update(identity.encoded());
                counts.merge(identity.id(), 1, Integer::sum);
            }
            check(counts.values().stream().mapToInt(Integer::intValue).sum() == 256 * (maxY - minY + 1), "Full-height scan did not count every block");
            return Map.of("chunk_x", target.x(), "chunk_z", target.z(), "min_y", minY, "max_y", maxY,
                    "sha256", HexFormat.of().formatHex(digest.digest()), "block_counts", Map.copyOf(counts));
        }

        void requireCitiesDisabled() {
            check(LostCitiesIntegration.available(), "The pinned optional Lost Cities runtime must remain installed for this control");
            check(WorldCityServer.planFor(level).isEmpty() && WorldCityServer.terrainFor(level).isEmpty(), "The city-disabled control has an active city plan or survey");
            nativeProfile = LostCitiesIntegration.selectedProfile(level);
            check(nativeProfile.isEmpty(), "The control selected a native Lost Cities profile");
            citiesDisabledVerified = true;
        }

        void requireThread() { check(level.getServer().isSameThread(), "Control accessed the world off the server thread"); }

        void releaseTickets() {
            for (var iterator = retained.iterator(); iterator.hasNext();) {
                ChunkPos position = iterator.next();
                try { level.getChunkSource().removeRegionTicket(RETAIN, position, 0, position); iterator.remove(); }
                catch (Throwable error) { recordFailure(error); }
            }
        }

        void recordFailure(Throwable error) {
            success = false;
            failures.add(error.toString());
            LOG.error("City generation-order control failed during {}", phase, error);
        }

        void fail(Throwable error) {
            recordFailure(error);
            terminal = true;
            releaseTickets();
            safeReport();
            level.getServer().halt(false);
        }

        void safeReport() {
            try { report(); }
            catch (IOException error) { recordFailure(error); }
        }

        void report() throws IOException {
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("schema", 1);
            data.put("status", !failures.isEmpty() ? "failed" : stopped && success ? "completed" : "running");
            data.put("scope", "City-disabled normal dedicated-world control; completed means evidence captured, not cross-world equality");
            data.put("source_identity", source); data.put("direction", direction); data.put("seed", level.getSeed());
            data.put("actual_level_seed", level.getSeed());
            data.put("minecraft", SharedConstants.getCurrentVersion().getName());
            data.put("runtime_mods", ModList.get().getMods().stream().sorted(Comparator.comparing(mod -> mod.getModId()))
                    .map(mod -> Map.of("id", mod.getModId(), "version", mod.getVersion().toString())).toList());
            data.put("world_path", root.toString()); data.put("phase", phase); data.put("updated_at", Instant.now().toString());
            data.put("elapsed_nanos", System.nanoTime() - beganNanos); data.put("errors", List.copyOf(failures));
            data.put("generator_class", level.getChunkSource().getGenerator().getClass().getName());
            data.put("dimension", level.dimension().location().toString()); data.put("min_y", level.getMinBuildHeight()); data.put("max_y", level.getMaxBuildHeight() - 1);
            data.put("hash_scope", HASH_SCOPE); data.put("native_profile", nativeProfile); data.put("city_disabled_verified", citiesDisabledVerified);
            data.put("native_city_information_requested", false);
            data.put("manifest", manifest.stream().map(Target::evidence).toList());
            data.put("request_order", requested.stream().map(Target::evidence).toList()); data.put("scan_order", scanned.stream().map(Target::evidence).toList());
            data.put("explicit_full_requests", requested.size()); data.put("completed_full_requests", completedRequests); data.put("scanned_chunks", scanned.size());
            data.put("retained_tickets", retained.size()); data.put("peak_retained_tickets", peakTickets);
            data.put("cold_check", Map.of("verified", coldVerified, "full_targets_before_requests", coldFullTargets,
                    "full_load_events_before_requests", coldLoadEvents, "minimum_spawn_distance_chunks", minimumSpawnDistance,
                    "required_distance_chunks", MIN_COLD_DISTANCE, "no_players", level.getServer().getPlayerCount() == 0,
                    "limit", "FULL chunk-load events and spawn distance; dependency FEATURES stages are not separately instrumented"));
            data.put("lifecycle", Map.of("fresh_at_level_load", fresh, "fresh_path_sentinel_created", sentinelCreated,
                    "ordinary_server_started", started, "server_stopped", stopped, "level_data_saved", levelDataSaved,
                    "saved_region_files", savedRegionFiles));
            data.put("full_load_observations", loads.entrySet().stream().sorted(Comparator.comparingLong(entry -> entry.getValue().sequence()))
                    .map(entry -> Map.of("chunk_x", ChunkPos.getX(entry.getKey()), "chunk_z", ChunkPos.getZ(entry.getKey()),
                            "sequence", entry.getValue().sequence(), "new_chunk", entry.getValue().newChunk())).toList());
            data.put("repeated_full_loads", repeatedLoads.size()); data.put("base_height_samples", baseHeights);
            data.put("feature_pipeline", pipeline); data.put("feature_pipeline_sha256_at_finish", pipelineAtFinish);
            data.put("chunks", new LinkedHashMap<>(snapshots));
            Files.createDirectories(output.getParent());
            Files.writeString(output, new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(data), StandardCharsets.UTF_8);
        }
    }

    @SuppressWarnings("deprecation")
    private static Map<String, Object> featurePipeline(ServerLevel level) {
        var generator = level.getChunkSource().getGenerator();
        var biomes = List.copyOf(generator.getBiomeSource().possibleBiomes());
        var registry = level.registryAccess().registryOrThrow(Registries.PLACED_FEATURE);
        var steps = FeatureSorter.buildFeaturesPerStep(biomes, biome -> generator.getBiomeGenerationSettings(biome).features(), true);
        var biomeIds = biomes.stream().map(biome -> biome.unwrapKey().orElseThrow().location().toString()).toList();
        var stepIds = new ArrayList<List<String>>();
        StringBuilder canonical = new StringBuilder("public-feature-inputs-v1\n");
        for (String biome : biomeIds) canonical.append("biome:").append(biome).append('\n');
        for (int step = 0; step < steps.size(); step++) {
            var ids = new ArrayList<String>();
            for (var feature : steps.get(step).features()) {
                var key = registry.getKey(feature);
                check(key != null, "Public feature sorting produced an unregistered placed feature");
                ids.add(key.toString());
                canonical.append(step).append(':').append(ids.size() - 1).append(':').append(key).append('\n');
            }
            stepIds.add(List.copyOf(ids));
        }
        return Map.of("source", "Public FeatureSorter reconstruction from the actual generator's possibleBiomes and getBiomeGenerationSettings; no private supplier access",
                "possible_biomes", biomeIds, "placed_features_by_step_and_index", List.copyOf(stepIds),
                "sha256", digest(canonical.toString()));
    }

    private static Map<String, Object> sampleBaseHeights(ServerLevel level, List<Target> manifest) {
        var sampler = CityTerrainSampler.create(level);
        check(sampler.supported(), "Normal-world control base-height sampling is unsupported");
        var samples = new ArrayList<Map<String, Object>>();
        StringBuilder canonical = new StringBuilder("manifest-center-base-heights-v1\n");
        for (Target target : manifest) {
            int x = target.x() * 16 + 8, z = target.z() * 16 + 8;
            var heights = sampler.sample(x, z);
            samples.add(Map.of("x", x, "z", z, "ocean_floor_height", heights.oceanFloorHeight(), "surface_height", heights.surfaceHeight()));
            canonical.append(x).append(':').append(z).append(':').append(heights.oceanFloorHeight()).append(':').append(heights.surfaceHeight()).append('\n');
        }
        var diagnostics = sampler.diagnostics();
        check(diagnostics.sampledCoordinates() == SIZE && diagnostics.baseHeightCalls() == 2L * SIZE, "Base-height diagnostic exceeded its paired manifest-center query bound");
        return Map.of("scope", "98 manifest chunk centers, paired native OCEAN_FLOOR_WG/WORLD_SURFACE_WG first-free heights; no chunk requests",
                "sha256", digest(canonical.toString()), "samples", List.copyOf(samples), "sampled_coordinates", diagnostics.sampledCoordinates(),
                "base_height_calls", diagnostics.baseHeightCalls(), "elapsed_nanos", diagnostics.elapsedNanos());
    }

    private static List<Target> manifest() {
        var targets = new ArrayList<Target>();
        for (int z = -165; z <= -159; z++) for (int x = -1; x <= 5; x++) targets.add(new Target(5, x, z));
        for (int z = -10; z <= -4; z++) for (int x = -172; x <= -166; x++) targets.add(new Target(7, x, z));
        check(targets.size() == SIZE, "Seed 3 control manifest must contain exactly 98 targets");
        return List.copyOf(targets);
    }

    private static long regionFiles(Path root) throws IOException {
        Path directory = root.resolve("region");
        if (!Files.isDirectory(directory)) return 0;
        long count = 0;
        try (var files = Files.newDirectoryStream(directory, "*.mca")) { for (Path ignored : files) count++; }
        return count;
    }

    private static String digest(String value) { return HexFormat.of().formatHex(sha256().digest(value.getBytes(StandardCharsets.UTF_8))); }
    private static MessageDigest sha256() {
        try { return MessageDigest.getInstance("SHA-256"); }
        catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
    private static void check(boolean condition, String message) { if (!condition) throw new IllegalStateException(message); }
    private record Target(int site, int x, int z) {
        long key() { return ChunkPos.asLong(x, z); }
        String coordinate() { return x + "," + z; }
        Map<String, Integer> evidence() { return Map.of("city_id", site, "chunk_x", x, "chunk_z", z); }
    }
    private record Loaded(long sequence, boolean newChunk) {}
    private record Identity(String id, byte[] encoded) {}
}
