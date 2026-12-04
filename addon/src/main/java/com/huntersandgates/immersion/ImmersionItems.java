package com.huntersandgates.immersion;

import com.huntersandgates.HuntersGates;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The card is a physical presentation item; native civic registration is the sole authority. */
@EventBusSubscriber(modid = HuntersGates.ID, bus = EventBusSubscriber.Bus.MOD)
public final class ImmersionItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(HuntersGates.ID);
    // One stable registered item; both issuance routes inspect the same native civic identity.
    public static final java.util.function.Supplier<Item> HUNTER_LICENSE =
            com.huntersandgates.phone.PhoneItems.HUNTER_LICENSE;
    public static final DeferredItem<GateScannerItem> GATE_SCANNER = ITEMS.registerItem(
            "gate_scanner", GateScannerItem::new, new Item.Properties().stacksTo(1));

    // Advanced calibration is a distinct development item; no survival source or era assumption.
    public static final DeferredItem<GateScannerItem> ADVANCED_GATE_SCANNER = ITEMS.registerItem(
            "advanced_gate_scanner", properties -> new GateScannerItem(properties,true),
            new Item.Properties().stacksTo(1));

    // No recipe, loot, creative tab or survival distribution until rare-item balance is approved.
    public static final DeferredItem<Item> SLUMBER_ELIXIR = ITEMS.registerSimpleItem(
            "slumber_elixir", new Item.Properties().stacksTo(1));

    private ImmersionItems() {}

    @SubscribeEvent
    public static void creativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(CreativeModeTabs.TOOLS_AND_UTILITIES)) {
            event.accept(GATE_SCANNER.get());
            event.accept(ADVANCED_GATE_SCANNER.get());
        }
    }
}
