package com.huntersandgates.test;

import com.huntersandgates.evolution.time.ManualWaitServer;
import com.huntersandgates.evolution.time.NativeSprintControl;
import com.huntersandgates.evolution.time.NativeSprintLease;
import java.util.Objects;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native sprint integration and real request refusals. These are not whole-world quiet-wait acceptance. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class ManualWaitGameTests {
    @GameTest(template = "empty", batch = "huntersgates_wait_native_completion", timeoutTicks = 80)
    public static void twentyActualNativeSprintTicksKeepNormalRateAndFinishTheirOwnController(GameTestHelper helper) {
        var server = helper.getLevel().getServer(); var manager = server.tickRateManager();
        helper.assertTrue(!manager.isSprinting() && !manager.isFrozen() && !manager.isSteppingForward(), "Native fixture begins with ordinary ticking");
        helper.assertTrue(manager instanceof NativeSprintControl, "The exact native sprint generation bridge is installed");
        var control = (NativeSprintControl) manager;
        float rate = manager.tickrate(); long before = server.overworld().getGameTime();
        manager.requestGameToSprint(20);
        long generation = control.hg$sprintGeneration();
        afterTest(helper, () -> { if (manager.isSprinting() && control.hg$remainingSprintTicks() > 0) manager.stopSprinting(); });
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(server.overworld().getGameTime() == before + 20, "The native loop executed twenty real elapsed gameplay ticks");
            helper.assertTrue(manager.tickrate() == rate && control.hg$sprintGeneration() == generation
                    && control.hg$remainingSprintTicks() == 0 && control.hg$scheduledSprintTicks() == 20,
                    "Sprint consumed its actual native counter without changing the normal tick rate");
            helper.runAfterDelay(1, () -> {
                helper.assertTrue(!manager.isSprinting() && control.hg$sprintGeneration() == generation + 1 && manager.tickrate() == rate,
                        "The native bookkeeping pass completes the same burst and restores its prior frozen state");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", batch = "huntersgates_wait_native_replacement", timeoutTicks = 80)
    public static void nativeReplacementRevokesTheOldLeaseEvenForAnIdenticalBurstSize(GameTestHelper helper) {
        var server = helper.getLevel().getServer(); var manager = server.tickRateManager();
        helper.assertTrue(!manager.isSprinting() && !manager.isFrozen(), "Replacement fixture begins with an idle native controller");
        helper.assertTrue(manager instanceof NativeSprintControl, "Native sprint ownership observation is present");
        var control = (NativeSprintControl) manager; long time = server.overworld().getGameTime(); float rate = manager.tickrate();
        try {
            manager.requestGameToSprint(20);
            var old = new NativeSprintLease(control.hg$sprintGeneration(), control.hg$scheduledSprintTicks(), control.hg$remainingSprintTicks());
            manager.requestGameToSprint(20);
            helper.assertTrue(old.inspect(control.hg$sprintGeneration(), control.hg$scheduledSprintTicks(), control.hg$remainingSprintTicks(), manager.isSprinting())
                    == NativeSprintLease.Observation.LOST, "A real same-size replacement has a distinct native generation");
            helper.assertTrue(manager.isSprinting() && control.hg$remainingSprintTicks() == 20 && manager.tickrate() == rate
                    && server.overworld().getGameTime() == time, "Checking ownership does not cancel the new controller or manufacture elapsed time");
            try (var visitor = TestHunters.unawakened(helper)) {
                var receipt = ManualWaitServer.status(server).state();
                var denied = ManualWaitServer.start(visitor.player, 1);
                helper.assertTrue(!denied.accepted() && denied.code().equals("busy")
                        && Objects.equals(receipt, ManualWaitServer.status(server).state()) && manager.isSprinting(),
                        "The real wait endpoint preserves an existing native sprint and its receipt");
            }
        } finally { if (manager.isSprinting() && control.hg$remainingSprintTicks() > 0) manager.stopSprinting(); }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "huntersgates_wait_native_permissions", timeoutTicks = 80)
    public static void nativeWaitRejectsANonOwnerWithoutCreatingProgressOrStartingSprint(GameTestHelper helper) {
        var server = helper.getLevel().getServer(); var manager = server.tickRateManager();
        helper.assertTrue(!manager.isSprinting(), "Permission fixture starts without another sprint");
        var before = ManualWaitServer.status(server).state(); long time = server.overworld().getGameTime();
        try (var visitor = TestHunters.unawakened(helper)) {
            var denied = ManualWaitServer.start(visitor.player, 1);
            helper.assertTrue(!denied.accepted() && Objects.equals(before, ManualWaitServer.status(server).state())
                    && !manager.isSprinting() && server.overworld().getGameTime() == time,
                    "A real unprivileged player cannot start native time advancement or allocate a progress receipt");
        }
        helper.succeed();
    }
    private static void afterTest(GameTestHelper helper, Runnable cleanup) {
        helper.testInfo.addListener(new GameTestListener() {
            private boolean closed;
            private void close() { if (!closed) { closed = true; cleanup.run(); } }
            @Override public void testStructureLoaded(GameTestInfo info) {}
            @Override public void testPassed(GameTestInfo info, GameTestRunner runner) { close(); }
            @Override public void testFailed(GameTestInfo info, GameTestRunner runner) { close(); }
            @Override public void testAddedForRerun(GameTestInfo oldInfo, GameTestInfo next, GameTestRunner runner) { close(); }
        });
    }
}
