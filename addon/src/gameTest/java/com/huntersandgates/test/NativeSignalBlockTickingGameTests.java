package com.huntersandgates.test;

import com.huntersandgates.transport.roads.RoadConstruction;
import com.huntersandgates.transport.roads.RoadConstructionPlan;
import com.huntersandgates.transport.roads.RoadFurnitureGeneration;
import com.huntersandgates.transport.roads.RoadFurnitureServer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Genuine native FULL, BLOCK_TICKING and ENTITY_TICKING phases. Test tickets
 * belong only to this remote disposable chunk; no native actor is manually ticked. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSignalBlockTickingGameTests {
    private static final TicketType<ChunkPos> FULL = TicketType.create(
            "huntersgates_signal_three_state_full", Comparator.comparingLong(ChunkPos::toLong));
    private static final TicketType<ChunkPos> BLOCK = TicketType.create(
            "huntersgates_signal_three_state_block", Comparator.comparingLong(ChunkPos::toLong));

    @GameTest(template="empty", batch="huntersgates_signal_three_states", timeoutTicks=6000)
    @SuppressWarnings("unchecked")
    public static void actualSignalHeadsRespectFullBlockAndEntityTickingWithoutMovingTheClock(GameTestHelper helper) throws Exception {
        var level = helper.getLevel();
        var f = RoadFurnitureGameTests.fixture(23, 1_701_280, 1_700_000);
        var head = f.furniture().signals().getFirst().heads().getFirst();
        var vehicle = new BlockPos(head.point().x(), head.groundY() + 4, head.point().z());
        var pedestrian = vehicle.below();
        var position = new ChunkPos(vehicle);
        var field = RoadFurnitureServer.class.getDeclaredField("ACTIVE");
        field.setAccessible(true);
        var active = (Map<ServerLevel, Object>) field.get(null);
        var previous = active.get(level);
        boolean[] finished = {false}, cleaned = {false};
        int[] phase = {0}, age = {0}, phaseTicks = {0}, markerTicks = {0};
        long[] lastClock = {Long.MIN_VALUE};
        boolean[] green = {false}, walk = {false};
        Entity[] marker = {null};
        String[] coldHash = {null};
        helper.assertTrue(!level.getForcedChunks().contains(position.toLong()),
                "The three-state signal fixture starts outside existing forced simulation");
        Runnable cleanup = () -> {
            if (cleaned[0]) return;
            cleaned[0] = true;
            if (marker[0] != null && !marker[0].isRemoved()) marker[0].discard();
            RoadFurnitureServer.clear(level);
            if (previous != null) active.put(level, previous);
            level.setChunkForced(position.x, position.z, false);
            level.getChunkSource().removeRegionTicket(BLOCK, position, 1, position);
            level.getChunkSource().removeRegionTicket(FULL, position, 0, position);
        };
        try {
            // Native region radius zero requests FULL (33), not block/entity simulation.
            level.getChunkSource().addRegionTicket(FULL, position, 0, position);
            level.getChunk(position.x, position.z);
            var generated = RoadFurnitureGameTests.chunk(level, position);
            RoadConstruction.build(generated, f.road());
            RoadFurnitureGeneration.build(generated, f.road(), f.furniture(), level.registryAccess());
            for (int x = position.getMinBlockX(); x <= position.getMaxBlockX(); x++) {
                for (int z = position.getMinBlockZ(); z <= position.getMaxBlockZ(); z++) {
                    var column = f.road().surface(x, z);
                    if (column.isEmpty()) continue;
                    for (int y = column.get().floorY() - 1;
                            y <= column.get().floorY() + RoadConstructionPlan.CLEARANCE + 2; y++) {
                        var at = new BlockPos(x, y, z);
                        level.setBlock(at, generated.getBlockState(at), 2);
                    }
                }
            }
            RoadFurnitureServer.initialize(level, f.road(), f.furniture());
            RoadFurnitureServer.loadedChunk(level, position.x, position.z);
            helper.assertTrue(!level.getChunkSource().isPositionTicking(position.toLong())
                            && !level.isPositionEntityTicking(vehicle),
                    "Native FULL-only access activates neither block nor entity ticks");
            coldHash[0] = blockDigest(level.getChunkSource().getChunkNow(position.x, position.z));
        } catch (RuntimeException | Error failure) {
            cleanup.run();
            throw failure;
        }
        helper.onEachTick(() -> {
            if (finished[0]) return;
            try {
                if (++age[0] >= 5900) helper.fail("Native signal three-state readiness exceeded its bounded fixture clock");
                helper.assertTrue(lastClock[0] == Long.MIN_VALUE || level.getGameTime() == lastClock[0] + 1,
                        "Every observation follows one original native world tick without clock changes");
                lastClock[0] = level.getGameTime();
                var chunk = level.getChunkSource().getChunkNow(position.x, position.z);
                helper.assertTrue(chunk != null, "The fixture's own original FULL ticket retains its loaded chunk");
                if (phase[0] == 0) {
                    helper.assertTrue(!level.getChunkSource().isPositionTicking(position.toLong())
                                    && !level.isPositionEntityTicking(vehicle),
                            "Cold generation-only FULL access remains outside block and entity simulation");
                    RoadFurnitureServer.tick(level);
                    helper.assertTrue(chunk.getBlockState(vehicle).is(Blocks.RED_STAINED_GLASS)
                                    && chunk.getBlockState(pedestrian).is(Blocks.BLACK_STAINED_GLASS),
                            "The original cold physical signal heads remain red and black through a complete cycle");
                    if (++phaseTicks[0] > RoadFurnitureServer.CYCLE_TICKS) {
                        var holder = level.getChunkSource().chunkMap.getVisibleChunkIfPresent(position.toLong());
                        helper.assertTrue(holder != null && holder.getTicketLevel() == 33
                                        && holder.getFullStatus() == FullChunkStatus.FULL
                                        && holder.getFullChunkFuture().getNow(ChunkHolder.UNLOADED_LEVEL_CHUNK).isSuccess()
                                        && !holder.getTickingChunkFuture().getNow(ChunkHolder.UNLOADED_LEVEL_CHUNK).isSuccess()
                                        && !holder.getEntityTickingChunkFuture().getNow(ChunkHolder.UNLOADED_LEVEL_CHUNK).isSuccess()
                                        && level.areEntitiesLoaded(position.toLong()),
                                "The cold phase has a completed native FULL-only holder and loaded entities, without simulation readiness");
                        helper.assertTrue(coldHash[0].equals(blockDigest(chunk)),
                                "Every actual block in the cold FULL chunk retains its original full-height hash");
                        com.mojang.logging.LogUtils.getLogger().info(
                                "HG_SIGNAL_THREE_STATE_FULL ticks={} chunk={} holder_level=33 holder_status=FULL full_future=success entities_loaded=true block_ticking=false entity_ticking=false block_sha256={}",
                                phaseTicks[0], position, coldHash[0]);
                        // Radius one is the native BLOCK_TICKING level (32), not ENTITY_TICKING (31).
                        level.getChunkSource().addRegionTicket(BLOCK, position, 1, position);
                        phase[0] = 1;
                        phaseTicks[0] = 0;
                    }
                    return;
                }
                if (phase[0] == 1) {
                    if (!level.areEntitiesLoaded(position.toLong())
                            || !level.getChunkSource().isPositionTicking(position.toLong())) return;
                    var holder = level.getChunkSource().chunkMap.getVisibleChunkIfPresent(position.toLong());
                    helper.assertTrue(holder != null && holder.getTicketLevel() == 32
                                    && holder.getFullStatus() == FullChunkStatus.BLOCK_TICKING
                                    && holder.getTickingChunkFuture().getNow(ChunkHolder.UNLOADED_LEVEL_CHUNK).isSuccess()
                                    && !holder.getEntityTickingChunkFuture().getNow(ChunkHolder.UNLOADED_LEVEL_CHUNK).isSuccess()
                                    && !level.isPositionEntityTicking(vehicle),
                            "The intermediate phase is a genuine completed native block-only holder");
                    marker[0] = EntityType.ARMOR_STAND.create(level);
                    helper.assertTrue(marker[0] != null, "The native marker entity type is available");
                    marker[0].setPos(vehicle.getX() + .5, vehicle.getY() + 3, vehicle.getZ() + .5);
                    marker[0].setNoGravity(true);
                    helper.assertTrue(level.addFreshEntity(marker[0]), "The real native marker is added to this block-only chunk");
                    markerTicks[0] = marker[0].tickCount;
                    com.mojang.logging.LogUtils.getLogger().info(
                            "HG_SIGNAL_THREE_STATE_BLOCK_READY game_tick={} chunk={} holder_level={} holder_status={} block_future=success entity_future_not_success=true entities_loaded=true marker_ticks={}",
                            level.getGameTime(), position, holder.getTicketLevel(), holder.getFullStatus(), markerTicks[0]);
                    phase[0] = 2;
                }
                if (phase[0] == 2) {
                    helper.assertTrue(level.areEntitiesLoaded(position.toLong())
                                    && level.getChunkSource().isPositionTicking(position.toLong())
                                    && !level.isPositionEntityTicking(vehicle),
                            "Block-only readiness persists without granting native entity simulation");
                    helper.assertTrue(level.getEntity(marker[0].getUUID()) == marker[0]
                                    && marker[0].tickCount == markerTicks[0],
                            "The exact tracked native marker has not been manually or ordinarily entity-ticked");
                    RoadFurnitureServer.tick(level);
                    boolean allowVehicle = RoadFurnitureServer.signalAllows(level.getGameTime(), head.eastWest());
                    boolean allowWalk = RoadFurnitureServer.walkAllows(level.getGameTime());
                    helper.assertTrue(chunk.getBlockState(vehicle).is(allowVehicle ? Blocks.LIME_STAINED_GLASS : Blocks.RED_STAINED_GLASS)
                                    && chunk.getBlockState(pedestrian).is(allowWalk ? Blocks.WHITE_STAINED_GLASS : Blocks.BLACK_STAINED_GLASS),
                            "Block-ticking physical heads follow the unchanged native phase while entity ticking is unavailable"
                                    + " (game_tick=" + level.getGameTime() + ", east_west=" + head.eastWest()
                                    + ", expected_vehicle_green=" + allowVehicle + ", expected_walk=" + allowWalk
                                    + ", vehicle=" + chunk.getBlockState(vehicle) + ", pedestrian=" + chunk.getBlockState(pedestrian) + ")");
                    green[0] |= allowVehicle;
                    walk[0] |= allowWalk;
                    if (++phaseTicks[0] > RoadFurnitureServer.CYCLE_TICKS) {
                        helper.assertTrue(green[0] && walk[0], "The intermediate block-only phase completes original green and WALK windows");
                        com.mojang.logging.LogUtils.getLogger().info(
                                "HG_SIGNAL_THREE_STATE_BLOCK ticks={} chunk={} marker_ticks={} entity_ticking=false",
                                phaseTicks[0], position, marker[0].tickCount);
                        level.setChunkForced(position.x, position.z, true);
                        phase[0] = 3;
                        phaseTicks[0] = 0;
                        green[0] = walk[0] = false;
                    }
                    return;
                }
                if (phase[0] == 3) {
                    if (!level.areEntitiesLoaded(position.toLong()) || !level.isPositionEntityTicking(vehicle)) return;
                    var holder = level.getChunkSource().chunkMap.getVisibleChunkIfPresent(position.toLong());
                    helper.assertTrue(holder != null && holder.getTicketLevel() == 31
                                    && holder.getFullStatus() == FullChunkStatus.ENTITY_TICKING
                                    && holder.getEntityTickingChunkFuture().getNow(ChunkHolder.UNLOADED_LEVEL_CHUNK).isSuccess(),
                            "The final phase uses actual native entity-ticking completion");
                    markerTicks[0] = marker[0].tickCount;
                    phase[0] = 4;
                }
                helper.assertTrue(level.isPositionEntityTicking(vehicle)
                                && level.getChunkSource().isPositionTicking(position.toLong()),
                        "The final ordinary native entity and block readiness remain active");
                RoadFurnitureServer.tick(level);
                boolean allowVehicle = RoadFurnitureServer.signalAllows(level.getGameTime(), head.eastWest());
                boolean allowWalk = RoadFurnitureServer.walkAllows(level.getGameTime());
                helper.assertTrue(chunk.getBlockState(vehicle).is(allowVehicle ? Blocks.LIME_STAINED_GLASS : Blocks.RED_STAINED_GLASS)
                                && chunk.getBlockState(pedestrian).is(allowWalk ? Blocks.WHITE_STAINED_GLASS : Blocks.BLACK_STAINED_GLASS),
                        "Entity-ticking signal behavior preserves the original physical phases");
                green[0] |= allowVehicle;
                walk[0] |= allowWalk;
                if (++phaseTicks[0] > RoadFurnitureServer.CYCLE_TICKS) {
                    helper.assertTrue(green[0] && walk[0] && marker[0].tickCount >= markerTicks[0] + RoadFurnitureServer.CYCLE_TICKS,
                            "The same native marker now ticks ordinarily while both original signal phases complete");
                    com.mojang.logging.LogUtils.getLogger().info(
                            "HG_SIGNAL_THREE_STATE_ENTITY ticks={} chunk={} marker_ticks_delta={}",
                            phaseTicks[0], position, marker[0].tickCount - markerTicks[0]);
                    finished[0] = true;
                    cleanup.run();
                    helper.succeed();
                }
            } catch (RuntimeException | Error failure) {
                finished[0] = true;
                cleanup.run();
                throw failure;
            }
        });
    }

    private static String blockDigest(LevelChunk chunk) {
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            var encodings = new HashMap<BlockState, byte[]>();
            var at = new BlockPos.MutableBlockPos();
            for (int y = chunk.getMinBuildHeight(); y < chunk.getMaxBuildHeight(); y++) {
                for (int z = chunk.getPos().getMinBlockZ(); z <= chunk.getPos().getMaxBlockZ(); z++) {
                    for (int x = chunk.getPos().getMinBlockX(); x <= chunk.getPos().getMaxBlockX(); x++) {
                        var state = chunk.getBlockState(at.set(x, y, z));
                        digest.update(encodings.computeIfAbsent(state, value -> (value + "\n").getBytes(StandardCharsets.UTF_8)));
                    }
                }
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (java.security.NoSuchAlgorithmException impossible) {
            throw new AssertionError(impossible);
        }
    }
}
