package com.huntersandgates.transport.roads;

import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/**
 * Chunk-local construction performed only during first generation, after native
 * features. Preflight completes before the first write. No neighbor, world,
 * entity, inventory or mutable country registry is consulted by this kernel.
 */
public final class RoadConstruction {
    // Highest legal surface (192) to the reviewed Overworld floor (-64).
    // This remains a fixed own-chunk scan; deep water must not create an
    // unsupported bridge merely because the coarse survey crossed a cliff.
    public static final int MAX_SUPPORT_DEPTH = 256;
    public static final int MAX_WRITES = 256 * (MAX_SUPPORT_DEPTH + RoadConstructionPlan.CLEARANCE + 6);
    public record Result(int columns, int writes, int bridgeColumns, int tunnelColumns, int deepestSupport) {}
    private RoadConstruction() {}

    public static Result build(ChunkAccess chunk, RoadConstructionPlan plan) {
        if (!chunk.getPersistedStatus().isBefore(ChunkStatus.FEATURES))
            throw new IllegalStateException("Road construction never rewrites an already generated chunk");
        var columns = new RoadConstructionPlan.Column[256];
        int[] anchors = new int[256]; Arrays.fill(anchors, Integer.MIN_VALUE);
        boolean[] bridge = new boolean[256], tunnel = new boolean[256];
        var position = new BlockPos.MutableBlockPos();
        int count = 0, bridges = 0, tunnels = 0, deepest = 0;
        int minX = chunk.getPos().getMinBlockX(), minZ = chunk.getPos().getMinBlockZ();
        for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            int index = z * 16 + x; var optional = plan.surface(minX + x, minZ + z);
            if (optional.isEmpty()) continue;
            var column = optional.get(); int floor = column.floorY();
            if (floor - 2 <= chunk.getMinBuildHeight() || floor + RoadConstructionPlan.CLEARANCE + 2 >= chunk.getMaxBuildHeight())
                throw new IllegalStateException("Road column escaped its saved construction height");
            position.set(minX + x, floor + RoadConstructionPlan.CLEARANCE + 2, minZ + z);
            for (int y = position.getY(); y >= floor - 2; y--) {
                position.setY(y);
                if (chunk.getBlockState(position).hasBlockEntity() || chunk.getBlockEntity(position) != null)
                    throw new IllegalStateException("New road conflicts with a generated block entity at " + position);
            }
            position.setY(floor + RoadConstructionPlan.CLEARANCE + 2);
            tunnel[index] = solid(chunk, position);
            int limit = Math.max(chunk.getMinBuildHeight(), floor - MAX_SUPPORT_DEPTH);
            for (int y = floor - 1; y >= limit; y--) {
                position.setY(y);
                if (solid(chunk, position)) { anchors[index] = y; break; }
                if (chunk.getBlockState(position).hasBlockEntity() || chunk.getBlockEntity(position) != null)
                    throw new IllegalStateException("New road support conflicts with a block entity at " + position);
            }
            if (anchors[index] == Integer.MIN_VALUE)
                throw new IllegalStateException("Road has no support within its bounded foundation depth at " + position);
            bridge[index] = anchors[index] < floor - 4 && !tunnel[index];
            columns[index] = column; count++; if (bridge[index]) bridges++; if (tunnel[index]) tunnels++;
            deepest = Math.max(deepest, floor - anchors[index]);
        }
        int writes = 0;
        for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            int index = z * 16 + x; var column = columns[index]; if (column == null) continue;
            int worldX = minX + x, worldZ = minZ + z, floor = column.floorY();
            position.set(worldX, floor, worldZ);
            BlockState surface = column.slab() ? Blocks.POLISHED_BLACKSTONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM)
                    : column.shoulder() ? Blocks.SMOOTH_STONE.defaultBlockState()
                    : column.distanceFromCenter() == 0 && !column.intersection() && Math.floorMod(worldX + worldZ, 12) < 6
                    ? Blocks.YELLOW_CONCRETE.defaultBlockState() : Blocks.GRAY_CONCRETE.defaultBlockState();
            writes += set(chunk, position, surface);
            // Piers repeat in world coordinates, so a chunk boundary cannot
            // create a missing support or a different bridge pattern.
            boolean pier = !bridge[index] || column.distanceFromCenter() >= 4 && column.distanceFromCenter() <= 5
                    && (Math.floorMod(worldX, 16) < 2 || Math.floorMod(worldZ, 16) < 2);
            int bottom = pier ? anchors[index] + 1 : Math.max(anchors[index] + 1, floor - 2);
            for (int y = floor - 1; y >= bottom; y--) {
                position.setY(y); writes += set(chunk, position, Blocks.STONE_BRICKS.defaultBlockState());
            }
            for (int y = floor + 1; y <= floor + RoadConstructionPlan.CLEARANCE; y++) {
                position.setY(y);
                BlockState next = column.shoulder() && (tunnel[index] || bridge[index] && y <= floor + 2)
                        ? Blocks.STONE_BRICKS.defaultBlockState() : Blocks.AIR.defaultBlockState();
                writes += set(chunk, position, next);
            }
            if (tunnel[index]) for (int y = floor + RoadConstructionPlan.CLEARANCE + 1; y <= floor + RoadConstructionPlan.CLEARANCE + 2; y++) {
                position.setY(y); writes += set(chunk, position, Blocks.STONE_BRICKS.defaultBlockState());
            }
        }
        if (writes > MAX_WRITES) throw new IllegalStateException("Road generation exceeded its fixed write budget");
        if (writes > 0) chunk.setUnsaved(true);
        return new Result(count, writes, bridges, tunnels, deepest);
    }

    /** Loaded-only proof, useful to an arriving vehicle; this call cannot repair a damaged road. */
    public static boolean traversableColumn(ChunkAccess chunk, int x, int z, RoadConstructionPlan.Column column) {
        if ((x >> 4) != chunk.getPos().x || (z >> 4) != chunk.getPos().z) return false;
        var position = new BlockPos.MutableBlockPos(x, column.floorY(), z);
        BlockState surface = chunk.getBlockState(position);
        if (!surface.getFluidState().isEmpty()) return false;
        var shape = surface.getCollisionShape(chunk, position);
        if (shape.isEmpty() || Math.abs(shape.max(Direction.Axis.Y) + column.floorY() - column.surfaceY()) > 1e-7) return false;
        for (int y = column.floorY() + 1; y <= column.floorY() + RoadConstructionPlan.CLEARANCE; y++) {
            position.setY(y); var state = chunk.getBlockState(position);
            if (!state.getFluidState().isEmpty() || !state.getCollisionShape(chunk, position).isEmpty()) return false;
        }
        return true;
    }
    private static boolean solid(ChunkAccess chunk, BlockPos position) {
        var state = chunk.getBlockState(position);
        return state.getFluidState().isEmpty() && state.isCollisionShapeFullBlock(chunk, position)
                && state.isFaceSturdy(chunk, position, Direction.UP);
    }
    private static int set(ChunkAccess chunk, BlockPos position, BlockState state) {
        if (chunk.getBlockState(position).equals(state)) return 0;
        chunk.setBlockState(position, state, false); return 1;
    }
}
