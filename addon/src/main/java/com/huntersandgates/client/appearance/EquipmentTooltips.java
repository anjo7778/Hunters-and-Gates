package com.huntersandgates.client.appearance;

import com.huntersandgates.appearance.EquipmentAppearance;
import java.util.List;
import net.minecraft.network.chat.Component;

/** Only format metadata already supplied and disclosed by the equipment provider. */
public final class EquipmentTooltips {
    private EquipmentTooltips(){}
    public static List<Component> lines(EquipmentAppearance appearance){
        if(appearance==null||appearance.kind()==EquipmentAppearance.Kind.UNKNOWN)return List.of();
        return appearance.lines().stream().map(line->
                (Component)Component.literal(line.text()).withStyle(style->style.withColor(line.argb()&0xFFFFFF))).toList();
    }
    /** The caller chooses the actual item's tooltip; no automatic item classification. */
    public static void append(List<Component> tooltip,EquipmentAppearance appearance){
        tooltip.addAll(lines(appearance));
    }
}
