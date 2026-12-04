package com.huntersandgates.worldgen;

import com.huntersandgates.city.infrastructure.ModernFeatureOrder;
import com.huntersandgates.city.infrastructure.ModernTerrainBaseline;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/**
 * Dormant, worker-confined local FEATURES admission and write-check contract.
 * An eventual native scheduler must supply actual retained chunk instances,
 * enforce the nine-phase dependency order and the immutable radius-eight
 * read policy, and call these checks for EVERY mutation path. This class does
 * not acquire tickets, register mixins, load chunks, or enable city worldgen.
 */
public final class LivingLocalFeatureGuard implements AutoCloseable {
    public static final int POLICY = 1;
    public static final int NEIGHBORHOOD_RADIUS = ModernFeatureOrder.DEPENDENCY_RADIUS;
    public static final int NEIGHBORHOOD_SIZE = 25;

    private final Thread owner = Thread.currentThread();
    private final CitySitePlan geometry;
    private final ChunkAccess origin;
    private final Map<Long, ChunkAccess> neighborhood;
    private boolean closed;

    private LivingLocalFeatureGuard(CitySitePlan geometry, ChunkAccess origin,
                                    Map<Long, ChunkAccess> neighborhood) {
        this.geometry = geometry;
        this.origin = origin;
        this.neighborhood = Map.copyOf(neighborhood);
    }

    /**
     * Validate the exact radius-two mutable-interaction neighborhood before any
     * local writer runs. Every lower-phase writer must have reached FEATURES.
     * Higher-phase writers cannot have run before this origin. Every chunk
     * must retain original CARVERS provenance, including exterior neighbors.
     * For city chunks the saved foundation receipt must agree with native status.
     */
    public static LivingLocalFeatureGuard open(CitySitePlan geometry, ChunkAccess origin,
                                                Map<Long, ? extends ChunkAccess> prepared) {
        Objects.requireNonNull(geometry);
        Objects.requireNonNull(origin);
        Objects.requireNonNull(prepared);
        if (prepared.size() != NEIGHBORHOOD_SIZE
                || origin.getPersistedStatus() != ChunkStatus.CARVERS)
            throw new IllegalArgumentException("Local feature guard requires an exact ungenerated origin neighborhood");
        int x = origin.getPos().x, z = origin.getPos().z;
        int phase = ModernFeatureOrder.phase(x, z);
        Map<Long, ChunkAccess> checked = new HashMap<>();
        for (int dz = -NEIGHBORHOOD_RADIUS; dz <= NEIGHBORHOOD_RADIUS; dz++) {
            for (int dx = -NEIGHBORHOOD_RADIUS; dx <= NEIGHBORHOOD_RADIUS; dx++) {
                int nx = Math.addExact(x, dx), nz = Math.addExact(z, dz);
                long key = new ModernFeatureOrder.Coordinate(nx, nz).key();
                ChunkAccess chunk = prepared.get(key);
                if (chunk == null || chunk.getPos().x != nx || chunk.getPos().z != nz
                        || chunk.getMinBuildHeight() != origin.getMinBuildHeight()
                        || chunk.getHeight() != origin.getHeight()
                        || (dx == 0 && dz == 0 && chunk != origin))
                    throw new IllegalArgumentException("Missing or foreign retained native chunk at " + nx + "," + nz);
                boolean earlier = ModernFeatureOrder.phase(nx, nz) < phase;
                var status = chunk.getPersistedStatus();
                if (earlier ? status.isBefore(ChunkStatus.FEATURES) : status != ChunkStatus.CARVERS)
                    throw new IllegalStateException("Native local feature order is incomplete or inconsistent at " + chunk.getPos());
                ModernTerrainBaseline.required(chunk);
                if (geometry.cityAtChunk(nx, nz).isPresent()) {
                    var stage = LivingChunkFoundation.requireReopen(chunk, geometry);
                    if (earlier ? stage != LivingChunkFoundation.Stage.COMPLETE
                                    && stage != LivingChunkFoundation.Stage.EMPTY
                            : stage != LivingChunkFoundation.Stage.CAPTURED)
                        throw new IllegalStateException("Local foundation receipt does not match writer phase");
                } else if (chunk.hasData(LivingChunkFoundation.RECEIPT)) {
                    throw new IllegalStateException("Exterior chunk has a foreign city foundation receipt");
                }
                checked.put(key, chunk);
            }
        }
        return new LivingLocalFeatureGuard(geometry, origin, checked);
    }

    private void requireOpen() {
        if (Thread.currentThread() != owner || closed)
            throw new IllegalStateException("Local feature guard is closed or used from another worker");
    }

    /** Check real receiver as well as world position; disguised local X/Z cannot bypass the guard. */
    private ChunkAccess target(ChunkAccess receiver, BlockPos position) {
        requireOpen();
        Objects.requireNonNull(receiver);
        Objects.requireNonNull(position);
        int x = Math.floorDiv(position.getX(), 16), z = Math.floorDiv(position.getZ(), 16);
        long radius = Math.max(Math.abs((long) x - origin.getPos().x),
                Math.abs((long) z - origin.getPos().z));
        if (radius > ModernFeatureOrder.MUTABLE_RADIUS
                || position.getY() < origin.getMinBuildHeight()
                || position.getY() >= origin.getMaxBuildHeight())
            throw new IllegalArgumentException("Native local write exceeds its reviewed mutable envelope");
        long key = new ModernFeatureOrder.Coordinate(x, z).key();
        if (neighborhood.get(key) != receiver || receiver.getPos().x != x || receiver.getPos().z != z)
            throw new IllegalArgumentException("Native local write has a foreign receiver");
        return receiver;
    }

    /**
     * Natural feature writes may not damage an already completed native city
     * volume. A missing/interrupted receipt fails closed. Exterior chunks are
     * not marked as urban. Never call from ordinary player/gameplay mutations.
     */
    public boolean allowsNaturalWrite(ChunkAccess receiver, BlockPos position) {
        ChunkAccess chunk = target(receiver, position);
        return geometry.cityAtChunk(chunk.getPos().x, chunk.getPos().z).isEmpty()
                || !LivingChunkFoundation.protects(chunk, geometry, position.getY());
    }

    /**
     * Only the actual native construction callback may use this path, and
     * only for its own city origin while the foundation receipt is WRITING.
     * Neighbor writes must use the natural-feature guard instead.
     */
    public boolean allowsOwnConstructionWrite(ChunkAccess receiver, BlockPos position) {
        ChunkAccess chunk = target(receiver, position);
        if (chunk != origin || geometry.cityAtChunk(chunk.getPos().x, chunk.getPos().z).isEmpty())
            return false;
        if (!chunk.hasData(LivingChunkFoundation.RECEIPT))
            throw new IllegalStateException("Missing local construction receipt");
        return chunk.getData(LivingChunkFoundation.RECEIPT).stage() == LivingChunkFoundation.Stage.WRITING
                && chunk.getPersistedStatus() == ChunkStatus.CARVERS;
    }

    /** The native caller must check this before publishing the origin's FEATURES status. */
    public void requireCompletedConstruction() {
        requireOpen();
        if (origin.getPersistedStatus() != ChunkStatus.CARVERS)
            throw new IllegalStateException("Native origin status advanced before the local completion gate");
        if (geometry.cityAtChunk(origin.getPos().x, origin.getPos().z).isPresent()) {
            var stage = origin.getData(LivingChunkFoundation.RECEIPT).stage();
            if (stage != LivingChunkFoundation.Stage.COMPLETE && stage != LivingChunkFoundation.Stage.EMPTY)
                throw new IllegalStateException("Local native construction has no completed receipt");
        }
    }

    @Override public void close() {
        requireOpen();
        closed = true;
    }
}
