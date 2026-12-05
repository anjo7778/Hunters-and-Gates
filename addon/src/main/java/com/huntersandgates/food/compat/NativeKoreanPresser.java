package com.huntersandgates.food.compat;

import com.huntersandgates.food.economy.FoodCatalog;
import com.huntersandgates.food.economy.FoodEconomy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * Korean Delight 2.0.0-b1 exposes its presser recipes in a public built-in table, outside Minecraft's
 * recipe manager. Read that table and its matcher; no copied recipes, optional linkage or fake IDs.
 * The first-party IDs below identify this bridge's contracts, never pretend to be datapack IDs.
 */
public final class NativeKoreanPresser {
    private NativeKoreanPresser() {}
    public static final String PREFIX = "huntersgates:native_presser/";
    public static final String TYPE = "korean_food:presser";

    public static List<FoodCatalog.Recipe> plans() {
        var compatibility = NativeFoodCatalog.installed();
        if (!compatibility.ready("korean_food") || !compatibility.ready("farmersdelight")) return List.of();
        try {
            Class<?> type = Class.forName("club.someoneice.koreanfood.common.PresserRecipe");
            Object table = type.getField("RECIPES").get(null);
            if (!(table instanceof List<?> recipes)) return List.of();
            // The native block entity initializes this exact public table on first construction.
            // Initialize only an empty table; do not reset recipes registered by native code.
            if (recipes.isEmpty()) type.getMethod("init").invoke(null);
            // Hold one complete generation across the native matcher and all
            // of our recipe/ingredient reads, even during another native init.
            var snapshot = List.copyOf(recipes);
            if (snapshot.isEmpty() || snapshot.size() > 64) return List.of();
            var result = new LinkedHashMap<String,FoodCatalog.Recipe>();
            for (Object nativeRecipe : snapshot) {
                Object raw = type.getField("ingredients").get(nativeRecipe);
                if (!(raw instanceof List<?> ingredients) || ingredients.isEmpty() || ingredients.size() > 3) continue;
                var chosen = new ArrayList<ItemStack>();
                var inputs = new LinkedHashMap<String,Integer>();
                boolean supported = true;
                for (Object value : ingredients) {
                    if (!(value instanceof Ingredient ingredient)) { supported = false; break; }
                    ItemStack stack = Arrays.stream(ingredient.getItems()).filter(NativeFoodCatalog::acceptsCommodity)
                            .filter(ingredient::test).filter(candidate -> compatibility.namespaceAvailable(BuiltInRegistries.ITEM.getKey(candidate.getItem()).getNamespace()))
                            .sorted(Comparator.comparing(candidate -> BuiltInRegistries.ITEM.getKey(candidate.getItem()).toString()))
                            .findFirst().map(candidate -> candidate.copyWithCount(1)).orElse(ItemStack.EMPTY);
                    if (stack.isEmpty()) { supported = false; break; }
                    chosen.add(stack); inputs.merge(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), 1, Math::addExact);
                }
                if (!supported || !Boolean.TRUE.equals(type.getMethod("matches", List.class).invoke(nativeRecipe, chosen))) continue;
                Object rawOutput = type.getField("output").get(nativeRecipe);
                if (!(rawOutput instanceof ItemStack output) || !NativeFoodCatalog.acceptsCommodity(output)
                        || output.getCount() < 1 || output.getCount() > output.getMaxStackSize()) continue;
                var key = BuiltInRegistries.ITEM.getKey(output.getItem());
                if (!compatibility.namespaceAvailable(key.getNamespace())) continue;
                int duration = type.getField("processTime").getInt(nativeRecipe);
                if (duration < 20 || duration > 240_000) continue;
                String id = PREFIX + key.getNamespace() + "/" + key.getPath();
                var plan = new FoodCatalog.Recipe(id, Set.of(FoodEconomy.BusinessKind.FOOD_FACTORY,
                        FoodEconomy.BusinessKind.KOREAN_RESTAURANT), inputs, java.util.Map.of(key.toString(), output.getCount()),
                        duration, FoodEconomy.WorkerRole.CHEF, 0, 0);
                // Native consumeInputs() shrinks one per matching ingredient, with no remainder.
                if (result.putIfAbsent(id, plan) != null) return List.of();
            }
            return List.copyOf(result.values());
        } catch (ReflectiveOperationException | LinkageError | ClassCastException unavailable) {
            return List.of();
        }
    }

    public static boolean current(FoodCatalog.Recipe recipe) {
        return plans().stream().anyMatch(recipe::equals);
    }
}
