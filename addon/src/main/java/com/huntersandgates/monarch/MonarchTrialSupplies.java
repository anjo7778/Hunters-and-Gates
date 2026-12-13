package com.huntersandgates.monarch;

import com.huntersandgates.food.compat.NativeFoodCatalog;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;

/** Existing vanilla staples and plain drinkable healing only. No evaluation
 * of modded consumables, named or custom-effect stacks, or unknown contents. */
public final class MonarchTrialSupplies {
    private MonarchTrialSupplies() {}
    public static boolean staple(ItemStack stack) {
        return !stack.isEmpty() && (stack.is(Items.BREAD)||stack.is(Items.COOKED_BEEF)||stack.is(Items.COOKED_PORKCHOP)
                ||stack.is(Items.COOKED_CHICKEN)||stack.is(Items.COOKED_MUTTON)||stack.is(Items.COOKED_RABBIT)
                ||stack.is(Items.COOKED_COD)||stack.is(Items.COOKED_SALMON)||stack.is(Items.BAKED_POTATO)
                ||stack.is(Items.GOLDEN_CARROT)||stack.is(Items.CARROT)||stack.is(Items.APPLE))
                && NativeFoodCatalog.acceptsCommodity(stack) && NativeFoodCatalog.safeToEat(stack);
    }
    public static boolean medicine(ItemStack stack) {
        return stack.is(Items.POTION) && stack.getCount()==1 &&
                (ItemStack.isSameItemSameComponents(stack,PotionContents.createItemStack(Items.POTION,Potions.HEALING))
                ||ItemStack.isSameItemSameComponents(stack,PotionContents.createItemStack(Items.POTION,Potions.STRONG_HEALING)));
    }
}
