package com.huntersandgates.food.compat;

import com.google.gson.JsonObject;
import com.huntersandgates.food.economy.FoodCatalog;
import com.huntersandgates.food.economy.FoodEconomy;
import com.mojang.serialization.JsonOps;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.wrapper.RecipeWrapper;

/**
 * Discovers actual registered foods and paid production plans from the native recipe manager.
 * The original factory also admits exact native paper, book and bamboo-stick recipes for regional supply.
 * No items are granted here. Failed tags, component-bearing ingredients and unsupported workstations
 * stay explicitly unavailable instead of being replaced with guessed ingredients.
 */
public final class NativeFoodCatalog {
    private NativeFoodCatalog() {}
    private static final Set<String> PET_FOOD = Set.of("dog_food", "cat_food", "horse_feed", "horse_fodder");
    private record FactoryContract(Map<String,Integer> inputs,Map<String,Integer> outputs) {}
    private static final Map<String,FactoryContract> REGIONAL_FACTORY = Map.of(
            "minecraft:paper", new FactoryContract(Map.of("minecraft:sugar_cane", 3),Map.of("minecraft:paper",3)),
            "minecraft:book", new FactoryContract(Map.of("minecraft:paper", 3, "minecraft:leather", 1),Map.of("minecraft:book",1)),
            "minecraft:stick_from_bamboo_item", new FactoryContract(Map.of("minecraft:bamboo",2),Map.of("minecraft:stick",1)));
    private static final Set<String> SIMPLE_FARM_TYPES = Set.of("farm_and_charm:stove", "farm_and_charm:pot_cooking",
            "farm_and_charm:crafting_bowl", "farm_and_charm:mincer");
    private static final Set<FoodEconomy.BusinessKind> KITCHENS = Set.of(FoodEconomy.BusinessKind.FOOD_FACTORY,
            FoodEconomy.BusinessKind.KOREAN_RESTAURANT, FoodEconomy.BusinessKind.JAPANESE_RESTAURANT,
            FoodEconomy.BusinessKind.FAST_FOOD, FoodEconomy.BusinessKind.STEAKHOUSE, FoodEconomy.BusinessKind.CAFE,
            FoodEconomy.BusinessKind.BAKERY, FoodEconomy.BusinessKind.HUNTER_CAFETERIA, FoodEconomy.BusinessKind.GUILD_CAFETERIA);
    private static final List<String> MENU_NAMESPACES = List.of("farmersdelight", "korean_food", "culturaldelights",
            "youkaisfeasts", "roll_delight", "bakery", "farm_and_charm");
    private static final List<String> MENU_PRIORITY = List.of("farmersdelight:beef_stew", "farmersdelight:cooked_rice",
            "farmersdelight:hot_cocoa", "farmersdelight:cod_roll", "korean_food:rice_cake", "korean_food:sikhye",
            "culturaldelights:smoked_eggplant", "culturaldelights:eggplant_burger", "culturaldelights:tortilla",
            "youkaisfeasts:onigili", "youkaisfeasts:tamagoyaki", "roll_delight:rice_roll",
            "bakery:baked_sweet_dough", "bakery:chocolate_truffle", "bakery:sponge_sheet");

    public record Rejection(String recipeId, String type, String reason) {}
    public record Inspection(FoodCompatibility.Report compatibility, Map<String,FoodCatalog.Food> foods,
                             List<FoodCatalog.Recipe> recipes, List<Rejection> rejected,
                             Map<String,Set<String>> ingredientAlternatives) {
        public Inspection {
            foods = Map.copyOf(foods); recipes = List.copyOf(recipes); rejected = List.copyOf(rejected);
            var alternatives = new LinkedHashMap<String,Set<String>>();
            ingredientAlternatives.forEach((key,value) -> alternatives.put(key, Set.copyOf(value)));
            ingredientAlternatives = Map.copyOf(alternatives);
        }
    }

    public static FoodCompatibility.Report installed() {
        var versions = new LinkedHashMap<String,String>();
        ModList.get().getMods().forEach(mod -> versions.put(mod.getModId(), mod.getVersion().toString()));
        return FoodCompatibility.inspect(versions);
    }

    public static Optional<ItemStack> resolveEdible(String id) {
        ResourceLocation key = ResourceLocation.tryParse(id);
        if (key == null || !installed().namespaceAvailable(key.getNamespace()) || !BuiltInRegistries.ITEM.containsKey(key)) return Optional.empty();
        ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(key));
        return safeToEat(stack) ? Optional.of(stack) : Optional.empty();
    }

    /**
     * The food ledger reserves minecraft:potion for one component-qualified identity: a WATER bottle.
     * All other potion contents are rejected at custody boundaries, never normalized into water.
     */
    public static ItemStack canonicalStack(String id) {
        ResourceLocation key = ResourceLocation.tryParse(id);
        if (key == null || !BuiltInRegistries.ITEM.containsKey(key)) return ItemStack.EMPTY;
        if (id.equals("minecraft:potion")) return PotionContents.createItemStack(Items.POTION, Potions.WATER);
        return BuiltInRegistries.ITEM.get(key).getDefaultInstance();
    }

    public static boolean acceptsCommodity(ItemStack stack) {
        if (stack.isEmpty()) return false;
        ItemStack canonical = canonicalStack(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
        return !canonical.isEmpty() && ItemStack.isSameItemSameComponents(stack, canonical);
    }

    public static boolean safeToEat(ItemStack stack) {
        var food = stack.get(DataComponents.FOOD);
        if (food == null || food.nutrition() <= 0 || food.nutrition() > 40 || !Float.isFinite(food.saturation())) return false;
        if (PET_FOOD.contains(BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath())) return false;
        if (food.effects().stream().anyMatch(effect -> effect.probability() > 0
                && effect.effect().getEffect().value().getCategory() == MobEffectCategory.HARMFUL)) return false;
        // Suspicious stew effects are stack data, not the item's Food component.
        return !BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals("minecraft:suspicious_stew");
    }

    public static Inspection scan(ServerLevel level) {
        var compatibility = installed();
        var foods = new LinkedHashMap<String,FoodCatalog.Food>();
        for (var entry : BuiltInRegistries.ITEM.entrySet()) {
            var id = entry.getKey().location();
            if (!compatibility.namespaceAvailable(id.getNamespace())) continue;
            ItemStack stack = new ItemStack(entry.getValue());
            if (safeToEat(stack)) foods.put(id.toString(), describe(stack));
        }
        var plans = new ArrayList<FoodCatalog.Recipe>();
        var rejected = new ArrayList<Rejection>();
        var alternatives = new LinkedHashMap<String,Set<String>>();
        var holders = level.getRecipeManager().getRecipes().stream().sorted(Comparator.comparing(holder -> holder.id().toString())).toList();
        var possible = new LinkedHashMap<String,Planned>();
        for (RecipeHolder<?> holder : holders) {
            String type = BuiltInRegistries.RECIPE_TYPE.getKey(holder.value().getType()).toString();
            if (!compatibility.namespaceAvailable(holder.id().getNamespace())) continue;
            ItemStack preview = holder.value().getResultItem(level.registryAccess());
            if (preview.isEmpty() || !compatibility.namespaceAvailable(BuiltInRegistries.ITEM.getKey(preview.getItem()).getNamespace())) continue;
            try {
                possible.put(holder.id().toString(), plan(level, holder, compatibility));
            } catch (Unavailable unavailable) {
                if (safeToEat(preview) || !holder.id().getNamespace().equals("minecraft")
                        || REGIONAL_FACTORY.containsKey(holder.id().toString()))
                    rejected.add(new Rejection(holder.id().toString(), type, unavailable.getMessage()));
            }
        }
        // Resolve upstream processing transitively from edible outputs. This includes flour, dough,
        // bowls and native containers without treating every unrelated crafting recipe as food work.
        var required = new LinkedHashSet<>(foods.keySet());
        var selected = new LinkedHashSet<String>();
        for (int depth = 0; depth < 24; depth++) {
            boolean changed = false;
            for (var entry : possible.entrySet()) {
                Planned plan = entry.getValue();
                if (selected.contains(entry.getKey()) || !required.contains(plan.primaryOutput())) continue;
                selected.add(entry.getKey()); required.addAll(plan.recipe().inputs().keySet()); changed = true;
            }
            if (!changed) break;
        }
        // Real generated greenhouse and livestock businesses supply finite
        // cane and leather. These two industrial outputs are not edible and
        // would otherwise never be reached by the meal graph. Each actual
        // native recipe is qualified below; unrelated crafts stay excluded.
        REGIONAL_FACTORY.keySet().stream().sorted().filter(possible::containsKey).forEach(selected::add);
        for (String id : selected) {
            Planned plan = possible.get(id); plans.add(plan.recipe());
            alternatives.put(id, plan.alternatives());
            var keys = new LinkedHashSet<>(plan.recipe().inputs().keySet()); keys.addAll(plan.recipe().outputs().keySet());
            for (String key : keys) {
                foods.putIfAbsent(key, describe(canonicalStack(key)));
            }
        }
        for (FoodCatalog.Recipe presser : NativeKoreanPresser.plans()) {
            plans.add(presser);
            var keys = new LinkedHashSet<>(presser.inputs().keySet()); keys.addAll(presser.outputs().keySet());
            keys.forEach(key -> foods.putIfAbsent(key, describe(canonicalStack(key))));
        }
        return new Inspection(compatibility, foods, plans, rejected, alternatives);
    }

    /** Add only registered identifiers and successfully resolved native recipes to an isolated economy. */
    public static Inspection apply(ServerLevel level, FoodEconomy economy) {
        Inspection inspection = scan(level);
        economy.setUnavailableNamespaces(inspection.compatibility().mods().values().stream()
                .filter(result -> result.status() != FoodCompatibility.Status.READY)
                .map(FoodCompatibility.Result::modId).collect(java.util.stream.Collectors.toSet()));
        inspection.foods().values().stream().filter(food -> economy.food(food.id()) == null).forEach(economy::registerFood);
        inspection.recipes().forEach(economy::registerRecipe);
        Set<String> menuItems = qualifiedMenuItems(level, inspection);
        economy.retainOptionalMenus(Set.copyOf(MENU_NAMESPACES), menuItems);
        for (FoodCatalog.Food food : inspection.foods().values()) {
            if (!food.edible()) continue;
            ItemStack remainder = consumptionRemainder(canonicalStack(food.id()));
            if (!remainder.isEmpty() && plain(remainder)
                    && inspection.compatibility().namespaceAvailable(BuiltInRegistries.ITEM.getKey(remainder.getItem()).getNamespace())) {
                String remainderId = BuiltInRegistries.ITEM.getKey(remainder.getItem()).toString();
                if (economy.food(remainderId) == null) economy.registerFood(describe(remainder));
                economy.registerFoodRemainder(food.id(), remainderId, remainder.getCount());
            }
            String namespace = ResourceLocation.parse(food.id()).getNamespace();
            if (!menuItems.contains(food.id())) continue;
            int price = Math.max(3, food.wholesalePrice() + Math.max(2, food.nutrition()));
            economy.registerMenu(FoodEconomy.BusinessKind.SUPERMARKET, food.id(), price);
            economy.registerMenu(FoodEconomy.BusinessKind.CONVENIENCE_STORE, food.id(), price + 1);
            switch (namespace) {
                case "korean_food" -> economy.registerMenu(FoodEconomy.BusinessKind.KOREAN_RESTAURANT, food.id(), price + 3);
                case "youkaisfeasts", "roll_delight" -> economy.registerMenu(FoodEconomy.BusinessKind.JAPANESE_RESTAURANT, food.id(), price + 3);
                case "bakery" -> {
                    economy.registerMenu(FoodEconomy.BusinessKind.BAKERY, food.id(), price);
                    economy.registerMenu(FoodEconomy.BusinessKind.CAFE, food.id(), price + 2);
                }
                case "culturaldelights" -> {
                    economy.registerMenu(FoodEconomy.BusinessKind.FAST_FOOD, food.id(), price + 2);
                    economy.registerMenu(FoodEconomy.BusinessKind.CAFE, food.id(), price + 2);
                }
                case "farmersdelight", "farm_and_charm" -> {
                    economy.registerMenu(FoodEconomy.BusinessKind.HUNTER_CAFETERIA, food.id(), price);
                    economy.registerMenu(FoodEconomy.BusinessKind.GUILD_CAFETERIA, food.id(), price);
                    if (food.id().equals("farmersdelight:hot_cocoa")) economy.registerMenu(FoodEconomy.BusinessKind.CAFE, food.id(), price + 2);
                    if (food.id().equals("farmersdelight:hamburger")) economy.registerMenu(FoodEconomy.BusinessKind.FAST_FOOD, food.id(), price + 2);
                }
                default -> { }
            }
        }
        return inspection;
    }

    /** At most four viable dishes per optional namespace; unsupported/import-only dishes stay off menus. */
    public static Set<String> qualifiedMenuItems(ServerLevel level, Inspection inspection) {
        var proof = supplyProof(level, inspection);
        var prepared = inspection.recipes().stream().flatMap(recipe -> recipe.outputs().keySet().stream()).collect(java.util.stream.Collectors.toSet());
        var result = new LinkedHashSet<String>();
        Comparator<String> priority = Comparator.comparingInt((String id) -> {
            int index = MENU_PRIORITY.indexOf(id); return index < 0 ? Integer.MAX_VALUE : index;
        }).thenComparing(Comparator.naturalOrder());
        for (String namespace : MENU_NAMESPACES) {
            proof.sustainableMeals().stream().filter(id -> id.startsWith(namespace + ":") && prepared.contains(id))
                    .sorted(priority).limit(4).forEach(result::add);
        }
        return Set.copyOf(result);
    }

    /**
     * Proof of an ongoing district supply path, independently of its finite opening inventory.
     * Actual harvesting, paid work, source populations and installed machines remain runtime gates.
     */
    public static FoodSupplyGraph.Result supplyProof(ServerLevel level, Inspection inspection) {
        var sources = new LinkedHashMap<String,String>();
        for (String id : List.of("wheat", "wheat_seeds", "carrot", "potato", "beetroot", "beetroot_seeds",
                "sugar_cane", "bamboo", "cocoa_beans", "pumpkin", "pumpkin_seeds", "beef", "leather", "porkchop", "chicken", "egg", "cod", "salmon", "kelp"))
            sources.put("minecraft:" + id, "physical district production: minecraft:" + id);
        // Exactly the finite 24 optional plots commissioned across farm/greenhouse/agricultural center.
        for (NativeCropCatalog.CropSource crop : NativeCropCatalog.sources(level).stream().limit(24).toList())
            sources.put(crop.productId(), crop.recipeId());
        if (NativeRiceFarm.plants().isPresent()) sources.put(NativeRiceFarm.PANICLE, NativeRiceFarm.RECIPE_ID);
        if (CoffeeCropProduction.available()) sources.put(CoffeeCropProduction.BEANS, CoffeeCropProduction.ID);
        var recipes = new ArrayList<>(FoodCatalog.recipes()); recipes.addAll(inspection.recipes());
        var foods = new LinkedHashMap<String,FoodCatalog.Food>();
        FoodCatalog.items().forEach(food -> foods.put(food.id(), food)); foods.putAll(inspection.foods());
        var remainders = new LinkedHashMap<String,FoodSupplyGraph.Remainder>();
        for (String id : foods.keySet()) {
            ItemStack remainder = consumptionRemainder(canonicalStack(id));
            if (!remainder.isEmpty() && acceptsCommodity(remainder)) remainders.put(id,
                    new FoodSupplyGraph.Remainder(BuiltInRegistries.ITEM.getKey(remainder.getItem()).toString(), remainder.getCount()));
        }
        return FoodSupplyGraph.analyze(recipes, foods, sources, remainders);
    }

    private static ItemStack consumptionRemainder(ItemStack meal) {
        var properties = meal.get(DataComponents.FOOD);
        if (properties == null) return ItemStack.EMPTY;
        ItemStack standard = properties.usingConvertsTo().orElseGet(meal::getCraftingRemainingItem);
        if (!standard.isEmpty()) return standard;
        // These exact inspected Korean item classes return a container in finishUsingItem rather
        // than a Food component. Preserve that real contract for autonomous consumption as well.
        if (installed().ready("korean_food") && BuiltInRegistries.ITEM.getKey(meal.getItem()).getNamespace().equals("korean_food")) {
            String type = meal.getItem().getClass().getName();
            if (type.equals("club.someoneice.koreanfood.common.ItemDrinkable")) return new ItemStack(Items.GLASS_BOTTLE);
            if (type.equals("club.someoneice.koreanfood.init.ItemList$BowlFoodItem")) return new ItemStack(Items.BOWL);
        }
        return ItemStack.EMPTY;
    }

    private record Planned(FoodCatalog.Recipe recipe, String primaryOutput, Set<String> alternatives) {}
    private static final class Unavailable extends RuntimeException { Unavailable(String reason) { super(reason); } }

    /** A saved native plan cannot keep manufacturing a recipe removed or changed by a datapack reload. */
    public static boolean isCurrentNativePlan(ServerLevel level, FoodCatalog.Recipe recipe) {
        ResourceLocation id = ResourceLocation.tryParse(recipe.id());
        if (id == null) return false;
        if (recipe.id().startsWith(NativeKoreanPresser.PREFIX)) return NativeKoreanPresser.current(recipe);
        if (id.getNamespace().equals("huntersgates")) return true; // First-party crop/meal contracts have their own gate.
        var current = level.getRecipeManager().byKey(id);
        if (current.isEmpty()) return false;
        try { return plan(level, current.get(), installed()).recipe().equals(recipe); }
        catch (Unavailable unavailable) { return false; }
    }

    @SuppressWarnings("unchecked")
    private static Planned plan(ServerLevel level, RecipeHolder<?> holder, FoodCompatibility.Report compatibility) {
        Recipe<?> recipe = holder.value();
        String type = BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType()).toString();
        boolean farmerPot = type.equals("farmersdelight:cooking") && compatibility.ready("farmersdelight");
        boolean farmMachine = SIMPLE_FARM_TYPES.contains(type) && compatibility.ready("farm_and_charm");
        if (!(recipe instanceof CraftingRecipe) && !(recipe instanceof AbstractCookingRecipe) && !farmerPot && !farmMachine)
            throw new Unavailable("Native workstation requires a dedicated adapter: " + type);
        if (recipe.isSpecial() && !farmMachine) throw new Unavailable("Special recipe requires native execution");
        var ingredients = recipe.getIngredients();
        if (ingredients.isEmpty() || ingredients.size() > 9) throw new Unavailable("No supported finite ingredient list");
        var inputCounts = new LinkedHashMap<String,Integer>();
        var outputCounts = new LinkedHashMap<String,Integer>();
        var chosen = new ArrayList<ItemStack>();
        var alternatives = new LinkedHashSet<String>();
        for (Ingredient ingredient : ingredients) {
            if (ingredient.isEmpty()) { chosen.add(ItemStack.EMPTY); continue; }
            if (ingredient.hasNoItems()) throw new Unavailable("Ingredient tag resolves to no registered items");
            var variants = Arrays.stream(ingredient.getItems())
                    .map(stack -> stack.is(Items.POTION) ? canonicalStack("minecraft:potion") : stack)
                    .filter(stack -> !stack.isEmpty() && plain(stack)
                            && compatibility.namespaceAvailable(BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace())
                            && ingredient.test(stack))
                    .sorted(Comparator.comparingInt((ItemStack stack) -> ingredientPreference(stack))
                            .thenComparing(stack -> BuiltInRegistries.ITEM.getKey(stack.getItem()).toString())).toList();
            if (variants.isEmpty()) throw new Unavailable("Ingredient needs unsupported stack components or unavailable content");
            variants.forEach(stack -> alternatives.add(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString()));
            ItemStack stack = variants.getFirst().copyWithCount(1); chosen.add(stack); add(inputCounts, stack);
        }
        RecipeInput input;
        JsonObject encoded = null;
        long duration = 200;
        if (recipe instanceof CraftingRecipe) {
            int width = recipe instanceof ShapedRecipe shaped ? shaped.getWidth() : 3;
            int height = recipe instanceof ShapedRecipe shaped ? shaped.getHeight() : Math.max(1, (chosen.size() + 2) / 3);
            while (chosen.size() < width * height) chosen.add(ItemStack.EMPTY);
            input = CraftingInput.of(width, height, chosen);
        } else if (recipe instanceof AbstractCookingRecipe cooking) {
            if (chosen.size() != 1) throw new Unavailable("Unexpected furnace ingredient count");
            input = new SingleRecipeInput(chosen.getFirst()); duration = cooking.getCookingTime();
        } else {
            encoded = Recipe.CODEC.encodeStart(level.registryAccess().createSerializationContext(JsonOps.INSTANCE), recipe)
                    .result().filter(value -> value.isJsonObject()).map(value -> value.getAsJsonObject())
                    .orElseThrow(() -> new Unavailable("Native recipe cannot be serialized for container validation"));
            if (encoded.has("requiresLearning") && encoded.get("requiresLearning").getAsBoolean())
                throw new Unavailable("Recipe requires a learned workstation skill");
            int offset = type.equals("farm_and_charm:stove") ? 1 : 0;
            int slots = farmerPot || type.equals("farm_and_charm:pot_cooking") ? 6
                    : type.equals("farm_and_charm:mincer") ? 1 : 4;
            if (chosen.size() + offset > slots) throw new Unavailable("Recipe exceeds native machine input slots");
            var stacks = new ItemStackHandler(slots);
            for (int i = 0; i < chosen.size(); i++) stacks.setStackInSlot(i + offset, chosen.get(i));
            input = new RecipeWrapper(stacks);
            if (encoded.has("cookingtime")) duration = encoded.get("cookingtime").getAsLong();
        }
        Recipe<RecipeInput> nativeRecipe = (Recipe<RecipeInput>) recipe;
        if (!nativeRecipe.matches(input, level)) throw new Unavailable("Native recipe rejects the resolved ingredient set");
        // These inspected Farm & Charm machines intentionally implement assemble() as EMPTY and
        // their native block entity uses getResultItem(). The bridge follows that exact contract.
        ItemStack output = farmMachine ? recipe.getResultItem(level.registryAccess()).copy()
                : nativeRecipe.assemble(input, level.registryAccess());
        if (output.isEmpty() || !plain(output) || output.getCount() > output.getMaxStackSize())
            throw new Unavailable("Unsupported native output stack");
        if (!ItemStack.matches(output, recipe.getResultItem(level.registryAccess())))
            throw new Unavailable("Dynamic output requires component-aware stock custody");
        add(outputCounts, output);
        for (ItemStack remainder : nativeRecipe.getRemainingItems(input)) {
            if (!remainder.isEmpty() && !plain(remainder)) throw new Unavailable("Remainder needs component-aware stock custody");
            add(outputCounts, remainder);
        }
        if (farmerPot || type.equals("farm_and_charm:pot_cooking")) {
            ItemStack container = ItemStack.EMPTY;
            boolean required = farmerPot || encoded.has("requireContainer") && encoded.get("requireContainer").getAsBoolean();
            if (required && encoded.has("container")) container = ItemStack.CODEC.parse(level.registryAccess().createSerializationContext(JsonOps.INSTANCE), encoded.get("container"))
                    .result().orElseThrow(() -> new Unavailable("Invalid native serving container"));
            if (required && container.isEmpty() && farmerPot) container = output.getCraftingRemainingItem();
            if (!container.isEmpty()) {
                if (!plain(container)) throw new Unavailable("Serving container requires stack components");
                // Farmer's Delight serves each output separately. The inspected Farm & Charm pot
                // consumes one container per craft, even when its native result contains 12 yeast.
                int count = farmerPot ? Math.multiplyExact(container.getCount(), output.getCount()) : 1;
                add(inputCounts, container.copyWithCount(count));
                if (farmMachine) add(outputCounts, container.getCraftingRemainingItem());
            }
        }
        if (inputCounts.isEmpty()) throw new Unavailable("Empty inputs cannot produce food");
        String regional = holder.id().toString();
        var factoryContract = REGIONAL_FACTORY.get(regional);
        boolean factory = factoryContract != null;
        if (factory && (!(recipe instanceof CraftingRecipe)
                || !inputCounts.equals(factoryContract.inputs())
                || !outputCounts.equals(factoryContract.outputs())))
            throw new Unavailable("Regional factory supply requires its exact native paper, book or bamboo-stick workbench recipe");
        var plan = new FoodCatalog.Recipe(holder.id().toString(),
                factory ? Set.of(FoodEconomy.BusinessKind.FOOD_FACTORY) : KITCHENS, inputCounts, outputCounts,
                Math.clamp(duration, 20, 240_000),
                factory ? FoodEconomy.WorkerRole.PROCESSOR : FoodEconomy.WorkerRole.CHEF, 0, 0);
        return new Planned(plan, BuiltInRegistries.ITEM.getKey(output.getItem()).toString(), alternatives);
    }

    private static boolean plain(ItemStack stack) {
        return acceptsCommodity(stack);
    }
    private static int ingredientPreference(ItemStack stack) {
        var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        // The native tag also permits pre-cut eggplant. Prefer the equally valid whole vegetable,
        // whose supported smoking path does not require an unimplemented durable-knife contract.
        if (id.toString().equals("culturaldelights:smoked_eggplant")) return 0;
        return id.getNamespace().equals("minecraft") ? 1 : 2;
    }
    private static void add(Map<String,Integer> counts, ItemStack stack) {
        if (!stack.isEmpty()) counts.merge(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), stack.getCount(), Math::addExact);
    }
    private static FoodCatalog.Food describe(ItemStack stack) {
        var properties = stack.get(DataComponents.FOOD);
        int nutrition = properties == null ? 0 : Math.clamp(properties.nutrition(), 0, 40);
        return new FoodCatalog.Food(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), stack.getHoverName().getString(),
                nutrition, Math.max(1, nutrition / 2 + 2), safeToEat(stack), false);
    }
}
