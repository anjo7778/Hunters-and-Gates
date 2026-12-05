package com.huntersandgates.test.client;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/**
 * Passive companion to the original journey movement witness. References enter only
 * through the fixture's already-verified passenger and original native call operands.
 * No entity/chunk lookup, ticking predicate, future, callback, or gameplay write is added.
 */
public final class JourneyVehicleTickingObservation {
    private static final boolean ENABLED = Boolean.getBoolean("huntersgates.modernSmoke")
            && Boolean.getBoolean("huntersgates.journeyMovementChunkObservation");
    private static final int ACTIVE_LIMIT = 2, REFERENCE_LIMIT = 3;
    private static final String[] SITES = {
            "diagnostics_uuid_lookup", "native_ticking_start", "native_ticking_end",
            "subject_is_removed", "discard_policy", "entity_frozen", "entity_ticking_range",
            "tick_nonpassenger", "original_entity_tick"
    };
    private static final String[] RETURNS = {"entity", "void", "void", "boolean", "boolean",
            "boolean", "boolean", "void", "void"};
    private static final ThreadLocal<WorldScope> OWNER = new ThreadLocal<>();
    private static volatile Watch watched;

    private JourneyVehicleTickingObservation() {}

    private static final class Watch {
        ServerPlayer player;
        ServerLevel world;
        Thread thread;
        Object manager;
        final String playerUuid, dimension;
        final int playerIdentity;
        final long armedNanos;
        boolean closed;
        String closeReason = "";
        long closedNanos, errors, scopeRefusals, ownerScopeRefusals;
        long ownerCalls, ownerMismatches, ownerObservedNanos, worldEntries, worldReturns, worldAbrupt;
        int managerIdentity;
        long subjectsBegun;
        Subject subject;
        Watch(ServerPlayer player) {
            this.player = player; world = player.serverLevel(); thread = Thread.currentThread();
            playerUuid = player.getUUID().toString(); playerIdentity = System.identityHashCode(player);
            dimension = cut(world.dimension().location().toString(), 160);
            armedNanos = System.nanoTime();
        }
    }
    private static final class Subject {
        Entity boarded, held;
        final UUID ticket, vehicleId, entityId;
        final long ordinal, boundNanos;
        final int boardedIdentity;
        boolean closed;
        long closedNanos;
        String closeReason = "";
        long heldSamples, heldReferenceChanges, heldObservedNanos, heldWorldTick;
        int heldIdentity, heldNativeTicks;
        boolean heldSameBoarded;
        double heldX, heldY, heldZ;
        long nextCall, completed, refusals;
        final Site[] sites = new Site[SITES.length];
        final List<Call> active = new ArrayList<>(ACTIVE_LIMIT);
        Call first, previous, latest, longest, secondLongest;
        Subject(Watch w, Entity body, UUID ticket, UUID vehicleId, UUID entityId) {
            boarded = held = body; this.ticket = ticket; this.vehicleId = vehicleId; this.entityId = entityId;
            ordinal = ++w.subjectsBegun; boundNanos = System.nanoTime(); boardedIdentity = System.identityHashCode(body);
            for (int i = 0; i < sites.length; i++) sites[i] = new Site();
        }
        void clearReferences() { boarded = null; held = null; }
    }
    private static final class Site {
        long entered, normal, abrupt, trueReturns, falseReturns, nullReturns, nonnullReturns, lastCall, lastNanos;
        Boolean lastBoolean;
    }
    /** Opaque original-call token. It retains no entity, manager, or lookup-result reference. */
    public static final class Call {
        final Watch watch;
        final Subject subject;
        final int site, entityIdentity, ticksBefore;
        final long id, beganNanos, chunkKey;
        final boolean hasChunkKey, sameBoarded, sameHeld;
        long endedNanos;
        int ticksAfter;
        boolean completed, returned;
        Boolean value, resultNull, resultSameBoarded, resultSameHeld, resultUuidMatches, resultWorldMatches;
        int resultIdentity, resultNativeTicks;
        Call(Watch w, Subject s, int site, Entity body, boolean hasChunkKey, long chunkKey) {
            watch = w; subject = s; this.site = site; id = ++s.nextCall; beganNanos = System.nanoTime();
            this.hasChunkKey = hasChunkKey; this.chunkKey = chunkKey;
            entityIdentity = body == null ? 0 : System.identityHashCode(body);
            ticksBefore = body == null ? 0 : body.tickCount;
            sameBoarded = body != null && body == s.boarded; sameHeld = body != null && body == s.held;
        }
    }
    /** Owner mask for the existing ServerLevel.tick call, including nested other-world ticks. */
    public static final class WorldScope {
        final WorldScope previous;
        final Watch watch;
        final int depth;
        final boolean matched;
        WorldScope(WorldScope previous, Watch watch, int depth, boolean matched) {
            this.previous = previous; this.watch = watch; this.depth = depth; this.matched = matched;
        }
    }

    private static String cut(String text, int limit) { return text.length() <= limit ? text : text.substring(0, limit); }
    private static void error() {
        try { Watch w = watched; if (w != null) synchronized (w) { w.errors++; } }
        catch (Throwable ignored) {}
    }
    private static boolean live(Watch w) {
        return w != null && w == watched && !w.closed && Thread.currentThread() == w.thread;
    }
    private static boolean owner(Watch w) {
        WorldScope scope = OWNER.get();
        return scope != null && scope.watch == w && scope.matched && live(w);
    }
    private static boolean subject(Watch w, Subject s, Entity body) {
        return live(w) && s != null && s == w.subject && !s.closed && body != null
                && (body == s.boarded || body == s.held) && body.level() == w.world;
    }

    public static void arm(ServerPlayer player) {
        if (!ENABLED) return;
        try { if (watched == null && player != null) watched = new Watch(player); }
        catch (Throwable ignored) { error(); }
    }
    /** Called after the original boarding assertions, or with the original observe() local and clock value. */
    public static void held(ServerPlayer player, Entity body, UUID ticket, UUID vehicleId, UUID entityId,
            long originalWorldTick, boolean boarding) {
        if (!ENABLED) return;
        try {
            Watch w = watched;
            if (!live(w) || player != w.player || body == null || body.level() != w.world
                    || ticket == null || vehicleId == null || entityId == null || !entityId.equals(body.getUUID())) return;
            synchronized (w) {
                if (!live(w)) return;
                Subject s = w.subject;
                if (boarding) {
                    if (s != null) closeSubject(s, "next_original_verified_road_boarding");
                    s = new Subject(w, body, ticket, vehicleId, entityId); w.subject = s;
                } else if (s == null || s.closed || !s.ticket.equals(ticket) || !s.vehicleId.equals(vehicleId)
                        || !s.entityId.equals(entityId)) {
                    w.scopeRefusals++; return;
                }
                if (s.held != body) s.heldReferenceChanges++;
                s.held = body; s.heldSamples++; s.heldObservedNanos = System.nanoTime();
                s.heldWorldTick = originalWorldTick; s.heldIdentity = System.identityHashCode(body);
                s.heldSameBoarded = body == s.boarded; s.heldNativeTicks = body.tickCount;
                s.heldX = body.getX(); s.heldY = body.getY(); s.heldZ = body.getZ();
            }
        } catch (Throwable ignored) { error(); }
    }
    public static void release(ServerPlayer player, UUID ticket) {
        if (!ENABLED) return;
        try {
            Watch w = watched;
            if (!live(w) || player != w.player) return;
            synchronized (w) {
                if (live(w) && w.subject != null && w.subject.ticket.equals(ticket))
                    closeSubject(w.subject, "original_road_completion_checks_passed");
            }
        } catch (Throwable ignored) { error(); }
    }

    public static WorldScope beginWorld(ServerLevel level) {
        if (!ENABLED) return null;
        WorldScope scope = null;
        try {
            Watch w = watched; WorldScope previous = OWNER.get();
            if ((!live(w) || level != w.world) && previous == null) return null;
            int depth = previous == null ? 1 : previous.depth + 1;
            boolean matched = live(w) && level == w.world && depth <= ACTIVE_LIMIT;
            scope = new WorldScope(previous, w, depth, matched);
            if (w != null) synchronized (w) {
                if (matched) w.worldEntries++;
                else if (live(w) && level == w.world) w.ownerScopeRefusals++;
            }
            OWNER.set(scope); return scope;
        } catch (Throwable ignored) {
            if (scope != null) restore(scope);
            error(); return null;
        }
    }
    private static void restore(WorldScope scope) {
        try { if (scope.previous == null) OWNER.remove(); else OWNER.set(scope.previous); }
        catch (Throwable ignored) { error(); }
    }
    public static void endWorld(WorldScope scope, boolean returned) {
        if (scope == null) return;
        try {
            Watch w = scope.watch;
            if (w != null && scope.matched) synchronized (w) {
                if (!w.closed) { if (returned) w.worldReturns++; else w.worldAbrupt++; }
            }
        } catch (Throwable ignored) { error(); }
        finally { restore(scope); }
    }
    /** Actual receiver of the original entityManager.tick invocation in the same original ServerLevel.tick. */
    public static void managerReceiver(ServerLevel level, Object manager) {
        if (!ENABLED) return;
        try {
            Watch w = watched;
            if (!owner(w) || level != w.world || manager == null) return;
            synchronized (w) {
                if (!owner(w)) return;
                w.ownerCalls++; w.ownerObservedNanos = System.nanoTime();
                if (w.manager == null) { w.manager = manager; w.managerIdentity = System.identityHashCode(manager); }
                else if (w.manager != manager) w.ownerMismatches++;
            }
        } catch (Throwable ignored) { error(); }
    }

    private static Call enter(Watch w, Subject s, int site, Entity body, boolean keyPresent, long key) {
        Site count = s.sites[site]; count.entered++;
        if (s.active.size() >= ACTIVE_LIMIT) { s.refusals++; return null; }
        Call call = new Call(w, s, site, body, keyPresent, key); s.active.add(call); return call;
    }
    public static Call lookup(ServerLevel level, UUID vehicleId, UUID entityId) {
        if (!ENABLED) return null;
        try {
            Watch w = watched;
            if (!live(w) || level != w.world) return null;
            synchronized (w) {
                Subject s = w.subject;
                if (!live(w) || s == null || s.closed || !s.vehicleId.equals(vehicleId) || !s.entityId.equals(entityId)) return null;
                return enter(w, s, 0, null, false, 0);
            }
        } catch (Throwable ignored) { error(); return null; }
    }
    public static Call lifecycle(Object manager, Object entity, boolean starting) {
        if (!ENABLED) return null;
        try {
            Watch w = watched;
            if (!live(w) || !(entity instanceof Entity body)) return null;
            synchronized (w) {
                Subject s = w.subject;
                if (!subject(w, s, body)) return null;
                if (manager != w.manager || manager == null) { w.scopeRefusals++; return null; }
                return enter(w, s, starting ? 1 : 2, body, false, 0);
            }
        } catch (Throwable ignored) { error(); return null; }
    }
    /** Existing per-entity predicate or tick call; site indices are fixed by the source-bound wrappers. */
    public static Call nativeCall(Entity body, int site, boolean keyPresent, long key) {
        if (!ENABLED) return null;
        try {
            Watch w = watched;
            if (!owner(w)) return null;
            synchronized (w) {
                Subject s = w.subject;
                if (!owner(w) || !subject(w, s, body) || site < 3 || site >= SITES.length) return null;
                return enter(w, s, site, body, keyPresent, key);
            }
        } catch (Throwable ignored) { error(); return null; }
    }
    public static Call removed(Entity receiver, Entity loopEntity) {
        if (receiver != loopEntity) return null; // The carrier's separate isRemoved call is outside this subject witness.
        return nativeCall(loopEntity, 3, false, 0);
    }
    public static Call discard(ServerLevel level, Entity body) {
        if (!ENABLED) return null;
        try { Watch w = watched; return w != null && level == w.world ? nativeCall(body, 4, false, 0) : null; }
        catch (Throwable ignored) { error(); return null; }
    }
    public static Call tick(ServerLevel level, Entity body) {
        if (!ENABLED) return null;
        try { Watch w = watched; return w != null && level == w.world ? nativeCall(body, 7, false, 0) : null; }
        catch (Throwable ignored) { error(); return null; }
    }

    private static long duration(Call call) { return call.endedNanos - call.beganNanos; }
    private static void retain(Subject s, Call call) {
        s.completed++; s.previous = s.latest; s.latest = call;
        if (s.first == null) s.first = call;
        if (s.longest == null || duration(call) > duration(s.longest)) { s.secondLongest = s.longest; s.longest = call; }
        else if (s.secondLongest == null || duration(call) > duration(s.secondLongest)) s.secondLongest = call;
    }
    public static void finish(Call call, boolean returned, Boolean value, Entity body, Entity lookupResult) {
        if (call == null) return;
        try { synchronized (call.watch) {
            Watch w = call.watch; Subject s = call.subject;
            if (w.closed || s.closed || s != w.subject) return;
            call.endedNanos = System.nanoTime(); call.completed = true; call.returned = returned; call.value = returned ? value : null;
            if (body != null) call.ticksAfter = body.tickCount;
            Site count = s.sites[call.site];
            if (returned) count.normal++; else count.abrupt++;
            if (returned && value != null) { if (value) count.trueReturns++; else count.falseReturns++; }
            if (returned && call.site == 0) {
                call.resultNull = lookupResult == null;
                call.resultSameBoarded = lookupResult == s.boarded; call.resultSameHeld = lookupResult == s.held;
                if (lookupResult == null) count.nullReturns++;
                else {
                    count.nonnullReturns++; call.resultIdentity = System.identityHashCode(lookupResult);
                    call.resultUuidMatches = s.entityId.equals(lookupResult.getUUID()); call.resultWorldMatches = lookupResult.level() == w.world;
                    call.resultNativeTicks = lookupResult.tickCount;
                }
            }
            count.lastCall = call.id; count.lastNanos = call.endedNanos; count.lastBoolean = call.value;
            s.active.remove(call); retain(s, call);
        }} catch (Throwable ignored) { error(); }
    }

    private static void closeSubject(Subject s, String reason) {
        if (s.closed) return;
        s.closed = true; s.closedNanos = System.nanoTime(); s.closeReason = reason;
        s.clearReferences();
    }
    public static void close(String reason) {
        if (!ENABLED) return;
        try {
            Watch w = watched; if (w == null) return;
            synchronized (w) {
                if (w.closed) return;
                w.closed = true; w.closedNanos = System.nanoTime(); w.closeReason = cut(reason, 160);
                if (w.subject != null) closeSubject(w.subject, w.closeReason);
                w.player = null; w.world = null; w.thread = null; w.manager = null;
                WorldScope scope = OWNER.get();
                if (scope != null && scope.watch == w) OWNER.remove();
                // A server wrapper still in flight restores its own mask in its original finally.
            }
        } catch (Throwable ignored) { error(); }
    }

    private static Map<String,Object> row(Call call) {
        Map<String,Object> out = new LinkedHashMap<>();
        out.put("call_id", call.id); out.put("site", SITES[call.site]); out.put("return_type", RETURNS[call.site]);
        out.put("began_nanos", call.beganNanos); out.put("ended_nanos", call.endedNanos);
        out.put("state", call.completed ? "completed" : "inflight_at_snapshot_or_close");
        out.put("normal_return", call.completed ? call.returned : null); out.put("boolean_return", call.value);
        out.put("same_boarded_reference", call.site == 0 ? null : call.sameBoarded); out.put("same_latest_held_reference", call.site == 0 ? null : call.sameHeld);
        out.put("entity_identity_hash_diagnostic", call.site == 0 ? null : call.entityIdentity);
        out.put("native_ticks_before", call.site == 0 ? null : call.ticksBefore);
        out.put("native_ticks_after", call.completed && call.site != 0 ? call.ticksAfter : null);
        out.put("original_chunk_key", call.hasChunkKey ? String.valueOf(call.chunkKey) : null);
        if (call.site == 0) {
            Map<String,Object> result = new LinkedHashMap<>();
            result.put("is_null", call.resultNull); result.put("same_boarded_reference", call.resultSameBoarded);
            result.put("same_latest_held_reference", call.resultSameHeld); result.put("uuid_matches", call.resultUuidMatches);
            result.put("world_matches", call.resultWorldMatches); result.put("identity_hash_diagnostic", call.resultIdentity);
            result.put("native_ticks", call.resultNull != null && !call.resultNull ? call.resultNativeTicks : null);
            out.put("original_lookup_result", result);
        }
        return out;
    }
    public static Map<String,Object> snapshot(String step, long stepNanos, long snapshotNanos) {
        if (!ENABLED) return Map.of();
        try {
            Watch w = watched;
            if (w == null) return Map.of("schema", 1, "state", "not_armed");
            synchronized (w) {
                Map<String,Object> out = new LinkedHashMap<>();
                out.put("schema", 1); out.put("state", w.closed ? "closed_retained_observation" : "current_retained_nonterminal_state");
                out.put("snapshot_nanos", snapshotNanos); out.put("armed_nanos", w.armedNanos); out.put("closed_nanos", w.closedNanos);
                out.put("close_reason", w.closeReason); out.put("player_uuid", w.playerUuid);
                out.put("player_identity_hash_diagnostic", w.playerIdentity); out.put("dimension", w.dimension);
                out.put("last_published_fixture_step", step); out.put("step_observed_nanos", stepNanos);
                out.put("scope", "Original verified passenger references and diagnostics UUID lookup; actual owner-scoped native predicates/callbacks. No requery, inferred membership, or future polling.");
                out.put("coverage", "Only the current or last road subject is retained. Native sites not invoked, masked, before subject binding, after close, or beyond active scope capacity are not false predicate returns. Initial ticking membership is unavailable.");
                out.put("reference_semantics", "At most boarded body, latest verified held body, and original owning manager are retained. A different same-UUID lookup result is compared but never adopted. Identity hashes are not unique IDs.");
                out.put("limits", Map.of("active_calls", ACTIVE_LIMIT, "native_references", REFERENCE_LIMIT, "retained_subjects", 1,
                        "first_completed_calls", 1, "latest_completed_calls", 2, "longest_completed_calls", 2,
                        "payload", "inside_unchanged_parent_65536_bytes_2048_lines"));
                out.put("subjects_begun", w.subjectsBegun); out.put("previous_subjects_not_retained", Math.max(0, w.subjectsBegun - 1));
                out.put("observer_errors", w.errors); out.put("scope_refusals", w.scopeRefusals); out.put("owner_scope_refusals", w.ownerScopeRefusals);
                out.put("original_world_tick", Map.of("entered", w.worldEntries, "normal_returns", w.worldReturns, "abrupt_unwinds", w.worldAbrupt));
                out.put("original_manager_receiver", Map.of("binding_state", w.ownerCalls == 0 ? "not_observed" : "original_receiver_observed",
                        "observations", w.ownerCalls, "identity_hash_diagnostic", w.managerIdentity,
                        "different_receiver_observations", w.ownerMismatches, "last_observed_nanos", w.ownerObservedNanos));
                Subject s = w.subject;
                if (s == null) { out.put("subject", null); return out; }
                Map<String,Object> context = new LinkedHashMap<>();
                context.put("ordinal", s.ordinal); context.put("ticket_uuid", s.ticket.toString()); context.put("vehicle_uuid", s.vehicleId.toString());
                context.put("entity_uuid", s.entityId.toString()); context.put("bound_nanos", s.boundNanos); context.put("closed_nanos", s.closedNanos);
                context.put("state", s.closed ? "closed" : "active"); context.put("close_reason", s.closeReason);
                context.put("boarded_identity_hash_diagnostic", s.boardedIdentity);
                context.put("held_observations", s.heldSamples); context.put("held_reference_changes", s.heldReferenceChanges);
                context.put("last_held_observed_nanos", s.heldObservedNanos); context.put("last_original_world_tick", s.heldWorldTick);
                context.put("last_held_identity_hash_diagnostic", s.heldIdentity); context.put("last_held_same_boarded_reference", s.heldSameBoarded);
                context.put("last_held_native_ticks", s.heldNativeTicks); context.put("last_held_position", List.of(s.heldX, s.heldY, s.heldZ));
                out.put("subject", context);
                List<Map<String,Object>> sites = new ArrayList<>();
                for (int i = 0; i < s.sites.length; i++) {
                    Site count = s.sites[i]; Map<String,Object> c = new LinkedHashMap<>();
                    c.put("site", SITES[i]); c.put("return_type", RETURNS[i]); c.put("entered", count.entered);
                    c.put("normal_returns", count.normal); c.put("abrupt_unwinds", count.abrupt);
                    c.put("true_returns", count.trueReturns); c.put("false_returns", count.falseReturns);
                    c.put("null_entity_returns", count.nullReturns); c.put("nonnull_entity_returns", count.nonnullReturns);
                    c.put("last_completed_call_id", count.lastCall); c.put("last_completed_nanos", count.lastNanos);
                    c.put("last_boolean_return", count.lastBoolean); sites.add(c);
                }
                out.put("original_sites", sites); out.put("active_scope_refusals", s.refusals);
                List<Map<String,Object>> active = new ArrayList<>(); for (Call call : s.active) active.add(row(call));
                out.put("active_calls", active);
                Map<Long,Call> kept = new LinkedHashMap<>();
                for (Call call : new Call[]{s.first, s.previous, s.latest, s.longest, s.secondLongest})
                    if (call != null) kept.put(call.id, call);
                List<Map<String,Object>> completed = new ArrayList<>(); for (Call call : kept.values()) completed.add(row(call));
                out.put("retained_completed_calls", completed);
                out.put("completed_calls", s.completed); out.put("completed_calls_not_retained", Math.max(0, s.completed - kept.size()));
                return out;
            }
        } catch (Throwable ignored) { error(); return Map.of("schema", 1, "state", "observer_snapshot_error"); }
    }
}
