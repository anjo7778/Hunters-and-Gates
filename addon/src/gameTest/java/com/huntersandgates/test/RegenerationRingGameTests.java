package com.huntersandgates.test;

import com.huntersandgates.equipment.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class RegenerationRingGameTests {
    @GameTest(template="empty",batch="equipment_artifacts",timeoutTicks=60)
    public static void regenerationRingUsesRealEffectFiniteChargesAndSavedPlayerCooldown(GameTestHelper helper){
        try(var actor=TestHunters.awakened(helper);var recipient=TestHunters.awakened(helper)){
            var player=actor.player;
            var ring=ArtifactContent.REGENERATION_RING.get();var stack=new ItemStack(ring);var copy=new ItemStack(ring);
            player.setItemInHand(InteractionHand.MAIN_HAND,stack);player.setItemInHand(InteractionHand.OFF_HAND,copy);
            helper.assertTrue(stack.getMaxStackSize()==1&&!stack.isDamageableItem(),"Nonrepairable finite custom charges");
            player.setHealth(player.getMaxHealth());
            ring.use(helper.getLevel(),player,InteractionHand.MAIN_HAND);
            helper.assertTrue(!player.hasEffect(MobEffects.REGENERATION)&&RegenerationRingItem.remaining(stack)==6,"Full health does not waste a charge");
            player.setHealth(Math.max(1F,player.getMaxHealth()-6F));
            player.addEffect(new MobEffectInstance(MobEffects.REGENERATION,400,2));
            ring.use(helper.getLevel(),player,InteractionHand.MAIN_HAND);
            helper.assertTrue(player.getEffect(MobEffects.REGENERATION).getAmplifier()==2
                &&RegenerationRingItem.remaining(stack)==6,"Existing stronger regeneration is not overwritten");
            player.removeEffect(MobEffects.REGENERATION);
            player.getPersistentData().putString("unrelated_fixture","keep");
            ring.use(helper.getLevel(),player,InteractionHand.MAIN_HAND);
            stack=player.getMainHandItem();
            var effect=player.getEffect(MobEffects.REGENERATION);
            helper.assertTrue(effect!=null&&effect.getAmplifier()==1&&effect.getDuration()==200
                &&RegenerationRingItem.remaining(stack)==5&&player.getCooldowns().isOnCooldown(ring),"Real native healing effect and one charge consumed");
            var key=ArtifactCooldowns.REGENERATION_RING;
            helper.assertTrue(ArtifactCooldowns.remaining(player,key)==1800&&player.getPersistentData().getString("unrelated_fixture").equals("keep"),
                "Exact saved cooldown and unrelated data preserved");
            player.removeEffect(MobEffects.REGENERATION);player.getCooldowns().removeCooldown(ring);
            ring.use(helper.getLevel(),player,InteractionHand.OFF_HAND);
            helper.assertTrue(!player.hasEffect(MobEffects.REGENERATION)&&RegenerationRingItem.remaining(player.getOffhandItem())==6,
                "Clearing transient cooldown cannot reactivate another copy");
            var saved=player.getPersistentData().copy();long now=helper.getLevel().getServer().overworld().getGameTime();
            helper.assertTrue(ArtifactCooldowns.remaining(saved,key,now)==1800
                &&ArtifactCooldowns.remaining(saved,key,now+1799)==1&&ArtifactCooldowns.remaining(saved,key,now+1800)==0,
                "Saved player record retains exact world-tick deadline");
            var corrupted=saved.copy();corrupted.putString("PlayerPersisted","bad");
            helper.assertTrue(ArtifactCooldowns.remaining(corrupted,key,now)==Long.MAX_VALUE,"Malformed saved cooldown cannot reset");
            var restored=ItemStack.parse(helper.getLevel().registryAccess(),stack.save(helper.getLevel().registryAccess())).orElseThrow();
            helper.assertTrue(RegenerationRingItem.remaining(restored)==5,"Real serialized item retains its paid charge count");
            // Separate genuine recipient can use a transferred item. The
            // player's cooldown is shared across copies, not unique ownership.
            var last=restored.copy();CustomData.update(DataComponents.CUSTOM_DATA,last,t->t.putInt(RegenerationRingItem.SPENT,5));
            recipient.player.setHealth(Math.max(1F,recipient.player.getMaxHealth()-6F));
            recipient.player.setItemInHand(InteractionHand.MAIN_HAND,last);
            ring.use(helper.getLevel(),recipient.player,InteractionHand.MAIN_HAND);
            helper.assertTrue(recipient.player.getMainHandItem().isEmpty()&&recipient.player.hasEffect(MobEffects.REGENERATION),"Final charge consumes item");
            var malformed=new ItemStack(ring);CustomData.update(DataComponents.CUSTOM_DATA,malformed,t->t.putInt(RegenerationRingItem.SPENT,-1));
            helper.assertTrue(RegenerationRingItem.remaining(malformed)==0,"Malformed charge count fails closed");
        }
        helper.succeed();
    }
}
