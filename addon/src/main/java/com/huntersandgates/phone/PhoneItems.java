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
    public static final Supplier<Item> HUNTER_LICENSE=ITEMS.register("hunter_license",
            ()->new CredentialItem(new Item.Properties().stacksTo(1),PhoneCredentials.Kind.HUNTER_LICENSE));
    public static final Supplier<Item> PASSPORT=ITEMS.register("passport",
            ()->new CredentialItem(new Item.Properties().stacksTo(1),PhoneCredentials.Kind.PASSPORT));
    public static final Supplier<Item> BANK_CARD=ITEMS.register("bank_card",
            ()->new CredentialItem(new Item.Properties().stacksTo(1),PhoneCredentials.Kind.BANK_CARD));
    public static final Supplier<Item> VEHICLE_KEY=ITEMS.register("vehicle_key",
            ()->new CredentialItem(new Item.Properties().stacksTo(1),PhoneCredentials.Kind.VEHICLE_KEY));
    static Item credential(PhoneCredentials.Kind kind){
        return switch(kind){
            case HUNTER_LICENSE->HUNTER_LICENSE.get();case PASSPORT->PASSPORT.get();
            case BANK_CARD->BANK_CARD.get();case VEHICLE_KEY->VEHICLE_KEY.get();
            case PROPERTY_KEYCARD->throw new IllegalArgumentException("Existing native property keycard");
        };
    }
    public static final Supplier<Item> SMARTWATCH=ITEMS.register("smartwatch",
            ()->new PhoneDeviceItem(new Item.Properties().stacksTo(1),PhoneDeviceItem.Kind.WATCH));
    public static final Supplier<Item> HUNTER_SCANNER=ITEMS.register("hunter_scanner",
            ()->new PhoneDeviceItem(new Item.Properties().stacksTo(1),PhoneDeviceItem.Kind.HUNTER_SCANNER));
    public static final Supplier<Item> GATE_DETECTOR=ITEMS.register("gate_detector",
            ()->new PhoneDeviceItem(new Item.Properties().stacksTo(1),PhoneDeviceItem.Kind.GATE_DETECTOR));
    private PhoneItems() {}
}
