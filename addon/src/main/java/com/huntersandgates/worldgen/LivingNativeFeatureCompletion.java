package com.huntersandgates.worldgen;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.worldgen.living.mixin.LivingChunkMapAccess;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ChunkTaskPriorityQueueSorter;
import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.thread.BlockableEventLoop;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Native worker/status/save completion owner for one admitted local writer.
 * The caller must already own the preparation tickets and exclusive mutation
 * scheduling for the exact radius-eight envelope. Generation claims prevent
 * unload; they do not substitute for that scheduling or intercept mutations.
 *
 * <p>This bridge runs the supplied native operation on ChunkMap's actual
 * worldgen mailbox, verifies through the real ChunkStep publication hook,
 * transfers the journal to the server thread, and uses the native save owner
 * before committing the schedule and publishing a result. No world profile,
 * generation interception, automatic admission or expanded-city activation
 * calls this entry point. Only the native qualification fixture opts in.</p>
 */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class LivingNativeFeatureCompletion {
    @FunctionalInterface
    public interface NativeOperation {
        CompletableFuture<ChunkAccess> run(LivingLocalFeatureGuard guard);
    }

    private static final Map<ServerLevel, Call> ACTIVE = new ConcurrentHashMap<>();
    private static final Map<ServerLevel, Throwable> FAILED = new ConcurrentHashMap<>();
    private static final Set<MinecraftServer> DRAINING = ConcurrentHashMap.newKeySet();
    private static final ThreadLocal<Call> WORKER = new ThreadLocal<>();

    private LivingNativeFeatureCompletion() {}

    /**
     * Admit exactly one already-claimed origin. Invalid input is rejected before
     * execution. Once dispatched, any failure closes the scheduling session.
     * The returned future is a copy: external cancellation or completion cannot
     * release the private native claims or report a durable scheduler commit.
     */
    public static CompletableFuture<ChunkAccess> submit(ServerLevel level, CitySitePlan geometry,
            LivingLocalSchedule schedule, LivingLocalSchedule.Claim claim,
            Map<Long, ? extends ChunkAccess> retained, NativeOperation original) throws IOException {
        Objects.requireNonNull(level);
        Objects.requireNonNull(geometry);
        Objects.requireNonNull(schedule);
        Objects.requireNonNull(retained);
        Objects.requireNonNull(original);
        requireMain(level);
        if (!level.getServer().isRunning() || DRAINING.contains(level.getServer()))
            throw new IllegalStateException("Native local completion is draining for server shutdown");
        schedule.requireClaim(claim);
        if (!Level.OVERWORLD.equals(level.dimension()) || level.getServer().overworld() != level)
            throw new IllegalArgumentException("Local native completion requires the active overworld");
        LivingNativeChunkPersistence.requireOwner(level);
        if (FAILED.containsKey(level))
            throw new IllegalStateException("Local native completion session failed", FAILED.get(level));
        if (ACTIVE.containsKey(level))
            throw new IllegalStateException("Another native local writer still owns this world");
        if (retained.size() != LivingLocalFeatureTransaction.PREPARED_COUNT)
            throw new IllegalArgumentException("Native completion requires all 289 prepared holders");
        var origin = retained.get(claim.origin().key());
        if (origin == null || origin.getPos().toLong() != claim.origin().key()
                || origin.getPersistedStatus() != ChunkStatus.CARVERS)
            throw new IllegalArgumentException("The claimed native origin is not its exact CARVERS chunk");
        Path data = level.getServer().getWorldPath(LevelResource.ROOT).resolve("data");
        LivingLocalWriteJournal.requireClean(data);
        var call = new Call(level, geometry, schedule, claim, origin, retained, original, data);
        try {
            call.acquire();
            if (ACTIVE.putIfAbsent(level, call) != null)
                throw new IllegalStateException("Concurrent native local writer admission");
            call.access.huntersgates$livingWorldgenMailbox().tell(
                    ChunkTaskPriorityQueueSorter.message(call.originHolder, call::execute));
        } catch (RuntimeException | Error failure) {
            ACTIVE.remove(level, call);
            call.release();
            throw failure;
        }
        return call.result.copy();
    }

    /** Called only by the exact native ChunkStep.apply hook; dormant otherwise. */
    public static void enteredNativeStep(ServerLevel level, ChunkStatus target, ChunkAccess chunk) {
        var call = WORKER.get();
        if (call == null) return;
        if (call.entered || call.level != level || target != ChunkStatus.FEATURES || chunk != call.origin)
            throw new IllegalStateException("Unexpected nested or foreign native local generation step");
        call.entered = true;
    }

    /** Runs inside Minecraft immediately before it installs the actual status. */
    public static void beforeNativePublication(ChunkStatus target, ChunkAccess chunk) {
        var call = WORKER.get();
        if (call == null) return;
        if (!call.entered || call.verified || target != ChunkStatus.FEATURES || chunk != call.origin)
            throw new IllegalStateException("Foreign or repeated native local publication");
        call.transaction.verifyBeforeStatusPublication();
        call.verified = true;
    }

    /** Called before vanilla removes tickets and drains its native holders. */
    public static void beginDrain(MinecraftServer server) {
        if (ACTIVE.keySet().stream().noneMatch(level -> level.getServer() == server)) return;
        if (!server.isSameThread()) throw new IllegalStateException("Native drain requires its server thread");
        DRAINING.add(server);
    }

    /**
     * The native shutdown loop gives each iteration only one millisecond.
     * Poll its chunk-source executor directly so expired tick deadlines cannot
     * starve the callback that releases our generation refs. Those refs keep
     * vanilla ChunkMap.hasWork true until the actual worker has returned.
     */
    public static void pollDraining(MinecraftServer server) {
        if (!DRAINING.contains(server)) return;
        if (!server.isSameThread()) throw new IllegalStateException("Native drain requires its server thread");
        for (var call : List.copyOf(ACTIVE.values())) if (call.level.getServer() == server)
            for (int remaining = 64; remaining > 0 && call.main.pollTask(); remaining--) { }
    }

    @SubscribeEvent
    public static void unloaded(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            var call = ACTIVE.get(level);
            if (call != null) {
                requireMain(level);
                // Never release claims underneath a still-running native task.
                call.cancelled = true;
                FAILED.putIfAbsent(level, new IllegalStateException("Local native writer interrupted by level unload"));
            }
        }
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        // Do not drop a still-running call. Its original callback owns release.
        FAILED.keySet().removeIf(level -> level.getServer() == event.getServer() && !ACTIVE.containsKey(level));
        if (ACTIVE.keySet().stream().noneMatch(level -> level.getServer() == event.getServer()))
            DRAINING.remove(event.getServer());
    }

    private static void requireMain(ServerLevel level) {
        if (!level.getServer().isSameThread())
            throw new IllegalStateException("Native local completion requires its owning server thread");
    }

    private static Throwable unwrap(Throwable failure) {
        while (failure instanceof CompletionException && failure.getCause() != null) failure = failure.getCause();
        return failure;
    }

    private static final class Call {
        final ServerLevel level;
        final CitySitePlan geometry;
        final LivingLocalSchedule schedule;
        final LivingLocalSchedule.Claim claim;
        final ChunkAccess origin;
        final Map<Long, ChunkAccess> retained;
        final NativeOperation original;
        final Path data;
        final Thread serverThread = Thread.currentThread();
        final ChunkMap chunkMap;
        final LivingChunkMapAccess access;
        final BlockableEventLoop<Runnable> main;
        final List<GenerationChunkHolder> holders = new ArrayList<>();
        final CompletableFuture<ChunkAccess> result = new CompletableFuture<>();
        GenerationChunkHolder originHolder;
        LivingLocalFeatureTransaction transaction;
        boolean entered, verified, handedOff, released;
        volatile boolean cancelled;

        Call(ServerLevel level, CitySitePlan geometry, LivingLocalSchedule schedule, LivingLocalSchedule.Claim claim,
                ChunkAccess origin, Map<Long, ? extends ChunkAccess> retained, NativeOperation original, Path data) {
            this.level = level;
            this.geometry = geometry;
            this.schedule = schedule;
            this.claim = claim;
            this.origin = origin;
            this.retained = Map.copyOf(retained);
            this.original = original;
            this.data = data;
            this.chunkMap = level.getChunkSource().chunkMap;
            this.access = (LivingChunkMapAccess) chunkMap;
            this.main = access.huntersgates$livingMainThreadExecutor();
        }

        void acquire() {
            for (int dz = -8; dz <= 8; dz++) for (int dx = -8; dx <= 8; dx++) {
                int x = Math.addExact(origin.getPos().x, dx), z = Math.addExact(origin.getPos().z, dz);
                long key = net.minecraft.world.level.ChunkPos.asLong(x, z);
                var chunk = retained.get(key);
                var holder = access.huntersgates$livingHolder(key);
                if (chunk == null || chunk.getPos().toLong() != key || holder == null
                        || holder.getChunkIfPresentUnchecked(ChunkStatus.CARVERS) != chunk
                        || holder.getLatestChunk() != chunk)
                    throw new IllegalArgumentException("Preparation is not the actual retained native holder at " + x + "," + z);
                var acquired = chunkMap.acquireGeneration(key);
                holders.add(acquired);
                if (acquired != holder) throw new IllegalStateException("Native holder changed during acquisition");
                if (key == origin.getPos().toLong()) originHolder = acquired;
            }
        }

        void verifyHolders() {
            for (var holder : holders) {
                long key = holder.getPos().toLong();
                if (access.huntersgates$livingHolder(key) != holder || holder.getGenerationRefCount() <= 0
                        || holder.getChunkIfPresentUnchecked(ChunkStatus.CARVERS) != retained.get(key)
                        || holder.getLatestChunk() != retained.get(key))
                    throw new IllegalStateException("Retained native holder changed before durable completion");
            }
        }

        void execute() {
            CompletableFuture<ChunkAccess> nativeFuture = null;
            Throwable failed = null;
            try {
                if (Thread.currentThread() == serverThread || WORKER.get() != null || cancelled)
                    throw new IllegalStateException("Native local callback has an invalid worker or cancelled owner");
                transaction = LivingLocalFeatureTransaction.begin(data, geometry, origin, retained);
                WORKER.set(this);
                nativeFuture = Objects.requireNonNull(original.run(transaction.guard()), "Missing native FEATURES future");
                // Pinned 1.21.1 FEATURES is synchronous. An unreviewed async
                // decorator cannot inherit this thread's mutation permission.
                if (!nativeFuture.isDone())
                    throw new IllegalStateException("Asynchronous native FEATURES requires a separately qualified scope");
                var chunk = nativeFuture.join();
                if (!entered || !verified || chunk != origin || chunk.getPersistedStatus() != ChunkStatus.FEATURES)
                    throw new IllegalStateException("Native FEATURES did not pass its exact prepublication hook");
                transaction.handoffTo(serverThread);
                handedOff = true;
            } catch (Throwable failure) {
                failed = unwrap(failure);
                if (transaction != null && !handedOff) {
                    try { transaction.close(); }
                    catch (Throwable closeFailure) { failed.addSuppressed(closeFailure); }
                }
            } finally {
                if (WORKER.get() == this) WORKER.remove();
            }
            final Throwable workerFailure = failed;
            // Even a rejected asynchronous provider keeps all claims until its
            // actual callback ends. A consumer cancelling its copy changes none
            // of this private native lifetime.
            if (nativeFuture != null && !nativeFuture.isDone()) {
                nativeFuture.whenComplete((chunk, error) -> main.execute(() -> finish(workerFailure)));
            } else main.execute(() -> finish(workerFailure));
        }

        void finish(Throwable failure) {
            requireMain(level);
            try {
                if (failure != null) throw new CompletionException(failure);
                if (cancelled || ACTIVE.get(level) != this)
                    throw new IllegalStateException("Native local completion owner was interrupted");
                schedule.requireClaim(claim);
                verifyHolders();
                transaction.commit(affected -> LivingNativeChunkPersistence.flushAndVerify(level, geometry, origin.getPos(), affected));
                // Cleanup before notifying inline future listeners, which may
                // immediately admit the next writer. The caller still owns
                // its preparation tickets and original native generation call.
                release();
                ACTIVE.remove(level, this);
                schedule.committed(claim);
                result.complete(origin);
            } catch (Throwable error) {
                var cause = unwrap(error);
                if (handedOff) {
                    try { transaction.close(); }
                    catch (Throwable closeFailure) { cause.addSuppressed(closeFailure); }
                }
                FAILED.putIfAbsent(level, cause);
                try { schedule.failed(claim); }
                catch (Throwable scheduleFailure) { cause.addSuppressed(scheduleFailure); }
                result.completeExceptionally(cause);
            } finally {
                try { release(); }
                finally { ACTIVE.remove(level, this); }
            }
        }

        void release() {
            requireMain(level);
            if (released) return;
            released = true;
            for (int i = holders.size() - 1; i >= 0; i--) chunkMap.releaseGeneration(holders.get(i));
            holders.clear();
        }
    }
}
