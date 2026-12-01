package com.huntersandgates.appearance;

import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;

/**
 * Read only the actual native item stack. The engine's rarity is a display
 * property, not the SLR hunter rank or a gameplay power tier. No guesses from
 * names, textures, enchantments, lore, custom data, or item registry paths.
 */
public final class NativeEquipmentAppearance {
    private NativeEquipmentAppearance(){}
    public static EquipmentAppearance snapshot(ItemStack stack){
        if(stack==null||stack.isEmpty())return unknown();
        var item=stack.getItem();
        var kind=item instanceof ArmorItem?EquipmentAppearance.Kind.ARMOR:
                item instanceof SwordItem||item instanceof BowItem
                ||item instanceof CrossbowItem||item instanceof TridentItem?
                        EquipmentAppearance.Kind.WEAPON:EquipmentAppearance.Kind.UNKNOWN;
        if(kind==EquipmentAppearance.Kind.UNKNOWN)return unknown();
        var rarity=switch(stack.getRarity()){
            case COMMON -> EquipmentAppearance.Rarity.COMMON;
            case UNCOMMON -> EquipmentAppearance.Rarity.UNCOMMON;
            case RARE -> EquipmentAppearance.Rarity.RARE;
            case EPIC -> EquipmentAppearance.Rarity.EPIC;
            default -> EquipmentAppearance.Rarity.UNKNOWN;
        };
        return new EquipmentAppearance(kind,rarity,EquipmentAppearance.Material.UNKNOWN,
                EquipmentAppearance.Element.UNKNOWN);
    }
    private static EquipmentAppearance unknown(){
        return EquipmentAppearance.of(null,null,null,null);
    }
}
