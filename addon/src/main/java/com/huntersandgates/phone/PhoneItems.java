package com.huntersandgates.phone;

import com.huntersandgates.HuntersGates;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredRegister;

/** New item only; no native license, account, or System ownership is granted. */
public final class PhoneItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, HuntersGates.ID);
    public static final Supplier<Item> SMARTPHONE = ITEMS.register("smartphone",
            () -> new SmartphoneItem(new Item.Properties().stacksTo(1)));
    private PhoneItems() {}
}
