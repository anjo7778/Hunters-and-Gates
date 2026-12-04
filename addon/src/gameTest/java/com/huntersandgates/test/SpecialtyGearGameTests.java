package com.huntersandgates.test;

import com.huntersandgates.equipment.*;
import java.util.List;
import java.util.HashSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class SpecialtyGearGameTests {
    @GameTest(template="empty",batch="equipment_content",timeoutTicks=40)
    public static void heavyAndMageArmorHaveDistinctNativeRoles(GameTestHelper helper){
        var sets=List.of(SpecialtyArmorContent.guardianSet(),SpecialtyArmorContent.arcanistSet());
        var metals=List.of(AdvancedMetalContent.ADAMANTITE,AdvancedMetalContent.ORICHALCUM);
        int[] defense={20,13},enchant={14,30},durability={2090,1650};
        for(int i=0;i<2;i++){
            var slots=new HashSet<>();
            int total=0,uses=0;
            var wearer=EntityType.ZOMBIE.create(helper.getLevel());
            helper.assertTrue(wearer!=null,"Create native armor wearer");
            for(var item:sets.get(i)){
                var stack=new ItemStack(item);
                helper.assertTrue(slots.add(item.getEquipmentSlot()),"Distinct slots");
                helper.assertTrue(item.getEnchantmentValue()==enchant[i],"Specialty enchantability");
                helper.assertTrue(item.isValidRepairItem(stack,new ItemStack(metals.get(i).ingot().get())),"Correct specialty repair material");
                helper.assertTrue(!item.isValidRepairItem(stack,new ItemStack(metals.get(1-i).ingot().get())),"No cross-metal repair");
                helper.assertTrue(helper.getLevel().getRecipeManager().byKey(BuiltInRegistries.ITEM.getKey(item)).isPresent()!=
                    helper.getLevel().getRecipeManager().byKey(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("huntersgates","forgeworks/"+BuiltInRegistries.ITEM.getKey(item).getPath())).isPresent(),
                    "Exactly one armor manufacturing route");
                wearer.setItemSlot(item.getEquipmentSlot(),stack);
                helper.assertTrue(wearer.getItemBySlot(item.getEquipmentSlot()).is(item),"Actual native equipment");
                total+=item.getDefense();uses+=stack.getMaxDamage();
            }
            helper.assertTrue(slots.size()==4&&total==defense[i]&&uses==durability[i],"Bounded set totals");
            wearer.discard();
        }
        helper.succeed();
    }
    @GameTest(template="empty",batch="equipment_content",timeoutTicks=40)
    public static void exceptionalDepositsRefineWithoutRepeatableDivineAlloyRecipe(GameTestHelper helper){
        for(var deposit:EndgameMaterialContent.deposits()){
            var ore=deposit.ore().get();
            helper.assertTrue(deposit.oreItem().get().getBlock()==ore,"Registered ore block item");
            String id=BuiltInRegistries.BLOCK.getKey(ore).getPath();
            String name=id.substring(0,id.length()-4);
            for(String recipe:List.of(name+"_ingot",name+"_ingot_blasting")){
                helper.assertTrue(helper.getLevel().getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath("huntersgates",recipe)).isPresent(),"Native refining recipe");
            }
        }
        helper.assertTrue(helper.getLevel().getRecipeManager().byKey(BuiltInRegistries.ITEM.getKey(EndgameMaterialContent.DIVINE_ALLOY.get())).isEmpty(),"No ordinary Divine Alloy recipe");
        helper.succeed();
    }
    @GameTest(template="empty",batch="equipment_content",timeoutTicks=40)
    public static void guardianPendantUsesRealNativeEffectAndFiniteCharges(GameTestHelper helper){
        try(var fixture=TestHunters.awakened(helper);var recipient=TestHunters.awakened(helper)){
            var player=fixture.player;
            var pendant=ArtifactContent.GUARDIAN_PENDANT.get();
            var first=new ItemStack(pendant);
            var second=new ItemStack(pendant);
            player.setItemInHand(InteractionHand.MAIN_HAND,first);
            player.setItemInHand(InteractionHand.OFF_HAND,second);
            helper.assertTrue(helper.getLevel().getRecipeManager().byKey(BuiltInRegistries.ITEM.getKey(pendant)).isPresent()!=
                helper.getLevel().getRecipeManager().byKey(ResourceLocation.parse("huntersgates:forgeworks/guardian_pendant")).isPresent(),
                "Exactly one artifact manufacturing route");
            helper.assertTrue(first.getMaxDamage()==GuardianPendantItem.CHARGES&&first.getMaxStackSize()==1,"Finite single-stack artifact");
            pendant.use(helper.getLevel(),player,InteractionHand.MAIN_HAND);
            helper.assertTrue(player.hasEffect(MobEffects.ABSORPTION)&&player.getAbsorptionAmount()>=4F,"Actual native protection");
            helper.assertTrue(player.getMainHandItem().getDamageValue()==1&&player.getCooldowns().isOnCooldown(pendant),"Exactly one charge and shared cooldown");
            pendant.use(helper.getLevel(),player,InteractionHand.OFF_HAND);
            helper.assertTrue(player.getOffhandItem().getDamageValue()==0,"Other pendant cannot bypass cooldown");
            player.getCooldowns().removeCooldown(pendant);
            var existing=player.getEffect(MobEffects.ABSORPTION);
            pendant.use(helper.getLevel(),player,InteractionHand.OFF_HAND);
            helper.assertTrue(player.getOffhandItem().getDamageValue()==0&&player.getEffect(MobEffects.ABSORPTION)==existing,"Cannot refresh an existing ward");
            player.removeEffect(MobEffects.ABSORPTION);player.setAbsorptionAmount(0);
            player.getCooldowns().removeCooldown(pendant);
            pendant.use(helper.getLevel(),player,InteractionHand.OFF_HAND);
            helper.assertTrue(!player.hasEffect(MobEffects.ABSORPTION)&&player.getOffhandItem().getDamageValue()==0
                &&ArtifactCooldowns.remaining(player,ArtifactCooldowns.GUARDIAN_PENDANT)==900,
                "Saved cooldown prevents reactivation even if transient cooldown is cleared");
            var last=player.getMainHandItem().copy();last.setDamageValue(GuardianPendantItem.CHARGES-1);
            var other=recipient.player;other.setItemInHand(InteractionHand.MAIN_HAND,last);
            other.addEffect(new MobEffectInstance(MobEffects.ABSORPTION,400,2));
            pendant.use(helper.getLevel(),other,InteractionHand.MAIN_HAND);
            helper.assertTrue(other.getMainHandItem().getDamageValue()==GuardianPendantItem.CHARGES-1
                &&other.getEffect(MobEffects.ABSORPTION).getAmplifier()==2,"Stronger native absorption preserved");
            other.removeEffect(MobEffects.ABSORPTION);other.setAbsorptionAmount(0);
            pendant.use(helper.getLevel(),other,InteractionHand.MAIN_HAND);
            helper.assertTrue(other.getMainHandItem().isEmpty()&&other.hasEffect(MobEffects.ABSORPTION),"Last charge consumes the transferred pendant");
        }
        helper.succeed();
    }
}
