package com.huntersandgates.test;

import com.huntersandgates.equipment.*;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class ArtifactActivationGameTests {
    @GameTest(template="empty",batch="equipment_artifacts",timeoutTicks=60)
    public static void failedSlotPaymentCannotGrantFreeArtifactEffect(GameTestHelper helper){
        try(var fixture=TestHunters.awakened(helper)){
            var player=fixture.player;
            var pendant=new ItemStack(ArtifactContent.GUARDIAN_PENDANT.get());
            var access=new ArtifactActivation.Access(){
                public ItemStack read(){return pendant.copy();}
                public boolean replace(ItemStack before,ItemStack after){return false;}
            };
            var result=ArtifactActivation.activate(player,ArtifactActivation.Kind.GUARDIAN,access);
            helper.assertTrue(result==ArtifactActivation.Result.SLOT_CHANGED
                &&!player.hasEffect(MobEffects.ABSORPTION)&&pendant.getDamageValue()==0
                &&ArtifactCooldowns.remaining(player,ArtifactCooldowns.GUARDIAN_PENDANT)==0,"Failed debit gives no effect and no phantom cooldown");
            if(!ModList.get().isLoaded("curios")){
                helper.assertTrue(CuriosArtifactAccess.activate(player,ArtifactActivation.Kind.GUARDIAN)==ArtifactActivation.Result.UNAVAILABLE
                    &&CuriosArtifactAccess.activate(player,ArtifactActivation.Kind.REGENERATION)==ArtifactActivation.Result.UNAVAILABLE,
                    "Absent optional Curios fails closed without touching hand artifacts");
            }
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch="equipment_artifacts",timeoutTicks=60)
    public static void tournamentArtifactsCannotSpendOrGrantEffects(GameTestHelper helper){
        try(var fixture=TestHunters.awakened(helper)){
            var player=fixture.player;
            helper.assertTrue(com.huntersandgates.tournament.TournamentSuppression.begin(player,
                com.huntersandgates.platform.HumanPotential.Rank.E,java.util.UUID.randomUUID()),"Tournament suppression starts");
            try{
                var pendant=new ItemStack(ArtifactContent.GUARDIAN_PENDANT.get());
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,pendant);
                ArtifactActivation.useInHand(ArtifactActivation.Kind.GUARDIAN,player.level(),player,net.minecraft.world.InteractionHand.MAIN_HAND);
                helper.assertTrue(pendant.getDamageValue()==0&&!player.hasEffect(MobEffects.ABSORPTION)
                    &&ArtifactCooldowns.remaining(player,ArtifactCooldowns.GUARDIAN_PENDANT)==0,
                    "Suppression blocks artifact before charge or cooldown");
                var frame=new ItemStack(ArtifactContent.AEGIS_FRAME.get());
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,frame);
                helper.assertTrue(UniqueAegisService.awaken(player,net.minecraft.world.InteractionHand.MAIN_HAND)==ArtifactActivation.Result.INELIGIBLE
                    &&ItemStack.matches(player.getMainHandItem(),frame),"Suppression blocks unique issuance");
            }finally{com.huntersandgates.tournament.TournamentSuppression.end(player);}
        }
        helper.succeed();
    }

    @GameTest(template="empty",batch="equipment_artifacts",timeoutTicks=60)
    public static void phantomCloakPaysForNativeInvisibilityWithoutRefilling(GameTestHelper helper){
        try(var first=TestHunters.awakened(helper);var second=TestHunters.awakened(helper)){
            var player=first.player;
            var other=second.player;
            var hand=net.minecraft.world.InteractionHand.MAIN_HAND;
            var off=net.minecraft.world.InteractionHand.OFF_HAND;
            var item=ArtifactContent.PHANTOM_CLOAK.get();
            player.setItemInHand(hand,new ItemStack(item));
            player.setItemInHand(off,new ItemStack(item));
            helper.assertTrue(!player.hasEffect(MobEffects.INVISIBILITY),"Fresh player has no prior concealment");
            item.use(helper.getLevel(),player,hand);
            helper.assertTrue(player.hasEffect(MobEffects.INVISIBILITY)
                &&player.getEffect(MobEffects.INVISIBILITY).getDuration()==PhantomCloakItem.DURATION_TICKS
                &&PhantomCloakItem.remaining(player.getMainHandItem())==3
                &&ArtifactCooldowns.remaining(player,ArtifactCooldowns.PHANTOM_CLOAK)==1800,
                "Native concealment consumes exactly one real charge and reserves persisted cooldown");
            item.use(helper.getLevel(),player,off);
            helper.assertTrue(PhantomCloakItem.remaining(player.getOffhandItem())==4,"Existing concealment cannot be refreshed");
            player.removeEffect(MobEffects.INVISIBILITY);
            player.getCooldowns().removeCooldown(item);
            item.use(helper.getLevel(),player,off);
            helper.assertTrue(!player.hasEffect(MobEffects.INVISIBILITY)
                &&PhantomCloakItem.remaining(player.getOffhandItem())==4,"Duplicate hand copy cannot bypass persistent cooldown");
            var saved=ItemStack.parse(helper.getLevel().registryAccess(),player.getMainHandItem().save(helper.getLevel().registryAccess())).orElseThrow();
            helper.assertTrue(PhantomCloakItem.remaining(saved)==3,"Native serialization retains charges");
            net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,saved,
                tag->tag.putInt(PhantomCloakItem.SPENT,PhantomCloakItem.CHARGES-1));
            other.setItemInHand(hand,saved);
            item.use(helper.getLevel(),other,hand);
            helper.assertTrue(other.hasEffect(MobEffects.INVISIBILITY)&&other.getMainHandItem().isEmpty(),"Final paid charge consumes the ordinary cloak");
            var invalid=new ItemStack(item);
            net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,invalid,
                tag->tag.putInt(PhantomCloakItem.SPENT,-1));
            helper.assertTrue(PhantomCloakItem.remaining(invalid)==0,"Malformed charges fail closed");
            helper.assertTrue(!item.isValidRepairItem(new ItemStack(item),new ItemStack(EquipmentContent.MITHRIL_INGOT.get())),"No repairable charge pool");
        }
        helper.succeed();
    }
}
