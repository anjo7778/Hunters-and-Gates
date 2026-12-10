package com.huntersandgates.worldgen;

import com.huntersandgates.HuntersGates;
import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkLevel;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ChunkResult;
import net.minecraft.server.level.ChunkTaskPriorityQueueSorter;
import net.minecraft.server.level.DistanceManager;
import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.thread.BlockableEventLoop;
import net.minecraft.util.thread.ProcessorHandle;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Orders native FEATURES within a saved, bounded city dependency domain.
 *
 * <p>The first FEATURES operation anywhere in the activation apron is suspended,
 * including operations started by normal player chunk loading. The prepared
 * apron reaches CARVERS through native chunk futures, then each writer runs its
 * original FEATURES operation once in coordinate order. Their public futures
 * remain pending until all writers finish: native generation claims consequently
 * keep every modified chunk from unloading or being saved halfway through a batch.
 * Neither the server thread nor a generation worker blocks on another chunk.</p>
 *
 * <p>All mutable state below belongs to the chunk source's main-thread executor.
 * Native operations run on its original worldgen mailbox. The only cross-thread
 * state is the session map and immutable diagnostic snapshots.</p>
 */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class CityGenerationCoordinator {
    private static final int ADMISSION_BATCH = 64;
    private static final int SHUTDOWN_UNLOAD_PASS_BUDGET = 512;
    private static final int SHUTDOWN_MAIN_TASK_BUDGET = 64;
    private static final int DIAGNOSTIC_DOMAINS = 8;
    private static final TicketType<String> TICKET = TicketType.create("huntersgates_city_generation", Comparator.<String>naturalOrder());
    private static final Map<ServerLevel, CityGenerationCoordinator> SESSIONS = new ConcurrentHashMap<>();
    // Shutdown fairness for a recorded native provider; no city batches or
    // replacement generation/session owner are created for these levels.
    private static final Set<ServerLevel> PROVIDER_DRAINING = ConcurrentHashMap.newKeySet();
    // A witnessed native shutdown retry is not a generation session or provider binding.
    private static final Set<ServerLevel> NATIVE_SHUTDOWN_RETRIES = ConcurrentHashMap.newKeySet();
    private static final Set<MinecraftServer> NATIVE_SHUTDOWN_POLLING = ConcurrentHashMap.newKeySet();

    /** Implemented by the optional, version-gated ServerChunkCache mixin. */
    public interface ChunkSourceAccess {
        CompletableFuture<ChunkResult<ChunkAccess>> huntersgates$requestChunk(int x, int z, ChunkStatus status, boolean create);
        DistanceManager huntersgates$distanceManager();
    }

    private enum Phase { DORMANT, PREPARING, WRITING, COMPLETE, FAILED, STOPPED }
    private enum CallPhase { WAITING, QUEUED, RUNNING, FINISHED }

    private final ServerLevel level;
    private final ChunkMap chunkMap;
    private final BlockableEventLoop<Runnable> main;
    private final ProcessorHandle<ChunkTaskPriorityQueueSorter.Message<Runnable>> worldgen;
    private final ChunkSourceAccess source;
    private final List<Batch> batches;
    private final Map<Long, FeatureCall> held = new LinkedHashMap<>();
    private final Map<String, HeldTicket> tickets = new LinkedHashMap<>();
    private long sequence;
    private volatile boolean stopped;
    private boolean draining;
    private volatile Map<String, Object> snapshot = Map.of();

    private CityGenerationCoordinator(ServerLevel level, ChunkMap chunkMap,
            BlockableEventLoop<Runnable> main,
            ProcessorHandle<ChunkTaskPriorityQueueSorter.Message<Runnable>> worldgen,
            List<CityGenerationDomains.Domain> domains) {
        this.level = level;
        this.chunkMap = chunkMap;
        this.main = main;
        this.worldgen = worldgen;
        this.source = (ChunkSourceAccess) level.getChunkSource();
        this.batches = domains.stream().map(Batch::new).toList();
    }

    /** Called only around native FEATURES; absent/legacy plans take their original path. */
    public static CompletableFuture<ChunkAccess> features(ServerLevel level, ChunkMap chunkMap,
            BlockableEventLoop<Runnable> main,
            ProcessorHandle<ChunkTaskPriorityQueueSorter.Message<Runnable>> worldgen,
            GenerationChunkHolder holder, Supplier<CompletableFuture<ChunkAccess>> original) {
        CityGenerationCoordinator prior = SESSIONS.get(level);
        if (prior != null && prior.stopped) return CompletableFuture.failedFuture(new ShutdownCancellation());
        ChunkPos position = holder.getPos();
        CityGenerationCoordinator coordinator;
        if (prior != null) {
            // Keep ownership across the small gap between level-unload subscribers.
            // A running transaction uses the immutable policy that admitted it.
            if (prior.batches.stream().noneMatch(batch -> batch.domain.activates(position.x, position.z))) return original.get();
            coordinator = prior;
        } else {
            var configured = WorldCityServer.coordinatedDomainsFor(level);
            if (configured.isEmpty() || configured.get().isEmpty()) return original.get();
            // Avoid creating a session for ordinary terrain far from every city.
            if (configured.get().stream().noneMatch(domain -> domain.activates(position.x, position.z))) return original.get();
            coordinator = SESSIONS.computeIfAbsent(level,
                    ignored -> new CityGenerationCoordinator(level, chunkMap, main, worldgen, configured.get()));
        }
        FeatureCall call = new FeatureCall(holder, original);
        coordinator.main.execute(() -> {
            try { coordinator.admit(call); }
            catch (Throwable error) { coordinator.failCall(call, error); }
        });
        return call.result;
    }

    /** A bounded, immutable progress record usable by diagnostics without driving generation. */
    public static Map<String, Object> diagnostics(ServerLevel level) {
        CityGenerationCoordinator coordinator = SESSIONS.get(level);
        return coordinator == null ? Map.of("policy", CityGenerationDomains.POLICY, "started_domains", 0)
                : coordinator.snapshot;
    }

    /**
     * Native shutdown removes ordinary tickets before draining chunk work. Reassert
     * only our still-owned status tickets so an active transaction can finish.
     * This runs after removeTicketsOnClosing and before its distance-manager tick.
     */
    public static void retainDrainingTickets(ServerLevel level) {
        com.huntersandgates.city.infrastructure.ModernFeatureCoordinator.retainDrainingTickets(level);
        // Closing fairness follows the actual recognized generator, including secondary
        // dimensions. This does not adopt a world, alter a binding or activate services.
        if(com.huntersandgates.worldgen.provider.CityGenerationProviders.forWorld(level)
                .filter(provider->CityGenerationHookPolicy.providerShutdown(provider.id().toString(),provider.version())).isPresent())
            PROVIDER_DRAINING.add(level);
        CityGenerationCoordinator coordinator = SESSIONS.get(level);
        if (coordinator == null || coordinator.stopped) return;
        coordinator.requireMain();
        coordinator.draining = true;
        for (HeldTicket ticket : coordinator.tickets.values()) coordinator.addNativeTicket(ticket);
        coordinator.publish();
    }

    /**
     * Give native shutdown a chance to poll the chunk main executor between
     * unload passes. Its otherwise-unlimited queue can immediately reschedule
     * a holder with a completed save future but outstanding generation claims;
     * their release is itself queued on that executor. Keep every native unload
     * callback and claim intact, and let the next native drain iteration resume.
     * Ordinary ticks and levels without our draining session keep their budget.
     */
    public static BooleanSupplier limitUnloadPass(ServerLevel level, BooleanSupplier nativeBudget) {
        nativeBudget = com.huntersandgates.city.infrastructure.ModernFeatureCoordinator.limitUnloadPass(level,nativeBudget);
        final BooleanSupplier remainingBudget = nativeBudget;
        CityGenerationCoordinator coordinator = SESSIONS.get(level);
        boolean managed=coordinator!=null&&coordinator.draining&&!coordinator.stopped;
        if(!managed&&!PROVIDER_DRAINING.contains(level))return nativeBudget;
        com.huntersandgates.country.CountryServer.requireThread(level.getServer());
        return CityGenerationNativeBudget.limit(remainingBudget,SHUTDOWN_UNLOAD_PASS_BUDGET);
    }

    /** Records only the actual native retry; the caller returns native readiness unchanged. */
    public static void observedNativeShutdownRetry(ServerLevel level, ChunkHolder holder, long key,
            CompletableFuture<?> saveFutureBefore) {
        MinecraftServer server = level.getServer();
        if (!server.isStopped() || !server.isSameThread() || ownsShutdownDrain(level)
                || holder.getPos().toLong() != key || holder.getGenerationRefCount() <= 0
                || saveFutureBefore != holder.getSaveSyncFuture() || !saveFutureBefore.isDone()
                || saveFutureBefore.isCompletedExceptionally() || saveFutureBefore.isCancelled()) return;
        // Native scheduleUnload checks readiness before pending-map membership. A
        // retry can therefore be real even after that map no longer owns the holder.
        NATIVE_SHUTDOWN_RETRIES.add(level);
    }

    /**
     * Keep ordinary and owned budgets unchanged. During actual unowned shutdown,
     * consult the retry witness on every budget read so the first retry can end
     * its own pass. The counter includes earlier reads but is enforced only after
     * that witness; without one, every original budget result is preserved.
     */
    public static BooleanSupplier limitObservedNativeShutdownPass(ServerLevel level, BooleanSupplier nativeBudget) {
        if (!level.getServer().isStopped() || ownsShutdownDrain(level)) return nativeBudget;
        return new BooleanSupplier() {
            private int remaining = SHUTDOWN_UNLOAD_PASS_BUDGET;
            @Override public boolean getAsBoolean() {
                if (remaining == 0 && NATIVE_SHUTDOWN_RETRIES.contains(level)) return false;
                if (remaining > 0) remaining--;
                return nativeBudget.getAsBoolean();
            }
        };
    }

    private static boolean ownsShutdownDrain(ServerLevel level) {
        CityGenerationCoordinator coordinator = SESSIONS.get(level);
        return (coordinator != null && coordinator.draining && !coordinator.stopped)
                || PROVIDER_DRAINING.contains(level)
                || com.huntersandgates.city.infrastructure.ModernFeatureCoordinator.ownsShutdownDrain(level);
    }

    /**
     * Called by stopServer itself, outside every unload iterator. GameTestServer
     * overrides the ordinary wait method, whose runAllTasks can skip chunk tasks
     * after shutdown's one-millisecond deadline. Only witnessed unowned levels
     * need this fallback; existing session/provider polling keeps its own budget.
     */
    public static void pollObservedNativeShutdownTasks(MinecraftServer server) {
        if (!server.isStopped() || !server.isSameThread() || !NATIVE_SHUTDOWN_POLLING.add(server)) return;
        try {
            for (ServerLevel level : server.getAllLevels()) {
                if (!NATIVE_SHUTDOWN_RETRIES.contains(level) || ownsShutdownDrain(level)) continue;
                for (int i = 0; i < SHUTDOWN_MAIN_TASK_BUDGET; i++) {
                    // Keep native task execution and any nested native managedBlock
                    // intact; only recursive entry into this fallback is suppressed.
                    if (ownsShutdownDrain(level) || !level.getChunkSource().pollTask()) break;
                }
            }
        } finally {
            NATIVE_SHUTDOWN_POLLING.remove(server);
        }
    }

    /**
     * Called at the native wait boundary after every chunk-source tick returns.
     * A finite unload pass can exhaust shutdown's one-millisecond tick deadline,
     * so the ordinary server poll can skip chunk executors entirely. Poll our
     * draining executor here with a finite budget independent of that deadline,
     * outside native unload iterators and without completing any work ourselves.
     */
    public static void pollDrainingTasks(MinecraftServer server) {
        com.huntersandgates.city.infrastructure.ModernFeatureCoordinator.pollDrainingTasks(server);
        for (ServerLevel level : server.getAllLevels()) {
            CityGenerationCoordinator coordinator = SESSIONS.get(level);
            if (coordinator == null || !coordinator.draining || coordinator.stopped) {
                if(PROVIDER_DRAINING.contains(level)){
                    com.huntersandgates.country.CountryServer.requireThread(server);
                    for(int i=0;i<SHUTDOWN_MAIN_TASK_BUDGET&&level.getChunkSource().pollTask();i++){}
                }
                continue;
            }
            coordinator.requireMain();
            for (int i = 0; i < SHUTDOWN_MAIN_TASK_BUDGET; i++) {
                if (!coordinator.main.pollTask()) break;
            }
        }
    }

    /** Emergency unload cancellation; ordinary server stop drains batches first. */
    public static void unload(ServerLevel level) {
        PROVIDER_DRAINING.remove(level);
        NATIVE_SHUTDOWN_RETRIES.remove(level);
        // Keep the stopped session until ServerStopped. Concurrent native callbacks
        // must not create a new coordinator between level-unload event subscribers.
        CityGenerationCoordinator coordinator = SESSIONS.get(level);
        if (coordinator != null) coordinator.stop();
        else {
            CityConstructionProtection.unload(level);
            CityFoundations.unload(level);
        }
    }

    @SubscribeEvent public static void unloaded(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) unload(level);
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) {
        PROVIDER_DRAINING.removeIf(level->level.getServer()==event.getServer());
        NATIVE_SHUTDOWN_RETRIES.removeIf(level->level.getServer()==event.getServer());
        NATIVE_SHUTDOWN_POLLING.remove(event.getServer());
        for (ServerLevel level : List.copyOf(SESSIONS.keySet())) {
            if (level.getServer() == event.getServer()) {
                unload(level);
                SESSIONS.remove(level);
                CityConstructionProtection.unload(level);
                CityFoundations.unload(level);
            }
        }
    }

    /** Only our private cancellation marker can bypass the native fatal-error handler. */
    public static boolean isShutdownCancellation(Throwable error) {
        return unwrap(error) instanceof ShutdownCancellation
                || com.huntersandgates.city.infrastructure.ModernFeatureCoordinator.isShutdownCancellation(error);
    }
    /** Native holder cleanup is also required before propagating a real batch failure. */
    public static boolean isCoordinatorFailure(Throwable error) {
        return unwrap(error) instanceof BatchFailure
                || com.huntersandgates.city.infrastructure.ModernFeatureCoordinator.isCoordinatorFailure(error);
    }

    private void admit(FeatureCall call) {
        requireMain();
        if (stopped) {
            call.result.completeExceptionally(new ShutdownCancellation());
            return;
        }
        try { CityGenerationQuarantineSavedData.requireUsable(level); }
        catch (IllegalStateException quarantined) {
            // No tickets or original work have been admitted for this call. An
            // existing malformed marker must remain untouched as well.
            publish();
            call.result.completeExceptionally(new BatchFailure("City generation world is quarantined", quarantined));
            return;
        }
        call.sequence = ++sequence;
        call.dependencies = batches.stream().filter(batch -> batch.domain.activates(call.x(), call.z())).toList();
        for (Batch batch : call.dependencies) {
            if (batch.phase == Phase.FAILED) {
                call.result.completeExceptionally(batch.failure);
                return;
            }
        }
        if (call.dependencies.stream().allMatch(batch -> batch.phase == Phase.COMPLETE)) {
            // Restored/completed domains no longer impose a gate, but this operation
            // still runs once on the original native mailbox.
            held.put(call.sequence, call);
            holdCallTicket(call);
            execute(call, null);
            return;
        }
        held.put(call.sequence, call);
        holdCallTicket(call);
        for (Batch batch : call.dependencies) {
            if (batch.domain.writes(call.x(), call.z())) {
                if (call.writer != null) throw new IllegalStateException("Overlapping writer domains were not merged");
                call.writer = batch;
                FeatureCall previous = batch.calls.putIfAbsent(call.key(), call);
                if (previous != null) {
                    fail(batch, new IllegalStateException("Duplicate FEATURES claim at " + call.holder.getPos()));
                    finish(call, null, batch.failure);
                    return;
                }
            }
        }
        for (Batch batch : call.dependencies) if (batch.phase == Phase.DORMANT) begin(batch);
        if (call.writer != null) advance(call.writer);
        else maybeReleaseExterior(call);
        publish();
    }

    private void begin(Batch batch) {
        batch.phase = Phase.PREPARING;
        LogUtils.getLogger().info("Preparing native city generation domain {}: {} writers, {} terrain chunks.",
                batch.domain.id(), batch.domain.writers().size(), batch.domain.prepared().size());
        main.execute(() -> admitTerrainTickets(batch));
    }

    private void admitTerrainTickets(Batch batch) {
        if (batch.phase != Phase.PREPARING || stopped) return;
        int limit = Math.min(batch.ticketed + ADMISSION_BATCH, batch.domain.prepared().size());
        try {
            while (batch.ticketed < limit) {
                var coordinate = batch.domain.prepared().get(batch.ticketed++);
                ChunkStatus status = batch.domain.writes(coordinate.x(), coordinate.z()) ? ChunkStatus.FEATURES : ChunkStatus.CARVERS;
                holdTicket(batch.domain.id(), coordinate.key(), status);
            }
            if (batch.ticketed < batch.domain.prepared().size()) main.execute(() -> admitTerrainTickets(batch));
            else main.execute(() -> requestTerrain(batch));
        } catch (Throwable error) { fail(batch, error); }
    }

    private void requestTerrain(Batch batch) {
        if (batch.phase != Phase.PREPARING || stopped) return;
        int limit = Math.min(batch.requested + ADMISSION_BATCH, batch.domain.prepared().size());
        try {
            while (batch.requested < limit) {
                var coordinate = batch.domain.prepared().get(batch.requested++);
                source.huntersgates$requestChunk(coordinate.x(), coordinate.z(), ChunkStatus.CARVERS, true)
                        .whenComplete((result, error) -> main.execute(() -> terrainReady(batch, coordinate, result, error)));
            }
            if (batch.requested < batch.domain.prepared().size()) main.execute(() -> requestTerrain(batch));
            else prepared(batch);
            publish();
        } catch (Throwable error) { fail(batch, error); }
    }

    private void terrainReady(Batch batch, CityGenerationDomains.Coordinate coordinate,
            ChunkResult<ChunkAccess> result, Throwable error) {
        if (batch.phase != Phase.PREPARING || stopped) return;
        if (error != null) { fail(batch, error); return; }
        ChunkAccess chunk = result == null ? null : result.orElse(null);
        if (chunk == null || chunk.getPos().toLong() != coordinate.key()
                || chunk.getPersistedStatus().isBefore(ChunkStatus.CARVERS)) {
            fail(batch, new IllegalStateException("Native terrain preparation did not complete at " + coordinate));
            return;
        }
        if (batch.prepared.putIfAbsent(coordinate.key(), chunk) != null) {
            fail(batch, new IllegalStateException("Duplicate native terrain completion at " + coordinate));
            return;
        }
        batch.preparedCount++;
        prepared(batch);
    }

    private void prepared(Batch batch) {
        if (batch.phase != Phase.PREPARING || batch.requested != batch.domain.prepared().size()
                || batch.prepared.size() != batch.domain.prepared().size()) return;
        try {
            CityGenerationQuarantineSavedData.requireUsable(level);
            long alreadyGenerated = batch.domain.writers().stream()
                    .filter(coordinate -> !batch.prepared.get(coordinate.key()).getPersistedStatus().isBefore(ChunkStatus.FEATURES)).count();
            if (alreadyGenerated != 0 && alreadyGenerated != batch.domain.writers().size()) {
                throw new IllegalStateException("City generation domain " + batch.domain.id()
                        + " contains a partial saved FEATURES batch (" + alreadyGenerated + "/" + batch.domain.writers().size()
                        + "). Existing blocks are preserved; this domain is quarantined and will not be regenerated.");
            }
            if (alreadyGenerated == 0 && batch.prepared.values().stream()
                    .anyMatch(chunk -> !chunk.getPersistedStatus().isBefore(ChunkStatus.FEATURES))) {
                throw new IllegalStateException("City generation domain " + batch.domain.id()
                        + " has saved exterior FEATURES beside unfinished writers. Existing blocks are preserved;"
                        + " this domain is quarantined because its prepared terrain is not a fresh baseline.");
            }
            CityStructureReferenceOracle.prepare(level, batch.domain, Map.copyOf(batch.prepared));
            if (alreadyGenerated == batch.domain.writers().size()) {
                batch.restored = true;
                CityConstructionProtection.release(level, batch.domain);
                CityFoundations.release(level, batch.domain);
                batch.phase = Phase.COMPLETE;
                releaseBatchTickets(batch);
                batch.prepared.clear();
                // These are native loading operations, not new feature placement.
                releaseWaitingCalls();
                batch.calls.clear();
                publish();
                return;
            }
            CityFoundations.prepare(level, batch.domain, Map.copyOf(batch.prepared));
            batch.phase = Phase.WRITING;
            advance(batch);
        } catch (Throwable error) { fail(batch, error); }
    }

    private void advance(Batch batch) {
        if (batch.phase != Phase.WRITING || batch.inFlight != null || stopped) return;
        if (batch.written == batch.domain.writers().size()) { complete(batch); return; }
        var coordinate = batch.domain.writers().get(batch.written);
        if (batch.requestedWriter != batch.written) {
            batch.requestedWriter = batch.written;
            try {
                // This future remains gated until the entire batch completes. The
                // FEATURES interception separately registers its runnable below.
                source.huntersgates$requestChunk(coordinate.x(), coordinate.z(), ChunkStatus.FEATURES, true)
                        .whenComplete((result, error) -> main.execute(() -> {
                            if (batch.phase != Phase.WRITING) return;
                            if (error != null) fail(batch, error);
                            else if (result == null || !result.isSuccess())
                                fail(batch, new IllegalStateException("Native writer request was unloaded at " + coordinate));
                        }));
            } catch (Throwable error) { fail(batch, error); return; }
        }
        FeatureCall call = batch.calls.get(coordinate.key());
        if (call != null && call.phase == CallPhase.WAITING) {
            batch.inFlight = call;
            execute(call, batch);
        }
        publish();
    }

    private void execute(FeatureCall call, Batch batch) {
        if (call.phase != CallPhase.WAITING) return;
        call.phase = CallPhase.QUEUED;
        try { worldgen.tell(ChunkTaskPriorityQueueSorter.message(call.holder, () -> {
            // Unload can cancel a queued operation before it starts. A started
            // native operation is allowed to return before its claims are released.
            synchronized (call) {
                if (call.phase == CallPhase.FINISHED || stopped) return;
                call.phase = CallPhase.RUNNING;
                if (batch != null) batch.nativeStarted = true;
            }
            try {
                call.original.get().whenComplete((chunk, error) -> main.execute(() -> finishNativeSafely(call, batch, chunk, error)));
            } catch (Throwable error) { main.execute(() -> finishNativeSafely(call, batch, null, error)); }
        })); } catch (Throwable error) { failCall(call, error); }
    }

    private void finishNativeSafely(FeatureCall call, Batch batch, ChunkAccess chunk, Throwable error) {
        try { nativeFinished(call, batch, chunk, error); }
        catch (Throwable failure) { failCall(call, failure); }
    }

    private void nativeFinished(FeatureCall call, Batch batch, ChunkAccess chunk, Throwable error) {
        if (call.phase == CallPhase.FINISHED) return;
        if (batch != null) batch.inFlight = null;
        call.nativeReturned = true;
        if (call.pendingFailure != null) {
            quarantineCancelledBatch(batch);
            finish(call, null, call.pendingFailure);
            if (batch != null) releaseBatchResources(batch);
            releaseStoppedResources();
            publish();
            return;
        }
        if (stopped) {
            quarantineCancelledBatch(batch);
            finish(call, null, new ShutdownCancellation());
            if (batch != null) releaseBatchResources(batch);
            releaseStoppedResources();
            publish();
            return;
        }
        if (batch != null && batch.phase == Phase.FAILED) {
            finish(call, null, batch.failure);
            releaseBatchResources(batch);
            publish();
            return;
        }
        if (error != null || chunk == null || chunk.getPos().toLong() != call.key()
                || chunk.getPersistedStatus().isBefore(ChunkStatus.FEATURES)) {
            Throwable failure = error != null ? error : new IllegalStateException("Native FEATURES returned an incomplete chunk at " + call.holder.getPos());
            if (batch != null) fail(batch, failure);
            else finish(call, null, new BatchFailure("Native city activation operation failed", failure));
            return;
        }
        call.generated = chunk;
        if (batch == null) { finish(call, chunk, null); publish(); }
        else {
            batch.written++;
            // RUNNING here means the native work is done but its publication is
            // still held for the batch. No second operation can be scheduled.
            advance(batch);
        }
    }

    private void complete(Batch batch) {
        for (var coordinate : batch.domain.writers()) {
            FeatureCall call = batch.calls.get(coordinate.key());
            if (call == null || call.generated == null) throw new IllegalStateException("Missing completed native writer at " + coordinate);
        }
        CityConstructionProtection.release(level, batch.domain);
        batch.phase = Phase.COMPLETE;
        // Establish COMPLETE before publishing any native futures. Their synchronous
        // dependents may immediately ask for additional chunk generation work.
        for (var coordinate : batch.domain.writers()) {
            FeatureCall call = batch.calls.get(coordinate.key());
            finish(call, call.generated, null);
        }
        releaseBatchResources(batch);
        LogUtils.getLogger().info("Completed native city generation domain {}: {} original FEATURES operations.",
                batch.domain.id(), batch.written);
        releaseWaitingCalls();
        publish();
    }

    private void releaseWaitingCalls() {
        for (FeatureCall call : List.copyOf(held.values())) maybeReleaseExterior(call);
    }

    private void maybeReleaseExterior(FeatureCall call) {
        if (call.phase != CallPhase.WAITING) return;
        for (Batch dependency : call.dependencies) {
            if (dependency.phase == Phase.FAILED) { finish(call, null, dependency.failure); return; }
            if (dependency.phase != Phase.COMPLETE) return;
        }
        execute(call, null);
    }

    private void fail(Batch batch, Throwable error) {
        if (batch.phase == Phase.FAILED || batch.phase == Phase.STOPPED || batch.phase == Phase.COMPLETE) return;
        // The first failing writer can still have CARVERS status after changing
        // blocks. Persist that fact before native claims permit an orderly save.
        quarantine(batch, "failed native batch");
        batch.failure = error instanceof BatchFailure failure ? failure
                : new BatchFailure("Native city generation domain " + batch.domain.id() + " failed", unwrap(error));
        batch.phase = Phase.FAILED;
        LogUtils.getLogger().error("City generation stopped for domain {}: {}", batch.domain.id(), batch.failure.getCause().toString());
        for (FeatureCall call : List.copyOf(held.values())) {
            if (!call.dependencies.contains(batch)) continue;
            synchronized (call) {
                if (call.phase == CallPhase.RUNNING && !call.nativeReturned) continue;
            }
            finish(call, null, batch.failure);
        }
        if (batch.inFlight == null || batch.inFlight.phase == CallPhase.FINISHED) releaseBatchResources(batch);
        publish();
    }

    private void failCall(FeatureCall call, Throwable error) {
        BatchFailure failure = error instanceof BatchFailure owned ? owned : new BatchFailure("Native city FEATURES coordination failed", unwrap(error));
        for (Batch dependency : call.dependencies) fail(dependency, failure);
        synchronized (call) {
            if (call.phase == CallPhase.RUNNING && !call.nativeReturned) return;
        }
        finish(call, null, failure);
        publish();
    }

    private void finish(FeatureCall call, ChunkAccess chunk, Throwable error) {
        synchronized (call) {
            if (call.phase == CallPhase.FINISHED) return;
            // The mailbox can start a QUEUED operation between a caller's state
            // check and this lock. Recheck atomically before releasing its claims.
            if (error != null && call.phase == CallPhase.RUNNING && !call.nativeReturned) {
                quarantineCancelledBatch(call.writer);
                call.pendingFailure = error;
                return;
            }
            call.phase = CallPhase.FINISHED;
        }
        if (error == null) call.result.complete(chunk);
        else call.result.completeExceptionally(error);
        held.remove(call.sequence);
        releaseTicket(callTicket(call));
    }

    private void stop() {
        requireMain();
        if (stopped) return;
        stopped = true;
        if (!held.isEmpty()) LogUtils.getLogger().warn("Cancelling {} city generation operations during forced level unload.", held.size());
        for (Batch batch : batches) {
            if (batch.phase != Phase.COMPLETE && batch.phase != Phase.FAILED) {
                batch.phase = Phase.STOPPED;
                quarantineCancelledBatch(batch);
            }
        }
        for (FeatureCall call : List.copyOf(held.values())) {
            synchronized (call) {
                // A real running operation still owns its native claims. Its
                // completion callback performs cancellation after it returns.
                if (call.phase == CallPhase.RUNNING && !call.nativeReturned) {
                    quarantineCancelledBatch(call.writer);
                    continue;
                }
            }
            finish(call, null, new ShutdownCancellation());
        }
        for (Batch batch : batches) {
            if (batch.inFlight == null || batch.inFlight.phase == CallPhase.FINISHED) releaseBatchResources(batch);
        }
        releaseStoppedResources();
        publish();
    }

    private void quarantineCancelledBatch(Batch batch) {
        if (batch != null && batch.phase == Phase.STOPPED && batch.nativeStarted)
            quarantine(batch, "canceled started batch");
    }
    private void quarantine(Batch batch, String reason) {
        if (!batch.quarantined) {
            CityGenerationQuarantineSavedData.record(level, batch.domain, reason);
            batch.quarantined = true;
        }
    }

    private void releaseStoppedResources() {
        if (stopped && held.isEmpty()) {
            CityConstructionProtection.unload(level);
            CityFoundations.unload(level);
        }
    }

    private void holdCallTicket(FeatureCall call) { holdTicket("call:" + call.sequence, call.key(), ChunkStatus.FEATURES); }
    private String callTicket(FeatureCall call) { return ticketKey("call:" + call.sequence, call.key()); }
    private static String ticketKey(String owner, long coordinate) { return owner + ":" + coordinate; }
    private void holdTicket(String owner, long coordinate, ChunkStatus status) {
        HeldTicket ticket = new HeldTicket(owner, new ChunkPos(coordinate), ChunkLevel.byStatus(status));
        tickets.put(ticketKey(owner, coordinate), ticket);
        addNativeTicket(ticket);
    }
    private void addNativeTicket(HeldTicket ticket) {
        source.huntersgates$distanceManager().addTicket(TICKET, ticket.position, ticket.level, ticket.owner);
    }
    private void releaseTicket(String key) {
        HeldTicket ticket = tickets.remove(key);
        if (ticket != null) source.huntersgates$distanceManager().removeTicket(TICKET, ticket.position, ticket.level, ticket.owner);
    }
    private void releaseBatchTickets(Batch batch) {
        for (var coordinate : batch.domain.prepared()) releaseTicket(ticketKey(batch.domain.id(), coordinate.key()));
    }
    private void releaseBatchResources(Batch batch) {
        releaseBatchTickets(batch);
        batch.prepared.clear();
        batch.calls.clear();
        CityConstructionProtection.release(level, batch.domain);
        CityFoundations.release(level, batch.domain);
    }

    private void publish() {
        List<Map<String, Object>> active = new ArrayList<>();
        int started = 0, complete = 0, failed = 0;
        for (Batch batch : batches) {
            if (batch.phase != Phase.DORMANT) started++;
            if (batch.phase == Phase.COMPLETE) complete++;
            if (batch.phase == Phase.FAILED) failed++;
            if (batch.phase != Phase.DORMANT && active.size() < DIAGNOSTIC_DOMAINS) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("id", batch.domain.id()); row.put("phase", batch.phase.name().toLowerCase(java.util.Locale.ROOT));
                row.put("writers", batch.domain.writers().size()); row.put("prepared_chunks", batch.domain.prepared().size());
                row.put("requested_terrain", batch.requested); row.put("completed_terrain", batch.preparedCount);
                row.put("completed_writers", batch.written); row.put("restored", batch.restored);
                if (batch.phase == Phase.WRITING && batch.written < batch.domain.writers().size()) {
                    var next = batch.domain.writers().get(batch.written); row.put("next_writer", List.of(next.x(), next.z()));
                }
                if (batch.failure != null) row.put("error", batch.failure.getCause().toString());
                active.add(Map.copyOf(row));
            }
        }
        snapshot = Map.of("policy", CityGenerationDomains.POLICY, "started_domains", started,
                "completed_domains", complete, "failed_domains", failed, "held_features", held.size(),
                "held_tickets", tickets.size(), "draining", draining, "stopped", stopped,
                "domains", List.copyOf(active), "omitted_domains", Math.max(0, started - active.size()));
    }

    private void requireMain() {
        if (!level.getServer().isSameThread()) throw new IllegalStateException("City generation coordination requires the server thread");
    }
    private static Throwable unwrap(Throwable error) {
        while (error instanceof CompletionException && error.getCause() != null) error = error.getCause();
        return error;
    }
    private record HeldTicket(String owner, ChunkPos position, int level) {}
    private static final class BatchFailure extends RuntimeException {
        BatchFailure(String message, Throwable cause) { super(message, cause); }
    }
    private static final class ShutdownCancellation extends RuntimeException {
        ShutdownCancellation() { super("City generation cancelled because its level was unloaded", null, false, false); }
    }
    private static final class Batch {
        final CityGenerationDomains.Domain domain;
        final Map<Long, ChunkAccess> prepared = new LinkedHashMap<>();
        final Map<Long, FeatureCall> calls = new LinkedHashMap<>();
        Phase phase = Phase.DORMANT;
        BatchFailure failure;
        FeatureCall inFlight;
        int ticketed, requested, preparedCount, written, requestedWriter = -1;
        volatile boolean nativeStarted;
        boolean restored, quarantined;
        Batch(CityGenerationDomains.Domain domain) { this.domain = domain; }
    }
    private static final class FeatureCall {
        final GenerationChunkHolder holder;
        final Supplier<CompletableFuture<ChunkAccess>> original;
        final CompletableFuture<ChunkAccess> result = new CompletableFuture<>();
        volatile CallPhase phase = CallPhase.WAITING;
        List<Batch> dependencies = List.of();
        Batch writer;
        ChunkAccess generated;
        boolean nativeReturned;
        Throwable pendingFailure;
        long sequence;
        FeatureCall(GenerationChunkHolder holder, Supplier<CompletableFuture<ChunkAccess>> original) {
            this.holder = holder; this.original = original;
        }
        int x() { return holder.getPos().x; }
        int z() { return holder.getPos().z; }
        long key() { return holder.getPos().toLong(); }
    }
}
