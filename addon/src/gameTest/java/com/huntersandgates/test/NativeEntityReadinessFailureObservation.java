package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ChunkResult;
import net.minecraft.server.level.DistanceManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.Ticket;
import net.minecraft.util.thread.ProcessorMailbox;
import net.minecraft.util.thread.StrictQueue;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.storage.EntityStorage;
import net.minecraft.world.level.chunk.storage.IOWorker;
import net.minecraft.world.level.chunk.storage.SimpleRegionStorage;
import net.minecraft.world.level.entity.ChunkEntities;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;

/** One bounded snapshot after an existing entity-readiness bound has already failed.
 * Reads only existing objects; never loads, requests, polls, joins or advances native work.
 */
final class NativeEntityReadinessFailureObservation {
    private static final int MAX_CHUNKS = 64, MAX_QUEUE_SCAN = 256, MAX_TICKETS = 8;
    private static final int MAX_ACTORS = 4, MAX_BYTES = 128 * 1024;
    private NativeEntityReadinessFailureObservation() {}

    static void failed(GameTestHelper helper, String scope, Collection<Long> watchedChunks,
            int y, int observations, int originalBound, List<? extends Entity> heldActors) {
        try {
            long started = System.nanoTime();
            ServerLevel level = helper.getLevel();
            BlockPos origin = helper.absolutePos(BlockPos.ZERO);
            var report = new LinkedHashMap<String, Object>();
            report.put("kind", "read_only_native_entity_readiness_failure_v1");
            report.put("source_commit", bounded(System.getenv("GITHUB_SHA")));
            report.put("fixture", scope);
            report.put("fixture_origin", List.of(origin.getX(), origin.getY(), origin.getZ()));
            report.put("dimension", level.dimension().location().toString());
            report.put("original_readiness_result", false);
            report.put("original_bound_already_failed", true);
            report.put("original_observation_bound", originalBound);
            report.put("failed_readiness_observations", observations);
            report.put("game_test_tick", helper.getTick());
            report.put("native_game_time", level.getGameTime());
            report.put("native_server_tick", level.getServer().getTickCount());
            report.put("scope", "Failure-only reads after the original predicate was frozen; no actors, requests, tickets, waits, clocks or native state are changed");
            report.put("snapshot_reads_are_not_atomic", true);
            report.put("predicate_scope", "Readiness operands below are later diagnostic reads, not a reconstruction of the original short-circuit evaluation");
            report.put("future_scope", "Only existing futures are inspected without waiting; target status is not completion");
            report.put("native_io_scope", "Existing load-status maps, completed-load inbox and shared storage queues; no per-chunk read future is retained by the native entity manager");
            report.put("chunk_limit", MAX_CHUNKS);
            report.put("queue_scan_limit", MAX_QUEUE_SCAN);
            report.put("ticket_limit_per_chunk", MAX_TICKETS);
            report.put("watched_chunk_count", watchedChunks.size());
            var keys = new ArrayList<Long>();
            for (long key : watchedChunks) { if (keys.size() >= MAX_CHUNKS) break; keys.add(key); }
            report.put("omitted_watched_chunks", Math.max(0, watchedChunks.size() - keys.size()));
            Object manager = field(ServerLevel.class, "entityManager").get(level);
            report.put("native_entity_manager", manager.getClass().getName());
            report.put("completed_load_inbox", read(() -> inbox(manager, keys)));
            report.put("native_entity_storage", read(() -> storage(manager)));
            var actors = new ArrayList<Map<String, Object>>();
            for (Entity actor : heldActors) {
                if (actors.size() >= MAX_ACTORS) break;
                var row = new LinkedHashMap<String, Object>();
                row.put("uuid", actor.getUUID().toString());
                row.put("native_id", actor.getId());
                row.put("tick_count", actor.tickCount);
                row.put("position", List.of(actor.getX(), actor.getY(), actor.getZ()));
                row.put("same_level", actor.level() == level);
                row.put("removed", actor.isRemoved());
                row.put("removal_reason", String.valueOf(actor.getRemovalReason()));
                actors.add(row);
            }
            report.put("held_fixture_actors", actors);
            report.put("omitted_held_actors", Math.max(0, heldActors.size() - actors.size()));
            DistanceManager distance = level.getChunkSource().chunkMap.getDistanceManager();
            var chunks = new ArrayList<Map<String, Object>>();
            for (long key : keys) {
                int x = ChunkPos.getX(key), z = ChunkPos.getZ(key);
                BlockPos position = new BlockPos(x * 16 + 8, y, z * 16 + 8);
                var row = new LinkedHashMap<String, Object>();
                row.put("x", x); row.put("z", z); row.put("tested_y", y);
                row.put("entities_loaded", level.areEntitiesLoaded(key));
                row.put("position_entity_ticking", level.isPositionEntityTicking(position));
                row.put("entity_manager_load_status", read(() -> String.valueOf(((Long2ObjectMap<?>)field(PersistentEntitySectionManager.class, "chunkLoadStatuses").get(manager)).get(key))));
                row.put("entity_manager_visibility", read(() -> String.valueOf(((Long2ObjectMap<?>)field(PersistentEntitySectionManager.class, "chunkVisibility").get(manager)).get(key))));
                row.put("entity_manager_position_can_tick", ((PersistentEntitySectionManager<?>)manager).canPositionTick(position));
                row.put("distance_manager_entity_ticking_range", distance.inEntityTickingRange(key));
                row.put("entity_unload_pending", read(() -> ((LongSet)field(PersistentEntitySectionManager.class, "chunksToUnload").get(manager)).contains(key)));
                row.put("entity_storage_empty_chunk_cache", read(() -> emptyCached(manager, key)));
                row.put("existing_tickets", read(() -> tickets(distance, key)));
                ChunkMap map = level.getChunkSource().chunkMap;
                ChunkHolder visible = map.getVisibleChunkIfPresent(key);
                row.put("visible_holder", holder(helper, key, true, visible));
                row.put("updating_holder", read(() -> {
                    var method = ChunkMap.class.getDeclaredMethod("getUpdatingChunkIfPresent", long.class);
                    method.setAccessible(true);
                    ChunkHolder updating = (ChunkHolder)method.invoke(map, key);
                    return Map.of("same_as_visible", updating == visible, "state", holder(helper, key, false, updating));
                }));
                chunks.add(row);
            }
            report.put("watched_chunks", chunks);
            report.put("capture_nanos", System.nanoTime() - started);
            report.put("capture_timing_scope", "Failure-only reads, excluding serialization and output; no admission or wait-start timestamp was added");
            byte[] bytes = (new GsonBuilder().setPrettyPrinting().serializeNulls().create().toJson(report) + "\n")
                    .getBytes(StandardCharsets.UTF_8);
            if (bytes.length > MAX_BYTES) {
                System.out.println("HG_NATIVE_ENTITY_READINESS_UNAVAILABLE byte_bound fixture=" + scope);
                return;
            }
            Path cwd = Path.of("").toAbsolutePath().normalize();
            String profile = switch (cwd.getFileName().toString()) {
                case "gametest-world" -> "full";
                case "gametest-without-society" -> "without-society";
                default -> null;
            };
            if (profile == null) {
                System.out.println("HG_NATIVE_ENTITY_READINESS_UNAVAILABLE unexpected_working_directory fixture=" + scope);
                return;
            }
            Path output = cwd.getParent().resolve("modern-native-evidence");
            Files.createDirectories(output);
            String name = profile + "-" + scope + "-" + origin.getX() + "_" + origin.getY() + "_" + origin.getZ() + "-readiness-failure.json";
            Files.write(output.resolve(name), bytes);
            System.out.println("HG_NATIVE_ENTITY_READINESS_FILE fixture=" + scope + " bytes=" + bytes.length + " file=" + name);
        } catch (Exception | LinkageError unavailable) {
            System.out.println("HG_NATIVE_ENTITY_READINESS_UNAVAILABLE " + unavailable.getClass().getSimpleName());
        }
    }

    private static Map<String, Object> holder(GameTestHelper helper, long key, boolean visible, ChunkHolder holder) {
        var row = new LinkedHashMap<String, Object>();
        row.put("present", holder != null);
        if (holder == null) {
            try { NativeEntityPromotionObservation.visibleHolder(helper, key, visible, null, null, "absent_holder"); } catch (Throwable ignored) {}
            return row;
        }
        row.put("ticket_level", holder.getTicketLevel());
        row.put("queue_level", holder.getQueueLevel());
        row.put("generation_references", holder.getGenerationRefCount());
        row.put("ticket_target_full_status", String.valueOf(holder.getFullStatus()));
        row.put("latest_completed_generation_status", read(() -> String.valueOf(holder.getLatestStatus())));
        row.put("persisted_status", read(() -> String.valueOf(holder.getPersistedStatus())));
        row.put("full_future", future(holder.getFullChunkFuture()));
        row.put("ticking_future", future(holder.getTickingChunkFuture()));
        var entityFuture = holder.getEntityTickingChunkFuture();
        String entityState = future(entityFuture);
        row.put("entity_ticking_future", entityState);
        try { NativeEntityPromotionObservation.visibleHolder(helper, key, visible, holder, entityFuture, entityState); } catch (Throwable ignored) {}
        return row;
    }

    private static Object tickets(DistanceManager manager, long key) throws ReflectiveOperationException {
        Object entry = ((Long2ObjectMap<?>)field(DistanceManager.class, "tickets").get(manager)).get(key);
        if (entry == null) return Map.of("count", 0, "first", List.of(), "truncated", false);
        Collection<?> values = (Collection<?>)entry;
        var rows = new ArrayList<Map<String, Object>>();
        for (Object value : values) {
            if (rows.size() >= MAX_TICKETS) break;
            Ticket<?> ticket = (Ticket<?>)value;
            rows.add(Map.of("type", bounded(ticket.getType()), "level", ticket.getTicketLevel()));
        }
        return Map.of("count", values.size(), "first", rows, "truncated", values.size() > rows.size());
    }

    private static Object inbox(Object manager, List<Long> keys) throws ReflectiveOperationException {
        Queue<?> queue = (Queue<?>)field(PersistentEntitySectionManager.class, "loadingInbox").get(manager);
        var matches = new ArrayList<Long>();
        int scanned = 0;
        var iterator = queue.iterator();
        while (scanned < MAX_QUEUE_SCAN && iterator.hasNext()) {
            Object value = iterator.next(); scanned++;
            if (value instanceof ChunkEntities<?> loaded && keys.contains(loaded.getPos().toLong())) matches.add(loaded.getPos().toLong());
        }
        return Map.of("entries_scanned", scanned, "more_entries_at_scan_end", iterator.hasNext(),
                "watched_keys_in_scanned_entries", matches, "scope", "Existing completed-load inbox only; absence does not identify an in-flight IO operation");
    }

    private static Object storage(Object manager) throws ReflectiveOperationException {
        Object storage = field(PersistentEntitySectionManager.class, "permanentStorage").get(manager);
        if (!(storage instanceof EntityStorage)) return Map.of("class", storage.getClass().getName(), "native_entity_storage", false);
        var row = new LinkedHashMap<String, Object>();
        row.put("class", storage.getClass().getName());
        row.put("scope", "Shared entity-storage queue metadata, not per-watched-chunk ownership or progress");
        row.put("deserializer_mailbox", read(() -> mailbox((ProcessorMailbox<?>)field(EntityStorage.class, "entityDeserializerQueue").get(storage))));
        Object region = field(EntityStorage.class, "simpleRegionStorage").get(storage);
        Object worker = field(SimpleRegionStorage.class, "worker").get(region);
        row.put("io_mailbox", read(() -> mailbox((ProcessorMailbox<?>)field(IOWorker.class, "mailbox").get(worker))));
        row.put("pending_write_count", read(() -> ((Map<?, ?>)field(IOWorker.class, "pendingWrites").get(worker)).size()));
        return row;
    }

    private static Object emptyCached(Object manager, long key) throws ReflectiveOperationException {
        Object storage = field(PersistentEntitySectionManager.class, "permanentStorage").get(manager);
        return storage instanceof EntityStorage
                ? ((LongSet)field(EntityStorage.class, "emptyChunks").get(storage)).contains(key)
                : Map.of("unavailable", "non_native_entity_storage");
    }

    private static Object mailbox(ProcessorMailbox<?> mailbox) throws ReflectiveOperationException {
        int status = ((AtomicInteger)field(ProcessorMailbox.class, "status").get(mailbox)).get();
        Object queue = field(ProcessorMailbox.class, "queue").get(mailbox);
        var row = new LinkedHashMap<String, Object>();
        row.put("status_bits", status); row.put("closed_bit", (status & 1) != 0); row.put("scheduled_bit", (status & 2) != 0);
        row.put("scheduled_bit_is_not_proof_of_executing_work", true);
        if (queue instanceof StrictQueue.FixedPriorityQueue fixed) row.put("queued_tasks", fixed.size());
        else if (queue instanceof StrictQueue.QueueStrictQueue<?>) {
            var iterator = ((Queue<?>)field(StrictQueue.QueueStrictQueue.class, "queue").get(queue)).iterator();
            int count = 0;
            while (count < MAX_QUEUE_SCAN && iterator.hasNext()) { iterator.next(); count++; }
            row.put("queued_tasks_scanned", count); row.put("more_tasks_at_scan_end", iterator.hasNext());
        } else row.put("queue_type_unavailable", queue.getClass().getName());
        return row;
    }

    private static String future(CompletableFuture<? extends ChunkResult<?>> future) {
        if (future == null) return "absent";
        if (!future.isDone()) return "pending";
        try {
            ChunkResult<?> result = future.getNow(null);
            return result == null ? "completed_null" : result.isSuccess() ? "completed_success" : "completed_unavailable";
        } catch (RuntimeException failure) { return "completed_exception:" + failure.getClass().getSimpleName(); }
    }

    private static Field field(Class<?> owner, String name) throws ReflectiveOperationException {
        Field field = owner.getDeclaredField(name); field.setAccessible(true); return field;
    }
    @FunctionalInterface private interface Read { Object get() throws Exception; }
    private static Object read(Read read) {
        try { return read.get(); }
        catch (Exception | LinkageError unavailable) { return Map.of("read_error", unavailable.getClass().getSimpleName()); }
    }
    private static String bounded(Object value) {
        String text = String.valueOf(value); return text.length() <= 256 ? text : text.substring(0, 256);
    }
}
