package com.huntersandgates.test;

import com.huntersandgates.equipment.EndgameMaterialContent;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class EndgameWeaponGameTests {
    @GameTest(template="empty",batch="equipment_content",timeoutTicks=40)
    public static void nativeEndgameWeaponsHaveOwnRepairMaterialsAndFiniteDurability(GameTestHelper helper){
        var weapons=List.of(EndgameMaterialContent.VOIDSTEEL_SABER.get(),EndgameMaterialContent.PRIMORDIUM_GREATBLADE.get());
        var deposits=EndgameMaterialContent.deposits();
        int[] durability={1800,2200},enchantability={18,22};
        for(int i=0;i<weapons.size();i++){
            var weapon=weapons.get(i);var stack=new ItemStack(weapon);
            helper.assertTrue(stack.getMaxStackSize()==1&&stack.getMaxDamage()==durability[i]
                &&weapon.getTier().getEnchantmentValue()==enchantability[i]&&stack.getRarity()==Rarity.EPIC,
                "Distinct native endgame weapon durability, enchantability and rarity");
            helper.assertTrue(weapon.isValidRepairItem(stack,new ItemStack(deposits.get(i).ingot().get()))
                &&!weapon.isValidRepairItem(stack,new ItemStack(deposits.get(1-i).ingot().get()))
                &&!weapon.isValidRepairItem(stack,new ItemStack(Items.NETHERITE_INGOT)),"Native metal-specific repair only");
            var id=BuiltInRegistries.ITEM.getKey(weapon);
            helper.assertTrue(helper.getLevel().getRecipeManager().byKey(id).isPresent()!=helper.getLevel().getRecipeManager()
                .byKey(ResourceLocation.fromNamespaceAndPath("huntersgates","forgeworks/"+id.getPath())).isPresent(),
                "Exactly one available native or ordinary manufacturing path");
        }
        helper.assertTrue(helper.getLevel().getRecipeManager().byKey(ResourceLocation.parse("huntersgates:divine_alloy")).isEmpty(),
            "No repeatable Divine Alloy recipe or implied unique artifact");
        helper.succeed();
    }
}
