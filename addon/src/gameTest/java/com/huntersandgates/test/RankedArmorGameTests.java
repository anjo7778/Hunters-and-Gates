package com.huntersandgates.test;

import com.huntersandgates.equipment.*;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class RankedArmorGameTests {
    @GameTest(template="empty",batch="equipment_content",timeoutTicks=80)
    public static void upperArmorIsNativeWearableAndRequiresMatchingCrystalAndRepair(GameTestHelper helper){
        var all=RankedArmorContent.pieces();
        helper.assertTrue(all.size()==20,"Five native four-piece armor sets");
        for(var family:RankedArmorContent.Family.values()){
            var wearer=EntityType.ZOMBIE.create(helper.getLevel());
            helper.assertTrue(wearer!=null,"Actual humanoid armor wearer");
            var slots=new HashSet<>();int total=0;
            try{
                for(var piece:all)if(piece.family()==family){
                    var item=piece.item().get();var stack=new ItemStack(item);
                    var profile=GearProfiles.find(stack).orElseThrow();
                    helper.assertTrue(profile.grade().equals(family.grade())&&slots.add(item.getEquipmentSlot())
                        &&stack.getMaxDamage()==piece.type().getDurability(family.durabilityMultiplier()),
                        "Native grade, slot and durability");
                    var repair=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(family.repairId())));
                    helper.assertTrue(item.isValidRepairItem(stack,repair)&&!item.isValidRepairItem(stack,new ItemStack(Items.IRON_INGOT)),
                        "Exact material repair, not free ordinary iron repair");
                    wearer.setItemSlot(item.getEquipmentSlot(),stack);
                    helper.assertTrue(wearer.getItemBySlot(item.getEquipmentSlot()).is(item),"Actual native armor equipment");
                    total+=item.getDefense();
                    var id=BuiltInRegistries.ITEM.getKey(item);
                    helper.assertTrue(helper.getLevel().getRecipeManager().byKey(id).isPresent()!=helper.getLevel().getRecipeManager()
                        .byKey(ResourceLocation.fromNamespaceAndPath("huntersgates","forgeworks/"+id.getPath())).isPresent(),"Exclusive native or fallback recipe");
                    helper.assertTrue(!com.huntersandgates.tournament.TournamentSuppression.itemIssue(stack,item.getEquipmentSlot(),
                        com.huntersandgates.platform.HumanPotential.Rank.GOD).isEmpty(),"Unreviewed upper armor not admitted to tournaments");
                }
                helper.assertTrue(slots.size()==4&&total==family.totalDefense(),"Exact total native set defense");
            }finally{wearer.discard();}
        }
        helper.succeed();
    }
}
