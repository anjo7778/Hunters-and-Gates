package com.huntersandgates.test;

import com.huntersandgates.equipment.AdvancedMetalContent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class AdvancedMetalGameTests {
    @GameTest(template="empty",batch="equipment_content",timeoutTicks=40)
    public static void specialtiesRegisterAndUseDistinctMaterials(GameTestHelper helper) {
        var heavy=AdvancedMetalContent.ADAMANTITE;
        var rune=AdvancedMetalContent.ORICHALCUM;
        for(var family:java.util.List.of(heavy,rune,AdvancedMetalContent.AETHERIUM,AdvancedMetalContent.ABYSSIUM,AdvancedMetalContent.ASTRALITE)){
            var id=BuiltInRegistries.BLOCK.getKey(family.ore().get()).getPath();
            helper.assertTrue(family.oreItem().get().getBlock()==family.ore().get(),"Correct ore block item");
            helper.assertTrue(family.weapon().get().getTier().getRepairIngredient().test(new ItemStack(family.ingot().get())),"Native repair ingredient");
            helper.assertTrue(!family.weapon().get().getTier().getRepairIngredient().test(new ItemStack(Items.DIAMOND)),"No ordinary diamond repair");
            String metal=id.substring(0,id.length()-4);
            for(String recipe:java.util.List.of(metal+"_ingot",metal+"_ingot_blasting",BuiltInRegistries.ITEM.getKey(family.weapon().get()).getPath())){
                helper.assertTrue(helper.getLevel().getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath("huntersgates",recipe)).isPresent(),"Native recipe loaded: "+recipe);
            }
        }
        helper.assertTrue(heavy.weapon().get().getTier().getUses()>rune.weapon().get().getTier().getUses(),"Heavy metal has greater durability");
        helper.assertTrue(rune.weapon().get().getTier().getEnchantmentValue()>heavy.weapon().get().getTier().getEnchantmentValue(),"Conductive metal has greater enchantability");
        helper.succeed();
    }
}
