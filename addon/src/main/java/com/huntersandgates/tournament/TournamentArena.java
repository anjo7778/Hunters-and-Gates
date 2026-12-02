package com.huntersandgates.tournament;

import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A surveyed, loaded-world sports venue. Construction never replaces buildings or loads remote chunks. */
public final class TournamentArena {
    public static final int RING_RADIUS = 8;
    private static final Set<Block> GROUND = Set.of(Blocks.GRASS_BLOCK, Blocks.DIRT, Blocks.COARSE_DIRT,
            Blocks.ROOTED_DIRT, Blocks.PODZOL, Blocks.MYCELIUM, Blocks.STONE, Blocks.GRANITE,
            Blocks.DIORITE, Blocks.ANDESITE, Blocks.SAND, Blocks.RED_SAND, Blocks.SANDSTONE,
            Blocks.GRAVEL, Blocks.CLAY, Blocks.MUD, Blocks.MOSS_BLOCK, Blocks.SNOW_BLOCK,
            Blocks.TERRACOTTA, Blocks.SMOOTH_STONE);
    private TournamentArena() {}

    public static TournamentState.Arena proposed(ServerPlayer player) {
        BlockPos p = player.blockPosition();
        return new TournamentState.Arena(player.level().dimension().location().toString(),
                p.getX(), p.getY(), p.getZ(), RING_RADIUS);
    }

    public static ServerLevel level(MinecraftServer server, TournamentState.Arena arena) {
        ResourceLocation id = ResourceLocation.tryParse(arena.dimension());
        return id == null ? null : server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
    }

    public static AABB bounds(TournamentState.Arena arena) {
        int r = arena.radius() + 5;
        return new AABB(arena.x() - r, arena.y() - 2, arena.z() - r,
                arena.x() + r + 1, arena.y() + 7, arena.z() + r + 1);
    }

    public static boolean loaded(ServerLevel level, TournamentState.Arena arena) {
        if (level == null || !level.dimension().location().toString().equals(arena.dimension())) return false;
        int r = arena.radius() + 5;
        if (arena.y() < level.getMinBuildHeight() + 2 || arena.y() + 7 >= level.getMaxBuildHeight()) return false;
        for (int x = (arena.x() - r) >> 4; x <= (arena.x() + r) >> 4; x++)
            for (int z = (arena.z() - r) >> 4; z <= (arena.z() + r) >> 4; z++)
                if (!level.hasChunk(x, z)) return false;
        return level.getWorldBorder().isWithinBounds(new BlockPos(arena.x() - r, arena.y(), arena.z() - r))
                && level.getWorldBorder().isWithinBounds(new BlockPos(arena.x() + r, arena.y(), arena.z() + r));
    }

    public static String survey(ServerLevel level, TournamentState.Arena arena, Entity builder) {
        if (!loaded(level, arena)) return "The complete 27 × 27 site must be loaded and inside the world border.";
        int r = arena.radius() + 5;
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
            BlockPos floor = new BlockPos(arena.x() + x, arena.y() - 1, arena.z() + z);
            if (!GROUND.contains(level.getBlockState(floor).getBlock()) || level.getBlockEntity(floor) != null)
                return "Choose a flat 27 × 27 field of natural ground or smooth stone. The arena will preserve existing buildings.";
            for (int y = 0; y <= 5; y++) {
                BlockPos p = floor.above(y + 1);
                var state = level.getBlockState(p);
                if (level.getBlockEntity(p) != null || !state.getFluidState().isEmpty()
                        || !state.isAir() && !state.canBeReplaced())
                    return "The venue needs six clear blocks above the field; buildings and fluids are protected.";
            }
        }
        if (!level.getEntities(builder, bounds(arena), entity -> entity.isAlive()
                && !(entity instanceof net.minecraft.world.entity.item.ItemEntity)).isEmpty())
            return "Move other people and animals outside the site before constructing the venue.";
        return "";
    }

    public static void build(ServerLevel level, TournamentState.Arena arena) {
        var previous = new java.util.LinkedHashMap<BlockPos, net.minecraft.world.level.block.state.BlockState>();
        int extent = arena.radius() + 5;
        for (int x = -extent; x <= extent; x++) for (int z = -extent; z <= extent; z++) for (int y = -1; y <= 5; y++) {
            BlockPos p = new BlockPos(arena.x() + x, arena.y() + y, arena.z() + z);
            previous.put(p, level.getBlockState(p));
        }
        try { buildSurveyed(level, arena); }
        catch (RuntimeException failure) {
            previous.forEach((position, state) -> level.setBlock(position, state, 3));
            throw new IllegalStateException("Arena construction could not finish; the surveyed blocks were restored.", failure);
        }
    }

    private static void buildSurveyed(ServerLevel level, TournamentState.Arena arena) {
        int r = arena.radius(), outer = r + 5;
        for (int x = -outer; x <= outer; x++) for (int z = -outer; z <= outer; z++) {
            BlockPos p = new BlockPos(arena.x() + x, arena.y() - 1, arena.z() + z);
            Block block = Math.abs(x) <= r && Math.abs(z) <= r
                    ? (Math.abs(x) == r || Math.abs(z) == r ? Blocks.QUARTZ_BLOCK : Blocks.SMOOTH_STONE)
                    : Blocks.POLISHED_ANDESITE;
            if (z == 0 && Math.abs(x) == 4) block = x < 0 ? Blocks.BLUE_CONCRETE : Blocks.RED_CONCRETE;
            if (Math.abs(x) <= 1 && z >= r + 2 && z <= r + 4)
                block = x == 0 || z == r + 3 ? Blocks.RED_CONCRETE : Blocks.WHITE_CONCRETE;
            level.setBlock(p, block.defaultBlockState(), 3);
            for (int y = 1; y <= 6; y++) level.setBlock(p.above(y), Blocks.AIR.defaultBlockState(), 3);
            // Two stepped spectator galleries, separated from the ring by a safety aisle.
            if (Math.abs(x) >= r + 3 && Math.abs(z) <= r && z != 0) {
                var seat = Blocks.STONE_BRICK_STAIRS.defaultBlockState()
                        .setValue(StairBlock.FACING, x < 0 ? Direction.EAST : Direction.WEST);
                int rise = Math.abs(x) == outer ? 1 : 0;
                if (rise == 1) level.setBlock(p.above(), Blocks.STONE_BRICKS.defaultBlockState(), 3);
                level.setBlock(p.above(1 + rise), seat, 3);
            }
            if (Math.abs(x) == r + 2 && Math.abs(z) <= r && z != 0)
                level.setBlock(p.above(), Blocks.GLASS_PANE.defaultBlockState(), 3);
            if (z == -r - 4 && Math.abs(x) <= r - 2)
                level.setBlock(p.above(), Blocks.STONE_BRICKS.defaultBlockState(), 3);
            if (Math.abs(x) == outer && Math.abs(z) == outer) {
                for (int y = 1; y < 4; y++) level.setBlock(p.above(y), Blocks.STONE_BRICK_WALL.defaultBlockState(), 3);
                level.setBlock(p.above(4), Blocks.SEA_LANTERN.defaultBlockState(), 3);
            }
        }
        if (!ready(level, arena)) throw new IllegalStateException("The completed ring failed its physical survey.");
    }

    public static Vec3 start(TournamentState.Arena arena, boolean first) {
        return new Vec3(arena.x() + .5 + (first ? -4 : 4), arena.y(), arena.z() + .5);
    }
    public static Vec3 medical(TournamentState.Arena arena) {
        return new Vec3(arena.x() + .5, arena.y(), arena.z() + arena.radius() + 3.5);
    }
    public static Vec3 spectator(TournamentState.Arena arena, int seat) {
        return new Vec3(arena.x() - arena.radius() + 2.5 + Math.floorMod(seat, 6) * 2,
                arena.y() + 1, arena.z() - arena.radius() - 3.5);
    }
    public static boolean ring(TournamentState.Arena arena, Entity entity) {
        return entity.level().dimension().location().toString().equals(arena.dimension())
                && Math.abs(entity.getX() - (arena.x() + .5)) <= arena.radius() + .5
                && Math.abs(entity.getZ() - (arena.z() + .5)) <= arena.radius() + .5
                && entity.getY() >= arena.y() - .5 && entity.getY() <= arena.y() + 6;
    }
    public static boolean ready(ServerLevel level, TournamentState.Arena arena) {
        if (!loaded(level, arena)) return false;
        for (int x = -arena.radius(); x <= arena.radius(); x++)
            for (int z = -arena.radius(); z <= arena.radius(); z++) {
                BlockPos p = new BlockPos(arena.x() + x, arena.y(), arena.z() + z);
                if (!level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)
                        || !level.getBlockState(p).getCollisionShape(level, p).isEmpty()
                        || !level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()
                        || !level.getFluidState(p).isEmpty()) return false;
            }
        if (!safeSpot(level, medical(arena).add(-1, 0, 0)) || !safeSpot(level, medical(arena).add(1, 0, 0))) return false;
        for (int seat = 0; seat < 6; seat++) if (!safeSpot(level, spectator(arena, seat))) return false;
        return true;
    }
    public static boolean safeSpot(ServerLevel level, Vec3 feet) {
        BlockPos pos = BlockPos.containing(feet);
        AABB body = new AABB(feet.x - .4, feet.y, feet.z - .4, feet.x + .4, feet.y + 2, feet.z + .4);
        return level != null && level.hasChunkAt(pos) && level.hasChunkAt(pos.below())
                && level.getWorldBorder().isWithinBounds(pos)
                && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
                && !level.getBlockCollisions(null, body).iterator().hasNext() && !level.containsAnyLiquid(body);
    }
}
