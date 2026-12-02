package com.huntersandgates.equipment;

import com.huntersandgates.HuntersGates;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** First experimental material family. No worldgen, rewards, wallets or power ownership. */
public final class EquipmentContent {
    private static final DeferredRegister<Block> BLOCKS =
        DeferredRegister.create(Registries.BLOCK, HuntersGates.ID);
    private static final DeferredRegister<Item> ITEMS =
        DeferredRegister.create(Registries.ITEM, HuntersGates.ID);

    public static final DeferredHolder<Block, Block> ARGENTITE_ORE = BLOCKS.register(
        "argentite_ore", () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_IRON_ORE)));
    public static final DeferredHolder<Item, BlockItem> ARGENTITE_ORE_ITEM = ITEMS.register(
        "argentite_ore", () -> new BlockItem(ARGENTITE_ORE.get(), new Item.Properties()));
    public static final DeferredHolder<Item, Item> RAW_ARGENTITE = ITEMS.register(
        "raw_argentite", () -> new Item(new Item.Properties()));
    public static final DeferredHolder<Item, Item> ARGENTITE_INGOT = ITEMS.register(
        "argentite_ingot", () -> new Item(new Item.Properties()));
    public static final DeferredHolder<Item, Item> RESONANCE_CRYSTAL = ITEMS.register(
        "resonance_crystal", () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    private static final Tier ARGENTITE_TIER = new Tier() {
        @Override public TagKey<Block> getIncorrectBlocksForDrops() { return BlockTags.INCORRECT_FOR_IRON_TOOL; }
        @Override public int getUses() { return 320; }
        @Override public float getSpeed() { return 6.0F; }
        @Override public float getAttackDamageBonus() { return 2.0F; }
        @Override public int getEnchantmentValue() { return 16; }
        @Override public Ingredient getRepairIngredient() { return Ingredient.of(ARGENTITE_INGOT.get()); }
    };
    public static final DeferredHolder<Item, SwordItem> ARGENTITE_SWORD = ITEMS.register(
        "argentite_sword", () -> new SwordItem(ARGENTITE_TIER,
            new Item.Properties().attributes(SwordItem.createAttributes(ARGENTITE_TIER, 3, -2.4F))));

    public static final DeferredHolder<Item, SwordItem> ARGENTITE_DAGGER = ITEMS.register(
        "argentite_dagger", () -> new SwordItem(ARGENTITE_TIER,
            new Item.Properties().attributes(SwordItem.createAttributes(ARGENTITE_TIER, 1, -1.8F))));

    public static final DeferredHolder<Block, Block> MITHRIL_ORE = BLOCKS.register(
        "mithril_ore", () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_DIAMOND_ORE)));
    public static final DeferredHolder<Item, BlockItem> MITHRIL_ORE_ITEM = ITEMS.register(
        "mithril_ore", () -> new BlockItem(MITHRIL_ORE.get(), new Item.Properties()));
    public static final DeferredHolder<Item, Item> RAW_MITHRIL = ITEMS.register(
        "raw_mithril", () -> new Item(new Item.Properties()));
    public static final DeferredHolder<Item, Item> MITHRIL_INGOT = ITEMS.register(
        "mithril_ingot", () -> new Item(new Item.Properties()));
    public static final DeferredHolder<Item, Item> FLAME_CRYSTAL = ITEMS.register(
        "flame_crystal", () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredHolder<Item, Item> FROST_CRYSTAL = ITEMS.register(
        "frost_crystal", () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredHolder<Item, Item> CORRUPTED_CRYSTAL = ITEMS.register(
        "corrupted_crystal", () -> new Item(new Item.Properties().rarity(Rarity.RARE)));
    public static final DeferredHolder<Item, Item> PRECISION_RUNESTONE = ITEMS.register(
        "precision_runestone", () -> new Item(new Item.Properties().rarity(Rarity.RARE)));
    public static final DeferredHolder<Item, Item> PROTECTION_RUNESTONE = ITEMS.register(
        "protection_runestone", () -> new Item(new Item.Properties().rarity(Rarity.RARE)));
    public static final DeferredHolder<Item, Item> SWIFTNESS_RUNESTONE = ITEMS.register(
        "swiftness_runestone", () -> new Item(new Item.Properties().rarity(Rarity.RARE)));
    private static final Tier MITHRIL_TIER = new Tier() {
        @Override public TagKey<Block> getIncorrectBlocksForDrops() { return BlockTags.INCORRECT_FOR_DIAMOND_TOOL; }
        @Override public int getUses() { return 720; }
        @Override public float getSpeed() { return 8.0F; }
        @Override public float getAttackDamageBonus() { return 3.0F; }
        @Override public int getEnchantmentValue() { return 18; }
        @Override public Ingredient getRepairIngredient() { return Ingredient.of(MITHRIL_INGOT.get()); }
    };
    public static final DeferredHolder<Item, SwordItem> MITHRIL_SWORD = ITEMS.register(
        "mithril_sword", () -> new SwordItem(MITHRIL_TIER,
            new Item.Properties().attributes(SwordItem.createAttributes(MITHRIL_TIER, 3, -2.2F))));

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        RankedRunestoneContent.register(bus);
        bus.addListener(EquipmentContent::creativeTabs);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(EquipmentReinforcement.class);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(EquipmentRunestones.class);
    }

    private static void creativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(CreativeModeTabs.NATURAL_BLOCKS)) {
            event.accept(ARGENTITE_ORE_ITEM.get());
            event.accept(MITHRIL_ORE_ITEM.get());
        }
        if (event.getTabKey().equals(CreativeModeTabs.INGREDIENTS)) {
            event.accept(RAW_ARGENTITE.get());
            event.accept(ARGENTITE_INGOT.get());
            event.accept(RESONANCE_CRYSTAL.get());
            event.accept(RAW_MITHRIL.get());
            event.accept(MITHRIL_INGOT.get());
            event.accept(FLAME_CRYSTAL.get());
            event.accept(FROST_CRYSTAL.get());
            event.accept(CORRUPTED_CRYSTAL.get());
            event.accept(PRECISION_RUNESTONE.get());
            event.accept(PROTECTION_RUNESTONE.get());
            event.accept(SWIFTNESS_RUNESTONE.get());
        }
        if (event.getTabKey().equals(CreativeModeTabs.COMBAT)) {
            event.accept(ARGENTITE_SWORD.get());
            event.accept(ARGENTITE_DAGGER.get());
            event.accept(MITHRIL_SWORD.get());
        }
    }

    private EquipmentContent() {}
}
