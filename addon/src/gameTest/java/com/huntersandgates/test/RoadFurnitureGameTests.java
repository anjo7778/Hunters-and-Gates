package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.country.CountryModel.*;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.roads.*;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class RoadFurnitureGameTests {
    record Fixture(List<Country> countries, CityTerrainSurvey.Result terrain, CitySitePlan cities, RoadNetworkPlan graph,
                   InfrastructurePlan infrastructure, RoadConstructionPlan road, RoadFurniturePlan furniture) {}

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void nativeSignsAndMarkedCrossingsAreActualRoadBlocksWithClearCarriageways(GameTestHelper helper) {
        var f = fixture(23, 0, 0);
        helper.assertTrue(!f.furniture().signals().isEmpty() && f.furniture().snapshot().signs().stream().filter(s -> s.id().startsWith("address/")).count() == f.infrastructure().facilities().size(),
                "Every generated service has a real reserved street-address sign, and city junctions have controls");
        var keys = new java.util.TreeSet<Long>();
        for (var sign : f.furniture().snapshot().signs()) keys.add(ChunkPos.asLong(sign.point().x() >> 4, sign.point().z() >> 4));
        for (var signal : f.furniture().signals()) for (int x = (signal.junction().x() - 16) >> 4; x <= (signal.junction().x() + 16) >> 4; x++)
            for (int z = (signal.junction().z() - 16) >> 4; z <= (signal.junction().z() + 16) >> 4; z++) keys.add(ChunkPos.asLong(x, z));
        int nativeSigns = 0, crossings = 0;
        for (long key : keys) {
            var chunk = chunk(helper.getLevel(), new ChunkPos(key)); RoadConstruction.build(chunk, f.road());
            int written = RoadFurnitureGeneration.build(chunk, f.road(), f.furniture(), helper.getLevel().registryAccess());
            helper.assertTrue(written <= RoadFurnitureGeneration.MAX_WRITES, "Furniture construction stays inside its fixed chunk budget");
            for (var sign : f.furniture().signs(chunk.getPos().x, chunk.getPos().z)) {
                var entity = chunk.getBlockEntity(new BlockPos(sign.point().x(), sign.y(), sign.point().z()));
                helper.assertTrue(entity instanceof SignBlockEntity, "The address is an actual vanilla sign block entity");
                var nativeSign = (SignBlockEntity) entity;
                helper.assertTrue(!nativeSign.hasLevel() && nativeSign.isWaxed(), "ProtoChunk signs load native text without attaching a Level or sending live updates");
                var saved = nativeSign.saveWithFullMetadata(helper.getLevel().registryAccess());
                var replay = (SignBlockEntity) BlockEntity.loadStatic(nativeSign.getBlockPos(), nativeSign.getBlockState(), saved, helper.getLevel().registryAccess());
                helper.assertTrue(replay != null && !replay.hasLevel() && replay.isWaxed(), "The native sign remains valid through unattached chunk serialization");
                for (boolean front : new boolean[]{true, false}) for (int line = 0; line < 4; line++) helper.assertTrue(
                        nativeSign.getText(front).getMessage(line, false).getString().equals(sign.lines().get(line))
                                && replay.getText(front).getMessage(line, false).getString().equals(sign.lines().get(line)),
                        "Both native visible faces survive saving with the frozen service and street text");
                nativeSigns++;
            }
            for (var head : f.furniture().heads(chunk.getPos().x, chunk.getPos().z)) helper.assertTrue(
                    chunk.getBlockState(new BlockPos(head.point().x(), head.groundY() + 4, head.point().z())).is(Blocks.RED_STAINED_GLASS),
                    "Physical signals begin in the fail-closed red state");
            for (int x = chunk.getPos().getMinBlockX(); x <= chunk.getPos().getMaxBlockX(); x++)
                for (int z = chunk.getPos().getMinBlockZ(); z <= chunk.getPos().getMaxBlockZ(); z++) {
                    var column = f.road().surface(x, z); if (column.isEmpty() || column.get().shoulder()) continue;
                    helper.assertTrue(RoadConstruction.traversableColumn(chunk, x, z, column.get()), "Posts and signboards cannot consume any of the thirteen driveable blocks");
                    if (chunk.getBlockState(new BlockPos(x, column.get().floorY(), z)).is(Blocks.WHITE_CONCRETE)) crossings++;
                }
        }
        helper.assertTrue(nativeSigns == f.furniture().snapshot().signs().size() && crossings > 0,
                "All declared signs exist and actual crosswalk striping was painted");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void frozenSignsSignalGeometryAndLabelsSurviveNativeCheckpointAndCosmeticRenames(GameTestHelper helper) {
        var f = fixture(9, 0, 0); var original = RoadConstructionSavedData.create(f.road(), f.furniture()).save(new CompoundTag(), helper.getLevel().registryAccess());
        var loaded = RoadConstructionSavedData.load(original, helper.getLevel().registryAccess());
        var restored = loaded.restore(f.graph(), f.cities(), f.terrain(), f.road().snapshot().access(), List.of());
        var renamed = List.of(f.countries().getFirst().edited("Renamed country", "Renamed capital", Policy.defaults()));
        var furniture = RoadFurniturePlan.restore(loaded.furniture().orElseThrow(), restored, f.infrastructure(), f.graph(), renamed);
        helper.assertTrue(furniture.snapshot().equals(f.furniture().snapshot()) && original.equals(loaded.save(new CompoundTag(), helper.getLevel().registryAccess())),
                "Reload preserves original native sign text and exact signal positions without revising old construction");
        var future = original.copy(); future.getCompound("furniture").putInt("policy", 2);
        var quarantined = RoadConstructionSavedData.load(future, helper.getLevel().registryAccess());
        helper.assertTrue(!quarantined.healthy() && future.equals(quarantined.save(new CompoundTag(), helper.getLevel().registryAccess())),
                "Unrecognized signal policy preserves the saved checkpoint and cannot replace physical controls");
        for (int tick = 0; tick < RoadFurnitureServer.CYCLE_TICKS; tick++) helper.assertTrue(
                !(RoadFurnitureServer.signalAllows(tick, true) && RoadFurnitureServer.signalAllows(tick, false))
                        && (!RoadFurnitureServer.walkAllows(tick) || !RoadFurnitureServer.signalAllows(tick, true) && !RoadFurnitureServer.signalAllows(tick, false)),
                "Opposing road axes and pedestrians cannot receive conflicting green phases");
        helper.succeed();
    }

    static Fixture fixture(long seed, int originX, int originZ) {
        var countries = List.of(new Country(0, "Signal country", "Council", "Association",
                new Bounds(originX - 1024, originZ - 1024, originX + 1024, originZ + 1024),
                List.of(new City(0, "Signal capital", originX + 8, originZ + 8, 64, true)), Policy.defaults()));
        var terrain = CityTerrainSurvey.survey(seed, countries, (x, z) -> new CityTerrainSurvey.Heights(72, 72));
        var cities = CitySitePlan.of(seed, terrain.countries()); var graph = RoadNetworkPlan.create(seed, terrain.countries(), cities, terrain);
        var infrastructure = InfrastructurePlan.create(seed, terrain.countries(), cities, terrain, graph);
        var access = RoadAccessPlanner.create(graph, List.of(), infrastructure, terrain.countries());
        var road = RoadConstructionPlan.create(graph, cities, terrain, access, List.of(), (x, z) -> new CityTerrainSurvey.Heights(70, 70));
        var furniture = RoadFurniturePlan.create(road, infrastructure, graph, terrain.countries());
        return new Fixture(terrain.countries(), terrain, cities, graph, infrastructure, road, furniture);
    }
    static ProtoChunk chunk(ServerLevel level, ChunkPos position) {
        var chunk = new ProtoChunk(position, UpgradeData.EMPTY, level, level.registryAccess().registryOrThrow(Registries.BIOME), null); chunk.setPersistedStatus(ChunkStatus.CARVERS);
        for (int x = position.getMinBlockX(); x <= position.getMaxBlockX(); x++) for (int z = position.getMinBlockZ(); z <= position.getMaxBlockZ(); z++)
            chunk.setBlockState(new BlockPos(x, 70, z), Blocks.STONE.defaultBlockState(), false);
        return chunk;
    }
}
