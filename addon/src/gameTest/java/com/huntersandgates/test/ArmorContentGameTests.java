package com.huntersandgates.test;
import com.huntersandgates.equipment.ArmorContent;
import com.huntersandgates.equipment.EquipmentContent;
import java.util.List;
import java.util.HashSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class ArmorContentGameTests {
    @GameTest(template = "empty", batch = "equipment_content", timeoutTicks = 40)
    public static void twoNativeArmorSetsHaveDistinctSlotsRecipesAndRepair(GameTestHelper helper) {
        for (var set : List.of(ArmorContent.frostSet(), ArmorContent.blazeSet())) {
            var slots = new HashSet<>();
            int total = 0;
            var wearer = EntityType.ZOMBIE.create(helper.getLevel());
            helper.assertTrue(wearer != null, "Native humanoid can wear armor");
            for (ArmorItem item : set) {
                var id = BuiltInRegistries.ITEM.getKey(item);
                helper.assertTrue(id.getNamespace().equals("huntersgates"), "Stable armor item ID");
                helper.assertTrue(slots.add(item.getEquipmentSlot()), "One item per equipment slot");
                helper.assertTrue(item.isValidRepairItem(new ItemStack(item),
                    new ItemStack(EquipmentContent.MITHRIL_INGOT.get())), "Mithril repairs armor");
                helper.assertTrue(!item.isValidRepairItem(new ItemStack(item),
                    new ItemStack(Items.IRON_INGOT)), "Iron cannot repair mithril armor");
                helper.assertTrue(helper.getLevel().getRecipeManager().byKey(id).isPresent()!=
                    helper.getLevel().getRecipeManager().byKey(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("huntersgates","forgeworks/"+id.getPath())).isPresent(),
                    "Exactly one armor manufacturing route");
                var stack = new ItemStack(item);
                helper.assertTrue(stack.isDamageableItem() && stack.getMaxStackSize()==1, "Native durable armor");
                wearer.setItemSlot(item.getEquipmentSlot(), stack);
                helper.assertTrue(wearer.getItemBySlot(item.getEquipmentSlot()).is(item), "Actual native equipment slot");
                total += item.getDefense();
            }
            helper.assertTrue(slots.size()==4 && total==15, "Bounded complete set defense");
            wearer.discard();
        }
        helper.assertTrue(ArmorContent.RUNEFROST.get()!=ArmorContent.RUNEBLAZE.get(), "Distinct registered materials");
        helper.succeed();
    }
}
