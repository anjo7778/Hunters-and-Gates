package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.transport.roads.RoadConstruction;
import com.huntersandgates.transport.roads.RoadFurnitureGeneration;
import com.huntersandgates.transport.roads.RoadFurnitureServer;
import com.huntersandgates.transport.vehicle.AutomobilityAdapter;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Real native bus physics, live physical heads and an actual pedestrian entity. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeTransportSignalGameTests {
    @GameTest(template = "empty", timeoutTicks = 1600, batch = "huntersgates_native_transport_signals")
    public static void actualBusStopsAtRedYieldsToACrossingPedestrianAndMovesOnlyAfterPhysicalGreen(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var f = RoadFurnitureGameTests.fixture(23, 801280, 800000);
        var junction = f.graph().snapshot().anchors().getFirst().anchors().junction().point();
        var signal = f.furniture().signals().stream().filter(s -> s.junction().equals(junction)).findFirst().orElseThrow();
        var west = signal.heads().stream().filter(h -> h.approach() == Direction.WEST).findFirst().orElseThrow();
        int minX = (junction.x() - 48) >> 4, maxX = (junction.x() + 48) >> 4, minZ = (junction.z() - 48) >> 4, maxZ = (junction.z() + 48) >> 4;
        for (int x = minX; x <= maxX; x++) for (int z = minZ; z <= maxZ; z++) {
            level.setChunkForced(x, z, true); var proto = RoadFurnitureGameTests.chunk(level, new ChunkPos(x, z));
            RoadConstruction.build(proto, f.road()); RoadFurnitureGeneration.build(proto, f.road(), f.furniture(), level.registryAccess());
            for (int xx = x * 16; xx < x * 16 + 16; xx++) for (int zz = z * 16; zz < z * 16 + 16; zz++) if (f.road().surface(xx, zz).isPresent())
                for (int y = 70; y <= 80; y++) { var position = new BlockPos(xx, y, zz); level.setBlock(position, proto.getBlockState(position), 2); }
            for (var sign : f.furniture().signs(x, z)) {
                var position = new BlockPos(sign.point().x(), sign.y(), sign.point().z());
                if (proto.getBlockEntity(position) instanceof SignBlockEntity source && level.getBlockEntity(position) instanceof SignBlockEntity live) {
                    live.setText(source.getText(true), true); live.setText(source.getText(false), false); live.setWaxed(true); live.setChanged();
                }
            }
        }
        var field = ModernWorldServer.class.getDeclaredField("ACTIVE"); field.setAccessible(true);
        @SuppressWarnings("unchecked") Map<ServerLevel, Boolean> active = (Map<ServerLevel, Boolean>) field.get(null);
        Boolean previous = active.put(level, true);
        RoadFurnitureServer.initialize(level, f.road(), f.furniture());
        for (int x = minX; x <= maxX; x++) for (int z = minZ; z <= maxZ; z++) RoadFurnitureServer.loadedChunk(level, x, z);
        var auto = AutomobilityAdapter.create(level, UUID.randomUUID(), "huntersgates:city_bus",
                new Vec3(junction.x() - 30 + .5, 72, junction.z() + .5), -90, true); level.addFreshEntity(auto);
        var pedestrian = EntityType.COW.create(level); if (pedestrian == null) throw new AssertionError("Native cow type is unavailable");
        pedestrian.setPos(junction.x() + .5, 72, junction.z() + .5); pedestrian.setNoAi(true); level.addFreshEntity(pedestrian);
        boolean[] started = {false}, redStopped = {false}, finished = {false}; int[] ticks = {0}, drivingTicks = {0}, greenYield = {0};
        Vec3 destination = new Vec3(junction.x() + 32 + .5, 72, junction.z() + .5);
        Runnable cleanup = () -> {
            if (!auto.isRemoved()) auto.destroyAutomobile(false, Entity.RemovalReason.DISCARDED);
            if (!pedestrian.isRemoved()) pedestrian.discard(); RoadFurnitureServer.clear(level);
            if (previous == null) active.remove(level); else active.put(level, previous);
            for (int x = minX; x <= maxX; x++) for (int z = minZ; z <= maxZ; z++) level.setChunkForced(x, z, false);
        };
        helper.onEachTick(() -> {
            if (finished[0]) return;
            try {
                ticks[0]++;
                long phase = Math.floorMod(level.getGameTime(), RoadFurnitureServer.CYCLE_TICKS);
                if (!started[0]) {
                    AutomobilityAdapter.halt(auto);
                    if (phase >= 180 && phase <= 520) started[0] = true;
                    else return;
                }
                drivingTicks[0]++;
                boolean blocked = RoadFurnitureServer.shouldStop(level, auto.position(), destination, auto.getLookAngle());
                if (blocked) AutomobilityAdapter.halt(auto); else AutomobilityAdapter.steer(auto, destination, false);
                if (drivingTicks[0] > 30 && !RoadFurnitureServer.signalAllows(level.getGameTime(), true)
                        && Math.abs(auto.getHSpeed()) < .02 && auto.getX() < junction.x() - 12) redStopped[0] = true;
                var physicalHead = level.getBlockState(new BlockPos(west.point().x(), west.groundY() + 4, west.point().z()));
                if (redStopped[0] && !pedestrian.isRemoved() && RoadFurnitureServer.signalAllows(level.getGameTime(), true) && physicalHead.is(Blocks.LIME_STAINED_GLASS)) {
                    helper.assertTrue(blocked && auto.getX() < junction.x() - 12 && Math.abs(auto.getHSpeed()) < .02,
                            "An actual living pedestrian keeps the native bus stopped even when its physical signal is green");
                    if (++greenYield[0] == 20) pedestrian.discard();
                }
                helper.assertTrue(auto.getY() > 71.5 && auto.getY() < 73, "The controlled bus stays on its real generated road surface");
                if (auto.getX() > junction.x() + 20) {
                    helper.assertTrue(redStopped[0] && greenYield[0] >= 20 && pedestrian.isRemoved(),
                            "The native bus stops at real red, yields to the pedestrian, then physically drives through the cleared crossing");
                    finished[0] = true; cleanup.run(); helper.succeed();
                }
                if (ticks[0] >= 1550) helper.fail("Native crossing incomplete: phase=" + phase + " position=" + auto.position()
                        + " speed=" + auto.getHSpeed() + " redStop=" + redStopped[0] + " greenYield=" + greenYield[0] + " head=" + physicalHead);
            } catch (RuntimeException | Error failure) { finished[0] = true; cleanup.run(); throw failure; }
        });
    }
}
