package com.huntersandgates.worldgen;

import com.huntersandgates.city.infrastructure.ModernFeatureOrder;
import com.huntersandgates.city.infrastructure.ModernTerrainBaseline;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/**
 * Experimental one-origin execution contract. It joins the native baseline,
 * local feature guard and durable recovery marker without replacing Minecraft's
 * generation futures. The native owner must retain these exact chunk instances,
 * intercept every write path, and hold the world lock through persistence.
 * No production hook, chunk ticket, or physical city activation is installed.
 */
public final class LivingLocalFeatureTransaction implements AutoCloseable {
    public static final int POLICY = 1;
    public static final int READ_RADIUS = CityGenerationDomains.READ_RADIUS;
    public static final int PREPARED_COUNT = (2 * READ_RADIUS + 1) * (2 * READ_RADIUS + 1);
    public static final int AFFECTED_COUNT = (2 * ModernFeatureOrder.MUTABLE_RADIUS + 1)
            * (2 * ModernFeatureOrder.MUTABLE_RADIUS + 1);

    public enum Stage { WRITING, PREPUBLICATION_VERIFIED, COMMITTING, COMPLETE, ABANDONED }

    /**
     * The real native persistence owner must write and read back the full
     * affected chunk set including its status, original baseline, foundation
     * receipts and block data. Returning is a durability assertion, not merely
     * a request to schedule an asynchronous save.
     */
    @FunctionalInterface
    public interface PersistAffected {
        void flushAndVerify(List<ChunkAccess> affected) throws IOException;
    }

    private volatile Thread owner = Thread.currentThread();
    private final CitySitePlan geometry;
    private final ChunkAccess origin;
    private final List<ChunkAccess> affected;
    private final Map<Long, ChunkStatus> priorStatuses;
    private final LivingLocalFeatureGuard guard;
    private final LivingLocalWriteJournal.Permit permit;
    private Stage stage = Stage.WRITING;
    private boolean closed;
    private boolean guardClosed;
    private boolean handedOff;

    private LivingLocalFeatureTransaction(CitySitePlan geometry, ChunkAccess origin,
                                          List<ChunkAccess> affected, Map<Long, ChunkStatus> priorStatuses,
                                          LivingLocalFeatureGuard guard, LivingLocalWriteJournal.Permit permit) {
        this.geometry = geometry;
        this.origin = origin;
        this.affected = List.copyOf(affected);
        this.priorStatuses = Map.copyOf(priorStatuses);
        this.guard = guard;
        this.permit = permit;
    }

    /** Validate all 289 retained original-terrain inputs before a marker or write. */
    public static LivingLocalFeatureTransaction begin(Path worldData, CitySitePlan geometry,
                                                       ChunkAccess origin,
                                                       Map<Long, ? extends ChunkAccess> retained) throws IOException {
        Objects.requireNonNull(geometry);
        Objects.requireNonNull(origin);
        Objects.requireNonNull(retained);
        if (retained.size() != PREPARED_COUNT || origin.getPersistedStatus() != ChunkStatus.CARVERS)
            throw new IllegalArgumentException("Local transaction requires the exact radius-eight CARVERS preparation envelope");
        int x = origin.getPos().x, z = origin.getPos().z;
        var neighborhood = new HashMap<Long, ChunkAccess>();
        var affected = new ArrayList<ChunkAccess>(AFFECTED_COUNT);
        var prior = new HashMap<Long, ChunkStatus>();
        for (int dz = -READ_RADIUS; dz <= READ_RADIUS; dz++) {
            for (int dx = -READ_RADIUS; dx <= READ_RADIUS; dx++) {
                int nx = Math.addExact(x, dx), nz = Math.addExact(z, dz);
                long key = new ModernFeatureOrder.Coordinate(nx, nz).key();
                var chunk = retained.get(key);
                if (chunk == null || chunk.getPos().x != nx || chunk.getPos().z != nz
                        || chunk.getMinBuildHeight() != origin.getMinBuildHeight()
                        || chunk.getHeight() != origin.getHeight()
                        || (dx == 0 && dz == 0 && chunk != origin)
                        || chunk.getPersistedStatus().isBefore(ChunkStatus.CARVERS))
                    throw new IllegalArgumentException("Missing or foreign native preparation at " + nx + "," + nz);
                ModernTerrainBaseline.required(chunk);
                if (geometry.cityAtChunk(nx, nz).isPresent())
                    LivingChunkFoundation.requireReopen(chunk, geometry);
                else if (chunk.hasData(LivingChunkFoundation.RECEIPT))
                    throw new IllegalStateException("Exterior preparation contains an urban receipt");
                int radius = Math.max(Math.abs(dx), Math.abs(dz));
                if (radius <= LivingLocalFeatureGuard.NEIGHBORHOOD_RADIUS)
                    neighborhood.put(key, chunk);
                if (radius <= ModernFeatureOrder.MUTABLE_RADIUS) {
                    affected.add(chunk);
                    prior.put(key, chunk.getPersistedStatus());
                }
            }
        }
        var guard = LivingLocalFeatureGuard.open(geometry, origin, neighborhood);
        try {
            var permit = LivingLocalWriteJournal.begin(worldData, geometry.fingerprint(), x, z);
            return new LivingLocalFeatureTransaction(geometry, origin, affected, prior, guard, permit);
        } catch (IOException | RuntimeException | Error failed) {
            guard.close();
            throw failed;
        }
    }

    /** Every actual native write path must use this guard, not just region writes. */
    public LivingLocalFeatureGuard guard() {
        require(Stage.WRITING);
        return guard;
    }

    public Stage stage() {
        requireOwner();
        return stage;
    }

    /** Call while the origin is still CARVERS, after actual native construction. */
    public void verifyBeforeStatusPublication() {
        require(Stage.WRITING);
        guard.requireCompletedConstruction();
        validateNeighbors();
        // A caller may have retained the guard reference. Close the actual
        // permission before advancing the origin or invoking persistence.
        guard.close();
        guardClosed = true;
        stage = Stage.PREPUBLICATION_VERIFIED;
    }

    /**
     * One-way handoff from the completed native worker to the actual server
     * thread. The old owner must not close this transaction afterward. The
     * new owner must retain all holder claims, commit or abandon it, and
     * prevent other writers until its journal is resolved. No terrain guard
     * can be transferred or reopened. The caller publishes this transaction
     * only after handoff and native status completion.
     */
    public void handoffTo(Thread serverThread) {
        require(Stage.PREPUBLICATION_VERIFIED);
        Objects.requireNonNull(serverThread);
        if (!guardClosed || handedOff || serverThread == owner || !serverThread.isAlive())
            throw new IllegalStateException("Invalid local generation persistence handoff");
        permit.transferTo(serverThread);
        handedOff = true;
        owner = serverThread;
    }

    /**
     * Called after native FEATURES status is installed on this exact origin,
     * but BEFORE any externally observable future completes or tickets release.
     * This method cannot advance a native chunk status.
     */
    public void commit(PersistAffected persistence) throws IOException {
        require(Stage.PREPUBLICATION_VERIFIED);
        Objects.requireNonNull(persistence);
        stage = Stage.COMMITTING;
        try {
            // Once a valid commit attempt begins, changed native state is a
            // terminal failure. A caller cannot repair its status or receipts
            // and retry the same journaled write after failed validation.
            if (origin.getPersistedStatus() != ChunkStatus.FEATURES)
                throw new IllegalStateException("Native origin has not reached the exact FEATURES commit boundary");
            if (geometry.cityAtChunk(origin.getPos().x, origin.getPos().z).isPresent())
                LivingChunkFoundation.requireReopen(origin, geometry);
            else ModernTerrainBaseline.required(origin);
            validateNeighbors();
            permit.complete((x, z) -> {
                if (x != origin.getPos().x || z != origin.getPos().z)
                    throw new IOException("Recovery marker origin changed");
                persistence.flushAndVerify(affected);
                if (origin.getPersistedStatus() != ChunkStatus.FEATURES)
                    throw new IOException("Origin advanced during durable verification");
                if (geometry.cityAtChunk(x, z).isPresent())
                    LivingChunkFoundation.requireReopen(origin, geometry);
                validateNeighbors();
            });
            stage = Stage.COMPLETE;
        } catch (IOException | RuntimeException | Error failed) {
            stage = Stage.ABANDONED;
            throw failed;
        } finally {
            closeResources();
        }
    }

    private void validateNeighbors() {
        for (var chunk : affected) {
            if (chunk == origin) continue;
            if (priorStatuses.get(chunk.getPos().toLong()) != chunk.getPersistedStatus())
                throw new IllegalStateException("A neighboring native status changed during the local write");
            ModernTerrainBaseline.required(chunk);
            if (geometry.cityAtChunk(chunk.getPos().x, chunk.getPos().z).isPresent())
                LivingChunkFoundation.requireReopen(chunk, geometry);
        }
    }

    private void requireOwner() {
        if (Thread.currentThread() != owner)
            throw new IllegalStateException("Local transaction belongs to a different worker");
    }

    private void require(Stage expected) {
        requireOwner();
        if (closed || stage != expected)
            throw new IllegalStateException("Unexpected local transaction stage: " + stage);
    }

    private void closeResources() {
        if (closed) return;
        closed = true;
        try { if (!guardClosed) guard.close(); }
        finally { permit.close(); }
    }

    /** Failure or abandonment retains the recovery marker; no replay is attempted. */
    @Override public void close() {
        requireOwner();
        if (closed) return;
        if (stage == Stage.COMMITTING)
            throw new IllegalStateException("Cannot close a transaction inside its persistence callback");
        if (stage != Stage.COMPLETE) stage = Stage.ABANDONED;
        closeResources();
    }
}
