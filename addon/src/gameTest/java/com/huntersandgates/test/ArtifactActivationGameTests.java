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
    @GameTest(template="empty",batch="equipment_artifacts",timeoutTicks=80)
    public static void manaHeartPaysRealChargeToRestoreOnlyNativeSpendableMana(GameTestHelper helper){
        try(var fixture=TestHunters.awakened(helper);var other=TestHunters.awakened(helper);var civilian=TestHunters.unawakened(helper)){
            var player=fixture.player;var state=fixture.state();var item=ArtifactContent.MANA_HEART.get();
            var hand=net.minecraft.world.InteractionHand.MAIN_HAND;var off=net.minecraft.world.InteractionHand.OFF_HAND;
            var max=net.solocraft.api.HunterMana.maximum(player);
            helper.assertTrue(Double.isFinite(max)&&max>0,"Actual native maximum");
            state.MP=max;
            player.setItemInHand(hand,new ItemStack(item));
            item.use(helper.getLevel(),player,hand);
            helper.assertTrue(state.MP==max&&ManaHeartItem.remaining(player.getMainHandItem())==5
                &&ArtifactCooldowns.remaining(player,ArtifactCooldowns.MANA_HEART)==0,"Full native mana spends nothing");
            state.MP=max/2;double before=state.MP,expected=ManaHeartItem.gain(before,max);
            helper.assertTrue(expected>0,"Native mana deficit");
            var snapshot=player.getMainHandItem().copy();
            var failed=new ArtifactActivation.Access(){
                public ItemStack read(){return snapshot.copy();}
                public boolean replace(ItemStack from,ItemStack to){return false;}
            };
            helper.assertTrue(ArtifactActivation.activate(player,ArtifactActivation.Kind.MANA_HEART,failed)==ArtifactActivation.Result.SLOT_CHANGED
                &&state.MP==before&&ArtifactCooldowns.remaining(player,ArtifactCooldowns.MANA_HEART)==0,"Failed debit cannot restore native mana");
            var nativeMaximum=state.Mana;var level=state.Level;boolean system=state.Player;
            item.use(helper.getLevel(),player,hand);
            helper.assertTrue(Math.abs(net.solocraft.api.HunterMana.current(player)-(before+expected))<1e-7
                &&state.Mana==nativeMaximum&&state.Level==level&&state.Player==system
                &&ManaHeartItem.remaining(player.getMainHandItem())==4
                &&ArtifactCooldowns.remaining(player,ArtifactCooldowns.MANA_HEART)==2400,
                "Only actual native MP changes; exactly one paid charge and persisted cooldown");
            player.getCooldowns().removeCooldown(item);
            player.setItemInHand(off,new ItemStack(item));state.MP=before;
            item.use(helper.getLevel(),player,off);
            helper.assertTrue(state.MP==before&&ManaHeartItem.remaining(player.getOffhandItem())==5,
                "Another hand copy cannot bypass shared deadline");
            var saved=ItemStack.parse(helper.getLevel().registryAccess(),player.getMainHandItem().save(helper.getLevel().registryAccess())).orElseThrow();
            helper.assertTrue(ManaHeartItem.remaining(saved)==4,"Actual native stack serialization retains remaining charges");
            net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,saved,
                tag->tag.putInt(ManaHeartItem.SPENT,4));
            other.state().MP=0;other.player.setItemInHand(hand,saved);
            double otherGain=ManaHeartItem.gain(0,net.solocraft.api.HunterMana.maximum(other.player));
            item.use(helper.getLevel(),other.player,hand);
            helper.assertTrue(otherGain>0&&Math.abs(other.state().MP-otherGain)<1e-7&&other.player.getMainHandItem().isEmpty(),
                "Last real charge consumes the item and restores bounded native MP");
            civilian.state().MP=0;civilian.player.setItemInHand(hand,new ItemStack(item));
            item.use(helper.getLevel(),civilian.player,hand);
            helper.assertTrue(civilian.state().MP==0&&ManaHeartItem.remaining(civilian.player.getMainHandItem())==5,
                "Unawakened actor cannot acquire mana from this artifact");
            var invalid=new ItemStack(item);
            net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,invalid,
                tag->tag.putString(ManaHeartItem.SPENT,"forged"));
            helper.assertTrue(ManaHeartItem.remaining(invalid)==0&&!item.isValidRepairItem(new ItemStack(item),
                new ItemStack(RankedCrystalContent.SS.item().get())),"Malformed metadata and ordinary repair cannot refill charges");
            helper.assertTrue(ManaHeartItem.gain(0,100)==15&&ManaHeartItem.gain(0,1000)==80&&ManaHeartItem.gain(99,100)==1
                &&ManaHeartItem.gain(Double.NaN,100)==0&&ManaHeartItem.gain(-1,100)==0&&ManaHeartItem.gain(0,Double.POSITIVE_INFINITY)==0,
                "Restoration remains finite and cannot exceed missing native mana or fixed ceiling");
        }
        helper.succeed();
    }
}
