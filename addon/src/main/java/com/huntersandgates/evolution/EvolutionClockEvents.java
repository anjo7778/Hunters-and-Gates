package com.huntersandgates.evolution;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.evolution.time.LivingTimeServer;
import com.huntersandgates.evolution.time.CalendarCommands;
import com.huntersandgates.evolution.time.LivingTimeSettings;
import com.huntersandgates.evolution.time.ManualWaitServer;
import com.huntersandgates.evolution.time.OfflineCalendarAuditServer;
import com.huntersandgates.evolution.time.OfflineCalendarServer;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.math.BigDecimal;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Keeps the solar checkpoint inside the native level tick, before autosave. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class EvolutionClockEvents {
    private EvolutionClockEvents() {}

    @SubscribeEvent public static void before(LevelTickEvent.Pre event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD) {
            LivingTimeServer.beforeTick(level.getServer());
            ManualWaitServer.beforeTick(level.getServer());
        }
    }
    @SubscribeEvent public static void after(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD) {
            LivingTimeServer.afterTick(level.getServer());
            ManualWaitServer.afterTick(level.getServer());
        }
    }
    @SubscribeEvent public static void started(ServerStartedEvent event) { OfflineCalendarAuditServer.started(event.getServer()); }
    @SubscribeEvent public static void stopping(ServerStoppingEvent event) {
        OfflineCalendarServer.stopping(event.getServer());
        ManualWaitServer.stopping(event.getServer());
        OfflineCalendarAuditServer.stopping(event.getServer());
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) {
        OfflineCalendarServer.stopped(event.getServer());
        OfflineCalendarAuditServer.stopped(event.getServer());
        ManualWaitServer.stop(event.getServer()); LivingTimeServer.stop(event.getServer());
    }

    @SubscribeEvent public static void commands(RegisterCommandsEvent event) {
        var root = Commands.literal("hunterclock").executes(ctx -> status(ctx.getSource()));
        root.then(Commands.literal("status").executes(ctx -> status(ctx.getSource())));
        root.then(CalendarCommands.calendar());
        root.then(CalendarCommands.preset());
        root.then(Commands.literal("waitstatus").executes(ctx -> waitStatus(ctx.getSource())));
        root.then(Commands.literal("offline").requires(LivingTimeServer::canEdit)
                .then(Commands.literal("status").executes(ctx -> offlineStatus(ctx.getSource())))
                .then(Commands.literal("limited").then(Commands.literal("ecology")
                        .then(Commands.argument("calendar_days", StringArgumentType.word()).executes(ctx -> {
                            try {
                                String days = StringArgumentType.getString(ctx, "calendar_days");
                                if (days.length() > 64) throw new IllegalArgumentException("Calendar cap is too long");
                                return offlineResult(ctx.getSource(), OfflineCalendarServer.configureLimitedEcology(ctx.getSource(), new BigDecimal(days)));
                            } catch (IllegalArgumentException invalid) {
                                ctx.getSource().sendFailure(Component.literal("Choose an explicit positive finite calendar-day cap: " + invalid.getMessage()));
                                return 0;
                            }
                        }))))
                .then(Commands.literal("disable").executes(ctx -> offlineResult(ctx.getSource(), OfflineCalendarServer.disable(ctx.getSource()))))
                .then(Commands.literal("audit")
                        .then(Commands.literal("status").executes(ctx -> auditResult(ctx.getSource(), OfflineCalendarAuditServer.status(ctx.getSource()))))
                        .then(Commands.literal("enable").executes(ctx -> auditResult(ctx.getSource(), OfflineCalendarAuditServer.capture(ctx.getSource(), true))))
                        .then(Commands.literal("disable").executes(ctx -> auditResult(ctx.getSource(), OfflineCalendarAuditServer.capture(ctx.getSource(), false))))));
        root.then(Commands.literal("wait").requires(EvolutionClockEvents::mayWait)
                .then(Commands.argument("minutes", IntegerArgumentType.integer(1,105))
                .executes(ctx -> waitResult(ctx.getSource(), ManualWaitServer.start(ctx.getSource().getPlayerOrException(),
                        IntegerArgumentType.getInteger(ctx,"minutes"))))));
        root.then(Commands.literal("morning").requires(EvolutionClockEvents::mayWait)
                .executes(ctx -> waitResult(ctx.getSource(), ManualWaitServer.untilMorning(ctx.getSource().getPlayerOrException()))));
        root.then(Commands.literal("cancel").requires(EvolutionClockEvents::mayWait)
                .executes(ctx -> waitResult(ctx.getSource(), ManualWaitServer.cancel(ctx.getSource().getPlayerOrException()))));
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
    private static boolean mayWait(CommandSourceStack source) {
        return source.getEntity() instanceof ServerPlayer && !source.getServer().isDedicatedServer()
                && LivingTimeServer.canEdit(source);
    }
    private static int auditResult(CommandSourceStack source, OfflineCalendarAuditServer.Result result) {
        if (!result.accepted()) { source.sendFailure(Component.literal(result.message())); return 0; }
        source.sendSuccess(() -> Component.literal(result.message()), false); return 1;
    }
    private static int offlineResult(CommandSourceStack source, OfflineCalendarServer.Result result) {
        if (!result.accepted()) { source.sendFailure(Component.literal(result.message())); return 0; }
        source.sendSuccess(() -> Component.literal(result.message()), false); return 1;
    }
    private static int offlineStatus(CommandSourceStack source) {
        int gameplay = offlineResult(source, OfflineCalendarServer.status(source));
        int audit = auditResult(source, OfflineCalendarAuditServer.status(source));
        return Math.min(gameplay, audit);
    }
    private static int waitResult(CommandSourceStack source, ManualWaitServer.Result result) {
        if (!result.accepted()) { source.sendFailure(Component.literal(result.message())); return 0; }
        source.sendSuccess(() -> Component.literal(result.message()),false); return 1;
    }
    private static int waitStatus(CommandSourceStack source) {
        var current=ManualWaitServer.status(source.getServer());
        if (!current.healthy()) { source.sendFailure(Component.literal(current.notice())); return 0; }
        source.sendSuccess(() -> Component.literal(current.notice()),false); return 1;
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
