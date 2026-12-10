package com.huntersandgates.test;

import com.huntersandgates.families.sans.*;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.PowerEngine;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;
import yesman.epicfight.skill.SkillSlots;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class OsteoforgeManifestationGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=160,batch="class_job_osteoforgemanifestationgametests_fe467b52d04b")
    public static void paidManifestationCyclesOriginalWeaponsAndReturnsDisplacedEquipment(GameTestHelper h){
        var f=FormationGameTests.prepare(h,PowerMastery.BEGINNER);
        var p=f.player;
        try{
            f.qualifyJob(h,com.huntersandgates.monarch.MonarchTechniques.JUDGMENT_MANIFESTATION);
                f.loadEmptyArchivedJobResearch(h);
                f.state().Level=40;f.state().prevLevel=40;PowerProfiles.ensureAwakening(p);
            net.solocraft.util.CooldownManager.set(p,"mana_refresh",12000);
            var patch=EpicFightCapabilities.getServerPlayerPatch(p);
            h.assertTrue(patch!=null,"Native combat patch must exist");
            patch.toEpicFightMode(false);
            h.assertTrue(patch.getSkill(SkillSlots.DODGE).isEmpty(),
                    "This fixture must preserve the legitimate unlearned original Dodge slot");
            h.setBlock(new net.minecraft.core.BlockPos(8,1,8),net.minecraft.world.level.block.Blocks.STONE);
            p.setNoGravity(false);p.setOnGround(true);
            var original=new ItemStack(Items.DIAMOND_SWORD);
            original.setDamageValue(63);original.set(DataComponents.CUSTOM_NAME,Component.literal("Escrow fixture"));
            p.getInventory().setItem(p.getInventory().selected,original.copy());p.doTick();
            // This in-memory connection is not in PlayerList: vanilla therefore
            // does not call ServerPlayer.doTick for it through the connection.
            // Keep actual native skills/equipment advancing throughout the trial.
            h.onEachTick(()->{if(!p.isRemoved())p.doTick();});
            var ability=PowerCatalog.get().abilities().get(OsteoforgeSkillRules.ID);
            h.assertTrue(ability!=null,"Osteoforge must be a registered native contributed skill");
            h.assertTrue(!PowerEngine.execute(p,ability)&&OsteoforgeManifestation.current(p).isEmpty(),
                    "Direct engine invocation must not issue equipment");
            f.state().MP=0;HunterAbilityRegistry.cast(p,ability.name());
            h.assertTrue(OsteoforgeManifestation.current(p).isEmpty()&&ItemStack.matches(original,p.getMainHandItem()),
                    "Insufficient native mana must not replace ordinary equipment");
            f.state().Mana=HunterMana.maximum(p);f.state().MP=f.state().Mana;
            double paidBalance=HunterMana.current(p)-OsteoforgeSkillRules.price(HunterMana.maximum(p));
            HunterAbilityRegistry.cast(p,ability.name());
            var source=OsteoforgeManifestation.current(p);
            h.assertTrue(source.isPresent()&&HunterMana.current(p)==paidBalance
                    &&AbilityCooldowns.isOnCooldown(p,"huntersgates",ability.id())
                    &&ItemStack.matches(original,p.getMainHandItem()),
                    "Exact paid native cast creates only a pending controller before the catch");
            h.runAfterDelay(12,()->{
                try{h.assertTrue(ItemStack.matches(original,p.getMainHandItem()),"No early native weapon handoff");}
                catch(RuntimeException|Error failure){close(f);throw failure;}
            });
            h.runAfterDelay(26,()->{
                try{
                    var controller=source.orElseThrow();
                    verify(h,f,controller,OsteoforgeNativeForms.Form.SPEAR,1,paidBalance);
                    cycle(h,f,controller,original,paidBalance,0);
                }catch(RuntimeException|Error failure){close(f);throw failure;}
            });
        }catch(RuntimeException|Error failure){close(f);throw failure;}
    }
    private static void verify(GameTestHelper h,TestHunters f,OsteoforgeManifestation controller,
            OsteoforgeNativeForms.Form form,long generation,double mana){
        var p=f.player;
        h.assertTrue(controller.manifested()&&controller.generation()==generation
                &&controller.form().orElse(null)==form,"Actual paid custody must contain "+form.displayName()
                    +" at generation "+generation+"; actual="+controller.form()+"/"+controller.generation()
                    +", held="+net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(p.getMainHandItem().getItem())
                    +", playerTicks="+p.tickCount+", staffState="+OsteoforgeWukongSnapshot.capture(p).reason());
        var actual=OsteoforgeManifestation.request(p.getMainHandItem()).orElseThrow();
        h.assertTrue(controller.presentsHeld(actual),"Held visual belongs to the actual current native item generation");
        h.assertTrue(!controller.presentsHeld(new OsteoforgeManifestation.Request(java.util.UUID.randomUUID(),
                        actual.source(),actual.generation(),actual.form()))
                &&!controller.presentsHeld(new OsteoforgeManifestation.Request(actual.owner(),java.util.UUID.randomUUID(),
                        actual.generation(),actual.form()))
                &&!controller.presentsHeld(new OsteoforgeManifestation.Request(actual.owner(),actual.source(),
                        actual.generation()+1,actual.form()))
                &&!controller.presentsHeld(new OsteoforgeManifestation.Request(actual.owner(),actual.source(),
                        actual.generation(),actual.form().next())),
                "Foreign, stale and wrong-form markers never select the original held mesh");
        h.assertTrue(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(p.getMainHandItem().getItem())
                .equals(controller.nativeItemId(form)),"Paid source retains its exact admitted native provider");
        if(form==OsteoforgeNativeForms.Form.STAFF&&controller.staffProvider()==OsteoforgeSwitchLedger.StaffProvider.JINGUBANG){
            var nativeState=OsteoforgeWukongSnapshot.capture(p);
            h.assertTrue(nativeState.state().isPresent(),"Native original Wukong stance and slots: "+nativeState.reason());
            h.assertTrue(nativeState.state().orElseThrow().previousDodge().equals(OsteoforgeWukongState.EMPTY_DODGE),
                    "Native staff custody must remember that the original Dodge slot was empty");
        }else{
            var nativeState=OsteoforgeNativeSnapshot.inspect(p,form);
            h.assertTrue(nativeState.readout().isPresent(),"Native original weapon and skills: "+nativeState.reason());
            if(controller.staffProvider()==OsteoforgeSwitchLedger.StaffProvider.JINGUBANG)
                h.assertTrue(EpicFightCapabilities.getServerPlayerPatch(p).getSkill(SkillSlots.DODGE).isEmpty(),
                        "The ordinary native form must retain or restore the original empty Dodge slot");
        }
        h.assertTrue(p.getMainHandItem().has(DataComponents.UNBREAKABLE)&&HunterMana.current(p)==mana,
                "Manifested weapon is unbreakable; neither ordinary idle time nor form switch costs SLR mana");
    }
    private static void cycle(GameTestHelper h,TestHunters f,OsteoforgeManifestation controller,ItemStack original,double mana,int index){
        var p=f.player;var sequence=new OsteoforgeNativeForms.Form[]{OsteoforgeNativeForms.Form.STAFF,
                OsteoforgeNativeForms.Form.ECLIPSE,OsteoforgeNativeForms.Form.SPEAR};
        if(index==sequence.length){
            var retiredMarker=OsteoforgeManifestation.request(p.getMainHandItem()).orElseThrow();
            h.assertTrue(controller.dismiss(p,controller.getUUID(),controller.generation()),"Native safe dismiss must retire the source");
            h.assertTrue(!controller.presentsHeld(retiredMarker)&&controller.heldVisualFrame().isEmpty(),
                    "Retired weapon generation cannot retain its skeletal presentation");
            h.assertTrue(controller.isRemoved()&&OsteoforgeManifestation.current(p).isEmpty()
                    &&ItemStack.matches(original,p.getMainHandItem())&&!p.hasData(OsteoforgeEquipmentEscrow.STATE)
                    &&HunterMana.current(p)==mana
                    &&EpicFightCapabilities.getServerPlayerPatch(p).getSkill(SkillSlots.DODGE).isEmpty(),
                    "Dismiss returns exact original item and empty Dodge slot without refund or duplicate");
            close(f);h.succeed();return;
        }
        long prior=controller.generation();
        h.assertTrue(!controller.cycle(p,java.util.UUID.randomUUID(),prior),"Foreign source rejected");
        h.assertTrue(!controller.cycle(p,controller.getUUID(),prior+1),"Stale generation rejected");
        h.assertTrue(controller.cycle(p,controller.getUUID(),prior),"Owner may request the next original form");
        h.assertTrue(!controller.cycle(p,controller.getUUID(),prior),"Concurrent morph request rejected");
        h.runAfterDelay(17,()->{
            try{
                verify(h,f,controller,sequence[index],prior+1,mana);
                cycle(h,f,controller,original,mana,index+1);
            }catch(RuntimeException|Error failure){close(f);throw failure;}
        });
    }
    private static void close(TestHunters f){PowerCombat.clear(f.player);OsteoforgeEquipmentEscrow.recover(f.player);f.close();}
}
