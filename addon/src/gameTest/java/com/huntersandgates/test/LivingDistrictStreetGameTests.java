package com.huntersandgates.test;

import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.LivingNationsPlan;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.roads.RoadConstruction;
import com.huntersandgates.transport.roads.RoadConstructionPlan;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import com.huntersandgates.worldgen.LivingDistrictPlan;
import com.huntersandgates.worldgen.LivingDistrictStreetAdapter;
import com.huntersandgates.worldgen.LivingDistrictTerrain;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Detached native construction proof for the existing road authority, not a
 * native expanded-city startup, scheduler, or physical travel acceptance.
 */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class LivingDistrictStreetGameTests {
    private static final CityTerrainSurvey.Sampler FLAT =
            (x, z) -> new CityTerrainSurvey.Heights(72, 72);

    private record Fixture(CitySitePlan geometry, CityTerrainSurvey.Result terrain,
                           RoadNetworkPlan roads, LivingDistrictPlan districts,
                           List<LivingDistrictTerrain.CrossingEvidence> crossings) {
        List<RoadConstructionPlan.LocalStreet> candidates(List<LivingDistrictTerrain.CrossingEvidence> evidence) {
            return LivingDistrictStreetAdapter.candidates(geometry, terrain, roads, 0, 0, evidence);
        }
    }

    private static Fixture fixture(long seed) {
        var settings = new LivingNationsPlan.Settings(new CountryConfig(1, 16384, 0),
                3, 1536, 1024, 512);
        var countries = LivingNationsPlan.preview(seed, settings);
        var terrain = CityTerrainSurvey.survey(seed, countries, FLAT);
        var geometry = CitySitePlan.of(seed, terrain.countries());
        var roads = RoadNetworkPlan.create(seed, terrain.countries(), geometry, terrain);
        var districts = LivingDistrictPlan.of(geometry, 0, 0);
        var evidence = new HashMap<LivingDistrictPlan.Key, LivingDistrictTerrain.Evidence>();
        for (var d : districts.districts())
            evidence.put(d.key(), LivingDistrictTerrain.survey(districts, d.key(), FLAT));
        var crossings = districts.seams().stream().map(s ->
                LivingDistrictTerrain.surveyCrossing(districts, s, evidence.get(s.first()),
                        evidence.get(s.second()), FLAT)).toList();
        return new Fixture(geometry, terrain, roads, districts, crossings);
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void livingNationsNativeRoadKernelBuildsTwoSidesOfDistrictSeam(GameTestHelper helper) {
        var level = helper.getLevel();
        var f = fixture(42);
        var streets = f.candidates(f.crossings());
        helper.assertTrue(streets.size() >= 60 && streets.size() <= 62, "All sixty capital seams have connected street candidates");
        helper.assertTrue(streets.equals(f.candidates(f.crossings().reversed())), "Street candidates are canonical regardless of survey order");
        var roads = RoadConstructionPlan.create(f.roads(), f.geometry(), f.terrain(), List.of(),
                streets, FLAT::sample);
        var restored = RoadConstructionPlan.restore(roads.snapshot(), f.roads(), f.geometry(),
                f.terrain(), List.of(), streets);
        helper.assertTrue(roads.fingerprint().equals(restored.fingerprint()),
                "Existing construction authority restores exact expanded-city corridor decisions");
        var seam = f.districts().seams().getFirst();
        helper.assertTrue(seam.axis() == LivingDistrictPlan.Axis.X, "First canonical seam crosses east-west");
        int boundary = seam.boundary() * 16, along = seam.along() * 16 + 8;
        var left = chunk(level, new ChunkPos(seam.boundary() - 1, seam.along()));
        var right = chunk(level, new ChunkPos(seam.boundary(), seam.along()));
        int loaded = level.getChunkSource().getLoadedChunksCount();
        var first = RoadConstruction.build(left, roads);
        var second = RoadConstruction.build(right, roads);
        helper.assertTrue(first.writes() > 0 && second.writes() > 0
                        && first.writes() <= RoadConstruction.MAX_WRITES
                        && second.writes() <= RoadConstruction.MAX_WRITES,
                "Native road constructor writes real bounded pavement in both detached chunks");
        var a = roads.surface(boundary - 1, along).orElseThrow();
        var b = roads.surface(boundary, along).orElseThrow();
        helper.assertTrue(a.halfY() == b.halfY()
                        && RoadConstruction.traversableColumn(left, boundary - 1, along, a)
                        && RoadConstruction.traversableColumn(right, boundary, along, b),
                "Adjacent physical pavement has matching collision height and native clearance");

        // Rebuild in opposite order; compare every block in the construction band.
        var reverseRight = chunk(level, right.getPos());
        var reverseLeft = chunk(level, left.getPos());
        RoadConstruction.build(reverseRight, restored);
        RoadConstruction.build(reverseLeft, restored);
        compare(helper, left, reverseLeft);
        compare(helper, right, reverseRight);
        helper.assertTrue(loaded == level.getChunkSource().getLoadedChunksCount(),
                "Detached district road construction never requests world chunks");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void livingNationsStreetAdapterRejectsIncompleteWetAndForeignCrossings(GameTestHelper helper) {
        var f = fixture(42);
        refuse(helper, () -> f.candidates(f.crossings().subList(1, f.crossings().size())));
        var duplicate = new ArrayList<>(f.crossings());
        duplicate.set(0, duplicate.get(1));
        refuse(helper, () -> f.candidates(duplicate));
        var first = f.crossings().getFirst();
        var wet = LivingDistrictTerrain.surveyCrossing(f.districts(), first.seam(), first.first(),
                first.second(), (x, z) -> new CityTerrainSurvey.Heights(60, 64));
        var rejected = new ArrayList<>(f.crossings());
        rejected.set(0, wet);
        refuse(helper, () -> f.candidates(rejected));
        var other = fixture(43);
        var foreign = new ArrayList<>(f.crossings());
        foreign.set(0, other.crossings().getFirst());
        refuse(helper, () -> f.candidates(foreign));
        helper.succeed();
    }

    private static ProtoChunk chunk(ServerLevel level, ChunkPos pos) {
        var chunk = new ProtoChunk(pos, UpgradeData.EMPTY, level,
                level.registryAccess().registryOrThrow(Registries.BIOME), null);
        chunk.setPersistedStatus(ChunkStatus.CARVERS);
        for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++)
            chunk.setBlockState(pos.getBlockAt(x, 70, z), Blocks.STONE.defaultBlockState(), false);
        return chunk;
    }

    private static void compare(GameTestHelper helper, ProtoChunk a, ProtoChunk b) {
        for (int y = 65; y <= 84; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            BlockPos p = a.getPos().getBlockAt(x, y, z);
            helper.assertTrue(a.getBlockState(p).equals(b.getBlockState(p)), "Street output depends on generation order at " + p);
        }
    }

    private static void refuse(GameTestHelper helper, Runnable action) {
        boolean rejected = false;
        try { action.run(); } catch (IllegalArgumentException expected) { rejected = true; }
        helper.assertTrue(rejected, "Invalid crossing evidence must not produce street candidates");
    }
}
