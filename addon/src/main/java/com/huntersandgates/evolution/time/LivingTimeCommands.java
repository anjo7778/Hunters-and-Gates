package com.huntersandgates.evolution.time;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/** Focused contribution of the original owner-gated calendar settings and status. */
public final class LivingTimeCommands {
    private LivingTimeCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        var root = Commands.literal("hunterclock").executes(ctx -> status(ctx.getSource()));
        root.then(Commands.literal("status").executes(ctx -> status(ctx.getSource())));
        root.then(Commands.literal("calendar").executes(ctx -> calendar(ctx.getSource())));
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
                    if(current.settings().uniform()) {
                        ctx.getSource().sendFailure(Component.literal("This world uses a constant rate. Use /hunterclock dayMinutes <minutes>."));
                        return 0;
                    }
                    return apply(ctx.getSource(), current, new LivingTimeSettings(current.enabled(),
                            IntegerArgumentType.getInteger(ctx, "daylight"), IntegerArgumentType.getInteger(ctx, "night"),
                            IntegerArgumentType.getInteger(ctx, "sunrise"), IntegerArgumentType.getInteger(ctx, "sunset")));
                }))))));
        var uniform=Commands.literal("dayMinutes").requires(LivingTimeServer::canEdit);
        for(int preset:LivingTimeSettings.PRESETS)
            uniform.then(Commands.literal(Integer.toString(preset)).executes(ctx -> uniform(ctx.getSource(),preset)));
        uniform.then(Commands.argument("minutes",minutes()).executes(ctx ->
                uniform(ctx.getSource(),IntegerArgumentType.getInteger(ctx,"minutes"))));
        root.then(uniform);
        dispatcher.register(root);
    }

    private static int uniform(CommandSourceStack source,int duration) {
        var current=LivingTimeServer.status(source.getServer());
        return apply(source,current,LivingTimeSettings.uniform(current.enabled(),duration));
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

    private static int calendar(CommandSourceStack source) {
        var current = LivingTimeServer.status(source.getServer());
        if (!current.healthy() || current.paused() || current.position() == null) {
            source.sendFailure(Component.literal(current.notice())); return 0;
        }
        var point = current.position();
        var date = CivilCalendar.fromCivilDay(point.civilDay());
        String time = String.format(Locale.ROOT, "%02d:%02d", point.civilMinute() / 60, point.civilMinute() % 60);
        source.sendSuccess(() -> Component.literal("Civil calendar v" + CivilCalendar.VERSION + " | Year " + date.year()
                + " | " + date.weekday() + ", " + date.month() + " " + date.dayOfMonth() + " | " + time
                + " | Northern seasonal reference: " + date.northernReferenceSeason()
                + " | World civil day " + (point.civilDay() + 1) + " (display only; not a historical era)"), false);
        return 1;
    }

    private static int status(CommandSourceStack source) {
        var current = LivingTimeServer.status(source.getServer());
        if (!current.healthy() || current.paused()) {
            source.sendFailure(Component.literal(current.notice())); return 0;
        }
        var settings = current.settings(); var point = current.position();
        String date = point == null ? "Time unavailable" : "Day " + (point.civilDay() + 1) + " · "
                + String.format(Locale.ROOT, "%02d:%02d", point.civilMinute() / 60, point.civilMinute() % 60)
                + " · " + settings.period(point);
        source.sendSuccess(() -> Component.literal(date + " | Living Time " + (current.enabled() ? "enabled" : "disabled")
                + " | revision " + current.settingsRevision()
                + (settings.uniform() ? " | constant rate" : " | daylight " + settings.daylightMinutes() + "m, night " + settings.nightMinutes()
                + "m, sunrise " + settings.sunriseMinutes() + "m, sunset " + settings.sunsetMinutes()
                + "m") + " | " + settings.cycleTicks() / LivingTimeSettings.TICKS_PER_MINUTE + " minutes per day"), false);
        source.sendSuccess(() -> Component.literal(current.notice()), false);
        return 1;
    }
}
