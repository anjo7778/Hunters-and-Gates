package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.city.infrastructure.ModernFeatureCoordinator;
import fr.saruki.slrdungeons.content.LandmarkHandler;
import fr.saruki.slrdungeons.content.Landmarks;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.ForkJoinWorkerThread;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkGenerationTask;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ChunkResult;
import net.minecraft.server.level.ChunkTaskPriorityQueue;
import net.minecraft.server.level.ChunkTaskPriorityQueueSorter;
import net.minecraft.server.level.DistanceManager;
import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.Ticket;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.StaticCache2D;
import net.minecraft.util.thread.ProcessorHandle;
import net.minecraft.util.thread.ProcessorMailbox;
import net.minecraft.util.thread.StrictQueue;
import net.minecraft.world.level.ChunkPos;

/** Failure-only reads after the original observation limit is reached.
 * Never requests, joins, refreshes or advances work; the original assertion still fails.
 * Derived from the separately qualified F106 read-only inspector.
 */
final class NativeLandmarkFailureObservation {
    private static final int MAX_SNAPSHOTS = 1, MAX_BYTES = 128 * 1024, MAX_CENTER_TICKETS = 256;
    private static final int MAX_LAYER_FUTURES = 64, MAX_DEPENDENCIES = 1024, MAX_DEPENDENCY_EXAMPLES = 16;
    private static final int MAX_QUEUE_LEVELS = 64, MAX_THREAD_CANDIDATES = 256, MAX_WORKERS = 16, MAX_FRAMES = 12;
    private final GameTestHelper helper;
    private final ServerLevel level;
    private final LandmarkHandler.Data data;
    private final BlockPos at;
    private final Landmarks.Kind kind;
    private final long admissionNanos;
    private final long beganNanos = System.nanoTime();
    private final List<Map<String, Object>> snapshots = new ArrayList<>();
    private boolean emitted;
    private int lastSampleTick = -1;
    private long captureNanos;

    private NativeLandmarkFailureObservation(GameTestHelper helper, LandmarkHandler.Data data,
            BlockPos at, Landmarks.Kind kind, long admissionNanos) {
        this.helper = helper; this.level = helper.getLevel(); this.data = data;
        this.at = at; this.kind = kind; this.admissionNanos = admissionNanos;
    }

    static void failed(GameTestHelper helper, LandmarkHandler.Data data, BlockPos at,
            Landmarks.Kind kind, int observations, int builds, long admissionNanos) {
        // This guard cannot turn the original bound failure into completion.
        if (observations < 2300 || builds != 0) return;
        new NativeLandmarkFailureObservation(helper, data, at, kind, admissionNanos)
                .finish(observations, "before_original_bound_assertion", builds);
    }

    private void finish(int observations, String stage, int builds) {
        if (emitted) return;
        if (lastSampleTick != observations) capture(observations, stage, builds);
        emitted = true;
        try {
            var report = new LinkedHashMap<String, Object>();
            report.put("kind", "read_only_native_landmark_failure_v1");
            report.put("source_commit", bounded(System.getenv("GITHUB_SHA")));
            report.put("scope", "Failure-only observation after the existing bound is reached; original native assertion still fails");
            report.put("terminal_stage", stage);
            report.put("snapshot_limit", MAX_SNAPSHOTS);
            report.put("scheduled_observation_counts", List.of(2300));
            report.put("original_ticket_identity_captured_at_admission", false);
            report.put("original_observation_bound", 2300);
            report.put("original_test_timeout_ticks", 2400);
            report.put("original_sequence_ticks", 2301);
            report.put("snapshot_reads_are_not_atomic", true);
            report.put("ticket_target_status_is_not_future_completion", true);
            report.put("admission_timing_scope", "One passive monotonic timestamp after the original native admission call; observation only, never a pass condition");
            report.put("work_observation_scope", "Failure-only racing reads of existing native objects; two immediate boundary reads do not wait for progress or prove deadlock");
            report.put("boundary_progress_scope", "Any observed change occurs after the original failure predicate was frozen, during diagnostic overhead; not pre-failure throughput or eventual completion");
            report.put("dependency_scan_limit", MAX_DEPENDENCIES);
            report.put("dependency_example_limit", MAX_DEPENDENCY_EXAMPLES);
            report.put("scheduled_layer_scan_limit", MAX_LAYER_FUTURES);
            report.put("worker_limit", MAX_WORKERS);
            report.put("worker_stack_frame_limit", MAX_FRAMES);
            report.put("total_capture_nanos", captureNanos);
            report.put("capture_timing_scope", "Snapshot reads only; excludes setup, serialization and output");
            report.put("snapshots", snapshots);
            String json = new GsonBuilder().setPrettyPrinting().serializeNulls().create().toJson(report) + "\n";
            byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
            if (bytes.length > MAX_BYTES) {
                System.out.println("HG_NATIVE_LANDMARK_FAILURE_UNAVAILABLE byte_limit=" + MAX_BYTES
                        + " actual_bytes=" + bytes.length + " snapshots=" + snapshots.size());
                return;
            }
            // Both canonical runs use these build-directory siblings. This is only diagnostic output;
            // the unchanged always-run collector already uploads modern-native-evidence/.
            try {
                Path cwd = Path.of("").toAbsolutePath().normalize();
                String directory = cwd.getFileName().toString();
                String profile = switch (directory) {
                    case "gametest-world" -> "full";
                    case "gametest-without-society" -> "without-society";
                    default -> null;
                };
                if (profile != null) {
                    Path output = cwd.getParent().resolve("modern-native-evidence");
                    Files.createDirectories(output);
                    Files.write(output.resolve(profile + "-landmark-failure-observation.json"), bytes);
                } else {
                    System.out.println("HG_NATIVE_LANDMARK_FAILURE_FILE_UNAVAILABLE unexpected_working_directory");
                }
            } catch (Exception failure) {
                System.out.println("HG_NATIVE_LANDMARK_FAILURE_FILE_UNAVAILABLE " + error(failure));
            }
            // Called only after the original bound is reached; no successful-path or per-tick I/O.
            System.out.println("HG_NATIVE_LANDMARK_FAILURE_BEGIN");
            System.out.print(json);
            System.out.println("HG_NATIVE_LANDMARK_FAILURE_END");
        } catch (Exception failure) {
            System.out.println("HG_NATIVE_LANDMARK_FAILURE_UNAVAILABLE " + error(failure));
        }
    }

    private void capture(int observations, String stage, int builds) {
        if (snapshots.size() >= MAX_SNAPSHOTS || observations == lastSampleTick) return;
        lastSampleTick = observations;
        long beganRead = System.nanoTime();
        var row = new LinkedHashMap<String, Object>();
        row.put("observation_count", observations);
        row.put("stage", stage);
        row.put("builds", builds);
        row.put("elapsed_nanos_since_failure_observer_creation", beganRead - beganNanos);
        row.put("elapsed_nanos_since_native_admission", beganRead - admissionNanos);
        row.put("game_test_tick", helper.getTick());
        row.put("native_game_time", level.getGameTime());
        row.put("native_server_tick", level.getServer().getTickCount());
        row.put("dimension", bounded(level.dimension().location()));
        row.put("expected_kind", kind.name());
        row.put("expected_position", position(at));
        row.put("pending_kind", read(() -> bounded(field(LandmarkHandler.class, "raising").get(null))));
        row.put("pending_position", read(() -> position((BlockPos)field(LandmarkHandler.class, "raisingAt").get(null))));
        row.put("first_unraised", read(() -> bounded(method(LandmarkHandler.Data.class, "firstUnraised").invoke(data))));
        row.put("saved_kind_position", read(() -> position(data.where(kind))));
        row.put("native_ticket", read(() -> nativeTicket()));
        row.put("level_wide_modern_features", read(() -> ModernFeatureCoordinator.diagnostics(level)));
        row.put("work_boundary_before", read(this::workBoundary));
        var chunks = new ArrayList<Map<String, Object>>();
        ChunkPos center = new ChunkPos(at);
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            int x = center.x + dx, z = center.z + dz;
            var chunk = new LinkedHashMap<String, Object>();
            chunk.put("x", x); chunk.put("z", z);
            chunk.put("full_chunk_now", read(() -> level.getChunkSource().getChunkNow(x, z) != null));
            try {
                ChunkMap map = level.getChunkSource().chunkMap;
                long key = ChunkPos.asLong(x, z);
                ChunkHolder visible = map.getVisibleChunkIfPresent(key);
                ChunkHolder updating = (ChunkHolder)method(ChunkMap.class, "getUpdatingChunkIfPresent", long.class).invoke(map, key);
                chunk.put("visible_holder", holder(visible));
                chunk.put("updating_is_visible_object", updating == visible);
                if (updating != visible) chunk.put("updating_holder", holder(updating));
                chunk.put("existing_generation_work", read(() -> generationWork(updating == null ? visible : updating)));
            } catch (Exception failure) { chunk.put("holder_read_error", error(failure)); }
            chunks.add(chunk);
        }
        row.put("held_region_chunks", chunks);
        row.put("center_existing_dependency_cache", read(this::centerDependencies));
        row.put("native_queues", read(this::queues));
        row.put("actual_worldgen_pool_workers", read(this::workers));
        row.put("work_boundary_after", read(this::workBoundary));
        long elapsed = System.nanoTime() - beganRead;
        row.put("capture_nanos", elapsed); captureNanos += elapsed;
        snapshots.add(row);
    }

    private GenerationChunkHolder centerHolder() throws ReflectiveOperationException {
        return (GenerationChunkHolder)method(ChunkMap.class, "getUpdatingChunkIfPresent", long.class)
                .invoke(level.getChunkSource().chunkMap, new ChunkPos(at).toLong());
    }

    private static ChunkGenerationTask existingTask(GenerationChunkHolder holder) throws ReflectiveOperationException {
        return holder == null ? null : (ChunkGenerationTask)((AtomicReference<?>)field(GenerationChunkHolder.class, "task").get(holder)).get();
    }

    private static Object generationWork(GenerationChunkHolder holder) throws ReflectiveOperationException {
        if (holder == null) return null;
        var row = new LinkedHashMap<String, Object>();
        row.put("highest_allowed_status", bounded(field(GenerationChunkHolder.class, "highestAllowedStatus").get(holder)));
        row.put("started_work", bounded(((AtomicReference<?>)field(GenerationChunkHolder.class, "startedWork").get(holder)).get()));
        ChunkGenerationTask task = existingTask(holder);
        if (task == null) { row.put("task", null); return row; }
        row.put("task_identity_hint", identity(task));
        row.put("target_status", bounded(task.targetStatus));
        row.put("scheduled_status_before", bounded(field(ChunkGenerationTask.class, "scheduledStatus").get(task)));
        row.put("marked_for_cancellation", field(ChunkGenerationTask.class, "markedForCancellation").getBoolean(task));
        row.put("needs_generation", field(ChunkGenerationTask.class, "needsGeneration").getBoolean(task));
        var layer = (List<?>)field(ChunkGenerationTask.class, "scheduledLayer").get(task);
        int size = layer.size(), scanned = 0;
        var states = new LinkedHashMap<String, Integer>();
        for (int i = 0; i < Math.min(size, MAX_LAYER_FUTURES); i++) {
            try { states.merge(existingFuture(layer.get(i)), 1, Integer::sum); scanned++; }
            catch (IndexOutOfBoundsException racingRead) { row.put("layer_changed_during_read", true); break; }
        }
        row.put("layer_size_before", size); row.put("layer_futures_scanned", scanned);
        row.put("layer_scan_truncated", size > scanned); row.put("layer_future_states", states);
        // Native waitForScheduledLayer reads the final existing element; never invoke that mutating method.
        row.put("last_layer_future", size == 0 ? "absent" : read(() -> existingFuture(layer.get(size - 1))));
        row.put("layer_size_after", layer.size());
        row.put("scheduled_status_after", bounded(field(ChunkGenerationTask.class, "scheduledStatus").get(task)));
        row.put("same_task_reference_after", task == existingTask(holder));
        return row;
    }

    private Object centerDependencies() throws ReflectiveOperationException {
        GenerationChunkHolder center = centerHolder();
        ChunkGenerationTask task = existingTask(center);
        if (task == null) return Map.of("task_present", false);
        var cache = (StaticCache2D<?>)field(ChunkGenerationTask.class, "cache").get(task);
        var cells = (Object[])field(StaticCache2D.class, "cache").get(cache);
        var row = new LinkedHashMap<String, Object>();
        row.put("task_present", true); row.put("task_identity_hint", identity(task));
        row.put("min_x", field(StaticCache2D.class, "minX").getInt(cache));
        row.put("min_z", field(StaticCache2D.class, "minZ").getInt(cache));
        row.put("size_x", field(StaticCache2D.class, "sizeX").getInt(cache));
        row.put("size_z", field(StaticCache2D.class, "sizeZ").getInt(cache));
        row.put("existing_cells", cells.length);
        var statuses = new LinkedHashMap<String, Integer>();
        var futureStates = new LinkedHashMap<String, Integer>();
        var examples = new ArrayList<Map<String, Object>>();
        int scanned = Math.min(cells.length, MAX_DEPENDENCIES), incomplete = 0, errors = 0;
        for (int i = 0; i < scanned; i++) {
            if (!(cells[i] instanceof GenerationChunkHolder holder)) { errors++; continue; }
            try {
                var detail = new LinkedHashMap<String, Object>();
                detail.put("x", holder.getPos().x); detail.put("z", holder.getPos().z);
                String status = bounded(holder.getLatestStatus());
                statuses.merge(String.valueOf(status), 1, Integer::sum);
                detail.put("latest_completed_status", status);
                detail.put("persisted_status", bounded(holder.getPersistedStatus()));
                detail.put("started_work", bounded(((AtomicReference<?>)field(GenerationChunkHolder.class, "startedWork").get(holder)).get()));
                detail.put("highest_allowed_status", bounded(field(GenerationChunkHolder.class, "highestAllowedStatus").get(holder)));
                detail.put("generation_reference_count", holder.getGenerationRefCount());
                var futures = new LinkedHashMap<String, String>();
                boolean pending = false;
                for (var pair : holder.getAllFutures()) {
                    String state = existingFuture(pair.getSecond());
                    futures.put(bounded(pair.getFirst()), state); futureStates.merge(state, 1, Integer::sum);
                    if (!state.equals("completed_success") && !state.equals("absent")) pending = true;
                }
                if (pending) {
                    incomplete++;
                    if (examples.size() < MAX_DEPENDENCY_EXAMPLES) { detail.put("existing_generation_futures", futures); examples.add(detail); }
                }
            } catch (Exception racingRead) { errors++; }
        }
        row.put("cells_scanned", scanned); row.put("scan_truncated", cells.length > scanned);
        row.put("cell_read_errors", errors); row.put("latest_completed_status_counts", statuses);
        row.put("existing_future_state_counts", futureStates); row.put("cells_with_pending_or_unsuccessful_future", incomplete);
        row.put("first_incomplete_examples", examples); row.put("incomplete_examples_omitted", Math.max(0, incomplete - examples.size()));
        row.put("same_center_task_reference_after", task == existingTask(center));
        return row;
    }

    private Object workBoundary() throws ReflectiveOperationException {
        var map = level.getChunkSource().chunkMap;
        var row = new LinkedHashMap<String, Object>();
        row.put("nano_time", System.nanoTime());
        row.put("pending_generation_tasks", ((List<?>)field(ChunkMap.class, "pendingGenerationTasks").get(map)).size());
        row.put("center_generation_work", generationWork(centerHolder()));
        Object executor = worldgenDispatcher();
        row.put("worldgen_dispatcher_class", executor == null ? null : bounded(executor.getClass().getName()));
        if (executor instanceof ForkJoinPool pool) {
            row.put("pool_identity_hint", identity(pool)); row.put("pool_shared_beyond_this_landmark", true);
            row.put("parallelism", pool.getParallelism()); row.put("pool_size", pool.getPoolSize());
            row.put("active_thread_estimate", pool.getActiveThreadCount()); row.put("running_thread_estimate", pool.getRunningThreadCount());
            row.put("queued_task_estimate", pool.getQueuedTaskCount()); row.put("queued_submission_estimate", pool.getQueuedSubmissionCount());
            row.put("steal_count_estimate", pool.getStealCount()); row.put("quiescent_estimate", pool.isQuiescent());
            row.put("shutdown", pool.isShutdown()); row.put("terminated", pool.isTerminated());
        }
        return row;
    }

    private ChunkTaskPriorityQueueSorter sorter() throws ReflectiveOperationException {
        return (ChunkTaskPriorityQueueSorter)field(ChunkMap.class, "queueSorter").get(level.getChunkSource().chunkMap);
    }

    private Object worldgenDispatcher() throws ReflectiveOperationException {
        var queues = (Map<?, ?>)field(ChunkTaskPriorityQueueSorter.class, "queues").get(sorter());
        int scanned = 0;
        for (Object key : queues.keySet()) {
            if (scanned++ == 8) break;
            if (key instanceof ProcessorMailbox<?> mailbox && "worldgen".equals(mailbox.name()))
                return field(ProcessorMailbox.class, "dispatcher").get(mailbox);
        }
        return null;
    }

    private Object queues() throws ReflectiveOperationException {
        var sorter = sorter();
        var row = new LinkedHashMap<String, Object>();
        row.put("sorter_mailbox", mailbox((ProcessorMailbox<?>)field(ChunkTaskPriorityQueueSorter.class, "mailbox").get(sorter)));
        var queues = (Map<?, ?>)field(ChunkTaskPriorityQueueSorter.class, "queues").get(sorter);
        var detail = new ArrayList<Map<String, Object>>();
        for (var entry : queues.entrySet()) {
            if (detail.size() == 8) break;
            var item = new LinkedHashMap<String, Object>();
            item.put("processor", entry.getKey() instanceof ProcessorHandle<?> handle ? bounded(handle.name()) : "unknown");
            if (entry.getKey() instanceof ProcessorMailbox<?> mailbox) item.put("mailbox", mailbox(mailbox));
            Object queue = entry.getValue();
            item.put("first_priority", field(ChunkTaskPriorityQueue.class, "firstQueue").getInt(queue));
            item.put("max_tasks", field(ChunkTaskPriorityQueue.class, "maxTasks").getInt(queue));
            var levels = (List<?>)field(ChunkTaskPriorityQueue.class, "taskQueue").get(queue);
            var sizes = new ArrayList<Integer>();
            for (int i = 0; i < Math.min(levels.size(), MAX_QUEUE_LEVELS); i++) sizes.add(((Map<?, ?>)levels.get(i)).size());
            item.put("queued_chunk_key_counts_by_priority", sizes);
            item.put("priority_levels", levels.size()); item.put("priority_scan_truncated", levels.size() > sizes.size());
            detail.add(item);
        }
        row.put("queues", detail); row.put("queue_count", queues.size()); row.put("queue_scan_truncated", queues.size() > detail.size());
        return row;
    }

    private static Object mailbox(ProcessorMailbox<?> mailbox) throws ReflectiveOperationException {
        var row = new LinkedHashMap<String, Object>();
        int state = ((AtomicInteger)field(ProcessorMailbox.class, "status").get(mailbox)).get();
        row.put("name", bounded(mailbox.name())); row.put("closed_bit", (state & 1) != 0); row.put("scheduled_bit", (state & 2) != 0);
        Object queue = field(ProcessorMailbox.class, "queue").get(mailbox);
        row.put("queue_class", bounded(queue.getClass().getName()));
        // Only FixedPriorityQueue has an already-maintained atomic count. ConcurrentLinkedQueue.size traverses without a fixed bound.
        if (queue instanceof StrictQueue.FixedPriorityQueue priority) row.put("atomic_queued_count", priority.size());
        else row.put("queue_count_omitted", "No constant-size native counter; no queue traversal or mutation performed");
        return row;
    }

    private Object workers() throws ReflectiveOperationException {
        Object executor = worldgenDispatcher();
        if (!(executor instanceof ForkJoinPool pool)) return Map.of("pool_available", false);
        ThreadGroup group = Thread.currentThread().getThreadGroup();
        int parents = 0;
        while (group.getParent() != null && parents++ < 16) group = group.getParent();
        Thread[] candidates = new Thread[MAX_THREAD_CANDIDATES];
        int found = group.enumerate(candidates, true), matched = 0;
        var ids = new ArrayList<Long>();
        for (Thread thread : candidates) if (thread instanceof ForkJoinWorkerThread worker && worker.getPool() == pool) {
            matched++;
            if (ids.size() < MAX_WORKERS) ids.add(worker.threadId());
        }
        var row = new LinkedHashMap<String, Object>();
        row.put("pool_available", true); row.put("pool_identity_hint", identity(pool));
        row.put("enumeration_capacity", MAX_THREAD_CANDIDATES); row.put("enumerated_threads", found);
        row.put("enumeration_may_be_truncated", found == candidates.length || group.getParent() != null);
        row.put("matched_pool_workers", matched); row.put("worker_details_omitted", Math.max(0, matched - ids.size()));
        var details = new ArrayList<Map<String, Object>>();
        var info = ManagementFactory.getThreadMXBean().getThreadInfo(ids.stream().mapToLong(Long::longValue).toArray(), MAX_FRAMES);
        for (int i = 0; i < info.length; i++) {
            var item = new LinkedHashMap<String, Object>(); item.put("thread_id", ids.get(i));
            if (info[i] == null) item.put("terminated_before_read", true);
            else {
                item.put("name", bounded(info[i].getThreadName())); item.put("state", info[i].getThreadState().name());
                item.put("lock_name", bounded(info[i].getLockName())); item.put("lock_owner_id", info[i].getLockOwnerId());
                item.put("blocked_count", info[i].getBlockedCount()); item.put("waited_count", info[i].getWaitedCount());
                var frames = new ArrayList<String>();
                for (var frame : info[i].getStackTrace()) frames.add(bounded(frame));
                item.put("frames", frames); item.put("frames_may_be_truncated", frames.size() == MAX_FRAMES);
            }
            details.add(item);
        }
        row.put("workers", details);
        return row;
    }

    private static String identity(Object object) { return Integer.toUnsignedString(System.identityHashCode(object)); }
    private static String existingFuture(Object value) {
        if (value == null) return "absent";
        if (!(value instanceof CompletableFuture<?> future)) return "unexpected_future_type";
        if (!future.isDone()) return "pending";
        try {
            Object result = future.getNow(null);
            return result == null ? "completed_null" : result instanceof ChunkResult<?> chunk
                    ? chunk.isSuccess() ? "completed_success" : "completed_unavailable" : "completed_other";
        } catch (Exception failure) { return "completed_exception:" + error(failure); }
    }

    private Map<String, Object> nativeTicket() throws ReflectiveOperationException {
        var manager = (DistanceManager)field(ServerChunkCache.class, "distanceManager").get(level.getChunkSource());
        var tickets = (Map<?, ?>)field(DistanceManager.class, "tickets").get(manager);
        var nativeType = (TicketType<?>)field(LandmarkHandler.class, "TICKET").get(null);
        ChunkPos center = new ChunkPos(at);
        Object existing = tickets.get(center.toLong()); // Never DistanceManager.getTickets(): that would create a set.
        Field keyField = field(Ticket.class, "key");
        var matches = new ArrayList<Ticket<?>>();
        int scanned = 0;
        boolean truncated = false;
        if (existing instanceof Iterable<?> entries) for (Object entry : entries) {
            if (scanned == MAX_CENTER_TICKETS) { truncated = true; break; }
            scanned++;
            if (entry instanceof Ticket<?> ticket && ticket.getType() == nativeType
                    && center.equals(keyField.get(ticket))) matches.add(ticket);
        }
        var result = new LinkedHashMap<String, Object>();
        result.put("center_x", center.x); result.put("center_z", center.z);
        result.put("native_type", bounded(nativeType)); result.put("native_timeout_ticks", nativeType.timeout());
        result.put("center_tickets_scanned", scanned); result.put("center_scan_truncated", truncated);
        result.put("exact_native_type_and_key_matches", matches.size());
        var detail = new ArrayList<Map<String, Object>>();
        for (Ticket<?> ticket : matches.subList(0, Math.min(16, matches.size()))) {
            var item = new LinkedHashMap<String, Object>();
            item.put("object_identity_hint", Integer.toUnsignedString(System.identityHashCode(ticket)));
            item.put("ticket_level", ticket.getTicketLevel());
            item.put("force_ticks", ticket.isForceTicks());
            item.put("native_description", bounded(ticket));
            detail.add(item);
        }
        result.put("matches", detail);
        result.put("matching_details_omitted", Math.max(0, matches.size() - detail.size()));
        return result;
    }

    private static Object holder(ChunkHolder holder) {
        if (holder == null) return null;
        var row = new LinkedHashMap<String, Object>();
        row.put("object_identity_hint", Integer.toUnsignedString(System.identityHashCode(holder)));
        row.put("ticket_level", holder.getTicketLevel());
        row.put("queue_level", holder.getQueueLevel());
        row.put("generation_reference_count", holder.getGenerationRefCount());
        row.put("ticket_target_full_status", bounded(holder.getFullStatus()));
        row.put("latest_completed_generation_status", read(() -> bounded(holder.getLatestStatus())));
        row.put("persisted_status", read(() -> bounded(holder.getPersistedStatus())));
        row.put("full_future", future(holder.getFullChunkFuture()));
        row.put("ticking_future", future(holder.getTickingChunkFuture()));
        row.put("entity_ticking_future", future(holder.getEntityTickingChunkFuture()));
        var generation = new LinkedHashMap<String, Object>();
        // Native getAllFutures only copies the existing status/future references; it creates no future or work.
        for (var pair : holder.getAllFutures()) generation.put(bounded(pair.getFirst()), future(pair.getSecond()));
        row.put("existing_generation_futures", generation);
        return row;
    }

    private static String future(CompletableFuture<? extends ChunkResult<?>> future) {
        if (future == null) return "absent";
        if (!future.isDone()) return "pending";
        try {
            ChunkResult<?> result = future.getNow(null); // Nonblocking even if the existing future completed exceptionally.
            return result == null ? "completed_null" : result.isSuccess() ? "completed_success" : "completed_unavailable";
        } catch (Exception failure) { return "completed_exception:" + error(failure); }
    }

    @FunctionalInterface private interface Read { Object get() throws Exception; }
    private static Object read(Read read) {
        try { return read.get(); } catch (Exception failure) { return Map.of("read_error", error(failure)); }
    }
    private static Object position(BlockPos position) {
        return position == null ? null : Map.of("x", position.getX(), "y", position.getY(), "z", position.getZ());
    }
    private static String bounded(Object value) {
        if (value == null) return null;
        String text = String.valueOf(value);
        return text.length() <= 160 ? text : text.substring(0, 160) + "[omitted]";
    }
    private static String error(Exception failure) { return bounded(failure.getClass().getName()); }
    private static Field field(Class<?> type, String name) throws ReflectiveOperationException {
        Field field = type.getDeclaredField(name); field.setAccessible(true); return field;
    }
    private static Method method(Class<?> type, String name, Class<?>... arguments) throws ReflectiveOperationException {
        Method method = type.getDeclaredMethod(name, arguments); method.setAccessible(true); return method;
    }
}
