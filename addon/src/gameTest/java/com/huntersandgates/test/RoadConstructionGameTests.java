package com.huntersandgates.test;

import com.huntersandgates.country.CountryModel.*;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.roads.RoadConstruction;
import com.huntersandgates.transport.roads.RoadConstructionPlan;
import com.huntersandgates.transport.roads.RoadConstructionSavedData;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native collision shapes and actual persisted NBT; no fixture requests any world chunk. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class RoadConstructionGameTests {
    private record Fixture(CitySitePlan cities, CityTerrainSurvey.Result terrain, RoadNetworkPlan graph, RoadConstructionPlan plan) {}

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void realRoadBlocksJoinAcrossChunkSeamsWithBridgeTunnelAndHalfSlabCollision(GameTestHelper helper) {
        var fixture = fixture(helper.getLevel().getSeed()); var plan = fixture.plan();
        Map<Integer, ProtoChunk> chunks = new HashMap<>(); int bridges = 0, tunnels = 0, writes = 0;
        for (int x = -6; x < 6; x++) {
            var chunk = chunk(helper.getLevel(), new ChunkPos(x, 0), x < 0 ? 48 : 110, x < 0);
            var result = RoadConstruction.build(chunk, plan); chunks.put(x, chunk);
            bridges += result.bridgeColumns(); tunnels += result.tunnelColumns(); writes += result.writes();
            helper.assertTrue(result.writes() <= RoadConstruction.MAX_WRITES && result.deepestSupport() <= RoadConstruction.MAX_SUPPORT_DEPTH,
                    "Physical road writes and piers remain within the published per-chunk budget");
        }
        helper.assertTrue(bridges > 0 && tunnels > 0 && writes > 0, "Actual water and mountain fixture must exercise both real construction forms");
        int previous = plan.surface(-96, 8).orElseThrow().halfY(); int slabs = 0;
        for (int x = -96; x < 96; x++) {
            var column = plan.surface(x, 8).orElseThrow();
            helper.assertTrue(RoadConstruction.traversableColumn(chunks.get(x >> 4), x, 8, column),
                    "The native block collision top and seven-block clearance must match the route at " + x);
            helper.assertTrue(Math.abs(column.halfY() - previous) <= 1, "Native collision cannot acquire an impassable chunk-boundary step");
            previous = column.halfY(); if (column.slab()) slabs++;
        }
        helper.assertTrue(slabs > 0, "Representative varying terrain must actually build half-block ramp surfaces");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 150)
    public static void oppositeGenerationOrdersProduceIdenticalPhysicalColumnsWithoutNeighborAccess(GameTestHelper helper) {
        var plan = fixture(helper.getLevel().getSeed()).plan(); Map<Integer, Long> first = new HashMap<>();
        for (int x = -2; x <= 2; x++) {
            var chunk = chunk(helper.getLevel(), new ChunkPos(x, 0), x < 0 ? 48 : 110, x < 0);
            RoadConstruction.build(chunk, plan); first.put(x, hash(chunk));
        }
        for (int x = 2; x >= -2; x--) {
            var chunk = chunk(helper.getLevel(), new ChunkPos(x, 0), x < 0 ? 48 : 110, x < 0);
            RoadConstruction.build(chunk, plan);
            helper.assertTrue(first.get(x) == hash(chunk), "Full road/bridge/tunnel block output must not depend on exploration order");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void existingFeaturesAndUnsupportedVoidAreRejectedBeforeAnyRoadMutation(GameTestHelper helper) {
        var plan = fixture(helper.getLevel().getSeed()).plan(); var existing = chunk(helper.getLevel(), new ChunkPos(0, 0), 80, false);
        existing.setPersistedStatus(ChunkStatus.FEATURES); long before = hash(existing);
        refuse(helper, () -> RoadConstruction.build(existing, plan));
        helper.assertTrue(before == hash(existing), "Road code never retrofits a previously generated player chunk");
        var empty = chunk(helper.getLevel(), new ChunkPos(0, 0), -65, false); before = hash(empty);
        refuse(helper, () -> RoadConstruction.build(empty, plan));
        helper.assertTrue(before == hash(empty), "A missing support rejects the complete chunk before painting an isolated road pad");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void deepOceanBridgeFindsActualBedrockSupportInsideOneFixedChunkBudget(GameTestHelper helper) {
        var plan = fixture(helper.getLevel().getSeed()).plan(); var ocean = chunk(helper.getLevel(), new ChunkPos(16, 0), -63, true);
        var built = RoadConstruction.build(ocean, plan);
        helper.assertTrue(built.bridgeColumns() > 0 && built.deepestSupport() > 128
                        && built.deepestSupport() <= RoadConstruction.MAX_SUPPORT_DEPTH && built.writes() <= RoadConstruction.MAX_WRITES,
                "A legal high bridge uses the real deep-ocean foundation within a fixed own-chunk bound: " + built);
        for (int x = 256; x < 272; x++) helper.assertTrue(RoadConstruction.traversableColumn(ocean, x, 8, plan.surface(x, 8).orElseThrow()),
                "Deep-water support does not alter the saved driveable bridge deck");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void conflictingGeneratedInventoryIsPreservedByWholeChunkPreflight(GameTestHelper helper) {
        var plan = fixture(helper.getLevel().getSeed()).plan(); var chunk = chunk(helper.getLevel(), new ChunkPos(0, 0), 55, false);
        var column = plan.surface(15, 14).orElseThrow();
        chunk.setBlockState(new BlockPos(15, column.floorY() + 2, 14), Blocks.CHEST.defaultBlockState(), false);
        long before = hash(chunk); refuse(helper, () -> RoadConstruction.build(chunk, plan));
        helper.assertTrue(before == hash(chunk), "An inventory collision at a late column cannot leave an earlier column half-built");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void compressedConstructionCheckpointRestoresSurveyGradesAndCompletionExactly(GameTestHelper helper) throws Exception {
        var f = fixture(helper.getLevel().getSeed()); var created = RoadConstructionSavedData.create(f.plan());
        created.markComplete(0, 0, f.plan()); var original = created.save(new CompoundTag(), helper.getLevel().registryAccess());
        var bytes = new ByteArrayOutputStream(); NbtIo.writeCompressed(original, bytes);
        var decoded = NbtIo.readCompressed(new ByteArrayInputStream(bytes.toByteArray()), NbtAccounter.unlimitedHeap());
        var loaded = RoadConstructionSavedData.load(decoded, helper.getLevel().registryAccess());
        var restored = loaded.restore(f.graph(), f.cities(), f.terrain(), List.of(), List.of());
        helper.assertTrue(loaded.healthy() && !loaded.isDirty() && loaded.completed(0, 0) && !loaded.completed(100, 100)
                        && restored != f.plan() && restored.snapshot().equals(f.plan().snapshot())
                        && original.equals(loaded.save(new CompoundTag(), helper.getLevel().registryAccess())),
                "Compressed native NBT must retain exact terrain decisions, vertex grades, spans and completed chunks");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void futureMalformedOrResignedInvalidConstructionIsPreservedAndPaused(GameTestHelper helper) {
        var f = fixture(helper.getLevel().getSeed()); var tag = RoadConstructionSavedData.create(f.plan()).save(new CompoundTag(), helper.getLevel().registryAccess());
        var changed = tag.copy(); changed.putInt("schema", 2); quarantine(helper, changed);
        changed = tag.copy(); changed.putLong("policy", 1); quarantine(helper, changed);
        changed = tag.copy(); changed.putString("dimension", "minecraft:the_nether"); quarantine(helper, changed);
        changed = tag.copy(); changed.putIntArray("vertices", new int[]{1, 2}); quarantine(helper, changed);
        changed = tag.copy(); changed.putString("extra", "unreviewed"); quarantine(helper, changed);
        changed = tag.copy(); changed.putLongArray("completed", new long[]{0, 0}); quarantine(helper, changed);
        var loaded = RoadConstructionSavedData.load(tag, helper.getLevel().registryAccess());
        var another = fixture(helper.getLevel().getSeed() + 1);
        refuse(helper, () -> loaded.restore(another.graph(), another.cities(), another.terrain(), List.of(), List.of()));
        helper.assertTrue(tag.equals(loaded.save(new CompoundTag(), helper.getLevel().registryAccess())), "A world-binding mismatch preserves the source checkpoint");
        helper.succeed();
    }

    private static Fixture fixture(long seed) {
        var countries = List.of(new Country(0, "Road test", "Council", "Association", new Bounds(-1024, -512, 1024, 512), List.of(
                new City(0, "Capital", -256, 8, 64, true), new City(1, "Regional", 256, 8, 64, false)), Policy.defaults()));
        var terrain = CityTerrainSurvey.survey(seed, countries, (x, z) -> new CityTerrainSurvey.Heights(72, 72));
        var cities = CitySitePlan.of(seed, terrain.countries()); var graph = RoadNetworkPlan.create(seed, terrain.countries(), cities, terrain);
        var plan = RoadConstructionPlan.create(graph, cities, terrain, List.of(), List.of(),
                (x, z) -> x < 0 ? new CityTerrainSurvey.Heights(48, 63) : new CityTerrainSurvey.Heights(110, 110));
        return new Fixture(cities, terrain, graph, plan);
    }
    private static ProtoChunk chunk(ServerLevel level, ChunkPos position, int top, boolean water) {
        var chunk = new ProtoChunk(position, UpgradeData.EMPTY, level, level.registryAccess().registryOrThrow(Registries.BIOME), null);
        chunk.setPersistedStatus(ChunkStatus.CARVERS); var at = new BlockPos.MutableBlockPos();
        for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            at.set(position.getMinBlockX() + x, 0, position.getMinBlockZ() + z);
            for (int y = -64; y <= Math.max(top, water ? 63 : top); y++) {
                at.setY(y); chunk.setBlockState(at, y <= top ? Blocks.STONE.defaultBlockState() : Blocks.WATER.defaultBlockState(), false);
            }
        }
        return chunk;
    }
    private static long hash(ProtoChunk chunk) {
        long value = 0xcbf29ce484222325L; var position = new BlockPos.MutableBlockPos();
        for (int y = -64; y < 128; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            position.set(chunk.getPos().getMinBlockX() + x, y, chunk.getPos().getMinBlockZ() + z);
            value ^= Block.getId(chunk.getBlockState(position)); value *= 0x100000001b3L;
        }
        return value;
    }
    private static void quarantine(GameTestHelper helper, CompoundTag tag) {
        var loaded = RoadConstructionSavedData.load(tag, helper.getLevel().registryAccess());
        helper.assertTrue(!loaded.healthy() && tag.equals(loaded.save(new CompoundTag(), helper.getLevel().registryAccess())),
                "Malformed or future construction must be preserved byte-for-byte in value");
    }
    private static void refuse(GameTestHelper helper, Runnable action) {
        boolean refused = false; try { action.run(); } catch (IllegalArgumentException | IllegalStateException expected) { refused = true; }
        helper.assertTrue(refused, "Unsafe road construction must be rejected");
    }
}
