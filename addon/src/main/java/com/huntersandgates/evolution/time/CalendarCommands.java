package com.huntersandgates.evolution.time;

import com.huntersandgates.country.CountryServer;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Owner controls beside the existing hunterclock commands, sharing the same validation as the phone. */
public final class CalendarCommands {
    private CalendarCommands() {}
    public static LiteralArgumentBuilder<CommandSourceStack> calendar() {
        var root = Commands.literal("calendar").executes(ctx -> display(ctx.getSource(), local(ctx.getSource())));
        root.then(Commands.literal("at").then(Commands.argument("country", IntegerArgumentType.integer(-1, 31))
                .executes(ctx -> display(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "country")))));
        root.then(Commands.literal("offset").requires(LivingTimeServer::canEdit)
                .then(Commands.argument("country", IntegerArgumentType.integer(0, 31))
                .then(Commands.argument("minutes", IntegerArgumentType.integer(-840, 840)).executes(ctx -> run(ctx.getSource(), () ->
                        CalendarPreferencesServer.offset(ctx.getSource(), revision(ctx.getSource()),
                                IntegerArgumentType.getInteger(ctx, "country"), IntegerArgumentType.getInteger(ctx, "minutes")))))));
        root.then(Commands.literal("notice").requires(LivingTimeServer::canEdit)
                .then(Commands.argument("country", IntegerArgumentType.integer(-1, 31))
                .then(Commands.argument("notice", StringArgumentType.greedyString()).executes(ctx -> run(ctx.getSource(), () ->
                        CalendarPreferencesServer.notice(ctx.getSource(), revision(ctx.getSource()), CalendarInputs.notice(
                                IntegerArgumentType.getInteger(ctx, "country"), StringArgumentType.getString(ctx, "notice"))))))));
        root.then(Commands.literal("holiday").requires(LivingTimeServer::canEdit)
                .then(Commands.argument("country", IntegerArgumentType.integer(0, 31))
                .then(Commands.argument("holiday", StringArgumentType.greedyString()).executes(ctx -> run(ctx.getSource(), () ->
                        CalendarPreferencesServer.notice(ctx.getSource(), revision(ctx.getSource()), CalendarInputs.holiday(
                                IntegerArgumentType.getInteger(ctx, "country"), StringArgumentType.getString(ctx, "holiday"))))))));
        root.then(Commands.literal("remove_notice").requires(LivingTimeServer::canEdit)
                .then(Commands.argument("country", IntegerArgumentType.integer(-1, 31))
                .then(Commands.argument("id", StringArgumentType.word()).executes(ctx -> run(ctx.getSource(), () ->
                        CalendarPreferencesServer.removeNotice(ctx.getSource(), revision(ctx.getSource()),
                                IntegerArgumentType.getInteger(ctx, "country"), StringArgumentType.getString(ctx, "id")))))));
        root.then(Commands.literal("hours").requires(LivingTimeServer::canEdit)
                .then(Commands.argument("country", IntegerArgumentType.integer(0, 31))
                .then(Commands.argument("service", StringArgumentType.word()).suggests((ctx, builder) -> {
                    for (var service : CalendarPreferences.Service.values()) builder.suggest(service.name().toLowerCase(Locale.ROOT));
                    return builder.buildFuture();
                }).then(Commands.argument("hours", StringArgumentType.greedyString()).executes(ctx -> run(ctx.getSource(), () ->
                        CalendarPreferencesServer.hours(ctx.getSource(), revision(ctx.getSource()),
                                IntegerArgumentType.getInteger(ctx, "country"), CalendarPreferences.Service.valueOf(StringArgumentType.getString(ctx, "service").toUpperCase(Locale.ROOT)),
                                CalendarInputs.hours(StringArgumentType.getString(ctx, "hours")))))))));
        return root;
    }

    public static LiteralArgumentBuilder<CommandSourceStack> preset() {
        return Commands.literal("preset").requires(LivingTimeServer::canEdit)
                .then(Commands.argument("minutes", IntegerArgumentType.integer(20, 1440)).suggests((ctx, builder) -> {
                    for (var option : CalendarPresets.ALL) builder.suggest(option.totalMinutes());
                    return builder.buildFuture();
                }).executes(ctx -> run(ctx.getSource(), () -> CalendarPreferencesServer.preset(ctx.getSource(),
                        LivingTimeServer.status(ctx.getSource().getServer()).settingsRevision(), IntegerArgumentType.getInteger(ctx, "minutes")))));
    }

    private static int local(CommandSourceStack source) {
        return source.getEntity() instanceof ServerPlayer player ? CalendarPreferencesServer.localCountry(player) : CalendarPreferences.WORLD;
    }
    private static long revision(CommandSourceStack source) {
        var preferences = CalendarPreferencesServer.status(source.getServer());
        if (!preferences.healthy()) throw new IllegalStateException(preferences.notice());
        return preferences.preferences().revision();
    }
    private static int display(CommandSourceStack source, int country) {
        var clock = LivingTimeServer.status(source.getServer()); var preferences = CalendarPreferencesServer.status(source.getServer());
        if (!clock.healthy() || clock.paused() || clock.position() == null || !preferences.healthy()) {
            source.sendFailure(Component.literal(!preferences.healthy() ? preferences.notice() : clock.notice())); return 0;
        }
        String name = "World reference";
        if (country >= 0) {
            var countries = CountryServer.data(source.getServer());
            if (!countries.healthy() || countries.state().seed() != source.getServer().overworld().getSeed()
                    || countries.state().countries().stream().noneMatch(c -> c.id() == country)) {
                source.sendFailure(Component.literal("Choose an original country ID shown in Countries; -1 selects the world reference.")); return 0;
            }
            name = countries.state().country(country).name();
        }
        var local = CalendarLocalTime.at(clock.position(), preferences.preferences().offset(country));
        String line = name + " | " + local.dateText() + " | offset " + local.offsetText()
                + " | northern season reference: " + local.seasonText() + " | 365-day calendar, no leap day"
                + (clock.enabled() ? "" : " | Living Time disabled; native solar time");
        source.sendSuccess(() -> Component.literal(line), false);
        for (var event : local.upcoming(preferences.preferences(), country).stream().limit(4).toList())
            source.sendSuccess(() -> Component.literal((event.daysAway() == 0 ? "Today" : "In " + event.daysAway() + " local days")
                    + ": " + event.notice().title() + " (owner-authored; " + CalendarInputs.closureText(event.notice()) + ")"), false);
        for (var service : CalendarPreferences.Service.values()) {
            var opening = CalendarPreferencesServer.opening(source.getServer(), country, service);
            if (opening.restricted()) source.sendSuccess(() -> Component.literal(opening.message()), false);
        }
        return 1;
    }
    private static int run(CommandSourceStack source, Supplier<CalendarPreferencesServer.Result> operation) {
        try {
            var result = operation.get();
            if (!result.accepted()) { source.sendFailure(Component.literal(result.message())); return 0; }
            source.sendSuccess(() -> Component.literal(result.message()), false); return 1;
        } catch (IllegalArgumentException | IllegalStateException | ArithmeticException invalid) {
            source.sendFailure(Component.literal(invalid.getMessage() == null ? "Invalid calendar request." : invalid.getMessage())); return 0;
        }
    }
}
