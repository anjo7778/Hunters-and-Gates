package com.huntersandgates.food.economy;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Exact item identifiers. Optional cuisines enter through validated native recipe discovery. */
public final class FoodCatalog {
    private FoodCatalog() {}

    public record Food(String id, String name, int nutrition, int wholesalePrice, boolean edible,
                       boolean safeMonsterIngredient) {
        public Food {
            requireId(id);
            if (name == null || name.isBlank() || nutrition < 0 || nutrition > 40
                    || wholesalePrice < 1 || wholesalePrice > 100_000) throw new IllegalArgumentException("Invalid food");
        }
    }

    /** A cycle consumes every input atomically and requires a paid worker at a real production site. */
    public record Recipe(String id, Set<FoodEconomy.BusinessKind> businesses, Map<String, Integer> inputs,
                         Map<String, Integer> outputs, long durationTicks, FoodEconomy.WorkerRole role,
                         int populationDelta, int minimumPopulation) {
        public Recipe {
            requireId(id);
            if (businesses == null || businesses.isEmpty()) throw new IllegalArgumentException("Empty business set");
            businesses = Collections.unmodifiableSet(EnumSet.copyOf(businesses));
            inputs = validatedQuantities(inputs);
            outputs = validatedQuantities(outputs);
            if (businesses.isEmpty() || durationTicks < 20 || durationTicks > 240_000 || role == null
                    || Math.abs(populationDelta) > 16 || minimumPopulation < 0 || minimumPopulation > 256
                    || outputs.isEmpty() && populationDelta <= 0)
                throw new IllegalArgumentException("Invalid production recipe");
        }
    }

    public static List<Food> items() {
        return List.of(
                item("wheat_seeds", "Wheat seeds", 0, 1), item("beetroot_seeds", "Beetroot seeds", 0, 1),
                item("wheat", "Wheat", 0, 2), item("carrot", "Carrot", 3, 2), item("potato", "Potato", 1, 2),
                item("beetroot", "Beetroot", 1, 2), item("kelp", "Kelp", 0, 1),
                item("beef", "Raw beef", 3, 5), item("cooked_beef", "Steak", 8, 8),
                item("porkchop", "Pork chop", 3, 5), item("cooked_porkchop", "Cooked pork chop", 8, 8),
                new Food("minecraft:chicken", "Raw chicken", 2, 4, false, false), item("cooked_chicken", "Roast chicken", 6, 7),
                item("cod", "Cod", 2, 3), item("cooked_cod", "Cooked cod", 5, 6),
                item("salmon", "Salmon", 2, 4), item("cooked_salmon", "Cooked salmon", 6, 7),
                item("egg", "Egg", 0, 2), item("bucket", "Reusable bucket", 0, 4),
                item("milk_bucket", "Milk", 0, 5), item("water_bucket", "Water bucket", 0, 4),
                item("glass_bottle", "Reusable glass bottle", 0, 1), item("potion", "Water bottle", 0, 1), item("sugar_cane", "Sugar cane", 0, 1),
                item("sugar", "Sugar", 0, 2), item("bread", "Bread", 5, 4), item("apple", "Apple", 4, 4),
                item("baked_potato", "Baked potato", 5, 4), item("dried_kelp", "Dried kelp", 1, 2),
                item("cookie", "Cookie", 2, 3), item("cocoa_beans", "Cocoa beans", 0, 2),
                item("bowl", "Reusable bowl", 0, 1), item("beetroot_soup", "Beetroot soup", 6, 6),
                item("pumpkin", "Pumpkin", 0, 3), item("pumpkin_seeds", "Pumpkin seeds", 0, 1),
                item("pumpkin_pie", "Pumpkin pie", 8, 6), item("leather", "Leather", 0, 2),
                hunter("coffee_beans", "Coffee beans", 0, 2, false),
                hunter("coffee", "Coffee", 2, 3, false), hunter("fries", "Fries", 5, 4, false),
                hunter("edible_monster_cut", "Inspected monster cut", 0, 12, true),
                hunter("hunter_breakfast", "Hunter's breakfast", 8, 15, false),
                hunter("high_protein_meal", "High-protein meal", 10, 20, false),
                hunter("mana_infused_meal", "Mana-infused meal", 8, 22, false),
                hunter("dungeon_ration", "Dungeon ration", 6, 16, false),
                hunter("monster_steak", "Monster steak", 10, 25, false),
                hunter("pre_raid_feast", "Pre-raid feast", 16, 40, false));
    }

    private static Food item(String name, String label, int nutrition, int price) {
        return new Food("minecraft:" + name, label, nutrition, price, nutrition > 0, false);
    }
    private static Food hunter(String name, String label, int nutrition, int price, boolean monster) {
        return new Food("huntersgates:" + name, label, nutrition, price, nutrition > 0, monster);
    }

    public static List<Recipe> recipes() {
        var result = new ArrayList<Recipe>();
        var fields = Set.of(FoodEconomy.BusinessKind.FARM, FoodEconomy.BusinessKind.AGRICULTURAL_CENTER);
        var greenhouse = Set.of(FoodEconomy.BusinessKind.GREENHOUSE);
        var livestock = Set.of(FoodEconomy.BusinessKind.LIVESTOCK);
        var fishery = Set.of(FoodEconomy.BusinessKind.FISHERY);
        result.add(recipe("wheat", fields, quantities("wheat_seeds", 1), quantities("wheat", 4, "wheat_seeds", 2), 2400, FoodEconomy.WorkerRole.FARMER));
        result.add(recipe("carrots", fields, quantities("carrot", 1), quantities("carrot", 4), 2600, FoodEconomy.WorkerRole.FARMER));
        result.add(recipe("potatoes", fields, quantities("potato", 1), quantities("potato", 4), 2600, FoodEconomy.WorkerRole.FARMER));
        result.add(recipe("beetroot", greenhouse, quantities("beetroot_seeds", 1), quantities("beetroot", 4, "beetroot_seeds", 2), 2200, FoodEconomy.WorkerRole.FARMER));
        result.add(recipe("sugar_cane", greenhouse, quantities("sugar_cane", 1), quantities("sugar_cane", 3), 2000, FoodEconomy.WorkerRole.FARMER));
        result.add(recipe("cocoa", greenhouse, quantities("cocoa_beans", 1), quantities("cocoa_beans", 3), 3000, FoodEconomy.WorkerRole.FARMER));
        result.add(recipe("coffee_crop", greenhouse, quantities("huntersgates:coffee_beans", 1), quantities("huntersgates:coffee_beans", 2), 2400, FoodEconomy.WorkerRole.FARMER));
        result.add(recipe("pumpkin", fields, quantities("pumpkin_seeds", 1), quantities("pumpkin", 2, "pumpkin_seeds", 2), 3200, FoodEconomy.WorkerRole.FARMER));
        result.add(new Recipe("huntersgates:herd_breeding", livestock, quantities("wheat", 2), Map.of(), 4000, FoodEconomy.WorkerRole.RANCHER, 1, 2));
        result.add(new Recipe("huntersgates:herd_harvest", livestock, Map.of(), quantities("beef", 3, "leather", 1), 4000, FoodEconomy.WorkerRole.RANCHER, -1, 4));
        result.add(new Recipe("huntersgates:dairy", livestock, quantities("bucket", 1), quantities("milk_bucket", 1), 2400, FoodEconomy.WorkerRole.RANCHER, 0, 2));
        result.add(new Recipe("huntersgates:eggs", livestock, quantities("wheat_seeds", 1), quantities("egg", 3), 3000, FoodEconomy.WorkerRole.RANCHER, 0, 2));
        result.add(new Recipe("huntersgates:poultry_breeding", livestock, quantities("wheat_seeds", 2), Map.of(), 4000, FoodEconomy.WorkerRole.RANCHER, 1, 2));
        result.add(new Recipe("huntersgates:poultry_harvest", livestock, Map.of(), quantities("chicken", 2), 4000, FoodEconomy.WorkerRole.RANCHER, -1, 4));
        result.add(new Recipe("huntersgates:pig_breeding", livestock, quantities("carrot", 2), Map.of(), 4000, FoodEconomy.WorkerRole.RANCHER, 1, 2));
        result.add(new Recipe("huntersgates:pig_harvest", livestock, Map.of(), quantities("porkchop", 2), 4000, FoodEconomy.WorkerRole.RANCHER, -1, 4));
        result.add(recipe("water_fill", fishery, quantities("bucket", 1), quantities("water_bucket", 1), 200, FoodEconomy.WorkerRole.FISHER));
        result.add(new Recipe("huntersgates:fish_breeding", fishery, quantities("kelp", 2), Map.of(), 3600, FoodEconomy.WorkerRole.FISHER, 2, 3));
        result.add(new Recipe("huntersgates:cod_harvest", fishery, Map.of(), quantities("cod", 2), 3000, FoodEconomy.WorkerRole.FISHER, -2, 6));
        result.add(new Recipe("huntersgates:salmon_harvest", fishery, Map.of(), quantities("salmon", 1), 3800, FoodEconomy.WorkerRole.FISHER, -1, 6));
        result.add(recipe("kelp", fishery, quantities("kelp", 1), quantities("kelp", 4), 2600, FoodEconomy.WorkerRole.FISHER));
        var processing = Set.of(FoodEconomy.BusinessKind.FOOD_FACTORY, FoodEconomy.BusinessKind.BAKERY);
        result.add(recipe("bread", processing, quantities("wheat", 3), quantities("bread", 1), 600, FoodEconomy.WorkerRole.CHEF));
        result.add(recipe("sugar", Set.of(FoodEconomy.BusinessKind.FOOD_FACTORY), quantities("sugar_cane", 1), quantities("sugar", 1), 400, FoodEconomy.WorkerRole.PROCESSOR));
        result.add(recipe("cookies", processing, quantities("wheat", 2, "cocoa_beans", 1), quantities("cookie", 8), 800, FoodEconomy.WorkerRole.CHEF));
        result.add(recipe("pumpkin_pie", processing, quantities("pumpkin", 1, "sugar", 1, "egg", 1), quantities("pumpkin_pie", 1), 1000, FoodEconomy.WorkerRole.CHEF));
        var kitchens = Set.of(FoodEconomy.BusinessKind.FOOD_FACTORY, FoodEconomy.BusinessKind.KOREAN_RESTAURANT,
                FoodEconomy.BusinessKind.JAPANESE_RESTAURANT, FoodEconomy.BusinessKind.FAST_FOOD,
                FoodEconomy.BusinessKind.STEAKHOUSE, FoodEconomy.BusinessKind.CAFE,
                FoodEconomy.BusinessKind.HUNTER_CAFETERIA, FoodEconomy.BusinessKind.GUILD_CAFETERIA);
        var waterKitchens = new java.util.LinkedHashSet<>(kitchens); waterKitchens.add(FoodEconomy.BusinessKind.BAKERY);
        result.add(recipe("water_bottle", waterKitchens, quantities("water_bucket", 1, "glass_bottle", 3), quantities("potion", 3, "bucket", 1), 200, FoodEconomy.WorkerRole.CHEF));
        result.add(recipe("coffee", Set.of(FoodEconomy.BusinessKind.CAFE,FoodEconomy.BusinessKind.FOOD_FACTORY),
                quantities("huntersgates:coffee_beans", 1, "potion", 1), quantities("huntersgates:coffee", 1), 200, FoodEconomy.WorkerRole.CHEF));
        result.add(recipe("fries", Set.of(FoodEconomy.BusinessKind.FAST_FOOD,FoodEconomy.BusinessKind.FOOD_FACTORY),
                quantities("potato", 1), quantities("huntersgates:fries", 1), 200, FoodEconomy.WorkerRole.CHEF));
        result.add(recipe("pork", kitchens, quantities("porkchop", 1), quantities("cooked_porkchop", 1), 500, FoodEconomy.WorkerRole.CHEF));
        result.add(recipe("chicken", kitchens, quantities("chicken", 1), quantities("cooked_chicken", 1), 450, FoodEconomy.WorkerRole.CHEF));
        result.add(recipe("steak", kitchens, quantities("beef", 1), quantities("cooked_beef", 1), 500, FoodEconomy.WorkerRole.CHEF));
        result.add(recipe("cod", kitchens, quantities("cod", 1), quantities("cooked_cod", 1), 450, FoodEconomy.WorkerRole.CHEF));
        result.add(recipe("salmon", kitchens, quantities("salmon", 1), quantities("cooked_salmon", 1), 450, FoodEconomy.WorkerRole.CHEF));
        result.add(recipe("potato", kitchens, quantities("potato", 1), quantities("baked_potato", 1), 350, FoodEconomy.WorkerRole.CHEF));
        result.add(recipe("kelp_drying", kitchens, quantities("kelp", 1), quantities("dried_kelp", 1), 300, FoodEconomy.WorkerRole.CHEF));
        result.add(recipe("beetroot_soup", kitchens, quantities("beetroot", 6, "bowl", 1), quantities("beetroot_soup", 1), 700, FoodEconomy.WorkerRole.CHEF));
        var hunterKitchens = Set.of(FoodEconomy.BusinessKind.HUNTER_CAFETERIA, FoodEconomy.BusinessKind.GUILD_CAFETERIA,
                FoodEconomy.BusinessKind.FOOD_FACTORY, FoodEconomy.BusinessKind.STEAKHOUSE);
        result.add(hunterRecipe("hunter_breakfast", hunterKitchens, quantities("bread", 1, "egg", 1, "carrot", 1), 800));
        result.add(hunterRecipe("high_protein_meal", hunterKitchens, quantities("cooked_beef", 1, "egg", 2), 1000));
        result.add(hunterRecipe("mana_infused_meal", hunterKitchens, quantities("huntersgates:edible_monster_cut", 1, "beetroot", 2), 1200));
        result.add(hunterRecipe("dungeon_ration", hunterKitchens, quantities("bread", 2, "dried_kelp", 2), 900));
        result.add(hunterRecipe("monster_steak", hunterKitchens, quantities("huntersgates:edible_monster_cut", 1, "potato", 1), 1000));
        result.add(hunterRecipe("pre_raid_feast", hunterKitchens, quantities("huntersgates:edible_monster_cut", 1, "cooked_beef", 1, "bread", 2, "beetroot", 2), 1600));
        return List.copyOf(result);
    }

    private static Recipe recipe(String id, Set<FoodEconomy.BusinessKind> kinds, Map<String,Integer> in,
                                  Map<String,Integer> out, long time, FoodEconomy.WorkerRole role) {
        return new Recipe("huntersgates:food_" + id, kinds, in, out, time, role, 0, 0);
    }
    private static Recipe hunterRecipe(String name, Set<FoodEconomy.BusinessKind> kinds, Map<String,Integer> in, long time) {
        return new Recipe("huntersgates:cook_" + name, kinds, in, Map.of("huntersgates:" + name, 1), time, FoodEconomy.WorkerRole.CHEF, 0, 0);
    }

    public static Map<String,Integer> menus(FoodEconomy.BusinessKind kind) {
        return switch (kind) {
            case SUPERMARKET -> quantities("bread", 6, "carrot", 3, "potato", 3, "beef", 8, "cod", 5, "milk_bucket", 7, "egg", 3, "cookie", 4);
            case CONVENIENCE_STORE -> quantities("bread", 7, "cookie", 4, "baked_potato", 6, "cooked_cod", 9, "pumpkin_pie", 10, "huntersgates:coffee", 6, "huntersgates:fries", 8);
            case KOREAN_RESTAURANT -> quantities("cooked_beef", 13, "baked_potato", 7, "beetroot_soup", 10);
            case JAPANESE_RESTAURANT -> quantities("cooked_cod", 10, "cooked_salmon", 12, "dried_kelp", 3);
            case FAST_FOOD -> quantities("cooked_beef", 12, "bread", 6, "baked_potato", 6, "huntersgates:fries", 7);
            case STEAKHOUSE -> quantities("cooked_beef", 16, "baked_potato", 8, "huntersgates:monster_steak", 40);
            case CAFE -> quantities("cookie", 5, "pumpkin_pie", 12, "milk_bucket", 8, "huntersgates:coffee", 5);
            case BAKERY -> quantities("bread", 5, "cookie", 4, "pumpkin_pie", 10);
            case BUTCHER -> quantities("beef", 7, "chicken", 6, "porkchop", 7, "huntersgates:edible_monster_cut", 18);
            case FISH_MARKET -> quantities("cod", 5, "salmon", 6, "kelp", 2);
            case HUNTER_CAFETERIA, GUILD_CAFETERIA -> quantities("bread", 5, "cooked_beef", 10, "huntersgates:hunter_breakfast", 20,
                    "huntersgates:high_protein_meal", 28, "huntersgates:mana_infused_meal", 32,
                    "huntersgates:dungeon_ration", 24, "huntersgates:monster_steak", 35, "huntersgates:pre_raid_feast", 55);
            default -> Map.of();
        };
    }

    public static Map<String,Integer> quantities(Object... pairs) {
        if (pairs.length % 2 != 0) throw new IllegalArgumentException("Odd quantity pair list");
        var map = new LinkedHashMap<String,Integer>();
        for (int i=0;i<pairs.length;i+=2) {
            String id = (String)pairs[i]; if (!id.contains(":")) id = "minecraft:" + id;
            map.put(id, (Integer)pairs[i+1]);
        }
        return Map.copyOf(map);
    }
    static Map<String,Integer> validatedQuantities(Map<String,Integer> values) {
        if (values == null || values.size() > 256) throw new IllegalArgumentException("Invalid quantity map");
        values.forEach((key,value) -> { requireId(key); if (value == null || value <= 0 || value > 1_000_000) throw new IllegalArgumentException("Invalid quantity"); });
        return Map.copyOf(values);
    }
    static void requireId(String id) {
        if (id == null || id.length() > 160 || !id.matches("[a-z0-9_.-]+:[a-z0-9_./-]+"))
            throw new IllegalArgumentException("Invalid namespaced identifier");
    }
}
