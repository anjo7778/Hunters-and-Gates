package com.huntersandgates.equipment;

import com.huntersandgates.HuntersGates;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Native wearable rune armor with matching elemental health-damage protection. */
public final class ArmorContent {
    private static final DeferredRegister<ArmorMaterial> MATERIALS =
        DeferredRegister.create(Registries.ARMOR_MATERIAL, HuntersGates.ID);
    private static final DeferredRegister<Item> ITEMS =
        DeferredRegister.create(Registries.ITEM, HuntersGates.ID);
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> RUNEFROST =
        MATERIALS.register("runefrost", () -> material("runefrost"));
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> RUNEBLAZE =
        MATERIALS.register("runeblaze", () -> material("runeblaze"));
    private static ArmorMaterial material(String id) {
        Map<ArmorItem.Type, Integer> defense = new EnumMap<>(ArmorItem.Type.class);
        defense.put(ArmorItem.Type.HELMET, 2);
        defense.put(ArmorItem.Type.CHESTPLATE, 6);
        defense.put(ArmorItem.Type.LEGGINGS, 5);
        defense.put(ArmorItem.Type.BOOTS, 2);
        defense.put(ArmorItem.Type.BODY, 0);
        return new ArmorMaterial(defense, 18, SoundEvents.ARMOR_EQUIP_IRON,
            () -> Ingredient.of(EquipmentContent.MITHRIL_INGOT.get()),
            List.of(new ArmorMaterial.Layer(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID, id))),
            1.0F, 0.0F);
    }
    private static DeferredHolder<Item, ArmorItem> piece(String id, Holder<ArmorMaterial> material,
                                                         ArmorItem.Type type) {
        return ITEMS.register(id, () -> new ArmorItem(material, type,
            new Item.Properties().durability(type.getDurability(24)).rarity(Rarity.UNCOMMON)));
    }
    public static final DeferredHolder<Item, ArmorItem> FROST_HELMET = piece("runefrost_helmet", RUNEFROST, ArmorItem.Type.HELMET);
    public static final DeferredHolder<Item, ArmorItem> FROST_CHEST = piece("runefrost_chestplate", RUNEFROST, ArmorItem.Type.CHESTPLATE);
    public static final DeferredHolder<Item, ArmorItem> FROST_LEGS = piece("runefrost_leggings", RUNEFROST, ArmorItem.Type.LEGGINGS);
    public static final DeferredHolder<Item, ArmorItem> FROST_BOOTS = piece("runefrost_boots", RUNEFROST, ArmorItem.Type.BOOTS);
    public static final DeferredHolder<Item, ArmorItem> BLAZE_HELMET = piece("runeblaze_helmet", RUNEBLAZE, ArmorItem.Type.HELMET);
    public static final DeferredHolder<Item, ArmorItem> BLAZE_CHEST = piece("runeblaze_chestplate", RUNEBLAZE, ArmorItem.Type.CHESTPLATE);
    public static final DeferredHolder<Item, ArmorItem> BLAZE_LEGS = piece("runeblaze_leggings", RUNEBLAZE, ArmorItem.Type.LEGGINGS);
    public static final DeferredHolder<Item, ArmorItem> BLAZE_BOOTS = piece("runeblaze_boots", RUNEBLAZE, ArmorItem.Type.BOOTS);
    public static List<ArmorItem> frostSet() {
        return List.of(FROST_HELMET.get(), FROST_CHEST.get(), FROST_LEGS.get(), FROST_BOOTS.get());
    }
    public static List<ArmorItem> blazeSet() {
        return List.of(BLAZE_HELMET.get(), BLAZE_CHEST.get(), BLAZE_LEGS.get(), BLAZE_BOOTS.get());
    }
    public static void register(IEventBus bus) {
        MATERIALS.register(bus);
        ITEMS.register(bus);
        bus.addListener(ArmorContent::creativeTabs);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(RuneArmorProtection.class);
    }
    private static void creativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(CreativeModeTabs.COMBAT)) {
            frostSet().forEach(event::accept);
            blazeSet().forEach(event::accept);
        }
    }
    private ArmorContent() {}
}
