package com.huntersandgates.test;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.worldgen.CityGenerationDomains.Coordinate;
import com.huntersandgates.worldgen.CityGenerationDomains.Domain;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityStructureOracleSavedData;
import com.huntersandgates.worldgen.CityStructureReferenceFacts;
import com.huntersandgates.worldgen.CityStructureReferenceOracle;
import com.huntersandgates.worldgen.CityTerrainSampler;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import com.huntersandgates.worldgen.WorldCityServer;
import com.huntersandgates.worldgen.lostcities.LostCitiesStructureOracle;
import com.huntersandgates.worldgen.lostcities.mixin.LostCitiesConfigAccessor;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import mcjty.lostcities.api.MultiPos;
import mcjty.lostcities.setup.Config;
import mcjty.lostcities.varia.ChunkCoord;
import mcjty.lostcities.worldgen.lost.StructureAvoidance;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.StaticCache2D;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.chunk.status.ChunkPyramid;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Real transformed native calls with isolated, bounded metadata and exact cache restoration. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class LostCitiesStructureOracleGameTests {
    private static final String BATCH = "huntersgates_lostcities_isolation";
    private static final int X = 100_500, Z = -100_500;
    private LostCitiesStructureOracleGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 80, batch = BATCH)
    public static void wholeNativeFootprintWaitsForCompleteFactsAndSurvivesCompressedReload(GameTestHelper helper) throws Exception {
        ServerLevel level = helper.getLevel().getServer().overworld();
        try (Fixture fixture = new Fixture(level)) {
            fixture.initialize();
            ChunkCoord first = new ChunkCoord(Level.OVERWORLD, X, Z);
            NoReadRegion region = new NoReadRegion(level, fixture.chunks.get(ChunkPos.asLong(X, Z)));
            helper.assertTrue(StructureAvoidance.check(first, new MultiPos(0, 0, 3, 3), region)
                            == StructureAvoidance.Result.UNKNOWN && !fixture.hasNativeDecision(),
                    "An unprepared protected footprint cannot commit the native partial-reference decision");

            Map<Long, ChunkAccess> incomplete = new HashMap<>(fixture.chunks);
            incomplete.remove(fixture.domain.prepared().getLast().key());
            expectRejected(helper, () -> CityStructureReferenceOracle.prepare(level, fixture.domain, incomplete),
                    "Missing preparation cannot be mistaken for complete empty references");
            ProtoChunk oldWriter = (ProtoChunk) fixture.chunks.get(fixture.domain.writers().getFirst().key());
            oldWriter.setPersistedStatus(ChunkStatus.FEATURES);
            expectRejected(helper, () -> CityStructureReferenceOracle.prepare(level, fixture.domain, fixture.chunks),
                    "Existing decorated writers without retained facts cannot be silently adopted");
            oldWriter.setPersistedStatus(ChunkStatus.CARVERS);

            var village = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolderOrThrow(
                    ResourceKey.create(Registries.STRUCTURE, ResourceLocation.withDefaultNamespace("village_plains"))).value();
            ChunkAccess farCorner = fixture.chunks.get(ChunkPos.asLong(X + 2, Z + 1));
            farCorner.addReferenceForStructure(village, ChunkPos.asLong(X + 7, Z + 3));
            CityStructureReferenceOracle.prepare(level, fixture.domain, fixture.chunks);
            helper.assertTrue(CityStructureReferenceOracle.hasPreparedFacts(level, fixture.domain),
                    "All complete metadata becomes available before writer FEATURES");
            assertWholeFootprint(helper, level, region);
            helper.assertTrue(!fixture.hasNativeDecision(),
                    "Prepared classification also bypasses the native partial multibuilding cache");

            farCorner.setAllReferences(Map.of());
            assertWholeFootprint(helper, level, region);
            expectRejected(helper, () -> CityStructureReferenceOracle.prepare(level, fixture.domain, fixture.chunks),
                    "A changed source cannot overwrite retained immutable reference facts");
            farCorner.addReferenceForStructure(village, ChunkPos.asLong(X + 7, Z + 3));
            Config.AVOID_VILLAGES.set(false);
            expectRejected(helper, () -> CityStructureReferenceOracle.prepare(level, fixture.domain, fixture.chunks),
                    "A configuration change cannot reinterpret an already prepared city");
            Config.AVOID_VILLAGES.set(true);

            CompoundTag encoded = fixture.saved().save(new CompoundTag(), level.registryAccess());
            CityStructureReferenceOracle.unload(level);
            helper.assertTrue(StructureAvoidance.check(first, new MultiPos(0, 0, 3, 3), region)
                            == StructureAvoidance.Result.UNKNOWN,
                    "Removing the live oracle cannot expose stale native partial decisions");
            var restored = CityStructureOracleSavedData.load(compressed(encoded), level.registryAccess());
            fixture.storage.put(CityStructureOracleSavedData.NAME, restored);
            fixture.chunks.values().forEach(chunk -> ((ProtoChunk) chunk).setPersistedStatus(ChunkStatus.FEATURES));
            CityStructureReferenceOracle.initialize(level, List.of(fixture.domain));
            assertWholeFootprint(helper, level, region);
            helper.assertTrue(encoded.equals(restored.save(new CompoundTag(), level.registryAccess())) && !restored.isDirty(),
                    "Reload restores the exact complete facts before any feature regeneration or metadata query");
            CityStructureReferenceOracle.prepare(level, fixture.domain, fixture.chunks);
            helper.assertTrue(!restored.isDirty() && !fixture.hasNativeDecision(),
                    "Verifying identical completed prerequisites does not rewrite the saved decision");
        }
        helper.assertTrue(WorldCityServer.planFor(level).isEmpty(), "The synchronous fixture restores world publication");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80, batch = BATCH)
    public static void configuredMansionAndOutpostUseActualListAndRejectChangedConfiguration(GameTestHelper helper) throws Exception {
        ServerLevel level = helper.getLevel().getServer().overworld();
        List<String> configured = List.of("minecraft:mansion", "minecraft:pillager_outpost");
        try (Fixture fixture = new Fixture(level)) {
            fixture.avoidedStructures.set(configured);
            Config.AVOID_VILLAGES.set(false);
            Config.AVOID_FLATTENING.set(false);
            helper.assertTrue(!Config.hasAvoidedStructures()
                            && !Config.isAvoidedStructure(ResourceLocation.withDefaultNamespace("mansion")),
                    "The pinned native empty-cache defect remains unchanged outside the coordinated oracle");
            var configuration = LostCitiesStructureOracle.configuration(level);
            helper.assertTrue(configuration.rules().hasAvoidedStructures() && configuration.rules().margin() == 0
                            && configuration.structures().get("minecraft:mansion") == CityStructureReferenceFacts.CONFIGURED_STRUCTURE
                            && configuration.structures().get("minecraft:pillager_outpost") == CityStructureReferenceFacts.CONFIGURED_STRUCTURE,
                    "The transformed accessor captures actual mansion and outpost config despite the native cache defect");
            fixture.initialize();
            addReference(fixture, 2, 1, "mansion");
            addReference(fixture, 1, 2, "pillager_outpost");
            addReference(fixture, 0, 0, "village_plains");
            addReference(fixture, 1, 0, "monument");
            CityStructureReferenceOracle.prepare(level, fixture.domain, fixture.chunks);
            NoReadRegion region = new NoReadRegion(level, fixture.chunks.get(ChunkPos.asLong(X, Z)));
            assertNativeDecision(helper, level, region, 2, 1, MultiPos.SINGLE, StructureAvoidance.Result.DIRECT,
                    "Configured mansion references prevent direct city construction");
            assertNativeDecision(helper, level, region, 1, 2, MultiPos.SINGLE, StructureAvoidance.Result.DIRECT,
                    "Configured outpost references prevent direct city construction");
            assertNativeDecision(helper, level, region, 0, 0, MultiPos.SINGLE, StructureAvoidance.Result.NONE,
                    "The village switch remains independent of configured structure IDs");
            assertNativeDecision(helper, level, region, 1, 0, MultiPos.SINGLE, StructureAvoidance.Result.NONE,
                    "Unlisted non-village structures are not silently added to avoidance");
            assertNativeDecision(helper, level, region, 1, 1, MultiPos.SINGLE, StructureAvoidance.Result.NONE,
                    "Disabled flattening and adjacency do not extend a SINGLE footprint");
            for (int z = 0; z < 3; z++) for (int x = 0; x < 3; x++) {
                var expected = x == 2 && z == 1 || x == 1 && z == 2
                        ? StructureAvoidance.Result.DIRECT : StructureAvoidance.Result.ADJACENT;
                assertNativeDecision(helper, level, region, x, z, new MultiPos(x, z, 3, 3), expected,
                        "Every native multi section shares complete configured-structure exclusion while DIRECT stays local");
            }

            fixture.avoidedStructures.set(List.of("minecraft:pillager_outpost", "minecraft:mansion", "minecraft:mansion"));
            helper.assertTrue(configuration.signature().equals(LostCitiesStructureOracle.configuration(level).signature()),
                    "Configuration signatures preserve native set semantics for order and duplicate entries");
            CityStructureReferenceOracle.prepare(level, fixture.domain, fixture.chunks);
            fixture.avoidedStructures.set(List.of("minecraft:mansion"));
            helper.assertTrue(!configuration.signature().equals(LostCitiesStructureOracle.configuration(level).signature()),
                    "Removing a configured native structure changes the retained configuration identity");
            expectRejected(helper, () -> CityStructureReferenceOracle.prepare(level, fixture.domain, fixture.chunks),
                    "A configured-list mutation cannot reinterpret existing immutable reference facts");
            assertNativeDecision(helper, level, region, 1, 2, MultiPos.SINGLE, StructureAvoidance.Result.DIRECT,
                    "Published decisions remain immutable while incompatible new preparation is refused");
            CityStructureReferenceOracle.unload(level);
            expectRejected(helper, () -> CityStructureReferenceOracle.initialize(level, List.of(fixture.domain)),
                    "Rejoining with a changed configured structure list cannot adopt the old decisions");

            fixture.avoidedStructures.set(List.of("minecraft:mansion", "minecraft:pillager_outpost", "example:unregistered_a"));
            String missingA = LostCitiesStructureOracle.configuration(level).signature();
            fixture.avoidedStructures.set(List.of("minecraft:mansion", "minecraft:pillager_outpost", "example:unregistered_b"));
            helper.assertTrue(!missingA.equals(LostCitiesStructureOracle.configuration(level).signature()),
                    "Unregistered configured IDs remain fingerprinted rather than disappearing during registry filtering");
            fixture.avoidedStructures.set(configured);
            CityStructureReferenceOracle.initialize(level, List.of(fixture.domain));
            assertNativeDecision(helper, level, region, 1, 2, MultiPos.SINGLE, StructureAvoidance.Result.DIRECT,
                    "Restoring the exact configuration reloads the original facts without regeneration");
            helper.assertTrue(!fixture.hasNativeDecision() && !Config.hasAvoidedStructures(),
                    "Oracle decisions neither populate the native footprint cache nor repair its global config cache");
            CityStructureReferenceOracle.unload(level);
            fixture.plans.remove(level);
            helper.assertTrue(StructureAvoidance.check(new ChunkCoord(Level.OVERWORLD, X + 2, Z + 1), MultiPos.SINGLE, level)
                            == StructureAvoidance.Result.NONE,
                    "Without a coordinated plan the unchanged native configuration behavior is retained");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80, batch = BATCH)
    public static void configuredStructureAdjacencyAndFlatteningKeepNativeRules(GameTestHelper helper) throws Exception {
        ServerLevel level = helper.getLevel().getServer().overworld();
        for (boolean flattening : List.of(false, true)) for (boolean adjacent : List.of(false, true)) {
            try (Fixture fixture = new Fixture(level)) {
                fixture.avoidedStructures.set(List.of("minecraft:pillager_outpost"));
                Config.AVOID_VILLAGES.set(false);
                Config.AVOID_FLATTENING.set(flattening);
                Config.AVOID_STRUCTURES_ADJACENT.set(adjacent);
                fixture.initialize();
                addReference(fixture, -1, 1, "pillager_outpost");
                CityStructureReferenceOracle.prepare(level, fixture.domain, fixture.chunks);
                NoReadRegion region = new NoReadRegion(level, fixture.chunks.get(ChunkPos.asLong(X, Z)));
                var expected = flattening || adjacent ? StructureAvoidance.Result.ADJACENT : StructureAvoidance.Result.NONE;
                assertNativeDecision(helper, level, region, 0, 1, MultiPos.SINGLE, expected,
                        "Configured adjacency or flattening independently supplies the native one-chunk transition margin");
                for (int z = 0; z < 3; z++) for (int x = 0; x < 3; x++)
                    assertNativeDecision(helper, level, region, x, z, new MultiPos(x, z, 3, 3), expected,
                            "A configured reference in the margin excludes the complete native multi footprint only when enabled");
                assertNativeDecision(helper, level, region, -1, 1, MultiPos.SINGLE, StructureAvoidance.Result.DIRECT,
                        "Avoiding a transition ring never broadens DIRECT beyond a chunk with its own reference");
                helper.assertTrue(!fixture.hasNativeDecision(), "All rule combinations bypass native partial footprint caching");
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80, batch = BATCH)
    public static void malformedOrForeignReferenceFactsStayPreservedAndCannotBeReplaced(GameTestHelper helper) throws Exception {
        var context = new CityStructureOracleSavedData.Context(23, "minecraft:overworld", "a".repeat(64), "b".repeat(64));
        Map<Long, Integer> facts = Map.of(ChunkPos.asLong(-2, -3), 0, ChunkPos.asLong(-1, -3), 1);
        var saved = CityStructureOracleSavedData.create(context);
        var entry = CityStructureOracleSavedData.Entry.create(context, "c".repeat(64), "d".repeat(64), facts);
        saved.add(entry);
        CompoundTag valid = saved.save(new CompoundTag(), helper.getLevel().registryAccess());
        var restored = CityStructureOracleSavedData.load(compressed(valid), helper.getLevel().registryAccess());
        helper.assertTrue(restored.matches(context) && restored.entries().equals(saved.entries()) && !restored.isDirty(),
                "Compact zero and nonzero facts retain signed coordinates and world identity through native compressed NBT");
        helper.assertTrue(!restored.matches(new CityStructureOracleSavedData.Context(24, "minecraft:overworld",
                        context.geometry(), context.configuration())), "Another world cannot adopt these facts");
        expectRejected(helper, () -> restored.add(CityStructureOracleSavedData.Entry.create(context,
                        entry.id(), entry.domainFingerprint(), Map.of(ChunkPos.asLong(-2, -3), 1, ChunkPos.asLong(-1, -3), 1))),
                "Even valid replacement facts cannot rewrite a retained domain decision");
        List<Consumer<CompoundTag>> corruptions = List.of(
                tag -> tag.putInt("schema", 2), tag -> tag.putString("source", "unreviewed-source"),
                tag -> tag.putString("extra", "preserve-original"), tag -> tag.remove("configuration"),
                tag -> tag.getList("domains", Tag.TAG_COMPOUND).getCompound(0).putByteArray("flags", new byte[]{0, 3}),
                tag -> tag.getList("domains", Tag.TAG_COMPOUND).getCompound(0).putLongArray("chunks", new long[]{1, 1}),
                tag -> tag.getList("domains", Tag.TAG_COMPOUND).getCompound(0).putByteArray("flags", new byte[]{0}),
                tag -> tag.getList("domains", Tag.TAG_COMPOUND).getCompound(0).putString("id", "invalid"));
        for (var corruption : corruptions) {
            CompoundTag damaged = valid.copy(); corruption.accept(damaged);
            var quarantined = CityStructureOracleSavedData.load(compressed(damaged), helper.getLevel().registryAccess());
            helper.assertTrue(!quarantined.healthy() && !quarantined.isDirty()
                            && damaged.equals(quarantined.save(new CompoundTag(), helper.getLevel().registryAccess())),
                    "Unrecognized or incomplete structure metadata remains intact while new preparation is refused");
            expectRejected(helper, () -> quarantined.add(entry), "Quarantined facts cannot be rewritten by preparation");
        }
        helper.succeed();
    }

    private static void assertWholeFootprint(GameTestHelper helper, ServerLevel level, WorldGenRegion region) {
        for (int z = 0; z < 3; z++) for (int x = 0; x < 3; x++) {
            var coordinate = new ChunkCoord(Level.OVERWORLD, X + x, Z + z);
            var position = new MultiPos(x, z, 3, 3);
            var expected = x == 2 && z == 1 ? StructureAvoidance.Result.DIRECT : StructureAvoidance.Result.ADJACENT;
            helper.assertTrue(StructureAvoidance.check(coordinate, position, region) == expected
                            && StructureAvoidance.check(coordinate, position, level) == expected,
                    "Every multi section shares avoidance while DIRECT remains local in generation and ServerLevel readback");
        }
    }

    private static void assertNativeDecision(GameTestHelper helper, ServerLevel level, WorldGenRegion region,
            int x, int z, MultiPos position, StructureAvoidance.Result expected, String message) {
        var coordinate = new ChunkCoord(Level.OVERWORLD, X + x, Z + z);
        helper.assertTrue(StructureAvoidance.check(coordinate, position, region) == expected
                        && StructureAvoidance.check(coordinate, position, level) == expected, message);
    }

    private static void addReference(Fixture fixture, int x, int z, String id) {
        var structure = fixture.level.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolderOrThrow(
                ResourceKey.create(Registries.STRUCTURE, ResourceLocation.withDefaultNamespace(id))).value();
        fixture.chunks.get(ChunkPos.asLong(X + x, Z + z)).addReferenceForStructure(structure, ChunkPos.asLong(X + 7, Z + 3));
    }

    /** Any fallback to regional lookups fails; this test never requests a real server chunk. */
    private static final class NoReadRegion extends WorldGenRegion {
        NoReadRegion(ServerLevel level, ChunkAccess center) {
            super(level, StaticCache2D.create(center.getPos().x, center.getPos().z, 1, (x, z) -> null),
                    ChunkPyramid.GENERATION_PYRAMID.getStepTo(ChunkStatus.FEATURES), center);
        }
        @Override public ChunkAccess getChunk(int x, int z, ChunkStatus status, boolean load) {
            throw new AssertionError("Complete native oracle attempted a regional chunk read");
        }
    }

    /** All publications, cached SavedData and Config changes are synchronous and restored in finally. */
    private static final class Fixture implements AutoCloseable {
        final ServerLevel level;
        final Domain domain;
        final Map<Long, ChunkAccess> chunks = new HashMap<>();
        final Map<String, SavedData> storage;
        final Map<ServerLevel, Object> plans;
        final Map<Object, Object> nativeDecisions;
        final Object nativeKey, nativeKeyWithoutMargin;
        final boolean storageHadKey;
        final SavedData previousSaved;
        final boolean avoidVillages, avoidFlattening, avoidVillagesAdjacent, avoidStructuresAdjacent;
        final ModConfigSpec.ConfigValue<List<? extends String>> avoidedStructures;
        final List<? extends String> previousAvoidedStructures;
        final CitySitePlan geometry;
        final CityTerrainSurvey.Result terrain;
        final Constructor<?> active;

        @SuppressWarnings("unchecked")
        Fixture(ServerLevel level) throws ReflectiveOperationException {
            this.level = level;
            Field plansField = WorldCityServer.class.getDeclaredField("PLANS"); plansField.setAccessible(true);
            plans = (Map<ServerLevel, Object>) plansField.get(null);
            if (plans.containsKey(level)) throw new AssertionError("Native oracle fixture needs an unselected dedicated world");
            active = Class.forName(WorldCityServer.class.getName() + "$ActivePlan").getDeclaredConstructor(
                    CitySitePlan.class, CityTerrainSurvey.Result.class, CityTerrainSampler.Diagnostics.class, List.class);
            active.setAccessible(true);
            Field storageField = DimensionDataStorage.class.getDeclaredField("cache"); storageField.setAccessible(true);
            storage = (Map<String, SavedData>) storageField.get(level.getDataStorage());
            storageHadKey = storage.containsKey(CityStructureOracleSavedData.NAME);
            previousSaved = storage.get(CityStructureOracleSavedData.NAME);
            Field nativeField = StructureAvoidance.class.getDeclaredField("MULTIBUILDING_DECISIONS"); nativeField.setAccessible(true);
            nativeDecisions = (Map<Object, Object>) nativeField.get(null);
            Constructor<?> key = Class.forName(StructureAvoidance.class.getName() + "$FootprintKey").getDeclaredConstructor(
                    ResourceKey.class, int.class, int.class, int.class, int.class, int.class);
            key.setAccessible(true);
            nativeKey = key.newInstance(Level.OVERWORLD, X, Z, X + 2, Z + 2, 1);
            nativeKeyWithoutMargin = key.newInstance(Level.OVERWORLD, X, Z, X + 2, Z + 2, 0);
            if (hasNativeDecision()) throw new AssertionError("Native oracle fixture key already exists");
            var countries = CountryServer.data(level.getServer()).state().countries();
            terrain = CityTerrainSurvey.survey(level.getSeed(), countries, (x, z) -> new CityTerrainSurvey.Heights(72, 72));
            geometry = CitySitePlan.of(level.getSeed(), terrain.countries());
            domain = new Domain("e".repeat(64), rectangle(0, 0, 2, 2), rectangle(-1, -1, 3, 3),
                    rectangle(-2, -2, 4, 4), rectangle(-3, -3, 5, 5));
            for (var coordinate : domain.prepared()) {
                ProtoChunk chunk = new ProtoChunk(new ChunkPos(coordinate.x(), coordinate.z()), UpgradeData.EMPTY, level,
                        level.registryAccess().registryOrThrow(Registries.BIOME), null);
                chunk.setPersistedStatus(ChunkStatus.CARVERS); chunks.put(coordinate.key(), chunk);
            }
            avoidedStructures = LostCitiesConfigAccessor.huntersgates$avoidStructures();
            previousAvoidedStructures = avoidedStructures.get();
            avoidVillages = Config.AVOID_VILLAGES.get(); avoidFlattening = Config.AVOID_FLATTENING.get();
            avoidVillagesAdjacent = Config.AVOID_VILLAGES_ADJACENT.get();
            avoidStructuresAdjacent = Config.AVOID_STRUCTURES_ADJACENT.get();
            Config.AVOID_VILLAGES.set(true); Config.AVOID_FLATTENING.set(true);
            Config.AVOID_VILLAGES_ADJACENT.set(false); Config.AVOID_STRUCTURES_ADJACENT.set(false);
        }
        void initialize() throws ReflectiveOperationException {
            plans.put(level, active.newInstance(geometry, terrain, null, List.of(domain)));
            var configuration = LostCitiesStructureOracle.configuration(level);
            storage.put(CityStructureOracleSavedData.NAME, CityStructureOracleSavedData.create(
                    new CityStructureOracleSavedData.Context(level.getSeed(), level.dimension().location().toString(),
                            geometry.fingerprint(), configuration.signature())));
            CityStructureReferenceOracle.initialize(level, List.of(domain));
        }
        CityStructureOracleSavedData saved() { return (CityStructureOracleSavedData) storage.get(CityStructureOracleSavedData.NAME); }
        boolean hasNativeDecision() { return nativeDecisions.containsKey(nativeKey) || nativeDecisions.containsKey(nativeKeyWithoutMargin); }
        @Override public void close() {
            CityStructureReferenceOracle.unload(level); plans.remove(level); nativeDecisions.remove(nativeKey); nativeDecisions.remove(nativeKeyWithoutMargin);
            if (storageHadKey) storage.put(CityStructureOracleSavedData.NAME, previousSaved);
            else storage.remove(CityStructureOracleSavedData.NAME);
            Config.AVOID_VILLAGES.set(avoidVillages); Config.AVOID_FLATTENING.set(avoidFlattening);
            Config.AVOID_VILLAGES_ADJACENT.set(avoidVillagesAdjacent); Config.AVOID_STRUCTURES_ADJACENT.set(avoidStructuresAdjacent);
            avoidedStructures.set(previousAvoidedStructures);
        }
    }

    private static List<Coordinate> rectangle(int minX, int minZ, int maxX, int maxZ) {
        List<Coordinate> coordinates = new ArrayList<>();
        for (int z = minZ; z <= maxZ; z++) for (int x = minX; x <= maxX; x++) coordinates.add(new Coordinate(X + x, Z + z));
        return List.copyOf(coordinates);
    }
    private static CompoundTag compressed(CompoundTag input) throws Exception {
        var bytes = new ByteArrayOutputStream(); NbtIo.writeCompressed(input, bytes);
        return NbtIo.readCompressed(new ByteArrayInputStream(bytes.toByteArray()), NbtAccounter.unlimitedHeap());
    }
    private static void expectRejected(GameTestHelper helper, Runnable action, String message) {
        boolean rejected = false;
        try { action.run(); } catch (IllegalArgumentException | IllegalStateException expected) { rejected = true; }
        helper.assertTrue(rejected, message);
    }
}
