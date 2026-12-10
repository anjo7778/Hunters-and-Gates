package com.huntersandgates.food.compat;

import com.huntersandgates.food.economy.FoodCatalog;
import com.huntersandgates.food.economy.FoodEconomy;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FoodSupplyGraphTest {
    private static FoodCatalog.Recipe recipe(String id, Map<String,Integer> in, Map<String,Integer> out) {
        return new FoodCatalog.Recipe("test:" + id, Set.of(FoodEconomy.BusinessKind.FOOD_FACTORY), in, out, 200,
                FoodEconomy.WorkerRole.CHEF, 0, 0);
    }
    private static Map<String,FoodCatalog.Food> foods(String... ids) {
        var result = new java.util.LinkedHashMap<String,FoodCatalog.Food>();
        for (String id : ids) result.put(id, new FoodCatalog.Food(id, id, 5, 2, true, false));
        return result;
    }
    @Test void foundingOnlyIngredientAndClosedRecipeCycleDoNotProveSupply() {
        var graph = FoodSupplyGraph.analyze(List.of(recipe("a", Map.of("test:b", 1), Map.of("test:a", 1)),
                recipe("b", Map.of("test:a", 1), Map.of("test:b", 1))), foods("test:a"), Map.of(), Map.of());
        assertFalse(graph.reachable().containsKey("test:a"));
        assertTrue(graph.sustainableMeals().isEmpty());
    }
    @Test void realSourceAndNativeProcessingProduceAnAuditableWitness() {
        var graph = FoodSupplyGraph.analyze(List.of(recipe("rice", Map.of("test:panicle", 1), Map.of("test:rice", 1)),
                recipe("cake", Map.of("test:rice", 2), Map.of("test:cake", 2))), foods("test:cake"),
                Map.of("test:panicle", "physical rice bed"), Map.of());
        assertTrue(graph.sustainableMeals().contains("test:cake"));
        assertEquals(Set.of("test:rice", "test:cake"), graph.reachable().get("test:cake").recipes());
        assertEquals(Set.of("physical rice bed"), graph.reachable().get("test:cake").sources());
    }
    @Test void BottleConsumptionMustActuallyReturnItsContainer() {
        var recipe = recipe("drink", Map.of("test:rice", 1, "minecraft:glass_bottle", 1), Map.of("test:drink", 1));
        var missing = FoodSupplyGraph.analyze(List.of(recipe), foods("test:drink"), Map.of("test:rice", "rice bed"), Map.of());
        assertTrue(missing.reachable().containsKey("test:drink"));
        assertFalse(missing.sustainableMeals().contains("test:drink"));
        var returned = FoodSupplyGraph.analyze(List.of(recipe), foods("test:drink"), Map.of("test:rice", "rice bed"),
                Map.of("test:drink", new FoodSupplyGraph.Remainder("minecraft:glass_bottle", 1)));
        assertTrue(returned.sustainableMeals().contains("test:drink"));
    }
    @Test void IntermediateContainerDebtSurvivesBatchDivisionAndBlocksFalseSustainability() {
        var graph = FoodSupplyGraph.analyze(List.of(recipe("yeast", Map.of("test:wheat", 1, "minecraft:bowl", 1), Map.of("test:yeast", 12)),
                recipe("bread", Map.of("test:yeast", 1, "test:wheat", 1), Map.of("test:bread", 4))), foods("test:bread"),
                Map.of("test:wheat", "wheat field"), Map.of());
        assertEquals(1.0 / 48, graph.reachable().get("test:bread").containerDebt().get("minecraft:bowl"), 1.0e-10);
        assertFalse(graph.sustainableMeals().contains("test:bread"));
    }
    @Test void CraftingRemaindersCloseTheWholeIntermediateContainerLoop() {
        var graph = FoodSupplyGraph.analyze(List.of(recipe("rice", Map.of("test:rice", 1, "minecraft:bowl", 1), Map.of("test:cooked", 1)),
                recipe("roll", Map.of("test:cooked", 3, "test:kelp", 3), Map.of("test:roll", 1, "minecraft:bowl", 3))), foods("test:roll"),
                Map.of("test:rice", "rice field", "test:kelp", "kelp bed"), Map.of());
        assertTrue(graph.sustainableMeals().contains("test:roll"));
        assertTrue(graph.reachable().get("test:roll").containerDebt().isEmpty());
    }
    @Test void EmptyInputRecipeCannotManufactureAProof() {
        var graph = FoodSupplyGraph.analyze(List.of(recipe("free", Map.of(), Map.of("test:free", 64))), foods("test:free"), Map.of(), Map.of());
        assertFalse(graph.reachable().containsKey("test:free"));
    }
}
