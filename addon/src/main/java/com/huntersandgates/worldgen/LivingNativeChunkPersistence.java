package com.huntersandgates.worldgen;

import com.huntersandgates.worldgen.living.mixin.LivingChunkMapAccess;
import com.huntersandgates.worldgen.living.mixin.LivingLevelStorageAccess;
import com.huntersandgates.worldgen.living.mixin.LivingMinecraftServerAccess;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.storage.ChunkStorage;

/**
 * Native save owner for one experimental local transaction. The caller must
 * hold the FEATURES completion gate, retain the complete preparation envelope,
 * and exclude overlapping writers/status advancement until this returns.
 * Generation references protect lifetime, not write exclusivity. No production
 * scheduler, world selector, or expanded physical generation is activated here.
 */
public final class LivingNativeChunkPersistence {
    public static final int POLICY = 1;
    private static final long IO_TIMEOUT_SECONDS = 30;
    private static final ThreadLocal<SaveCapture> SAVE = new ThreadLocal<>();

    private LivingNativeChunkPersistence() {}

    /** Suitable directly for LivingLocalFeatureTransaction.PersistAffected. */
    public static void flushAndVerify(ServerLevel level, CitySitePlan geometry, ChunkPos origin,
                                      List<ChunkAccess> affected) throws IOException {
        requireOwner(level);
        Objects.requireNonNull(geometry);
        Objects.requireNonNull(origin);
        var fixed = List.copyOf(affected);
        if (fixed.size() != LivingLocalFeatureTransaction.AFFECTED_COUNT)
            throw new IllegalArgumentException("Native persistence requires exactly nine affected chunks");
        ChunkMap map = level.getChunkSource().chunkMap;
        var access = (LivingChunkMapAccess) map;
        var worker = (LivingNativeStorageAccess.Worker)
                ((LivingNativeStorageAccess.ChunkStorageOwner) map).huntersgates$livingWorker();
        var claims = new ArrayList<GenerationChunkHolder>(fixed.size());
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(IO_TIMEOUT_SECONDS);
        boolean completed = false;
        boolean saveAttempted = false;
        try {
            for (var chunk : fixed) {
                var holder = access.huntersgates$livingHolder(chunk.getPos().toLong());
                if (holder == null || holder.getChunkIfPresentUnchecked(ChunkStatus.CARVERS) != chunk
                        || holder.getLatestChunk() != chunk)
                    throw new IOException("Native persistence received an unowned or replaced chunk at " + chunk.getPos());
                var claimed = map.acquireGeneration(chunk.getPos().toLong());
                claims.add(claimed);
                if (claimed != holder)
                    throw new IOException("Native holder changed during persistence admission");
            }
            var expected = LivingNativeChunkReadback.capture(level, geometry, origin, fixed);
            await(worker.huntersgates$livingPreflight(expected.positions()), "directory durability preflight", deadline);
            requireOwner(level);
            validateClaims(access, fixed, claims);
            var writes = new ArrayList<CompletableFuture<Void>>(fixed.size());
            for (var chunk : fixed) {
                SaveCapture capture = new SaveCapture(map, chunk.getPos(), expected.expectedAt(chunk.getPos()));
                SAVE.set(capture);
                try {
                    saveAttempted = true;
                    chunk.setUnsaved(true);
                    if (!access.huntersgates$saveLivingChunk(chunk) || capture.write == null || capture.violation)
                        throw new IOException("Native owner refused the exact chunk save at " + chunk.getPos());
                    writes.add(capture.write);
                } finally {
                    SAVE.remove();
                }
            }
            // Unlike the native save boolean, these are the real store futures;
            // an earlier failed write cannot disappear from a later flush batch.
            await(CompletableFuture.allOf(writes.toArray(CompletableFuture[]::new)), "native chunk writes", deadline);
            var disk = await(worker.huntersgates$livingFlushAndReadback(expected.positions()),
                    "native owner flush and independent reopen", deadline);
            expected.verify(pos -> disk.get(pos.toLong()));
            requireOwner(level);
            validateClaims(access, fixed, claims);
            var liveAfterSave = LivingNativeChunkReadback.capture(level, geometry, origin, fixed);
            expected.verify(liveAfterSave::expectedAt);
            completed = true;
        } finally {
            SAVE.remove();
            if (!completed && saveAttempted) for (var chunk : fixed) chunk.setUnsaved(true);
            for (int index = claims.size() - 1; index >= 0; index--)
                map.releaseGeneration(claims.get(index));
        }
    }

    /**
     * Dormant hook in the actual ChunkStorage.write call. Native serializers,
     * save events, disk error reporting and asynchronous storage remain native.
     * A save event that changes the full witness fails before its write queues.
     */
    public static CompletableFuture<Void> observeNativeWrite(ChunkStorage owner, ChunkPos position, CompoundTag tag,
                                                              Supplier<CompletableFuture<Void>> original) {
        var capture = SAVE.get();
        if (capture == null) return original.get();
        if (capture.violation || capture.owner != owner || capture.started || !capture.position.equals(position)
                || !capture.expected.equals(tag)) {
            // Native save catches exceptions. A nested save/event may swallow
            // our refusal, so poison the entire capture until its owner exits.
            capture.violation = true;
            throw new IllegalStateException("Native save changed or reentered the local transaction witness");
        }
        capture.started = true;
        capture.write = Objects.requireNonNull(original.get(), "native store future");
        return capture.write;
    }

    static void requireOwner(ServerLevel level) {
        Objects.requireNonNull(level);
        var capture = SAVE.get();
        if (capture != null) capture.violation = true;
        if (!level.getServer().isSameThread() || !Level.OVERWORLD.equals(level.dimension())
                || level.getServer().overworld() != level || capture != null)
            throw new IllegalStateException("Native persistence requires the owning overworld server thread without reentrancy");
        var storage = ((LivingMinecraftServerAccess) level.getServer()).huntersgates$livingWorldStorage();
        ((LivingLevelStorageAccess) storage).huntersgates$requireLivingWorldLock();
    }

    private static void validateClaims(LivingChunkMapAccess access, List<ChunkAccess> chunks,
                                       List<GenerationChunkHolder> claims) throws IOException {
        for (int index = 0; index < chunks.size(); index++) {
            var chunk = chunks.get(index);
            var holder = claims.get(index);
            if (access.huntersgates$livingHolder(chunk.getPos().toLong()) != holder
                    || holder.getChunkIfPresentUnchecked(ChunkStatus.CARVERS) != chunk
                    || holder.getLatestChunk() != chunk
                    || holder.getGenerationRefCount() <= 0)
                throw new IOException("Retained native chunk changed during persistence at " + chunk.getPos());
        }
    }

    private static <T> T await(CompletableFuture<T> future, String operation, long deadline) throws IOException {
        try {
            long remaining = deadline - System.nanoTime();
            if (remaining <= 0) throw new TimeoutException("Native durability budget exhausted");
            return future.get(remaining, TimeUnit.NANOSECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted during " + operation, interrupted);
        } catch (ExecutionException failed) {
            throw new IOException("Failed during " + operation, failed.getCause());
        } catch (TimeoutException | CancellationException incomplete) {
            // Do not cancel the actual owner's writes. The transaction retains
            // its recovery marker and cannot publish a successful FEATURES.
            throw new IOException("Incomplete " + operation, incomplete);
        }
    }

    private static final class SaveCapture {
        final ChunkStorage owner;
        final ChunkPos position;
        final CompoundTag expected;
        boolean started;
        boolean violation;
        CompletableFuture<Void> write;

        SaveCapture(ChunkStorage owner, ChunkPos position, CompoundTag expected) {
            this.owner = owner;
            this.position = position;
            this.expected = expected;
        }
    }
}
