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

    private static float actualDamage(GameTestHelper helper,List<ArmorItem> primary,List<ArmorItem> alternate,
                                      int matching,String source){
        var level=helper.getLevel();
        var wearer=EntityType.ZOMBIE.create(level);
        helper.assertTrue(wearer!=null,"Create actual native armor wearer");
        wearer.setNoAi(true);
        var pos=helper.absolutePos(new net.minecraft.core.BlockPos(2,2,2));
        wearer.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
        for(int piece=0;piece<4;piece++){
            var armor=(piece<matching?primary:alternate).get(piece);
            wearer.setItemSlot(armor.getEquipmentSlot(),new ItemStack(armor));
        }
        helper.assertTrue(level.addFreshEntity(wearer),"Add native wearer to the server world");
        try{
            wearer.setHealth(wearer.getMaxHealth());
            float before=wearer.getHealth();
            var damage=switch(source){
                case "freeze"->level.damageSources().freeze();
                case "fire"->level.damageSources().onFire();
                default->level.damageSources().generic();
            };
            helper.assertTrue(wearer.hurt(damage,8F),"Actual native damage is admitted: "+source);
            float taken=before-wearer.getHealth();
            helper.assertTrue(taken>0F,"No immunity or fictitious damage: "+source);
            return taken;
        }finally{wearer.discard();}
    }
    @GameTest(template="empty",batch="equipment_content",timeoutTicks=60)
    public static void matchingRuneArmorReducesOnlyItsNativeElement(GameTestHelper helper){
        var frost=ArmorContent.frostSet();
        var blaze=ArmorContent.blazeSet();
        for(String element:List.of("freeze","fire")){
            var matching=element.equals("freeze")?frost:blaze;
            var other=element.equals("freeze")?blaze:frost;
            float base=actualDamage(helper,matching,other,0,element);
            for(int count:List.of(1,2,4)){
                float taken=actualDamage(helper,matching,other,count,element);
                float expected=base*(1F-com.huntersandgates.equipment.RuneArmorProtection.PER_PIECE*count);
                helper.assertTrue(Math.abs(taken-expected)<.08F,
                    "Matching native slots reduce only the designated damage: "+element+" pieces="+count+" got="+taken+" expected="+expected);
            }
        }
        float physicalFrost=actualDamage(helper,frost,blaze,4,"generic");
        float physicalBlaze=actualDamage(helper,blaze,frost,4,"generic");
        helper.assertTrue(Math.abs(physicalFrost-physicalBlaze)<.01F,"No additional generic protection from either rune");
        helper.succeed();
    }
}
