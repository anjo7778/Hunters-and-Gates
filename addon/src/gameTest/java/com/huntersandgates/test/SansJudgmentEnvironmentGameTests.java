package com.huntersandgates.test;

import com.huntersandgates.families.sans.SansJudgmentEnvironment;
import com.huntersandgates.families.sans.SansJudgmentBones;
import com.huntersandgates.families.sans.SansJudgmentTimeline;
import com.huntersandgates.families.sans.SansJudgmentTimeline.Direction;
import com.huntersandgates.power.PowerCombat;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native collision-shape planning checks, not paid-cast or forced-movement acceptance. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class SansJudgmentEnvironmentGameTests {
    // Native GameTest structures start near minimum build height. Keep the
    // complete downward search inside known terrain before testing real floors.
    private static final int SUBJECT_Y = 18;
    private SansJudgmentEnvironmentGameTests() {}

    private static Husk target(GameTestHelper h) {
        // This read-only geometry subject is never added to the world or given a combat source.
        var target = new Husk(EntityType.HUSK, h.getLevel());
        var at = h.absolutePos(new BlockPos(16, SUBJECT_Y, 16));
        target.setPos(at.getX() + .5, at.getY(), at.getZ() + .5);
        h.assertTrue(target.getBoundingBox().minY - SansJudgmentTimeline.SURFACE_RANGE >= h.getLevel().getMinBuildHeight() + 1
                        && target.getBoundingBox().maxY + SansJudgmentTimeline.SURFACE_RANGE <= h.getLevel().getMaxBuildHeight() - 1,
                "Known-surface fixtures keep the full twelve-block search and shape neighbors within native build height");
        return target;
    }
    private static SansJudgmentTimeline.Plane plane(Husk target) {
        var at = target.position();
        return new SansJudgmentTimeline.Plane(new SansJudgmentTimeline.Point(at.x, at.y, at.z), 0);
    }
    private static void clearCross(GameTestHelper h) {
        for (int x = 2; x <= 30; x++) for (int y = SUBJECT_Y - 12; y <= SUBJECT_Y + 14; y++) for (int z = 16; z <= 17; z++)
            h.setBlock(new BlockPos(x, y, z), Blocks.AIR);
    }
    private static SansJudgmentEnvironment.Plan plan(GameTestHelper h, Husk target, Direction direction) {
        var result = SansJudgmentEnvironment.inspect(h.getLevel(), target, plane(target), direction);
        h.assertTrue(result.isPresent(), "Known native terrain admits the read-only " + direction + " plan");
        return result.orElseThrow();
    }

    @GameTest(template="formation_arena", batch="sans_judgment_environment", setupTicks=4, timeoutTicks=100)
    public static void judgmentSurfacePlanUsesNativeWallsCeilingsAndHalfSlabFloor(GameTestHelper h) {
        clearCross(h);
        var target = target(h);
        var start = target.position();
        var open = plan(h, target, Direction.RIGHT);
        h.assertTrue(!open.surfaceHit() && Math.abs(open.delta().length() - 8) < 1e-9,
                "A wholly known clear twelve-block search selects the eight-block floating formation");
        h.setBlock(new BlockPos(21, SUBJECT_Y, 16), Blocks.STONE);
        h.setBlock(new BlockPos(21, SUBJECT_Y + 1, 16), Blocks.STONE);
        var wall = plan(h, target, Direction.RIGHT);
        double wallX = h.absolutePos(new BlockPos(21, SUBJECT_Y, 16)).getX();
        h.assertTrue(wall.surfaceHit() && Math.abs(wall.destinationBody().maxX - (wallX - .02)) < .001,
                "The entire native body stops just before the actual wall face");
        h.setBlock(new BlockPos(16, SUBJECT_Y + 6, 16), Blocks.STONE);
        var ceiling = plan(h, target, Direction.UP);
        double ceilingY = h.absolutePos(new BlockPos(16, SUBJECT_Y + 6, 16)).getY();
        h.assertTrue(ceiling.surfaceHit() && Math.abs(ceiling.destinationBody().maxY - (ceilingY - .02)) < .001,
                "Ceiling clearance includes the victim's actual height");
        h.setBlock(new BlockPos(16, SUBJECT_Y - 2, 16), Blocks.STONE_SLAB);
        var floor = plan(h, target, Direction.DOWN);
        double slabTop = h.absolutePos(new BlockPos(16, SUBJECT_Y - 2, 16)).getY() + .5;
        h.assertTrue(floor.surfaceHit() && Math.abs(floor.destinationBody().minY - (slabTop + .02)) < .001,
                "The native half-slab collision shape determines floor contact, not a full block assumption");
        h.assertTrue(target.position().equals(start), "Surface planning does not move the victim");
        h.succeed();
    }

    @GameTest(template="formation_arena", batch="sans_judgment_environment", setupTicks=4, timeoutTicks=100)
    public static void judgmentSurfacePlanChecksWholeBodyAndRejectsLaterOffPlaneDrift(GameTestHelper h) {
        clearCross(h);
        var target = target(h);
        target.setPos(target.getX(), target.getY(), target.getZ() + .35);
        var frozen = plane(target);
        var original = plan(h, target, Direction.RIGHT);
        // This low side corner misses the eye ray but overlaps the actual victim body.
        h.setBlock(new BlockPos(21, SUBJECT_Y, 17), Blocks.STONE);
        Vec3 eye = target.getEyePosition(), end = eye.add(12, 0, 0);
        h.assertTrue(PowerCombat.blockedEnd(h.getLevel(), target, eye, end).distanceToSqr(end) < 1e-9,
                "The fixture's low side obstruction genuinely misses the center eye ray");
        var obstructed = plan(h, target, Direction.RIGHT);
        h.assertTrue(obstructed.surfaceHit() && obstructed.delta().length() < original.delta().length() - 1,
                "A later real body obstruction truncates a fresh plan despite a clear center ray");
        target.setPos(target.getX(), target.getY(), target.getZ() + .2);
        Vec3 moved = target.position();
        h.assertTrue(SansJudgmentEnvironment.inspect(h.getLevel(), target, frozen, Direction.RIGHT).isEmpty()
                        && target.position().equals(moved),
                "An off-plane victim is neither recaptured nor snapped onto the original plane");
        h.succeed();
    }

    @GameTest(template="empty", batch="sans_judgment_environment_unloaded", timeoutTicks=100)
    public static void judgmentSurfacePlanNeverTreatsUnloadedOrOutOfHeightTerrainAsASurface(GameTestHelper h) {
        var level = h.getLevel();
        int chunkX = 14000, chunkZ = 14000;
        // Only fixture preparation creates a chunk. The production planner gets no tickets.
        level.getChunk(chunkX, chunkZ);
        h.assertTrue(level.getChunkSource().getChunkNow(chunkX + 1, chunkZ) == null,
                "The complete twelve-block search crosses a genuinely unavailable neighbor");
        var target = new Husk(EntityType.HUSK, level);
        target.setPos(chunkX * 16 + 14.5, level.getMaxBuildHeight() - 30, chunkZ * 16 + 8.5);
        int before = level.getChunkSource().getLoadedChunksCount();
        h.assertTrue(SansJudgmentEnvironment.inspect(level, target, plane(target), Direction.RIGHT).isEmpty(),
                "Unknown space aborts rather than becoming a wall hit or an eight-block fallback");
        h.assertTrue(level.getChunkSource().getChunkNow(chunkX + 1, chunkZ) == null
                        && level.getChunkSource().getLoadedChunksCount() == before,
                "The full-body search makes no chunk load or generation request");
        target.setPos(chunkX * 16 + 8.5, level.getMaxBuildHeight() - 5, chunkZ * 16 + 8.5);
        h.assertTrue(SansJudgmentEnvironment.inspect(level, target, plane(target), Direction.UP).isEmpty(),
                "An out-of-height search is unknown, not a fabricated ceiling");
        h.succeed();
    }

    @GameTest(template="empty", batch="sans_judgment_environment", timeoutTicks=60)
    public static void judgmentBoneCollisionAndRenderRotationShareTheActualThrowAxis(GameTestHelper h) {
        var body = new AABB(-.3, 0, -.3, .3, 1.95, .3);
        for (Vec3 direction : new Vec3[]{new Vec3(-1,0,0), new Vec3(1,0,0), new Vec3(0,1,0), new Vec3(0,-1,0), new Vec3(1,0,1).normalize()}) {
            var bone = SansJudgmentBones.at(body, direction);
            h.assertTrue(bone.direction().dot(direction) < -.999999
                            && SansJudgmentBones.touches(bone.origin(), bone.direction(), body),
                    "The actual oriented bone points from the impact side into its forecast victim");
            var rotated = SansJudgmentBones.rotation(bone.direction()).transform(new org.joml.Vector3f(0,1,0));
            h.assertTrue(new Vec3(rotated.x,rotated.y,rotated.z).distanceToSqr(bone.direction()) < 1e-10,
                    "The ordinary and remote renderer rotation sends the local bone axis to that same server direction");
        }
        Vec3 axis = new Vec3(1,0,1).normalize();
        var outside = new AABB(1.45,-.05,-.05,1.55,.05,.05);
        h.assertTrue(SansJudgmentBones.bounds(Vec3.ZERO,axis).intersects(outside)
                        && !SansJudgmentBones.touches(Vec3.ZERO,axis,outside),
                "Empty corners of a diagonal broad box are not part of the oriented bone's hit geometry");
        h.assertTrue(SansJudgmentBones.touches(Vec3.ZERO,axis,new AABB(.65,-.05,.65,.75,.05,.75)),
                "The diagonal bone really intersects a target on its axis");
        var vertical = SansJudgmentBones.bounds(Vec3.ZERO,new Vec3(0,1,0));
        h.assertTrue(vertical.minY == 0 && vertical.maxY == 2,
                "The stationary resisted fallback retains its exact two-block vertical reach");
        h.succeed();
    }
}
