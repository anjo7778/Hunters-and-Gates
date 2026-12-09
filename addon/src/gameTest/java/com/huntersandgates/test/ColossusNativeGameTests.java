package com.huntersandgates.test;
import com.huntersandgates.families.sans.*;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.*;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;
import java.util.*;

/** Player-summon retirement replaces the removed player's positive summon/repair/queued-beam cases with real retirement acceptance.
 * Shared rig, geometry and hostile JudgmentColossus acceptance remain in their original suites. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class ColossusNativeGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void retiredColossusCannotReturnAtAnyNativeLevel(GameTestHelper h){
        try(var t=new SansSummonRetirementFixture(h,1)){
            for(double level:new double[]{1,49,50,100,1000,10000,1000000,1e100}){
                t.f.state().Level=t.f.state().prevLevel=level;PowerProfiles.ensureAwakening(t.f.player);t.cast();
                h.assertTrue(!PowerEvolution.canUse(t.f.player,PowerCatalog.get().abilities().get(ColossusSkillRules.ID)),"Native level and old learned names cannot undo retirement");t.assertInert();
            }
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void restoredThreeCertificatesPreserveWoundsWithoutAdmittingAnySlot(GameTestHelper h){
        try(var t=new SansSummonRetirementFixture(h,3)){
            String saved=t.f.player.getData(ColossusRecoveryStore.STATE);SansSummonRetirement.migrate(t.f.player);
            for(int i=0;i<4;i++)t.cast();t.assertInert();
            h.assertTrue(saved.equals(t.f.player.getData(ColossusRecoveryStore.STATE)),"Three earned legacy certificates and independent saved wounds are retained without refilling or summoning");
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=160)
    public static void retiredAutomaticRenewalCannotSpendBelowOrAboveTheGlobalReserve(GameTestHelper h){
        var t=new SansSummonRetirementFixture(h,2);try{
            h.assertTrue(SansAutomaticControls.configure(t.f.player,90,null),"Actual global owner reserve is configurable");t.cast();t.rejectBody();
            h.runAfterDelay(45,()->{try{t.assertInert();h.assertTrue(SansAutomaticControls.configure(t.f.player,0,null),"Changing the live global reserve cannot restore a retired local recovery scheduler");}catch(RuntimeException|Error e){t.close();throw e;}});
            h.runAfterDelay(120,()->{try{t.assertInert();h.succeed();}finally{t.close();}});
        }catch(RuntimeException|Error e){t.close();throw e;}
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=160)
    public static void retiredOptionalRepairCannotResumeFromSavedWoundedSlots(GameTestHelper h){
        var t=new SansSummonRetirementFixture(h,3);try{
            String saved=t.f.player.getData(ColossusRecoveryStore.STATE);t.rejectBody();t.cast();
            h.runAfterDelay(120,()->{try{t.assertInert();h.assertTrue(saved.equals(t.f.player.getData(ColossusRecoveryStore.STATE)),"No queued repair/reconstruction modifies saved health or consumes a hidden resource bill");h.succeed();}finally{t.close();}});
        }catch(RuntimeException|Error e){t.close();throw e;}
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void retiredBeamCannotQueueOrRetryAfterItsTargetDisappears(GameTestHelper h){beam(h,false);}
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void retiredBeamCannotRedirectOrDamageADisplacedTarget(GameTestHelper h){beam(h,true);}
    private static void beam(GameTestHelper h,boolean displaced){
        var t=new SansSummonRetirementFixture(h,1);var target=FormationGameTests.enemy(h);
        try{float health=target.getHealth();t.cast();if(displaced)target.setPos(target.position().add(5,0,0));else target.discard();
            h.runAfterDelay(60,()->{try{t.cast();t.assertInert();h.assertTrue(!displaced||target.getHealth()==health,"No saved queued ray, redirect or native retry may damage a real hostile");h.succeed();}finally{target.discard();t.close();}});
        }catch(RuntimeException|Error e){target.discard();t.close();throw e;}
    }
}
