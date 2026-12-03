package com.huntersandgates.society.commerce;

import com.huntersandgates.society.network.ItemMetadata;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/** Project only bounded native tooltip information. Never run arbitrary stack tooltip hooks. */
final class PublicItemMetadata {
    private PublicItemMetadata(){}
    static ItemMetadata from(ItemStack stack,HolderLookup.Provider registries){
        if(stack.has(DataComponents.HIDE_TOOLTIP))return ItemMetadata.UNAVAILABLE;
        try{
            var rarity=ItemMetadata.Rarity.valueOf(stack.getRarity().name());
            boolean[] limited={false};
            var context=Item.TooltipContext.of(registries);
            var applied=enchantmentLines(stack.getOrDefault(DataComponents.ENCHANTMENTS,ItemEnchantments.EMPTY),context,limited);
            var stored=stack.has(DataComponents.HIDE_ADDITIONAL_TOOLTIP)?List.<String>of():
                    enchantmentLines(stack.getOrDefault(DataComponents.STORED_ENCHANTMENTS,ItemEnchantments.EMPTY),context,limited);
            var modifiers=new ArrayList<ItemMetadata.Modifier>();
            var actual=stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS,ItemAttributeModifiers.EMPTY);
            if(actual.showInTooltip()){
                for(var entry:actual.modifiers()){
                    if(modifiers.size()>=ItemMetadata.MAX_MODIFIERS){limited[0]=true;break;}
                    var key=entry.attribute().unwrapKey();
                    if(key.isEmpty()){limited[0]=true;continue;}
                    try{
                        modifiers.add(new ItemMetadata.Modifier(key.get().location().toString(),entry.slot().name(),
                                ItemMetadata.Operation.valueOf(entry.modifier().operation().name()),entry.modifier().amount()));
                    }catch(IllegalArgumentException invalid){limited[0]=true;}
                }
            }
            return new ItemMetadata(rarity,applied,stored,modifiers,limited[0]);
        }catch(RuntimeException invalid){return ItemMetadata.UNAVAILABLE;}
    }
    private static List<String> enchantmentLines(ItemEnchantments enchantments,Item.TooltipContext context,boolean[] limited){
        var result=new ArrayList<String>();
        // The native component itself honors its showInTooltip flag.
        // Preserve its actual visible text, without styles or arbitrary item NBT.
        enchantments.addToTooltip(context,component->{
            if(result.size()>=ItemMetadata.MAX_ENCHANTMENTS){limited[0]=true;return;}
            String line=component.getString();
            if(line.isBlank()||line.length()>ItemMetadata.MAX_LINE||line.codePoints().anyMatch(c->Character.isISOControl(c)||c==0xa7)){
                limited[0]=true;return;
            }
            result.add(line);
        },TooltipFlag.NORMAL);
        return List.copyOf(result);
    }
}
