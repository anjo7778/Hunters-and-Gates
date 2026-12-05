package com.huntersandgates.test;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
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
    record Result(Vec3 feet, String refusal, Map<String, Object> observation) {
        boolean accepted() { return refusal.equals("none"); }
    }
    private record Body(Vec3 resolved, double step, boolean bounded, boolean clear, boolean supported, Map<String, Object> observation) {}
    private record Support(boolean supported, Map<String, Object> observation) {}

    static Result inspect(NativeSocietyDivineReachabilityGameTests.Fixture fixture, Vec3 coarse) throws ReflectiveOperationException {
        Body player = inspect(fixture.hunter.player, coarse), body = inspect(fixture.raidBody, coarse);
        boolean sturdy = fixture.dungeon.getBlockState(BlockPos.containing(coarse).below())
                .isFaceSturdy(fixture.dungeon, BlockPos.containing(coarse).below(), Direction.UP);
        boolean bounded = player.bounded && body.bounded;
        boolean horizontal = bounded && horizontal(player.resolved, coarse) && horizontal(body.resolved, coarse);
        boolean sameFeet = bounded && player.resolved.distanceToSqr(body.resolved) < EPSILON * EPSILON;
        boolean step = bounded && player.resolved.y + EPSILON >= coarse.y && body.resolved.y + EPSILON >= coarse.y
                && player.resolved.y - coarse.y <= player.step + EPSILON && body.resolved.y - coarse.y <= body.step + EPSILON;
        boolean clear = player.clear && body.clear;
        boolean supported = player.supported && body.supported;
        String refusal = !bounded ? "native_motion_bound" : !horizontal ? "native_motion_short_of_node"
                : !sameFeet ? "native_bodies_resolve_different_feet" : !step ? "native_feet_exceed_original_step"
                : !supported ? "original_support_absent" : !clear ? "resolved_native_collision" : "none";
        var row = new LinkedHashMap<String, Object>(); row.put("owner", "net.minecraft.world.entity.Entity.collide");
        row.put("movement_scope", "controlled_placement_after_native_collision");
        row.put("coarse_node", coordinates(coarse)); row.put("player", player.observation); row.put("body", body.observation);
        row.put("same_horizontal_node", horizontal); row.put("same_resolved_feet", sameFeet);
        row.put("within_original_step", step); row.put("original_sturdy_floor", sturdy);
        row.put("original_supported", supported); row.put("refusal", refusal);
        return new Result(refusal.equals("none") ? player.resolved : null, refusal, Map.copyOf(row));
    }

    private static Body inspect(LivingEntity entity, Vec3 coarse) throws ReflectiveOperationException {
        Vec3 before = entity.position(), request = coarse.subtract(before), velocity = entity.getDeltaMovement();
        AABB box = entity.getBoundingBox(); double step = entity.maxUpStep(); boolean grounded = entity.onGround();
        var row = new LinkedHashMap<String, Object>(); row.put("id", entity.getStringUUID());
        row.put("before", coordinates(before)); row.put("box", box(box)); row.put("request", coordinates(request));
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
        row.put("coarse_vertical_delta", request.y); row.put("additional_step_height", resolved.y - coarse.y);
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
