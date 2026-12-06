package com.huntersandgates.test;

import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ChunkLevel;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.DistanceManager;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.Ticket;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Actual native ambient probes against absent, pending FULL, and available terrain. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeSocietyAmbientPresenceGameTests {
    private NativeSocietyAmbientPresenceGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void ambientDryProbeNeverLoadsMissingTerrain(GameTestHelper helper) throws Exception {
        var level = helper.getLevel();
        helper.assertTrue(level.getServer().isSameThread(), "Ambient probes run on the original server thread");
        var center = new ChunkPos(12064, 12064);
        requireUnrequested(helper, center, 2);
        int before = level.getChunkSource().getLoadedChunksCount();
        var position = new BlockPos(center.getMinBlockX() + 8, level.getMaxBuildHeight() - 8,
                center.getMinBlockZ() + 8);
        helper.assertTrue(!dry(level, position), "The native dry predicate refuses unavailable terrain");
        requireUnrequested(helper, center, 2);
        helper.assertTrue(search(level, position.getX(), position.getZ(), 24) == null,
                "The original bounded ambient search cannot manufacture a candidate by loading terrain");
        requireUnrequested(helper, center, 2);
        helper.assertTrue(level.getChunkSource().getLoadedChunksCount() == before,
                "Neither native ambient probe creates chunk holders or loads unavailable columns");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void ambientDrySearchDoesNotWaitForPendingFullChunk(GameTestHelper helper) throws Exception {
        var level = helper.getLevel();
        var source = level.getChunkSource();
        helper.assertTrue(level.getServer().isSameThread(), "Pending probe preparation stays on the server thread");
        var center = new ChunkPos(12080, 12080);
        requireUnrequested(helper, center, 0);
        int nativeFullLevel = ChunkLevel.byStatus(ChunkStatus.FULL);
        helper.assertTrue(nativeFullLevel == 33, "The pinned native FULL request retains its original ticket level");
        var manager = source.chunkMap.getDistanceManager();
        Ticket<?> owned = null;
        boolean requested = false;
        try {
            // The public getChunkFuture pumps server tasks on the server thread.
            // Invoke its actual scheduling half only, then observe the genuine
            // incomplete future without waiting, cancelling, or completing it.
            requested = true;
            var pending = (CompletableFuture<?>) method(ServerChunkCache.class, "getChunkFutureMainThread",
                    int.class, int.class, ChunkStatus.class, boolean.class)
                    .invoke(source, center.x, center.z, ChunkStatus.FULL, true);
            owned = unknownTicket(manager, center, nativeFullLevel);
            var holder = source.chunkMap.getVisibleChunkIfPresent(center.toLong());
            helper.assertTrue(owned != null && !owned.isForceTicks() && holder != null
                            && holder.getTicketLevel() == nativeFullLevel
                            && method(ChunkMap.class, "getUpdatingChunkIfPresent", long.class)
                                    .invoke(source.chunkMap, center.toLong()) == holder
                            && source.hasChunk(center.x, center.z)
                            && source.getChunkNow(center.x, center.z) == null && !pending.isDone(),
                    "Fixture owns one real UNKNOWN ticket with a pending native FULL holder");
            int before = source.getLoadedChunksCount();
            helper.assertTrue(search(level, center.getMinBlockX() + 8, center.getMinBlockZ() + 8, 0) == null,
                    "Ambient height sampling refuses a pending FULL column instead of joining its future");
            helper.assertTrue(!pending.isDone() && source.getChunkNow(center.x, center.z) == null
                            && source.chunkMap.getVisibleChunkIfPresent(center.toLong()) == holder
                            && source.getLoadedChunksCount() == before,
                    "The native probe neither pumps the pending request nor adds terrain requests");
        } finally {
            if (requested) {
                var current = unknownTicket(manager, center, nativeFullLevel);
                // No ticket existed before this one native request. If a later
                // caller replaced the captured object, leave that caller's ticket.
                if (current != null && (owned == null || current == owned))
                    manager.removeTicket(TicketType.UNKNOWN, center, nativeFullLevel, center);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void ambientDryPredicatesKeepLoadedTerrainRules(GameTestHelper helper) throws Exception {
        var level = helper.getLevel();
        helper.assertTrue(level.getServer().isSameThread(), "Loaded predicate controls run on the server thread");
        var anchor = helper.absolutePos(BlockPos.ZERO);
        var position = new BlockPos((anchor.getX() & ~15) + 8, level.getMaxBuildHeight() - 2,
                (anchor.getZ() & ~15) + 8);
        var chunk = level.getChunk(position.getX() >> 4, position.getZ() >> 4);
        var floor = position.below();
        var head = position.above();
        var originalFloor = chunk.getBlockState(floor);
        var originalFeet = chunk.getBlockState(position);
        var originalHead = chunk.getBlockState(head);
        try {
            chunk.setBlockState(floor, Blocks.STONE.defaultBlockState(), false);
            chunk.setBlockState(position, Blocks.AIR.defaultBlockState(), false);
            chunk.setBlockState(head, Blocks.AIR.defaultBlockState(), false);
            int before = level.getChunkSource().getLoadedChunksCount();
            helper.assertTrue(dry(level, position), "Native dry ground accepts loaded stone support and two air blocks");
            helper.assertTrue(position.equals(search(level, position.getX(), position.getZ(), 0)),
                    "The native heightmap and original first-candidate search retain the available ground");
            chunk.setBlockState(position, Blocks.WATER.defaultBlockState(), false);
            helper.assertTrue(!dry(level, position), "Native ambient feet-fluid rejection is preserved");
            chunk.setBlockState(position, Blocks.AIR.defaultBlockState(), false);
            chunk.setBlockState(head, Blocks.WATER.defaultBlockState(), false);
            helper.assertTrue(!dry(level, position), "Native ambient head-fluid rejection is preserved");
            chunk.setBlockState(head, Blocks.AIR.defaultBlockState(), false);
            chunk.setBlockState(floor, Blocks.WATER.defaultBlockState(), false);
            helper.assertTrue(!dry(level, position), "Native ambient support-fluid rejection is preserved");
            chunk.setBlockState(floor, Blocks.AIR.defaultBlockState(), false);
            helper.assertTrue(!dry(level, position), "Native ambient missing-support rejection is preserved");
            chunk.setBlockState(floor, Blocks.STONE.defaultBlockState(), false);
            chunk.setBlockState(position, Blocks.STONE.defaultBlockState(), false);
            helper.assertTrue(!dry(level, position), "Native ambient feet-collision rejection is preserved");
            chunk.setBlockState(position, Blocks.AIR.defaultBlockState(), false);
            chunk.setBlockState(head, Blocks.STONE.defaultBlockState(), false);
            helper.assertTrue(!dry(level, position), "Native ambient head-collision rejection is preserved");
            helper.assertTrue(level.getChunkSource().getLoadedChunksCount() == before,
                    "Available native predicate controls require no other chunk holders");
        } finally {
            chunk.setBlockState(head, originalHead, false);
            chunk.setBlockState(position, originalFeet, false);
            chunk.setBlockState(floor, originalFloor, false);
        }
        helper.succeed();
    }

    private static boolean dry(ServerLevel level, BlockPos position) throws ReflectiveOperationException {
        return (Boolean) method(HunterPresenceManager.class, "isDryHunterSpawn", ServerLevel.class, BlockPos.class)
                .invoke(null, level, position);
    }

    private static BlockPos search(ServerLevel level, int x, int z, int radius) throws ReflectiveOperationException {
        return (BlockPos) method(HunterPresenceManager.class, "findDryHunterSpawn", ServerLevel.class,
                int.class, int.class, Random.class, int.class).invoke(null, level, x, z, new Random(316), radius);
    }

    private static void requireUnrequested(GameTestHelper helper, ChunkPos center, int radius) throws Exception {
        var source = helper.getLevel().getChunkSource();
        var tickets = (Map<?, ?>) field(DistanceManager.class, "tickets").get(source.chunkMap.getDistanceManager());
        var updating = method(ChunkMap.class, "getUpdatingChunkIfPresent", long.class);
        for (int dx = -radius; dx <= radius; dx++) for (int dz = -radius; dz <= radius; dz++) {
            var position = new ChunkPos(center.x + dx, center.z + dz);
            Object existing = tickets.get(position.toLong()); // Never getTickets(), which creates a set.
            helper.assertTrue(source.getChunkNow(position.x, position.z) == null
                            && source.chunkMap.getVisibleChunkIfPresent(position.toLong()) == null
                            && updating.invoke(source.chunkMap, position.toLong()) == null
                            && (existing == null || existing instanceof Collection<?> values && values.isEmpty()),
                    "Fixture column must have no loaded data, visible/updating holder, or preexisting ticket: " + position);
        }
    }

    private static Ticket<?> unknownTicket(DistanceManager manager, ChunkPos position, int level)
            throws ReflectiveOperationException {
        var tickets = (Map<?, ?>) field(DistanceManager.class, "tickets").get(manager);
        Object existing = tickets.get(position.toLong());
        var key = field(Ticket.class, "key");
        Ticket<?> found = null;
        int scanned = 0;
        if (existing instanceof Iterable<?> values) for (Object value : values) {
            if (++scanned > 8) throw new IllegalStateException("Unexpected fixture ticket population");
            if (value instanceof Ticket<?> ticket && ticket.getType() == TicketType.UNKNOWN
                    && ticket.getTicketLevel() == level && position.equals(key.get(ticket))) {
                if (found != null) throw new IllegalStateException("Duplicate fixture UNKNOWN ticket");
                found = ticket;
            }
        }
        return found;
    }

    private static Method method(Class<?> owner, String name, Class<?>... parameters) throws ReflectiveOperationException {
        var method = owner.getDeclaredMethod(name, parameters);
        method.setAccessible(true);
        return method;
    }

    private static Field field(Class<?> owner, String name) throws ReflectiveOperationException {
        var field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }
}
