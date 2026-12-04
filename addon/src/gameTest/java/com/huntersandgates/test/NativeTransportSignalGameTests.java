package com.huntersandgates.test;

import com.huntersandgates.transport.roads.RoadConstruction;
import com.huntersandgates.transport.roads.RoadFurnitureGeneration;
import com.huntersandgates.transport.roads.RoadFurnitureServer;
import com.huntersandgates.transport.vehicle.AutomobilityAdapter;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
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
        signalJourney(helper, 0);
    }

    @GameTest(template="empty",timeoutTicks=1600,batch="huntersgates_native_transport_signal_bystander")
    public static void nativeBusClearsGreenWithAnUnrelatedRoadBystanderOutsideItsBodyPath(GameTestHelper helper)throws Exception {
        signalJourney(helper, 1);
    }

    @GameTest(template="empty",timeoutTicks=1600,batch="huntersgates_native_transport_signal_marked_walk")
    public static void nativeBusStillYieldsToActualMarkedCrosswalkOutsideItsBodyLane(GameTestHelper helper)throws Exception {
        signalJourney(helper, 2);
    }

    @GameTest(template="empty",timeoutTicks=1600,batch="huntersgates_native_transport_living_sweep")
    public static void nativeAutopilotPreservesALivingBodyWithoutSignalAssistance(GameTestHelper helper)throws Exception {
        signalJourney(helper, 3);
    }

    private static void signalJourney(GameTestHelper helper, int scenario)throws Exception {
        var level = helper.getLevel(); var f = RoadFurnitureGameTests.fixture(23, 801280 + scenario * 10000, 800000);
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
        // Publish only this component's immutable test registry. Activating the
        // whole modern world would wrongly enlist unrelated queued neighbor
        // FEATURES tasks in a generation checkpoint this fixture does not own.
        RoadFurnitureServer.initialize(level, f.road(), f.furniture());
        for (int x = minX; x <= maxX; x++) for (int z = minZ; z <= maxZ; z++) RoadFurnitureServer.loadedChunk(level, x, z);
        var auto = AutomobilityAdapter.create(level, UUID.randomUUID(), "huntersgates:city_bus",
                new Vec3(junction.x() - 30 + .5, 72, junction.z() + .5), -90, true); level.addFreshEntity(auto);
        var pedestrian = EntityType.COW.create(level); if (pedestrian == null) throw new AssertionError("Native cow type is unavailable");
        pedestrian.setPos(junction.x() + (scenario == 2 ? -9.5 : .5), 72, junction.z() + (scenario == 2 ? 4.5 : .5));
        if (scenario == 2) helper.assertTrue(level.getBlockState(pedestrian.blockPosition().below()).is(Blocks.WHITE_CONCRETE),
                "The off-lane pedestrian stands on the actual generated crosswalk stripe");
        pedestrian.setNoAi(true); level.addFreshEntity(pedestrian);
        var bystander = scenario == 0 ? null : EntityType.COW.create(level);
        if (scenario != 0 && bystander == null) throw new AssertionError("Native bystander type is unavailable");
        if (bystander != null) {
            bystander.setPos(junction.x() + .5, 72, junction.z() + 6.5); bystander.setNoAi(true); level.addFreshEntity(bystander);
            helper.assertTrue(f.road().surface(bystander.getBlockX(), bystander.getBlockZ()).filter(c -> !c.shoulder()).isPresent()
                            && !level.getBlockState(bystander.blockPosition().below()).is(Blocks.WHITE_CONCRETE),
                    "The stationary negative control occupies another road arm, outside the marked crossing and native bus lane");
        }
        float bystanderHealth = bystander == null ? 0 : bystander.getHealth();
        float pedestrianHealth = pedestrian.getHealth();
        int[] protectedStopTicks = {0};
        boolean[] legacyFalseHold = {false};
        boolean[] started = {false}, redStopped = {false}, finished = {false}; int[] ticks = {0}, drivingTicks = {0}, greenYield = {0};
        Vec3 destination = new Vec3(junction.x() + 32 + .5, 72, junction.z() + .5);
        Runnable cleanup = () -> {
            if (!auto.isRemoved()) auto.destroyAutomobile(false, Entity.RemovalReason.DISCARDED);
            if (!pedestrian.isRemoved()) pedestrian.discard();
            if (bystander != null && !bystander.isRemoved()) bystander.discard(); RoadFurnitureServer.clear(level);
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
                if (scenario == 3) {
                    // Exercise real engine/driver body protection independently
                    // of any traffic-light hold. No position or HP is restored.
                    AutomobilityAdapter.steer(auto, destination, false);
                    if (!pedestrian.isRemoved()) {
                        helper.assertTrue(pedestrian.getHealth() == pedestrianHealth
                                        && auto.hitboxes.stream().filter(h -> !h.isRemoved()).noneMatch(h -> h.getBoundingBox().intersects(pedestrian.getBoundingBox().inflate(.12))),
                                "Native living-body pre-contact protection: health=" + pedestrian.getHealth() + "/" + pedestrianHealth
                                        + " bus=" + auto.position() + " speed=" + auto.getHSpeed() + " person=" + pedestrian.position()
                                        + " bodies=" + auto.hitboxes.stream().filter(h -> !h.isRemoved()).map(Entity::getBoundingBox).toList());
                        if (drivingTicks[0] > 40 && auto.getX() > junction.x() - 20 && auto.getX() < pedestrian.getX() - 2 && Math.abs(auto.getHSpeed()) < .02) {
                            var driver=(com.huntersandgates.transport.vehicle.CityAutopilotAttachment)auto.getFrontAttachment();
                            var obstruction=driver.livingObstruction();
                            helper.assertTrue(obstruction!=null&&obstruction.entity().equals(pedestrian.getUUID())
                                            &&obstruction.type().equals("minecraft:cow")
                                            &&obstruction.position().distanceToSqr(pedestrian.position())<1e-12
                                            &&obstruction.bounds().equals(pedestrian.getBoundingBox())
                                            &&level.getGameTime()-obstruction.gameTick()>=0
                                            &&level.getGameTime()-obstruction.gameTick()<=2,
                                    "The living-brake observation identifies the actual current obstruction, not the unrelated bystander or an earlier entity");
                            helper.assertTrue(obstruction.nativeBody().expandTowards(obstruction.sweepMovement()).intersects(obstruction.bounds())
                                            &&!auto.input.accelerating,
                                    "The recorded native body and original braking sweep support the real protected stop");
                            if (++protectedStopTicks[0] >= 20) pedestrian.discard();
                        } else protectedStopTicks[0] = 0;
                    }
                    if (auto.getX() > junction.x() + 20) {
                        helper.assertTrue(protectedStopTicks[0] >= 20 && pedestrian.isRemoved() && bystander != null
                                        && bystander.isAlive() && bystander.getHealth() == bystanderHealth,
                                "Native living-body safety permits ordinary progress after actual clearance without harming the unrelated bystander");
                        helper.assertTrue(((com.huntersandgates.transport.vehicle.CityAutopilotAttachment)auto.getFrontAttachment()).livingObstruction()==null,
                                "The next native input decision clears the old obstruction after its actual removal");
                        finished[0] = true; cleanup.run(); helper.succeed(); return;
                    }
                    if (ticks[0] >= 1550) helper.fail("Native living-body clearance did not settle: stopped=" + protectedStopTicks[0] + " body=" + auto.position()
                            + " speed=" + auto.getHSpeed() + " person=" + pedestrian.position() + " removed=" + pedestrian.isRemoved()
                            + " driver=" + (auto.getFrontAttachment() instanceof com.huntersandgates.transport.vehicle.CityAutopilotAttachment driver ? driver.stopReason() : "missing"));
                    return;
                }
                boolean blocked = scenario == 0
                        ? RoadFurnitureServer.shouldStop(level, auto.position(), destination, auto.getLookAngle())
                        : RoadFurnitureServer.shouldStop(level, auto.position(), destination, auto.getLookAngle(),
                                auto.hitboxes.stream().filter(h -> !h.isRemoved()).map(Entity::getBoundingBox).toList());
                if (scenario != 0 && pedestrian.isRemoved() && !blocked && RoadFurnitureServer.signalAllows(level.getGameTime(), true)) {
                    boolean legacy = RoadFurnitureServer.shouldStop(level, auto.position(), destination, auto.getLookAngle());
                    if (legacy) {
                        helper.assertTrue(RoadFurnitureServer.shouldStop(level, auto.position(), destination, auto.getLookAngle(), java.util.List.of())
                                        && RoadFurnitureServer.shouldStop(level, auto.position(), destination, auto.getLookAngle(),
                                                auto.hitboxes.stream().filter(h -> !h.isRemoved()).map(h -> h.getBoundingBox().move(1000, 0, 0)).toList()),
                                "Missing or stale native body geometry retains the conservative pedestrian hold");
                    }
                    legacyFalseHold[0] |= legacy;
                }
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
                    if (scenario != 0) helper.assertTrue(legacyFalseHold[0] && bystander != null && bystander.isAlive()
                                    && bystander.getHealth() == bystanderHealth,
                            "The same-world original broad query falsely holds green while the real bus safely passes the unrelated living bystander");
                    finished[0] = true; cleanup.run(); helper.succeed();
                }
                if (ticks[0] >= 1550) helper.fail("Native crossing incomplete: phase=" + phase + " position=" + auto.position()
                        + " speed=" + auto.getHSpeed() + " redStop=" + redStopped[0] + " greenYield=" + greenYield[0] + " head=" + physicalHead);
            } catch (RuntimeException | Error failure) { finished[0] = true; cleanup.run(); throw failure; }
        });
    }
}
