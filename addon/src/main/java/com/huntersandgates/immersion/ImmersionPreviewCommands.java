package com.huntersandgates.immersion;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.country.CountryServer;
import java.util.ArrayList;
import java.util.Locale;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Creative-owner-only wardrobe previews; no survival source of equipment or NPC gear mutation. */
@EventBusSubscriber(modid = HuntersGates.ID)
public final class ImmersionPreviewCommands {
    private ImmersionPreviewCommands() {}
    @SubscribeEvent public static void register(RegisterCommandsEvent event) {
        var uniform = Commands.literal("uniform");
        for (var outfit : ProfessionUniforms.Outfit.values())
            uniform.then(Commands.literal(outfit.name().toLowerCase(Locale.ROOT))
                    .executes(context -> give(context.getSource().getPlayerOrException(), outfit)));
        event.getDispatcher().register(Commands.literal("hunterimmersion")
                .requires(source -> source.getEntity() instanceof ServerPlayer player
                        && player.isCreative() && CountryServer.canEdit(player))
                .then(uniform));
    }

    private static int give(ServerPlayer player, ProfessionUniforms.Outfit outfit) {
        if (!player.isCreative() || !CountryServer.canEdit(player) || !player.isAlive() || player.isRemoved()) return 0;
        var inventory = player.getInventory();
        var pieces = ProfessionUniforms.preview(outfit);
        var slots = new ArrayList<Integer>();
        for (int i = 0; i < inventory.items.size() && slots.size() < pieces.size(); i++)
            if (inventory.getItem(i).isEmpty()) slots.add(i);
        if (slots.size() != pieces.size()) {
            player.displayClientMessage(Component.literal("Free " + pieces.size() + " inventory slots for the uniform preview."), false);
            return 0;
        }
        for (int i = 0; i < pieces.size(); i++) inventory.setItem(slots.get(i), pieces.get(i));
        inventory.setChanged();
        player.displayClientMessage(Component.literal(outfit.label + " wearable prototype collected. No NPC equipment changed."), false);
        return 1;
    }
}
