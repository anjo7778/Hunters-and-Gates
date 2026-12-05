package com.huntersandgates.test;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Read-only use of the original movement collision/step calculation; never changes an entity or its step height. */
final class NativeDivineTransitMotion {
    private static final double EPSILON = 1.0e-7;
    private static final double SUPPORT_DEPTH = 1.0e-6;
    private static final Method COLLIDE = collideMethod();
    record Result(Vec3 feet, Vec3 target, String refusal, Map<String, Object> observation) {
        boolean accepted() { return refusal.equals("none"); }
    }
    private record Body(Vec3 resolved, double step, boolean bounded, boolean clear, boolean supported, Map<String, Object> observation) {}
    private record Support(boolean supported, Map<String, Object> observation) {}

    /** Actual position/support observation, distinct from a proposed collision calculation. */
    static Map<String, Object> position(LivingEntity entity) {
        return position(entity, entity.position());
    }

    /** A named hypothetical feet query; its origin remains the actual entity and collision context. */
    static Map<String, Object> position(LivingEntity entity, Vec3 feet) {
        var origin = entity.position(); var box = entity.getBoundingBox().move(feet.subtract(origin));
        var level = entity.level(); var blocks = shapes(level.getBlockCollisions(entity, box));
        var entities = shapes(level.getEntityCollisions(entity, box)); var support = support(entity, box);
        var result = new LinkedHashMap<String, Object>(); result.put("id", entity.getStringUUID());
        result.put("dimension", level.dimension().location().toString());
        result.put("origin", coordinates(origin)); result.put("position", coordinates(feet)); result.put("box", box(box));
        result.put("velocity", coordinates(entity.getDeltaMovement())); result.put("on_ground", entity.onGround());
        var foot = BlockPos.containing(feet);
        result.put("block_loaded", level.hasChunkAt(foot));
        result.put("position_ticking", level instanceof ServerLevel serverLevel && serverLevel.isPositionEntityTicking(foot));
        result.put("entities_loaded", level instanceof ServerLevel serverLevel
                && serverLevel.areEntitiesLoaded(new net.minecraft.world.level.ChunkPos(foot).toLong()));
        result.put("entity_tick", entity.tickCount); result.put("max_up_step", (double) entity.maxUpStep());
        result.put("block_shapes", blocks); result.put("entity_shapes", entities);
        result.put("no_collision", level.noCollision(entity, box)); result.put("supported", support.supported);
        result.put("support", support.observation);
        return Map.copyOf(result);
    }

    /** A landing preference, not a new support authority: the recorded original shape covers the whole original feet slab. */
    static boolean fullFootprint(Map<String, Object> position) {
        if (!Boolean.TRUE.equals(position.get("supported"))) return false;
        var support = (Map<?, ?>) position.get("support");
        var probe = (List<?>) support.get("probe");
        var shape = Shapes.empty();
        for (var value : (List<?>) support.get("collision_shape")) {
            var bounds = (List<?>) value;
            shape = Shapes.or(shape, Shapes.create(new AABB(number(bounds, 0), number(bounds, 1), number(bounds, 2),
                    number(bounds, 3), number(bounds, 4), number(bounds, 5))));
        }
        var slab = Shapes.create(new AABB(number(probe, 0), number(probe, 1), number(probe, 2),
                number(probe, 3), number(probe, 4), number(probe, 5)));
        return !Shapes.joinIsNotEmpty(slab, shape, BooleanOp.ONLY_FIRST);
    }

    private static double number(List<?> values, int index) { return ((Number) values.get(index)).doubleValue(); }

    static Result inspect(NativeSocietyDivineReachabilityGameTests.Fixture fixture, Vec3 coarse) throws ReflectiveOperationException {
        var ground = NativeDivineTransitGround.inspect(fixture, coarse); var target = ground.target();
        Body player = inspect(fixture.hunter.player, coarse, target, false), body = inspect(fixture.raidBody, coarse, target, false);
        boolean sturdy = fixture.dungeon.getBlockState(BlockPos.containing(coarse).below())
                .isFaceSturdy(fixture.dungeon, BlockPos.containing(coarse).below(), Direction.UP);
        boolean bounded = player.bounded && body.bounded;
        boolean horizontal = bounded && horizontal(player.resolved, coarse) && horizontal(body.resolved, coarse);
        boolean sameFeet = bounded && player.resolved.distanceToSqr(body.resolved) < EPSILON * EPSILON;
        boolean step = bounded && withinStep(player, target) && withinStep(body, target);
        boolean supportedHeight = bounded && supportedHeight(player, target) && supportedHeight(body, target);
        boolean clear = player.clear && body.clear;
        boolean supported = player.supported && body.supported;
        String refusal = !bounded ? "native_motion_bound" : !horizontal ? "native_motion_short_of_node"
                : !sameFeet ? "native_bodies_resolve_different_feet" : !step ? "native_feet_exceed_original_step"
                : !supported ? "original_support_absent" : !clear ? "resolved_native_collision"
                : !supportedHeight ? "native_supported_feet_above_target" : "none";
        var row = new LinkedHashMap<String, Object>(); row.put("owner", "net.minecraft.world.entity.Entity.collide");
        row.put("movement_scope", "controlled_placement_after_native_collision");
        row.put("coarse_node", coordinates(coarse)); row.put("ground", ground.observation());
        row.put("player", player.observation); row.put("body", body.observation);
        row.put("same_horizontal_node", horizontal); row.put("same_resolved_feet", sameFeet);
        row.put("within_original_step", step); row.put("original_sturdy_floor", sturdy);
        row.put("original_supported", supported); row.put("refusal", refusal);
        return new Result(refusal.equals("none") ? player.resolved : null, target, refusal, Map.copyOf(row));
    }

    private static boolean withinStep(Body body, Vec3 target) {
        double requestedY = ((Number) ((List<?>) body.observation.get("request")).get(1)).doubleValue();
        double allowedY = ((Number) ((List<?>) body.observation.get("allowed")).get(1)).doubleValue();
        // A downward request clipped to zero leaves a pending fall, not an upward step.
        // Only the original positive collision displacement consumes the body's step allowance.
        return body.resolved.y + EPSILON >= target.y
                && (allowedY <= Math.max(0, requestedY) + EPSILON || allowedY <= body.step + EPSILON);
    }

    private static boolean supportedHeight(Body body, Vec3 target) {
        double allowedY = ((Number) ((List<?>) body.observation.get("allowed")).get(1)).doubleValue();
        // A genuine automatic step may start above the coarse floor and rise again onto
        // an in-cell obstacle. Its original positive displacement consumes the step limit,
        // not the total height above that floor. Merely remaining on an earlier higher
        // platform (zero/downward displacement) still cannot consume a lower node.
        return body.resolved.y - target.y <= Math.max(0, allowedY) + EPSILON
                || allowedY > EPSILON && allowedY <= body.step + EPSILON;
    }

    /** Actual original horizontal collision query for an in-flight input, with no chosen vertical component. */
    static Map<String, Object> horizontal(LivingEntity entity, Vec3 desired) throws ReflectiveOperationException {
        if (desired.y != entity.getY()) throw new IllegalArgumentException("Horizontal input cannot request a vertical adjustment");
        return inspect(entity, desired, desired, true).observation;
    }

    private static Body inspect(LivingEntity entity, Vec3 coarse, Vec3 target, boolean horizontalInput) throws ReflectiveOperationException {
        Vec3 before = entity.position(), requested = target.subtract(before), velocity = entity.getDeltaMovement();
        // A higher ground target is a request to walk/step toward that column, not permission to
        // place a body upward. If the original horizontal collision cannot step, genuine jump
        // input and later native physics must establish the height in the separate pending owner.
        boolean climb = target.y > before.y + EPSILON;
        Vec3 request = climb || horizontalInput ? new Vec3(requested.x, 0, requested.z) : requested;
        AABB box = entity.getBoundingBox(); double step = entity.maxUpStep(); boolean grounded = entity.onGround();
        var row = new LinkedHashMap<String, Object>(); row.put("id", entity.getStringUUID());
        row.put("before", coordinates(before)); row.put("box", box(box)); row.put("request", coordinates(request));
        row.put("request_basis", horizontalInput ? "horizontal_original_input" : climb ? "horizontal_original_step" : "native_ground_target");
        row.put("on_ground", grounded); row.put("max_up_step", step);
        boolean bounded = Double.isFinite(step) && step >= 0 && step <= 4 && request.lengthSqr() <= 16.000001;
        row.put("calculated", bounded);
        if (!bounded) return new Body(null, step, false, false, false, Map.copyOf(row));
        Vec3 allowed = (Vec3) COLLIDE.invoke(entity, request), resolved = before.add(allowed);
        if (!before.equals(entity.position()) || !box.equals(entity.getBoundingBox()) || !velocity.equals(entity.getDeltaMovement())
                || grounded != entity.onGround() || step != entity.maxUpStep())
            throw new IllegalStateException("Original collision observation changed native entity state");
        var level = entity.level(); AABB rawBox = box.move(request), resolvedBox = box.move(allowed);
        var rawBlocks = shapes(level.getBlockCollisions(entity, rawBox));
        var rawEntities = shapes(level.getEntityCollisions(entity, rawBox));
        var resolvedBlocks = shapes(level.getBlockCollisions(entity, resolvedBox));
        var resolvedEntities = shapes(level.getEntityCollisions(entity, resolvedBox));
        var sweep = box.expandTowards(request).expandTowards(0, step, 0);
        var sweepBlocks = shapes(level.getBlockCollisions(entity, sweep));
        var sweepEntities = shapes(level.getEntityCollisions(entity, sweep));
        boolean clear = level.noCollision(entity, resolvedBox);
        Support support = support(entity, resolvedBox);
        row.put("allowed", coordinates(allowed)); row.put("resolved", coordinates(resolved));
        row.put("coarse_vertical_delta", coarse.y - before.y); row.put("physical_vertical_delta", target.y - before.y);
        row.put("additional_step_height", resolved.y - target.y);
        row.put("support", support.observation);
        row.put("raw_block_shapes", rawBlocks); row.put("raw_entity_shapes", rawEntities);
        row.put("resolved_block_shapes", resolvedBlocks); row.put("resolved_entity_shapes", resolvedEntities);
        row.put("sweep_block_shapes", sweepBlocks); row.put("sweep_entity_shapes", sweepEntities);
        row.put("raw_no_collision", level.noCollision(entity, rawBox)); row.put("resolved_no_collision", clear);
        row.put("raw_block_clear", rawBlocks.isEmpty()); row.put("raw_entity_clear", rawEntities.isEmpty());
        row.put("resolved_block_clear", resolvedBlocks.isEmpty()); row.put("resolved_entity_clear", resolvedEntities.isEmpty());
        row.put("read_only", true);
        if (!before.equals(entity.position()) || !box.equals(entity.getBoundingBox()) || !velocity.equals(entity.getDeltaMovement())
                || grounded != entity.onGround() || step != entity.maxUpStep())
            throw new IllegalStateException("Original supporting-block observation changed native entity state");
        return new Body(resolved, step, allowed.lengthSqr() <= 16.000001, clear, support.supported, Map.copyOf(row));
    }

    private static Support support(LivingEntity entity, AABB candidate) {
        // Exact slab used by original Entity.checkSupportingBlock. This only queries
        // the candidate; it never writes onGround or the entity's cached support.
        var probe = new AABB(candidate.minX, candidate.minY - SUPPORT_DEPTH, candidate.minZ,
                candidate.maxX, candidate.minY, candidate.maxZ);
        var level = entity.level(); var found = level.findSupportingBlock(entity, probe);
        var row = new LinkedHashMap<String, Object>(); row.put("owner", "net.minecraft.world.level.CollisionGetter.findSupportingBlock");
        row.put("entity", entity.getStringUUID());
        row.put("context", "net.minecraft.world.phys.shapes.CollisionContext.of(entity)");
        row.put("probe", box(probe)); row.put("present", found.isPresent());
        boolean intersects = false;
        if (found.isPresent()) {
            var position = found.orElseThrow(); var state = level.getBlockState(position);
            var shape = state.getCollisionShape(level, position, CollisionContext.of(entity))
                    .move(position.getX(), position.getY(), position.getZ());
            intersects = Shapes.joinIsNotEmpty(shape, Shapes.create(probe), BooleanOp.AND);
            row.put("block_position", List.of(position.getX(), position.getY(), position.getZ()));
            row.put("block", BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString()); row.put("block_state", state.toString());
            row.put("collision_shape", shapes(List.of(shape)));
        }
        row.put("intersects_probe", intersects);
        return new Support(found.isPresent() && intersects, Map.copyOf(row));
    }

    private static List<List<Double>> shapes(Iterable<VoxelShape> shapes) {
        var boxes = new ArrayList<List<Double>>();
        for (var shape : shapes) for (var box : shape.toAabbs()) {
            if (boxes.size() >= 128) throw new IllegalStateException("Native local collision observation exceeded its finite shape bound");
            boxes.add(box(box));
        }
        return List.copyOf(boxes);
    }
    private static boolean horizontal(Vec3 first, Vec3 second) {
        return Math.abs(first.x - second.x) < EPSILON && Math.abs(first.z - second.z) < EPSILON;
    }
    private static Method collideMethod() {
        try { var method = Entity.class.getDeclaredMethod("collide", Vec3.class); method.setAccessible(true); return method; }
        catch (ReflectiveOperationException failure) { throw new ExceptionInInitializerError(failure); }
    }
    private static List<Double> coordinates(Vec3 value) { return List.of(value.x, value.y, value.z); }
    private static List<Double> box(AABB box) { return List.of(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ); }
    private NativeDivineTransitMotion() {}
}
