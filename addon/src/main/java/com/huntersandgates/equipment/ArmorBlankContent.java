package com.huntersandgates.equipment;

import com.huntersandgates.HuntersGates;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Complete shaped armor blanks, processed by native Forgeworks recipes. */
public final class ArmorBlankContent {
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(Registries.ITEM,HuntersGates.ID);
    private static final List<DeferredHolder<Item,Item>> BLANKS=registerBlanks();
    private static List<DeferredHolder<Item,Item>> registerBlanks(){
        var result=new ArrayList<DeferredHolder<Item,Item>>();
        for(String metal:List.of("mithril","adamantite","orichalcum"))
            for(String slot:List.of("helmet","chestplate","leggings","boots"))
                result.add(ITEMS.register(metal+"_"+slot+"_blank",()->new Item(new Item.Properties().rarity(Rarity.UNCOMMON))));
        for(String component:List.of("argentite_sword_blade","argentite_dagger_blade","voidsteel_saber_blade","voidsteel_saber_tempered_blade","primordium_greatblade_blade","primordium_greatblade_tempered_blade","orichalcum_runeblade_core","aetherium_blade_focus","aetherium_blade_core","abyssium_reaver_focus","abyssium_reaver_core","astralite_edge_focus","astralite_edge_core","runefrost_lining","runeblaze_lining","adamantite_guardian_lining","orichalcum_arcanist_lining","resonant_a_core","dragon_scale_matrix"))
            result.add(ITEMS.register(component,()->new Item(new Item.Properties().rarity(Rarity.UNCOMMON))));
        return List.copyOf(result);
    }
    public static void register(IEventBus bus){ITEMS.register(bus);bus.addListener(ArmorBlankContent::tabs);}
    private static void tabs(BuildCreativeModeTabContentsEvent event){
        if(ModList.get().isLoaded("slrforge")&&event.getTabKey().equals(CreativeModeTabs.INGREDIENTS))
            BLANKS.forEach(blank->event.accept(blank.get()));
    }
    private ArmorBlankContent(){}
}
