package com.huntersandgates.test;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.country.RegionalSimulationMetrics;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.HashSet;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Runs in both the full native profile and the optional-Society-absent profile. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class RegionalSimulationMetricsGameTests {
    @GameTest(template = "empty", timeoutTicks = 40, batch = "huntersgates_regional_diagnostics")
    public static void regionalDiagnosticsObserveRealTicksWithoutChangingWorldState(GameTestHelper helper) {
        helper.runAfterDelay(3, () -> {
            var server = helper.getLevel().getServer();
            var snapshot = CountryServer.regionalMetrics(server);
            var latest = snapshot.latest();
            helper.assertTrue(latest != null && snapshot.totalSamples() > 0,
                    "Production server events recorded actual regional invocations before the read");
            var expectedMode = ModList.get().isLoaded("hunter_society")
                    ? RegionalSimulationMetrics.Mode.NATIVE_SOCIETY : RegionalSimulationMetrics.Mode.WORLD_TIME;
            helper.assertTrue(latest.mode() == expectedMode,
                    "Telemetry follows the real optional dependency path without loading absent Society classes");
            helper.assertTrue(latest.profilesProcessed() <= 16 && latest.citizensProcessed() <= 16
                            && snapshot.total().samples() <= RegionalSimulationMetrics.WINDOW_CAPACITY,
                    "Production measurements retain the original processing limits and bounded storage");
            var saved = CountryServer.data(server);
            var before = saved.state().save();
            boolean dirty = saved.isDirty();
            var tickets = new HashSet<Long>(server.overworld().getForcedChunks());
            long gameTime = server.overworld().getGameTime();
            var dispatcher = server.getCommands().getDispatcher();
            var console = server.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            try {
                helper.assertTrue(dispatcher.execute("huntersimulation status", console) == 1,
                        "The real registered diagnostic command is executable by the administrative console");
                boolean denied = false;
                try { dispatcher.execute("huntersimulation status", console.withPermission(0)); }
                catch (CommandSyntaxException expected) { denied = true; }
                helper.assertTrue(denied, "An unprivileged non-owner cannot query the administrative diagnostic command");
            } catch (CommandSyntaxException failure) {
                throw new IllegalStateException("The production simulation command was not registered", failure);
            }
            helper.assertTrue(before.equals(saved.state().save()) && dirty == saved.isDirty()
                            && tickets.equals(new HashSet<Long>(server.overworld().getForcedChunks()))
                            && gameTime == server.overworld().getGameTime()
                            && snapshot.equals(CountryServer.regionalMetrics(server)),
                    "Repeated diagnostic reads and rejected commands do not change records, work cursors, dirty state, tickets or clocks");
            helper.succeed();
        });
    }
}
