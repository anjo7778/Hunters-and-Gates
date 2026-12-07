package com.huntersandgates.equipment;

import com.huntersandgates.HuntersGates;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Ordinary finite-charge artifact prototypes; no unique ownership or borrowed awakening. */
public final class ArtifactContent {
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(Registries.ITEM,HuntersGates.ID);
    public static final DeferredHolder<Item,GuardianPendantItem> GUARDIAN_PENDANT=ITEMS.register("guardian_pendant",
        ()->new GuardianPendantItem(new Item.Properties().durability(GuardianPendantItem.CHARGES).rarity(Rarity.RARE)));
    public static final DeferredHolder<Item,RegenerationRingItem> REGENERATION_RING=ITEMS.register("regeneration_ring",
        ()->new RegenerationRingItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
    public static final DeferredHolder<Item,PhantomCloakItem> PHANTOM_CLOAK=ITEMS.register("phantom_cloak",
        ()->new PhantomCloakItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
    public static final DeferredHolder<Item,ManaHeartItem> MANA_HEART=ITEMS.register("mana_heart",
        ()->new ManaHeartItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
    public static final DeferredHolder<Item,AegisFrameItem> AEGIS_FRAME=ITEMS.register("aegis_frame",
        ()->new AegisFrameItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
    public static final DeferredHolder<Item,Item> AEGIS_CORE=ITEMS.register("aegis_core",
        ()->new Item(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
    public static final DeferredHolder<Item,AuthorityFragmentItem> AUTHORITY_FRAGMENT=ITEMS.register("authority_fragment",
        ()->new AuthorityFragmentItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
    public static final DeferredHolder<Item,EternalAegisItem> ETERNAL_AEGIS=ITEMS.register("eternal_aegis",
        ()->new EternalAegisItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
    public static void register(IEventBus bus){ITEMS.register(bus);CatalogArtifactContent.register(bus);bus.addListener(ArtifactContent::tabs);}
    private static void tabs(BuildCreativeModeTabContentsEvent event){
        if(event.getTabKey().equals(CreativeModeTabs.COMBAT)){
            event.accept(GUARDIAN_PENDANT.get());event.accept(REGENERATION_RING.get());event.accept(PHANTOM_CLOAK.get());event.accept(MANA_HEART.get());
            event.accept(AEGIS_FRAME.get()); // The world-unique active relic has no creative entry.
        }
    }
    private ArtifactContent(){}
}
