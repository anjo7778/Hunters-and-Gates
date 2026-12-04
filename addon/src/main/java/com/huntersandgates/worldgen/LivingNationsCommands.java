package com.huntersandgates.worldgen;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.country.CountryServer;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Experimental metadata-only access. No command changes physical worldgen. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class LivingNationsCommands {
    private LivingNationsCommands() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        var root = Commands.literal("livingnations")
                .requires(source -> source.getEntity() instanceof ServerPlayer)
                .executes(ctx -> status(ctx.getSource()));
        root.then(Commands.literal("status").executes(ctx -> status(ctx.getSource())));
        root.then(Commands.literal("here").executes(ctx -> here(ctx.getSource())));
        root.then(Commands.literal("enable_metadata")
                .requires(source -> source.getEntity() instanceof ServerPlayer p && CountryServer.canEdit(p))
                .then(Commands.argument("provinces", IntegerArgumentType.integer(2, 4))
                        .executes(ctx -> enable(ctx.getSource(),
                                IntegerArgumentType.getInteger(ctx, "provinces")))));
        event.getDispatcher().register(root);
    }

    private static int status(CommandSourceStack source) {
        try {
            var view = LivingNationsMetadataService.view(source.getServer().overworld());
            if (view.checkpoint().isEmpty())
                return message(source, "Living Nations metadata is disabled. Existing geography is unchanged.");
            var checkpoint = view.checkpoint().orElseThrow();
            return message(source, "Living Nations metadata: " + view.countries().size() + " countries, "
                    + checkpoint.provinces().size() + " provinces. Expanded physical cities are disabled.");
        } catch (IllegalArgumentException | IllegalStateException rejected) {
            return failure(source, rejected.getMessage());
        }
    }

    private static int enable(CommandSourceStack source, int count) {
        try {
            if (!(source.getEntity() instanceof ServerPlayer player))
                return failure(source, "A world owner must explicitly enable the overlay.");
            var checkpoint = LivingNationsMetadataService.enable(player, count);
            return message(source, "Living Nations metadata enabled: " + checkpoint.provinces().size()
                    + " provinces. No cities, terrain or routes were changed.");
        } catch (IllegalArgumentException | IllegalStateException rejected) {
            return failure(source, rejected.getMessage());
        }
    }

    private static int here(CommandSourceStack source) {
        try {
            if (!(source.getEntity() instanceof ServerPlayer player)
                    || !Level.OVERWORLD.equals(player.level().dimension()))
                return failure(source, "Province locations are available in the overworld only.");
            var view = LivingNationsMetadataService.view(source.getServer().overworld());
            if (view.checkpoint().isEmpty())
                return failure(source, "Living Nations metadata is disabled.");
            var province = view.checkpoint().orElseThrow().provinces().stream()
                    .filter(p -> p.bounds().contains(player.getX(), player.getZ())).findFirst();
            if (province.isEmpty()) return message(source, "Outside the planned national territories.");
            var p = province.orElseThrow();
            var country = view.countries().stream().filter(c -> c.id() == p.countryId()).findFirst().orElseThrow();
            var city = country.cities().stream().filter(c ->
                    Math.abs(player.getX() - c.x()) <= c.radius()
                    && Math.abs(player.getZ() - c.z()) <= c.radius()).findFirst();
            return message(source, country.name() + " / Province " + (p.id() + 1)
                    + city.map(c -> " / " + c.name() + " (planned footprint)").orElse(""));
        } catch (IllegalArgumentException | IllegalStateException rejected) {
            return failure(source, rejected.getMessage());
        }
    }

    private static int message(CommandSourceStack source, String message) {
        source.sendSuccess(() -> Component.literal(message), false);
        return 1;
    }
    private static int failure(CommandSourceStack source, String message) {
        source.sendFailure(Component.literal(message == null ? "Living Nations request rejected." : message));
        return 0;
    }
}
