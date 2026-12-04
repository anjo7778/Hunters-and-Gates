package com.huntersandgates.worldgen;

import java.util.Arrays;
import java.util.BitSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/**
 * Supports the underside of the construction that native generation actually chose.
 * The caller supplies the original bottom plane, after the native cellar clamp, or
 * the actual street-part output. This code never chooses a building, queries a
 * planner, loads a chunk, carves terrain, or fills a basement above its floor.
 */
public final class CityFoundations {
    public static final int NO_FLOOR = Integer.MIN_VALUE;
    private static final ThreadLocal<Scope> CURRENT = new ThreadLocal<>();
    private static final Map<ServerLevel, Map<String, Map<Long, Terrain>>> ORIGINAL_TERRAIN = new ConcurrentHashMap<>();

    @FunctionalInterface
    public interface BlockReader { BlockState get(int localX, int y, int localZ); }

    /** Immutable facts about this one completed native construction, with no retained world references. */
    public record Result(String kind, int groundY, int[] floors, int[] anchors, int supportedColumns,
                         int filledBlocks, int replacedFluidBlocks, int minimumSupportY, int maximumFillDepth) {
        public Result {
            if (floors.length != 256 || anchors.length != 256) throw new IllegalArgumentException("A foundation requires 256 columns");
            floors = floors.clone(); anchors = anchors.clone();
        }
        @Override public int[] floors() { return floors.clone(); }
        @Override public int[] anchors() { return anchors.clone(); }
    }

    private CityFoundations() {}

    /** Immutable original CARVERS anchor locations; no world, chunk, block entity or block-state references survive preparation. */
    public static final class Terrain {
        private final ChunkPos position;
        private final int minimumY, maximumY;
        private final BitSet anchors;
        private Terrain(ChunkPos position, int minimumY, int maximumY, BitSet anchors) {
            this.position = position; this.minimumY = minimumY; this.maximumY = maximumY; this.anchors = (BitSet) anchors.clone();
        }
        private boolean contains(int x, int y, int z) {
            return y >= minimumY && y < maximumY && anchors.get((y - minimumY) * 256 + index(x, z));
        }
    }

    // Package-local checkpoint bridge for the isolated Living Nations policy.
    // Legacy atomic-domain callers continue to use the unchanged capture path.
    static long[] anchorWords(Terrain terrain) { return terrain.anchors.toLongArray(); }

    static Terrain restoreAnchors(ChunkAccess chunk, long[] words) {
        int height = chunk.getHeight();
        if (height < 16 || height > 1024 || height % 16 != 0
                || words == null || words.length > height * 4
                || words.length > 0 && words[words.length - 1] == 0)
            throw new IllegalArgumentException("Invalid bounded original foundation anchor mask");
        return new Terrain(chunk.getPos(), chunk.getMinBuildHeight(),
                chunk.getMaxBuildHeight(), BitSet.valueOf(words));
    }

    /** Snapshot all protected chunks before the coordinator releases the first FEATURES operation. */
    public static void prepare(ServerLevel level, CityGenerationDomains.Domain domain, Map<Long, ChunkAccess> prepared) {
        if (!level.dimension().equals(Level.OVERWORLD) || WorldCityServer.coordinatedDomainsFor(level)
                .filter(domains -> domains.contains(domain)).isEmpty())
            throw new IllegalStateException("Original foundation terrain requires this world's saved coordinated domain");
        Map<Long, Terrain> captured = new LinkedHashMap<>();
        for (var coordinate : domain.protectedChunks()) {
            ChunkAccess chunk = prepared.get(coordinate.key());
            if (chunk == null || chunk.getPos().toLong() != coordinate.key())
                throw new IllegalStateException("Missing original foundation terrain at " + coordinate);
            captured.put(coordinate.key(), captureTerrain(chunk));
        }
        Map<String, Map<Long, Terrain>> session = ORIGINAL_TERRAIN.computeIfAbsent(level, ignored -> new ConcurrentHashMap<>());
        if (session.putIfAbsent(domain.id(), Map.copyOf(captured)) != null)
            throw new IllegalStateException("Original foundation terrain was already captured for this domain");
    }

    /** Only the original CARVERS chunk may provide terrain provenance; later rocks, logs and native pads cannot become anchors. */
    public static Terrain captureTerrain(ChunkAccess chunk) {
        if (chunk.getPersistedStatus() != ChunkStatus.CARVERS)
            throw new IllegalArgumentException("Foundation terrain must be captured at CARVERS before all FEATURES");
        int minimum = chunk.getMinBuildHeight(), maximum = chunk.getMaxBuildHeight();
        Math.multiplyExact(maximum - minimum, 256);
        BitSet anchors = new BitSet();
        BlockPos.MutableBlockPos position = new BlockPos.MutableBlockPos();
        for (int y = minimum; y < maximum; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            position.set(chunk.getPos().getMinBlockX() + x, y, chunk.getPos().getMinBlockZ() + z);
            if (dryAnchor(chunk.getBlockState(position), chunk, position)) anchors.set((y - minimum) * 256 + index(x, z));
        }
        return new Terrain(chunk.getPos(), minimum, maximum, anchors);
    }

    public static void release(ServerLevel level, CityGenerationDomains.Domain domain) {
        Map<String, Map<Long, Terrain>> session = ORIGINAL_TERRAIN.get(level);
        if (session != null) session.remove(domain.id());
    }
    public static void unload(ServerLevel level) { ORIGINAL_TERRAIN.remove(level); }

    private static Terrain originalTerrain(ServerLevel level, ChunkPos position) {
        Map<String, Map<Long, Terrain>> session = ORIGINAL_TERRAIN.get(level);
        if (session != null) for (Map<Long, Terrain> domain : session.values()) {
            Terrain terrain = domain.get(position.toLong());
            if (terrain != null) return terrain;
        }
        throw new IllegalStateException("Native city construction has no original CARVERS anchor snapshot at " + position);
    }

    /** Every native invocation installs a scope, including disabled invocations, so nesting cannot leak ownership. */
    public static Scope begin(WorldGenRegion region, ChunkAccess chunk) {
        ServerLevel level = region.getLevel();
        var position = chunk.getPos();
        boolean enabled = level.dimension().equals(Level.OVERWORLD) && position.equals(region.getCenter())
                && WorldCityServer.coordinatedDomainsFor(level)
                        .filter(domains -> domains.stream().anyMatch(domain -> domain.protects(position.x, position.z))).isPresent()
                && WorldCityServer.cityFactor(level, position.x, position.z) == 1;
        Scope scope = new Scope(CURRENT.get(), level, chunk, enabled, enabled ? originalTerrain(level, position) : null);
        CURRENT.set(scope);
        return scope;
    }

    /** The bottom is the return value of the original native getter, not a second call to that mutating method. */
    public static void building(int chunkX, int chunkZ, int bottomY, int groundY, int maximumY) {
        Scope scope = matching(chunkX, chunkZ);
        if (scope == null) return;
        scope.claim("building", groundY, maximumY);
        Arrays.fill(scope.floors, bottomY);
    }

    public static void street(int chunkX, int chunkZ, int groundY) {
        Scope scope = matching(chunkX, chunkZ);
        if (scope == null) return;
        scope.claim("street", groundY, groundY + 3);
        Arrays.fill(scope.floors, groundY);
    }

    /** Read the selected, rotated native stair part after it wrote its driver, without another palette/random query. */
    public static void streetSlope(int chunkX, int chunkZ, int bottomY, int exclusiveTopY, BlockReader nativeBlocks) {
        Scope scope = matching(chunkX, chunkZ);
        if (scope == null || !"street".equals(scope.kind)) return;
        if (bottomY < scope.chunk.getMinBuildHeight() || exclusiveTopY > scope.chunk.getMaxBuildHeight()
                || exclusiveTopY <= bottomY)
            throw new IllegalStateException("Native street slope escaped the build height");
        BlockPos.MutableBlockPos position = new BlockPos.MutableBlockPos();
        for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            for (int y = exclusiveTopY - 1; y >= bottomY; y--) {
                position.set(scope.chunk.getPos().getMinBlockX() + x, y, scope.chunk.getPos().getMinBlockZ() + z);
                if (loadBearingFloor(nativeBlocks.get(x, y, z), scope.chunk, position)) {
                    scope.floors[index(x, z)] = y;
                    break;
                }
            }
        }
        scope.maximumY = Math.max(scope.maximumY, exclusiveTopY + 2);
    }

    /** Called only after the original city generator committed its driver and completed its native fixes. */
    public static Result complete(Scope scope) {
        if (CURRENT.get() != scope || scope.closed || scope.completed)
            throw new IllegalStateException("Native foundation scope completed outside its invocation");
        scope.completed = true;
        if (!scope.enabled) return null;
        if (scope.kind == null) return new Result("not_constructed", NO_FLOOR, emptyColumns(), emptyColumns(), 0, 0, 0, NO_FLOOR, 0);
        int minimumFloor = Arrays.stream(scope.floors).min().orElseThrow();
        if (minimumFloor <= scope.chunk.getMinBuildHeight() || minimumFloor >= scope.chunk.getMaxBuildHeight())
            throw new IllegalStateException("Native construction has no bounded underside");
        CityConstructionProtection.record(scope.level, scope.chunk.getPos().x, scope.chunk.getPos().z,
                minimumFloor - 1, scope.maximumY);
        Result result = support(scope.chunk, scope.terrain, scope.floors, scope.kind, scope.groundY);
        if (result.supportedColumns() == 0)
            throw new IllegalStateException("Native city construction has no load-bearing floor at its captured bottom plane");
        CityConstructionProtection.extendDownward(scope.level, scope.chunk.getPos().x, scope.chunk.getPos().z, result.minimumSupportY());
        return result;
    }

    /**
     * Preflight every supported column before changing any block. A void column
     * cannot receive an isolated pad that merely hides its missing anchor. Existing
     * dry, full, sturdy blocks are never replaced. Newly generated solid pads do
     * not end the search: it reaches a surviving dry solid from before FEATURES.
     */
    public static Result support(ChunkAccess chunk, Terrain terrain, int[] requestedFloors, String kind, int groundY) {
        if (requestedFloors.length != 256) throw new IllegalArgumentException("A foundation requires 256 columns");
        if (!terrain.position.equals(chunk.getPos()) || terrain.minimumY != chunk.getMinBuildHeight() || terrain.maximumY != chunk.getMaxBuildHeight())
            throw new IllegalArgumentException("Original foundation terrain belongs to another chunk or height range");
        int[] floors = emptyColumns(), anchors = emptyColumns();
        BlockPos.MutableBlockPos position = new BlockPos.MutableBlockPos();
        int supported = 0, minimum = Integer.MAX_VALUE, maximumDepth = 0;
        for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            int index = index(x, z), floor = requestedFloors[index];
            if (floor == NO_FLOOR) continue;
            if (floor <= chunk.getMinBuildHeight() || floor >= chunk.getMaxBuildHeight())
                throw new IllegalArgumentException("Foundation floor escaped the build height");
            position.set(chunk.getPos().getMinBlockX() + x, floor, chunk.getPos().getMinBlockZ() + z);
            if (!loadBearingFloor(chunk.getBlockState(position), chunk, position)) continue;
            int anchor = NO_FLOOR;
            for (int y = floor - 1; y >= chunk.getMinBuildHeight(); y--) {
                position.setY(y);
                BlockState state = chunk.getBlockState(position);
                boolean solid = dryAnchor(state, chunk, position);
                if (solid && terrain.contains(x, y, z)) { anchor = y; break; }
                if (!solid && state.hasBlockEntity())
                    throw new IllegalStateException("Foundation would overwrite a non-bearing block entity below native construction");
            }
            if (anchor == NO_FLOOR)
                throw new IllegalStateException("Native city floor has no solid anchor within the build height at "
                        + chunk.getPos() + " local " + x + "," + z);
            floors[index] = floor; anchors[index] = anchor; supported++;
            minimum = Math.min(minimum, anchor); maximumDepth = Math.max(maximumDepth, floor - anchor - 1);
        }
        int filled = 0, fluids = 0;
        for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            int index = index(x, z);
            if (floors[index] == NO_FLOOR) continue;
            for (int y = floors[index] - 1; y > anchors[index]; y--) {
                position.set(chunk.getPos().getMinBlockX() + x, y, chunk.getPos().getMinBlockZ() + z);
                BlockState current = chunk.getBlockState(position);
                if (dryAnchor(current, chunk, position)) continue;
                if (!current.getFluidState().isEmpty()) fluids++;
                chunk.setBlockState(position, Blocks.STONE_BRICKS.defaultBlockState(), false);
                filled++;
            }
        }
        if (filled > 0) chunk.setUnsaved(true);
        return new Result(kind, groundY, floors, anchors, supported, filled, fluids,
                supported == 0 ? NO_FLOOR : minimum, maximumDepth);
    }

    public static boolean loadBearingFloor(BlockState state, ChunkAccess chunk, BlockPos position) {
        return state.getFluidState().isEmpty() && !state.getCollisionShape(chunk, position).isEmpty()
                && state.isFaceSturdy(chunk, position, Direction.DOWN);
    }

    public static boolean dryAnchor(BlockState state, ChunkAccess chunk, BlockPos position) {
        return state.getFluidState().isEmpty() && state.isCollisionShapeFullBlock(chunk, position)
                && state.isFaceSturdy(chunk, position, Direction.UP);
    }

    private static int index(int x, int z) { return z * 16 + x; }
    private static int[] emptyColumns() { int[] columns = new int[256]; Arrays.fill(columns, NO_FLOOR); return columns; }
    private static Scope matching(int chunkX, int chunkZ) {
        Scope scope = CURRENT.get();
        return scope != null && scope.enabled && scope.chunk.getPos().x == chunkX && scope.chunk.getPos().z == chunkZ ? scope : null;
    }

    public static final class Scope implements AutoCloseable {
        private final Scope previous;
        private final ServerLevel level;
        private final ChunkAccess chunk;
        private final boolean enabled;
        private final Terrain terrain;
        private final int[] floors = emptyColumns();
        private String kind;
        private int groundY, maximumY;
        private boolean completed, closed;
        private Scope(Scope previous, ServerLevel level, ChunkAccess chunk, boolean enabled, Terrain terrain) {
            this.previous = previous; this.level = level; this.chunk = chunk; this.enabled = enabled; this.terrain = terrain;
        }
        public ServerLevel level() { return level; }
        public ChunkAccess chunk() { return chunk; }
        private void claim(String kind, int groundY, int maximumY) {
            if (this.kind != null) throw new IllegalStateException("Native city construction selected two bottom planes");
            this.kind = kind; this.groundY = groundY; this.maximumY = maximumY;
        }
        @Override public void close() {
            if (closed) return;
            if (CURRENT.get() != this) throw new IllegalStateException("Native foundation scopes closed out of order");
            closed = true;
            if (previous == null) CURRENT.remove(); else CURRENT.set(previous);
        }
    }
}
