package com.huntersandgates.test;

import com.huntersandgates.country.CountryModel.Bounds;
import com.huntersandgates.country.CountryModel.City;
import com.huntersandgates.country.CountryModel.Country;
import com.huntersandgates.country.CountryModel.Policy;
import com.huntersandgates.worldgen.CityConstructionProtection;
import com.huntersandgates.worldgen.CityGenerationDomains;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSampler;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import com.huntersandgates.worldgen.WorldCityServer;
import com.huntersandgates.worldgen.lostcities.LostCitiesIntegration;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import mcjty.lostcities.config.ProfileSetup;
import mcjty.lostcities.worldgen.ErrorLogger;
import mcjty.lostcities.worldgen.IDimensionInfo;
import mcjty.lostcities.worldgen.LostCityFeature;
import mcjty.lostcities.worldgen.LostCityTerrainFeature;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StaticCache2D;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.chunk.status.ChunkPyramid;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.status.WorldGenContext;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Actual transformed placement/write methods over isolated ProtoChunks; no real chunk requests. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class LostCitiesConstructionProtectionGameTests {
    private static final String BATCH = "huntersgates_lostcities_isolation";
    private static final ChunkPos CENTER = new ChunkPos(100_400, -100_400);
    private LostCitiesConstructionProtectionGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 80, batch = BATCH)
    public static void naturalPlacementPreservesConstructionAndStillWritesOutsideItsVolume(GameTestHelper helper) throws Exception {
        var level = helper.getLevel().getServer().overworld();
        try (var fixture = new PlanFixture(level, true)) {
            var region = new IsolatedRegion(level);
            BlockPos wall = new BlockPos(CENTER.getMinBlockX() + 8, 75, CENTER.getMinBlockZ() + 8);
            BlockPos underground = wall.below(40), outside = wall.east(16), roofAir = wall.above(15);
            region.setBlock(wall, Blocks.STONE_BRICKS.defaultBlockState(), 2);
            CityConstructionProtection.record(level, CENTER.x, CENTER.z, 60, 100);
            var placed = placement(context -> {
                boolean changedWall = context.level().setBlock(wall, Blocks.ROOTED_DIRT.defaultBlockState(), 2);
                boolean changedAir = context.level().setBlock(roofAir, Blocks.RED_MUSHROOM_BLOCK.defaultBlockState(), 2);
                boolean changedGround = context.level().setBlock(underground, Blocks.IRON_ORE.defaultBlockState(), 2);
                boolean changedOutside = context.level().setBlock(outside, Blocks.MOSSY_COBBLESTONE.defaultBlockState(), 2);
                helper.assertTrue(!changedWall && !changedAir && changedGround && changedOutside,
                        "Construction walls and clearance are reserved while the same feature can decorate nearby terrain");
                return changedGround || changedOutside;
            });
            // ConfiguredFeature also checks its origin before invoking the feature.
            // Start outside the reservation so this exercises individual incoming writes.
            helper.assertTrue(placed.place(region, level.getChunkSource().getGenerator(), RandomSource.create(7), underground),
                    "Protecting a wall does not disable the natural placed feature");
            helper.assertTrue(region.getBlockState(wall).is(Blocks.STONE_BRICKS) && region.getBlockState(roofAir).isAir()
                            && region.getBlockState(underground).is(Blocks.IRON_ORE)
                            && region.getBlockState(outside).is(Blocks.MOSSY_COBBLESTONE),
                    "The final isolated blocks retain the building, empty interior and unaffected outside writes");
            try (var ignored = CityConstructionProtection.enter(region, false)) {
                helper.assertTrue(!region.ensureCanWrite(wall) && region.ensureCanWrite(underground),
                        "Direct-section features receive the same bounded native write-permission decision");
            }
            helper.assertTrue(region.ensureCanWrite(wall), "Ordinary writes outside placed-feature execution remain native");
            CityConstructionProtection.release(level, fixture.domain);
            helper.assertTrue(((Number) CityConstructionProtection.diagnostics(level).get("retained_volumes")).intValue() == 0,
                    "Finishing a generation transaction releases all transient volume claims");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80, batch = BATCH)
    public static void nativeNestedScopesAndExceptionalPlacementsRestoreThreadContext(GameTestHelper helper) throws Exception {
        var level = helper.getLevel().getServer().overworld();
        try (var fixture = new PlanFixture(level, true)) {
            var region = new IsolatedRegion(level);
            var position = new BlockPos(CENTER.getMinBlockX() + 8, 75, CENTER.getMinBlockZ() + 8);
            CityConstructionProtection.record(level, CENTER.x, CENTER.z, 60, 100);
            var nested = placement(context -> context.level().setBlock(position, Blocks.STONE_BRICKS.defaultBlockState(), 2));
            try (var nativeScope = CityConstructionProtection.enter(region, true)) {
                helper.assertTrue(nested.place(region, level.getChunkSource().getGenerator(), RandomSource.create(8), position),
                        "The city generator may place its own nested decorations inside its construction volume");
            }
            helper.assertTrue(!nested.place(region, level.getChunkSource().getGenerator(), RandomSource.create(8), position),
                    "Closing the native scope restores protection for the next unrelated feature");
            boolean threw = false;
            try {
                placement(context -> { throw new IllegalArgumentException("isolated fixture failure"); })
                        .place(region, level.getChunkSource().getGenerator(), RandomSource.create(8), position.below(40));
            } catch (IllegalArgumentException expected) { threw = true; }
            helper.assertTrue(threw && region.ensureCanWrite(position),
                    "An exceptional placed feature cannot leave a write-protection context installed on the worker");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80, batch = BATCH)
    public static void legacySurveyedWorldsKeepTheirOriginalFeaturePlacement(GameTestHelper helper) throws Exception {
        var level = helper.getLevel().getServer().overworld();
        try (var fixture = new PlanFixture(level, false)) {
            var region = new IsolatedRegion(level);
            var position = new BlockPos(CENTER.getMinBlockX() + 8, 75, CENTER.getMinBlockZ() + 8);
            CityConstructionProtection.record(level, CENTER.x, CENTER.z, 60, 100);
            helper.assertTrue(placement(context -> context.level().setBlock(position, Blocks.ROOTED_DIRT.defaultBlockState(), 2))
                            .place(region, level.getChunkSource().getGenerator(), RandomSource.create(9), position)
                            && region.getBlockState(position).is(Blocks.ROOTED_DIRT),
                    "A saved legacy survey does not silently select the new construction policy");
            helper.assertTrue(((Number) CityConstructionProtection.diagnostics(level).get("registered_volumes")).intValue() == 0,
                    "Legacy generation retains no new construction claims");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80, batch = BATCH)
    public static void caughtNativeConstructionFailureCannotCompleteFeatures(GameTestHelper helper) throws Exception {
        var level = helper.getLevel().getServer().overworld();
        Field lastReport = ErrorLogger.class.getDeclaredField("lastReportTime"); lastReport.setAccessible(true);
        long previousReport = lastReport.getLong(null);
        try (var fixture = new PlanFixture(level, true)) {
            var chunks = IsolatedRegion.chunks(level);
            var plains = level.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(Biomes.PLAINS);
            for (var chunk : chunks.values()) chunk.fillBiomesFromNoise((x, y, z, sampler) -> plains,
                    level.getChunkSource().randomState().sampler());
            StaticCache2D<GenerationChunkHolder> cache = StaticCache2D.create(CENTER.x, CENTER.z, 1, (x, z) -> {
                ProtoChunk chunk = chunks.get(new ChunkPos(x, z));
                return new GenerationChunkHolder(chunk.getPos()) {
                    @Override public int getTicketLevel() { return 0; }
                    @Override public int getQueueLevel() { return 0; }
                    @Override public ChunkAccess getChunkIfPresentUnchecked(ChunkStatus status) {
                        if (status.isAfter(ChunkStatus.CARVERS)) throw new AssertionError("Fixture requested unfinished terrain");
                        return chunk;
                    }
                };
            });
            var nativeReturnedTrue = new boolean[1];
            var terrain = new LostCityTerrainFeature[1];
            IDimensionInfo provider = (IDimensionInfo) Proxy.newProxyInstance(IDimensionInfo.class.getClassLoader(),
                    new Class<?>[]{IDimensionInfo.class}, (proxy, method, arguments) -> switch (method.getName()) {
                        case "getSeed" -> level.getSeed();
                        case "getType", "dimension" -> level.dimension();
                        case "getWorld" -> level;
                        case "getFeature" -> terrain[0];
                        // ErrorLogger catches this bounded diagnostic rejection;
                        // it cannot query a real planner or seed native caches.
                        default -> throw new IllegalStateException("Isolated failure fixture forbids planner access: " + method.getName());
                    });
            terrain[0] = new LostCityTerrainFeature(provider,
                    ProfileSetup.STANDARD_PROFILES.get(LostCitiesIntegration.PROFILE), RandomSource.create(11));
            LostCityFeature nativeFeature = new LostCityFeature() {
                @Override public boolean runWithDimensionInfo(WorldGenLevel world, GenerationAction action) {
                    // Exercise the original LostCityFeature.place lambda, including
                    // its real catch(Exception), without creating global diminfo.
                    boolean result = action.generate(provider);
                    nativeReturnedTrue[0] = result;
                    return result;
                }
            };
            var placed = new PlacedFeature(Holder.direct(new ConfiguredFeature<>(nativeFeature, NoneFeatureConfiguration.INSTANCE)), List.of());
            var generator = new FlatLevelSource(new FlatLevelGeneratorSettings(Optional.empty(), plains, List.of())) {
                @Override public void applyBiomeDecoration(WorldGenLevel world, ChunkAccess chunk, StructureManager structures) {
                    placed.place(world, this, RandomSource.create(12), CENTER.getMiddleBlockPosition(64));
                }
            };
            var context = new WorldGenContext(level, generator, null, null, null);
            ProtoChunk chunk = chunks.get(CENTER);
            // Deliberately omit foundation preparation. The actual transformed
            // terrain entry rejects this missing provenance before any native write.
            // Run the real native FEATURES task and its status completion barrier.
            var features = CompletableFuture.supplyAsync(() -> ChunkPyramid.GENERATION_PYRAMID
                    .getStepTo(ChunkStatus.FEATURES).apply(context, cache, chunk).join(), Runnable::run);
            Throwable propagated = null;
            try { features.join(); } catch (CompletionException failure) { propagated = failure.getCause(); }
            helper.assertTrue(nativeReturnedTrue[0], "The pinned native catch must actually swallow its terrain exception and return true");
            helper.assertTrue(propagated instanceof IllegalStateException
                            && propagated.getMessage().contains("no original CARVERS anchor snapshot")
                            && chunk.getPersistedStatus() == ChunkStatus.CARVERS,
                    "The outer placed feature must propagate the owned failure and prevent native FEATURES completion");
            var region = new IsolatedRegion(level);
            helper.assertTrue(placement(ignored -> true).place(region, generator, RandomSource.create(13), CENTER.getMiddleBlockPosition(64)),
                    "A failed native construction cannot contaminate the next placed feature on the same thread");
        } finally { lastReport.setLong(null, previousReport); }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80, batch = BATCH)
    public static void nestedSelectorsCannotSwallowOrReplaceTheFirstOwnedConstructionFailure(GameTestHelper helper) throws Exception {
        var level = helper.getLevel().getServer().overworld();
        try (var fixture = new PlanFixture(level, true)) {
            var region = new IsolatedRegion(level);
            var position = CENTER.getMiddleBlockPosition(64);
            var first = new IllegalStateException("first owned construction failure");
            var second = new IllegalArgumentException("later cleanup failure");
            var inner = placement(context -> {
                try (var scope = CityConstructionProtection.enter(context.level(), true)) {
                    CityConstructionProtection.constructionFailed(region, region.getChunk(CENTER.x, CENTER.z), first);
                    CityConstructionProtection.constructionFailed(region, region.getChunk(CENTER.x, CENTER.z), second);
                    scope.throwIfConstructionFailed();
                    return true;
                }
            });
            var caughtBySelector = new boolean[1];
            var outer = placement(context -> {
                try { inner.place(region, context.chunkGenerator(), context.random(), position); }
                catch (IllegalStateException failure) { caughtBySelector[0] = failure == first; }
                return true;
            });
            Throwable propagated = null;
            try { outer.place(region, level.getChunkSource().getGenerator(), RandomSource.create(14), position); }
            catch (IllegalStateException failure) { propagated = failure; }
            helper.assertTrue(caughtBySelector[0] && propagated == first,
                    "A selector's catch cannot turn a failed native child into success or replace its first cause");
            helper.assertTrue(placement(ignored -> true).place(region, level.getChunkSource().getGenerator(), RandomSource.create(15), position),
                    "All nested failure scopes must close before unrelated placement on this thread");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80, batch = BATCH)
    public static void failurePropagationRequiresAnOwnedCoordinatedNativeInvocation(GameTestHelper helper) throws Exception {
        var level = helper.getLevel().getServer().overworld();
        var failure = new IllegalStateException("unowned failure must keep native semantics");
        try (var legacy = new PlanFixture(level, false)) {
            var region = new IsolatedRegion(level);
            try (var scope = CityConstructionProtection.enter(region, true)) {
                CityConstructionProtection.constructionFailed(region, region.getChunk(CENTER.x, CENTER.z), failure);
                scope.throwIfConstructionFailed();
            }
        }
        try (var fixture = new PlanFixture(level, true)) {
            var region = new IsolatedRegion(level);
            try (var natural = CityConstructionProtection.enter(region, false)) {
                CityConstructionProtection.constructionFailed(region, region.getChunk(CENTER.x, CENTER.z), failure);
                natural.throwIfConstructionFailed();
            }
            try (var nativeScope = CityConstructionProtection.enter(region, true)) {
                CityConstructionProtection.constructionFailed(region, region.getChunk(CENTER.x + 1, CENTER.z), failure);
                nativeScope.throwIfConstructionFailed();
            }
        }
        var region = new IsolatedRegion(level);
        try (var absent = CityConstructionProtection.enter(region, true)) {
            CityConstructionProtection.constructionFailed(region, region.getChunk(CENTER.x, CENTER.z), failure);
            absent.throwIfConstructionFailed();
        }
        helper.succeed();
    }

    private static PlacedFeature placement(java.util.function.Predicate<FeaturePlaceContext<NoneFeatureConfiguration>> body) {
        Feature<NoneFeatureConfiguration> feature = new Feature<>(NoneFeatureConfiguration.CODEC) {
            @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) { return body.test(context); }
        };
        return new PlacedFeature(Holder.direct(new ConfiguredFeature<>(feature, NoneFeatureConfiguration.INSTANCE)), List.of());
    }

    private static final class IsolatedRegion extends WorldGenRegion {
        private final Map<ChunkPos, ProtoChunk> chunks;
        IsolatedRegion(ServerLevel level) { this(level, chunks(level)); }
        private IsolatedRegion(ServerLevel level, Map<ChunkPos, ProtoChunk> chunks) {
            super(level, StaticCache2D.create(CENTER.x, CENTER.z, 1, (x, z) -> null),
                    ChunkPyramid.GENERATION_PYRAMID.getStepTo(ChunkStatus.FEATURES), chunks.get(CENTER));
            this.chunks = chunks;
        }
        @Override public ChunkAccess getChunk(int x, int z, ChunkStatus status, boolean load) {
            var chunk = chunks.get(new ChunkPos(x, z));
            if (chunk == null) throw new AssertionError("Construction fixture attempted an unbounded chunk access");
            return chunk;
        }
        private static Map<ChunkPos, ProtoChunk> chunks(ServerLevel level) {
            Map<ChunkPos, ProtoChunk> chunks = new HashMap<>();
            for (int z = -1; z <= 1; z++) for (int x = -1; x <= 1; x++) {
                var position = new ChunkPos(CENTER.x + x, CENTER.z + z);
                var chunk = new ProtoChunk(position, UpgradeData.EMPTY, level,
                        level.registryAccess().registryOrThrow(Registries.BIOME), null);
                chunk.setPersistedStatus(ChunkStatus.CARVERS); chunks.put(position, chunk);
            }
            return chunks;
        }
    }
    private static final class PlanFixture implements AutoCloseable {
        private final ServerLevel level;
        private final Map<ServerLevel, Object> plans;
        private final CityGenerationDomains.Domain domain;
        @SuppressWarnings("unchecked")
        PlanFixture(ServerLevel level, boolean coordinated) throws ReflectiveOperationException {
            this.level = level;
            Field field = WorldCityServer.class.getDeclaredField("PLANS"); field.setAccessible(true);
            plans = (Map<ServerLevel, Object>) field.get(null);
            if (plans.containsKey(level)) throw new AssertionError("The isolated fixture requires no active physical city plan");
            int x = CENTER.getMinBlockX() + 8, z = CENTER.getMinBlockZ() + 8;
            var countries = List.of(new Country(0, "Fixture", "Council", "Association", new Bounds(x - 512, z - 512, x + 512, z + 512),
                    List.of(new City(0, "Capital", x, z, 16, true)), Policy.defaults()));
            var terrain = CityTerrainSurvey.survey(level.getSeed(), countries, (sx, sz) -> new CityTerrainSurvey.Heights(72, 72));
            var geometry = CitySitePlan.of(level.getSeed(), terrain.countries());
            var domains = CityGenerationDomains.create(geometry, terrain); domain = domains.getFirst();
            Constructor<?> constructor = Class.forName(WorldCityServer.class.getName() + "$ActivePlan").getDeclaredConstructor(
                    CitySitePlan.class, CityTerrainSurvey.Result.class, CityTerrainSampler.Diagnostics.class, List.class);
            constructor.setAccessible(true);
            plans.put(level, constructor.newInstance(geometry, terrain, null, coordinated ? domains : null));
        }
        @Override public void close() { plans.remove(level); CityConstructionProtection.unload(level); }
    }
}
