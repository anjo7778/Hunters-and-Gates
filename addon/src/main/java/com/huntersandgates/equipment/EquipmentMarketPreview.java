package com.huntersandgates.equipment;

import com.huntersandgates.society.commerce.MarketListingDetails;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/** One bounded, read-only projection of the exact original; no appraisal or ownership change. */
public final class EquipmentMarketPreview {
    public static List<String> details(ItemStack stack) {
        if(stack==null||stack.isEmpty())return List.of("Original equipment details unavailable");
        var lines=new ArrayList<String>(3);
        try{
            lines.add(MarketListingDetails.classification(EquipmentMarketValue.profile(stack).orElse(null)));
        }catch(RuntimeException unavailable){lines.add("Original equipment classification unavailable");}
        if(stack.isDamageableItem())lines.add(MarketListingDetails.durability(stack.getMaxDamage(),stack.getDamageValue()));
        try{
            var profile=GearProfiles.find(stack).orElse(null);
            var enchantments=EnchantmentHelper.getEnchantmentsForCrafting(stack);
            String ench="Enchantments: "+enchantments.entrySet().size();
            if(profile!=null&&profile.reinforceable()){
                int level=EquipmentReinforcement.level(stack),stage=EquipmentReinforcement.evolution(stack);
                var sockets=EquipmentRunestones.socket(stack);
                String runes=sockets.valid()?(sockets.runes().isEmpty()?"none":
                    String.join(", ",sockets.runes().stream().map(EquipmentRunestones.Rune::id).toList())):"invalid";
                String details="Reinforcement: "+(level<0?"invalid":"+"+level)+" · Evolution: "+(stage<0?"invalid":stage)
                    +" · Runes: "+runes+" · "+ench;
                lines.add(details.length()>256?details.substring(0,253)+"...":details);
            }else if(!enchantments.entrySet().isEmpty())lines.add(ench);
        }catch(RuntimeException unavailable){lines.add("Original enhancement details unavailable");}
        return List.copyOf(lines);
    }
    private EquipmentMarketPreview(){}
}
