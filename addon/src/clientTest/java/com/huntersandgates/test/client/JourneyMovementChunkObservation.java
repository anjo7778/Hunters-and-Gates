package com.huntersandgates.test.client;

import com.google.gson.GsonBuilder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkSource;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.Vec3;

/**
 * Opt-in passive witness for the held journey actor's original packet-move call.
 * No chunk/future query, callback, task, ticket, join, wait, or gameplay write is made here.
 * Captured references are compared only while their original call is active.
 */
public final class JourneyMovementChunkObservation {
    private static final boolean ENABLED = Boolean.getBoolean("huntersgates.modernSmoke")
            && Boolean.getBoolean("huntersgates.journeyMovementChunkObservation");
    private static final int ACTIVE_LIMIT = 2, HOLDER_LIMIT = 3;
    private static final int PAYLOAD_BYTES = 65_536, PAYLOAD_LINES = 2_048;
    private static final int MASK = 0, MOVE = 1, POSITION = 2, SOURCE = 3, CACHE = 4, FACTORY = 5, WAIT = 6;
    private static final ThreadLocal<Token> CURRENT = new ThreadLocal<>();
    private static volatile Watch watched;

    private JourneyMovementChunkObservation() {}
    public static boolean enabled() { return ENABLED; }

    private static final class Watch {
        ServerPlayer player;
        Level world;
        Thread thread;
        final String playerUuid, dimension, threadName;
        final int playerIdentity;
        final long threadId, armedNanos;
        boolean closed;
        String closeReason = "", step = "not_yet_published";
        long closedNanos, stepNanos, errors, masked, scopeRefusals;
        long movements, movementReturns, movementAbrupt, positions, requests, requestReturns, requestAbrupt;
        long factories, schedules, holderCalls, waits, joins, completed;
        long totalRequestNanos, maxRequestNanos;
        final List<Movement> activeMoves = new ArrayList<>(ACTIVE_LIMIT);
        final List<Request> activeRequests = new ArrayList<>(ACTIVE_LIMIT);
        Request first, latest, previous, longest, secondLongest;
        Watch(ServerPlayer player) {
            this.player = player; this.world = player.level(); this.thread = Thread.currentThread();
            playerUuid = player.getUUID().toString(); playerIdentity = System.identityHashCode(player);
            dimension = cut(world.dimension().location().toString(), 160);
            threadName = cut(thread.getName(), 96); threadId = thread.getId(); armedNanos = System.nanoTime();
        }
    }

    private static final class Movement {
        final Watch watch;
        final long id, beganNanos, stepNanos;
        final String step;
        final double x, y, z, dx, dy, dz;
        final boolean playerMover;
        long endedNanos;
        boolean returned;
        Movement(Watch w, ServerPlayer player, MoverType type, Vec3 delta) {
            watch = w; id = ++w.movements; beganNanos = System.nanoTime();
            step = w.step; stepNanos = w.stepNanos;
            x = player.getX(); y = player.getY(); z = player.getZ();
            dx = delta.x; dy = delta.y; dz = delta.z; playerMover = type == MoverType.PLAYER;
        }
    }

    private static final class Position {
        final Movement movement;
        final long ordinal, beganNanos;
        final int x, z;
        final double targetX, targetY, targetZ;
        long endedNanos;
        boolean returned;
        Position(Movement m, int x, int z, double targetX, double targetY, double targetZ) {
            movement = m; ordinal = ++m.watch.positions; beganNanos = System.nanoTime();
            this.x = x; this.z = z; this.targetX = targetX; this.targetY = targetY; this.targetZ = targetZ;
        }
    }

    private static final class HolderRead {
        final String site;
        final long chunkKey, observedNanos;
        final boolean present;
        final int referenceToken, identityHash;
        HolderRead(String site, long key, ChunkHolder holder, int token) {
            this.site = site; chunkKey = key; observedNanos = System.nanoTime();
            present = holder != null; referenceToken = token;
            identityHash = holder == null ? 0 : System.identityHashCode(holder);
        }
    }

    private static final class Request {
        final Position position;
        final long id, beganNanos;
        final int x, z, statusIdentity, cacheIdentity;
        final boolean fullStatus, create, positionCoordinatesMatch;
        ServerChunkCache cache;
        ChunkStatus status;
        CompletableFuture<?> scheduledFuture, factoryFuture;
        ChunkAccess cacheResult;
        final ChunkHolder[] holderReferences = new ChunkHolder[HOLDER_LIMIT + 1];
        final List<HolderRead> holders = new ArrayList<>(HOLDER_LIMIT);
        int holderReferenceCount, holderReferenceOmissions, holderOmissions, scheduleCount, scheduledHolderToken, scheduledFutureIdentity;
        int factoryFutureIdentity, waitFutureIdentity, joinFutureIdentity;
        long endedNanos, cacheBeganNanos, cacheEndedNanos, factoryBeganNanos, factoryEndedNanos;
        long waitBeganNanos, waitEndedNanos, joinBeganNanos, joinEndedNanos;
        boolean returned, resultNull, cacheEntered, cacheReturned, cacheResultNull;
        boolean factoryEntered, factoryReturned, factoryResultNull, scheduled, scheduledResultNull;
        boolean scheduleStatusSame, scheduleMapSame, waitEntered, waitReturned, joinEntered, joinReturned, joinResultNull;
        Boolean scheduledFutureSame, waitFutureSame, joinFutureSame, sourceResultSame;
        String terminalState = "active";
        Request(Position p, ServerChunkCache cache, int x, int z, ChunkStatus status, boolean create) {
            position = p; Watch w = p.movement.watch; id = ++w.requests; beganNanos = System.nanoTime();
            this.cache = cache; this.status = status; this.x = x; this.z = z; this.create = create;
            fullStatus = status == ChunkStatus.FULL; statusIdentity = System.identityHashCode(status);
            cacheIdentity = System.identityHashCode(cache); positionCoordinatesMatch = p.x == x && p.z == z;
        }
        void clearReferences() {
            cache = null; status = null; scheduledFuture = null; factoryFuture = null; cacheResult = null;
            java.util.Arrays.fill(holderReferences, null);
        }
    }

    /** Opaque scope token: only the original wrapper that receives it may finish it. */
    public static final class Token {
        final Token previous;
        final Watch watch;
        final Movement movement;
        final Position position;
        final Request request;
        final int kind;
        Token(Token previous, Watch watch, Movement movement, Position position, Request request, int kind) {
            this.previous = previous; this.watch = watch; this.movement = movement;
            this.position = position; this.request = request; this.kind = kind;
        }
    }

    public static void arm(ServerPlayer player) {
        if (!ENABLED) return;
        try {
            if (watched != null || player == null) return;
            watched = new Watch(player);
            JourneyVehicleTickingObservation.arm(player);
        } catch (Throwable ignored) { error(); }
    }

    private static String cut(String value, int bound) {
        return value.length() <= bound ? value : value.substring(0, bound);
    }
    private static void error() {
        try { Watch w = watched; if (w != null) synchronized (w) { w.errors++; } }
        catch (Throwable ignored) {}
    }
    private static boolean live(Watch w) {
        return w != null && w == watched && !w.closed && Thread.currentThread() == w.thread;
    }
    private static Token install(Token previous, Watch w, Movement m, Position p, Request r, int kind) {
        Token token = new Token(previous, w, m, p, r, kind); CURRENT.set(token); return token;
    }
    private static Token mask(Token previous) {
        if (previous == null || previous.kind == MASK || previous.kind == WAIT) return null;
        Watch w = previous.watch;
        if (w != null) synchronized (w) { if (!w.closed) w.masked++; }
        return install(previous, w, null, null, null, MASK);
    }
    private static void restore(Token token) {
        if (token == null) return;
        try {
            if (token.previous == null) CURRENT.remove(); else CURRENT.set(token.previous);
        } catch (Throwable ignored) { error(); }
    }

    public static Token beginMove(ServerPlayer player, MoverType type, Vec3 delta) {
        if (!ENABLED) return null;
        try {
            Token previous = CURRENT.get(); Watch w = watched;
            if (!live(w) || player != w.player || player.level() != w.world) return mask(previous);
            synchronized (w) {
                if (!live(w)) return mask(previous);
                if (w.activeMoves.size() >= ACTIVE_LIMIT) { w.scopeRefusals++; return mask(previous); }
                Movement movement = new Movement(w, player, type, delta); w.activeMoves.add(movement);
                return install(previous, w, movement, null, null, MOVE);
            }
        } catch (Throwable ignored) { error(); return null; }
    }

    public static void endMove(Token token, boolean returned) {
        if (token == null) return;
        try {
            if (token.kind == MOVE) synchronized (token.watch) {
                Watch w = token.watch; Movement m = token.movement;
                if (!w.closed) {
                    m.endedNanos = System.nanoTime(); m.returned = returned; w.activeMoves.remove(m);
                    if (returned) w.movementReturns++; else w.movementAbrupt++;
                }
            }
        } catch (Throwable ignored) { error(); }
        finally { restore(token); }
    }

    public static Token beginPosition(Entity actor, Level level, int x, int z, double targetX, double targetY, double targetZ) {
        if (!ENABLED) return null;
        try {
            Token previous = CURRENT.get(); Watch w = watched;
            if (previous == null || previous.kind != MOVE || !live(w)
                    || previous.watch != w || actor != w.player || level != w.world) return mask(previous);
            synchronized (w) {
                if (!live(w)) return mask(previous);
                Position p = new Position(previous.movement, x, z, targetX, targetY, targetZ);
                return install(previous, w, previous.movement, p, null, POSITION);
            }
        } catch (Throwable ignored) { error(); return null; }
    }

    public static void endPosition(Token token, boolean returned) {
        if (token == null) return;
        try {
            if (token.kind == POSITION) synchronized (token.watch) {
                if (!token.watch.closed) {
                    token.position.endedNanos = System.nanoTime(); token.position.returned = returned;
                }
            }
        } catch (Throwable ignored) { error(); }
        finally { restore(token); }
    }

    public static Token beginSource(Level level, ChunkSource source, int x, int z, ChunkStatus status, boolean create) {
        if (!ENABLED) return null;
        try {
            Token previous = CURRENT.get(); Watch w = watched;
            if (previous == null || previous.kind != POSITION || !live(w) || previous.watch != w
                    || level != w.world || !(source instanceof ServerChunkCache cache) || cache.level != w.world)
                return mask(previous);
            synchronized (w) {
                if (!live(w)) return mask(previous);
                if (w.activeRequests.size() >= ACTIVE_LIMIT) { w.scopeRefusals++; return mask(previous); }
                Request r = new Request(previous.position, cache, x, z, status, create); w.activeRequests.add(r);
                return install(previous, w, previous.movement, previous.position, r, SOURCE);
            }
        } catch (Throwable ignored) { error(); return null; }
    }

    public static void endSource(Token token, boolean returned, ChunkAccess result) {
        if (token == null) return;
        try {
            if (token.kind == SOURCE) synchronized (token.watch) {
                Watch w = token.watch; Request r = token.request;
                if (!w.closed) {
                    r.endedNanos = System.nanoTime(); r.returned = returned; r.resultNull = returned && result == null;
                    r.terminalState = returned ? "normal_return" : "abrupt_unwind";
                    if (r.cacheReturned && returned) r.sourceResultSame = r.cacheResult == result;
                    if (returned) w.requestReturns++; else w.requestAbrupt++;
                    w.completed++; long duration = r.endedNanos - r.beganNanos;
                    w.totalRequestNanos += Math.max(0, duration); w.maxRequestNanos = Math.max(w.maxRequestNanos, duration);
                    w.activeRequests.remove(r);
                    if (w.first == null) w.first = r;
                    w.previous = w.latest; w.latest = r;
                    if (w.longest == null || duration > duration(w.longest)) {
                        w.secondLongest = w.longest; w.longest = r;
                    } else if (w.secondLongest == null || duration > duration(w.secondLongest)) w.secondLongest = r;
                    r.clearReferences();
                }
            }
        } catch (Throwable ignored) { error(); }
        finally { restore(token); }
    }

    private static boolean sameRequest(Request r, ServerChunkCache cache, int x, int z, ChunkStatus status, boolean create) {
        return r != null && r.cache == cache && r.x == x && r.z == z && r.status == status && r.create == create;
    }
    public static Token beginCache(ServerChunkCache cache, int x, int z, ChunkStatus status, boolean create) {
        if (!ENABLED) return null;
        try {
            Token previous = CURRENT.get(); Watch w = watched;
            if (previous == null || previous.kind != SOURCE || !live(w) || previous.watch != w
                    || !sameRequest(previous.request, cache, x, z, status, create) || previous.request.cacheEntered)
                return mask(previous);
            synchronized (w) {
                if (!live(w)) return mask(previous);
                Request r = previous.request; r.cacheEntered = true; r.cacheBeganNanos = System.nanoTime();
                return install(previous, w, previous.movement, previous.position, r, CACHE);
            }
        } catch (Throwable ignored) { error(); return null; }
    }
    public static void endCache(Token token, boolean returned, ChunkAccess result) {
        if (token == null) return;
        try {
            if (token.kind == CACHE) synchronized (token.watch) {
                if (!token.watch.closed) {
                    Request r = token.request; long now = System.nanoTime();
                    r.cacheEndedNanos = now; r.cacheReturned = returned; r.cacheResultNull = returned && result == null;
                    if (returned) r.cacheResult = result;
                    // The AFTER hook is not reached when the original managedBlock throws.
                    if (r.waitEntered && r.waitEndedNanos == 0) r.waitEndedNanos = now;
                }
            }
        } catch (Throwable ignored) { error(); }
        finally { restore(token); }
    }

    public static Token beginFactory(ServerChunkCache cache, int x, int z, ChunkStatus status, boolean create) {
        if (!ENABLED) return null;
        try {
            Token previous = CURRENT.get(); Watch w = watched;
            if (previous == null || previous.kind != CACHE || !live(w) || previous.watch != w
                    || !sameRequest(previous.request, cache, x, z, status, create) || previous.request.factoryEntered)
                return mask(previous);
            synchronized (w) {
                if (!live(w)) return mask(previous);
                Request r = previous.request; r.factoryEntered = true; r.factoryBeganNanos = System.nanoTime(); w.factories++;
                return install(previous, w, previous.movement, previous.position, r, FACTORY);
            }
        } catch (Throwable ignored) { error(); return null; }
    }
    public static void endFactory(Token token, boolean returned, CompletableFuture<?> result) {
        if (token == null) return;
        try {
            if (token.kind == FACTORY) synchronized (token.watch) {
                if (!token.watch.closed) {
                    Request r = token.request; r.factoryEndedNanos = System.nanoTime();
                    r.factoryReturned = returned; r.factoryResultNull = returned && result == null;
                    if (returned) {
                        r.factoryFuture = result; r.factoryFutureIdentity = identity(result);
                        if (r.scheduled) r.scheduledFutureSame = r.scheduledFuture == result;
                    }
                }
            }
        } catch (Throwable ignored) { error(); }
        finally { restore(token); }
    }

    private static int identity(Object value) { return value == null ? 0 : System.identityHashCode(value); }
    private static int holderToken(Request r, ChunkHolder holder) {
        if (holder == null) return 0;
        for (int i = 0; i < r.holderReferenceCount; i++) if (r.holderReferences[i] == holder) return i + 1;
        if (r.holderReferenceCount == r.holderReferences.length) { r.holderReferenceOmissions++; return -1; }
        r.holderReferences[r.holderReferenceCount] = holder; return ++r.holderReferenceCount;
    }
    public static void holderReturned(ServerChunkCache cache, long key, ChunkHolder holder, boolean factorySite) {
        if (!ENABLED) return;
        try {
            Token token = CURRENT.get(); Watch w = watched;
            if (token == null || token.kind != (factorySite ? FACTORY : CACHE) || !live(w)
                    || token.watch != w || token.request.cache != cache) return;
            synchronized (w) {
                if (!live(w)) return;
                Request r = token.request; w.holderCalls++;
                if (r.holders.size() == HOLDER_LIMIT) { r.holderOmissions++; return; }
                r.holders.add(new HolderRead(factorySite ? "factory_existing_lookup" : "cache_existing_lookup",
                        key, holder, holderToken(r, holder)));
            }
        } catch (Throwable ignored) { error(); }
    }

    public static Token beforeSchedule(ChunkHolder holder, ChunkStatus status, ChunkMap map) {
        if (!ENABLED) return null;
        try {
            Token token = CURRENT.get(); Watch w = watched;
            if (token == null || token.kind != FACTORY || !live(w) || token.watch != w) return null;
            synchronized (w) {
                if (!live(w)) return null;
                Request r = token.request; w.schedules++; r.scheduleCount++;
                if (r.scheduleCount != 1) return null;
                r.scheduledHolderToken = holderToken(r, holder);
                r.scheduleStatusSame = r.status == status; r.scheduleMapSame = r.cache.chunkMap == map;
                return token;
            }
        } catch (Throwable ignored) { error(); return null; }
    }
    public static void afterSchedule(Token token, boolean returned, CompletableFuture<?> result) {
        if (token == null) return;
        try { synchronized (token.watch) {
            if (!token.watch.closed) {
                Request r = token.request; r.scheduled = returned; r.scheduledResultNull = returned && result == null;
                if (returned) { r.scheduledFuture = result; r.scheduledFutureIdentity = identity(result); }
            }
        }} catch (Throwable ignored) { error(); }
    }

    /** BEFORE the existing managedBlock call. The original future local is observed, never queried. */
    public static void beforeWait(ServerChunkCache cache, CompletableFuture<?> actualLocal) {
        if (!ENABLED) return;
        try {
            Token previous = CURRENT.get(); Watch w = watched;
            if (previous == null || previous.kind != CACHE || !live(w) || previous.watch != w
                    || previous.request.cache != cache) return;
            synchronized (w) {
                if (!live(w)) return;
                Request r = previous.request;
                r.waitEntered = true; r.waitBeganNanos = System.nanoTime(); w.waits++;
                r.waitFutureIdentity = identity(actualLocal);
                if (r.factoryReturned) r.waitFutureSame = r.factoryFuture == actualLocal;
                // managedBlock can run unrelated tasks; they must not inherit this request.
                install(previous, w, null, null, r, WAIT);
            }
        } catch (Throwable ignored) { error(); }
    }
    public static void afterWait(ServerChunkCache cache) {
        if (!ENABLED) return;
        Token token = null;
        try {
            token = CURRENT.get();
            if (token == null || token.kind != WAIT || token.request.cache != cache) { token = null; return; }
            synchronized (token.watch) {
                if (!token.watch.closed) {
                    token.request.waitEndedNanos = System.nanoTime(); token.request.waitReturned = true;
                }
            }
        } catch (Throwable ignored) { error(); }
        finally { restore(token); }
    }

    public static Token beforeJoin(CompletableFuture<?> future) {
        if (!ENABLED) return null;
        try {
            Token token = CURRENT.get(); Watch w = watched;
            if (token == null || token.kind != CACHE || !live(w) || token.watch != w) return null;
            synchronized (w) {
                if (!live(w)) return null;
                Request r = token.request; r.joinEntered = true; r.joinBeganNanos = System.nanoTime(); w.joins++;
                r.joinFutureIdentity = identity(future);
                if (r.factoryReturned) r.joinFutureSame = r.factoryFuture == future;
                return token;
            }
        } catch (Throwable ignored) { error(); return null; }
    }
    public static void afterJoin(Token token, boolean returned, Object result) {
        if (token == null) return;
        try { synchronized (token.watch) {
            if (!token.watch.closed) {
                Request r = token.request; r.joinEndedNanos = System.nanoTime();
                r.joinReturned = returned; r.joinResultNull = returned && result == null;
            }
        }} catch (Throwable ignored) { error(); }
    }

    private static long duration(Request r) { return r.endedNanos - r.beganNanos; }
    private static Map<String,Object> movementRow(Movement m) {
        Map<String,Object> out = new LinkedHashMap<>();
        out.put("movement_id", m.id); out.put("began_nanos", m.beganNanos); out.put("ended_nanos", m.endedNanos);
        out.put("normal_return", m.returned); out.put("mover_type_is_player", m.playerMover);
        out.put("position_before", List.of(m.x, m.y, m.z)); out.put("original_delta", List.of(m.dx, m.dy, m.dz));
        out.put("last_published_fixture_step", m.step); out.put("step_observed_nanos", m.stepNanos);
        return out;
    }
    private static Map<String,Object> requestRow(Request r, long now) {
        Map<String,Object> out = new LinkedHashMap<>(); Position p = r.position;
        out.put("request_id", r.id); out.put("movement", movementRow(p.movement));
        out.put("position_call", Map.of("ordinal", p.ordinal, "began_nanos", p.beganNanos,
                "ended_nanos", p.endedNanos, "normal_return", p.returned,
                "original_target", List.of(p.targetX, p.targetY, p.targetZ), "original_chunk", List.of(p.x, p.z)));
        out.put("chunk", List.of(r.x, r.z)); out.put("position_coordinates_match", r.positionCoordinatesMatch);
        out.put("full_status_reference", r.fullStatus); out.put("status_identity_hash_diagnostic", r.statusIdentity);
        out.put("create_argument", r.create); out.put("cache_identity_hash_diagnostic", r.cacheIdentity);
        out.put("began_nanos", r.beganNanos); out.put("ended_nanos", r.endedNanos);
        out.put("elapsed_nanos_at_snapshot", Math.max(0, (r.endedNanos == 0 ? now : r.endedNanos) - r.beganNanos));
        out.put("state", r.terminalState); out.put("normal_return", r.returned); out.put("result_null", r.resultNull);
        out.put("cache", Map.of("entered", r.cacheEntered, "began_nanos", r.cacheBeganNanos,
                "ended_nanos", r.cacheEndedNanos, "normal_return", r.cacheReturned, "result_null", r.cacheResultNull));
        Map<String,Object> future = new LinkedHashMap<>();
        future.put("factory_entered", r.factoryEntered); future.put("factory_began_nanos", r.factoryBeganNanos);
        future.put("factory_ended_nanos", r.factoryEndedNanos); future.put("factory_normal_return", r.factoryReturned);
        future.put("factory_result_null", r.factoryResultNull); future.put("factory_identity_hash_diagnostic", r.factoryFutureIdentity);
        future.put("schedule_calls", r.scheduleCount); future.put("additional_schedule_calls_not_retained", Math.max(0, r.scheduleCount - 1)); future.put("first_schedule_return_observed", r.scheduled);
        future.put("first_schedule_result_null", r.scheduledResultNull); future.put("scheduled_holder_reference_token", r.scheduledHolderToken);
        future.put("scheduled_identity_hash_diagnostic", r.scheduledFutureIdentity);
        future.put("schedule_status_same_reference", r.scheduleCount > 0 ? r.scheduleStatusSame : null);
        future.put("schedule_map_same_reference", r.scheduleCount > 0 ? r.scheduleMapSame : null);
        future.put("factory_is_scheduled_future", r.scheduledFutureSame);
        out.put("future", future);
        List<Map<String,Object>> holders = new ArrayList<>();
        for (HolderRead h : r.holders) holders.add(Map.of("site", h.site, "chunk_key", String.valueOf(h.chunkKey),
                "observed_nanos", h.observedNanos, "present", h.present, "reference_token", h.referenceToken,
                "identity_hash_diagnostic", h.identityHash));
        out.put("original_holder_returns", holders); out.put("holder_return_omissions", r.holderOmissions);
        out.put("holder_reference_token_omissions", r.holderReferenceOmissions);
        Map<String,Object> wait = new LinkedHashMap<>();
        wait.put("entered", r.waitEntered); wait.put("began_nanos", r.waitBeganNanos); wait.put("ended_nanos", r.waitEndedNanos);
        wait.put("normal_return", r.waitReturned); wait.put("actual_local_identity_hash_diagnostic", r.waitFutureIdentity);
        wait.put("actual_local_is_factory_future", r.waitFutureSame); out.put("original_managed_block", wait);
        Map<String,Object> join = new LinkedHashMap<>();
        join.put("entered", r.joinEntered); join.put("began_nanos", r.joinBeganNanos); join.put("ended_nanos", r.joinEndedNanos);
        join.put("normal_return", r.joinReturned); join.put("result_null", r.joinResultNull);
        join.put("receiver_identity_hash_diagnostic", r.joinFutureIdentity);
        join.put("receiver_is_factory_future", r.joinFutureSame); out.put("original_join", join);
        out.put("source_result_is_cache_result", r.sourceResultSame);
        return out;
    }

    private static Map<String,Object> snapshotLocked(Watch w, long now) {
        Map<String,Object> out = new LinkedHashMap<>();
        out.put("schema", 1); out.put("enabled", true);
        out.put("snapshot_state", w.closed ? "closed_retained_observation" : "current_retained_nonterminal_state");
        out.put("snapshot_nanos", now); out.put("observation_cutoff_nanos", w.closed ? w.closedNanos : now); out.put("armed_nanos", w.armedNanos); out.put("closed_nanos", w.closedNanos);
        out.put("close_reason", w.closeReason); out.put("player_uuid", w.playerUuid);
        out.put("player_identity_hash_diagnostic", w.playerIdentity); out.put("dimension", w.dimension);
        out.put("armed_thread", Map.of("id", w.threadId, "name", w.threadName));
        out.put("limits", Map.of("active_movements", ACTIVE_LIMIT, "active_requests", ACTIVE_LIMIT,
                "holder_returns_per_request", HOLDER_LIMIT, "first_completed", 1, "latest_completed", 2,
                "longest_completed", 2, "payload_bytes", PAYLOAD_BYTES, "payload_lines", PAYLOAD_LINES));
        out.put("scope", "Exact held actor/world/thread, original handleMovePlayer move invocation, setPosRaw target request, Level and ServerChunkCache calls. Pumped managedBlock work is masked; no unrelated worker linkage.");
        out.put("identity_semantics", "Reference tokens/equality are measured within one original request; identity hashes are diagnostic and not unique IDs.");
        out.put("future_semantics", "Only original returned references/local values and original wait/join outcomes. No future state, holder readiness, result content, or world requery.");
        out.put("coverage", "Cache and native early returns without a factory call are not classified further. Original method/call exceptions remain abrupt unwind; no exception cause is inferred.");
        Map<String,Object> counters = new LinkedHashMap<>();
        counters.put("movements", w.movements); counters.put("movement_returns", w.movementReturns); counters.put("movement_abrupt", w.movementAbrupt);
        counters.put("position_calls", w.positions); counters.put("requests", w.requests); counters.put("request_returns", w.requestReturns);
        counters.put("request_abrupt", w.requestAbrupt); counters.put("factories", w.factories); counters.put("schedules", w.schedules);
        counters.put("holder_calls", w.holderCalls); counters.put("waits", w.waits); counters.put("joins", w.joins);
        counters.put("masked_nested_scopes", w.masked); counters.put("active_scope_refusals", w.scopeRefusals);
        counters.put("observer_errors", w.errors); counters.put("completed_requests", w.completed);
        counters.put("total_completed_request_nanos", w.totalRequestNanos); counters.put("max_completed_request_nanos", w.maxRequestNanos);
        out.put("counters", counters);
        List<Map<String,Object>> moves = new ArrayList<>(); for (Movement m : w.activeMoves) moves.add(movementRow(m));
        out.put("active_movements", moves);
        List<Map<String,Object>> active = new ArrayList<>(); for (Request r : w.activeRequests) active.add(requestRow(r, w.closed ? w.closedNanos : now));
        out.put("active_requests", active);
        Map<Long,Request> kept = new LinkedHashMap<>();
        for (Request r : new Request[]{w.first, w.previous, w.latest, w.longest, w.secondLongest})
            if (r != null) kept.put(r.id, r);
        List<Map<String,Object>> history = new ArrayList<>(); for (Request r : kept.values()) history.add(requestRow(r, w.closed ? w.closedNanos : now));
        out.put("retained_completed_requests", history);
        out.put("completed_requests_not_retained", Math.max(0, w.completed - kept.size()));
        out.put("vehicle_ticking", JourneyVehicleTickingObservation.snapshot(w.step, w.stepNanos, now));
        return out;
    }

    public static void close() { close("existing_journey_phase_finished"); }
    private static void close(String reason) {
        if (!ENABLED) return;
        try {
            Watch w = watched; if (w == null) return;
            synchronized (w) {
                if (w.closed) return;
                w.closed = true; w.closedNanos = System.nanoTime(); w.closeReason = reason;
                for (Request r : w.activeRequests) { r.terminalState = "inflight_at_observer_close"; r.clearReferences(); }
                JourneyVehicleTickingObservation.close(reason);
                w.player = null; w.world = null; w.thread = null;
                // An in-flight server wrapper removes its own ThreadLocal in its original finally.
                if (CURRENT.get() != null && CURRENT.get().watch == w) CURRENT.remove();
            }
        } catch (Throwable ignored) { error(); }
    }

    /** Called only by the fixture's existing report cadence/terminal publication. */
    public static Map<String,Object> snapshot(String fixtureStep, boolean terminal) {
        if (!ENABLED) return Map.of();
        try {
            Watch w = watched;
            if (w == null) return Map.of("schema", 1, "enabled", true, "snapshot_state", "not_armed");
            if (terminal) close("existing_fixture_terminal_report");
            Map<String,Object> out;
            synchronized (w) {
                if (!w.closed) { w.step = cut(fixtureStep, 240); w.stepNanos = System.nanoTime(); }
                out = snapshotLocked(w, System.nanoTime());
            }
            String json = new GsonBuilder().serializeNulls().setPrettyPrinting().create().toJson(out);
            long lines = json.chars().filter(ch -> ch == '\n').count() + 1;
            int bytes = json.getBytes(StandardCharsets.UTF_8).length;
            if (bytes > PAYLOAD_BYTES || lines > PAYLOAD_LINES)
                return Map.of("schema", 1, "enabled", true, "snapshot_state", "payload_bound",
                        "original_snapshot_bytes", bytes, "original_snapshot_lines", lines,
                        "payload_limit_bytes", PAYLOAD_BYTES, "payload_limit_lines", PAYLOAD_LINES);
            return out;
        } catch (Throwable ignored) {
            error(); return Map.of("schema", 1, "enabled", true, "snapshot_state", "observer_snapshot_error");
        }
    }
}
