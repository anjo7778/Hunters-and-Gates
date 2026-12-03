package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.city.infrastructure.ModernFeatureCoordinator;
import fr.saruki.slrdungeons.content.LandmarkHandler;
import fr.saruki.slrdungeons.content.Landmarks;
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
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ChunkResult;
import net.minecraft.server.level.DistanceManager;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.Ticket;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;

/** Diagnostic-only reads of existing native state; never requests, joins, refreshes or advances work. */
final class NativeLandmarkPendingObservation {
    private static final List<Integer> SAMPLE_TICKS = List.of(0, 1, 128, 512, 1024, 2048, 2299, 2300);
    private static final int MAX_SNAPSHOTS = 9, MAX_BYTES = 1024 * 1024, MAX_CENTER_TICKETS = 256;
    private final GameTestHelper helper;
    private final ServerLevel level;
    private final LandmarkHandler.Data data;
    private final BlockPos at;
    private final Landmarks.Kind kind;
    private final long beganNanos = System.nanoTime();
    private final List<Map<String, Object>> snapshots = new ArrayList<>();
    private Ticket<?> originalTicket;
    private boolean originalCaptureAttempted, emitted;
    private int lastSampleTick = -1;
    private long captureNanos;

    NativeLandmarkPendingObservation(GameTestHelper helper, LandmarkHandler.Data data,
            BlockPos at, Landmarks.Kind kind) {
        this.helper = helper; this.level = helper.getLevel(); this.data = data;
        this.at = at; this.kind = kind;
        capture(0, "after_original_native_admission_assertions", 0, true);
    }

    void waiting(int observations, int builds) {
        if (!emitted && SAMPLE_TICKS.contains(observations)) capture(observations, "waiting", builds, false);
    }

    void finish(int observations, String stage, int builds) {
        if (emitted) return;
        if (lastSampleTick != observations) capture(observations, stage, builds, false);
        emitted = true;
        try {
            var report = new LinkedHashMap<String, Object>();
            report.put("kind", "read_only_native_landmark_pending_v1");
            report.put("source_commit", bounded(System.getenv("GITHUB_SHA")));
            report.put("scope", "Diagnostic component observation; original native assertions remain authoritative");
            report.put("terminal_stage", stage);
            report.put("snapshot_limit", MAX_SNAPSHOTS);
            report.put("scheduled_observation_counts", SAMPLE_TICKS);
            report.put("original_observation_bound", 2300);
            report.put("original_test_timeout_ticks", 2400);
            report.put("original_sequence_ticks", 2301);
            report.put("snapshot_reads_are_not_atomic", true);
            report.put("ticket_target_status_is_not_future_completion", true);
            report.put("total_capture_nanos", captureNanos);
            report.put("snapshots", snapshots);
            String json = new GsonBuilder().setPrettyPrinting().serializeNulls().create().toJson(report) + "\n";
            byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
            if (bytes.length > MAX_BYTES) {
                System.out.println("HG_NATIVE_LANDMARK_PENDING_UNAVAILABLE byte_limit=" + MAX_BYTES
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
                    Files.write(output.resolve(profile + "-landmark-pending-observations.json"), bytes);
                } else {
                    System.out.println("HG_NATIVE_LANDMARK_PENDING_FILE_UNAVAILABLE unexpected_working_directory");
                }
            } catch (Exception failure) {
                System.out.println("HG_NATIVE_LANDMARK_PENDING_FILE_UNAVAILABLE " + error(failure));
            }
            // Deferred until the original completion/bound assertion or cleanup; no per-tick I/O.
            System.out.println("HG_NATIVE_LANDMARK_PENDING_BEGIN");
            System.out.print(json);
            System.out.println("HG_NATIVE_LANDMARK_PENDING_END");
        } catch (Exception failure) {
            System.out.println("HG_NATIVE_LANDMARK_PENDING_UNAVAILABLE " + error(failure));
        }
    }

    private void capture(int observations, String stage, int builds, boolean captureOriginal) {
        if (snapshots.size() >= MAX_SNAPSHOTS || observations == lastSampleTick) return;
        lastSampleTick = observations;
        long beganRead = System.nanoTime();
        var row = new LinkedHashMap<String, Object>();
        row.put("observation_count", observations);
        row.put("stage", stage);
        row.put("builds", builds);
        row.put("elapsed_nanos_at_read_start", beganRead - beganNanos);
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
        row.put("native_ticket", read(() -> nativeTicket(captureOriginal)));
        row.put("level_wide_modern_features", read(() -> ModernFeatureCoordinator.diagnostics(level)));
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
            } catch (Exception failure) { chunk.put("holder_read_error", error(failure)); }
            chunks.add(chunk);
        }
        row.put("held_region_chunks", chunks);
        long elapsed = System.nanoTime() - beganRead;
        row.put("capture_nanos", elapsed); captureNanos += elapsed;
        snapshots.add(row);
    }

    private Map<String, Object> nativeTicket(boolean captureOriginal) throws ReflectiveOperationException {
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
        if (captureOriginal) {
            originalCaptureAttempted = true;
            if (!truncated && matches.size() == 1) originalTicket = matches.getFirst();
        }
        var result = new LinkedHashMap<String, Object>();
        result.put("center_x", center.x); result.put("center_z", center.z);
        result.put("native_type", bounded(nativeType)); result.put("native_timeout_ticks", nativeType.timeout());
        result.put("center_tickets_scanned", scanned); result.put("center_scan_truncated", truncated);
        result.put("exact_native_type_and_key_matches", matches.size());
        result.put("original_capture_attempted", originalCaptureAttempted);
        result.put("original_object_captured", originalTicket != null);
        result.put("original_object_observed", originalTicket != null && matches.stream().anyMatch(ticket -> ticket == originalTicket));
        var detail = new ArrayList<Map<String, Object>>();
        for (Ticket<?> ticket : matches.subList(0, Math.min(16, matches.size()))) {
            var item = new LinkedHashMap<String, Object>();
            item.put("is_original_object", ticket == originalTicket);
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
