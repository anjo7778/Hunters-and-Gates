package com.huntersandgates.food.compat;

import com.huntersandgates.food.economy.FoodCatalog;
import com.huntersandgates.food.world.FoodDistrictPlan;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Original district counter positions equipped with the selected mods' real registered machines. */
public final class NativeKitchenEquipment {
    private NativeKitchenEquipment() {}
    public record Station(String recipeType, String blockId, boolean heatBelow) {}
    public record Placement(BlockPos position, String blockId, boolean created) {
        public Placement { position = position.immutable(); }
    }
    private static final List<Station> STATIONS = List.of(
            new Station("farmersdelight:cooking", "farmersdelight:cooking_pot", true),
            new Station("farm_and_charm:stove", "farm_and_charm:stove", false),
            new Station("farm_and_charm:pot_cooking", "farm_and_charm:cooking_pot", true),
            new Station("farm_and_charm:crafting_bowl", "farm_and_charm:crafting_bowl", false),
            new Station("farm_and_charm:mincer", "farm_and_charm:mincer", false),
            new Station(NativeKoreanPresser.TYPE, "korean_food:presser", false));

    public static List<Station> availableStations() {
        var compatibility = NativeFoodCatalog.installed();
        return STATIONS.stream().filter(station -> {
            ResourceLocation id = ResourceLocation.parse(station.blockId());
            return compatibility.ready(id.getNamespace()) && BuiltInRegistries.BLOCK.containsKey(id);
        }).toList();
    }

    /** Call only once from explicit district commissioning and persist the returned placements. */
    public static List<Placement> commission(ServerLevel level, FoodDistrictPlan.Site site) {
        var result = new ArrayList<Placement>();
        List<Station> stations = availableStations();
        for (int i = 0; i < stations.size() && i < site.optionalKitchenSlots().size(); i++) {
            Station station = stations.get(i); BlockPos position = site.optionalKitchenSlots().get(i);
            if (!level.hasChunkAt(position) || !level.isEmptyBlock(position)
                    || !level.getBlockState(position.below()).is(Blocks.BRICKS)) continue;
            Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(station.blockId()));
            BlockState state = block.defaultBlockState();
            if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) state = state.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
            BlockState support = level.getBlockState(position.below());
            // A lit vanilla campfire is a native, persistent heat source for these two inspected pots.
            // Only the exact original generated brick pedestal may be converted, never a player block.
            if (station.heatBelow() && !level.setBlock(position.below(), Blocks.CAMPFIRE.defaultBlockState()
                    .setValue(BlockStateProperties.LIT, true), Block.UPDATE_ALL)) continue;
            if (!state.canSurvive(level, position) || !level.setBlock(position, state, Block.UPDATE_ALL)) {
                if (station.heatBelow() && level.getBlockState(position.below()).is(Blocks.CAMPFIRE))
                    level.setBlock(position.below(), support, Block.UPDATE_ALL);
                continue;
            }
            result.add(new Placement(position, station.blockId(), true));
        }
        return List.copyOf(result);
    }

    public static Optional<Station> requiredStation(ServerLevel level, String recipeId) {
        if (recipeId.startsWith(NativeKoreanPresser.PREFIX))
            return STATIONS.stream().filter(station -> station.recipeType().equals(NativeKoreanPresser.TYPE)).findFirst();
        ResourceLocation key = ResourceLocation.tryParse(recipeId);
        if (key == null) return Optional.empty();
        var holder = level.getRecipeManager().byKey(key);
        if (holder.isEmpty()) return Optional.empty();
        String type = BuiltInRegistries.RECIPE_TYPE.getKey(holder.get().value().getType()).toString();
        return STATIONS.stream().filter(station -> station.recipeType().equals(type)).findFirst();
    }

    /** Registered recipe discovery alone never authorizes a kitchen whose native appliance was removed. */
    public static boolean canProcess(ServerLevel level, FoodDistrictPlan.Site site, FoodCatalog.Recipe recipe) {
        if (!NativeFoodCatalog.isCurrentNativePlan(level, recipe)) return false;
        Optional<Station> required = requiredStation(level, recipe.id());
        if (required.isEmpty()) return true; // Ordinary workbench/smoker checks remain owned by FoodProductionSites.
        Station station = required.get();
        ResourceLocation id = ResourceLocation.parse(station.blockId());
        if (!NativeFoodCatalog.installed().ready(id.getNamespace()) || !BuiltInRegistries.BLOCK.containsKey(id)) return false;
        Block block = BuiltInRegistries.BLOCK.get(id);
        for (BlockPos position : site.optionalKitchenSlots()) {
            if (!level.hasChunkAt(position) || !level.getBlockState(position).is(block)) continue;
            if (!station.heatBelow()) return true;
            BlockState support = level.getBlockState(position.below());
            if (support.is(Blocks.CAMPFIRE) && support.getValue(BlockStateProperties.LIT)) return true;
        }
        return false;
    }
}
