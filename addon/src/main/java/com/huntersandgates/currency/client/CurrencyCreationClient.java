package com.huntersandgates.currency.client;

import com.huntersandgates.currency.NewWorldCurrencyHandoff;
import com.huntersandgates.currency.NewWorldCurrencyHandoff.Choice;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.neoforged.fml.ModList;

/** Native world creation chooses public money once; ordinary saved-world loading stages no choice. */
public final class CurrencyCreationClient {
    private static final Map<CreateWorldScreen, Choice> DRAFTS = new WeakHashMap<>();
    private CurrencyCreationClient() {}
    public static void controls(CreateWorldScreen parent, GridLayout.RowHelper rows) {
        var initial = DRAFTS.getOrDefault(parent, Choice.CREDITS);
        var button = Button.builder(label(initial), value -> {
            var next = DRAFTS.getOrDefault(parent, Choice.CREDITS) == Choice.CREDITS ? Choice.CLASSIC_GOLD : Choice.CREDITS;
            DRAFTS.put(parent, next); value.setMessage(label(next)); value.setTooltip(hint(next));
        }).width(210).build();
        button.setTooltip(hint(initial)); rows.addChild(button);
    }
    private static Component label(Choice choice) {
        return Component.literal(choice == Choice.CLASSIC_GOLD ? "Money: Classic Gold"
                : ModList.get().isLoaded("lightmanscurrency") ? "Money: Credits (bank)" : "Money: Credits");
    }
    private static Tooltip hint(Choice choice) {
        return Tooltip.create(Component.literal(choice == Choice.CLASSIC_GOLD
                ? "Keep the original public Gold wallet and payment rules."
                : "Ordinary people and Hunters use Credits. Private System Gold stays separate."
                        + (ModList.get().isLoaded("lightmanscurrency") ? " Deposit physical money at an ATM before paying from your bank." : "")));
    }
    public static void stage(CreateWorldScreen screen, LevelStorageSource.LevelStorageAccess access) {
        var choice = DRAFTS.getOrDefault(screen, Choice.CREDITS);
        DRAFTS.remove(screen);
        NewWorldCurrencyHandoff.stage(access.getLevelPath(LevelResource.ROOT), Minecraft.getInstance().getGameProfile().getId(), choice);
    }
    public static void cancel(CreateWorldScreen screen) { DRAFTS.remove(screen); NewWorldCurrencyHandoff.cancel(); }
}
