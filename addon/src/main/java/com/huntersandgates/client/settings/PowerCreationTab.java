package com.huntersandgates.client.settings;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.tabs.GridLayoutTab;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.network.chat.Component;

/** The fourth native creation tab opens the same editor with a local creation draft. */
public final class PowerCreationTab extends GridLayoutTab {
    public PowerCreationTab(CreateWorldScreen parent) {
        super(Component.literal("Hunters & Gates"));
        var rows = layout.rowSpacing(8).createRowHelper(1);
        var font = Minecraft.getInstance().font;
        rows.addChild(new StringWidget(Component.literal("Hunters awaken a native class and a separate rank."), font));
        if(com.huntersandgates.release.Alpha1Profile.reducedRuntime())
            rows.addChild(new StringWidget(Component.literal(com.huntersandgates.release.Alpha1Profile.monarchsDevelopment()
                    ?"Age of Monarchs development world: seed 9 · Normal Overworld"
                    :"Awakening world setup: seed 9 · Normal Overworld"),font));
        rows.addChild(Button.builder(Component.literal(PowerSettingsClient.ENTRY_LABEL),
                button -> PowerSettingsClient.openCreation(parent)).width(210).build());
        rows.addChild(new StringWidget(Component.literal("Tank, Fighter, Mage, Assassin, Ranger and Healer"), font));
        if (SocietyCreationClient.available())
            rows.addChild(Button.builder(Component.literal("Original society test settings"),
                    button -> SocietyCreationClient.open(parent)).width(210).build());
        else rows.addChild(new StringWidget(Component.literal("Applied before the first hunters are enrolled."), font));
        com.huntersandgates.food.client.FoodCreationClient.controls(parent, rows);
        com.huntersandgates.currency.client.CurrencyCreationClient.controls(parent, rows);
    }
}
