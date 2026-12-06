package com.huntersandgates.platform;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Caller-owned passive observation of one original standable invocation.
 * With no open caller scope every tap is an identity operation. No native
 * getter, terrain lookup, collision query or actor mutation occurs here.
 */
public final class StandableObservation {
    private StandableObservation() {}

    public static final int SERVER_LEVEL = 0;
    public static final int FINITE_DESTINATION = 1;
    public static final int BODY_BELOW_MIN_HEIGHT = 2;
    public static final int BODY_ABOVE_MAX_HEIGHT = 3;
    public static final int BODY_OUTSIDE_WORLD_BORDER = 4;
    public static final int BODY_AREA_AVAILABLE = 5;
    public static final int BODY_NO_COLLISION = 6;
    public static final int BODY_LOADED_AND_UNOBSTRUCTED = 7;
    public static final int FLOOR_CHUNK_PRESENT = 8;
    public static final int BODY_CONTAINS_LIQUID = 9;
    public static final int FLOOR_STURDY_UP = 10;
    private static final String[] NAMES = {
        "server_level", "finite_destination", "body_below_min_height",
        "body_above_max_height", "body_outside_world_border",
        "body_area_available", "body_no_collision",
        "body_loaded_and_unobstructed", "floor_chunk_present",
        "body_contains_liquid", "floor_sturdy_up"
    };
    private static final ThreadLocal<Scope> CURRENT = new ThreadLocal<>();

    public static final class Scope {
        private Scope parent;
        private Thread thread;
        private LivingEntity actor;
        private Vec3 destination;
        private Level level;
        private AABB expectedBody;
        private final Trace trace;
        private boolean closed;
        private boolean publicationClaimed;
        private boolean supportReturned;
        private boolean supportResult;

        private Scope(Scope parent, LivingEntity actor, Vec3 destination) {
            this.parent = parent;
            this.thread = Thread.currentThread();
            this.actor = actor;
            this.destination = destination;
            this.trace = new Trace(this);
        }
    }

    /** Contains only scalar facts plus its synchronously owned scope. */
    public static final class Trace {
        private final Scope scope;
        private final boolean[] captured = new boolean[NAMES.length];
        private final boolean[] values = new boolean[NAMES.length];
        private final double[] body = new double[6];
        private boolean entered;
        private boolean active;
        private boolean ended;
        private boolean bodyCaptured;
        private boolean bodyArmed;
        private boolean bodyEntered;
        private boolean bodyActive;
        private boolean bodyEnded;
        private boolean feetConstructed;
        private boolean observerError;
        private boolean saturated;
        private int chunkReturns;
        private int missingChunks;
        private boolean firstMissingChunk;
        private int firstMissingX;
        private int firstMissingZ;
        private int blockStateReturns;
        private int unavailableNeighbourReturns;

        private Trace(Scope scope) { this.scope = scope; }
    }

    /** Opening is explicit; an unentered or nested scope cannot borrow another token. */
    public static Scope begin(LivingEntity actor, Vec3 destination) {
        Scope parent = null;
        Scope scope = null;
        try {
            parent = CURRENT.get();
            if (parent != null && (parent.closed || parent.thread != Thread.currentThread())) parent = null;
            scope = new Scope(parent, actor, destination);
            CURRENT.set(scope);
            return scope;
        } catch (Throwable unavailable) {
            release(scope);
            return null;
        }
    }

    public static boolean supportWrite(Scope scope, boolean value) {
        try {
            if (valid(scope) && !scope.supportReturned) {
                scope.supportReturned = true;
                scope.supportResult = value;
            }
        } catch (Throwable unavailable) { error(scope); }
        return value;
    }

    public static Trace enter(LivingEntity actor, Vec3 destination) {
        try {
            Scope scope = CURRENT.get();
            if (!valid(scope) || scope.actor != actor || scope.destination != destination
                    || scope.trace.entered) return null;
            Trace trace = scope.trace;
            trace.entered = true;
            trace.active = true;
            return trace;
        } catch (Throwable unavailable) { return null; }
    }

    public static Level level(Trace trace, Level value) {
        try {
            if (active(trace)) {
                trace.scope.level = value;
                record(trace, SERVER_LEVEL, value instanceof ServerLevel);
            }
        } catch (Throwable unavailable) { error(trace); }
        return value;
    }

    public static AABB body(Trace trace, AABB value) {
        try {
            if (active(trace) && value != null && !trace.bodyCaptured) {
                trace.body[0] = value.minX; trace.body[1] = value.minY; trace.body[2] = value.minZ;
                trace.body[3] = value.maxX; trace.body[4] = value.maxY; trace.body[5] = value.maxZ;
                trace.bodyCaptured = true;
            }
        } catch (Throwable unavailable) { error(trace); }
        return value;
    }

    /** No BlockPos getter is added: only successful original construction is recorded. */
    public static <T> T feet(Trace trace, T value) {
        try { if (active(trace)) trace.feetConstructed = value != null; }
        catch (Throwable unavailable) { error(trace); }
        return value;
    }

    public static boolean predicate(Trace trace, int index, boolean value) {
        try { if (active(trace)) record(trace, index, value); }
        catch (Throwable unavailable) { error(trace); }
        return value;
    }

    /** This tap is the original helper's last argument: no native call intervenes. */
    public static AABB bodyArgument(Trace trace, AABB value) {
        try {
            if (active(trace) && !trace.bodyArmed && !trace.bodyEntered) {
                trace.scope.expectedBody = value;
                trace.bodyArmed = true;
            }
        } catch (Throwable unavailable) { error(trace); }
        return value;
    }

    public static Trace enterBody(ServerLevel level, Entity actor, AABB body) {
        try {
            Scope scope = CURRENT.get();
            if (!valid(scope)) return null;
            Trace trace = scope.trace;
            if (!trace.active || !trace.bodyArmed) return null;
            trace.bodyArmed = false;
            AABB expected = scope.expectedBody;
            scope.expectedBody = null;
            if (scope.actor != actor || scope.level != level || expected != body
                    || trace.bodyEntered) {
                trace.observerError = true;
                return null;
            }
            trace.bodyEntered = true;
            trace.bodyActive = true;
            return trace;
        } catch (Throwable unavailable) { return null; }
    }

    public static boolean terrainPredicate(Trace trace, int index, boolean value) {
        try { if (terrainActive(trace)) record(trace, index, value); }
        catch (Throwable unavailable) { error(trace); }
        return value;
    }

    public static <T> T chunk(Trace trace, int x, int z, T value) {
        try {
            if (terrainActive(trace)) {
                trace.chunkReturns = increment(trace, trace.chunkReturns);
                if (value == null) {
                    trace.missingChunks = increment(trace, trace.missingChunks);
                    if (!trace.firstMissingChunk) {
                        trace.firstMissingX = x; trace.firstMissingZ = z;
                        trace.firstMissingChunk = true;
                    }
                }
            }
        } catch (Throwable unavailable) { error(trace); }
        return value;
    }

    /** This is a view fallback, not evidence of a real solid native block. */
    public static boolean unavailableNeighbour(Trace trace, boolean value) {
        try {
            if (terrainActive(trace)) {
                trace.blockStateReturns = increment(trace, trace.blockStateReturns);
                if (value) trace.unavailableNeighbourReturns = increment(trace, trace.unavailableNeighbourReturns);
            }
        } catch (Throwable unavailable) { error(trace); }
        return value;
    }

    public static void endBody(Trace trace) {
        try {
            if (trace != null && trace.scope.thread == Thread.currentThread()) {
                trace.bodyActive = false;
                trace.bodyEnded = true;
            }
        } catch (Throwable unavailable) { error(trace); }
    }

    public static void end(Trace trace) {
        try {
            if (trace != null && trace.scope.thread == Thread.currentThread()) {
                trace.active = false;
                trace.ended = true;
                trace.bodyArmed = false;
                trace.scope.expectedBody = null;
            }
        } catch (Throwable unavailable) { error(trace); }
    }

    /**
     * The first publication attempt consumes the scope before allocation.
     * A null result means unavailable/already attempted, never a false predicate.
     * The caller must pass whether its original call returned, not infer it here.
     */
    public static Map<String, Object> finish(Scope scope, boolean originalReturned, boolean originalValue) {
        try {
            if (!valid(scope) || scope.publicationClaimed) return null;
            scope.publicationClaimed = true;
            Trace trace = scope.trace;
            var out = new LinkedHashMap<String, Object>();
            out.put("original_call_returned", originalReturned);
            out.put("original_call_result", originalReturned ? originalValue : null);
            out.put("standable_entered", trace.entered);
            out.put("standable_scope_ended", trace.ended);
            out.put("body_helper_entered", trace.bodyEntered);
            out.put("body_helper_scope_ended", trace.bodyEnded);
            out.put("original_support_setBlock", observed(scope.supportReturned, scope.supportResult));
            out.put("translated_body_captured", trace.bodyCaptured);
            out.put("translated_body", trace.bodyCaptured ? new String[] {
                    number(trace.body[0]), number(trace.body[1]), number(trace.body[2]),
                    number(trace.body[3]), number(trace.body[4]), number(trace.body[5]) } : null);
            out.put("feet_construction_captured_nonnull", trace.feetConstructed);
            var predicates = new LinkedHashMap<String, Object>();
            for (int i = 0; i < NAMES.length; i++) predicates.put(NAMES[i], observed(trace.captured[i], trace.values[i]));
            out.put("original_predicates", predicates);
            out.put("original_body_chunk_returns", Integer.toString(trace.chunkReturns));
            out.put("original_body_missing_chunks", Integer.toString(trace.missingChunks));
            out.put("first_missing_body_chunk", trace.firstMissingChunk
                    ? new String[] { Integer.toString(trace.firstMissingX), Integer.toString(trace.firstMissingZ) } : null);
            out.put("original_view_block_state_decisions", Integer.toString(trace.blockStateReturns));
            out.put("original_view_unavailable_neighbour_decisions", Integer.toString(trace.unavailableNeighbourReturns));
            out.put("counter_saturated", trace.saturated);
            out.put("observer_error", trace.observerError);
            return out;
        } catch (Throwable unavailable) {
            return null;
        } finally {
            release(scope);
        }
    }

    private static Map<String, Object> observed(boolean captured, boolean value) {
        var out = new LinkedHashMap<String, Object>();
        out.put("captured_normal_return", captured);
        out.put("value", captured ? value : null);
        return out;
    }

    private static String number(double value) { return Double.toString(value); }
    private static int increment(Trace trace, int value) {
        if (value == Integer.MAX_VALUE) { trace.saturated = true; return value; }
        return value + 1;
    }
    private static void record(Trace trace, int index, boolean value) {
        if (index < 0 || index >= NAMES.length || trace.captured[index]) {
            trace.observerError = true; return;
        }
        trace.values[index] = value;
        trace.captured[index] = true;
    }
    private static boolean valid(Scope scope) {
        return scope != null && !scope.closed && scope.thread == Thread.currentThread() && CURRENT.get() == scope;
    }
    private static boolean active(Trace trace) { return trace != null && valid(trace.scope) && trace.active; }
    private static boolean terrainActive(Trace trace) { return active(trace) && trace.bodyActive; }
    private static void error(Trace trace) { try { if (trace != null) trace.observerError = true; } catch (Throwable ignored) {} }
    private static void error(Scope scope) { try { if (scope != null) error(scope.trace); } catch (Throwable ignored) {} }

    private static void release(Scope scope) {
        try {
            if (scope == null || scope.thread != Thread.currentThread()) return;
            scope.closed = true;
            Scope parent = scope.parent;
            scope.actor = null; scope.destination = null; scope.level = null; scope.expectedBody = null;
            scope.trace.active = false; scope.trace.bodyActive = false; scope.trace.bodyArmed = false;
            scope.parent = null;
            scope.thread = null;
            if (CURRENT.get() == scope) {
                if (parent == null || parent.closed || parent.thread != Thread.currentThread()) CURRENT.remove();
                else CURRENT.set(parent);
            }
        } catch (Throwable unavailable) {
            error(scope);
        }
    }
}
