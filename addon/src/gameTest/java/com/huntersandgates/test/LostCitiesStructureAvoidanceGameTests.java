package com.huntersandgates.test;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSampler;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import com.huntersandgates.worldgen.WorldCityServer;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import mcjty.lostcities.api.MultiPos;
import mcjty.lostcities.setup.Config;
import mcjty.lostcities.varia.ChunkCoord;
import mcjty.lostcities.worldgen.lost.StructureAvoidance;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.tags.StructureTags;
import net.minecraft.util.StaticCache2D;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.chunk.status.ChunkPyramid;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Exercises the transformed native classifier with bounded, isolated structure metadata. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class LostCitiesStructureAvoidanceGameTests {
    private static final String BATCH = "huntersgates_lostcities_isolation";
    private static final ChunkCoord SINGLE = new ChunkCoord(Level.OVERWORLD, 100_000, -100_000);

    private LostCitiesStructureAvoidanceGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 40, batch = BATCH)
    public static void singleChunkUsesCenteredReferencesOnlyForSurveyedWorlds(GameTestHelper helper) throws Exception {
        ServerLevel level = helper.getLevel().getServer().overworld();
        try (PlanFixture fixture = new PlanFixture(level)) {
            ReferenceRegion region = new ReferenceRegion(level, position(SINGLE));
            helper.assertTrue(MultiPos.SINGLE.isSingle() && MultiPos.SINGLE.x() == -1 && MultiPos.SINGLE.z() == -1,
                    "The pinned native SINGLE marker must retain its original meaning and value");
            helper.assertTrue(StructureAvoidance.check(SINGLE, region) == StructureAvoidance.Result.UNKNOWN,
                    "An unrelated world without an active plan retains the original native classification");

            fixture.publish(false);
            helper.assertTrue(WorldCityServer.planFor(level).isPresent() && WorldCityServer.terrainFor(level).isEmpty()
                            && StructureAvoidance.check(SINGLE, region) == StructureAvoidance.Result.UNKNOWN,
                    "An active historical schema-1 plan retains its original native behavior");

            fixture.publish(true);
            region.reset();
            helper.assertTrue(StructureAvoidance.check(SINGLE, region) == StructureAvoidance.Result.NONE
                            && region.reads == 9 && region.requested.equals(region.chunks.keySet()),
                    "An empty centered 3x3 is complete for a single chunk in the surveyed world");

            Structure village = village(helper, level);
            region.reset();
            region.addVillage(SINGLE.chunkX() - 1, SINGLE.chunkZ(), village);
            helper.assertTrue(StructureAvoidance.check(SINGLE, region) == StructureAvoidance.Result.ADJACENT,
                    "A village reference on the west edge is inside the single chunk's transition ring");
            region.reset();
            region.addVillage(SINGLE.chunkX(), SINGLE.chunkZ() - 1, village);
            helper.assertTrue(StructureAvoidance.check(SINGLE, region) == StructureAvoidance.Result.ADJACENT,
                    "A village reference on the north edge is inside the single chunk's transition ring");
            region.reset();
            region.addVillage(SINGLE.chunkX(), SINGLE.chunkZ(), village);
            helper.assertTrue(StructureAvoidance.check(SINGLE, region) == StructureAvoidance.Result.DIRECT,
                    "A direct reference still suppresses native city terrain flattening");

            region.reset();
            region.missing.add(new ChunkPos(SINGLE.chunkX() - 1, SINGLE.chunkZ() - 1));
            helper.assertTrue(StructureAvoidance.check(SINGLE, region) == StructureAvoidance.Result.UNKNOWN,
                    "The correction cannot turn unavailable structure references into a known decision");
            region.reset();
            ChunkCoord foreignDimension = new ChunkCoord(Level.NETHER, SINGLE.chunkX(), SINGLE.chunkZ());
            helper.assertTrue(StructureAvoidance.check(foreignDimension, region) == StructureAvoidance.Result.UNKNOWN
                            && StructureAvoidance.check(SINGLE, level) == StructureAvoidance.Result.UNKNOWN,
                    "Other dimensions and non-generation world reads retain the native behavior");
        }
        helper.assertTrue(WorldCityServer.planFor(level).isEmpty(), "The test cannot leave a published world plan");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch = BATCH)
    public static void multibuildingKeepsItsNativeSharedFootprintDecision(GameTestHelper helper) throws Exception {
        ServerLevel level = helper.getLevel().getServer().overworld();
        ChunkCoord first = new ChunkCoord(Level.OVERWORLD, 100_100, -100_100);
        ChunkCoord second = new ChunkCoord(Level.OVERWORLD, first.chunkX() + 1, first.chunkZ() + 1);
        try (PlanFixture fixture = new PlanFixture(level); FootprintFixture footprint = new FootprintFixture(first)) {
            fixture.publish(true);
            ReferenceRegion firstRegion = new ReferenceRegion(level, position(first));
            firstRegion.addVillage(first.chunkX(), first.chunkZ(), village(helper, level));
            helper.assertTrue(StructureAvoidance.check(first, new MultiPos(0, 0, 2, 2), firstRegion)
                            == StructureAvoidance.Result.DIRECT,
                    "The native multibuilding rejects a footprint with a visible village reference");

            ReferenceRegion secondRegion = new ReferenceRegion(level, position(second));
            secondRegion.missing.add(position(first));
            helper.assertTrue(StructureAvoidance.check(second, new MultiPos(1, 1, 2, 2), secondRegion)
                            == StructureAvoidance.Result.ADJACENT,
                    "Another section retains the same native footprint decision even with incomplete local references");
            helper.assertTrue(footprint.hasDecision(), "Both sections must use the original shared footprint key");
        }
        helper.assertTrue(WorldCityServer.planFor(level).isEmpty(), "The test cannot leave a published world plan");
        helper.succeed();
    }

    private static ChunkPos position(ChunkCoord coord) { return new ChunkPos(coord.chunkX(), coord.chunkZ()); }

    private static Structure village(GameTestHelper helper, ServerLevel level) {
        var holder = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolderOrThrow(
                ResourceKey.create(Registries.STRUCTURE, ResourceLocation.withDefaultNamespace("village_plains")));
        helper.assertTrue(holder.is(StructureTags.VILLAGE), "The fixture must use a real native village structure tag");
        return holder.value();
    }

    /** No chunk holder, ticket, saved data or real world chunk is changed by this region. */
    private static final class ReferenceRegion extends WorldGenRegion {
        private final Map<ChunkPos, ProtoChunk> chunks;
        private final Set<ChunkPos> missing = new HashSet<>();
        private final Set<ChunkPos> requested = new HashSet<>();
        private int reads;

        private ReferenceRegion(ServerLevel level, ChunkPos center) {
            this(level, center, isolatedChunks(level, center));
        }

        private ReferenceRegion(ServerLevel level, ChunkPos center, Map<ChunkPos, ProtoChunk> chunks) {
            super(level, StaticCache2D.create(center.x, center.z, 1, (x, z) -> null),
                    ChunkPyramid.GENERATION_PYRAMID.getStepTo(ChunkStatus.FEATURES), chunks.get(center));
            this.chunks = chunks;
        }

        @Override
        public ChunkAccess getChunk(int x, int z, ChunkStatus status, boolean load) {
            ChunkPos pos = new ChunkPos(x, z);
            if (load || status != ChunkStatus.STRUCTURE_REFERENCES || !chunks.containsKey(pos))
                throw new AssertionError("Native avoidance requested a load, unexpected status or unbounded chunk: " + pos);
            reads++;
            requested.add(pos);
            return missing.contains(pos) ? null : chunks.get(pos);
        }

        private void reset() {
            chunks.values().forEach(chunk -> chunk.setAllReferences(Map.of()));
            missing.clear(); requested.clear(); reads = 0;
        }

        private void addVillage(int x, int z, Structure village) {
            chunks.get(new ChunkPos(x, z)).addReferenceForStructure(village, ChunkPos.asLong(x, z));
        }

        private static Map<ChunkPos, ProtoChunk> isolatedChunks(ServerLevel level, ChunkPos center) {
            Map<ChunkPos, ProtoChunk> chunks = new HashMap<>();
            for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) {
                ChunkPos pos = new ChunkPos(center.x + dx, center.z + dz);
                ProtoChunk chunk = new ProtoChunk(pos, UpgradeData.EMPTY, level,
                        level.registryAccess().registryOrThrow(Registries.BIOME), null);
                chunk.setPersistedStatus(ChunkStatus.STRUCTURE_REFERENCES);
                chunks.put(pos, chunk);
            }
            return chunks;
        }
    }

    /** A synchronous, scoped publication fixture; no test-only production setter is exposed. */
    private static final class PlanFixture implements AutoCloseable {
        private final ServerLevel level;
        private final Map<ServerLevel, Object> plans;
        private final Constructor<?> constructor;
        private final CitySitePlan geometry;
        private final CityTerrainSurvey.Result terrain;
        private final boolean avoidVillages;
        private final boolean avoidFlattening;

        @SuppressWarnings("unchecked")
        private PlanFixture(ServerLevel level) throws ReflectiveOperationException {
            this.level = level;
            Field field = WorldCityServer.class.getDeclaredField("PLANS"); field.setAccessible(true);
            plans = (Map<ServerLevel, Object>) field.get(null);
            if (plans.containsKey(level)) throw new AssertionError("The dedicated fixture must have no active physical city plan");
            Class<?> active = Class.forName(WorldCityServer.class.getName() + "$ActivePlan");
            constructor = active.getDeclaredConstructor(CitySitePlan.class, CityTerrainSurvey.Result.class,
                    CityTerrainSampler.Diagnostics.class);
            constructor.setAccessible(true);
            var countries = CountryServer.data(level.getServer()).state().countries();
            terrain = CityTerrainSurvey.survey(level.getSeed(), countries, (x, z) -> new CityTerrainSurvey.Heights(72, 72));
            geometry = CitySitePlan.of(level.getSeed(), terrain.countries());
            avoidVillages = Config.AVOID_VILLAGES.get();
            avoidFlattening = Config.AVOID_FLATTENING.get();
            Config.AVOID_VILLAGES.set(true);
            Config.AVOID_FLATTENING.set(true);
        }

        private void publish(boolean surveyed) throws ReflectiveOperationException {
            plans.put(level, constructor.newInstance(geometry, surveyed ? terrain : null, null));
        }

        @Override
        public void close() {
            plans.remove(level);
            Config.AVOID_VILLAGES.set(avoidVillages);
            Config.AVOID_FLATTENING.set(avoidFlattening);
        }
    }

    /** Removes only the isolated native cache key used by this synchronous regression. */
    private static final class FootprintFixture implements AutoCloseable {
        private final Map<Object, Object> cache;
        private final Object key;

        @SuppressWarnings("unchecked")
        private FootprintFixture(ChunkCoord origin) throws ReflectiveOperationException {
            Field field = StructureAvoidance.class.getDeclaredField("MULTIBUILDING_DECISIONS"); field.setAccessible(true);
            cache = (Map<Object, Object>) field.get(null);
            Class<?> keyType = Class.forName(StructureAvoidance.class.getName() + "$FootprintKey");
            Constructor<?> constructor = keyType.getDeclaredConstructor(ResourceKey.class,
                    int.class, int.class, int.class, int.class, int.class);
            constructor.setAccessible(true);
            key = constructor.newInstance(origin.dimension(), origin.chunkX(), origin.chunkZ(),
                    origin.chunkX() + 1, origin.chunkZ() + 1, 1);
            if (cache.containsKey(key)) throw new AssertionError("The native footprint fixture key is already in use");
        }

        private boolean hasDecision() { return cache.containsKey(key); }
        @Override public void close() { cache.remove(key); }
    }
}
