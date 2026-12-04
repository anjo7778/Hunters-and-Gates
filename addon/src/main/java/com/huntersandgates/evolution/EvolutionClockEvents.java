package com.huntersandgates.evolution;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.evolution.time.LivingTimeServer;
import com.huntersandgates.evolution.time.LivingTimeSettings;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Keeps the solar checkpoint inside the native level tick, before autosave. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class EvolutionClockEvents {
    private EvolutionClockEvents() {}

    @SubscribeEvent public static void before(LevelTickEvent.Pre event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD)
            LivingTimeServer.beforeTick(level.getServer());
    }
    @SubscribeEvent public static void after(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD)
            LivingTimeServer.afterTick(level.getServer());
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { LivingTimeServer.stop(event.getServer()); }

    @SubscribeEvent public static void commands(RegisterCommandsEvent event) {
        var root = Commands.literal("hunterclock").executes(ctx -> status(ctx.getSource()));
        root.then(Commands.literal("status").executes(ctx -> status(ctx.getSource())));
        root.then(Commands.literal("enable").requires(LivingTimeServer::canEdit)
                .executes(ctx -> enabled(ctx.getSource(), true)));
        root.then(Commands.literal("disable").requires(LivingTimeServer::canEdit)
                .executes(ctx -> enabled(ctx.getSource(), false)));
        root.then(Commands.literal("durations").requires(LivingTimeServer::canEdit)
                .then(Commands.argument("daylight", minutes())
                .then(Commands.argument("night", minutes())
                .then(Commands.argument("sunrise", minutes())
                .then(Commands.argument("sunset", minutes()).executes(ctx -> {
                    var current = LivingTimeServer.status(ctx.getSource().getServer());
                    return apply(ctx.getSource(), current, new LivingTimeSettings(current.enabled(),
                            IntegerArgumentType.getInteger(ctx, "daylight"), IntegerArgumentType.getInteger(ctx, "night"),
                            IntegerArgumentType.getInteger(ctx, "sunrise"), IntegerArgumentType.getInteger(ctx, "sunset")));
                }))))));
        event.getDispatcher().register(root);
    }
    private static IntegerArgumentType minutes() {
        return IntegerArgumentType.integer(LivingTimeSettings.MIN_PHASE_MINUTES, LivingTimeSettings.MAX_PHASE_MINUTES);
    }
    private static int enabled(CommandSourceStack source, boolean enabled) {
        var current = LivingTimeServer.status(source.getServer());
        return apply(source, current, current.settings().withEnabled(enabled));
    }
    private static int apply(CommandSourceStack source, LivingTimeServer.Snapshot before, LivingTimeSettings settings) {
        var result = LivingTimeServer.apply(source, before.settingsRevision(), settings);
        if (!result.code().equals("applied") && !result.code().equals("unchanged")) {
            source.sendFailure(Component.literal(result.message())); return 0;
        }
        return status(source);
    }
    private static int status(CommandSourceStack source) {
        var current = LivingTimeServer.status(source.getServer());
        if (!current.healthy() || current.paused()) {
            source.sendFailure(Component.literal(current.notice())); return 0;
        }
        var settings = current.settings(); var point = current.position();
        String date = point == null ? "Time unavailable" : "Day " + (point.civilDay() + 1) + " · "
                + String.format(Locale.ROOT, "%02d:%02d", point.civilMinute() / 60, point.civilMinute() % 60)
                + " · " + point.phase().name().toLowerCase(Locale.ROOT);
        source.sendSuccess(() -> Component.literal(date + " | Living Time " + (current.enabled() ? "enabled" : "disabled")
                + " | daylight " + settings.daylightMinutes() + "m, night " + settings.nightMinutes()
                + "m, sunrise " + settings.sunriseMinutes() + "m, sunset " + settings.sunsetMinutes()
                + "m | " + settings.cycleTicks() / LivingTimeSettings.TICKS_PER_MINUTE + " minutes per day"), false);
        return 1;
    }
}
