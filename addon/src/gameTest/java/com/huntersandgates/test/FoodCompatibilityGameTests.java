package com.huntersandgates.test;

import com.huntersandgates.food.compat.FoodCompatibility;
import com.huntersandgates.food.compat.NativeFoodCatalog;
import com.huntersandgates.food.compat.NativeCropCatalog;
import com.huntersandgates.food.compat.NativeKoreanPresser;
import com.huntersandgates.food.economy.FoodEconomy;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmBlock;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class FoodCompatibilityGameTests {
    private FoodCompatibilityGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void nativeEdibleDiscoveryRejectsHarmfulAndMissingItems(GameTestHelper helper) {
        helper.assertTrue(NativeFoodCatalog.resolveEdible("minecraft:bread").isPresent(), "Real registered bread is edible");
        helper.assertTrue(NativeFoodCatalog.resolveEdible("huntersgates:invented_food").isEmpty(), "No fabricated food replaces a missing item");
        helper.assertTrue(!NativeFoodCatalog.safeToEat(new ItemStack(Items.POISONOUS_POTATO)), "Harmful food is not served to NPCs");
        helper.assertTrue(!NativeFoodCatalog.safeToEat(new ItemStack(Items.SUSPICIOUS_STEW)), "Component-bearing stew needs explicit inspection");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void registeredNativeBreadRecipeKeepsExactInputAndOutputCounts(GameTestHelper helper) {
        var inspection = NativeFoodCatalog.scan(helper.getLevel());
        var bread = inspection.recipes().stream().filter(recipe -> recipe.id().equals("minecraft:bread")).findFirst();
        helper.assertTrue(bread.isPresent(), "The loaded native bread recipe is discovered");
        helper.assertTrue(bread.get().inputs().getOrDefault("minecraft:wheat", 0) == 3
                && bread.get().outputs().getOrDefault("minecraft:bread", 0) == 1,
                "Three wheat produce the loaded native one-bread yield");
        helper.assertTrue(inspection.recipes().stream().allMatch(recipe -> !recipe.inputs().isEmpty()), "Recipe bridge never creates free production inputs");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void optionalCuisinesFailClosedOrUseRegisteredFoodAndPaidContainers(GameTestHelper helper) {
        var inspection = NativeFoodCatalog.scan(helper.getLevel());
        if (!ModList.get().isLoaded("farmersdelight")) {
            helper.assertTrue(inspection.compatibility().mods().get("farmersdelight").status() == FoodCompatibility.Status.ABSENT,
                    "Optional absence is represented honestly");
            helper.assertTrue(inspection.foods().keySet().stream().noneMatch(id -> id.startsWith("korean_food:")),
                    "Absent optional mods supply no phantom cuisine entries");
        } else {
            helper.assertTrue(!inspection.compatibility().hasIncompatibleInstalledMods(), "Exact food fixture dependencies are compatible");
            var stew = inspection.recipes().stream().filter(recipe -> recipe.id().equals("farmersdelight:cooking/beef_stew")).findFirst();
            helper.assertTrue(stew.isPresent(), "Farmer's Delight cooking recipe resolves through its own native matcher");
            helper.assertTrue(stew.get().inputs().getOrDefault("minecraft:bowl", 0) == 1,
                    "Every stew serving consumes its native bowl");
            helper.assertTrue(stew.get().inputs().getOrDefault("minecraft:beef", 0) == 1
                    && stew.get().inputs().getOrDefault("minecraft:carrot", 0) == 1
                    && stew.get().inputs().getOrDefault("minecraft:potato", 0) == 1, "Native ingredients are retained exactly");
        }
        if (Boolean.getBoolean("huntersgates.foodRuntime")) {
            helper.assertTrue(inspection.compatibility().mods().values().stream().allMatch(result -> result.status() == FoodCompatibility.Status.READY),
                    "Food runtime means all nine pinned artifacts actually loaded");
            for (String id : new String[]{"korean_food:bibimbap", "roll_delight:rice_roll_slice", "bakery:baguette"})
                helper.assertTrue(inspection.foods().containsKey(id), "The full fixture discovers real cuisine item " + id);
        } else {
            helper.assertTrue(inspection.compatibility().mods().values().stream().allMatch(result -> result.status() == FoodCompatibility.Status.ABSENT),
                    "Base fixture means all nine optional food artifacts are actually absent");
        }
        attestRuntime(helper, inspection.compatibility());
        helper.succeed();
    }

    private static void attestRuntime(GameTestHelper helper, FoodCompatibility.Report report) {
        try {
            var root = new com.google.gson.JsonObject();
            root.addProperty("schema", 1);
            root.addProperty("food_runtime", Boolean.getBoolean("huntersgates.foodRuntime"));
            root.addProperty("food_tests_only", Boolean.getBoolean("huntersgates.foodTestsOnly"));
            root.addProperty("source_commit", System.getProperty("huntersgates.sourceCommit",
                    java.util.Optional.ofNullable(System.getenv("GITHUB_SHA")).orElse("local")));
            var mods = new com.google.gson.JsonObject();
            for (var entry : report.mods().entrySet()) {
                var value = new com.google.gson.JsonObject();
                value.addProperty("version", entry.getValue().actualVersion());
                value.addProperty("expected_version", entry.getValue().expectedVersion());
                value.addProperty("status", entry.getValue().status().name());
                if (entry.getValue().status() != FoodCompatibility.Status.ABSENT) {
                    var path = ModList.get().getModFileById(entry.getKey()).getFile().getFilePath();
                    var digest = java.security.MessageDigest.getInstance("SHA-256");
                    try (var stream = java.nio.file.Files.newInputStream(path)) {
                        byte[] buffer = new byte[64 * 1024]; int count;
                        while ((count = stream.read(buffer)) != -1) digest.update(buffer, 0, count);
                    }
                    value.addProperty("filename", path.getFileName().toString());
                    value.addProperty("sha256", java.util.HexFormat.of().formatHex(digest.digest()));
                }
                mods.add(entry.getKey(), value);
            }
            root.add("mods", mods);
            java.nio.file.Files.writeString(java.nio.file.Path.of("food-runtime.json"),
                    new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(root));
        } catch (java.io.IOException | java.security.NoSuchAlgorithmException failure) {
            helper.assertTrue(false, "Native runtime attestation must be written: " + failure.getMessage());
        }
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void discoveryDoesNotStockBusinessesOrOverwriteExistingPrices(GameTestHelper helper) {
        var economy = new FoodEconomy();
        var before = economy.food("minecraft:bread");
        var inspection = NativeFoodCatalog.apply(helper.getLevel(), economy);
        helper.assertTrue(economy.food("minecraft:bread").equals(before), "Compatibility keeps the chosen base economy prices");
        helper.assertTrue(economy.productions() == 0 && economy.completedDeliveries() == 0 && economy.completedPurchases() == 0,
                "Discovery grants no meals, harvests, deliveries or purchases");
        helper.assertTrue(economy.recipes().size() >= inspection.recipes().size(), "Resolved native recipes are available to finite production");
        helper.succeed();
    }

    @GameTest(template = "food_site", timeoutTicks = 100)
    public static void optionalCropCommissioningUsesRealSeedsAndPreservesOccupiedPlots(GameTestHelper helper) {
        var sources = NativeCropCatalog.sources(helper.getLevel());
        if (NativeFoodCatalog.installed().mods().values().stream().noneMatch(result -> result.status() == FoodCompatibility.Status.READY)) {
            helper.assertTrue(sources.isEmpty(), "No optional crops exist without their native mods");
        } else if (NativeFoodCatalog.installed().ready("farmersdelight")) {
            helper.assertTrue(!sources.isEmpty(), "Loaded native crop blocks expose seed and mature loot identities");
            var source = sources.stream().filter(crop -> crop.blockId().startsWith("farmersdelight:")).findFirst().orElseThrow();
            var plot = helper.absolutePos(new BlockPos(3, 2, 3));
            helper.getLevel().setBlock(plot.below(), Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, 7), Block.UPDATE_ALL);
            helper.getLevel().setBlock(plot, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            helper.assertTrue(!NativeCropCatalog.plant(helper.getLevel(), plot, source), "Seed placement never overwrites an occupied plot");
            helper.assertTrue(helper.getLevel().getBlockState(plot).is(Blocks.STONE), "Existing structure remains intact");
            var proposal = NativeCropCatalog.foundingSeeds(java.util.List.of(source), 8);
            helper.assertTrue(proposal.size() == 1 && proposal.get(source.seedId()) == 8, "Founding seed proposal is finite and explicit");
            helper.assertTrue(!NativeCropCatalog.harvest(helper.getLevel(), java.util.List.of(plot), source, source.recipe()),
                    "Non-crop blocks never generate harvest stock");
            helper.getLevel().setBlock(plot, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void waterCommodityPreservesComponentsAndUnlocksNativeBakeryInputs(GameTestHelper helper) {
        ItemStack water = NativeFoodCatalog.canonicalStack("minecraft:potion");
        helper.assertTrue(ItemStack.isSameItemSameComponents(water, PotionContents.createItemStack(Items.POTION, Potions.WATER)),
                "Food water is an actual canonical native WATER potion stack");
        helper.assertTrue(NativeFoodCatalog.acceptsCommodity(water), "Canonical water can cross the food custody boundary");
        helper.assertTrue(!NativeFoodCatalog.acceptsCommodity(PotionContents.createItemStack(Items.POTION, Potions.HEALING)),
                "Healing potion cannot be sold, delivered or normalized as food water");
        helper.assertTrue(!NativeFoodCatalog.acceptsCommodity(PotionContents.createItemStack(Items.POTION, Potions.POISON)),
                "Poison potion cannot be normalized as food water");
        ItemStack renamed = water.copy();
        renamed.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Different component identity"));
        helper.assertTrue(!NativeFoodCatalog.acceptsCommodity(renamed), "The entire component identity is compared");
        if (NativeFoodCatalog.installed().ready("bakery")) {
            var inspection = NativeFoodCatalog.scan(helper.getLevel());
            var bread = inspection.recipes().stream().filter(recipe -> recipe.id().equals("farm_and_charm:stove/bread")).findFirst();
            helper.assertTrue(bread.isPresent(), "The actual Bakery stove recipe resolves through its water tag");
            helper.assertTrue(bread.get().inputs().getOrDefault("minecraft:water_bucket", 0) == 1
                    && bread.get().outputs().getOrDefault("bakery:bread", 0) == 4,
                    "The pinned Bakery water_bottles tag actually selects a bucket and retains its exact four-bread yield");
            helper.assertTrue(bread.get().outputs().getOrDefault("minecraft:bucket", 0) == 1,
                    "Native Bakery cooking returns the real bucket");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void eachLoadedCuisineHasASustainableBoundedMenuWithNativeSourceWitness(GameTestHelper helper) {
        var inspection = NativeFoodCatalog.scan(helper.getLevel());
        var menu = NativeFoodCatalog.qualifiedMenuItems(helper.getLevel(), inspection);
        var proof = NativeFoodCatalog.supplyProof(helper.getLevel(), inspection);
        helper.assertTrue(menu.size() <= 28, "Optional dishes are bounded to four per namespace");
        helper.assertTrue(proof.sustainableMeals().containsAll(menu), "Every offered optional dish has a source and container-return proof");
        if (Boolean.getBoolean("huntersgates.foodRuntime")) {
            for (String id : new String[]{"farmersdelight:beef_stew", "korean_food:rice_cake", "korean_food:sikhye",
                    "culturaldelights:smoked_eggplant", "youkaisfeasts:onigili", "roll_delight:rice_roll", "bakery:chocolate_truffle"}) {
                helper.assertTrue(menu.contains(id), "Real ongoing source path exists for " + id);
                helper.assertTrue(!proof.reachable().get(id).recipes().isEmpty(), "Prepared dish has a native processing witness: " + id);
            }
            helper.assertTrue(proof.reachable().get("roll_delight:rice_roll").sources().stream().anyMatch(source -> source.contains("rice_paddy")),
                    "Roll supply traces to an actual renewable native rice bed, not opening rice stock");
            helper.assertTrue(!menu.contains("korean_food:bibimbap"), "Missing autonomous salt/kimchi supply cannot become a phantom menu");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void koreanPresserReadsNativeTableAndKeepsExactRiceCakeContract(GameTestHelper helper) {
        var plans = NativeKoreanPresser.plans();
        if (!NativeFoodCatalog.installed().ready("korean_food")) {
            helper.assertTrue(plans.isEmpty(), "Absent Korean recipes are never invented");
        } else {
            var cake = plans.stream().filter(recipe -> recipe.outputs().containsKey("korean_food:rice_cake")).findFirst();
            helper.assertTrue(cake.isPresent(), "Pinned Korean native presser table is read through its own matcher");
            helper.assertTrue(cake.get().inputs().equals(java.util.Map.of("farmersdelight:rice", 2))
                    && cake.get().outputs().equals(java.util.Map.of("korean_food:rice_cake", 2)) && cake.get().durationTicks() == 100,
                    "The actual native two-rice, two-cake, 100-tick contract is retained");
            helper.assertTrue(NativeFoodCatalog.isCurrentNativePlan(helper.getLevel(), cake.get()), "Presser plan remains backed by its native table");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void koreanPresserRebuildPublishesOneStableNativeGeneration(GameTestHelper helper) throws Exception {
        if (!ModList.get().isLoaded("korean_food")) {
            helper.assertTrue(NativeKoreanPresser.plans().isEmpty(), "Absent Korean runtime stays optional");
            helper.succeed();
            return;
        }
        var type = Class.forName("club.someoneice.koreanfood.common.PresserRecipe");
        var init = type.getMethod("init");
        var field = type.getField("RECIPES");
        init.invoke(null);
        Object identity = field.get(null);
        helper.assertTrue(identity instanceof com.huntersandgates.food.compat.PresserRecipeTable<?>,
                "The actual optional donor uses the stable generation table");
        var table = (java.util.List<?>) identity;
        var before = java.util.List.copyOf(table);
        var signatures = presserSignatures(type, before);
        var plans = NativeKoreanPresser.plans();
        helper.assertTrue(before.size() == 5 && !plans.isEmpty(), "The pinned native five-recipe table is initialized");
        // Deterministic reproduction of the old iterator invalidation, even
        // without depending on a scheduler race in the hosted environment.
        var retained = table.iterator();
        init.invoke(null);
        helper.assertTrue(field.get(null) == identity, "The public native list keeps its identity across rebuilds");
        for (var recipe : before) {
            helper.assertTrue(retained.hasNext() && retained.next() == recipe,
                    "An existing native reader finishes its original complete generation");
        }
        helper.assertTrue(!retained.hasNext() && presserSignatures(type, java.util.List.copyOf(table)).equals(signatures),
                "Rebuilding preserves all native recipe positions, inputs, outputs and times");
        var start = new java.util.concurrent.CountDownLatch(1);
        var worker = new java.util.concurrent.FutureTask<Void>(() -> {
            if (!start.await(5, java.util.concurrent.TimeUnit.SECONDS)) throw new IllegalStateException("Presser reader never started");
            for (int i = 0; i < 32; i++) {
                init.invoke(null);
                if (field.get(null) != identity || !presserSignatures(type, java.util.List.copyOf(table)).equals(signatures))
                    throw new IllegalStateException("Native concurrent writer observed an incomplete or reordered generation");
            }
            return null;
        });
        var thread = Thread.ofPlatform().daemon().start(worker);
        try {
            start.countDown();
            for (int i = 0; i < 32; i++) {
                init.invoke(null);
                helper.assertTrue(field.get(null) == identity
                                && presserSignatures(type, java.util.List.copyOf(table)).equals(signatures)
                                && NativeKoreanPresser.plans().equals(plans),
                        "Native concurrent rebuild keeps complete recipes and actual first-party matcher results");
            }
            worker.get(5, java.util.concurrent.TimeUnit.SECONDS);
        } finally {
            worker.cancel(true);
            thread.join(1000);
        }
        helper.assertTrue(!thread.isAlive(), "Native concurrency control terminated");
        helper.succeed();
    }

    private static java.util.List<String> presserSignatures(Class<?> type, java.util.List<?> recipes) throws Exception {
        var output = type.getField("output");
        var duration = type.getField("processTime");
        var ingredients = type.getField("ingredients");
        var signatures = new java.util.ArrayList<String>();
        for (var recipe : recipes) {
            var result = (ItemStack) output.get(recipe);
            var inputs = new java.util.ArrayList<java.util.List<String>>();
            for (Object raw : (java.util.List<?>) ingredients.get(recipe)) {
                var ingredient = (net.minecraft.world.item.crafting.Ingredient) raw;
                inputs.add(java.util.Arrays.stream(ingredient.getItems())
                        .map(stack -> net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString())
                        .sorted().toList());
            }
            signatures.add(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(result.getItem())
                    + ":" + result.getCount() + ":" + duration.getInt(recipe) + ":" + inputs);
        }
        return java.util.List.copyOf(signatures);
    }
}
