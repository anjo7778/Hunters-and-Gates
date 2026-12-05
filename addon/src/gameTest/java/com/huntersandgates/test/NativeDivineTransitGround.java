package com.huntersandgates.test;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.phys.Vec3;

/** Keeps the original integer path node separate from its original navigation-owned physical floor. */
final class NativeDivineTransitGround {
    private static final Method GROUND_Y = groundMethod();
    record Surface(Vec3 target, Map<String, Object> observation) {}

    static Surface inspect(NativeSocietyDivineReachabilityGameTests.Fixture fixture, Vec3 coarse)
            throws ReflectiveOperationException {
        var body = fixture.raidBody; var navigation = body.getNavigation();
        if (!(navigation instanceof GroundPathNavigation))
            throw new IllegalStateException("Native entry requires the original ground navigation owner");
        var level = fixture.dungeon; var cell = BlockPos.containing(coarse); var below = cell.below();
        if (!level.hasChunkAt(cell) || !level.hasChunkAt(below))
            throw new IllegalStateException("Native ground projection cannot load another chunk");
        var before = body.position(); var velocity = body.getDeltaMovement(); var box = body.getBoundingBox();
        var state = level.getBlockState(below);
        var boxes = new ArrayList<List<Double>>();
        // This is the context-free shape queried by the original getGroundY/getFloorLevel pair.
        // Actual supporting-block checks below remain separately bound to each real entity context.
        var shape = state.getCollisionShape(level, below).move(below.getX(), below.getY(), below.getZ());
        for (var part : shape.toAabbs()) {
            if (boxes.size() >= 128) throw new IllegalStateException("Native ground shape exceeded its finite bound");
            boxes.add(List.of(part.minX, part.minY, part.minZ, part.maxX, part.maxY, part.maxZ));
        }
        double y = (double) GROUND_Y.invoke(navigation, coarse);
        if (!Double.isFinite(y) || Math.abs(y - coarse.y) >= 1 || !before.equals(body.position())
                || !velocity.equals(body.getDeltaMovement()) || !box.equals(body.getBoundingBox())
                || body.getNavigation() != navigation || !state.equals(level.getBlockState(below)))
            throw new IllegalStateException("Original ground projection changed state or exceeded native waypoint tolerance");
        var target = new Vec3(coarse.x, y, coarse.z);
        var row = new LinkedHashMap<String, Object>();
        row.put("owner", "net.minecraft.world.entity.ai.navigation.PathNavigation.getGroundY");
        row.put("floor_owner", "net.minecraft.world.level.pathfinder.WalkNodeEvaluator.getFloorLevel");
        row.put("body", body.getStringUUID()); row.put("navigation_class", navigation.getClass().getName());
        row.put("coarse_node", coordinates(coarse)); row.put("cell", List.of(cell.getX(), cell.getY(), cell.getZ()));
        row.put("below", List.of(below.getX(), below.getY(), below.getZ()));
        row.put("block", BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString()); row.put("block_state", state.toString());
        row.put("below_air", state.isAir()); row.put("collision_shape", List.copyOf(boxes));
        row.put("shape_context", "BlockState.getCollisionShape(BlockGetter,BlockPos)");
        row.put("returned_y", y); row.put("target", coordinates(target)); row.put("read_only", true);
        return new Surface(target, Map.copyOf(row));
    }

    private static Method groundMethod() {
        try { var method = PathNavigation.class.getDeclaredMethod("getGroundY", Vec3.class); method.setAccessible(true); return method; }
        catch (ReflectiveOperationException failure) { throw new ExceptionInInitializerError(failure); }
    }
    private static List<Double> coordinates(Vec3 value) { return List.of(value.x, value.y, value.z); }
    private NativeDivineTransitGround() {}
}
