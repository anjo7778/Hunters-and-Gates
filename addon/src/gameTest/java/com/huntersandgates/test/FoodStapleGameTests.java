package com.huntersandgates.test;

import com.huntersandgates.food.FoodStaples;
import com.huntersandgates.food.compat.CoffeeCropProduction;
import com.huntersandgates.food.compat.NativeCropCatalog;
import com.huntersandgates.food.compat.NativeFoodCatalog;
import com.huntersandgates.food.economy.FoodCatalog;
import com.huntersandgates.food.economy.FoodEconomy;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class FoodStapleGameTests {
    private FoodStapleGameTests() {}

    @GameTest(template = "empty", batch = "huntersgates_food_staples", timeoutTicks = 100)
    public static void regionalPaperUsesTheActualFactoryRecipeAndPhysicalCaneSource(GameTestHelper helper) {
        var level = helper.getLevel();
        var holder = level.getRecipeManager().byKey(ResourceLocation.parse("minecraft:paper")).orElseThrow();
        helper.assertTrue(holder.value() instanceof CraftingRecipe, "Regional paper uses the registered native workbench recipe");
        var recipe = (CraftingRecipe) holder.value();
        var input = CraftingInput.of(3, 1, List.of(new ItemStack(Items.SUGAR_CANE),
                new ItemStack(Items.SUGAR_CANE), new ItemStack(Items.SUGAR_CANE)));
        helper.assertTrue(recipe.matches(input, level), "The native matcher requires three real cane units");
        var output = recipe.assemble(input, level.registryAccess());
        helper.assertTrue(output.is(Items.PAPER) && output.getCount() == 3
                        && recipe.getRemainingItems(input).stream().allMatch(ItemStack::isEmpty),
                "The exact native yield is three paper with no lost container or duplicated remainder");
        var inspection = NativeFoodCatalog.scan(level);
        var plan = inspection.recipes().stream().filter(value -> value.id().equals("minecraft:paper")).findFirst().orElseThrow();
        helper.assertTrue(plan.inputs().equals(Map.of("minecraft:sugar_cane", 3))
                        && plan.outputs().equals(Map.of("minecraft:paper", 3))
                        && plan.businesses().equals(Set.of(FoodEconomy.BusinessKind.FOOD_FACTORY))
                        && plan.role() == FoodEconomy.WorkerRole.PROCESSOR,
                "Only the original factory's paid processor can produce the admitted industrial commodity");
        helper.assertTrue(NativeFoodCatalog.isCurrentNativePlan(level, plan),
                "Recipe reload qualification rechecks the exact registered craft before production");
        var paper = inspection.foods().get("minecraft:paper");
        helper.assertTrue(paper != null && !paper.edible() && paper.nutrition() == 0,
                "Industrial inventory remains non-food and never becomes a meal");
        var proof = NativeFoodCatalog.supplyProof(level, inspection);
        helper.assertTrue(proof.reachable().containsKey("minecraft:paper")
                        && proof.reachable().get("minecraft:paper").sources().contains("physical district production: minecraft:sugar_cane"),
                "The complete supply graph traces paper to the generated greenhouse's actual cane harvest");
        var economy = new FoodEconomy(); NativeFoodCatalog.apply(level, economy);
        helper.assertTrue(economy.food("minecraft:paper") != null && economy.totalCommodity("minecraft:paper") == 0,
                "Registering the real recipe creates neither opening paper stock nor a replacement inventory owner");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "huntersgates_food_staples", timeoutTicks = 100)
    public static void regionalBooksRequireActualPaperAndFiniteLivestockLeather(GameTestHelper helper) {
        var level = helper.getLevel();
        var holder = level.getRecipeManager().byKey(ResourceLocation.parse("minecraft:book")).orElseThrow();
        helper.assertTrue(holder.value() instanceof CraftingRecipe, "The original factory uses the registered native book recipe");
        var recipe = (CraftingRecipe) holder.value();
        var paper = new ItemStack(Items.PAPER);
        var input = CraftingInput.of(2, 2, List.of(paper, paper.copy(), paper.copy(), new ItemStack(Items.LEATHER)));
        helper.assertTrue(recipe.matches(input, level), "Three original paper and one actual leather match native book crafting");
        var output = recipe.assemble(input, level.registryAccess());
        helper.assertTrue(output.is(Items.BOOK) && output.getCount() == 1
                        && recipe.getRemainingItems(input).stream().allMatch(ItemStack::isEmpty),
                "One native book consumes all four inputs without an invented remainder");
        helper.assertTrue(!recipe.matches(CraftingInput.of(2, 2, List.of(paper, paper.copy(), paper.copy(), ItemStack.EMPTY)), level),
                "Paper without finite leather cannot satisfy the original recipe");
        var inspection = NativeFoodCatalog.scan(level);
        var plan = inspection.recipes().stream().filter(value -> value.id().equals("minecraft:book")).findFirst().orElseThrow();
        helper.assertTrue(plan.inputs().equals(Map.of("minecraft:paper", 3, "minecraft:leather", 1))
                        && plan.outputs().equals(Map.of("minecraft:book", 1))
                        && plan.businesses().equals(Set.of(FoodEconomy.BusinessKind.FOOD_FACTORY))
                        && plan.role() == FoodEconomy.WorkerRole.PROCESSOR
                        && NativeFoodCatalog.isCurrentNativePlan(level, plan),
                "The exact paid factory plan stays qualified against the currently registered native recipe");
        var proof = NativeFoodCatalog.supplyProof(level, inspection).reachable().get("minecraft:book");
        helper.assertTrue(proof != null && proof.recipes().containsAll(List.of("minecraft:paper", "minecraft:book"))
                        && proof.sources().containsAll(List.of("physical district production: minecraft:sugar_cane",
                                "physical district production: minecraft:leather")),
                "Book inputs trace to original greenhouse growth and the finite animal-harvest owner");
        var economy = new FoodEconomy(); NativeFoodCatalog.apply(level, economy);
        helper.assertTrue(economy.food("minecraft:book") != null && !economy.food("minecraft:book").edible()
                        && economy.totalCommodity("minecraft:book") == 0,
                "Commissioned recipe discovery never grants finished books");
        var existing = new FoodEconomy();
        var savedBook = new FoodCatalog.Food("minecraft:book", "Existing saved book", 0, 7, false, false);
        existing.registerFood(savedBook); NativeFoodCatalog.apply(level, existing);
        helper.assertTrue(existing.food("minecraft:book").equals(savedBook)
                        && FoodEconomy.fromJson(existing.toJson()).food("minecraft:book").equals(savedBook),
                "Catalog discovery preserves the complete original saved commodity identity and price");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "huntersgates_food_staples", timeoutTicks = 100)
    public static void originalCoffeeRequiresActualWaterAndFriesUseTheNativePotatoRecipe(GameTestHelper helper) {
        var holder = helper.getLevel().getRecipeManager().byKey(ResourceLocation.parse("huntersgates:coffee")).orElseThrow();
        helper.assertTrue(holder.value() instanceof CraftingRecipe, "Original coffee is a real native crafting recipe");
        var coffee = (CraftingRecipe) holder.value();
        ItemStack beans = new ItemStack(FoodStaples.COFFEE_BEANS.get());
        var water = CraftingInput.of(2, 1, List.of(beans, NativeFoodCatalog.canonicalStack("minecraft:potion")));
        helper.assertTrue(coffee.matches(water, helper.getLevel()), "One real coffee bean and one canonical WATER bottle can brew coffee");
        for (var potion : List.of(Potions.POISON, Potions.HEALING))
            helper.assertTrue(!coffee.matches(CraftingInput.of(2, 1, List.of(beans,
                    PotionContents.createItemStack(Items.POTION, potion))), helper.getLevel()), "A different potion cannot brew coffee");
        helper.assertTrue(coffee.assemble(water, helper.getLevel().registryAccess()).is(FoodStaples.COFFEE.get()),
                "The native output is the original registered coffee item");
        var properties = new ItemStack(FoodStaples.COFFEE.get()).get(DataComponents.FOOD);
        helper.assertTrue(properties != null && properties.usingConvertsTo().orElse(ItemStack.EMPTY).is(Items.GLASS_BOTTLE),
                "Native drinking returns the same paid glass bottle");
        var scan = NativeFoodCatalog.scan(helper.getLevel());
        var fries = scan.recipes().stream().filter(recipe -> recipe.id().equals("huntersgates:fries_from_smoking")).findFirst().orElseThrow();
        helper.assertTrue(fries.inputs().equals(Map.of("minecraft:potato", 1))
                && fries.outputs().equals(Map.of("huntersgates:fries", 1)), "Oven fries use the real one-potato native recipe with no invented oil source");
        helper.succeed();
    }

    @GameTest(template = "food_site", batch = "huntersgates_food_staples", timeoutTicks = 100)
    public static void coffeeCommissioningAndHarvestHaveFiniteSeedsAndOneOwner(GameTestHelper helper) {
        var level = helper.getLevel(); var plot = helper.absolutePos(new BlockPos(3, 2, 3));
        var economy = new FoodEconomy();
        economy.addBusiness("coffee_test", FoodEconomy.BusinessKind.GREENHOUSE, "Coffee greenhouse",
                new FoodEconomy.Position(level.dimension().location().toString(), plot.getX(), plot.getY(), plot.getZ()), 1000, 256, 0);
        level.setBlock(plot.below(), Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, 7), Block.UPDATE_ALL);
        level.setBlock(plot, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        helper.assertTrue(!CoffeeCropProduction.plant(level, plot, economy, "coffee_test"), "An empty seed store cannot create a coffee plant");
        economy.importStock("coffee_test", CoffeeCropProduction.BEANS, 8);
        level.setBlock(plot, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        helper.assertTrue(!CoffeeCropProduction.plant(level, plot, economy, "coffee_test")
                && economy.business("coffee_test").stock().get(CoffeeCropProduction.BEANS) == 8,
                "Existing blocks are preserved without charging a seed");
        level.setBlock(plot, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        helper.assertTrue(CoffeeCropProduction.plant(level, plot, economy, "coffee_test")
                && economy.business("coffee_test").stock().get(CoffeeCropProduction.BEANS) == 7,
                "A real planted crop consumes exactly one owned bean");
        helper.assertTrue(!CoffeeCropProduction.harvest(level, List.of(plot), CoffeeCropProduction.recipe()), "Young coffee cannot settle a harvest");
        var crop = FoodStaples.COFFEE_CROP.get();
        for (int growth = 0; growth < 8 && !crop.isMaxAge(level.getBlockState(plot)); growth++)
            crop.performBonemeal(level, level.random, plot, level.getBlockState(plot));
        var drops = Block.getDrops(level.getBlockState(plot), level, plot, null);
        helper.assertTrue(drops.size() == 1 && drops.getFirst().is(FoodStaples.COFFEE_BEANS.get()) && drops.getFirst().getCount() == 2,
                "The actual mature native loot supplies two original coffee beans");
        helper.assertTrue(economy.exportStock("coffee_test", CoffeeCropProduction.BEANS, 1), "One replacement bean is escrowed before settlement");
        int before = level.getEntitiesOfClass(ItemEntity.class, new AABB(plot).inflate(2)).size();
        helper.assertTrue(CoffeeCropProduction.harvest(level, List.of(plot), CoffeeCropProduction.recipe()), "A mature crop settles the exact paid harvest");
        helper.assertTrue(economy.importStock("coffee_test", CoffeeCropProduction.BEANS, 2), "The settled ledger becomes owner of the native two-bean yield");
        helper.assertTrue(level.getBlockState(plot).equals(crop.getStateForAge(0))
                && level.getEntitiesOfClass(ItemEntity.class, new AABB(plot).inflate(2)).size() == before,
                "Paid replanting resets growth and does not also spawn duplicate world drops");
        helper.assertTrue(!CoffeeCropProduction.harvest(level, List.of(plot), CoffeeCropProduction.recipe()), "The same crop cannot be harvested twice");
        helper.assertTrue(NativeCropCatalog.sources(level).stream().noneMatch(source -> source.blockId().equals("huntersgates:coffee_crop")),
                "Dedicated coffee beds do not alter the optional first-24 crop assignment order");
        level.setBlock(plot, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "huntersgates_food_staples", timeoutTicks = 100)
    public static void coffeeAndFriesHaveOngoingSourceProofAndRealBusinessMenus(GameTestHelper helper) {
        var scan = NativeFoodCatalog.scan(helper.getLevel());
        var proof = NativeFoodCatalog.supplyProof(helper.getLevel(), scan);
        helper.assertTrue(proof.sustainableMeals().containsAll(List.of("huntersgates:coffee", "huntersgates:fries")),
                "First-party café and fast-food staples have renewable inputs and complete container accounting");
        helper.assertTrue(proof.reachable().get("huntersgates:coffee").sources().contains(CoffeeCropProduction.ID),
                "Coffee supply traces to its actual greenhouse crop, not opening finished drinks");
        helper.assertTrue(FoodCatalog.menus(FoodEconomy.BusinessKind.CAFE).containsKey("huntersgates:coffee")
                && FoodCatalog.menus(FoodEconomy.BusinessKind.FAST_FOOD).containsKey("huntersgates:fries"),
                "The named products appear in their actual business menus");
        helper.succeed();
    }
}
