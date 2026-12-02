package com.huntersandgates.test;

import com.huntersandgates.country.CountryModel.Bounds;
import com.huntersandgates.country.CountryModel.City;
import com.huntersandgates.country.CountryModel.Country;
import com.huntersandgates.country.CountryModel.Policy;
import com.huntersandgates.worldgen.CityConstructionProtection;
import com.huntersandgates.worldgen.CityFoundations;
import com.huntersandgates.worldgen.CityGenerationDomains;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSampler;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import com.huntersandgates.worldgen.WorldCityServer;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.StaticCache2D;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.chunk.status.ChunkPyramid;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native block shapes and isolated ProtoChunks; any world/chunk load or out-of-bounds read fails. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class LostCitiesFoundationGameTests {
    private static final String BATCH = "huntersgates_lostcities_isolation";
    private static final ChunkPos CENTER = new ChunkPos(100_800, -100_800);
    private LostCitiesFoundationGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 80, batch = BATCH)
    public static void cavityAndFloodedUndersidesGainSupportWithoutFillingTheBasement(GameTestHelper helper) {
        var chunk = chunk(helper.getLevel().getServer().overworld(), CENTER);
        for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            set(chunk, x, 54, z, Blocks.DEEPSLATE.defaultBlockState());
        }
        set(chunk, 1, 59, 0, Blocks.GRANITE.defaultBlockState()); // A closer solid natural anchor.
        var terrain = CityFoundations.captureTerrain(chunk);
        for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++)
            set(chunk, x, 60, z, Blocks.POLISHED_ANDESITE.defaultBlockState());
        set(chunk, 0, 60, 0, Blocks.AIR.defaultBlockState()); // An intentional native floor opening.
        set(chunk, 2, 57, 0, Blocks.WATER.defaultBlockState());
        set(chunk, 2, 56, 0, Blocks.LAVA.defaultBlockState());
        set(chunk, 2, 55, 0, Blocks.SHORT_GRASS.defaultBlockState());
        int[] requested = floors(60);
        var result = CityFoundations.support(chunk, terrain, requested, "building", 72);
        helper.assertTrue(result.supportedColumns() == 255 && result.filledBlocks() == 254 * 5
                        && result.replacedFluidBlocks() == 2 && result.minimumSupportY() == 54 && result.maximumFillDepth() == 5,
                "Every actual bearing floor receives exactly the missing support through caves, water and non-bearing vegetation");
        for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            for (int y = 61; y <= 71; y++) helper.assertTrue(get(chunk, x, y, z).isAir(),
                    "The native cellar volume above its lowest floor must remain empty");
            helper.assertTrue(get(chunk, x, 54, z).is(Blocks.DEEPSLATE), "Existing solid anchors are never replaced");
            if (x == 0 && z == 0) {
                helper.assertTrue(get(chunk, x, 59, z).isAir() && result.floors()[0] == CityFoundations.NO_FLOOR,
                        "An intended floor opening cannot fabricate a foundation column");
            } else if (x == 1 && z == 0) {
                helper.assertTrue(get(chunk, x, 59, z).is(Blocks.GRANITE) && get(chunk, x, 58, z).isAir(),
                        "The first original solid anchor terminates the fill without carving or extending below it");
            } else for (int y = 55; y <= 59; y++) helper.assertTrue(get(chunk, x, y, z).is(Blocks.STONE_BRICKS),
                    "The completed foundation has no air or fluid gap beneath a bearing floor");
        }
        requested[2] = 123;
        int[] returned = result.anchors(); returned[2] = 123;
        helper.assertTrue(result.floors()[2] == 60 && result.anchors()[2] == 54,
                "Published foundation facts cannot be mutated by their caller");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80, batch = BATCH)
    public static void actualSlopedStreetPlanesAndTheirAnchorsStayProtected(GameTestHelper helper) throws Exception {
        var level = helper.getLevel().getServer().overworld();
        try (var fixture = new PlanFixture(level, true)) {
            var region = new IsolatedRegion(level, CENTER);
            var chunk = region.chunk;
            for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                set(chunk, x, 60, z, Blocks.STONE.defaultBlockState());
            }
            fixture.prepare(chunk);
            CityFoundations.Result result;
            try (var scope = CityFoundations.begin(region, chunk)) {
                for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++)
                    set(chunk, x, 72 + x / 3, z, Blocks.STONE_BRICK_STAIRS.defaultBlockState());
                CityFoundations.street(CENTER.x, CENTER.z, 72);
                CityFoundations.streetSlope(CENTER.x, CENTER.z, 72, 79, (x, y, z) -> get(chunk, x, y, z));
                result = CityFoundations.complete(scope);
            }
            helper.assertTrue(result != null && result.supportedColumns() == 256 && result.maximumFillDepth() == 16,
                    "The actual seven-slice street output provides each column's slope plane");
            for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                int floor = 72 + x / 3;
                helper.assertTrue(result.floors()[z * 16 + x] == floor && result.anchors()[z * 16 + x] == 60
                                && get(chunk, x, floor, z).is(Blocks.STONE_BRICK_STAIRS) && get(chunk, x, floor + 1, z).isAir(),
                        "Supporting a slope preserves its original stairs and walking clearance");
                for (int y = 61; y < floor; y++) helper.assertTrue(get(chunk, x, y, z).is(Blocks.STONE_BRICKS),
                        "No sloped street column remains suspended above terrain");
            }
            try (var ignored = CityConstructionProtection.enter(region, false)) {
                helper.assertTrue(!region.ensureCanWrite(position(CENTER, 8, 60, 8))
                                && !region.ensureCanWrite(position(CENTER, 8, 81, 8))
                                && region.ensureCanWrite(position(CENTER, 8, 59, 8))
                                && region.ensureCanWrite(position(CENTER, 8, 82, 8)),
                        "Natural writes preserve the original anchor, new support and actual slope clearance, with exact vertical bounds");
            }
            CityConstructionProtection.extendDownward(level, CENTER.x, CENTER.z, 62);
            try (var ignored = CityConstructionProtection.enter(region, false)) {
                helper.assertTrue(!region.ensureCanWrite(position(CENTER, 8, 60, 8)), "A later extension cannot shrink the existing support claim");
            }
            CityConstructionProtection.release(level, fixture.domain);
            expectRejected(helper, () -> CityConstructionProtection.extendDownward(level, CENTER.x, CENTER.z, 59),
                    "A support extension cannot create a new claim after its transaction completed");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80, batch = BATCH)
    public static void missingAnchorFailsBeforeAnyIsolatedPadCanBeWritten(GameTestHelper helper) {
        var chunk = chunk(helper.getLevel().getServer().overworld(), CENTER);
        for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            if (x != 15 || z != 15) set(chunk, x, 54, z, Blocks.STONE.defaultBlockState());
        }
        var terrain = CityFoundations.captureTerrain(chunk);
        for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++)
            set(chunk, x, 60, z, Blocks.STONE_BRICKS.defaultBlockState());
        expectRejected(helper, () -> CityFoundations.support(chunk, terrain, floors(60), "building", 72),
                "A void beneath any bearing column is a failed construction, not an isolated foundation pad");
        helper.assertTrue(get(chunk, 0, 59, 0).isAir() && get(chunk, 15, 59, 15).isAir()
                        && get(chunk, 15, 60, 15).is(Blocks.STONE_BRICKS),
                "The complete preflight prevents a late missing anchor from leaving an earlier partial fill");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80, batch = BATCH)
    public static void buildHeightAndBlockEntitiesBoundTheSupportPrimitive(GameTestHelper helper) {
        var chunk = chunk(helper.getLevel().getServer().overworld(), CENTER);
        int minimum = chunk.getMinBuildHeight();
        int[] requested = floors(CityFoundations.NO_FLOOR); requested[0] = minimum + 3;
        set(chunk, 0, minimum, 0, Blocks.BEDROCK.defaultBlockState());
        var terrain = CityFoundations.captureTerrain(chunk);
        set(chunk, 0, minimum + 3, 0, Blocks.STONE_BRICKS.defaultBlockState());
        var result = CityFoundations.support(chunk, terrain, requested, "building", minimum + 3);
        helper.assertTrue(result.filledBlocks() == 2 && result.minimumSupportY() == minimum
                        && get(chunk, 0, minimum, 0).is(Blocks.BEDROCK),
                "A build-height boundary anchor is valid and no read or write escapes that boundary");
        requested[0] = chunk.getMaxBuildHeight();
        expectRejected(helper, () -> CityFoundations.support(chunk, terrain, requested, "building", 72),
                "An invalid native floor cannot silently read outside the world's build height");
        requested[0] = 60;
        set(chunk, 0, 60, 0, Blocks.STONE_BRICKS.defaultBlockState());
        set(chunk, 0, 59, 0, Blocks.CHEST.defaultBlockState());
        expectRejected(helper, () -> CityFoundations.support(chunk, terrain, requested, "building", 72),
                "A non-bearing container beneath construction is preserved rather than overwritten");
        helper.assertTrue(get(chunk, 0, 59, 0).is(Blocks.CHEST), "Rejected support preserves unrelated native block entities");
        chunk.setPersistedStatus(ChunkStatus.FEATURES);
        expectRejected(helper, () -> CityFoundations.captureTerrain(chunk),
                "A post-FEATURES chunk cannot be misrepresented as original terrain provenance");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80, batch = BATCH)
    public static void nativePadsAndIncomingFeatureRocksCannotMasqueradeAsOriginalTerrain(GameTestHelper helper) {
        var level = helper.getLevel().getServer().overworld();
        var chunk = chunk(level, CENTER);
        set(chunk, 0, 50, 0, Blocks.DEEPSLATE.defaultBlockState());
        var terrain = CityFoundations.captureTerrain(chunk);
        set(chunk, 0, 60, 0, Blocks.POLISHED_ANDESITE.defaultBlockState());
        for (int y = 57; y <= 59; y++) set(chunk, 0, y, 0, Blocks.GRAY_CONCRETE.defaultBlockState());
        set(chunk, 0, 55, 0, Blocks.MOSSY_COBBLESTONE.defaultBlockState());
        int[] requested = floors(CityFoundations.NO_FLOOR); requested[0] = 60;
        var result = CityFoundations.support(chunk, terrain, requested, "building", 72);
        helper.assertTrue(result.anchors()[0] == 50 && result.filledBlocks() == 5
                        && get(chunk, 0, 56, 0).is(Blocks.STONE_BRICKS) && get(chunk, 0, 54, 0).is(Blocks.STONE_BRICKS)
                        && get(chunk, 0, 55, 0).is(Blocks.MOSSY_COBBLESTONE) && get(chunk, 0, 59, 0).is(Blocks.GRAY_CONCRETE),
                "Native perimeter pads and earlier feature rocks are preserved, while their hidden cave gaps are supported to original terrain");
        var voidChunk = chunk(level, new ChunkPos(CENTER.x + 1, CENTER.z));
        var voidTerrain = CityFoundations.captureTerrain(voidChunk);
        set(voidChunk, 0, 60, 0, Blocks.POLISHED_ANDESITE.defaultBlockState());
        set(voidChunk, 0, 59, 0, Blocks.MOSSY_COBBLESTONE.defaultBlockState());
        expectRejected(helper, () -> CityFoundations.support(voidChunk, voidTerrain, requested, "building", 72),
                "An incoming floating natural feature cannot legitimize a floor with no original terrain anchor");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80, batch = BATCH)
    public static void legacyOutsideAndNestedInvocationsCannotAcquireFoundationOwnership(GameTestHelper helper) throws Exception {
        var level = helper.getLevel().getServer().overworld();
        try (var legacy = new PlanFixture(level, false)) {
            var region = new IsolatedRegion(level, CENTER);
            try (var scope = CityFoundations.begin(region, region.chunk)) {
                CityFoundations.building(CENTER.x, CENTER.z, 60, 72, 90);
                helper.assertTrue(CityFoundations.complete(scope) == null, "A saved legacy survey retains its original foundation policy");
            }
        }
        try (var fixture = new PlanFixture(level, true)) {
            var region = new IsolatedRegion(level, CENTER);
            var outside = new IsolatedRegion(level, new ChunkPos(CENTER.x + 20, CENTER.z));
            fixture.prepare(region.chunk);
            try (var scope = CityFoundations.begin(region, region.chunk)) {
                try (var ignored = CityFoundations.begin(outside, outside.chunk)) {
                    CityFoundations.building(CENTER.x, CENTER.z, 60, 72, 90);
                    helper.assertTrue(CityFoundations.complete(ignored) == null,
                            "A disabled nested invocation cannot capture the enclosing city's construction");
                }
                helper.assertTrue("not_constructed".equals(CityFoundations.complete(scope).kind()),
                        "A native structure exclusion or cancelled city constructor cannot create support or a reserved volume");
            }
            helper.assertTrue(((Number) CityConstructionProtection.diagnostics(level).get("registered_volumes")).intValue() == 0,
                    "No native construction means no foundation protection claim");
        }
        ServerLevel nether = level.getServer().getLevel(Level.NETHER);
        helper.assertTrue(nether != null, "The native fixture requires its existing Nether dimension");
        try (var fixture = new PlanFixture(nether, true)) {
            var region = new IsolatedRegion(nether, CENTER);
            try (var scope = CityFoundations.begin(region, region.chunk)) {
                CityFoundations.street(CENTER.x, CENTER.z, 72);
                helper.assertTrue(CityFoundations.complete(scope) == null, "Even an injected foreign plan cannot apply overworld foundations in another dimension");
            }
        }
        helper.succeed();
    }

    private static void expectRejected(GameTestHelper helper, Runnable action, String message) {
        boolean rejected = false;
        try { action.run(); } catch (IllegalArgumentException | IllegalStateException expected) { rejected = true; }
        helper.assertTrue(rejected, message);
    }
    private static int[] floors(int height) { int[] result = new int[256]; Arrays.fill(result, height); return result; }
    private static BlockPos position(ChunkPos chunk, int x, int y, int z) { return new BlockPos(chunk.getMinBlockX() + x, y, chunk.getMinBlockZ() + z); }
    private static BlockState get(ChunkAccess chunk, int x, int y, int z) { return chunk.getBlockState(position(chunk.getPos(), x, y, z)); }
    private static void set(ChunkAccess chunk, int x, int y, int z, BlockState block) { chunk.setBlockState(position(chunk.getPos(), x, y, z), block, false); }
    private static BoundedChunk chunk(ServerLevel level, ChunkPos position) { return new BoundedChunk(level, position); }

    private static final class BoundedChunk extends ProtoChunk {
        BoundedChunk(ServerLevel level, ChunkPos position) {
            super(position, UpgradeData.EMPTY, level, level.registryAccess().registryOrThrow(Registries.BIOME), null);
            setPersistedStatus(ChunkStatus.CARVERS);
        }
        private void check(BlockPos position, boolean allowLocalRead) {
            boolean global = position.getX() >> 4 == getPos().x && position.getZ() >> 4 == getPos().z;
            // Native Heightmap.primeHeightmaps reads a ChunkAccess with local x/z.
            boolean local = allowLocalRead && position.getX() >= 0 && position.getX() < 16
                    && position.getZ() >= 0 && position.getZ() < 16;
            if ((!global && !local) || position.getY() < getMinBuildHeight() || position.getY() >= getMaxBuildHeight())
                throw new AssertionError("Foundation escaped isolated chunk " + getPos() + " at " + position
                        + " (local reads allowed=" + allowLocalRead + ", height=" + getMinBuildHeight() + ".." + getMaxBuildHeight() + ")");
        }
        @Override public BlockState getBlockState(BlockPos position) { check(position, true); return super.getBlockState(position); }
        @Override public BlockState setBlockState(BlockPos position, BlockState state, boolean moving) {
            check(position, false); return super.setBlockState(position, state, moving);
        }
    }

    private static final class IsolatedRegion extends WorldGenRegion {
        private final BoundedChunk chunk;
        IsolatedRegion(ServerLevel level, ChunkPos position) { this(level, chunk(level, position)); }
        private IsolatedRegion(ServerLevel level, BoundedChunk chunk) {
            super(level, StaticCache2D.create(chunk.getPos().x, chunk.getPos().z, 1, (x, z) -> null),
                    ChunkPyramid.GENERATION_PYRAMID.getStepTo(ChunkStatus.FEATURES), chunk);
            this.chunk = chunk;
        }
        @Override public ChunkAccess getChunk(int x, int z, ChunkStatus status, boolean load) {
            throw new AssertionError("Foundation fixture attempted a world chunk request");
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
        private void prepare(BoundedChunk center) {
            Map<Long, ChunkAccess> prepared = new LinkedHashMap<>();
            for (var coordinate : domain.protectedChunks()) prepared.put(coordinate.key(),
                    coordinate.key() == center.getPos().toLong() ? center : chunk(level, new ChunkPos(coordinate.x(), coordinate.z())));
            CityFoundations.prepare(level, domain, prepared);
        }
        @Override public void close() {
            plans.remove(level); CityConstructionProtection.unload(level); CityFoundations.unload(level);
        }
    }
}
