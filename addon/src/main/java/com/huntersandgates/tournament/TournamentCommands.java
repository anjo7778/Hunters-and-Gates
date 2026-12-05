package com.huntersandgates.tournament;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.platform.HumanPotential;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Arrays;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Player commands submit choices to the same server authority as the society screen. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class TournamentCommands {
    private TournamentCommands() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        var root = Commands.literal("huntertournament")
                .executes(context -> help(context.getSource()))
                .then(Commands.literal("help").executes(context -> help(context.getSource())))
                .then(simple("status", "status"))
                .then(simple("assess", "assess"))
                .then(simple("surrender", "surrender"))
                .then(simple("leave", "leave"))
                .then(Commands.literal("conceal")
                        .then(Commands.argument("concealed", BoolArgumentType.bool())
                                .executes(context -> action(context, "conceal", "",
                                        Boolean.toString(BoolArgumentType.getBool(context, "concealed"))))))
                .then(Commands.literal("limiter")
                        .then(Commands.literal("release").executes(context -> action(context, "limiter_release", "", ""))))
                .then(Commands.literal("arena")
                        .then(simple("list", "arena_list"))
                        .then(Commands.literal("create")
                                .executes(context -> action(context, "arena_create", "", ""))
                                .then(Commands.argument("name", StringArgumentType.greedyString())
                                        .executes(context -> action(context, "arena_create", "", text(context, "name"))))))
                .then(Commands.literal("create")
                        .then(Commands.argument("kind", StringArgumentType.word())
                                .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                                        List.of("training", "academy", "national", "international", "guild"), builder))
                                .then(Commands.argument("entry", StringArgumentType.word())
                                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(List.of("newcomer", "open"), builder))
                                        .then(Commands.argument("rank", StringArgumentType.word())
                                                .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                                                        Arrays.stream(HumanPotential.Rank.values()).map(Enum::name), builder))
                                                .executes(context -> action(context, "create", "", rules(context)))
                                                .then(Commands.argument("arena", StringArgumentType.greedyString())
                                                        .executes(context -> action(context, "create", text(context, "arena"), rules(context))))))))
                .then(target("enter", "enter"))
                .then(target("withdraw", "withdraw"))
                .then(target("start", "start"))
                .then(target("spectate", "spectate"))
                .then(target("claim", "claim"))
                .then(Commands.literal("enroll")
                        .then(Commands.argument("event", StringArgumentType.word())
                                .then(Commands.argument("hunter", StringArgumentType.word())
                                        .executes(context -> action(context, "enroll", text(context, "event"), text(context, "hunter"))))))
                .then(Commands.literal("fund")
                        .then(Commands.argument("event", StringArgumentType.word())
                                .then(Commands.argument("gold", LongArgumentType.longArg(1))
                                        .executes(context -> action(context, "fund", text(context, "event"),
                                                Long.toString(LongArgumentType.getLong(context, "gold")))))))
                .then(Commands.literal("frequency")
                        .then(Commands.argument("days", IntegerArgumentType.integer(1, 365))
                                .executes(context -> action(context, "frequency", "",
                                        Integer.toString(IntegerArgumentType.getInteger(context, "days"))))))
                .then(annual())
                .then(Commands.literal("enabled")
                        .then(Commands.argument("enabled", BoolArgumentType.bool())
                                .executes(context -> action(context, "enabled", "",
                                        Boolean.toString(BoolArgumentType.getBool(context, "enabled"))))));
        event.getDispatcher().register(root);
    }

    private static LiteralArgumentBuilder<CommandSourceStack> simple(String name, String verb) {
        return Commands.literal(name).executes(context -> action(context, verb, "", ""));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> target(String name, String verb) {
        return Commands.literal(name).then(Commands.argument("event", StringArgumentType.word())
                .executes(context -> action(context, verb, text(context, "event"), "")));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> annual() {
        var rank = Commands.argument("rank", StringArgumentType.word())
                .suggests((context, builder) -> SharedSuggestionProvider.suggest(Arrays.stream(HumanPotential.Rank.values()).map(Enum::name), builder))
                .executes(context -> action(context, "annual", "", annual(context)))
                .then(Commands.argument("arena", StringArgumentType.greedyString())
                        .executes(context -> action(context, "annual", text(context, "arena"), annual(context))));
        var entry = Commands.argument("entry", StringArgumentType.word())
                .suggests((context, builder) -> SharedSuggestionProvider.suggest(List.of("newcomer", "open"), builder)).then(rank);
        var kind = Commands.argument("kind", StringArgumentType.word())
                .suggests((context, builder) -> SharedSuggestionProvider.suggest(List.of("national", "international", "academy", "guild", "training"), builder)).then(entry);
        var day = Commands.argument("day", IntegerArgumentType.integer(1, 31)).then(kind);
        var month = Commands.argument("month", IntegerArgumentType.integer(1, 12)).then(day);
        return Commands.literal("annual").then(Commands.literal("set").then(month))
                .then(Commands.literal("disable").then(Commands.argument("arena", StringArgumentType.greedyString())
                        .executes(context -> action(context, "annual_disable", text(context, "arena"), ""))));
    }

    private static String text(CommandContext<CommandSourceStack> context, String name) {
        return StringArgumentType.getString(context, name);
    }

    private static String rules(CommandContext<CommandSourceStack> context) {
        return text(context, "kind") + " " + text(context, "entry") + " " + text(context, "rank");
    }

    private static String annual(CommandContext<CommandSourceStack> context) {
        return IntegerArgumentType.getInteger(context, "month") + "-" + IntegerArgumentType.getInteger(context, "day") + " " + rules(context);
    }

    private static int action(CommandContext<CommandSourceStack> context, String verb, String target, String value)
            throws CommandSyntaxException {
        var source = context.getSource();
        var player = source.getPlayerOrException();
        try {
            var result = TournamentService.action(player, "tournament_" + verb, target, value);
            if (!result.ok()) {
                source.sendFailure(Component.literal(result.message()));
                return 0;
            }
            source.sendSuccess(() -> Component.literal(result.message()), false);
            return 1;
        } catch (IllegalArgumentException | IllegalStateException invalid) {
            source.sendFailure(Component.literal(invalid.getMessage() == null ? "That tournament request is not valid." : invalid.getMessage()));
            return 0;
        }
    }

    private static int help(CommandSourceStack source) {
        for (String line : List.of(
                "Hunters & Gates tournaments — also available in Hunter Society > Tournaments and the Hunter Tablet.",
                "/huntertournament status | assess | conceal <true|false>",
                "/huntertournament enter <event> | withdraw <event> | spectate <event> | leave",
                "/huntertournament surrender — concede your current bout safely.",
                "/huntertournament limiter release — withdraw the power limiter; doing so during an eligible event disqualifies you.",
                "/huntertournament claim <event> — collect an earned, funded prize once.",
                "Organizer: arena create [name] | arena list | create <training|academy|national|international|guild> <newcomer|open> <rank> [arena]",
                "Organizer: enroll <event> <hunter UUID> | start <event> | fund <event> <gold> | frequency <1–365> | enabled <true|false>",
                "Organizer: annual set <month> <day> <kind> <newcomer|open> <rank> [arena] | annual disable <arena>",
                "Annual dates use the venue country's 365-day local calendar. Earlier occurrences are excluded; real sponsorship still funds prizes.",
                "Newcomer eligibility uses your real assessment. Open rank limits enforce effective power; mana concealment only changes disclosure."))
            source.sendSuccess(() -> Component.literal(line), false);
        return 1;
    }
}
