package com.huntersandgates.food;

import com.huntersandgates.HuntersGates;
import com.mojang.serialization.MapCodec;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemNameBlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Small original staples; identifiers and recipes belong to Hunters & Gates, not optional donors. */
public final class FoodStaples {
    private FoodStaples() {}
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, HuntersGates.ID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, HuntersGates.ID);
    public static final Supplier<CoffeeCrop> COFFEE_CROP = BLOCKS.register("coffee_crop",
            () -> new CoffeeCrop(BlockBehaviour.Properties.ofFullCopy(Blocks.WHEAT)));
    public static final Supplier<Item> COFFEE_BEANS = ITEMS.register("coffee_beans",
            () -> new ItemNameBlockItem(COFFEE_CROP.get(), new Item.Properties()));
    public static final Supplier<Item> COFFEE = ITEMS.register("coffee", () -> new CoffeeDrink(new Item.Properties()
            .stacksTo(16).craftRemainder(Items.GLASS_BOTTLE).food(new FoodProperties.Builder()
                    .nutrition(2).saturationModifier(0.25F).usingConvertsTo(Items.GLASS_BOTTLE).build())));
    public static final Supplier<Item> FRIES = ITEMS.register("fries", () -> new Item(new Item.Properties()
            .food(new FoodProperties.Builder().nutrition(5).saturationModifier(0.6F).build())));

    public static final class CoffeeCrop extends CropBlock {
        public static final MapCodec<CoffeeCrop> CODEC = simpleCodec(CoffeeCrop::new);
        public CoffeeCrop(BlockBehaviour.Properties properties) { super(properties); }
        @Override public MapCodec<? extends CropBlock> codec() { return CODEC; }
        @Override protected ItemLike getBaseSeedId() { return COFFEE_BEANS.get(); }
    }

    private static final class CoffeeDrink extends Item {
        CoffeeDrink(Properties properties) { super(properties); }
        @Override public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.DRINK; }
    }
}
