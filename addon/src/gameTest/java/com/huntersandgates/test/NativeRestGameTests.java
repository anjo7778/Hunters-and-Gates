package com.huntersandgates.test;

import com.huntersandgates.evolution.time.LivingTimeServer;
import com.huntersandgates.evolution.time.ManualWaitServer;
import com.huntersandgates.evolution.time.NativeSprintControl;
import com.huntersandgates.evolution.time.NativeSprintLease;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Original native bed/provider checks. Full owner-admitted activities are separately exercised in the integrated client. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeRestGameTests {
    @GameTest(template = "empty", batch = "huntersgates_sleep_native_ticks", timeoutTicks = 240)
    public static void originalDeepSleepKeepsTheLivingTimeProviderAndRealElapsedTicks(GameTestHelper helper) {
        var server = helper.getLevel().getServer(); var level = server.overworld();
        var original = LivingTimeServer.status(server);
        helper.assertTrue(original.healthy() && !original.enabled(), "Native sleep fixture starts with the clock disabled");
        var fixture = TestHunters.unawakened(helper); var player = fixture.player;
        long originalDay = level.getDayTime(); float originalFraction = level.getDayTimeFraction();
        boolean originalDaylight = level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT);
        var originalOwner = server.getSingleplayerProfile();
        var originalWait = ManualWaitServer.status(server).state();
        var connection = player.connection.getConnection();
        BlockPos foot = helper.absolutePos(new BlockPos(2, 1, 2)), head = foot.south();
        afterTest(helper, () -> {
            if (player.isSleeping()) player.stopSleepInBed(true, true);
            var owner = server.getSingleplayerProfile(); server.setSingleplayerProfile(player.getGameProfile());
            try {
                var clock = LivingTimeServer.status(server);
                var changed = LivingTimeServer.apply(player, clock.settingsRevision(), original.settings());
                if (!changed.code().equals("applied") && !changed.code().equals("unchanged"))
                    throw new IllegalStateException("Native sleep fixture could not release its solar provider");
            } finally {
                server.setSingleplayerProfile(owner); level.setDayTime(originalDay); level.setDayTimeFraction(originalFraction);
                level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(originalDaylight, server);
                server.getConnection().getConnections().remove(connection);
                fixture.close(); server.setSingleplayerProfile(originalOwner);
            }
        });
        fixture.observeNativePresences(); player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        connection.setupInboundProtocol(net.minecraft.network.protocol.game.GameProtocols.SERVERBOUND_TEMPLATE.bind(
                net.minecraft.network.RegistryFriendlyByteBuf.decorator(server.registryAccess(), player.connection.getConnectionType())), player.connection);
        helper.assertTrue(connection.isConnected() && connection.getPacketListener() == player.connection,
                "The original native connection will execute the complete player tick");
        server.getConnection().getConnections().add(connection);
        fixture.acknowledgeNativeTeleports();
        level.setBlock(foot.below(), Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(head.below(), Blocks.STONE.defaultBlockState(), 3);
        var bed = Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.SOUTH);
        level.setBlock(foot, bed.setValue(BedBlock.PART, BedPart.FOOT), 3);
        level.setBlock(head, bed.setValue(BedBlock.PART, BedPart.HEAD), 3);
        player.setPos(foot.getX() + 0.5, foot.getY(), foot.getZ() - 0.5);
        level.setDayTime(18_000); level.updateSkyBrightness();
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(true, server);
        server.setSingleplayerProfile(player.getGameProfile());
        var enabled = LivingTimeServer.apply(player, original.settingsRevision(), original.settings().withEnabled(true));
        server.setSingleplayerProfile(originalOwner);
        helper.assertTrue(enabled.code().equals("applied"), "Original owner enables the selected native clock");
        helper.assertTrue(player.startSleepInBed(head).right().isPresent() && player.isSleeping(), "Original bed admission and pose succeed");
        helper.assertTrue(Objects.equals(originalWait, ManualWaitServer.status(server).state()) && !server.tickRateManager().isSprinting(),
                "A nonowner's bed entry cannot allocate an accelerated activity receipt");
        var start = LivingTimeServer.status(server); long time = level.getGameTime();
        helper.runAfterDelay(150, () -> {
            var actual = LivingTimeServer.status(server);
            helper.assertTrue(player.isSleepingLongEnough() && player.isSleeping(), "Original deep sleeping remains active after 100 real ticks"
                    + "; sleeping=" + player.isSleeping() + "; sleepTimer=" + player.getSleepTimer() + "; playerTicks=" + player.tickCount
                    + "; gameTime=" + level.getGameTime() + "; dayTime=" + level.getDayTime() + "; clockPaused=" + actual.paused()
                    + "; bed=" + level.getBlockState(head) + "; nativeConnection=" + server.getConnection().getConnections().contains(connection));
            helper.assertTrue(level.getGameTime() == time + 150 && !actual.paused() && actual.epoch().equals(start.epoch())
                    && actual.position().equals(start.position().advance(150, start.settings())),
                    "Deep sleep neither jumps the sun nor pauses or replaces the active calendar");
            level.destroyBlock(foot, false);
            helper.runAfterDelay(2, () -> {
                helper.assertTrue(!player.isSleeping() && !LivingTimeServer.status(server).paused(),
                        "Original missing-bed handling wakes the player without a solar discontinuity");
                helper.assertTrue(Objects.equals(originalWait, ManualWaitServer.status(server).state()), "Native bed loss cannot invent an activity success");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", batch = "huntersgates_sprint_feedback_owner", timeoutTicks = 80)
    public static void ordinaryNativeSprintCannotBeSilencedWithFabricatedMatchingLeaseCounters(GameTestHelper helper) {
        var manager = helper.getLevel().getServer().tickRateManager();
        helper.assertTrue(!manager.isSprinting() && manager instanceof NativeSprintControl, "Native controller starts available");
        var control = (NativeSprintControl) manager;
        try {
            manager.requestGameToSprint(20);
            var forged = new NativeSprintLease(control.hg$sprintGeneration(), control.hg$scheduledSprintTicks(), control.hg$remainingSprintTicks());
            helper.assertTrue(!control.hg$quietOwnedBurst(forged) && manager.isSprinting() && control.hg$remainingSprintTicks() == 20,
                    "Only the actual live admitted session can silence its own report; ordinary control counters are untouched");
            manager.requestGameToSprint(20);
            helper.assertTrue(!control.hg$quietOwnedBurst(forged)
                    && forged.inspect(control.hg$sprintGeneration(), control.hg$scheduledSprintTicks(), control.hg$remainingSprintTicks(), true)
                        == NativeSprintLease.Observation.LOST,
                    "An ordinary administrative replacement invalidates the earlier generation and quiet claim");
        } finally { if (control.hg$remainingSprintTicks() > 0) manager.stopSprinting(); }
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
