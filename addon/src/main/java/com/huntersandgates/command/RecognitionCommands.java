package com.huntersandgates.command;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.recognition.PublicRecognitionService;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Registered only when native Hunter Society is available. */
public final class RecognitionCommands {
    private RecognitionCommands() {}

    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("hunterrecognition")
                .executes(context -> status(context.getSource()))
                .then(Commands.literal("status").executes(context -> status(context.getSource())))
                .then(Commands.literal("enable").requires(RecognitionCommands::canEdit)
                        .executes(context -> configure(context.getSource(), true)))
                .then(Commands.literal("disable").requires(RecognitionCommands::canEdit)
                        .executes(context -> configure(context.getSource(), false))));
    }

    private static boolean canEdit(CommandSourceStack source) {
        return source.getEntity() instanceof ServerPlayer player && CountryServer.canEdit(player);
    }

    private static int status(CommandSourceStack source) throws CommandSyntaxException {
        var player = source.getPlayerOrException();
        var state = SocietyServices.state(player.getServer());
        if (state == null) {
            source.sendFailure(Component.translatable("message.huntersgates.recognition.unavailable"));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable(state.life().publicRecognitionEnabled()
                ? "message.huntersgates.recognition.enabled" : "message.huntersgates.recognition.disabled"), false);
        return 1;
    }

    private static int configure(CommandSourceStack source, boolean enabled) throws CommandSyntaxException {
        try {
            if (PublicRecognitionService.configure(source.getPlayerOrException(), enabled)) return status(source);
            source.sendFailure(Component.translatable("message.huntersgates.recognition.owner_only"));
        } catch (IllegalStateException invalid) {
            source.sendFailure(Component.literal(invalid.getMessage()));
        }
        return 0;
    }
}
