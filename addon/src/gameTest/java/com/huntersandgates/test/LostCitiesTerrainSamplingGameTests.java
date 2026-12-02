package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountryModel;
import com.huntersandgates.worldgen.CityTerrainSampler;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.DistanceManager;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Reviewed native noise, unsupported-generator and chunk-request boundaries. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class LostCitiesTerrainSamplingGameTests {
    private static final String BATCH = "huntersgates_lostcities_terrain";
    private static final long[] CALIBRATION_SEEDS = {4781901L, 20261201L, 42L, 7L, 123456789L, -12345L};
    private static final int[][] REMOTE_POINTS = {
            {1_700_008, -1_700_008}, {1_700_024, -1_700_024}, {1_700_104, -1_700_104},
            {-1_700_008, 1_700_008}, {-1_700_024, 1_700_024}, {-1_700_104, 1_700_104}
    };

    private LostCitiesTerrainSamplingGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 80, batch = BATCH)
    public static void liveFactoryAndUnknownSubclassNeverInventSupportedGeneration(GameTestHelper helper) {
        ServerLevel level = helper.getLevel().getServer().overworld();
        ServerChunkCache source = level.getChunkSource();
        ChunkSnapshot before = chunkSnapshot(source);
        CityTerrainSampler live = CityTerrainSampler.create(level);
        boolean reviewed = source.getGenerator().getClass() == NoiseBasedChunkGenerator.class;
        helper.assertTrue(live.supported() == reviewed
                        && live.generatorClassName().equals(source.getGenerator().getClass().getName()),
                "The production factory reports the actual world's exact generator class");
        if (reviewed) {
            var view = LevelHeightAccessor.create(level.getMinBuildHeight(), level.getHeight());
            var heights = live.sample(REMOTE_POINTS[0][0], REMOTE_POINTS[0][1]);
            helper.assertTrue(heights.oceanFloorHeight() == source.getGenerator().getBaseHeight(
                            REMOTE_POINTS[0][0], REMOTE_POINTS[0][1], Heightmap.Types.OCEAN_FLOOR_WG, view, source.randomState())
                            && heights.surfaceHeight() == source.getGenerator().getBaseHeight(
                            REMOTE_POINTS[0][0], REMOTE_POINTS[0][1], Heightmap.Types.WORLD_SURFACE_WG, view, source.randomState()),
                    "Production sampling uses the world's current RandomState and height range");
        } else {
            helper.assertTrue(live.status().equals(CityTerrainSampler.UNSUPPORTED_GENERATOR),
                    "The real flat GameTest world has an explicit persistable unsupported outcome");
            var unsupported = CityTerrainSurvey.unsupported(level.getSeed(),
                    CountryModel.generate(level.getSeed(), new CountryConfig(1, 1024, 1)));
            helper.assertTrue(unsupported.admittedSiteCount() == 0 && unsupported.sampledCoordinates() == 0
                            && unsupported.decisions().stream().allMatch(d -> d.outcome() == CityTerrainSurvey.Outcome.UNSUPPORTED),
                    "An unsupported generator cannot acquire physical city sites or fabricated terrain samples");
            assertSamplingRejected(helper, live);
        }

        NativeNoise nativeInputs = nativeNoise(level, CALIBRATION_SEEDS[0]);
        NoiseBasedChunkGenerator unreviewed = new NoiseBasedChunkGenerator(
                nativeInputs.generator().getBiomeSource(), nativeInputs.generator().generatorSettings()) {
            @Override
            public int getBaseHeight(int x, int z, Heightmap.Types type,
                                     LevelHeightAccessor view, RandomState randomState) {
                throw new AssertionError("An unreviewed generator override must never be invoked");
            }
        };
        CityTerrainSampler subclass = CityTerrainSampler.fromGenerationInputs(unreviewed, nativeInputs.randomState(),
                nativeInputs.minY(), nativeInputs.height());
        helper.assertTrue(!subclass.supported(), "An instanceof check must not admit a generator subclass");
        assertSamplingRejected(helper, subclass);
        helper.assertTrue(before.equals(chunkSnapshot(source)),
                "Factory checks and unsupported sampling preserve all native tickets and visible chunk holders");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 120, batch = BATCH)
    public static void nativePairedHeightsAreRepeatableWithoutChunkRequests(GameTestHelper helper) {
        ServerLevel level = helper.getLevel().getServer().overworld();
        ServerChunkCache source = level.getChunkSource();
        assertRemoteChunksAbsent(helper, source);
        ChunkSnapshot before = chunkSnapshot(source);
        NativeNoise forwardInputs = nativeNoise(level, CALIBRATION_SEEDS[0]);
        NativeNoise reverseInputs = nativeNoise(level, CALIBRATION_SEEDS[0]);
        CityTerrainSampler forward = forwardInputs.sampler();
        CityTerrainSampler reverse = reverseInputs.sampler();
        List<CityTerrainSurvey.Heights> expected = new ArrayList<>();
        LevelHeightAccessor detached = LevelHeightAccessor.create(forwardInputs.minY(), forwardInputs.height());
        for (int[] point : REMOTE_POINTS) {
            var heights = forward.sample(point[0], point[1]);
            expected.add(heights);
            helper.assertTrue(heights.oceanFloorHeight() == forwardInputs.generator().getBaseHeight(point[0], point[1],
                            Heightmap.Types.OCEAN_FLOOR_WG, detached, forwardInputs.randomState())
                            && heights.surfaceHeight() == forwardInputs.generator().getBaseHeight(point[0], point[1],
                            Heightmap.Types.WORLD_SURFACE_WG, detached, forwardInputs.randomState()),
                    "Both values are the reviewed native first-free heights, including fluid-sensitive surface height");
        }
        for (int i = REMOTE_POINTS.length - 1; i >= 0; i--) {
            int[] point = REMOTE_POINTS[i];
            helper.assertTrue(reverse.sample(point[0], point[1]).equals(expected.get(i)),
                    "Independent native RandomStates give identical heights in reverse sampling order");
            helper.assertTrue(forward.sample(point[0], point[1]).equals(expected.get(i)),
                    "A cached coordinate returns the same immutable pair");
        }
        var measured = forward.diagnostics();
        helper.assertTrue(measured.sampleRequests() == REMOTE_POINTS.length * 2L
                        && measured.sampledCoordinates() == REMOTE_POINTS.length
                        && measured.baseHeightCalls() == REMOTE_POINTS.length * 2L
                        && measured.elapsedNanos() >= 0,
                "Diagnostics count native calls once per pair; repeated samples are cache hits");
        helper.assertTrue(reverse.diagnostics().baseHeightCalls() == REMOTE_POINTS.length * 2L,
                "The independently ordered session performs the same bounded native work");
        assertRemoteChunksAbsent(helper, source);
        helper.assertTrue(before.equals(chunkSnapshot(source)),
                "Noise sampling adds no native tickets or chunk holders, including requests not yet loaded");
        helper.succeed();
    }

    /**
     * A fixed diagnostic set for choosing subsequent rendered-world fixtures.
     * No seed is changed, retried or forced to pass; every outcome is recorded.
     */
    @GameTest(template = "empty", timeoutTicks = 1200, batch = BATCH)
    public static void recordsFixedSeedTerrainCalibrationWithoutGeneratingWorldChunks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel().getServer().overworld();
        ServerChunkCache source = level.getChunkSource();
        ChunkSnapshot before = chunkSnapshot(source);
        List<Map<String, Object>> cases = new ArrayList<>();
        cases.add(calibrationCase(helper, level, CALIBRATION_SEEDS[0], new CountryConfig(1, 1024, 1)));
        boolean explore = Boolean.getBoolean("huntersgates.cityTerrainExplore");
        var regionalSeeds = new LinkedHashSet<Long>();
        for (long seed : CALIBRATION_SEEDS) regionalSeeds.add(seed);
        if (explore) for (long seed = 0; seed < 64; seed++) regionalSeeds.add(seed);
        for (long seed : regionalSeeds)
            cases.add(calibrationCase(helper, level, seed, new CountryConfig(1, 8192, 2)));
        var smallCountrySeeds = new LinkedHashSet<Long>(); smallCountrySeeds.add(9L);
        if (explore) for (long seed = 0; seed < 64; seed++) smallCountrySeeds.add(seed);
        for (long seed : smallCountrySeeds)
            cases.add(calibrationCase(helper, level, seed, new CountryConfig(1, 1024, 1)));
        var eightRegionalSeeds = new LinkedHashSet<Long>();
        eightRegionalSeeds.add(3L); eightRegionalSeeds.add(19L); eightRegionalSeeds.add(23L);
        if (explore) for (long seed = 0; seed < 64; seed++) eightRegionalSeeds.add(seed);
        for (long seed : eightRegionalSeeds)
            cases.add(calibrationCase(helper, level, seed, new CountryConfig(1, 8192, 8)));
        helper.assertTrue(before.equals(chunkSnapshot(source)),
                "All fixed-seed calibration surveys preserve the real world's tickets and chunk holders");
        List<Long> bothRegional = cases.stream()
                .filter(row -> ((CountryConfig) row.get("config")).regionalCities() == 2)
                .filter(row -> ((Number) row.get("admittedRegionalSites")).intValue() == 2)
                .map(row -> (Long) row.get("seed")).toList();
        List<Long> capitalAndRegional = cases.stream()
                .filter(row -> ((CountryConfig) row.get("config")).countrySize() == 1024)
                .filter(row -> ((Number) row.get("admittedSites")).intValue() == 2)
                .map(row -> (Long) row.get("seed")).toList();
        List<Long> atLeastTwoRegional = cases.stream()
                .filter(row -> ((CountryConfig) row.get("config")).regionalCities() == 8)
                .filter(row -> ((Number) row.get("admittedRegionalSites")).intValue() >= 2)
                .map(row -> (Long) row.get("seed")).toList();
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("schema", 1);
        report.put("policyId", CityTerrainSurvey.POLICY_ID);
        report.put("policyVersion", CityTerrainSurvey.POLICY_VERSION);
        report.put("explorationEnabled", explore);
        report.put("scope", "Raw native noise and nine-point suitability only; no generated city blocks or foundation guarantee");
        report.put("nativeNoiseSettings", NoiseGeneratorSettings.OVERWORLD.location().toString());
        report.put("biomeSource", "minecraft:normal world preset");
        report.put("fixedSeedsWithBothRegionalSitesAdmitted", bothRegional);
        report.put("fixedSeedsWithCapitalAndRegionalAdmitted", capitalAndRegional);
        report.put("fixedSeedsWithAtLeastTwoRegionalSitesAdmitted", atLeastTwoRegional);
        report.put("chunkTicketsAndHoldersUnchanged", true);
        report.put("cases", cases);
        var output = level.getServer().getServerDirectory().resolve("terrain-evidence").resolve("terrain-calibration.json");
        try {
            Files.createDirectories(output.toAbsolutePath().getParent());
            Files.writeString(output, new GsonBuilder().setPrettyPrinting().create().toJson(report));
        } catch (IOException failure) {
            throw new AssertionError("Could not write the native terrain calibration evidence", failure);
        }
        LogUtils.getLogger().info("Terrain calibration recorded all {} fixed cases at {}; both of two regional sites: {}; capital and regional: {}; at least two of eight regional sites: {}",
                cases.size(), output.toAbsolutePath(), bothRegional, capitalAndRegional, atLeastTwoRegional);
        helper.succeed();
    }

    private static Map<String, Object> calibrationCase(GameTestHelper helper, ServerLevel level, long seed, CountryConfig config) {
        NativeNoise inputs = nativeNoise(level, seed);
        CityTerrainSampler sampler = inputs.sampler();
        var originalCountries = CountryModel.generate(seed, config);
        long started = System.nanoTime();
        var survey = CityTerrainSurvey.survey(seed, originalCountries, sampler);
        long surveyNanos = System.nanoTime() - started;
        var diagnostics = sampler.diagnostics();
        List<Integer> pinnedAdmittedIds = null;
        if (seed == 9 && config.equals(new CountryConfig(1, 1024, 1))) pinnedAdmittedIds = List.of(0, 1);
        if (seed == 3 && config.equals(new CountryConfig(1, 8192, 8))) pinnedAdmittedIds = List.of(5, 7);
        if (seed == 19 && config.equals(new CountryConfig(1, 8192, 8))) pinnedAdmittedIds = List.of(1, 3, 8);
        if (seed == 23 && config.equals(new CountryConfig(1, 8192, 8))) pinnedAdmittedIds = List.of(4, 5);
        if (pinnedAdmittedIds != null) {
            var admittedIds = survey.decisions().stream().filter(CityTerrainSurvey.Decision::admitted)
                    .map(CityTerrainSurvey.Decision::cityId).toList();
            helper.assertTrue(admittedIds.equals(pinnedAdmittedIds),
                    "Selected native fixture seed " + seed + " changed admission: expected " + pinnedAdmittedIds + ", found " + admittedIds);
        }
        helper.assertTrue(diagnostics.baseHeightCalls() == diagnostics.sampledCoordinates() * 2L
                        && diagnostics.sampledCoordinates() <= survey.sampledCoordinates()
                        && survey.sampledCoordinates() <= survey.decisions().size() * CityTerrainSurvey.MAX_SAMPLES_PER_SITE,
                "Each calibration has bounded real paired native calls and separately counted per-site coordinates");
        List<Map<String, Object>> decisions = new ArrayList<>();
        List<Integer> admittedRegionalIds = new ArrayList<>();
        int admittedRegional = 0;
        for (var decision : survey.decisions()) {
            var original = originalCountries.get(decision.countryId()).cities().get(decision.cityId());
            List<CityTerrainSurvey.Sample> originalSamples = new ArrayList<>();
            for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) {
                int x = original.x() + dx * original.radius(), z = original.z() + dz * original.radius();
                var heights = sampler.sample(x, z);
                originalSamples.add(new CityTerrainSurvey.Sample(x, z, heights.oceanFloorHeight(), heights.surfaceHeight()));
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("decision", decision);
            row.put("originalAssessment", CityTerrainSurvey.assess(originalSamples));
            row.put("retainedAssessment", CityTerrainSurvey.assess(decision.samples()));
            decisions.add(row);
            if (decision.admitted() && !original.capital()) {
                admittedRegional++;
                admittedRegionalIds.add(decision.cityId());
            }
        }
        helper.assertTrue(sampler.diagnostics().baseHeightCalls() == diagnostics.baseHeightCalls(),
                "Reporting original candidate metrics must use only already sampled coordinates");
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("seed", seed);
        row.put("config", config);
        row.put("generatorClass", sampler.generatorClassName());
        row.put("samplerStatus", sampler.status());
        row.put("admittedSites", survey.admittedSiteCount());
        row.put("admittedRegionalSites", admittedRegional);
        row.put("admittedRegionalIds", admittedRegionalIds);
        if (pinnedAdmittedIds != null) row.put("pinnedAdmittedIds", pinnedAdmittedIds);
        row.put("surveyFingerprint", survey.fingerprint());
        row.put("surveySampledCoordinates", survey.sampledCoordinates());
        row.put("surveyElapsedNanos", surveyNanos);
        row.put("nativeDiagnostics", diagnostics);
        row.put("decisions", decisions);
        LogUtils.getLogger().info("Terrain calibration seed {} countrySize {}: admitted {}/{} ({} regional), {} native pairs / {} calls, {} ms",
                seed, config.countrySize(), survey.admittedSiteCount(), survey.decisions().size(), admittedRegional,
                diagnostics.sampledCoordinates(), diagnostics.baseHeightCalls(), surveyNanos / 1_000_000.0);
        return row;
    }

    private record NativeNoise(NoiseBasedChunkGenerator generator, RandomState randomState, int minY, int height) {
        private CityTerrainSampler sampler() {
            return CityTerrainSampler.fromGenerationInputs(generator, randomState, minY, height);
        }
    }

    /** Explicit seed construction is confined to this fixture; production captures source.randomState(). */
    private static NativeNoise nativeNoise(ServerLevel level, long seed) {
        var registries = level.registryAccess();
        var settings = registries.registryOrThrow(Registries.NOISE_SETTINGS).getHolderOrThrow(NoiseGeneratorSettings.OVERWORLD);
        var normal = WorldPresets.getNormalOverworld(registries).generator();
        var generator = new NoiseBasedChunkGenerator(normal.getBiomeSource(), settings);
        var randomState = RandomState.create(settings.value(), registries.registryOrThrow(Registries.NOISE).asLookup(), seed);
        return new NativeNoise(generator, randomState, settings.value().noiseSettings().minY(), settings.value().noiseSettings().height());
    }

    private static void assertSamplingRejected(GameTestHelper helper, CityTerrainSampler sampler) {
        boolean rejected = false;
        try { sampler.sample(REMOTE_POINTS[0][0], REMOTE_POINTS[0][1]); }
        catch (IllegalStateException expected) { rejected = true; }
        helper.assertTrue(rejected && sampler.diagnostics().sampledCoordinates() == 0
                        && sampler.diagnostics().baseHeightCalls() == 0 && sampler.diagnostics().elapsedNanos() == 0,
                "Unsupported sampling fails before any native height query or timing-dependent work");
    }

    private static void assertRemoteChunksAbsent(GameTestHelper helper, ServerChunkCache source) {
        for (int[] point : REMOTE_POINTS) {
            int chunkX = Math.floorDiv(point[0], 16), chunkZ = Math.floorDiv(point[1], 16);
            helper.assertTrue(source.getChunkNow(chunkX, chunkZ) == null
                            && source.chunkMap.getVisibleChunkIfPresent(ChunkPos.asLong(chunkX, chunkZ)) == null,
                    "Remote sample columns must remain outside loaded and pending visible chunk holders");
        }
    }

    private record ChunkSnapshot(int visibleHolders, Map<Long, List<String>> tickets) {}

    /**
     * Read-only test inspection catches tickets created before a chunk becomes
     * visible. It never invokes DistanceManager.getTickets (which inserts an
     * empty entry), changes a cache, or fabricates world-generation state.
     */
    private static ChunkSnapshot chunkSnapshot(ServerChunkCache source) {
        try {
            Field field = DistanceManager.class.getDeclaredField("tickets");
            field.setAccessible(true);
            Map<?, ?> nativeTickets = (Map<?, ?>) field.get(source.chunkMap.getDistanceManager());
            Map<Long, List<String>> snapshot = new TreeMap<>();
            for (var entry : nativeTickets.entrySet()) {
                Collection<?> values = (Collection<?>) entry.getValue();
                snapshot.put((Long) entry.getKey(), values.stream().map(Object::toString).sorted().toList());
            }
            return new ChunkSnapshot(source.getLoadedChunksCount(), Map.copyOf(snapshot));
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError("The reviewed native ticket-map inspection is unavailable", failure);
        }
    }
}
