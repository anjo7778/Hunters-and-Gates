package com.huntersandgates.test;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Fixture input and observation only. Native move/ticks own the airborne leg and its eventual landing. */
final class NativeDivineTransitSettlement implements AutoCloseable {
    private static final int MAX_TICKS = 32;
    private static final int MAX_JUMP_INPUTS = 3;
    private static final int MAX_NATIVE_MOVEMENT_OBSERVATIONS = 144;
    private static final double EPSILON = 1.0e-7;
    private static final Field TELEPORT = field("awaitingTeleport"), PENDING = field("awaitingPositionFromClient");
    private static final Field JUMP_DELAY = livingField("noJumpDelay"), JUMPING = livingField("jumping");
    private final NativeSocietyDivineReachabilityGameTests.Fixture fixture;
    private final NativeDivineTransitNavigation route;
    private final ServerPlayer player;
    private final LivingEntity body;
    private final ServerGamePacketListenerImpl listener;
    private final Vec3 coarse, target, start, bodyStart;
    private final String mode, playerMode, bodyMode;
    private final long started;
    private final int teleport, startedServerTick;
    private final Map<String, Object> collision, targetPlayer, targetBody, obstacleHop;
    private final List<Map<String, Object>> frames = new ArrayList<>();
    private final List<Map<String, Object>> nativeMovement = new ArrayList<>();
    private int nativeMovementCount;
    private Map<String, Object> initial = Map.of(), terminal = Map.of();
    private Map<String, Object> playerPre, bodyPre;
    private Physics playerPhysics, bodyPhysics;
    private Arc playerArc, bodyArc;
    private boolean playerReachedTarget, bodyReachedTarget;
    private int playerSequence, bodySequence, acceptedPlayerSequence, acceptedBodySequence;
    private int playerPreServerTick, bodyPreServerTick, lastServerTick, lastPlayerEntityTick, lastBodyEntityTick;
    private long lastInput = Long.MIN_VALUE;
    private Vec3 previousPlayer, previousBody;
    private boolean begun, closed, complete;
    private String waiting = "not_started";
    private String refusal = "";

    private record Physics(long tick, int serverTick, String eventOwner, int sequence, int teleport,
                           Map<String, Object> before, Map<String, Object> after) {}
    private record Plan(String mode, String player, String body) {}
    private static final class Arc {
        final int input, serverTick, entityTick;
        final long tick;
        final Vec3 origin;
        Physics rise, landing;
        Arc(int input, long tick, int serverTick, int entityTick, Vec3 origin) {
            this.input = input; this.tick = tick; this.serverTick = serverTick; this.entityTick = entityTick; this.origin = origin;
        }
        Map<String, Object> receipt() {
            return Map.of("input_number", input, "tick", tick, "server_tick", serverTick, "entity_tick", entityTick,
                    "origin", coordinates(origin), "rise_sequence", rise.sequence, "rise_server_tick", rise.serverTick,
                    "landing_sequence", landing.sequence, "landing_server_tick", landing.serverTick);
        }
    }

    static boolean eligible(NativeSocietyDivineReachabilityGameTests.Fixture fixture,
                            NativeDivineTransitMotion.Result result, Vec3 coarse) throws ReflectiveOperationException {
        return plan(fixture, result) != null;
    }

    /** Two genuine path nodes: an admitted raised obstacle and a later supported landing, never an invented midpoint. */
    static Map<String, Object> hopPlan(NativeSocietyDivineReachabilityGameTests.Fixture fixture,
                                      NativeDivineTransitMotion.Result intermediate,
                                      NativeDivineTransitMotion.Result landing) throws ReflectiveOperationException {
        var ascent = plan(fixture, intermediate);
        if (ascent == null || !ascent.player.equals("ascent") || !ascent.body.equals("ascent")
                || !List.of("original_support_absent", "native_bodies_resolve_different_feet", "native_motion_short_of_node")
                        .contains(landing.refusal())) return Map.of();
        var raised = new LinkedHashMap<String, Object>(); var targets = new LinkedHashMap<String, Object>();
        boolean narrow = false;
        for (String key : List.of("player", "body")) {
            LivingEntity entity = key.equals("player") ? fixture.hunter.player : fixture.raidBody;
            @SuppressWarnings("unchecked") var motion = (Map<String, Object>) landing.observation().get(key);
            var before = vector(motion.get("before"));
            if (!entity.position().equals(before) || !entity.onGround() || landing.target().distanceToSqr(before) > 16.000001
                    || Math.abs(landing.target().y - before.y) > EPSILON
                    || !motion.get("request_basis").equals("native_ground_target")
                    || !Boolean.TRUE.equals(motion.get("calculated")) || !Boolean.TRUE.equals(motion.get("raw_no_collision"))
                    || !Boolean.TRUE.equals(motion.get("resolved_no_collision"))) return Map.of();
            var high = NativeDivineTransitMotion.position(entity, intermediate.target());
            var target = NativeDivineTransitMotion.position(entity, landing.target());
            if (!Boolean.TRUE.equals(target.get("no_collision")) || !NativeDivineTransitMotion.fullFootprint(target)) return Map.of();
            narrow |= !NativeDivineTransitMotion.fullFootprint(high);
            raised.put(key, high); targets.put(key, target);
        }
        if (!narrow) return Map.of();
        return Map.of("intermediate_coarse", intermediate.observation().get("coarse_node"),
                "intermediate_collision", intermediate.observation(), "intermediate_targets", Map.copyOf(raised),
                "landing_targets", Map.copyOf(targets));
    }

    private static Plan plan(NativeSocietyDivineReachabilityGameTests.Fixture fixture,
                             NativeDivineTransitMotion.Result result) throws ReflectiveOperationException {
        if (!List.of("original_support_absent", "native_bodies_resolve_different_feet", "native_motion_short_of_node")
                .contains(result.refusal())) return null;
        var observed = result.observation();
        var directions = new LinkedHashMap<String, String>();
        for (String key : List.of("player", "body")) {
            @SuppressWarnings("unchecked") var fact = (Map<String, Object>) observed.get(key);
            if (!Boolean.TRUE.equals(fact.get("calculated"))) return null;
            Vec3 before = vector(fact.get("before")), allowed = vector(fact.get("allowed")), resolved = vector(fact.get("resolved"));
            if (result.target().distanceToSqr(before) > 16.000001) return null;
            String direction = direction(before, result.target()); directions.put(key, direction);
            if (!Boolean.TRUE.equals(fact.get("resolved_no_collision"))) return null;
            if (direction.equals("ascent")) {
                if (!Boolean.TRUE.equals(fact.get("on_ground")) || !fact.get("request_basis").equals("horizontal_original_step")) return null;
            } else if (!fact.get("request_basis").equals("native_ground_target")
                    || !Boolean.TRUE.equals(fact.get("raw_no_collision")) || !horizontal(resolved, result.target())
                    || allowed.y > EPSILON || resolved.y + EPSILON < result.target().y
                    || direction.equals("level") && resolved.distanceToSqr(result.target()) >= 1.0e-14) return null;
            LivingEntity entity = key.equals("player") ? fixture.hunter.player : fixture.raidBody;
            var origin = NativeDivineTransitMotion.position(entity);
            var target = NativeDivineTransitMotion.position(entity, result.target());
            if (!entity.position().equals(before) || !Boolean.TRUE.equals(origin.get("supported"))
                    || !Boolean.TRUE.equals(origin.get("no_collision")) || !Boolean.TRUE.equals(target.get("supported"))
                    || !Boolean.TRUE.equals(target.get("no_collision"))) return null;
            if (!direction.equals("ascent")) {
                var desired = new Vec3(result.target().x, before.y, result.target().z);
                var input = NativeDivineTransitMotion.horizontal(entity, desired);
                if (!Boolean.TRUE.equals(input.get("calculated")) || !Boolean.TRUE.equals(input.get("resolved_no_collision"))
                        || Math.abs(vector(input.get("allowed")).y) > EPSILON
                        || vector(input.get("resolved")).distanceToSqr(desired) >= 1.0e-14) return null;
            }
        }
        boolean ascent = directions.containsValue("ascent"), descent = directions.containsValue("descent");
        if (ascent == descent) return null; // No mixed opposite-direction leg or unnecessary level-only pending operation.
        return new Plan(ascent ? "ascent" : "descent", directions.get("player"), directions.get("body"));
    }

    private static String direction(Vec3 origin, Vec3 target) {
        return target.y > origin.y + EPSILON ? "ascent" : target.y < origin.y - EPSILON ? "descent" : "level";
    }

    NativeDivineTransitSettlement(NativeSocietyDivineReachabilityGameTests.Fixture fixture,
                                 NativeDivineTransitNavigation route, Vec3 coarse,
                                 NativeDivineTransitMotion.Result result) throws ReflectiveOperationException {
        this(fixture, route, coarse, result, Map.of());
    }

    NativeDivineTransitSettlement(NativeSocietyDivineReachabilityGameTests.Fixture fixture,
                                 NativeDivineTransitNavigation route, Vec3 coarse,
                                 NativeDivineTransitMotion.Result result, Map<String, Object> obstacleHop) throws ReflectiveOperationException {
        this.fixture = fixture; this.route = route; this.coarse = coarse; target = result.target();
        this.obstacleHop = Map.copyOf(obstacleHop);
        var plan = obstacleHop.isEmpty() ? plan(fixture, result) : new Plan("obstacle_hop", "hop", "hop");
        fixture.helper.assertTrue(plan != null, "Only original supported per-body motion admits a bounded pending leg");
        mode = plan.mode; playerMode = plan.player; bodyMode = plan.body;
        player = fixture.hunter.player; body = fixture.raidBody; listener = player.connection;
        start = player.position(); bodyStart = body.position(); started = fixture.home.getGameTime();
        collision = result.observation();
        teleport = TELEPORT.getInt(listener); startedServerTick = fixture.server.getTickCount(); lastServerTick = startedServerTick - 1;
        lastPlayerEntityTick = player.tickCount; lastBodyEntityTick = body.tickCount;
        targetPlayer = NativeDivineTransitMotion.position(player, target);
        targetBody = NativeDivineTransitMotion.position(body, target);
        bounded(start, target); bounded(bodyStart, target);
        live(); NeoForge.EVENT_BUS.register(this);
        observeNativeMovement("admitted", player); observeNativeMovement("admitted", body);
    }

    Vec3 start() { return start; }
    String status() { return waiting + ":" + frames.size() + "/" + MAX_TICKS; }

    boolean advance() throws ReflectiveOperationException {
        live(); long now = fixture.home.getGameTime();
        check(now - started <= MAX_TICKS, "Native " + mode + " did not settle within its original-tick bound: " + status());
        if (now == lastInput) return false;
        if (!begun) {
            check(fixture.lastNavigationTick != now && player.position().equals(start) && body.position().equals(bodyStart),
                    "The captured collision starts are still the two actual bodies before movement input");
            var row = new LinkedHashMap<String, Object>(); initial = row;
            row.put("tick", now); row.put("server_tick", fixture.server.getTickCount()); row.put("teleport", teleport);
            row.put("player_before", NativeDivineTransitMotion.position(player));
            row.put("body_before", NativeDivineTransitMotion.position(body));
            row.put("target_player", targetPlayer); row.put("target_body", targetBody);
            // Query both actual bodies before either input; neither supplies the other's height or support.
            Vec3 playerInput = jumping(playerMode) ? null : horizontalInitial(row, "player", player);
            Vec3 bodyInput = jumping(bodyMode) ? null : horizontalInitial(row, "body", body);
            if (jumping(playerMode)) playerArc = jumpPlayer(row, "player_jump", 1);
            else {
                boolean called = !player.position().equals(playerInput); row.put("player_initial_called", called);
                if (called) packet(row, playerInput, player.onGround() && supported(row.get("horizontal_player")),
                        "own_unchanged_height_initial_input");
                else row.put("packet", Map.of());
            }
            if (jumping(bodyMode)) bodyArc = jumpBody(row, "body_jump", 1);
            else {
                alignBody(row);
                check(body.position().distanceToSqr(bodyInput) < 1.0e-14,
                        "The helper's own initial horizontal input cannot invent a vertical displacement");
            }
            row.put("player_after", NativeDivineTransitMotion.position(player));
            row.put("body_after", NativeDivineTransitMotion.position(body));
            begun = true; waiting = "native_ticks_before_joint_arrival"; lastInput = now;
            previousPlayer = player.position(); previousBody = body.position();
            recordControlledStep(start, player.position()); return false;
        }
        Physics physics = playerPhysics, nativeBody = bodyPhysics;
        if (physics == null || nativeBody == null || physics.sequence <= acceptedPlayerSequence
                || nativeBody.sequence <= acceptedBodySequence) { waiting = "actual_player_and_body_tick"; return false; }
        int currentServerTick = fixture.server.getTickCount();
        check(frames.size() < MAX_TICKS && physics.teleport == teleport && nativeBody.teleport == teleport
                        && physics.tick >= started && physics.tick <= now && now - physics.tick <= 1
                        && nativeBody.tick >= started && nativeBody.tick <= now && now - nativeBody.tick <= 1
                        && physics.serverTick == nativeBody.serverTick && physics.serverTick > lastServerTick
                        && physics.serverTick >= startedServerTick && physics.serverTick <= currentServerTick
                        && currentServerTick - physics.serverTick <= 1
                        && nativeBody.sequence == bodySequence
                        && entityTick(physics.before) == entityTick(physics.after) && entityTick(physics.after) > lastPlayerEntityTick
                        && entityTick(nativeBody.before) == entityTick(nativeBody.after) && entityTick(nativeBody.after) > lastBodyEntityTick,
                "Pending movement consumes both fresh original bodies from one paired native server tick and the same session");
        var row = new LinkedHashMap<String, Object>(); frames.add(row);
        row.put("tick", now); row.put("server_tick", currentServerTick);
        row.put("player_physics", physics(physics)); row.put("body_physics", physics(nativeBody));
        row.put("ground_current", NativeDivineTransitGround.inspect(fixture, coarse).observation());
        Vec3 rewound = player.position(), end = vector(physics.after.get("position"));
        check(rewound.equals(vector(physics.before.get("position"))) && rewound.equals(previousPlayer)
                        && physics.sequence == playerSequence,
                "The mock connection rewound exactly the latest observed native player tick");
        bounded(rewound, end); bounded(previousBody, vector(nativeBody.before.get("position")));
        bounded(vector(nativeBody.before.get("position")), vector(nativeBody.after.get("position")));
        bounded(vector(nativeBody.after.get("position")), body.position());
        var bodyBeforeInput = body.position();
        observeArc(playerArc, physics, playerReachedTarget); observeArc(bodyArc, nativeBody, bodyReachedTarget);
        packet(row, end, Boolean.TRUE.equals(physics.after.get("on_ground")), "observed_native_player_tick");
        var retries = new LinkedHashMap<String, Object>(); row.put("jump_retries", retries);
        retry(retries, "player", playerArc, physics, player, playerReachedTarget);
        retry(retries, "body", bodyArc, nativeBody, body, bodyReachedTarget);
        alignPlayer(row, physics.after, rewound.distanceTo(end), retries.containsKey("player"));
        alignBody(row, retries.containsKey("body"));
        double playerDistance = rewound.distanceTo(end) + end.distanceTo(player.position());
        row.put("player_tick_distance", playerDistance);
        check(playerDistance <= 4.000001, "The player's observed native tick and bounded alignment together retain the four-block leg");
        double bodyDistance = previousBody.distanceTo(vector(nativeBody.before.get("position")))
                + vector(nativeBody.before.get("position")).distanceTo(vector(nativeBody.after.get("position")))
                + vector(nativeBody.after.get("position")).distanceTo(bodyBeforeInput) + bodyBeforeInput.distanceTo(body.position());
        row.put("body_tick_distance", bodyDistance);
        check(bodyDistance <= 4.000001, "The helper's observed native tick and bounded alignment together retain the four-block leg");
        acceptedPlayerSequence = physics.sequence; acceptedBodySequence = nativeBody.sequence;
        lastServerTick = physics.serverTick; lastPlayerEntityTick = entityTick(physics.after); lastBodyEntityTick = entityTick(nativeBody.after);
        row.put("player", NativeDivineTransitMotion.position(player)); row.put("body", NativeDivineTransitMotion.position(body));
        lastInput = now; recordControlledStep(rewound, player.position());
        previousPlayer = player.position(); previousBody = body.position();
        boolean playerArrived = arrived(physics, row.get("player"), start, playerMode, playerArc) && player.onGround();
        boolean bodyArrived = arrived(nativeBody, row.get("body"), bodyStart, bodyMode, bodyArc);
        row.put("player_arrived", playerArrived); row.put("body_arrived", bodyArrived);
        playerReachedTarget |= playerArrived; bodyReachedTarget |= bodyArrived;
        boolean landed = playerArrived && bodyArrived;
        row.put("terminal", landed);
        if (!landed) { waiting = "native_" + mode + "_settlement"; return false; }
        check(now > started, "Only later paired native observations and two current supported arrivals complete a path node");
        terminal = Map.of("tick", now, "server_tick", currentServerTick, "physics_server_tick", physics.serverTick,
                "player", row.get("player"), "body", row.get("body"));
        complete = true; waiting = "landed"; close(); return true;
    }

    private boolean arrived(Physics physics, Object currentValue, Vec3 origin, String direction, Arc arc) {
        @SuppressWarnings("unchecked") var current = (Map<String, Object>) currentValue;
        double nativeY = vector(physics.after.get("position")).y;
        boolean progressed = direction.equals("hop") ? arc != null && arc.rise != null && physics.sequence > arc.rise.sequence
                && physics.serverTick > arc.rise.serverTick && Math.abs(nativeY - origin.y) <= EPSILON
                : direction.equals("level") ? Math.abs(nativeY - origin.y) <= EPSILON
                : direction.equals("ascent") ? nativeY > origin.y + EPSILON : nativeY < origin.y - EPSILON;
        return vector(current.get("position")).distanceToSqr(target) < 1.0e-14 && supported(current)
                && Boolean.TRUE.equals(physics.after.get("on_ground")) && supported(physics.after)
                && Math.abs(nativeY - target.y) <= EPSILON && progressed;
    }

    private Vec3 horizontalInitial(Map<String, Object> row, String key, LivingEntity entity) throws ReflectiveOperationException {
        var desired = new Vec3(target.x, entity.getY(), target.z);
        var calculation = NativeDivineTransitMotion.horizontal(entity, desired);
        row.put("horizontal_collision_" + key, calculation);
        check(Boolean.TRUE.equals(calculation.get("calculated")) && Boolean.TRUE.equals(calculation.get("resolved_no_collision"))
                        && Math.abs(vector(calculation.get("allowed")).y) <= EPSILON
                        && vector(calculation.get("resolved")).distanceToSqr(desired) < 1.0e-14,
                "Each body's initial horizontal input retains its own unchanged Y and original collision result");
        row.put("horizontal_" + key, NativeDivineTransitMotion.position(entity, desired));
        bounded(entity.position(), desired); return desired;
    }

    /** Capture only actual later native motion; a request or velocity alone cannot establish a failed arc. */
    private void observeArc(Arc arc, Physics physics, boolean reachedTarget) {
        if (arc == null || reachedTarget || physics.serverTick < arc.serverTick || entityTick(physics.after) <= arc.entityTick) return;
        double y = vector(physics.after.get("position")).y;
        if (arc.rise == null && y > arc.origin.y + EPSILON) arc.rise = physics;
        if (arc.landing == null && arc.rise != null && physics.sequence > arc.rise.sequence
                && physics.serverTick > arc.rise.serverTick && y < target.y - EPSILON
                && Boolean.TRUE.equals(physics.after.get("on_ground")) && supported(physics.after)) arc.landing = physics;
    }

    /** Retry one ended native arc, without resetting its clock or modifying any original motion state. */
    private void retry(Map<String, Object> retries, String key, Arc arc, Physics physics, LivingEntity entity,
                       boolean reachedTarget) throws ReflectiveOperationException {
        if (mode.equals("obstacle_hop")) return; // This bounded hop proves one actual arc per body, not a net-ascent retry.
        if (arc == null || reachedTarget || arc.input >= MAX_JUMP_INPUTS || arc.rise == null || arc.landing == null) return;
        var current = NativeDivineTransitMotion.position(entity);
        if (!Boolean.TRUE.equals(physics.after.get("on_ground")) || !supported(physics.after)
                || vector(physics.after.get("position")).y >= target.y - EPSILON
                || !entity.onGround() || !supported(current) || !Boolean.TRUE.equals(current.get("no_collision"))
                || entity.getY() >= target.y - EPSILON || JUMP_DELAY.getInt(entity) != 0) return;
        live(); bounded(entity.position(), target);
        var row = new LinkedHashMap<String, Object>(); retries.put(key, row);
        row.put("previous_arc", arc.receipt()); row.put("current_physics_sequence", physics.sequence);
        row.put("before", current); row.put("native_jump_delay", JUMP_DELAY.getInt(entity));
        row.put("native_jumping", JUMPING.getBoolean(entity));
        row.put("jump_delay_owner", "net.minecraft.world.entity.LivingEntity.noJumpDelay");
        if (entity == player) playerArc = jumpPlayer(row, "jump", arc.input + 1);
        else bodyArc = jumpBody(row, "jump", arc.input + 1);
    }

    /** A genuine grounded player input; its native statistic and exhaustion remain authoritative. */
    private Arc jumpPlayer(Map<String, Object> row, String field, int input) throws ReflectiveOperationException {
        Vec3 origin = player.position(); var before = NativeDivineTransitMotion.position(player);
        check(player.onGround() && supported(before), "The player's actual jump requires its own original ground and support");
        observeNativeMovement("before_jump_input", player);
        var playerInput = new LinkedHashMap<String, Object>(); row.put(field, playerInput);
        playerInput.put("owner", "net.minecraft.world.entity.player.Player.jumpFromGround");
        playerInput.put("input_number", input); playerInput.put("before", before);
        playerInput.put("native_jump_delay_before", JUMP_DELAY.getInt(player)); playerInput.put("native_jumping_before", JUMPING.getBoolean(player));
        int jumpBefore = player.getStats().getValue(Stats.CUSTOM.get(Stats.JUMP));
        playerInput.put("jump_stat_before", jumpBefore); playerInput.put("called", false);
        playerInput.put("exhaustion_before", (double) player.getFoodData().getExhaustionLevel());
        playerInput.put("called", true); player.jumpFromGround();
        playerInput.put("after", NativeDivineTransitMotion.position(player));
        playerInput.put("jump_stat_after", player.getStats().getValue(Stats.CUSTOM.get(Stats.JUMP)));
        playerInput.put("exhaustion_after", (double) player.getFoodData().getExhaustionLevel());
        playerInput.put("native_jump_delay_after", JUMP_DELAY.getInt(player)); playerInput.put("native_jumping_after", JUMPING.getBoolean(player));
        check(player.position().equals(origin) && player.getStats().getValue(Stats.CUSTOM.get(Stats.JUMP)) == jumpBefore + 1
                        && player.getDeltaMovement().y > 0,
                "The original player jump records its own statistic and positive motion without moving its feet");
        observeNativeMovement("after_jump_input", player);
        return new Arc(input, fixture.home.getGameTime(), fixture.server.getTickCount(), player.tickCount, origin);
    }

    /** One genuine helper request, independent of whether the player has already arrived. */
    private Arc jumpBody(Map<String, Object> row, String field, int input) throws ReflectiveOperationException {
        Vec3 origin = body.position(); var before = NativeDivineTransitMotion.position(body);
        check(body.onGround() && supported(before), "The helper's actual jump requires its own original ground and support");
        observeNativeMovement("before_jump_input", body);
        var bodyInput = new LinkedHashMap<String, Object>(); row.put(field, bodyInput);
        bodyInput.put("owner", "net.minecraft.world.entity.ai.control.JumpControl.jump");
        bodyInput.put("control_class", fixture.raidBody.getJumpControl().getClass().getName());
        bodyInput.put("input_number", input); bodyInput.put("before", before); bodyInput.put("called", true);
        bodyInput.put("native_jump_delay_before", JUMP_DELAY.getInt(body)); bodyInput.put("native_jumping_before", JUMPING.getBoolean(body));
        fixture.raidBody.getJumpControl().jump();
        bodyInput.put("after", NativeDivineTransitMotion.position(body));
        bodyInput.put("native_jump_delay_after", JUMP_DELAY.getInt(body)); bodyInput.put("native_jumping_after", JUMPING.getBoolean(body));
        check(body.position().equals(origin), "The original helper jump request waits for its normal native tick");
        observeNativeMovement("after_jump_input", body);
        return new Arc(input, fixture.home.getGameTime(), fixture.server.getTickCount(), body.tickCount, origin);
    }

    /** Ordinary native pushing may change X/Z during the fall. Keep that actual result, then supply separate horizontal input. */
    private void alignPlayer(Map<String, Object> parent, Map<String, Object> nativePost, double nativeDistance,
                             boolean justJumped) throws ReflectiveOperationException {
        Vec3 before = player.position(); var desired = new Vec3(target.x, before.y, target.z);
        bounded(before, desired);
        var row = new LinkedHashMap<String, Object>(); parent.put("player_alignment", row);
        row.put("before", NativeDivineTransitMotion.position(player));
        row.put("desired", coordinates(desired));
        var collision = NativeDivineTransitMotion.horizontal(player, desired); row.put("collision", collision);
        check(Boolean.TRUE.equals(collision.get("calculated")) && Boolean.TRUE.equals(collision.get("resolved_no_collision")),
                "Actual horizontal input retains its original finite collision decision");
        Vec3 allowed = vector(collision.get("allowed")), resolved = vector(collision.get("resolved"));
        boolean deferred = Math.abs(allowed.y) > EPSILON;
        // A native step calculation is evidence, not permission to add vertical packet input.
        // During ascent a clipped horizontal result remains in flight until ordinary physics clears the obstacle.
        var destination = deferred || justJumped ? before : resolved; row.put("deferred_vertical_step", deferred);
        row.put("deferred_after_jump", justJumped);
        if (!jumping(playerMode)) check(!deferred && destination.distanceToSqr(desired) < 1.0e-14,
                "Original player alignment cannot bypass a newly blocked native column");
        bounded(before, destination);
        var query = NativeDivineTransitMotion.position(player, destination); row.put("target", query);
        row.put("request", coordinates(destination.subtract(before)));
        // This input can never turn an airborne native observation into a landing.
        // Grounded input requires both the genuine prior landing and actual support at unchanged Y.
        boolean grounded = Boolean.TRUE.equals(nativePost.get("on_ground")) && supported(query);
        row.put("on_ground", grounded);
        boolean called = !before.equals(destination); row.put("called", called);
        check(nativeDistance + before.distanceTo(destination) <= 4.000001,
                "The player's native motion leaves no remaining four-block allowance for this horizontal input");
        if (called) packet(row, destination, grounded, "bounded_horizontal_input_after_native_tick");
        else row.put("packet", Map.of());
        row.put("after", NativeDivineTransitMotion.position(player));
        check(player.position().distanceToSqr(destination) < 1.0e-14 && player.position().y == before.y
                        && (jumping(playerMode) || horizontal(player.position(), target)),
                "Original player alignment retains measured height and the actual collision-admitted horizontal endpoint");
    }

    private void packet(Map<String, Object> parent, Vec3 point, boolean grounded, String basis) throws ReflectiveOperationException {
        live(); Vec3 before = player.position(); bounded(before, point);
        var row = new LinkedHashMap<String, Object>(); row.put("owner", "net.minecraft.server.network.ServerGamePacketListenerImpl.handleMovePlayer");
        parent.put("packet", row);
        row.put("basis", basis); row.put("before", NativeDivineTransitMotion.position(player));
        row.put("position", coordinates(point)); row.put("on_ground", grounded); row.put("teleport", teleport);
        row.put("called", false); row.put("returned", false); row.put("accepted", false);
        check(fixture.dungeon.noCollision(player, player.getBoundingBox().move(point.subtract(before))),
                "Original movement packet's actual destination is collision-free");
        row.put("called", true);
        listener.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(point.x, point.y, point.z, grounded));
        row.put("returned", true); row.put("after", NativeDivineTransitMotion.position(player));
        boolean accepted = player.position().equals(point) && player.onGround() == grounded
                && PENDING.get(listener) == null && TELEPORT.getInt(listener) == teleport;
        row.put("accepted", accepted);
        check(accepted, "The original movement handler refused controlled input " + point + "; actual=" + player.position());
    }

    /** Horizontal input through the original public movement owner; vertical velocity/AI/grounded state are untouched by this fixture. */
    private void alignBody(Map<String, Object> parent) { alignBody(parent, false); }

    private void alignBody(Map<String, Object> parent, boolean justJumped) {
        Vec3 before = body.position(); var request = justJumped ? Vec3.ZERO : new Vec3(target.x - before.x, 0, target.z - before.z);
        bounded(before, before.add(request));
        var row = new LinkedHashMap<String, Object>(); row.put("owner", "net.minecraft.world.entity.Entity.move");
        parent.put("body_move", row);
        row.put("mover", "SELF"); row.put("deferred_after_jump", justJumped);
        row.put("before", NativeDivineTransitMotion.position(body)); row.put("request", coordinates(request));
        boolean called = request.lengthSqr() > 1.0e-14; row.put("called", called);
        if (called) body.move(MoverType.SELF, request);
        row.put("after", NativeDivineTransitMotion.position(body));
        bounded(before, body.position());
        row.put("reached_column", horizontal(body.position(), target));
        check((jumping(bodyMode) || horizontal(body.position(), target)) && fixture.dungeon.noCollision(body),
                "Original helper movement did not reach its bounded native column; actual=" + body.position());
    }

    private void recordControlledStep(Vec3 before, Vec3 after) {
        fixture.lastNavigationTick = fixture.home.getGameTime();
        if (before.distanceToSqr(after) > 1.0e-14) {
            fixture.navigationSteps++; fixture.largestNavigationStep = Math.max(fixture.largestNavigationStep, before.distanceTo(after));
        }
    }

    private void bounded(Vec3 from, Vec3 to) {
        check(from.distanceToSqr(to) <= 16.000001 && route.segment(from, to)
                        && fixture.dungeon.isPositionEntityTicking(BlockPos.containing(from))
                        && fixture.dungeon.isPositionEntityTicking(BlockPos.containing(to)),
                "Every native movement input/result remains inside the actual loaded four-block original leg");
    }

    private void live() throws ReflectiveOperationException {
        check(!closed && fixture.server.isSameThread() && fixture.hunter.player == player && fixture.raidBody == body
                        && player.connection == listener && listener.getConnection() == fixture.connection
                        && fixture.connection.isConnected() && fixture.connection.getPacketListener() == listener
                        && fixture.server.getPlayerList().getPlayer(player.getUUID()) == player
                        && player.serverLevel() == fixture.dungeon && body.level() == fixture.dungeon
                        && fixture.dungeon.getEntity(body.getUUID()) == body && player.isAlive() && body.isAlive()
                        && !body.isRemoved() && !player.isPassenger() && !body.isPassenger()
                        && !player.noPhysics && !body.noPhysics && !player.isNoGravity() && !body.isNoGravity()
                        && !player.getAbilities().flying && !player.isSpectator()
                        && TELEPORT.getInt(listener) == teleport && PENDING.get(listener) == null,
                "Pending native movement retains its exact bodies, actual physics and original connection without a replacement teleport");
        check(NativeDivineTransitGround.inspect(fixture, coarse).observation().equals(collision.get("ground")),
                "Pending native movement cannot replace its original navigation-owned floor or collision shape");
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void beforePlayer(PlayerTickEvent.Pre event) {
        if (!closed && begun && event.getEntity() == player) {
            playerPre = NativeDivineTransitMotion.position(player); playerPreServerTick = fixture.server.getTickCount();
            observeNativeMovement("player_pre", player);
        }
    }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void afterPlayer(PlayerTickEvent.Post event) {
        if (!closed && begun && event.getEntity() == player && playerPre != null) {
            check(playerPreServerTick == fixture.server.getTickCount(), "Player Pre/Post cannot cross a native server tick");
            playerPhysics = new Physics(fixture.home.getGameTime(), playerPreServerTick, "net.neoforged.neoforge.event.tick.PlayerTickEvent.Post",
                    ++playerSequence, observedTeleport(), playerPre,
                    NativeDivineTransitMotion.position(player)); playerPre = null;
            observeNativeMovement("player_post", player);
        }
    }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void beforeBody(EntityTickEvent.Pre event) {
        if (!closed && begun && event.getEntity() == body) {
            bodyPre = NativeDivineTransitMotion.position(body); bodyPreServerTick = fixture.server.getTickCount();
            observeNativeMovement("body_pre", body);
        }
    }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void afterBody(EntityTickEvent.Post event) {
        if (!closed && begun && event.getEntity() == body && bodyPre != null) {
            check(bodyPreServerTick == fixture.server.getTickCount(), "Helper Pre/Post cannot cross a native server tick");
            bodyPhysics = new Physics(fixture.home.getGameTime(), bodyPreServerTick, "net.neoforged.neoforge.event.tick.EntityTickEvent.Post",
                    ++bodySequence, observedTeleport(), bodyPre,
                    NativeDivineTransitMotion.position(body)); bodyPre = null;
            observeNativeMovement("body_post", body);
        }
    }
    private int observedTeleport() {
        try { return TELEPORT.getInt(listener); }
        catch (IllegalAccessException failure) { throw new IllegalStateException(failure); }
    }

    /** Bounded diagnostic reads only: never supplies a movement input, admission or completion witness. */
    private void observeNativeMovement(String phase, LivingEntity entity) {
        nativeMovementCount++;
        if (nativeMovement.size() >= MAX_NATIVE_MOVEMENT_OBSERVATIONS) return;
        var row = new LinkedHashMap<String, Object>();
        row.put("observation", nativeMovementCount); row.put("phase", phase);
        row.put("tick", fixture.home.getGameTime()); row.put("entity_tick", entity.tickCount);
        row.put("id", entity.getStringUUID()); row.put("object_identity", System.identityHashCode(entity));
        row.put("dimension", entity.level().dimension().location().toString());
        row.put("position", coordinates(entity.position())); row.put("velocity", coordinates(entity.getDeltaMovement()));
        row.put("on_ground", entity.onGround()); row.put("sprinting", entity.isSprinting());
        row.put("alive", entity.isAlive()); row.put("removed", entity.isRemoved());
        try {
            row.put("native_jump_delay", JUMP_DELAY.getInt(entity)); row.put("native_jumping", JUMPING.getBoolean(entity));
        } catch (IllegalAccessException unavailable) { row.put("jump_read_error", unavailable.getClass().getSimpleName()); }
        if (entity instanceof Mob mob) {
            row.put("no_ai", mob.isNoAi());
            var target = mob.getTarget(); var selected = new LinkedHashMap<String, Object>();
            selected.put("present", target != null);
            if (target != null) {
                selected.put("id", target.getStringUUID()); selected.put("object_identity", System.identityHashCode(target));
                selected.put("dimension", target.level().dimension().location().toString());
                selected.put("position", coordinates(target.position())); selected.put("alive", target.isAlive());
                selected.put("removed", target.isRemoved());
                selected.put("same_level", target.level() == entity.level());
                selected.put("current_loaded_object", fixture.dungeon.getEntity(target.getUUID()) == target);
            }
            row.put("target", Map.copyOf(selected));
            var tag = entity.getPersistentData(); var original = new LinkedHashMap<String, Object>();
            var types = new LinkedHashMap<String, Object>();
            for (String key : List.of("hs_move_intent", "hs_move_target")) {
                var nativeTag = tag.get(key); types.put(key, nativeTag == null ? 0 : (int) nativeTag.getId());
                var text = tag.getString(key);
                original.put(key, text.length() <= 128 ? text : text.substring(0, 128));
                if (text.length() > 128) original.put(key + "_truncated", true);
            }
            for (String key : List.of("hs_move_burst_until", "hs_move_next_burst", "hs_move_intent_until",
                    "hs_move_next_think", "hs_move_attack_commit_until", "hs_ai_global_ready")) {
                var nativeTag = tag.get(key); types.put(key, nativeTag == null ? 0 : (int) nativeTag.getId());
                original.put(key, tag.getLong(key));
            }
            for (String key : List.of("hs_move_burst_x", "hs_move_burst_z", "hs_move_burst_strength")) {
                var nativeTag = tag.get(key); types.put(key, nativeTag == null ? 0 : (int) nativeTag.getId());
                original.put(key, tag.getDouble(key));
            }
            var fatigueTag = tag.get("hs_ai_fatigue"); types.put("hs_ai_fatigue", fatigueTag == null ? 0 : (int) fatigueTag.getId());
            original.put("hs_ai_fatigue", tag.getInt("hs_ai_fatigue")); row.put("native_movement_tags", Map.copyOf(original));
            row.put("native_movement_tag_types", Map.copyOf(types));
            var profile = fixture.finderProfile == null ? null : fixture.civic.data.getHunterProfile(fixture.finderProfile.hunterId);
            row.put("captured_profile_current", profile != null && profile == fixture.finderProfile);
            if (profile != null) row.put("native_profile_combat_fatigue", profile.combatFatigue);
        }
        nativeMovement.add(Map.copyOf(row));
    }

    /** Kept outside canonical transit receipts; a failure may retain these reads without manufacturing a pass. */
    Map<String, Object> nativeMovementObservations() {
        return Map.of("schema", 1, "scope", "read_only_native_state_at_existing_fixture_boundaries",
                "native_callback_captured", false, "started_tick", started, "max_observations", MAX_NATIVE_MOVEMENT_OBSERVATIONS,
                "observation_count", nativeMovementCount, "dropped_observations", nativeMovementCount - nativeMovement.size(),
                "observations", List.copyOf(nativeMovement));
    }

    Map<String, Object> snapshot() {
        var row = new LinkedHashMap<String, Object>(); row.put("movement_scope", "native_movement_then_tick_settlement");
        row.put("coarse_node", coordinates(coarse)); row.put("physical_target", coordinates(target)); row.put("mode", mode);
        row.put("body_modes", Map.of("player", playerMode, "body", bodyMode));
        if (!obstacleHop.isEmpty()) row.put("obstacle_hop", obstacleHop);
        row.put("max_jump_inputs_per_body", MAX_JUMP_INPUTS);
        row.put("jump_input_counts", Map.of("player", playerArc == null ? 0 : playerArc.input, "body", bodyArc == null ? 0 : bodyArc.input));
        row.put("started_tick", started); row.put("started_server_tick", startedServerTick); row.put("max_ticks", MAX_TICKS);
        row.put("initial_collision", collision); row.put("initial", Map.copyOf(initial));
        row.put("frames", frames.stream().map(Map::copyOf).toList()); row.put("terminal", terminal);
        row.put("complete", complete); row.put("waiting", waiting); row.put("refusal", refusal); return Map.copyOf(row);
    }
    private static Map<String, Object> physics(Physics value) {
        return Map.of("tick", value.tick, "server_tick", value.serverTick, "event_owner", value.eventOwner,
                "sequence", value.sequence, "teleport", value.teleport,
                "before", value.before, "after", value.after);
    }
    private static int entityTick(Map<String, Object> state) { return ((Number) state.get("entity_tick")).intValue(); }
    private static boolean supported(Object value) { return Boolean.TRUE.equals(((Map<?, ?>) value).get("supported")); }
    private static boolean jumping(String direction) { return direction.equals("ascent") || direction.equals("hop"); }
    private static boolean horizontal(Vec3 first, Vec3 second) {
        return Math.abs(first.x - second.x) < EPSILON && Math.abs(first.z - second.z) < EPSILON;
    }
    private static Vec3 vector(Object value) {
        var row = (List<?>) value;
        return new Vec3(((Number) row.get(0)).doubleValue(), ((Number) row.get(1)).doubleValue(), ((Number) row.get(2)).doubleValue());
    }
    private static List<Double> coordinates(Vec3 value) { return List.of(value.x, value.y, value.z); }
    private static Field field(String name) {
        try { var field = ServerGamePacketListenerImpl.class.getDeclaredField(name); field.setAccessible(true); return field; }
        catch (ReflectiveOperationException failure) { throw new ExceptionInInitializerError(failure); }
    }
    private static Field livingField(String name) {
        try { var field = LivingEntity.class.getDeclaredField(name); field.setAccessible(true); return field; }
        catch (ReflectiveOperationException failure) { throw new ExceptionInInitializerError(failure); }
    }
    private void check(boolean condition, String message) {
        if (!condition && refusal.isEmpty()) { waiting = "refused"; refusal = message.substring(0, Math.min(message.length(), 512)); }
        fixture.helper.assertTrue(condition, message);
    }
    @Override public void close() { if (!closed) { closed = true; NeoForge.EVENT_BUS.unregister(this); } }
}
