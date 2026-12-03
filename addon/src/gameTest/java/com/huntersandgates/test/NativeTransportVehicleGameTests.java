package com.huntersandgates.test;

import com.huntersandgates.transport.vehicle.AutomobilityAdapter;
import com.huntersandgates.transport.vehicle.CityAutopilotAttachment;
import com.huntersandgates.country.CountryModel.*;
import com.huntersandgates.transport.RoadNetworkPlan;
import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.transport.roads.RoadConstruction;
import com.huntersandgates.transport.roads.RoadConstructionPlan;
import com.huntersandgates.transport.service.RoadVehicleRoute;
import com.huntersandgates.worldgen.CitySitePlan;
import com.huntersandgates.worldgen.CityTerrainSurvey;
import io.github.foundationgames.automobility.entity.AutomobileEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Genuine native vehicle movement over physical clearance, grade, corner and parking fixtures. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeTransportVehicleGameTests {
    private static final String BATCH = "huntersgates_native_transport_vehicle";
    private NativeTransportVehicleGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 600, batch = BATCH)
    public static void compactCarClimbsHalfBlockGradesAndPassesCityClearance(GameTestHelper helper) {
        trial(helper, 800000, "automobility:standard_white", false);
    }

    @GameTest(template = "empty", timeoutTicks = 600, batch = BATCH)
    public static void longFrameClimbsHalfBlockGradesAndPassesHighwayClearance(GameTestHelper helper) {
        trial(helper, 800256, "automobility:c_arr", true);
    }

    @GameTest(template = "empty", timeoutTicks = 1000, batch = BATCH)
    public static void nativeLongFrameFollowsTwoPhysicalRoadCornersAndPersistsParked(GameTestHelper helper) {
        cornerTrial(helper, 800512, "automobility:c_arr");
    }

    @GameTest(template = "empty", timeoutTicks = 600, batch = BATCH)
    public static void cityBusClimbsTheActualGradeAndFitsFourBlockClearance(GameTestHelper helper) {
        trial(helper, 800768, "huntersgates:city_bus", true);
    }

    @GameTest(template = "empty", timeoutTicks = 1000, batch = BATCH)
    public static void cityBusFitsBothPhysicalRoadCornersAndParksWithoutTeleporting(GameTestHelper helper) {
        cornerTrial(helper, 801024, "huntersgates:city_bus");
    }

    private static void cornerTrial(GameTestHelper helper, int originX, String frame) {
        var level = helper.getLevel(); int originZ = 800000;
        var countries = List.of(new Country(0, "Vehicle proof", "Council", "Association",
                new Bounds(originX - 512, originZ - 512, originX + 512, originZ + 512),
                List.of(new City(0, "Corner capital", originX + 8, originZ + 8, 16, true)), Policy.defaults()));
        var terrain = CityTerrainSurvey.survey(23, countries, (x, z) -> new CityTerrainSurvey.Heights(72, 72));
        var cities = CitySitePlan.of(23, terrain.countries());
        var roads = RoadNetworkPlan.create(23, terrain.countries(), cities, terrain);
        Point start = roads.snapshot().anchors().getFirst().anchors().junction().point();
        Point firstTurn = new Point(start.x() + 64, start.z());
        Point secondTurn = new Point(firstTurn.x(), start.z() + 80), door = new Point(start.x() + 16, secondTurn.z());
        var access = new RoadConstructionPlan.AccessSpur("vehicle/corner", new SiteKey(0, 0), door, 71,
                List.of(start, firstTurn, secondTurn, door));
        var plan = RoadConstructionPlan.create(roads, cities, terrain, List.of(access), List.of(),
                (x, z) -> new CityTerrainSurvey.Heights(70, 70));
        var path = new RoadVehicleRoute(plan).route(start, door).orElseThrow();
        int minCx = (start.x() - 32) >> 4, maxCx = (firstTurn.x() + 32) >> 4;
        int minCz = (start.z() - 32) >> 4, maxCz = (secondTurn.z() + 32) >> 4;
        for (int cx = minCx; cx <= maxCx; cx++) for (int cz = minCz; cz <= maxCz; cz++) {
            level.setChunkForced(cx, cz, true);
            var position = new ChunkPos(cx, cz);
            var proto = new ProtoChunk(position, UpgradeData.EMPTY, level,
                    level.registryAccess().registryOrThrow(Registries.BIOME), null);
            proto.setPersistedStatus(ChunkStatus.CARVERS);
            for (int z = position.getMinBlockZ(); z <= position.getMaxBlockZ(); z++)
                for (int x = position.getMinBlockX(); x <= position.getMaxBlockX(); x++)
                    proto.setBlockState(new BlockPos(x, 70, z), Blocks.STONE.defaultBlockState(), false);
            RoadConstruction.build(proto, plan);
            // Copy the real production kernel's output into this disposable live physics fixture.
            // This test claims native handling, not a naturally generated complete world.
            for (int z = position.getMinBlockZ(); z <= position.getMaxBlockZ(); z++)
                for (int x = position.getMinBlockX(); x <= position.getMaxBlockX(); x++) if (plan.surface(x, z).isPresent())
                    for (int y = 70; y <= 81; y++) {
                        var at = new BlockPos(x, y, z); level.setBlock(at, proto.getBlockState(at), 2);
                    }
        }
        var initial = path.sample(1, 0);
        AutomobileEntity auto = AutomobilityAdapter.create(level, UUID.randomUUID(), frame,
                new Vec3(initial.x(), initial.y(), initial.z()), -90, true);
        level.addFreshEntity(auto);
        double[] progress = {1}; int[] ticks = {0}, parked = {0}; boolean[] stopping = {false}, finished = {false};
        List<List<Double>> trace = new ArrayList<>();
        Runnable cleanup = () -> {
            if (!auto.isRemoved()) auto.destroyAutomobile(false, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
            for (int cx = minCx; cx <= maxCx; cx++) for (int cz = minCz; cz <= maxCz; cz++) level.setChunkForced(cx, cz, false);
        };
        helper.onEachTick(() -> {
            if (finished[0]) return;
            try {
                ticks[0]++;
                if (ticks[0] == 980) helper.fail("Native corner route incomplete: progress=" + progress[0] + "/" + path.distance()
                        + " position=" + auto.position() + " yaw=" + auto.getYRot() + " speed=" + auto.getHSpeed()
                        + " input=" + auto.input.accelerating + "/" + auto.input.braking + "/" + auto.input.steering);
                helper.assertTrue(!auto.isRemoved(), "Native corner vehicle remains in the world");
                progress[0] = path.project(auto.getX(), auto.getZ(), progress[0]);
                double parking = AutomobilityAdapter.parkingApproach(auto);
                stopping[0] = progress[0] >= path.distance() - parking
                        && auto.distanceToSqr(new Vec3(door.x() + .5, 72, door.z() + .5)) < (parking + 2) * (parking + 2);
                if (stopping[0]) { AutomobilityAdapter.halt(auto); parked[0]++; }
                else {
                    parked[0] = 0;
                    var target = path.sample(progress[0] + 10, 2);
                    AutomobilityAdapter.steer(auto, new Vec3(target.x(), target.y(), target.z()), false);
                }
                if (ticks[0] % 4 == 0) {
                    trace.add(List.of(auto.getX(), auto.getY(), auto.getZ(), (double) auto.getYRot(), (double) auto.getHSpeed()));
                    helper.assertTrue(Math.abs(auto.getY() - 72) < .75, "Native suspension stays on the actual flat corner surface");
                    for (var hitbox : auto.hitboxes) {
                        var box = hitbox.getBoundingBox();
                        for (double x : new double[]{box.minX + .01, box.maxX - .01}) for (double z : new double[]{box.minZ + .01, box.maxZ - .01})
                            helper.assertTrue(plan.surface((int) Math.floor(x), (int) Math.floor(z)).filter(column -> !column.shoulder()).isPresent(),
                                    "The complete native long-frame collision footprint must fit both 13-block corner aprons at " + x + "," + z);
                    }
                }
                if (parked[0] >= 20) {
                    helper.assertTrue(Math.abs(auto.getHSpeed()) < .02 && progress[0] >= path.distance() - AutomobilityAdapter.parkingApproach(auto) - 1,
                            "The actual native vehicle completes both turns and stops at the saved facility approach");
                    var stored = AutomobilityAdapter.capture(auto); var originalFrame = auto.getFrame();
                    var restored = AutomobilityAdapter.restore(level, UUID.randomUUID(), stored, auto.position());
                    helper.assertTrue(restored.getFrame() == originalFrame && restored.getFrontAttachment() instanceof CityAutopilotAttachment,
                            "Complete native serialization preserves the tested frame and the safe city driver type");
                    var report = level.getServer().getServerDirectory().resolve("road-evidence").resolve("native-corner-" + frame.replace(':', '-') + ".json");
                    try {
                        java.nio.file.Files.createDirectories(report.toAbsolutePath().getParent());
                        java.nio.file.Files.writeString(report, new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(Map.of(
                                "frame", frame, "routeDistance", path.distance(), "ticks", ticks[0], "surfaceWidth", 13,
                                "scope", "Actual native physics on the production road kernel and route sampler; disposable handling fixture", "trace", trace)));
                    } catch (java.io.IOException failure) { throw new IllegalStateException(failure); }
                    finished[0] = true; cleanup.run(); helper.succeed();
                }
            } catch (RuntimeException | Error failure) { finished[0] = true; cleanup.run(); throw failure; }
        });
    }

    private static void trial(GameTestHelper helper, int originX, String frame, boolean wide) {
        var level = helper.getLevel(); int z = 800000; int y = 160; int halfWidth = wide ? 6 : 3;
        // Disposable native proof fixture only; production vehicles never force chunks.
        for (int cx = Math.floorDiv(originX - 24, 16); cx <= Math.floorDiv(originX + 116, 16); cx++)
            for (int cz = Math.floorDiv(z - 24, 16); cz <= Math.floorDiv(z + 24, 16); cz++) level.setChunkForced(cx, cz, true);
        for (int x = originX - 8; x <= originX + 100; x++) for (int side = -halfWidth - 1; side <= halfWidth + 1; side++) {
            int halfRise = Math.clamp((x - originX - 12) / 4, 0, 8);
            int floor = y + halfRise / 2;
            for (int yy = y - 2; yy <= y + 9; yy++)
                level.setBlock(new BlockPos(x, yy, z + side), yy <= floor - 1 ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
            level.setBlock(new BlockPos(x, floor, z + side), Blocks.SMOOTH_STONE.defaultBlockState(), 2);
            if (halfRise % 2 != 0) level.setBlock(new BlockPos(x, floor + 1, z + side),
                    Blocks.SMOOTH_STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM), 2);
            if (x >= originX + 55 && x <= originX + 85) {
                level.setBlock(new BlockPos(x, floor + 5, z + side), Blocks.STONE.defaultBlockState(), 2);
                if (Math.abs(side) == halfWidth + 1) for (int yy = floor + 1; yy < floor + 5; yy++)
                    level.setBlock(new BlockPos(x, yy, z + side), Blocks.STONE.defaultBlockState(), 2);
            }
        }
        AutomobileEntity auto = AutomobilityAdapter.create(level, UUID.randomUUID(), frame,
                new Vec3(originX + 1.5, y + 1, z + 0.5), -90, true);
        level.addFreshEntity(auto);
        helper.assertTrue(auto.maxUpStep() >= 0.5f, "The actual selected wheel admits the half-block road step");
        double[] maxY = {auto.getY()}, parkedFrom = {Double.NaN}; int[] testTicks = {0}, parkedTicks = {0};
        boolean[] finished = {false};
        Runnable cleanup = () -> {
            if (!auto.isRemoved()) auto.destroyAutomobile(false, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
            for (int cx = Math.floorDiv(originX - 24, 16); cx <= Math.floorDiv(originX + 116, 16); cx++)
                for (int cz = Math.floorDiv(z - 24, 16); cz <= Math.floorDiv(z + 24, 16); cz++) level.setChunkForced(cx, cz, false);
        };
        helper.onEachTick(() -> {
            if (finished[0]) return;
            try {
            testTicks[0]++;
            if (testTicks[0] == 580) helper.fail("Native motion incomplete: ticks=" + auto.tickCount + " position=" + auto.position() + " speed=" + auto.getHSpeed() + " inputs=" + auto.input.accelerating + "/" + auto.input.braking + "/" + auto.input.steering + " ground=" + auto.automobileOnGround());
            if (auto.isRemoved()) { helper.fail("Native test vehicle vanished before reaching the destination"); return; }
            if (Double.isNaN(parkedFrom[0])) AutomobilityAdapter.steer(auto, new Vec3(originX + 95, y + 5.5, z + 0.5), false);
            else { AutomobilityAdapter.halt(auto); parkedTicks[0]++; }
            maxY[0] = Math.max(maxY[0], auto.getY());
            if (auto.getX() > originX + 90 && Double.isNaN(parkedFrom[0])) parkedFrom[0] = auto.getX();
            if (parkedTicks[0] >= 20) {
                helper.assertTrue(maxY[0] >= y + 4.5, "Native vehicle physically climbed the full graded approach");
                helper.assertTrue(Math.abs(auto.getZ() - (z + 0.5)) < halfWidth, "Vehicle stayed inside the tested clear lane");
                helper.assertTrue(auto.getY() > y + 4 && auto.getY() < y + 7, "Vehicle traversed the actual surface and four-block roof clearance");
                helper.assertTrue(Math.abs(auto.getHSpeed()) < .02 && auto.getX() - parkedFrom[0] < 5,
                        "Actual native brakes stop the arriving vehicle within the reserved parking approach");
                finished[0] = true; cleanup.run();
                helper.succeed();
            }
            } catch (RuntimeException | Error failure) { finished[0] = true; cleanup.run(); throw failure; }
        });
    }
}
