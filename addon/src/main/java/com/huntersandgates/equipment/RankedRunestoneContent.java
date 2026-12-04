package com.huntersandgates.equipment;

import com.huntersandgates.HuntersGates;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Fixed reviewed rank variants; no arbitrary NBT-defined effects or extra inventory. */
public final class RankedRunestoneContent {
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(Registries.ITEM,HuntersGates.ID);
    private static final Map<EquipmentRunestones.Rune,DeferredHolder<Item,Item>> REGISTRY=new EnumMap<>(EquipmentRunestones.Rune.class);
    static{
        for(var rune:EquipmentRunestones.Rune.values())if(!rune.legacyItem()){
            var rarity=rune.grade().ordinal()>=EquipmentPriceRules.Grade.A.ordinal()?Rarity.EPIC:Rarity.RARE;
            REGISTRY.put(rune,ITEMS.register(rune.id()+"_runestone",()->new Item(new Item.Properties().rarity(rarity))));
        }
    }
    static Item item(EquipmentRunestones.Rune rune){return REGISTRY.get(rune).get();}
    public static void register(IEventBus bus){ITEMS.register(bus);bus.addListener(RankedRunestoneContent::tabs);}
    private static void tabs(BuildCreativeModeTabContentsEvent event){
        if(event.getTabKey().equals(CreativeModeTabs.INGREDIENTS))
            REGISTRY.forEach((rune,item)->{if(rune.ordinary())event.accept(item.get());});
    }
    private RankedRunestoneContent(){}
}
