package com.huntersandgates.test;

import com.huntersandgates.equipment.*;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class UniqueAegisGameTests {
    @GameTest(template="empty",batch="equipment_unique_artifact",timeoutTicks=80)
    public static void worldUniqueAegisHasOneIdentityAndGuardedPaidTokenTransitions(GameTestHelper helper){
        try(var a=TestHunters.awakened(helper);var b=TestHunters.awakened(helper);var c=TestHunters.awakened(helper)){
            var owner=a.player;var receiver=b.player;var outsider=c.player;
            var ledger=UniqueAegisLedger.get(owner.getServer());
            helper.assertTrue(ledger.healthy()&&!ledger.issued(),"Fresh disposable world unique ledger");
            var frame=ArtifactContent.AEGIS_FRAME.get();
            owner.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(frame));
            receiver.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(frame));
            frame.use(helper.getLevel(),owner,InteractionHand.MAIN_HAND);
            var minted=owner.getMainHandItem().copy();var first=ledger.current().orElseThrow();
            helper.assertTrue(minted.is(ArtifactContent.ETERNAL_AEGIS.get())&&UniqueAegisService.authorized(first,owner.getUUID(),minted),
                "Real precursor replaced by the one issued world identity");
            frame.use(helper.getLevel(),receiver,InteractionHand.MAIN_HAND);
            helper.assertTrue(receiver.getMainHandItem().is(frame)&&ledger.current().filter(first::equals).isPresent(),"Second actual precursor cannot mint another");
            outsider.setItemInHand(InteractionHand.MAIN_HAND,minted.copy());
            ArtifactContent.ETERNAL_AEGIS.get().use(helper.getLevel(),outsider,InteractionHand.MAIN_HAND);
            helper.assertTrue(!outsider.hasEffect(MobEffects.ABSORPTION)&&ledger.current().filter(first::equals).isPresent(),"Foreign copied token is inert");
            owner.setItemInHand(InteractionHand.OFF_HAND,minted.copy());
            ArtifactContent.ETERNAL_AEGIS.get().use(helper.getLevel(),owner,InteractionHand.MAIN_HAND);
            var used=ledger.current().orElseThrow();
            var current=owner.getMainHandItem().copy();
            helper.assertTrue(owner.hasEffect(MobEffects.ABSORPTION)&&owner.getAbsorptionAmount()>=8F
                &&used.identity().equals(first.identity())&&used.revision()==first.revision()+1
                &&!used.token().equals(first.token())&&UniqueAegisService.authorized(used,owner.getUUID(),current)
                &&!UniqueAegisService.authorized(used,owner.getUUID(),minted),"Actual unique ward and stale bearer invalidation");
            owner.removeEffect(MobEffects.ABSORPTION);owner.setAbsorptionAmount(0);
            owner.getCooldowns().removeCooldown(ArtifactContent.ETERNAL_AEGIS.get());
            ArtifactContent.ETERNAL_AEGIS.get().use(helper.getLevel(),owner,InteractionHand.OFF_HAND);
            helper.assertTrue(!owner.hasEffect(MobEffects.ABSORPTION)&&ledger.current().filter(used::equals).isPresent(),"Same-owner clone cannot replay");
            receiver.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            helper.assertTrue(!UniqueAegisService.accept(receiver,owner)&&UniqueAegisService.offer(owner,receiver)
                &&!UniqueAegisService.accept(outsider,owner),"Recipient consent required and third party denied");
            helper.assertTrue(UniqueAegisService.accept(receiver,owner)&&owner.getMainHandItem().isEmpty(),"Exact physical handoff succeeds once");
            var transferred=ledger.current().orElseThrow();var received=receiver.getMainHandItem();
            helper.assertTrue(transferred.identity().equals(first.identity())&&transferred.owner().equals(receiver.getUUID())
                &&transferred.revision()==used.revision()+1&&transferred.readyAt()==used.readyAt()
                &&UniqueAegisService.authorized(transferred,receiver.getUUID(),received)
                &&!UniqueAegisService.authorized(transferred,owner.getUUID(),current)
                &&!UniqueAegisService.accept(receiver,owner),"Transfer retains identity and world cooldown, revokes all earlier copies");
            ArtifactContent.ETERNAL_AEGIS.get().use(helper.getLevel(),receiver,InteractionHand.MAIN_HAND);
            helper.assertTrue(!receiver.hasEffect(MobEffects.ABSORPTION),"Recipient cannot reset the world's cooldown");
            var saved=ledger.save(new CompoundTag(),helper.getLevel().registryAccess());
            var loaded=UniqueAegisLedger.load(saved,helper.getLevel().registryAccess());
            var stack=ItemStack.parse(helper.getLevel().registryAccess(),received.save(helper.getLevel().registryAccess())).orElseThrow();
            helper.assertTrue(loaded.issued()&&loaded.current().filter(transferred::equals).isPresent()
                &&UniqueAegisService.authorized(loaded.current().orElseThrow(),receiver.getUUID(),stack),"Real serialized ledger and item agree");
            var malformed=saved.copy();malformed.remove("claim");
            var blocked=UniqueAegisLedger.load(malformed,helper.getLevel().registryAccess());
            helper.assertTrue(!blocked.healthy()&&blocked.issued()&&blocked.current().isEmpty()
                &&blocked.save(new CompoundTag(),helper.getLevel().registryAccess()).equals(malformed),"Malformed saved ownership fails closed and remains preserved");
            helper.assertTrue(helper.getLevel().getRecipeManager().byKey(ResourceLocation.parse("huntersgates:eternal_aegis")).isEmpty(),
                "Active world-unique item has no repeatable recipe");
        }
        helper.succeed();
    }
}
