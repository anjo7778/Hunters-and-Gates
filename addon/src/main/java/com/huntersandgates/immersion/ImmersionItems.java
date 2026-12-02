package com.huntersandgates.immersion;

import com.huntersandgates.HuntersGates;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The card is a physical presentation item; native civic registration is the sole authority. */
public final class ImmersionItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(HuntersGates.ID);
    public static final DeferredItem<HunterLicenseCard> HUNTER_LICENSE = ITEMS.registerItem(
            "hunter_license", HunterLicenseCard::new, new Item.Properties().stacksTo(1));
    private ImmersionItems() {}
}
