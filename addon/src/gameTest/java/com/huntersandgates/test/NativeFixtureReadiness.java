package com.huntersandgates.test;

import java.util.Collection;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

/** Fixture-only native readiness preparation. Never requests chunks, changes visibility,
 * advances a clock, creates gameplay state or reports a successful test. */
final class NativeFixtureReadiness {
    private NativeFixtureReadiness() {}
    // The native GameTest server does not sleep between ticks. Real entity IO has
    // a wall-time bound; this large tick ceiling is only a final backstop. A single
    // native sequence is used, never a million-entry onEachTick callback map.
    static final int SETUP_TICK_BACKSTOP = 1_000_000;
    private static final long SETUP_NANOS = TimeUnit.SECONDS.toNanos(30);

    static void run(GameTestHelper helper, String name, BooleanSupplier ready, int gameplayTicks,
                    Runnable step, Runnable cleanup, Supplier<String> diagnostic) {
        long preparationStarted = System.nanoTime();
        long[] gameplayStarted = {-1};
        int[] preparationTicks = {0};
        helper.testInfo.addListener(new GameTestListener() {
            @Override public void testStructureLoaded(GameTestInfo test) {}
            @Override public void testPassed(GameTestInfo test, GameTestRunner runner) { cleanup.run(); }
            @Override public void testFailed(GameTestInfo test, GameTestRunner runner) { cleanup.run(); }
            @Override public void testAddedForRerun(GameTestInfo oldTest, GameTestInfo newTest, GameTestRunner runner) { cleanup.run(); }
        });
        helper.startSequence().thenExecuteFor(SETUP_TICK_BACKSTOP + gameplayTicks, () -> {
            if (helper.testInfo.isDone()) return;
            try {
                if (gameplayStarted[0] < 0) {
                    boolean nativeReady = ready.getAsBoolean();
                    if (preparationTicks[0] >= SETUP_TICK_BACKSTOP || System.nanoTime() - preparationStarted >= SETUP_NANOS)
                        helper.fail("Native fixture preparation exceeded its 30-second bound or tick backstop: " + name + "/" + diagnostic.get());
                    if (!nativeReady) {
                        preparationTicks[0]++;
                        return;
                    }
                    gameplayStarted[0] = helper.getTick();
                    com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_FIXTURE_READY name={} setup_ticks={} {}", name, preparationTicks[0], diagnostic.get());
                }
                if (helper.getTick() - gameplayStarted[0] >= gameplayTicks)
                    helper.fail("Native fixture exceeded its original gameplay tick budget: " + name + "/" + diagnostic.get());
                step.run();
            } catch (RuntimeException | Error failure) {
                try { cleanup.run(); } catch (RuntimeException | Error cleanupFailure) { failure.addSuppressed(cleanupFailure); }
                helper.testInfo.fail(failure);
            }
        }).thenFail(() -> new GameTestAssertException("Native fixture sequence backstop exceeded: " + name));
    }

    static boolean ready(ServerLevel level, Collection<Long> chunks, int y) {
        return chunks.stream().allMatch(k -> level.areEntitiesLoaded(k)
                && level.isPositionEntityTicking(new BlockPos(ChunkPos.getX(k) * 16 + 8, y, ChunkPos.getZ(k) * 16 + 8)));
    }

    static String describe(ServerLevel level, Collection<Long> chunks, int y, long started) {
        long io = chunks.stream().filter(level::areEntitiesLoaded).count();
        long ticking = chunks.stream().filter(k -> level.isPositionEntityTicking(new BlockPos(ChunkPos.getX(k) * 16 + 8, y, ChunkPos.getZ(k) * 16 + 8))).count();
        long distance = chunks.stream().filter(k -> level.getChunkSource().chunkMap.getDistanceManager().inEntityTickingRange(k)).count();
        return "chunks=" + chunks.size() + "/io=" + io + "/ticking=" + ticking + "/distance=" + distance
                + "/wall_ms=" + (System.nanoTime() - started) / 1_000_000 + "/game_tick=" + level.getGameTime();
    }
}
