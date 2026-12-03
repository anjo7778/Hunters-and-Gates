package com.huntersandgates.food.compat;

import com.huntersandgates.food.FoodStaples;
import com.huntersandgates.food.economy.FoodCatalog;
import com.huntersandgates.food.economy.FoodEconomy;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/** A dedicated first-party greenhouse crop; finite seeds and actual native loot own every harvest. */
public final class CoffeeCropProduction {
    private CoffeeCropProduction() {}
    public static final String ID = "huntersgates:food_coffee_crop";
    public static final String BEANS = "huntersgates:coffee_beans";

    public static boolean available() {
        return BuiltInRegistries.BLOCK.containsKey(ResourceLocation.parse("huntersgates:coffee_crop"))
                && BuiltInRegistries.ITEM.containsKey(ResourceLocation.parse(BEANS));
    }

    public static FoodCatalog.Recipe recipe() {
        return FoodCatalog.recipes().stream().filter(recipe -> recipe.id().equals(ID)).findFirst().orElseThrow();
    }

    /** Commission only the district's dedicated coffee plots, once. A successful plant costs one bean. */
    public static boolean plant(ServerLevel level, BlockPos plot, FoodEconomy economy, String businessId) {
        requireThread(level);
        if (!available() || !level.hasChunkAt(plot) || !level.isEmptyBlock(plot)) return false;
        var business = economy.business(businessId);
        if (business == null || business.kind() != FoodEconomy.BusinessKind.GREENHOUSE) return false;
        var young = FoodStaples.COFFEE_CROP.get().getStateForAge(0);
        if (!young.canSurvive(level, plot) || !economy.exportStock(businessId, BEANS, 1)) return false;
        if (level.setBlock(plot, young, Block.UPDATE_ALL)) return true;
        if (!economy.importStock(businessId, BEANS, 1)) throw new IllegalStateException("Coffee seed refund lost reserved stock space");
        return false;
    }

    /** The completed job already escrowed its replacement bean. Never credits an immature or missing plant. */
    public static boolean harvest(ServerLevel level, Collection<BlockPos> plots, FoodCatalog.Recipe recipe) {
        requireThread(level);
        if (!available() || !recipe.equals(recipe())) return false;
        var crop = FoodStaples.COFFEE_CROP.get();
        for (BlockPos plot : plots.stream().distinct().sorted().toList()) {
            if (!level.hasChunkAt(plot)) continue;
            var state = level.getBlockState(plot);
            if (!state.is(crop) || !crop.isMaxAge(state) || !crop.getStateForAge(0).canSurvive(level, plot)) continue;
            var drops = new LinkedHashMap<String,Integer>();
            boolean supported = true;
            for (ItemStack stack : Block.getDrops(state, level, plot, null)) {
                if (stack.isEmpty()) continue;
                if (!NativeFoodCatalog.acceptsCommodity(stack)) { supported = false; break; }
                drops.merge(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), stack.getCount(), Math::addExact);
            }
            if (!supported || !drops.equals(recipe.outputs()) || level.getBlockState(plot) != state) continue;
            return level.setBlock(plot, crop.getStateForAge(0), Block.UPDATE_ALL);
        }
        return false;
    }

    private static void requireThread(ServerLevel level) {
        if (!level.getServer().isSameThread()) throw new IllegalStateException("Coffee production must run on the server thread");
    }
}
