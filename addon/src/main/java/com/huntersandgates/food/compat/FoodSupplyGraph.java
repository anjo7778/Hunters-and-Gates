package com.huntersandgates.food.compat;

import com.huntersandgates.food.economy.FoodCatalog;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * A bounded material-flow proof for menus. Starting meals and ingredients are deliberately absent:
 * only renewable physical sources and finite, reusable containers can seed this graph. Container
 * debt follows intermediates until a real native remainder or final consumption returns it.
 */
public final class FoodSupplyGraph {
    private FoodSupplyGraph() {}
    public static final Set<String> CONTAINERS = Set.of("minecraft:bucket", "minecraft:bowl", "minecraft:glass_bottle");
    private static final double EPSILON = 1.0e-9;
    public record Remainder(String item, int count) {}
    public record Proof(Set<String> recipes, Set<String> sources, Map<String,Double> containerDebt) {
        public Proof { recipes = Set.copyOf(recipes); sources = Set.copyOf(sources); containerDebt = Map.copyOf(containerDebt); }
    }
    public record Result(Map<String,Proof> reachable, Set<String> sustainableMeals) {
        public Result { reachable = Map.copyOf(reachable); sustainableMeals = Set.copyOf(sustainableMeals); }
    }

    public static Result analyze(Collection<FoodCatalog.Recipe> recipes, Map<String,FoodCatalog.Food> foods,
                                 Map<String,String> renewableSources, Map<String,Remainder> consumptionRemainders) {
        var reached = new LinkedHashMap<String,Proof>();
        renewableSources.forEach((item, source) -> reached.put(item, new Proof(Set.of(), Set.of(source), Map.of())));
        for (String item : CONTAINERS) reached.putIfAbsent(item, new Proof(Set.of(), Set.of("finite reusable " + item), Map.of(item, 1.0)));
        var ordered = recipes.stream().sorted(Comparator.comparing(FoodCatalog.Recipe::id)).toList();
        for (int depth = 0; depth < 32; depth++) {
            boolean changed = false;
            for (FoodCatalog.Recipe recipe : ordered) {
                // Agriculture, animal populations and genuinely empty-input sources require their
                // explicit physical source contract. They cannot be inferred from recipe metadata.
                if (recipe.inputs().isEmpty() || recipe.populationDelta() != 0
                        || !reached.keySet().containsAll(recipe.inputs().keySet())) continue;
                var debt = new LinkedHashMap<String,Double>();
                var witnesses = new LinkedHashSet<String>();
                var sources = new LinkedHashSet<String>();
                recipe.inputs().forEach((item, count) -> {
                    Proof input = reached.get(item); witnesses.addAll(input.recipes()); sources.addAll(input.sources());
                    input.containerDebt().forEach((container, amount) -> debt.merge(container, amount * count, Double::sum));
                });
                witnesses.add(recipe.id());
                for (String container : CONTAINERS) {
                    double remaining = debt.getOrDefault(container, 0.0) - recipe.outputs().getOrDefault(container, 0);
                    if (remaining > EPSILON) debt.put(container, remaining); else debt.remove(container);
                }
                // Native food recipes have one primary commodity plus returned containers. More
                // general co-products require an allocation contract; never split debt speculatively.
                var products = recipe.outputs().entrySet().stream().filter(output -> !CONTAINERS.contains(output.getKey())).toList();
                if (products.size() != 1) continue;
                var product = products.getFirst();
                if (renewableSources.containsKey(product.getKey())) continue;
                var unitDebt = new LinkedHashMap<String,Double>();
                debt.forEach((container, amount) -> unitDebt.put(container, amount / product.getValue()));
                Proof candidate = new Proof(witnesses, sources, unitDebt);
                Proof previous = reached.get(product.getKey());
                if (previous == null || strictlyBetter(candidate, previous)) {
                    reached.put(product.getKey(), candidate); changed = true;
                }
            }
            if (!changed) break;
        }
        var meals = new LinkedHashSet<String>();
        reached.forEach((item, proof) -> {
            FoodCatalog.Food food = foods.get(item);
            if (food == null || !food.edible()) return;
            Remainder remainder = consumptionRemainders.get(item);
            if (proof.containerDebt().entrySet().stream().allMatch(debt ->
                    remainder != null && remainder.item().equals(debt.getKey()) && debt.getValue() <= remainder.count() + EPSILON)) meals.add(item);
        });
        return new Result(reached, meals);
    }

    private static boolean strictlyBetter(Proof candidate, Proof previous) {
        boolean less = false;
        for (String container : CONTAINERS) {
            double next = candidate.containerDebt().getOrDefault(container, 0.0), old = previous.containerDebt().getOrDefault(container, 0.0);
            if (next > old + EPSILON) return false;
            if (next + EPSILON < old) less = true;
        }
        return less;
    }
}
