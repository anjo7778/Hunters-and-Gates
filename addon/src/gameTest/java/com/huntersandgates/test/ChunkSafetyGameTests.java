package com.huntersandgates.test;

import com.huntersandgates.power.PowerCombat;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Real chunk-cache regressions; only fixture preparation may create chunks. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class ChunkSafetyGameTests {
    private ChunkSafetyGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void diagonalRayAndLineOfSightCannotGenerateSkippedCornerChunk(GameTestHelper helper) {
        var level = helper.getLevel();
        int x = 12000;
        int z = 12000;
        // Load only the two diagonal endpoints. A half-block sampled check sees
        // these two chunks but misses the tiny crossing through (x+1,z).
        level.getChunk(x, z);
        level.getChunk(x + 1, z + 1);
        helper.assertTrue(level.getChunkSource().getChunkNow(x + 1, z) == null,
                "Fixture requires an unavailable corner between two loaded endpoints");
        Vec3 start = new Vec3(x * 16 + 15.8, level.getMaxBuildHeight() - 8, z * 16 + 15.79);
        Vec3 end = new Vec3(x * 16 + 16.3, start.y, z * 16 + 16.31);
        int chunksBefore = level.getChunkSource().getLoadedChunksCount();
        try (var fixture = TestHunters.unawakened(helper)) {
            Vec3 stopped = PowerCombat.blockedEnd(level, fixture.player, start, end);
            helper.assertTrue(stopped.distanceToSqr(end) > .01,
                    "Exact ray traversal must stop at the unavailable corner instead of skipping it");
            fixture.player.setPos(start.x, start.y - fixture.player.getEyeHeight(), start.z);
            Zombie target = new Zombie(EntityType.ZOMBIE, level);
            target.setPos(end.x, end.y - target.getEyeHeight(), end.z);
            helper.assertTrue(!PowerCombat.hasLoadedLineOfSight(fixture.player, target),
                    "Targeting must use the same loaded-only ray, including diagonal corner crossings");
            helper.assertTrue(level.getChunkSource().getChunkNow(x + 1, z) == null,
                    "Tracing or targeting must not generate the unavailable chunk");
            helper.assertTrue(level.getChunkSource().getLoadedChunksCount() == chunksBefore,
                    "The cast checks must add no chunk holders or generation requests");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void shortcutRequiresLoadedSpaceForTheWholeBody(GameTestHelper helper) {
        var level = helper.getLevel();
        int x = 12016;
        int z = 12016;
        int floorY = level.getMaxBuildHeight() - 8;
        var chunk = level.getChunk(x, z);
        for (int localX = 14; localX <= 15; localX++) {
            for (int localZ = 0; localZ <= 9; localZ++) {
                chunk.setBlockState(new BlockPos(x * 16 + localX, floorY - 1, z * 16 + localZ),
                        Blocks.STONE.defaultBlockState(), false);
            }
        }
        helper.assertTrue(level.getChunkSource().getChunkNow(x + 1, z) == null,
                "Fixture requires the body-overlap neighbor to be unavailable");
        int chunksBefore = level.getChunkSource().getLoadedChunksCount();
        try (var fixture = TestHunters.unawakened(helper)) {
            var player = fixture.player;
            player.setYRot(0);
            player.setXRot(0);
            player.setPos(x * 16 + 15.9, floorY, z * 16 + 1.5);
            helper.assertTrue(PowerCombat.shortcutDestination(player) == null,
                    "A loaded center block cannot authorize a body extending into an unloaded neighbor");
            helper.assertTrue(level.getChunkSource().getChunkNow(x + 1, z) == null,
                    "Collision and liquid checks must not generate the neighbor");
            player.setPos(x * 16 + 14.5, floorY, z * 16 + 1.5);
            Vec3 destination = PowerCombat.shortcutDestination(player);
            helper.assertTrue(destination != null && destination.z > player.getZ(),
                    "The same supported path remains usable when the whole body fits in loaded terrain");
            helper.assertTrue(level.getChunkSource().getLoadedChunksCount() == chunksBefore,
                    "Refused and successful destination checks must not create chunk holders");
        }
        helper.succeed();
    }
}
