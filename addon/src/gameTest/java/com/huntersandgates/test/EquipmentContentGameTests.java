package com.huntersandgates.test;

import com.huntersandgates.equipment.EquipmentContent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SwordItem;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class EquipmentContentGameTests {
    @GameTest(template = "empty", batch = "equipment_content", timeoutTicks = 40)
    public static void prototypeRegistersAndRetainsNativeCrystal(GameTestHelper helper) {
        var ore = EquipmentContent.ARGENTITE_ORE.get();
        helper.assertTrue(BuiltInRegistries.BLOCK.getKey(ore).toString().equals("huntersgates:argentite_ore"),
            "Stable ore block ID");
        helper.assertTrue(EquipmentContent.ARGENTITE_ORE_ITEM.get().getBlock() == ore, "Correct block item");
        var sword = EquipmentContent.ARGENTITE_SWORD.get();
        helper.assertTrue(sword instanceof SwordItem, "Native sword class");
        helper.assertTrue(sword.getTier().getRepairIngredient().test(new ItemStack(EquipmentContent.ARGENTITE_INGOT.get())),
            "Argentite is a valid repair material");
        helper.assertTrue(!sword.getTier().getRepairIngredient().test(new ItemStack(Items.IRON_INGOT)),
            "Ordinary iron does not repair argentite");
        var dagger = EquipmentContent.ARGENTITE_DAGGER.get();
        helper.assertTrue(dagger.getTier() == sword.getTier(), "Dagger uses the same material tier");
        helper.assertTrue(dagger.getTier().getRepairIngredient().test(new ItemStack(EquipmentContent.ARGENTITE_INGOT.get())), "Dagger repairs with argentite");
        var mithril = EquipmentContent.MITHRIL_SWORD.get();
        helper.assertTrue(mithril.getTier().getUses() > sword.getTier().getUses(), "Mithril has distinct durability");
        helper.assertTrue(mithril.getTier().getRepairIngredient().test(new ItemStack(EquipmentContent.MITHRIL_INGOT.get())), "Mithril has its own repair material");
        helper.assertTrue(EquipmentContent.MITHRIL_ORE_ITEM.get().getBlock() == EquipmentContent.MITHRIL_ORE.get(), "Mithril ore block item");
        var crystal = ResourceLocation.fromNamespaceAndPath("sololeveling", "mana_crystal_c");
        helper.assertTrue(BuiltInRegistries.ITEM.containsKey(crystal), "Existing native crystal remains registered");
        for (String id : new String[]{"argentite_ingot", "argentite_ingot_blasting", "resonance_crystal", "mithril_ingot", "mithril_ingot_blasting", "flame_crystal", "frost_crystal"}) {
            helper.assertTrue(helper.getLevel().getRecipeManager().byKey(
                ResourceLocation.fromNamespaceAndPath("huntersgates", id)).isPresent(), "Missing prototype recipe: " + id);
        }
        var recipes=helper.getLevel().getRecipeManager();
        helper.assertTrue(recipes.byKey(ResourceLocation.parse("huntersgates:corrupted_crystal")).isPresent()!=
            recipes.byKey(ResourceLocation.parse("huntersgates:forgeworks/corrupted_crystal")).isPresent(),
            "Exactly one finite-trophy corrupted crystal manufacturing route");
        helper.succeed();
    }
}
