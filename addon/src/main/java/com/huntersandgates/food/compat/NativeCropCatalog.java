package com.huntersandgates.food.compat;

import com.huntersandgates.food.economy.FoodCatalog;
import com.huntersandgates.food.economy.FoodEconomy;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/** Native single-block crops only. Native loot and paid seeds gate every physical harvest. */
public final class NativeCropCatalog {
    private NativeCropCatalog() {}
    public static final String PREFIX = "huntersgates:native_crop/";
    public record CropSource(String recipeId, String blockId, String seedId, String productId,
                             BlockState young, BlockState mature) {
        public FoodCatalog.Recipe recipe() {
            var output = new LinkedHashMap<String,Integer>();
            output.merge(seedId, 1, Integer::sum); output.merge(productId, 1, Integer::sum);
            return new FoodCatalog.Recipe(recipeId, Set.of(FoodEconomy.BusinessKind.FARM,
                    FoodEconomy.BusinessKind.GREENHOUSE, FoodEconomy.BusinessKind.AGRICULTURAL_CENTER),
                    Map.of(seedId, 1), output, 2400, FoodEconomy.WorkerRole.FARMER, 0, 0);
        }
    }

    public static List<CropSource> sources(ServerLevel level) {
        var compatibility = NativeFoodCatalog.installed();
        var result = new ArrayList<CropSource>();
        for (var entry : BuiltInRegistries.BLOCK.entrySet()) {
            var id = entry.getKey().location();
            if (id.getNamespace().equals("minecraft") || !compatibility.ready(id.getNamespace())
                    || !(entry.getValue() instanceof CropBlock crop)) continue;
            BlockState young = crop.getStateForAge(0), mature = crop.getStateForAge(crop.getMaxAge());
            if (young.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) || !young.getFluidState().isEmpty()) continue;
            ItemStack seed = crop.getCloneItemStack(level, BlockPos.ZERO, young);
            if (seed.isEmpty() || !(seed.getItem() instanceof BlockItem seedItem) || seedItem.getBlock() != crop
                    || !ItemStack.isSameItemSameComponents(seed, seed.getItem().getDefaultInstance())) continue;
            String seedId = BuiltInRegistries.ITEM.getKey(seed.getItem()).toString();
            // Bounded seeded reads inspect native loot without changing any world block or inventory.
            // They establish identifiers, never an entitlement to this yield in a future harvest.
            var seen = new LinkedHashMap<String,Integer>();
            var params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.ZERO)
                    .withParameter(LootContextParams.TOOL, ItemStack.EMPTY)
                    .withParameter(LootContextParams.BLOCK_STATE, mature).create(LootContextParamSets.BLOCK);
            var table = level.getServer().reloadableRegistries().getLootTable(crop.getLootTable());
            for (int sample = 1; sample <= 16; sample++) {
                for (ItemStack drop : table.getRandomItems(params, sample)) {
                    if (drop.isEmpty() || !ItemStack.isSameItemSameComponents(drop, drop.getItem().getDefaultInstance())) continue;
                    String dropId = BuiltInRegistries.ITEM.getKey(drop.getItem()).toString();
                    if (compatibility.namespaceAvailable(ResourceLocation.parse(dropId).getNamespace()))
                        seen.merge(dropId, drop.getCount(), Math::max);
                }
            }
            if (!seen.containsKey(seedId)) continue;
            String productId = seen.keySet().stream().filter(key -> !key.equals(seedId))
                    .sorted().findFirst().orElse(seen.get(seedId) >= 2 ? seedId : "");
            if (productId.isEmpty()) continue;
            result.add(new CropSource(PREFIX + id.getNamespace() + "/" + id.getPath(), id.toString(), seedId, productId, young, mature));
        }
        result.sort(Comparator.comparing(CropSource::recipeId));
        return List.copyOf(result);
    }

    /** Returns finite proposed founding seed stock; callers must commission it once and persist that fact. */
    public static Map<String,Integer> foundingSeeds(Collection<CropSource> sources, int perSpecies) {
        if (perSpecies < 1 || perSpecies > 64) throw new IllegalArgumentException("Bounded founding seed count required");
        var seeds = new LinkedHashMap<String,Integer>();
        for (CropSource source : sources) seeds.putIfAbsent(source.seedId(), perSpecies);
        return Map.copyOf(seeds);
    }

    public static List<CropSource> apply(ServerLevel level, FoodEconomy economy) {
        var sources = sources(level);
        for (CropSource source : sources) {
            for (String id : List.of(source.seedId(), source.productId())) {
                if (economy.food(id) != null) continue;
                ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)));
                var food = stack.get(net.minecraft.core.component.DataComponents.FOOD);
                economy.registerFood(new FoodCatalog.Food(id, stack.getHoverName().getString(), food == null ? 0 : Math.clamp(food.nutrition(), 0, 40),
                        2, NativeFoodCatalog.safeToEat(stack), false));
            }
            economy.registerRecipe(source.recipe());
        }
        return sources;
    }

    /** The caller debits a seed first and refunds it if this placement fails. Existing plants are never overwritten. */
    public static boolean plant(ServerLevel level, BlockPos plot, CropSource source) {
        if (!level.hasChunkAt(plot) || !level.isEmptyBlock(plot) || !source.young().canSurvive(level, plot)) return false;
        return level.setBlock(plot, source.young(), Block.UPDATE_ALL);
    }

    /**
     * Called at production settlement after the domain has escrowed its seed. The seed replants the
     * harvested crop; outputs must be present in the actual native mature drop result. No item entities
     * are spawned, so the ledger and the physical world cannot both own the same harvest.
     */
    public static boolean harvest(ServerLevel level, Collection<BlockPos> plots, CropSource source,
                                  FoodCatalog.Recipe recipe) {
        if (!recipe.equals(source.recipe())) return false;
        for (BlockPos plot : plots) {
            if (!level.hasChunkAt(plot)) continue;
            BlockState state = level.getBlockState(plot);
            if (state.getBlock() != source.mature().getBlock() || !(state.getBlock() instanceof CropBlock crop)
                    || !crop.isMaxAge(state) || !source.young().canSurvive(level, plot)) continue;
            var actual = new LinkedHashMap<String,Integer>();
            for (ItemStack drop : Block.getDrops(state, level, plot, null)) {
                if (drop.isEmpty() || !ItemStack.isSameItemSameComponents(drop, drop.getItem().getDefaultInstance())) continue;
                actual.merge(BuiltInRegistries.ITEM.getKey(drop.getItem()).toString(), drop.getCount(), Math::addExact);
            }
            if (recipe.outputs().entrySet().stream().anyMatch(output -> actual.getOrDefault(output.getKey(), 0) < output.getValue())) continue;
            // Do not overwrite a block changed by another producer during native loot callbacks.
            if (level.getBlockState(plot) != state) continue;
            return level.setBlock(plot, source.young(), Block.UPDATE_ALL);
        }
        return false;
    }
}
