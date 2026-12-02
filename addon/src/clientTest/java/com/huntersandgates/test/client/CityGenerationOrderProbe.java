package com.huntersandgates.test.client;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.worldgen.CityConstructionProtection;
import com.huntersandgates.worldgen.CityGenerationCoordinator;
import com.huntersandgates.worldgen.CityGenerationDomains;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.WorldCityServer;
import com.huntersandgates.worldgen.lostcities.LostCitiesIntegration;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import mcjty.lostcities.LostCities;
import mcjty.lostcities.LostCitiesImp;
import mcjty.lostcities.api.ILostCityInformation;
import mcjty.lostcities.api.LostCityEvent;
import mcjty.lostcities.worldgen.IDimensionInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.biome.FeatureSorter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.storage.LevelResource;

/** Server-owned, test-only probes; native generation callbacks only append bounded observations. */
final class CityGenerationOrderProbe {
    static final CountryConfig COUNTRIES = new CountryConfig(1, 8192, 8);
    static final int MANIFEST_SIZE = 98;
    static final int MIN_COLD_DISTANCE_CHUNKS = 64;
    static final String HASH_SCOPE = "all block registry IDs in the complete build-height 16x16 chunk, ordered y/z/x; mutable state properties excluded";
    private static final TicketType<ChunkPos> RETAIN = TicketType.create("huntersgates_city_audit", Comparator.comparingLong(ChunkPos::toLong));
    final String label;
    final long seed;
    final String folder;
    private volatile ServerLevel level;
    private volatile boolean aborted;
    private CitySitePlan plan;
    private String surveyFingerprint;
    private String profile;
    private Long actualLevelSeed;
    private Map<String, Object> featurePipeline = Map.of();
    private Map<String, Object> featurePipelineAtFinish = Map.of();
    private Map<String, Object> survey = Map.of();
    private Map<String, Object> generationPolicy = Map.of();
    private Map<String, Object> generationProgress = Map.of();
    private Map<String, Object> constructionProtection = Map.of();
    private volatile Map<Long, Target> watched = Map.of();
    private List<Target> manifest = List.of();
    private List<Target> ordered = List.of();
    private List<Integer> selectedSiteIds = List.of();
    private final List<Target> requested = new ArrayList<>();
    private final List<ChunkPos> retained = new ArrayList<>();
    private final Map<Long, Observation> observations = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong();
    private final AtomicInteger duplicates = new AtomicInteger();
    private final Map<Long, Snapshot> snapshots = new LinkedHashMap<>();
    private final Map<Long, Map<String, Object>> metadataReadback = new LinkedHashMap<>();
    private final Map<Integer, Representatives> representatives = new LinkedHashMap<>();
    private final Map<Block, Identity> blockIds = new IdentityHashMap<>();
    private ILostCityInformation nativeInformation;
    private IDimensionInfo nativeProvider;
    private CityAuditNativeGenerationRecorder nativeGenerationRecorder;
    private CityFeatureWriteTrace featureWriteTrace;
    private CityPhysicalAudit physicalAudit;
    private int scanIndex;
    private int peakTickets;
    private boolean coldVerified;
    private boolean providerVerified;
    private boolean providerFresh;
    private boolean oldPlanRemoved;
    private boolean scanned;
    private boolean stopped;
    private int minimumPlayerDistance;
    private int minimumSpawnDistance;
    private int coldNativeEvents;
    private int coldFullTargets;
    private volatile Map<String, Object> published;

    CityGenerationOrderProbe(String label, long seed, String folder) {
        this.label = label; this.seed = seed; this.folder = folder;
        check(label.equals("forward") || label.equals("reverse"), "Unknown generation-order direction");
        published = Map.of("label", label, "folder", folder, "seed", seed, "fresh_save_path", true);
    }

    boolean belongsTo(ServerLevel candidate) {
        return candidate.getServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName().toString().equals(folder);
    }

    /** Called at LOWEST Level.Load, after the production survey/plan and before spawn generation. */
    void bind(ServerLevel candidate) {
        check(level == null && belongsTo(candidate), "City audit attached to the wrong or repeated world");
        actualLevelSeed = candidate.getSeed();
        publish();
        check(candidate.getSeed() == seed, "The fresh world's actual seed differs from the requested seed");
        plan = WorldCityServer.planFor(candidate).orElseThrow(() -> new IllegalStateException("No active country city plan at Level.Load"));
        var result = WorldCityServer.terrainFor(candidate).orElseThrow(() -> new IllegalStateException("No persisted terrain survey at Level.Load"));
        var domains = WorldCityServer.coordinatedDomainsFor(candidate)
                .orElseThrow(() -> new IllegalStateException("Fresh city audit did not select the coordinated native policy"));
        generationPolicy = Map.of("schema", 3, "policy", CityGenerationDomains.POLICY,
                "fingerprint", CityGenerationDomains.fingerprint(domains));
        check(result.seed() == seed, "Terrain survey belongs to another seed");
        selectedSiteIds = plan.sites().stream().filter(site -> site.countryId() == 0 && !site.capital()
                        && result.admitted(site.countryId(), site.cityId()))
                .map(CitySitePlan.Site::cityId).sorted().limit(2).toList();
        check(selectedSiteIds.size() == 2, "At least two regional sites must be admitted naturally by the unchanged terrain survey");
        surveyFingerprint = result.fingerprint();
        var decisions = new ArrayList<Map<String, Object>>();
        for (var decision : result.decisions()) {
            var samples = new ArrayList<Map<String, Object>>();
            for (var sample : decision.samples()) samples.add(Map.of("x", sample.x(), "z", sample.z(),
                    "ocean_floor_height", sample.oceanFloorHeight(), "surface_height", sample.surfaceHeight()));
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("country_id", decision.countryId()); value.put("city_id", decision.cityId());
            value.put("origin_x", decision.originX()); value.put("origin_z", decision.originZ());
            value.put("selected_x", decision.selectedX()); value.put("selected_z", decision.selectedZ());
            value.put("radius", decision.radius()); value.put("candidate_index", decision.candidateIndex());
            value.put("sampled_coordinates", decision.sampledCoordinates()); value.put("outcome", decision.outcome().name());
            value.put("reason", decision.reason()); value.put("samples", List.copyOf(samples));
            decisions.add(Collections.unmodifiableMap(value));
        }
        var diagnostics = WorldCityServer.terrainDiagnosticsFor(candidate)
                .orElseThrow(() -> new IllegalStateException("A fresh world must expose its actual native terrain sampler diagnostics"));
        survey = Map.of("seed", result.seed(), "fingerprint", result.fingerprint(), "countries", result.countries(),
                "decisions", List.copyOf(decisions), "sampled_coordinates", result.sampledCoordinates(),
                "actual_source", "native NoiseBasedChunkGenerator base heights through CityTerrainSampler; no target chunk generation",
                "sampler_diagnostics", Map.of("sample_requests", diagnostics.sampleRequests(), "sampled_coordinates", diagnostics.sampledCoordinates(),
                        "base_height_calls", diagnostics.baseHeightCalls(), "elapsed_nanos", diagnostics.elapsedNanos()));
        var targets = new ArrayList<Target>();
        for (int cityId : selectedSiteIds) {
            var site = plan.sites().stream().filter(item -> item.countryId() == 0 && item.cityId() == cityId).findFirst().orElseThrow();
            int centerX = Math.floorDiv(site.centerX(), 16), centerZ = Math.floorDiv(site.centerZ(), 16);
            for (int z = centerZ - 3; z <= centerZ + 3; z++) for (int x = centerX - 3; x <= centerX + 3; x++) {
                check(site.containsChunk(x, z), "The fixed 7x7 manifest escaped its approved regional footprint");
                targets.add(new Target(0, cityId, x, z));
            }
        }
        check(targets.size() == MANIFEST_SIZE, "The audit must compare exactly two 7x7 regional manifests");
        manifest = List.copyOf(targets);
        var requestOrder = new ArrayList<>(targets);
        if (label.equals("reverse")) Collections.reverse(requestOrder);
        ordered = List.copyOf(requestOrder);
        Map<Long, Target> lookup = new LinkedHashMap<>();
        for (var target : targets) check(lookup.put(target.key(), target) == null, "Overlapping regional comparison manifests");
        watched = Map.copyOf(lookup);
        nativeGenerationRecorder = CityAuditNativeGenerationRecorder.bind(candidate, watched.keySet());
        featureWriteTrace = CityFeatureWriteTrace.bind(candidate, watched.keySet());
        var physicalSites = plan.sites().stream().filter(site -> site.countryId() == 0
                && selectedSiteIds.contains(site.cityId())).toList();
        physicalAudit = CityPhysicalAudit.bind(candidate, CityPhysicalAudit.protectedChunksForSites(candidate, physicalSites));
        // Publish level last: generation callbacks may run on worldgen threads.
        level = candidate;
        publish();
    }

    void observe(LostCityEvent event, String kind) {
        ServerLevel owner = level;
        if (owner == null || event.getWorld().getLevel() != owner) return;
        long key = ChunkPos.asLong(event.getChunkX(), event.getChunkZ());
        Target target = watched.get(key);
        if (target == null) return;
        Observation observation = new Observation(sequence.incrementAndGet(), kind, target);
        if (observations.putIfAbsent(key, observation) != null) duplicates.incrementAndGet();
    }

    void begin(ServerPlayer player, CityGenerationOrderProbe previous) {
        requireLevel(player);
        check(player.serverLevel().getChunkSource().getGenerator() instanceof NoiseBasedChunkGenerator, "Audit requires actual normal-noise generation");
        check(CountryServer.data(player.server).state().config().equals(COUNTRIES), "Creation did not persist the requested country configuration");
        check(CitySitePlan.of(seed, CountryServer.data(player.server).state().countries()).fingerprint().equals(plan.fingerprint()),
                "Published city plan and actual saved country geometry disagree");
        featurePipeline = featurePipeline(level);
        publish();
        profile = LostCitiesIntegration.selectedProfile(level);
        check(LostCitiesIntegration.PROFILE.equals(profile), "Actual native profile is not the country-city profile");
        coldNativeEvents = observations.size();
        ChunkPos spawn = new ChunkPos(level.getSharedSpawnPos());
        ChunkPos playerChunk = player.chunkPosition();
        minimumPlayerDistance = Integer.MAX_VALUE;
        minimumSpawnDistance = Integer.MAX_VALUE;
        for (Target target : manifest) {
            if (level.getChunkSource().getChunkNow(target.x(), target.z()) != null) coldFullTargets++;
            minimumPlayerDistance = Math.min(minimumPlayerDistance, distance(target, playerChunk));
            minimumSpawnDistance = Math.min(minimumSpawnDistance, distance(target, spawn));
        }
        publish();
        check(coldNativeEvents == 0 && observations.isEmpty() && duplicates.get() == 0,
                "Comparison targets generated before the ordered probe began");
        check(coldFullTargets == 0, "A comparison target was already FULL at the cold check");
        check(minimumPlayerDistance >= MIN_COLD_DISTANCE_CHUNKS && minimumSpawnDistance >= MIN_COLD_DISTANCE_CHUNKS,
                "Comparison targets are too near the actual player or spawn for independent discovery");
        coldVerified = true;
        nativeInformation = LostCities.lostCitiesImp.getLostInfo(level);
        check(nativeInformation instanceof LostCitiesImp.LostCityInformation, "Unexpected pinned native information implementation");
        var provider = ((LostCitiesImp.LostCityInformation) nativeInformation).dimensionInfo();
        check(provider.getWorld().getLevel() == level && provider.getSeed() == seed, "Native information still belongs to another world");
        nativeProvider = provider;
        providerVerified = true;
        if (previous != null) {
            check(previous.stopped && WorldCityServer.planFor(previous.level).isEmpty(), "The first world's plan survived its complete shutdown");
            check(previous.level != level && previous.nativeInformation != nativeInformation && previous.nativeProvider != nativeProvider,
                    "The second world reused the first world's native level or provider identity");
            check(!previous.folder.equals(folder), "Independent worlds must use distinct fresh save folders");
            check(previous.manifest.equals(manifest) && previous.plan.fingerprint().equals(plan.fingerprint())
                            && previous.surveyFingerprint.equals(surveyFingerprint),
                    "The fresh worlds did not independently produce the same saved geometry/survey/manifest");
            oldPlanRemoved = true;
        }
        providerFresh = true;
        player.setGameMode(GameType.SPECTATOR);
        level.setDayTime(6000);
        level.setWeatherParameters(1_000_000, 0, false, false);
        publish();
    }

    boolean generateNext(ServerPlayer player) {
        requireLevel(player);
        check(coldVerified && requested.size() < MANIFEST_SIZE, "Ordered generation ran before cold verification or after its limit");
        check(distanceToManifest(player.chunkPosition()) >= MIN_COLD_DISTANCE_CHUNKS, "The observer moved toward targets before generation/scan completed");
        Target target = ordered.get(requested.size());
        check(WorldCityServer.cityFactor(level, target.x(), target.z()) == 1, "The ordered target is no longer admitted");
        requested.add(target);
        ChunkAccess chunk = level.getChunk(target.x(), target.z(), ChunkStatus.FULL, true);
        check(!aborted, "City audit was canceled while its ordered FULL request was pending");
        check(chunk != null && chunk.getPersistedStatus().isOrAfter(ChunkStatus.FULL), "Ordered request did not return an actual FULL chunk");
        physicalAudit.observeFull(chunk);
        check(observations.containsKey(target.key()), "No actual native city/outside generation event was observed for the FULL target");
        ChunkPos position = new ChunkPos(target.x(), target.z());
        // Only retain AFTER this coordinate has completed its ordered FULL request.
        // Pre-ticketing the entire manifest would destroy the discovery-order proof.
        level.getChunkSource().addRegionTicket(RETAIN, position, 0, position);
        retained.add(position);
        peakTickets = Math.max(peakTickets, retained.size());
        check(retained.size() <= MANIFEST_SIZE && duplicates.get() == 0, "Generation/ticket evidence exceeded its bound or repeated a target");
        publish();
        return requested.size() == MANIFEST_SIZE;
    }

    boolean scanNext(ServerPlayer player) {
        requireLevel(player);
        check(requested.size() == MANIFEST_SIZE && scanIndex < MANIFEST_SIZE, "Full-height scan ran before the complete ordered request manifest");
        check(distanceToManifest(player.chunkPosition()) >= MIN_COLD_DISTANCE_CHUNKS, "Observer reached a city before comparison scans completed");
        Target target = manifest.get(scanIndex++);
        ChunkAccess chunk = level.getChunkSource().getChunkNow(target.x(), target.z());
        check(chunk != null, "Retained target unloaded; the scan must not issue a hidden chunk request");
        var generation = observations.get(target.key());
        NativeMetadata info = readNativeMetadata(target, generation);
        // Preserve actual blocks even when event/metadata consistency fails at this target.
        Snapshot sample = scan(chunk, target, info.nativeCity(), info.buildingType(), info.ground(), info.floors(),
                info.ruin(), info.explosions());
        snapshots.put(target.key(), sample);
        publish();
        check(generation != null && generation.kind().equals(info.nativeCity() ? "city" : "outside"),
                "Native generated-event kind and final chunk metadata disagree at " + target.coordinateKey());
        check(WorldCityServer.cityFactor(level, target.x(), target.z()) == 1, "Scanned target escaped the admitted plan");
        if (info.nativeCity()) check(info.ruin() == -1 && info.explosions() == 0, "Modern city contains native ruin/explosion decay");
        nativeGenerationRecorder.requireCompleteTarget(target.key());
        return scanIndex == MANIFEST_SIZE;
    }

    private NativeMetadata readNativeMetadata(Target target, Observation generation) {
        check(metadataReadback.size() < MANIFEST_SIZE && !metadataReadback.containsKey(target.key()),
                "Native metadata readback repeated or exceeded the fixed target manifest");
        Map<String, Object> diagnostic = new LinkedHashMap<>(target.evidence());
        diagnostic.put("read_index", scanIndex);
        diagnostic.put("recorded_event_kind", generation == null ? "missing" : generation.kind());
        diagnostic.put("stage", "reacquire");
        try {
            var previousWorld = nativeProvider.getWorld();
            diagnostic.put("previous_world_class", previousWorld == null ? "null" : previousWorld.getClass().getName());
            diagnostic.put("previous_world_matches_level", previousWorld != null && previousWorld.getLevel() == level);
            if (previousWorld instanceof WorldGenRegion region) {
                diagnostic.put("previous_region_center", List.of(region.getCenter().x, region.getCenter().z));
            }
            // The public API rebinds its provider to this ServerLevel. Reusing the
            // information object directly can otherwise retain a generation region.
            var rebound = LostCities.lostCitiesImp.getLostInfo(level);
            var provider = rebound instanceof LostCitiesImp.LostCityInformation implementation ? implementation.dimensionInfo() : null;
            diagnostic.put("reacquired_information_same", rebound == nativeInformation);
            diagnostic.put("reacquired_provider_same", provider == nativeProvider);
            diagnostic.put("stage", "check_native_identity");
            check(rebound == nativeInformation && provider == nativeProvider,
                    "Post-generation metadata reacquisition changed the native information or provider identity");
            check(previousWorld != null && previousWorld.getLevel() == level,
                    "Previous native metadata context belongs to another world");

            diagnostic.put("stage", "get_chunk_info");
            var before = provider.getWorld();
            diagnostic.put("before_read_world_class", before == null ? "null" : before.getClass().getName());
            diagnostic.put("before_read_is_actual_level", before == level);
            check(before == level, "Native metadata read did not bind the actual ServerLevel before getChunkInfo");
            var info = rebound.getChunkInfo(target.x(), target.z());
            diagnostic.put("generation_call", nativeGenerationRecorder.compareReadback(target.key(), info));
            var after = provider.getWorld();
            diagnostic.put("after_read_world_class", after == null ? "null" : after.getClass().getName());
            diagnostic.put("after_read_is_actual_level", after == level);
            check(after == level, "Native metadata context changed during getChunkInfo");

            diagnostic.put("stage", "extract_metadata");
            boolean city = info.isCity();
            String building = info.getBuildingType();
            diagnostic.put("native_city", city);
            diagnostic.put("native_building", building);
            int ground = rebound.getRealHeight(info.getCityLevel());
            int floors = info.getNumFloors(), ruin = info.getRuinLevel(), explosions = info.getExplosions().size();
            diagnostic.put("native_ground_y", ground); diagnostic.put("native_floors", floors);
            diagnostic.put("native_ruin_level", ruin); diagnostic.put("native_explosions", explosions);
            // Lazy metadata such as the damage area can also consult the provider.
            // These checks detect context changes; they do not claim atomicity.
            var afterMetadata = provider.getWorld();
            diagnostic.put("after_metadata_world_class", afterMetadata == null ? "null" : afterMetadata.getClass().getName());
            diagnostic.put("after_metadata_is_actual_level", afterMetadata == level);
            check(afterMetadata == level, "Native metadata context changed during complete metadata extraction");
            diagnostic.put("stage", "complete");
            return new NativeMetadata(city, building, ground, floors, ruin, explosions);
        } catch (RuntimeException | Error error) {
            String message = error.getClass().getName() + ": " + String.valueOf(error.getMessage());
            diagnostic.put("error", message.substring(0, Math.min(512, message.length())));
            throw error;
        } finally {
            // Publish even a failing target before the event-kind assertion or
            // exception escapes. Keep context diagnostics outside block equality.
            metadataReadback.put(target.key(), Collections.unmodifiableMap(new LinkedHashMap<>(diagnostic)));
            publish();
        }
    }

    void finish(ServerPlayer player) {
        requireLevel(player);
        featurePipelineAtFinish = featurePipeline(level);
        // Retain the raw ordered identities as well as their digests before a
        // failed comparison reports; this lookup does not request chunks.
        publish();
        check(featurePipeline.equals(featurePipelineAtFinish), "Public biome/feature index inputs changed during the city audit");
        check(requested.size() == MANIFEST_SIZE && snapshots.size() == MANIFEST_SIZE, "Comparison manifest was not completely generated and scanned");
        check(metadataReadback.keySet().equals(watched.keySet()), "Native metadata readback does not cover the exact target manifest");
        nativeGenerationRecorder.requireComplete();
        check(((Number) featureWriteTrace.evidence().get("error_count")).longValue() == 0,
                "The bounded feature-write observer recorded errors");
        check(observations.keySet().equals(watched.keySet()) && duplicates.get() == 0, "Actual native generation set differs from the exact watched manifest");
        var expectedOrder = new ArrayList<>(selectedSiteIds);
        if (label.equals("reverse")) Collections.reverse(expectedOrder);
        check(firstSiteOrder().equals(expectedOrder), "Actual native regional generation order did not follow the reversed discovery order");
        for (int cityId : selectedSiteIds) {
            Snapshot building = null, street = null;
            for (Target target : manifest) {
                if (target.cityId() != cityId) continue;
                Snapshot sample = snapshots.get(target.key());
                if (building == null && sample.nativeCity() && sample.buildingType() != null && sample.aboveManufactured() >= 128
                        && sample.aboveGlass() >= 8 && sample.aboveHeightSpan() >= 8) building = sample;
                if (street == null && sample.nativeCity() && sample.buildingType() == null && sample.pavedColumns() >= 128
                        && sample.clearColumns() >= 96 && sample.throughLines() >= 1) street = sample;
            }
            check(building != null && street != null, "Regional city " + cityId + " has no verified physical building and clear paved street in the fixed manifest");
            representatives.put(cityId, new Representatives(building, street));
        }
        physicalAudit.finish();
        scanned = true;
        publish();
    }

    View viewOrdinal(int ordinal) {
        check(scanned, "Cannot show a regional city before comparison generation and scans finish");
        check(ordinal == 1 || ordinal == 2, "Only the two deterministically selected regional views are available");
        int cityId = selectedSiteIds.get(ordinal - 1);
        Representatives chosen = representatives.get(cityId);
        var site = plan.sites().stream().filter(item -> item.countryId() == 0 && item.cityId() == cityId).findFirst().orElseThrow();
        double x = site.centerX() - site.radius() * .60, z = site.centerZ() + site.radius() * .90;
        double y = chosen.building.ground() + Math.max(64, Math.min(100, chosen.building.floors() * 6 + 20));
        double targetY = chosen.building.ground() + 20;
        float yaw = (float) Math.toDegrees(Math.atan2(-(site.centerX() - x), site.centerZ() - z));
        float pitch = (float) -Math.toDegrees(Math.atan2(targetY - y, Math.hypot(site.centerX() - x, site.centerZ() - z)));
        return new View(label, 0, cityId, x, y, z, yaw, pitch, chosen.building.target(), chosen.street.target(),
                chosen.building.hash(), chosen.street.hash(), plan.fingerprint(), surveyFingerprint);
    }

    void releaseTickets() {
        if (level == null) {
            if (nativeGenerationRecorder != null) nativeGenerationRecorder.stop();
            if (featureWriteTrace != null) featureWriteTrace.stop();
            if (physicalAudit != null) physicalAudit.stop();
            publish();
            return;
        }
        check(level.getServer().isSameThread(), "Fixture tickets must be released on their server thread");
        for (ChunkPos position : retained) level.getChunkSource().removeRegionTicket(RETAIN, position, 0, position);
        retained.clear();
        if (nativeGenerationRecorder != null) nativeGenerationRecorder.stop();
        if (featureWriteTrace != null) featureWriteTrace.stop();
        if (physicalAudit != null) physicalAudit.stop();
        publish();
    }

    void confirmStopped() {
        check(level != null && WorldCityServer.planFor(level).isEmpty(), "A closed world's production city plan remains published");
        check(retained.isEmpty(), "Fixture retained tickets after its world closed");
        stopped = true;
        publish();
    }

    Map<String, Object> evidence() { return published; }
    int requestCount() { return ((Number) published.getOrDefault("explicit_full_requests", 0)).intValue(); }
    void abort() {
        aborted = true;
        if (nativeGenerationRecorder != null) nativeGenerationRecorder.stop();
        if (featureWriteTrace != null) featureWriteTrace.stop();
        if (physicalAudit != null) physicalAudit.stop();
    }

    static Map<String, Object> compare(CityGenerationOrderProbe first, CityGenerationOrderProbe second) {
        check(first.scanned && second.scanned && first.stopped, "Both complete independent-world scans are required");
        check(first.seed == second.seed && !first.folder.equals(second.folder) && first.level != second.level, "The comparison did not use two fresh same-seed worlds");
        check(!first.featurePipeline.isEmpty() && first.featurePipeline.equals(second.featurePipeline)
                        && first.featurePipelineAtFinish.equals(second.featurePipelineAtFinish),
                "Public biome/placed-feature identities or indices differ between the independent city worlds");
        check(first.profile.equals(second.profile) && first.plan.sites().equals(second.plan.sites())
                        && first.plan.fingerprint().equals(second.plan.fingerprint())
                        && first.surveyFingerprint.equals(second.surveyFingerprint), "Fresh world geometry, profile or survey changed");
        check(!first.generationPolicy.isEmpty() && first.generationPolicy.equals(second.generationPolicy),
                "Independent worlds selected different city generation policies");
        check(first.manifest.equals(second.manifest), "Comparison coordinates differ");
        var reverse = new ArrayList<>(first.requested); Collections.reverse(reverse);
        check(reverse.equals(second.requested), "FULL request sequences are not exact reverses");
        var reverseSites = new ArrayList<>(first.selectedSiteIds); Collections.reverse(reverseSites);
        check(first.selectedSiteIds.equals(second.selectedSiteIds) && first.firstSiteOrder().equals(first.selectedSiteIds)
                && second.firstSiteOrder().equals(reverseSites), "Native regional generation order was not reversed");
        check(first.observations.keySet().equals(first.watched.keySet()) && second.observations.keySet().equals(second.watched.keySet())
                        && first.duplicates.get() == 0 && second.duplicates.get() == 0, "Native observation sets are incomplete or duplicated");
        for (Target target : first.manifest) {
            Snapshot a = first.snapshots.get(target.key()), b = second.snapshots.get(target.key());
            check(a.evidence().equals(b.evidence()), "Actual full-height block or native metadata differs between discovery orders at " + target.coordinateKey());
        }
        check(first.representatives.equals(second.representatives), "Deterministically selected physical examples differ across worlds");
        check(first.requested.size() + second.requested.size() == 196, "The pair must perform exactly 196 explicit FULL requests");
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("scope", "two fresh normal worlds with opposite regional discovery and FULL request orders; not every internal scheduler order");
        for (String flag : List.of("worlds_distinct", "profile_equal", "geometry_equal", "survey_equal", "manifest_equal",
                "request_order_reversed", "native_site_order_reversed", "native_event_sets_complete", "all_block_hashes_equal",
                "all_native_metadata_equal", "all_block_counts_equal", "representatives_equal", "feature_pipeline_equal",
                "generation_policy_equal")) result.put(flag, true);
        result.put("matched_chunks", MANIFEST_SIZE); result.put("explicit_full_requests", 196);
        return Map.copyOf(result);
    }

    private Snapshot scan(ChunkAccess chunk, Target target, boolean nativeCity, String building, int ground,
                          int floors, int ruin, int explosions) {
        try {
            int minY = level.getMinBuildHeight(), maxY = level.getMaxBuildHeight() - 1;
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update((target.x() + ":" + target.z() + ":" + minY + ":" + maxY + "\n").getBytes(StandardCharsets.UTF_8));
            Map<String, Integer> counts = new TreeMap<>(), aboveCounts = new TreeMap<>();
            int manufactured = 0, glass = 0, lowest = Integer.MAX_VALUE, highest = Integer.MIN_VALUE;
            var pos = new BlockPos.MutableBlockPos();
            int blockX = target.x() * 16, blockZ = target.z() * 16;
            for (int y = minY; y <= maxY; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                Identity identity = identity(chunk.getBlockState(pos.set(blockX + x, y, blockZ + z)).getBlock());
                digest.update(identity.encoded()); counts.merge(identity.id(), 1, Integer::sum);
                if (y > ground && y <= ground + 96) {
                    aboveCounts.merge(identity.id(), 1, Integer::sum);
                    if (manufactured(identity.id())) { manufactured++; lowest = Math.min(lowest, y); highest = Math.max(highest, y); }
                    if (identity.id().contains("glass")) glass++;
                }
            }
            boolean[][] clear = new boolean[16][16];
            int paved = 0, clearPaved = 0, through = 0, surfaceMin = Integer.MAX_VALUE, surfaceMax = Integer.MIN_VALUE, wet = 0;
            for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                boolean any = false;
                for (int y = ground - 2; y <= ground + 7; y++) {
                    String id = identity(chunk.getBlockState(pos.set(blockX + x, y, blockZ + z)).getBlock()).id();
                    if (!paving(id)) continue;
                    any = true;
                    if (chunk.getBlockState(pos.set(blockX + x, y + 1, blockZ + z)).isAir()
                            && chunk.getBlockState(pos.set(blockX + x, y + 2, blockZ + z)).isAir()
                            && chunk.getBlockState(pos.set(blockX + x, y + 3, blockZ + z)).isAir()) clear[x][z] = true;
                }
                if (any) paved++;
                if (clear[x][z]) clearPaved++;
                int height = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                surfaceMin = Math.min(surfaceMin, height); surfaceMax = Math.max(surfaceMax, height);
                if (!chunk.getBlockState(pos.set(blockX + x, height, blockZ + z)).getFluidState().isEmpty()) wet++;
            }
            for (int line = 0; line < 16; line++) {
                boolean x = true, z = true;
                for (int offset = 0; offset < 16; offset++) { x &= clear[offset][line]; z &= clear[line][offset]; }
                if (x) through++; if (z) through++;
            }
            return new Snapshot(target, minY, maxY, nativeCity, building, ground, floors, ruin, explosions,
                    HexFormat.of().formatHex(digest.digest()), Map.copyOf(counts), Map.copyOf(aboveCounts), manufactured, glass,
                    manufactured == 0 ? 0 : highest - lowest + 1, paved, clearPaved, through, surfaceMin, surfaceMax, wet);
        } catch (java.security.NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }

    private Identity identity(Block block) {
        return blockIds.computeIfAbsent(block, value -> {
            String id = BuiltInRegistries.BLOCK.getKey(value).toString();
            return new Identity(id, (id + "\n").getBytes(StandardCharsets.UTF_8));
        });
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
        try {
            String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(canonical.toString().getBytes(StandardCharsets.UTF_8)));
            return Map.of("source", "Public FeatureSorter reconstruction from the actual generator's possibleBiomes and getBiomeGenerationSettings; no private supplier access",
                    "possible_biomes", biomeIds, "placed_features_by_step_and_index", List.copyOf(stepIds), "sha256", hash);
        } catch (java.security.NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }

    private int distanceToManifest(ChunkPos position) {
        return manifest.stream().mapToInt(target -> distance(target, position)).min().orElseThrow();
    }
    private static int distance(Target target, ChunkPos position) {
        return Math.max(Math.abs(target.x() - position.x), Math.abs(target.z() - position.z));
    }
    private void requireLevel(ServerPlayer player) {
        check(!aborted && level != null && player.serverLevel() == level && level.getServer().isSameThread(), "Probe used the wrong level/thread or was canceled");
    }

    private List<Integer> firstSiteOrder() {
        return observations.values().stream().sorted(Comparator.comparingLong(Observation::sequence))
                .map(item -> item.target().cityId()).distinct().toList();
    }

    private void publish() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("label", label); data.put("folder", folder); data.put("seed", seed); data.put("fresh_save_path", true);
        if (actualLevelSeed != null) data.put("actual_level_seed", actualLevelSeed);
        data.put("feature_pipeline", featurePipeline);
        data.put("feature_pipeline_at_finish", featurePipelineAtFinish);
        data.put("feature_pipeline_sha256_at_finish", featurePipelineAtFinish.getOrDefault("sha256", ""));
        data.put("native_generation_calls", nativeGenerationRecorder == null ? Map.of() : nativeGenerationRecorder.evidence());
        data.put("feature_write_trace", featureWriteTrace == null ? Map.of() : featureWriteTrace.evidence());
        data.put("physical_city_output", physicalAudit == null ? Map.of() : physicalAudit.evidence());
        if (level != null && WorldCityServer.coordinatedDomainsFor(level).isPresent()) {
            generationProgress = CityGenerationCoordinator.diagnostics(level);
            constructionProtection = CityConstructionProtection.diagnostics(level);
        }
        data.put("generation_policy", generationPolicy);
        data.put("generation_coordinator", generationProgress);
        data.put("construction_protection", constructionProtection);
        data.put("profile", profile == null ? "" : profile);
        data.put("geometry_fingerprint", plan == null ? "" : plan.fingerprint()); data.put("survey", survey);
        data.put("saved_geometry", plan == null ? List.of() : plan.sites().stream().map(site -> Map.of(
                "country_id", site.countryId(), "city_id", site.cityId(), "center_x", site.centerX(), "center_z", site.centerZ(),
                "radius", site.radius(), "capital", site.capital(),
                "chunk_bounds", List.of(site.minChunkX(), site.minChunkZ(), site.maxChunkX(), site.maxChunkZ()))).toList());
        data.put("manifest", manifest.stream().map(Target::evidence).toList());
        data.put("selected_site_ids", selectedSiteIds);
        data.put("request_order", requested.stream().map(target -> List.of(target.x(), target.z())).toList());
        data.put("explicit_full_requests", requested.size()); data.put("scanned_chunks", snapshots.size());
        data.put("retained_tickets", retained.size()); data.put("peak_retained_tickets", peakTickets);
        data.put("cold_check", Map.of("verified", coldVerified, "native_events_before_requests", coldNativeEvents,
                "full_targets_before_requests", coldFullTargets,
                "no_full_target_chunks", coldVerified, "minimum_player_distance_chunks", minimumPlayerDistance,
                "minimum_spawn_distance_chunks", minimumSpawnDistance, "required_distance_chunks", MIN_COLD_DISTANCE_CHUNKS));
        data.put("lifecycle", Map.of("provider_matches_level", providerVerified, "provider_fresh", providerFresh,
                "previous_world_plan_removed", oldPlanRemoved, "own_plan_removed_after_close", stopped));
        data.put("native_observations", Map.of("unique_chunks", observations.size(), "duplicates", duplicates.get(),
                "first_site_order", firstSiteOrder(), "events", observations.values().stream()
                        .sorted(Comparator.comparingLong(Observation::sequence)).map(Observation::evidence).toList()));
        Map<String, Object> chunks = new LinkedHashMap<>();
        snapshots.values().forEach(sample -> chunks.put(sample.target().coordinateKey(), sample.evidence()));
        data.put("chunks", Map.copyOf(chunks));
        Map<String, Object> readback = new LinkedHashMap<>();
        for (Target target : manifest) {
            Map<String, Object> entry = metadataReadback.get(target.key());
            if (entry != null) readback.put(target.coordinateKey(), entry);
        }
        data.put("metadata_readback", Map.copyOf(readback));
        Map<String, Object> examples = new LinkedHashMap<>();
        for (int ordinal = 0; ordinal < selectedSiteIds.size(); ordinal++) {
            int cityId = selectedSiteIds.get(ordinal);
            Representatives pair = representatives.get(cityId);
            if (pair != null) examples.put("regional_" + (ordinal + 1), Map.of("country_id", 0, "city_id", cityId,
                    "building", pair.building.target().coordinateKey(), "street", pair.street.target().coordinateKey()));
        }
        data.put("representatives", Map.copyOf(examples));
        data.put("scans_complete", scanned);
        published = Map.copyOf(data);
    }

    private static boolean manufactured(String id) {
        return paving(id) || id.contains("glass") || id.contains("_planks") || id.contains("iron_bars")
                || id.contains("_stairs") || id.contains("_bricks") || id.equals("minecraft:bricks") || id.contains("quartz");
    }
    private static boolean paving(String id) {
        return id.endsWith("_concrete") || id.endsWith("_terracotta") || id.contains("smooth_stone")
                || id.contains("smooth_quartz") || id.equals("minecraft:bricks")
                || id.equals("minecraft:stone_bricks") || id.equals("minecraft:quartz_block");
    }
    static void check(boolean value, String message) { if (!value) throw new IllegalStateException(message); }

    record Target(int countryId, int cityId, int x, int z) {
        long key() { return ChunkPos.asLong(x, z); }
        String coordinateKey() { return x + "," + z; }
        Map<String, Object> evidence() { return Map.of("country_id", countryId, "city_id", cityId, "chunk_x", x, "chunk_z", z); }
    }
    record View(String worldLabel, int countryId, int cityId, double x, double y, double z, float yaw, float pitch,
                Target building, Target street, String buildingHash, String streetHash, String geometryFingerprint, String surveyFingerprint) {}
    private record Identity(String id, byte[] encoded) {}
    private record Observation(long sequence, String kind, Target target) {
        Map<String, Object> evidence() {
            var data = new LinkedHashMap<>(target.evidence()); data.put("sequence", sequence); data.put("kind", kind);
            return Map.copyOf(data);
        }
    }
    private record Representatives(Snapshot building, Snapshot street) {}
    private record NativeMetadata(boolean nativeCity, String buildingType, int ground, int floors, int ruin, int explosions) {}
    private record Snapshot(Target target, int minY, int maxY, boolean nativeCity, String buildingType, int ground, int floors,
                            int ruin, int explosions, String hash, Map<String, Integer> counts, Map<String, Integer> aboveCounts,
                            int aboveManufactured, int aboveGlass, int aboveHeightSpan, int pavedColumns, int clearColumns,
                            int throughLines, int surfaceMin, int surfaceMax, int wetSurfaceColumns) {
        Map<String, Object> evidence() {
            Map<String, Object> data = new LinkedHashMap<>(target.evidence());
            data.put("min_y", minY); data.put("max_y", maxY); data.put("block_count", (maxY - minY + 1) * 256);
            data.put("sha256", hash); data.put("hash_scope", HASH_SCOPE); data.put("block_counts", counts);
            data.put("native_city", nativeCity); data.put("native_building", buildingType); data.put("ground_y", ground);
            data.put("floors", floors); data.put("ruin_level", ruin); data.put("explosions", explosions);
            data.put("above_ground_block_counts", aboveCounts); data.put("above_ground_manufactured", aboveManufactured);
            data.put("above_ground_glass", aboveGlass); data.put("above_ground_height_span", aboveHeightSpan);
            data.put("above_ground_min_y", ground + 1); data.put("above_ground_max_y", Math.min(maxY, ground + 96));
            data.put("paved_columns", pavedColumns); data.put("clear_paved_columns", clearColumns);
            data.put("through_paved_lines", throughLines); data.put("clearance_blocks", 3);
            data.put("surface_height_min", surfaceMin); data.put("surface_height_max", surfaceMax);
            data.put("wet_surface_columns", wetSurfaceColumns);
            return Collections.unmodifiableMap(data);
        }
    }
}
