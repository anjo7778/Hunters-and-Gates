package com.huntersandgates.test;

import com.huntersandgates.equipment.*;
import com.huntersandgates.test.equipment.AegisGameTestDiscoveryFixture;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Native ward/damage and save component test with disclosed controlled core and NPC service authorization. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class AegisEvolutionGameTests {
    @GameTest(template="empty",batch="evolution_aegis",timeoutTicks=80)
    public static void nativeEvolutionAegisEarnsOneRealAbsorbedHostileAttack(GameTestHelper helper){
        var level=helper.getLevel();var server=level.getServer();var finder=UUID.randomUUID();
        AegisGameTestDiscoveryFixture.withIsolatedWardReceipt(server,finder,core->{
            var ledger=UniqueAegisLedger.get(server);var registries=level.registryAccess();
            helper.assertTrue(!ledger.evolutionEnabled()&&ledger.evolution().equals(AegisEvolution.EMPTY),"Default never invents artifact history");
            var actor=EntityType.SHEEP.create(level);var enemy=EntityType.ZOMBIE.create(level);
            helper.assertTrue(actor!=null&&enemy!=null,"Real native entities exist");
            var pos=helper.absolutePos(new BlockPos(2,2,2));
            try{
                actor.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);actor.setNoGravity(true);actor.setNoAi(true);
                actor.getAttribute(Attributes.MAX_HEALTH).setBaseValue(40);actor.setHealth(40);
                enemy.setPos(pos.getX()+1.5,pos.getY(),pos.getZ()+.5);enemy.setNoGravity(true);
                helper.assertTrue(level.addFreshEntity(actor)&&level.addFreshEntity(enemy),"Native bodies actually join");
                // The exact controlled body and authentic original slots exercise the existing trusted service.
                java.util.function.Predicate<net.minecraft.world.entity.LivingEntity> allowed=a->a==actor&&level.getEntity(actor.getUUID())==actor;
                actor.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(ArtifactContent.AEGIS_FRAME.get()));
                actor.setItemInHand(InteractionHand.OFF_HAND,core.copy());
                var inputs=new UniqueAegisService.AwakeningAccess(){
                    public ItemStack frame(){return actor.getMainHandItem();}
                    public ItemStack core(){return actor.getOffhandItem();}
                    public boolean replace(ItemStack expectedFrame,ItemStack expectedCore,ItemStack restored){
                        if(!ItemStack.matches(frame(),expectedFrame)||!ItemStack.matches(core(),expectedCore))return false;
                        actor.setItemInHand(InteractionHand.MAIN_HAND,restored.copy());
                        actor.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);return true;
                    }
                };
                helper.assertTrue(UniqueAegisService.awakenNpc(actor,finder,inputs,allowed)==ArtifactActivation.Result.ACTIVATED,
                    "Existing unique service consumes controlled originals");
                try { EvolutionOwnerCommands.assertConsoleDenied(helper,"hunteraegisevolution enable"); }
                catch(com.mojang.brigadier.exceptions.CommandSyntaxException invalid){throw new AssertionError(invalid);}
                helper.assertTrue(!ledger.evolutionEnabled(),"Rejected console cannot alter the isolated artifact policy");
                command(helper,"hunteraegisevolution enable");
                var access=new ArtifactActivation.Access(){
                    public ItemStack read(){return actor.getMainHandItem();}
                    public boolean replace(ItemStack expected,ItemStack replacement){
                        if(!ItemStack.matches(read(),expected))return false;
                        actor.setItemInHand(InteractionHand.MAIN_HAND,replacement.copy());return true;
                    }
                };
                helper.assertTrue(UniqueAegisService.activateNpc(actor,finder,access,allowed)==ArtifactActivation.Result.ACTIVATED
                    &&actor.hasEffect(MobEffects.ABSORPTION)&&actor.getAbsorptionAmount()>=8F
                    &&ledger.evolution().guardedActivations()==0,"Paid ward alone grants no milestone");
                var paid=ledger.current().orElseThrow();var stale=access.read().copy();
                // Cancelled and zero hits never qualify.
                java.util.function.Consumer<net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent> cancel=e->{
                    if(e.getEntity()==actor)e.setCanceled(true);
                };
                enemy.setTarget(actor);
                var bus=net.neoforged.neoforge.common.NeoForge.EVENT_BUS;
                bus.addListener(cancel);
                try{actor.hurt(level.damageSources().mobAttack(enemy),20);}finally{bus.unregister(cancel);}
                helper.assertTrue(ledger.evolution().guardedActivations()==0&&actor.getAbsorptionAmount()>=8F,
                    "Cancelled native attack leaves the ward uncredited");
                actor.invulnerableTime=0;actor.hurtTime=0;
                float absorption=actor.getAbsorptionAmount();
                actor.hurt(level.damageSources().mobAttack(enemy),12);
                helper.assertTrue(actor.getAbsorptionAmount()<absorption&&ledger.evolution().guardedActivations()==1
                    &&ledger.evolution().lastRevision()==paid.revision(),"Actual native absorbed hostile hit earns one exact paid ward milestone");
                actor.invulnerableTime=0;actor.hurtTime=0;
                actor.hurt(level.damageSources().mobAttack(enemy),2);
                helper.assertTrue(ledger.evolution().guardedActivations()==1
                    &&UniqueAegisService.activateNpc(actor,finder,access,allowed)!=ArtifactActivation.Result.ACTIVATED,
                    "More damage and cooldown retry cannot award another milestone or free ward");
                UUID recipient=UUID.randomUUID();
                helper.assertTrue(UniqueAegisService.rotateCustody(server,finder,recipient,access)==ArtifactActivation.Result.ACTIVATED
                    &&ledger.evolution().guardedActivations()==1
                    &&ledger.current().orElseThrow().readyAt()==paid.readyAt()
                    &&!UniqueAegisService.authorized(ledger.current().orElseThrow(),finder,stale),
                    "Real token rotation preserves earned lineage and cooldown; old token is invalid");
                var saved=ledger.save(new CompoundTag(),registries);
                var restored=UniqueAegisLedger.load(saved,registries);
                helper.assertTrue(saved.getInt("schema")==3&&restored.healthy()
                    &&restored.evolution().equals(ledger.evolution())&&restored.current().equals(ledger.current())
                    &&restored.save(new CompoundTag(),registries).equals(saved),"Native codec retains evolution and the same owner");
                command(helper,"hunteraegisevolution disable");
                helper.assertTrue(!ledger.evolutionEnabled()&&ledger.evolution().guardedActivations()==1
                    &&ledger.evolution().durationTicks(false)==UniqueAegisService.DURATION,
                    "Disabling future growth preserves the earned history and original duration");
                var malformed=saved.copy();malformed.getCompound("evolution").putLong("last_revision",Long.MAX_VALUE);
                var quarantined=UniqueAegisLedger.load(malformed,registries);
                helper.assertTrue(!quarantined.healthy()&&quarantined.save(new CompoundTag(),registries).equals(malformed),
                    "Invalid growth lineage stays read-only rather than minting progress");
            }finally{actor.discard();enemy.discard();}
        });
        helper.succeed();
    }
    private static void command(GameTestHelper helper,String text){
        try{
            EvolutionOwnerCommands.execute(helper,text);
        }catch(com.mojang.brigadier.exceptions.CommandSyntaxException invalid){throw new AssertionError(invalid);}
    }
}
