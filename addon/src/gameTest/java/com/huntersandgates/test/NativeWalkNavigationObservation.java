package com.huntersandgates.test;

import com.google.gson.Gson;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

/** Passive GameTest observation of calls the original native navigation owner
 * already makes. It never queries, installs, advances or stops a path. Only
 * explicitly registered original bodies with an active original WALK ticket
 * retain events; unrelated native navigation has no observation session. */
public final class NativeWalkNavigationObservation {
    private static final Gson JSON = new Gson();
    private static final int BODY_LIMIT = 4, FIRST_LIMIT = 12, LAST_LIMIT = 48, NODE_LIMIT = 64;
    private static final int ROW_BYTES = 64 * 1024, FIRST_BYTES = 512 * 1024, LAST_BYTES = 1536 * 1024;
    private static final Map<Mob, Session> ACTIVE = new IdentityHashMap<>();
    private NativeWalkNavigationObservation() {}

    public static Session register(Villager body, BooleanSupplier enabled,
            Supplier<Map<String, Object>> context, Map<String, Object> declaration) {
        var session = new Session(body, enabled, context);
        try {
            session.declaration = boundedMetadata(declaration);
            session.runtime = boundedMetadata(Map.of("body", runtimeType(body.getClass()),
                    "navigation", runtimeType(body.getNavigation().getClass()),
                    "native_navigation", runtimeType(PathNavigation.class)));
            if (!(body.level() instanceof ServerLevel level) || !level.getServer().isSameThread()
                    || level.getEntity(body.getUUID()) != body || ACTIVE.containsKey(body) || ACTIVE.size() >= BODY_LIMIT) {
                session.failure("registration", "Original body or bounded session ownership unavailable");
            } else ACTIVE.put(body, session);
        } catch (RuntimeException | Error failure) { session.failure("registration", failure.toString()); }
        return session;
    }

    public static void point(Mob body, PathNavigation navigation, String method, String phase,
            double x, double y, double z, Integer accuracy, double speed, Boolean returned) {
        capture(body, navigation, method, phase, row -> {
            row.put("requested_point", List.of(x, y, z)); row.put("requested_speed", speed);
            row.put("requested_accuracy", accuracy); row.put("native_return", returned);
        });
    }

    public static void query(Mob body, PathNavigation navigation, String phase, Set<BlockPos> targets,
            int padding, boolean startAbove, int accuracy, float range, Path returned) {
        capture(body, navigation, "createPath(Set,int,boolean,int,float)", phase, row -> {
            row.put("target_count", targets.size());
            row.put("targets_in_original_iteration_order", targets.stream().limit(16).map(NativeWalkNavigationObservation::block).toList());
            row.put("targets_omitted", Math.max(0, targets.size() - 16)); row.put("region_padding", padding);
            row.put("start_above", startAbove); row.put("accuracy", accuracy); row.put("actual_query_range", range);
            if (phase.equals("return")) row.put("native_returned_path", path(returned, NODE_LIMIT));
        });
    }

    public static void selected(Mob body, PathNavigation navigation, String phase, Path input, double speed, Boolean returned) {
        capture(body, navigation, "moveTo(Path,double)", phase, row -> {
            row.put("original_path_argument", path(input, NODE_LIMIT)); row.put("requested_speed", speed);
            row.put("native_return", returned);
        });
    }

    public static void stopped(Mob body, PathNavigation navigation, String phase) {
        capture(body, navigation, "stop()", phase, row -> {});
    }

    private static void capture(Mob body, PathNavigation navigation, String method, String phase,
            Consumer<Map<String, Object>> operands) {
        if (!(body.level() instanceof ServerLevel level) || !level.getServer().isSameThread()) return;
        var session = ACTIVE.get(body); if (session == null || session.closed) return;
        session.registeredCalls++;
        try { if (!session.enabled.getAsBoolean()) return; }
        catch (RuntimeException | Error failure) { session.failure("eligibility", failure.toString()); return; }
        long sequence = ++session.observed;
        try {
            var row = new LinkedHashMap<String, Object>(); row.put("sequence", sequence);
            row.put("method", method); row.put("phase", phase); row.put("tick", level.getGameTime());
            row.put("entity_tick", body.tickCount); row.put("body_uuid", body.getUUID());
            row.put("body_identity", System.identityHashCode(body)); row.put("navigation_identity", System.identityHashCode(navigation));
            row.put("same_registered_body", level.getEntity(body.getUUID()) == body);
            row.put("same_native_navigation", body.getNavigation() == navigation);
            row.put("position", vector(body.position())); row.put("velocity", vector(body.getDeltaMovement()));
            row.put("on_ground", body.onGround()); row.put("alive", body.isAlive()); row.put("removed", body.isRemoved());
            row.put("passenger", body.isPassenger()); row.put("no_ai", body.isNoAi()); row.put("no_gravity", body.isNoGravity());
            row.put("health", body.getHealth());
            row.put("navigation_path", path(navigation.getPath(), NODE_LIMIT));
            row.put("cached_navigation_target", block(navigation.getTargetPos()));
            var movement = body.getMoveControl();
            row.put("move_control", Map.of("wanted", movement.hasWanted(), "speed", movement.getSpeedModifier(),
                    "target", List.of(movement.getWantedX(), movement.getWantedY(), movement.getWantedZ())));
            if (body instanceof Villager villager) {
                var brain = villager.getBrain(); var home = brain.getMemory(MemoryModuleType.HOME).orElse(null);
                var wanted = brain.getMemory(MemoryModuleType.WALK_TARGET).orElse(null);
                row.put("sleeping", villager.isSleeping()); row.put("pose", villager.getPose().name());
                row.put("brain_home", home == null ? null : Map.of("dimension", home.dimension().location().toString(), "block", block(home.pos())));
                row.put("brain_walk_target", wanted == null ? null : vector(wanted.getTarget().currentPosition()));
                row.put("brain_path", path(brain.getMemory(MemoryModuleType.PATH).orElse(null), 0));
                row.put("brain_hurt_by", brain.hasMemoryValue(MemoryModuleType.HURT_BY));
                row.put("brain_nearest_hostile", brain.hasMemoryValue(MemoryModuleType.NEAREST_HOSTILE));
            }
            row.put("original_ticket_context", session.context.get()); operands.accept(row);
            row.put("callers", StackWalker.getInstance().walk(frames -> frames
                    .filter(frame -> !frame.getClassName().equals(NativeWalkNavigationObservation.class.getName()))
                    .limit(16).map(frame -> frame.getClassName() + "." + frame.getMethodName() + ":" + frame.getLineNumber()).toList()));
            session.retain(JSON.toJson(row));
        } catch (RuntimeException | Error failure) {
            session.captureFailures++; session.failure("capture", failure.toString());
        }
    }

    private static Map<String, Object> path(Path path, int limit) {
        if (path == null) return Map.of("present", false);
        var row = new LinkedHashMap<String, Object>(); row.put("present", true);
        row.put("identity", System.identityHashCode(path)); row.put("target", block(path.getTarget()));
        row.put("can_reach", path.canReach()); row.put("done", path.isDone()); row.put("node_count", path.getNodeCount());
        row.put("next_node_index", path.getNextNodeIndex()); row.put("end", path.getEndNode() == null ? null : block(path.getEndNode().asBlockPos()));
        var nodes = new ArrayList<Map<String, Object>>();
        for (int i = 0; i < Math.min(limit, path.getNodeCount()); i++) {
            var node = path.getNode(i); nodes.add(Map.of("index", i, "block", block(node.asBlockPos()),
                    "walked_distance", node.walkedDistance, "cost_malus", node.costMalus, "type", node.type.name()));
        }
        row.put("nodes", nodes); row.put("nodes_omitted", path.getNodeCount() - nodes.size()); return row;
    }

    private static Object block(BlockPos pos) { return pos == null ? null : List.of(pos.getX(), pos.getY(), pos.getZ()); }
    private static List<Double> vector(Vec3 position) { return List.of(position.x, position.y, position.z); }
    private static String boundedMetadata(Map<String, Object> value) {
        String json = JSON.toJson(value); int bytes = json.getBytes(StandardCharsets.UTF_8).length;
        return bytes <= ROW_BYTES ? json : JSON.toJson(Map.of("omitted", true,
                "original_payload_bytes", bytes, "payload_byte_limit", ROW_BYTES));
    }
    private static Map<String, Object> runtimeType(Class<?> type) {
        var row = new LinkedHashMap<String, Object>(); row.put("class", type.getName());
        row.put("module", type.getModule().getName()); row.put("loader", String.valueOf(type.getClassLoader()));
        var source = type.getProtectionDomain().getCodeSource(); row.put("code_source", source == null ? null : source.getLocation().toString()); return row;
    }

    public static final class Session implements AutoCloseable {
        private final Villager body;
        private final BooleanSupplier enabled;
        private final Supplier<Map<String, Object>> context;
        private final List<String> first = new ArrayList<>(), failures = new ArrayList<>();
        private final ArrayDeque<String> last = new ArrayDeque<>();
        private String declaration = "{}", runtime = "{}";
        private long registeredCalls, observed, evicted, oversized, captureFailures, failuresSeen;
        private int firstBytes, lastBytes;
        private boolean firstComplete, closed;
        private Session(Villager body, BooleanSupplier enabled, Supplier<Map<String, Object>> context) {
            this.body = body; this.enabled = enabled; this.context = context;
        }
        private void retain(String json) {
            int bytes = json.getBytes(StandardCharsets.UTF_8).length;
            if (bytes > ROW_BYTES) { oversized++; return; }
            if (!firstComplete && first.size() < FIRST_LIMIT && firstBytes + bytes <= FIRST_BYTES) {
                first.add(json); firstBytes += bytes; return;
            }
            firstComplete = true;
            while (!last.isEmpty() && (last.size() >= LAST_LIMIT || lastBytes + bytes > LAST_BYTES)) {
                lastBytes -= last.removeFirst().getBytes(StandardCharsets.UTF_8).length; evicted++;
            }
            last.addLast(json); lastBytes += bytes;
        }
        private void failure(String stage, String value) {
            failuresSeen++; if (failures.size() < 4) failures.add(stage + ": " + value.substring(0, Math.min(1024, value.length())));
        }
        public Map<String, Object> snapshot() {
            var row = new LinkedHashMap<String, Object>(); row.put("actor", body.getUUID());
            row.put("body_identity", System.identityHashCode(body)); row.put("registered_native_calls", registeredCalls);
            row.put("eligible_original_walk_events", observed); row.put("retained_events", first.size() + last.size());
            row.put("events_evicted", evicted); row.put("events_omitted_oversize", oversized); row.put("events_failed_capture", captureFailures);
            row.put("capture_or_registration_failures", failuresSeen); row.put("failure_samples", List.copyOf(failures));
            row.put("declaration", JsonParser.parseString(declaration)); row.put("runtime_types", JsonParser.parseString(runtime));
            row.put("first", first.stream().map(JsonParser::parseString).toList());
            row.put("last", last.stream().map(JsonParser::parseString).toList());
            row.put("retained_row_payload_bytes", firstBytes + lastBytes);
            row.put("metadata_object_byte_limit", ROW_BYTES);
            row.put("limits", Map.of("first_events", FIRST_LIMIT, "last_events", LAST_LIMIT, "row_bytes", ROW_BYTES,
                    "first_payload_bytes", FIRST_BYTES, "last_payload_bytes", LAST_BYTES, "nodes_per_path", NODE_LIMIT,
                    "targets", 16, "callers", 16, "failure_samples", 4));
            return row;
        }
        @Override public void close() { closed = true; if (ACTIVE.get(body) == this) ACTIVE.remove(body); }
    }
}
