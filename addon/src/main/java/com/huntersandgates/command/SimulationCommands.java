package com.huntersandgates.command;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.country.RegionalSimulationMetrics;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Read-only, bounded observations for the world owner and server administrators. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class SimulationCommands {
    private SimulationCommands() {}

    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("huntersimulation")
                .requires(source -> source.hasPermission(2)
                        || source.getEntity() instanceof ServerPlayer player && CountryServer.canEdit(player))
                .executes(context -> status(context.getSource()))
                .then(Commands.literal("status").executes(context -> status(context.getSource()))));
    }

    private static int status(CommandSourceStack source) {
        var metrics = CountryServer.regionalMetrics(source.getServer());
        var latest = metrics.latest();
        if (latest == null) {
            say(source, "Regional simulation has not recorded a server tick yet.");
            return 1;
        }
        say(source, "Regional simulation: " + label(latest.mode()) + " / " + label(latest.status())
                + "; observed at world tick " + latest.gameTime() + ".");
        if (latest.status() == RegionalSimulationMetrics.Status.RUNNING) {
            say(source, "Latest work: " + latest.profilesProcessed() + " profiles reconciled, "
                    + latest.profilesRemaining() + " pending; " + latest.citizensProcessed()
                    + " country records advanced, " + latest.citizensRemaining() + " pending; "
                    + latest.citizenCount() + " registered records.");
            say(source, "Native/world cycle " + latest.observedCycle() + "; country completed cycle "
                    + latest.completedCycle() + "; active cycle " + latest.workCycle() + "; lag "
                    + (latest.cycleLag() < 0 ? "not initialized" : latest.cycleLag()) + ".");
        } else {
            say(source, "The worker is paused; unavailable population and cycle values are not reported as zero.");
        }
        timing(source, "Sweep preparation", metrics.sweepSetup());
        timing(source, "Profile reconciliation", metrics.reconciliation());
        timing(source, "Country advancement (including cycle preparation)", metrics.countryAdvance());
        timing(source, "Total regional invocation", metrics.total());
        say(source, "Since server start: " + metrics.totalSamples() + " observations; reconciliation did work in "
                + metrics.reconciliationWorkSamples() + " calls, country advancement in "
                + metrics.countryAdvanceWorkSamples() + ". Timing windows include idle calls.");
        say(source, "Soft budget overruns since server start: reconciliation "
                + metrics.reconciliationSoftOverruns() + "; country advancement "
                + metrics.countryAdvanceSoftOverruns() + ". Each processing loop has its own 1 ms soft budget.");
        say(source, "Timings retain up to " + RegionalSimulationMetrics.WINDOW_CAPACITY
                + " observations per phase. Regional total excludes the native daily simulation and player registration;"
                + " it is not total server tick time. This command does not advance the world.");
        return 1;
    }

    private static void timing(CommandSourceStack source, String name, RegionalSimulationMetrics.TimingSummary timing) {
        if (timing.samples() == 0) {
            say(source, name + ": no observations yet.");
            return;
        }
        say(source, String.format(Locale.ROOT, "%s: p50 %.3f ms, p95 %.3f ms, max %.3f ms (%d samples).",
                name, timing.p50Nanos() / 1_000_000.0, timing.p95Nanos() / 1_000_000.0,
                timing.maxNanos() / 1_000_000.0, timing.samples()));
    }

    private static String label(Enum<?> value) { return value.name().toLowerCase(Locale.ROOT).replace('_', ' '); }
    private static void say(CommandSourceStack source, String text) {
        source.sendSuccess(() -> Component.literal(text), false);
    }
}
