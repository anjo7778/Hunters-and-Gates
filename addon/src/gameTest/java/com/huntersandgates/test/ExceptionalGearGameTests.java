package com.huntersandgates.test;

import com.huntersandgates.equipment.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class ExceptionalGearGameTests{
    @GameTest(template="empty",batch="equipment_content",timeoutTicks=60)
    public static void exceptionalGearIsNativeDurableRepairableAndNotManufacturable(GameTestHelper helper){
        helper.assertTrue(ExceptionalGearContent.ids().size()==10,"Two swords and two full sets");
        for(var name:ExceptionalGearContent.ids()){
            var id=ResourceLocation.parse(name);
            helper.assertTrue(BuiltInRegistries.ITEM.containsKey(id),"Registered item");
            var stack=new ItemStack(BuiltInRegistries.ITEM.get(id));
            var p=EquipmentMarketValue.profile(stack).orElseThrow();
            var profile=GearProfiles.find(stack).orElseThrow();
            helper.assertTrue(p.discoveryOnly()&&!p.unique()&&stack.isDamageableItem()&&ExceptionalGearContent.isExceptional(stack),
                "Native nonunique exceptional gear");
            var repair=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(profile.repair())));
            helper.assertTrue(stack.getItem().isValidRepairItem(stack,repair)
                &&!stack.getItem().isValidRepairItem(stack,new ItemStack(Items.IRON_INGOT)),"Matching exceptional crystal repair only");
            helper.assertTrue(helper.getLevel().getRecipeManager().byKey(id).isEmpty()&&helper.getLevel().getRecipeManager()
                .byKey(ResourceLocation.fromNamespaceAndPath("huntersgates","forgeworks/"+id.getPath())).isEmpty(),"No repeatable manufacturing route");
            var slot=stack.getItem() instanceof ArmorItem armor?armor.getEquipmentSlot():EquipmentSlot.MAINHAND;
            helper.assertTrue(!com.huntersandgates.tournament.TournamentSuppression.itemIssue(stack,slot,
                com.huntersandgates.platform.HumanPotential.Rank.GOD).isEmpty(),"New exceptional gear remains unreviewed for competition");
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch="equipment_content",timeoutTicks=60)
    public static void everyTreasureEntryIsRegisteredTradeableAndDiscoveryOnly(GameTestHelper helper){
        helper.assertTrue(ExceptionalTreasureRules.table().size()==27,"Ten gear, fifteen runestones and two exceptional artifacts");
        for(var entry:ExceptionalTreasureRules.table()){
            var id=ResourceLocation.parse(entry.id());
            helper.assertTrue(BuiltInRegistries.ITEM.containsKey(id),"Actual registered treasure");
            var stack=new ItemStack(BuiltInRegistries.ITEM.get(id));
            var p=EquipmentMarketValue.profile(stack).orElseThrow();
            helper.assertTrue(p.grade().name().equals(entry.grade())&&p.discoveryOnly()&&!p.unique(),
                "Exact nonunique discovery-only profile");
            helper.assertTrue(helper.getLevel().getRecipeManager().byKey(id).isEmpty()&&helper.getLevel().getRecipeManager()
                .byKey(ResourceLocation.fromNamespaceAndPath("huntersgates","forgeworks/"+id.getPath())).isEmpty(),
                "No ordinary manufacturing route");
        }
        helper.succeed();
    }
}
