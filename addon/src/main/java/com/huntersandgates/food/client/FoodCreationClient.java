package com.huntersandgates.food.client;

import com.huntersandgates.food.FoodSettings;
import com.huntersandgates.food.NewWorldFoodHandoff;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.LevelStorageSource;

/** The existing creation tab owns an exact-world food draft. */
public final class FoodCreationClient {
    private static final Map<CreateWorldScreen,FoodSettings> DRAFTS=new WeakHashMap<>();
    private FoodCreationClient() {}
    public static void controls(CreateWorldScreen parent,GridLayout.RowHelper rows) {
        var initial=DRAFTS.getOrDefault(parent,FoodSettings.defaults());
        rows.addChild(new StringWidget(Component.literal("Food and daily life"),Minecraft.getInstance().font));
        rows.addChild(Button.builder(label(initial),button->{
            var value=DRAFTS.getOrDefault(parent,FoodSettings.defaults());
            value=new FoodSettings(!value.enabled(),value.hunger()); DRAFTS.put(parent,value);
            button.setMessage(label(value));
        }).width(210).build());
        rows.addChild(Button.builder(hunger(initial),button->{
            var value=DRAFTS.getOrDefault(parent,FoodSettings.defaults());
            value=new FoodSettings(value.enabled(),FoodSettings.Hunger.values()[(value.hunger().ordinal()+1)%4]);
            DRAFTS.put(parent,value);button.setMessage(hunger(value));
        }).width(210).build());
    }
    private static Component label(FoodSettings settings) { return Component.literal("Food economy: "+(settings.enabled()?"Enabled":"Disabled")); }
    private static Component hunger(FoodSettings settings) { return Component.literal("Hunger: "+settings.hunger().label()); }
    public static void stage(CreateWorldScreen screen,LevelStorageSource.LevelStorageAccess access) {
        var draft=DRAFTS.remove(screen);
        if(draft!=null) NewWorldFoodHandoff.stage(access.getLevelPath(LevelResource.ROOT),Minecraft.getInstance().getGameProfile().getId(),draft);
    }
    public static void cancel(CreateWorldScreen screen) { DRAFTS.remove(screen);NewWorldFoodHandoff.cancel(); }
}
