package com.huntersandgates.command;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.history.NativeStoryRuntime;
import com.huntersandgates.history.NativeStoryObjectives;
import com.huntersandgates.history.StoryObjectives;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Player-owned voluntary objectives, with no command to force a victory or create evidence. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class StoryCommands {
    private StoryCommands() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        if (!ModList.get().isLoaded("hunter_society")) return;
        event.getDispatcher().register(Commands.literal("hunterstory")
                .requires(source -> source.getEntity() instanceof ServerPlayer)
                .executes(context -> offers(context.getSource()))
                .then(Commands.literal("list").executes(context -> offers(context.getSource())))
                .then(Commands.literal("journal").executes(context -> journal(context.getSource())))
                .then(Commands.literal("city").then(cityAction("accept")).then(cityAction("work")).then(cityAction("abandon")))
                .then(Commands.literal("field")
                        .then(fieldAction("accept")).then(fieldAction("survey")).then(fieldAction("abandon")))
                .then(Commands.literal("case")
                        .then(Commands.literal("accept")
                                .then(Commands.argument("case", StringArgumentType.word())
                                        .executes(ctx -> caseAction(ctx.getSource(),StringArgumentType.getString(ctx,"case"),true))))
                        .then(Commands.literal("abandon")
                                .then(Commands.argument("case", StringArgumentType.word())
                                        .executes(ctx -> caseAction(ctx.getSource(),StringArgumentType.getString(ctx,"case"),false)))))
                .then(Commands.literal("accept")
                        .then(Commands.argument("incident", StringArgumentType.word())
                                .then(Commands.argument("episode", IntegerArgumentType.integer(0))
                                        .executes(context -> change(context.getSource(),
                                                StringArgumentType.getString(context, "incident"),
                                                IntegerArgumentType.getInteger(context, "episode"), true)))))
                .then(Commands.literal("abandon")
                        .then(Commands.argument("incident", StringArgumentType.word())
                                .then(Commands.argument("episode", IntegerArgumentType.integer(0))
                                        .executes(context -> change(context.getSource(),
                                                StringArgumentType.getString(context, "incident"),
                                                IntegerArgumentType.getInteger(context, "episode"), false))))));
    }

    private static int offers(CommandSourceStack source) {
        if (!(source.getEntity() instanceof ServerPlayer player)) return 0;
        say(source, "Optional Hunter stories | public incident objectives");
        var rows = NativeStoryRuntime.offers(player);
        if (rows.isEmpty()) say(source, "No eligible recorded public incidents are available.");
        for (var row : rows) {
            say(source, row.name() + " | " + row.country() + " | public origin " + row.x() + ", " + row.z());
            say(source, "Episode " + row.episode() + " | " + row.status() +
                    (row.available() ? " | Available" : row.liveTarget() ? "" : " | No eligible target"));
            if (row.available()) say(source, "/hunterstory accept " + row.incident() + " " + row.episode());
            if (row.status() == com.huntersandgates.history.StoryDefense.Status.ACCEPTED)
                say(source, "/hunterstory abandon " + row.incident() + " " + row.episode());
        }
        for (var row : NativeStoryObjectives.offers(player)) {
            String key = row.type().name().toLowerCase(java.util.Locale.ROOT) + " " + row.incident() + " " + row.episode();
            say(source, row.type() + " | " + row.name() + " | " + row.country() + " | " + row.x() + ", " + row.z() + " | " + row.status());
            if (row.available()) say(source, "/hunterstory field accept " + key);
            if (row.surveyable()) say(source, "/hunterstory field survey " + key);
            if (row.status() == StoryObjectives.Status.ACCEPTED) say(source, "/hunterstory field abandon " + key);
        }
        for(var row:com.huntersandgates.citylife.CityStoryWork.offers(player)){
            String key=row.type().name().toLowerCase(java.util.Locale.ROOT)+" "+row.source();
            say(source,row.name()+" | "+row.address()+" | "+row.status()+" | "+(row.type()==StoryObjectives.Type.CIVILIAN_RESCUE?"native emergency transport":row.fee()+" gold per contribution"));
            if(row.available())say(source,"/hunterstory city accept "+key);
            if(row.actionable())say(source,"/hunterstory city work "+key);
            if(row.status()==StoryObjectives.Status.ACCEPTED||row.status()==StoryObjectives.Status.DISPATCHED)say(source,"/hunterstory city abandon "+key);
        }
        say(source, "Track authorized investigation stories in the Association page before using native funding.");
        say(source, "Use /hunterstory journal for your own saved participation. No extra native rewards.");
        return 1;
    }

    private static int journal(CommandSourceStack source) {
        if (!(source.getEntity() instanceof ServerPlayer player)) return 0;
        say(source, "Your private story journal | up to eight defense records, active decisions first");
        var rows = NativeStoryRuntime.journal(player);
        var contextual = NativeStoryObjectives.journal(player);
        if (rows.isEmpty() && contextual.isEmpty()) say(source, "No readable personal participation records yet.");
        for (var row : rows)
            say(source, row.name() + " | accepted cycle " + row.cycle() + " | " + row.status() + " | " + row.detail());
        if (rows.stream().anyMatch(row -> row.status() == com.huntersandgates.history.StoryDefense.Status.ACCEPTED))
            say(source, "Open Your defense journal in Society News to abandon your own retained tracking, including an earlier episode.");
        for (var row : contextual)
            say(source, row.type() + " | " + row.name() + " | accepted cycle " + row.cycle() + " | " + row.status());
        return 1;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> cityAction(String action){
        return Commands.literal(action).then(Commands.argument("type",StringArgumentType.word())
                .suggests((ctx,b)->net.minecraft.commands.SharedSuggestionProvider.suggest(
                        java.util.List.of("civilian_aid","reconstruction","civilian_rescue"),b))
                .then(Commands.argument("source",StringArgumentType.word()).executes(ctx->{
                    if(!(ctx.getSource().getEntity() instanceof ServerPlayer player))return 0;
                    try{
                        var type=StoryObjectives.Type.valueOf(StringArgumentType.getString(ctx,"type").toUpperCase(java.util.Locale.ROOT));
                        return report(ctx.getSource(),com.huntersandgates.citylife.CityStoryWork.act(player,type,
                                UUID.fromString(StringArgumentType.getString(ctx,"source")),action));
                    }catch(IllegalArgumentException invalid){
                        ctx.getSource().sendFailure(Component.literal("Use a listed native city opportunity."));return 0;
                    }
                })));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> fieldAction(String action) {
        return Commands.literal(action)
                .then(Commands.argument("type", StringArgumentType.word())
                        .suggests((ctx,builder) -> net.minecraft.commands.SharedSuggestionProvider.suggest(
                                java.util.List.of("scout","recovery"),builder))
                        .then(Commands.argument("incident", StringArgumentType.word())
                                .then(Commands.argument("episode", IntegerArgumentType.integer(0))
                                        .executes(ctx -> {
                                            var source = ctx.getSource();
                                            if (!(source.getEntity() instanceof ServerPlayer player)) return 0;
                                            try {
                                                var type = StoryObjectives.Type.valueOf(StringArgumentType.getString(ctx,"type").toUpperCase(java.util.Locale.ROOT));
                                                var result = NativeStoryObjectives.field(player,UUID.fromString(StringArgumentType.getString(ctx,"incident")),
                                                        IntegerArgumentType.getInteger(ctx,"episode"),type,action);
                                                return report(source,result);
                                            } catch (IllegalArgumentException invalid) {
                                                source.sendFailure(Component.literal("Use a listed scout or recovery objective and exact episode."));
                                                return 0;
                                            }
                                        }))));
    }

    private static int caseAction(CommandSourceStack source, String value, boolean accept) {
        if (!(source.getEntity() instanceof ServerPlayer player)) return 0;
        try {
            UUID id = UUID.fromString(value);
            return report(source,accept ? NativeStoryObjectives.acceptCase(player,id) : NativeStoryObjectives.abandonCase(player,id));
        } catch (IllegalArgumentException invalid) {
            source.sendFailure(Component.literal("Choose a valid authorized investigation."));
            return 0;
        }
    }

    private static int report(CommandSourceStack source, NativeStoryRuntime.Result result) {
        if (result.ok()) say(source,result.message());
        else source.sendFailure(Component.literal(result.message()));
        return result.ok() ? 1 : 0;
    }

    private static int change(CommandSourceStack source, String value, int episode, boolean accept) {
        if (!(source.getEntity() instanceof ServerPlayer player)) return 0;
        try {
            UUID incident = UUID.fromString(value);
            var result = accept ? NativeStoryRuntime.accept(player, incident, episode) :
                    NativeStoryRuntime.abandon(player, incident, episode);
            if (result.ok()) say(source, result.message());
            else source.sendFailure(Component.literal(result.message()));
            return result.ok() ? 1 : 0;
        } catch (IllegalArgumentException invalid) {
            source.sendFailure(Component.literal("Invalid incident identity. Use /hunterstory list."));
            return 0;
        }
    }

    private static void say(CommandSourceStack source, String message) {
        source.sendSuccess(() -> Component.literal(message), false);
    }
}
