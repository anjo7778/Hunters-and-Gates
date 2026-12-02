package com.huntersandgates.test;

import com.huntersandgates.families.sans.OsteoforgeNativeForms.Form;
import com.huntersandgates.families.sans.OsteoforgeNativeRollback;
import com.huntersandgates.families.sans.OsteoforgeNativeSnapshot;
import com.huntersandgates.families.sans.OsteoforgeNativeForms;
import com.huntersandgates.families.sans.OsteoforgeNativeSwitchWindow;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.PowerCombat;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.HunterMana;
import yesman.epicfight.skill.SkillSlots;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class OsteoforgeNativeRollbackGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void immediateRollbackRestoresActualAgonySkillContainerWithoutNewPayment(GameTestHelper h){
        try(var f=FormationGameTests.prepare(h,PowerMastery.ADVANCED)){
            var player=f.player;
            try{
                var patch=EpicFightCapabilities.getServerPlayerPatch(player);
                h.assertTrue(patch!=null,"Actual native server player patch required");
                patch.toEpicFightMode(false);
                var spear=new ItemStack(OsteoforgeNativeForms.resolve(Form.SPEAR).orElseThrow());
                equip(f,spear);
                h.assertTrue(OsteoforgeNativeSwitchWindow.ready(player),"Real native hand-switch window required");
                var initial=OsteoforgeNativeSnapshot.inspect(player,Form.SPEAR);
                h.assertTrue(initial.readout().isPresent(),"Initialized Agony required: "+initial.reason());
                var skill=patch.getSkill(SkillSlots.WEAPON_INNATE);
                h.assertTrue(skill.getSkill().getMaxStack()>0&&skill.getMaxResource()>0,"Original Agony must expose real charge capacity");
                // Deliberately seeded native container state is a rollback
                // fixture, not proof of earning an innate charge in combat.
                skill.setStack(1);skill.setResource(skill.getMaxResource()*.5f);
                skill.setReplaceCooldown(30);
                var wanted=OsteoforgeNativeSnapshot.capture(player,Form.SPEAR);
                h.assertTrue(wanted.isPresent()&&!java.util.Arrays.equals(wanted.get().snapshot().payload(),
                        initial.readout().get().snapshot().payload()),"Fixture must capture nondefault native state");
                var token=OsteoforgeNativeRollback.begin(player,Form.SPEAR);
                h.assertTrue(token.isPresent(),"Idle captured native state must be eligible for immediate rollback");
                long tick=h.getLevel().getGameTime();double mana=HunterMana.current(player);
                equip(f,new ItemStack(OsteoforgeNativeForms.resolve(Form.STAFF).orElseThrow()));
                h.assertTrue(OsteoforgeNativeSnapshot.capture(player,Form.STAFF).isPresent(),"Ordinary equipment lifecycle installs the original Staff");
                equip(f,spear.copy());
                var reset=OsteoforgeNativeSnapshot.capture(player,Form.SPEAR);
                h.assertTrue(reset.isPresent()&&!java.util.Arrays.equals(reset.get().snapshot().payload(),wanted.get().snapshot().payload()),
                        "Ordinary swap away/back must actually replace at least one native state value");
                h.assertTrue(h.getLevel().getGameTime()==tick,"Fixture exercises same-tick rollback, never timer freezing");
                var result=OsteoforgeNativeRollback.restore(player,token.get());
                h.assertTrue(result==OsteoforgeNativeRollback.Result.RESTORED,"Actual native container rollback must round-trip: "+result);
                var restored=OsteoforgeNativeSnapshot.capture(player,Form.SPEAR);
                h.assertTrue(restored.isPresent()&&restored.get().snapshot().equals(wanted.get().snapshot()),"All captured native slot and data-key values must match exactly");
                h.assertTrue(HunterMana.current(player)==mana&&ItemStack.matches(spear,player.getMainHandItem()),"Rollback neither charges/refills native mana nor mutates held equipment");
                h.assertTrue(OsteoforgeNativeRollback.restore(player,token.get())==OsteoforgeNativeRollback.Result.DENIED,"A native rollback token is single use");
            }finally{PowerCombat.clear(player);}
        }
        h.succeed();
    }
    private static void equip(TestHunters f,ItemStack stack){
        f.player.setItemInHand(InteractionHand.MAIN_HAND,stack);
        f.player.doTick();
    }
}
