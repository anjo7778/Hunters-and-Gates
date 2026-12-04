package com.huntersandgates.equipment;

import com.huntersandgates.HuntersGates;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Distinct species-specific materials, not replacements for Forgeworks ranked fangs/bones. */
public final class MonsterMaterialContent {
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(Registries.ITEM,HuntersGates.ID);
    public static final DeferredHolder<Item,Item> SLIME_RESIDUE=ITEMS.register("slime_residue",()->new Item(new Item.Properties()));
    public static final DeferredHolder<Item,Item> ORC_WAR_SIGIL=ITEMS.register("orc_war_sigil",()->new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredHolder<Item,Item> YOUNG_DRAGON_SCALE=ITEMS.register("young_dragon_scale",()->new Item(new Item.Properties().rarity(Rarity.RARE)));
    public static void register(IEventBus bus){ITEMS.register(bus);bus.addListener(MonsterMaterialContent::tabs);}
    private static void tabs(BuildCreativeModeTabContentsEvent event){
        if(event.getTabKey().equals(CreativeModeTabs.INGREDIENTS)){
            event.accept(SLIME_RESIDUE.get());event.accept(ORC_WAR_SIGIL.get());event.accept(YOUNG_DRAGON_SCALE.get());
        }
    }
    private MonsterMaterialContent(){}
}
