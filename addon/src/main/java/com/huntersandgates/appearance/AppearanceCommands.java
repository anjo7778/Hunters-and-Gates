package com.huntersandgates.appearance;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Cosmetic-only survival commands; no arbitrary target argument or operator requirement. */
public final class AppearanceCommands {
    private AppearanceCommands() {}

    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("hunterappearance")
                .executes(context -> help(context.getSource()))
                .then(Commands.literal("help").executes(context -> help(context.getSource())))
                .then(Commands.literal("status").executes(context -> status(context.getSource())))
                .then(Commands.literal("edit").executes(context -> openEditor(context.getSource())))
                .then(Commands.literal("preset")
                        .then(Commands.argument("preset", StringArgumentType.word())
                                .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                                        SansAppearance.presetIds(), builder))
                                .executes(context -> apply(context.getSource(), previous ->
                                        SansAppearance.preset(StringArgumentType.getString(context, "preset"))))))
                .then(Commands.literal("color")
                        .then(Commands.argument("channel", StringArgumentType.word())
                                .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                                        SansAppearance.Channel.ids(), builder))
                                .then(Commands.argument("rgb", StringArgumentType.string())
                                        .executes(context -> apply(context.getSource(), previous ->
                                                previous.withColor(
                                                        SansAppearance.Channel.byId(StringArgumentType.getString(context, "channel")),
                                                        SansAppearance.parseRgb(StringArgumentType.getString(context, "rgb"))))))))
                .then(Commands.literal("intensity")
                        .then(Commands.argument("percent", IntegerArgumentType.integer(10, 100))
                                .executes(context -> apply(context.getSource(), previous ->
                                        previous.withIntensity(IntegerArgumentType.getInteger(context, "percent") / 100.0)))))
                .then(Commands.literal("eye")
                        .then(Commands.literal("mode")
                                .then(Commands.argument("mode",StringArgumentType.word())
                                        .suggests((context,builder)->SharedSuggestionProvider.suggest(SansEyeSettings.Mode.ids(),builder))
                                        .executes(context->applyEye(context.getSource(),old->old.withMode(
                                                SansEyeSettings.Mode.byId(StringArgumentType.getString(context,"mode")))))))
                        .then(Commands.literal("pattern")
                                .then(Commands.argument("pattern",StringArgumentType.word())
                                        .suggests((context,builder)->SharedSuggestionProvider.suggest(SansEyeSettings.Pattern.ids(),builder))
                                        .executes(context->applyEye(context.getSource(),old->old.withPattern(
                                                SansEyeSettings.Pattern.byId(StringArgumentType.getString(context,"pattern")))))))
                        .then(Commands.literal("secondary")
                                .then(Commands.argument("rgb",StringArgumentType.string())
                                        .executes(context->applyEye(context.getSource(),old->old.withSecondaryRgb(
                                                SansAppearance.parseRgb(StringArgumentType.getString(context,"rgb")))))))
                        .then(Commands.literal("glow")
                                .then(Commands.argument("percent",IntegerArgumentType.integer(0,100))
                                        .executes(context->applyEye(context.getSource(),old->old.withGlowPermille(
                                                IntegerArgumentType.getInteger(context,"percent")*10)))))
                        .then(Commands.literal("effects")
                                .then(Commands.argument("enabled",com.mojang.brigadier.arguments.BoolArgumentType.bool())
                                        .executes(context->applyEye(context.getSource(),old->old.withEffects(
                                                com.mojang.brigadier.arguments.BoolArgumentType.getBool(context,"enabled"))))))
                        .then(Commands.literal("side")
                                .then(Commands.argument("side",StringArgumentType.word())
                                        .suggests((context,builder)->SharedSuggestionProvider.suggest(SansEyeSettings.Side.ids(),builder))
                                        .executes(context->applyEye(context.getSource(),old->old.withSide(
                                                SansEyeSettings.Side.byId(StringArgumentType.getString(context,"side"))))))))
                .then(Commands.literal("reset").executes(context -> apply(context.getSource(), previous -> SansAppearance.CLASSIC))));
    }

    private static int help(CommandSourceStack source) {
        success(source, "Sans cosmetics (no power or stat changes): /hunterappearance status");
        success(source, "/hunterappearance preset <classic|crimson|void|divine|frost>");
        success(source, "/hunterappearance color <channel> <RRGGBB> (or quoted \"#RRGGBB\")");
        success(source, "/hunterappearance intensity <10-100> | /hunterappearance reset");
        success(source, "/hunterappearance edit opens the cosmetic editor on a compatible client.");
        success(source, "/hunterappearance eye mode <progressive|cast_only|combat_only|always_on|off>");
        success(source, "/hunterappearance eye side <left|right|both>");
        success(source, "/hunterappearance eye pattern <solid|alternating|dual|pulse>");
        success(source, "/hunterappearance eye secondary <RRGGBB> | eye glow <0-100> | eye effects <true|false>");
        success(source, "Primary eye RGB uses /hunterappearance color eye <RRGGBB>. Eye cosmetics do not change combat warnings.");
        success(source, "Saved settings apply to newly summoned Sans bones and blasters.");
        return 1;
    }

    private static int openEditor(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        if (!AppearanceProfiles.canCustomize(player)) {
            return fail(source, "Your assigned family must be Sans. Use /hunterpowers status.");
        }
        if (AppearanceProfiles.hasUnreadableData(player)) {
            return fail(source, "Saved appearance version is not recognized; original data preserved.");
        }
        if (!AppearanceNetwork.open(player)) {
            return fail(source, "This client lacks the appearance editor channel. Use /hunterappearance preset or color.");
        }
        return 1;
    }

    private static int status(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        if (!AppearanceProfiles.canCustomize(player)) {
            return fail(source, "Your assigned family must be Sans. Use /hunterpowers status.");
        }
        if (AppearanceProfiles.hasUnreadableData(player)) {
            return fail(source, "Saved appearance version is not recognized; original data preserved.");
        }
        SansAppearance appearance = AppearanceProfiles.saved(player);
        var eye=AppearanceProfiles.eyeSettings(player);
        success(source,"Eye of Judgment: "+describeEye(eye));
        success(source, "Sans appearance: " + appearance.presetId() + " | Intensity: "
                + Math.round(appearance.intensity() * 100) + "%");
        success(source, SansAppearance.Channel.ids().stream()
                .map(id -> id + "=" + SansAppearance.hex(appearance.rgb(SansAppearance.Channel.byId(id))))
                .collect(Collectors.joining(" | ")));
        return 1;
    }

    private static int apply(CommandSourceStack source, UnaryOperator<SansAppearance> edit) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        try {
            SansAppearance next = AppearanceProfiles.change(player, edit);
            success(source, "Saved Sans appearance: " + next.presetId()
                    + ". New Sans constructs use this palette; combat is unchanged.");
            return 1;
        } catch (IllegalArgumentException | IllegalStateException invalid) {
            return fail(source, invalid.getMessage());
        }
    }

    private static int applyEye(CommandSourceStack source, UnaryOperator<SansEyeSettings> edit) throws CommandSyntaxException {
        ServerPlayer player=source.getPlayerOrException();
        try {
            SansEyeSettings next=AppearanceProfiles.changeEye(player,edit);
            success(source,"Saved Eye of Judgment: "+describeEye(next)+".");
            return 1;
        } catch(IllegalArgumentException|IllegalStateException invalid){
            return fail(source,invalid.getMessage());
        }
    }

    private static String describeEye(SansEyeSettings eye){
        return eye.mode().id()+" | Side: "+eye.side().id()+" | Pattern: "+eye.pattern().id()
                +" | Secondary: "+SansAppearance.hex(eye.secondaryRgb())+" | Glow: "+eye.glowPermille()/10.0
                +"% | Effects: "+eye.effects();
    }

    private static void success(CommandSourceStack source, String message) {
        source.sendSuccess(() -> Component.literal(message), false);
    }

    private static int fail(CommandSourceStack source, String message) {
        source.sendFailure(Component.literal(message));
        return 0;
    }
}
