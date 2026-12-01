package com.huntersandgates.client.appearance;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.appearance.EquipmentAppearance;
import com.huntersandgates.appearance.NativeEquipmentAppearance;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Native advanced item tooltip integration; never mutates stacks or their native lines. */
@EventBusSubscriber(modid=HuntersGates.ID,bus=EventBusSubscriber.Bus.GAME,value=Dist.CLIENT)
public final class NativeEquipmentTooltipEvents {
    private NativeEquipmentTooltipEvents(){}
    @SubscribeEvent public static void tooltip(ItemTooltipEvent event){
        var mc=Minecraft.getInstance();
        // Null-player search indexing, servers and unrelated tooltip contexts
        // must not receive extra data or a cosmetic overlay.
        if(mc.player==null||event.getEntity()!=mc.player||!event.getFlags().isAdvanced())return;
        var snapshot=NativeEquipmentAppearance.snapshot(event.getItemStack());
        if(snapshot.kind()==EquipmentAppearance.Kind.UNKNOWN
                ||snapshot.rarity()==EquipmentAppearance.Rarity.UNKNOWN)return;
        String label="Native rarity: "+EquipmentAppearance.label(snapshot.rarity());
        if(event.getToolTip().stream().anyMatch(line->line.getString().equals(label)))return;
        event.getToolTip().add(Component.literal(label)
                .withStyle(style->style.withColor(snapshot.rarity().argb()&0xFFFFFF)));
    }
}
