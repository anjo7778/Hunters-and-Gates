package com.huntersandgates.test.client;

import com.mojang.datafixers.util.Either;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import net.blay09.mods.waystones.api.EntityTeleportResult;
import net.blay09.mods.waystones.api.Waystone;
import net.blay09.mods.waystones.api.WaystoneTeleportContext;
import net.blay09.mods.waystones.api.error.WaystoneTeleportError;
import net.blay09.mods.waystones.api.event.WaystoneTeleportEntityEvent;
import net.blay09.mods.waystones.api.event.WaystoneTeleportEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Bounded diagnostic witness only. No authority, owner creation, chunk requests or acceptance. */
public final class Alpha1WaystoneObservation {
    private static final int RECORD_LIMIT = 128, CONTEXT_LIMIT = 32, TEXT_LIMIT = 512;
    private static final Object LOCK = new Object();
    private static State state;
    private static boolean registered;

    private Alpha1WaystoneObservation() {}

    /** Called after the rendered fixture has retained its actual player UUID. Reopen keeps this history. */
    public static void install(String sourceCommit, String runId, UUID playerId) {
        if (!Boolean.getBoolean("huntersgates.alpha1Client") || sourceCommit == null
                || !sourceCommit.matches("[0-9a-f]{40}") || runId == null || playerId == null
                || !sourceCommit.equals(System.getProperty("huntersgates.alpha1Source"))
                || !runId.equals(System.getProperty("huntersgates.alpha1Run"))
                || !UUID.fromString(runId).toString().equals(runId))
            throw new IllegalStateException("Waystone observation requires the exact isolated rendered run and player");
        synchronized (LOCK) {
            if (state != null) {
                if (!state.source.equals(sourceCommit) || !state.run.equals(runId) || !state.player.equals(playerId))
                    throw new IllegalStateException("Waystone observation already belongs to another run or player");
                return;
            }
            state = new State(sourceCommit, runId, playerId);
            if (!registered) {
                NeoForge.EVENT_BUS.register(Alpha1WaystoneObservation.class);
                registered = true;
            }
        }
    }

    /** Immutable copied facts only; safe for report and watchdog threads, with no native world reads. */
    public static Map<String, Object> snapshot() {
        synchronized (LOCK) {
            if (state == null) return Map.of("scope", "diagnostic_only", "installed", false);
            var result = new LinkedHashMap<String, Object>();
            result.put("schema", 1); result.put("scope", "diagnostic_only_no_acceptance");
            result.put("installed", true); result.put("source_commit", state.source);
            result.put("run_id", state.run); result.put("player_id", state.player.toString());
            result.put("record_limit", RECORD_LIMIT); result.put("context_limit", CONTEXT_LIMIT);
            result.put("records_seen", state.sequence); result.put("records_dropped", state.dropped);
            result.put("contexts_tracked", state.contexts.size());
            result.put("records", List.copyOf(state.records));
            return Map.copyOf(result);
        }
    }

    // Installed after production common setup, so these LOWEST listeners observe its decisions.
    // No listener changes cancellation, context, requirements, target coordinates or override results.
    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void pre(WaystoneTeleportEvent.Pre event) {
        observe(event.getContext(), "pre", row -> row.put("cancelled", event.isCanceled()));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void prepare(WaystoneTeleportEvent.Prepare event) {
        var context = event.getContext();
        if (!selected(context)) return;
        int earlierTasks = event.getPreparationTasks().size();
        observe(context, "prepare", row -> {
            row.put("cancelled", event.isCanceled()); row.put("earlier_tasks", earlierTasks);
            row.put("chunk_count", event.getChunkPositions().size());
            row.put("chunks", event.getChunkPositions().stream().limit(16)
                    .map(pos -> List.of(pos.x, pos.z)).toList());
        });
        // The supported provider API appends this after the production guard. Returning the
        // identical Either preserves success (including Left(null)) and every prior refusal.
        // It neither starts work nor changes provider chunk positions or existing tasks.
        event.addPreparationTask(previous -> {
            observe(context, "prepare_result", row -> {
                row.put("observed_after_tasks", earlierTasks);
                row.put("result", preparationResult(previous));
                row.put("returned_same_result", true);
            });
            return CompletableFuture.completedFuture(previous);
        });
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void entityPre(WaystoneTeleportEntityEvent.Pre event) {
        observe(event.getContext(), "entity_pre", row -> {
            row.put("cancelled", event.isCanceled()); row.put("entity_id", event.getEntity().getUUID().toString());
            row.put("target_level", event.getTargetLevel().dimension().location().toString());
            row.put("target_position", position(event.getTargetPosition()));
            row.put("override_present", event.getOverrideResult().isPresent());
            event.getOverrideResult().ifPresent(result -> row.put("override", entityResult(result)));
        });
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void complete(WaystoneTeleportEvent.Complete event) {
        observe(event.getContext(), "complete", row -> {
            row.put("primary_present", event.getPrimaryResult().isPresent());
            event.getPrimaryResult().ifPresent(result -> row.put("primary", entityResult(result)));
            row.put("additional_results", event.getAdditionalResults().size());
            row.put("teleport_error_present", event.getTeleportError().isPresent());
            event.getTeleportError().ifPresent(error -> row.put("teleport_error", error(error)));
        });
    }

    /** Retain actual action-bar text, including a refusal before a Complete event can exist. */
    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void actionBar(ClientChatReceivedEvent.System event) {
        if (!event.isOverlay()) return;
        var client = Minecraft.getInstance();
        synchronized (LOCK) {
            if (state == null || client.player == null || client.level == null
                    || !state.player.equals(client.player.getUUID())) return;
            var server = client.getSingleplayerServer();
            if (server == null || !state.world.equals(worldName(server))) return;
            var row = common("client_action_bar");
            row.put("world_folder", state.world); row.put("level", client.level.dimension().location().toString());
            row.put("game_time", client.level.getGameTime()); row.put("time_owner", "client_level");
            row.put("cancelled", event.isCanceled()); row.put("message", bounded(event.getMessage().getString()));
            append(row);
        }
    }

    private static boolean selected(WaystoneTeleportContext context) {
        synchronized (LOCK) {
            return state != null && context.getEntity() instanceof ServerPlayer player
                    && state.player.equals(player.getUUID())
                    && state.world.equals(worldName(player.server));
        }
    }

    private static void observe(WaystoneTeleportContext context, String phase, Consumer<Map<String, Object>> details) {
        synchronized (LOCK) {
            if (!selected(context)) return;
            var row = common(phase);
            try {
                var player = (ServerPlayer) context.getEntity();
                Integer id = state.contexts.get(context);
                if (id == null && state.contexts.size() < CONTEXT_LIMIT) {
                    id = state.contexts.size() + 1; state.contexts.put(context, id);
                }
                row.put("context_id", id == null ? "untracked_context_limit" : id);
                row.put("server_thread", player.server.isSameThread());
                row.put("server_instance", Integer.toHexString(System.identityHashCode(player.server)));
                row.put("world_folder", state.world); row.put("level", player.level().dimension().location().toString());
                row.put("actor_id", player.getUUID().toString());
                row.put("source", context.getFromWaystone().map(Alpha1WaystoneObservation::stone).orElse(Map.of()));
                row.put("target", stone(context.getTargetWaystone()));
                if (player.server.isSameThread()) {
                    row.put("game_time", player.serverLevel().getGameTime()); row.put("time_owner", "server_level");
                    row.put("actor_position", position(player.position()));
                    row.put("actor_tick", player.tickCount); row.put("alive", player.isAlive());
                    row.put("connected", !player.hasDisconnected());
                } else row.put("world_state_read", "omitted_off_server_thread");
                details.accept(row);
            } catch (RuntimeException failure) {
                // Diagnostic collection must never change the provider's result or throw into its future.
                row.put("observation_error", bounded(failure.getClass().getName() + ": " + failure.getMessage()));
            }
            append(row);
        }
    }

    private static Map<String, Object> common(String phase) {
        var row = new LinkedHashMap<String, Object>();
        row.put("phase", phase); row.put("recorded_utc", Instant.now().toString());
        row.put("thread_id", Thread.currentThread().threadId()); row.put("thread", bounded(Thread.currentThread().getName()));
        return row;
    }

    private static void append(Map<String, Object> row) {
        row.put("sequence", ++state.sequence);
        if (state.records.size() == RECORD_LIMIT) { state.records.removeFirst(); state.dropped++; }
        state.records.addLast(Map.copyOf(row));
    }

    private static Map<String, Object> stone(Waystone stone) {
        if (stone == null) return Map.of("present", false);
        return Map.of("native_id", stone.getWaystoneUid().toString(), "anchor", block(stone.getPos()),
                "level", stone.getDimension().location().toString(), "type", stone.getWaystoneType().toString(),
                "valid", stone.isValid());
    }

    private static Map<String, Object> preparationResult(Either<Void, WaystoneTeleportError> result) {
        return result.right().<Map<String, Object>>map(value -> Map.of("status", "refused", "error", error(value)))
                .orElseGet(() -> Map.of("status", "success"));
    }

    private static Map<String, Object> entityResult(EntityTeleportResult result) {
        var row = new LinkedHashMap<String, Object>();
        row.put("successful", result.isSuccessful()); row.put("entity_id", result.entity().getUUID().toString());
        if (result.error() != null) row.put("error", error(result.error()));
        if (result.resolvedDestination() != null) {
            row.put("resolved_level", result.resolvedDestination().level().dimension().location().toString());
            row.put("resolved_position", position(result.resolvedDestination().location()));
        }
        return Map.copyOf(row);
    }

    private static Map<String, Object> error(WaystoneTeleportError error) {
        return Map.of("type", error.getClass().getName(), "message", bounded(error.getComponent().getString()));
    }

    private static String worldName(net.minecraft.server.MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName().toString();
    }

    private static List<Integer> block(BlockPos pos) { return List.of(pos.getX(), pos.getY(), pos.getZ()); }
    private static List<Double> position(Vec3 pos) {
        return pos == null || !Double.isFinite(pos.lengthSqr()) ? List.of() : List.of(pos.x, pos.y, pos.z);
    }
    private static String bounded(String text) { return text.length() <= TEXT_LIMIT ? text : text.substring(0, TEXT_LIMIT); }

    private static final class State {
        final String source, run, world;
        final UUID player;
        final IdentityHashMap<WaystoneTeleportContext, Integer> contexts = new IdentityHashMap<>();
        final ArrayDeque<Map<String, Object>> records = new ArrayDeque<>();
        long sequence, dropped;
        State(String source, String run, UUID player) {
            this.source = source; this.run = run; this.world = "alpha1-settlements-" + run; this.player = player;
        }
    }
}
