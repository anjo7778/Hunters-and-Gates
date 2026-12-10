package com.huntersandgates.families.gate_of_babylon.gametest;

import com.google.gson.JsonPrimitive;
import com.huntersandgates.test.*;
import com.huntersandgates.platform.*;
import com.huntersandgates.platform.extensions.FamilyModules;
import com.huntersandgates.power.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Treasury channels/shutters/autonomy are retired class entries, including
 * copied Transcendent records. Actual class projectile/area/resource controls
 * and shared earned-class controller cancellation remain native regressions;
 * no positive64channel, shutter or Treasury upkeep claim is made. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class TreasuryGameTests {
    private static final String PREFIX="gate_of_babylon_";
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100,batch="class_job_treasurygametests_ae524f726fee")
    public static void retiredTreasuryRainCannotHarmPartyAlliesWhileActualMageAreaDamageRemainsPaid(GameTestHelper h){
        var f=new RetiredClassFieldFixture(h,"gate_of_babylon");try{
            var target=f.enemy(4);var ally=f.own(FamilyTestFixture.awakened(h));f.state().party="class_treasury_safety";ally.state().party=f.state().party;
            h.getLevel().addNewPlayer(ally.player);ally.player.setPos(target.position().add(0,0,-1));float hp=ally.player.getHealth();
            f.deny(PREFIX+"treasury_rain");f.cast("fire_2");
            f.after(30,()->{try(f){h.assertTrue(target.getHealth()<target.getMaxHealth()&&ally.player.getHealth()==hp,"Actual paid native Mage area damage reaches its hostile and preserves the native party ally without a retired channel array");
                PowerCombat.clear(f.player);h.assertTrue(PowerRuntime.activeCount(f.player)==0&&PowerCombat.activeConstructs(f.player)==0,"Existing character cleanup removes all real class sources");f.preserved();h.succeed();}});
        }catch(RuntimeException|Error failure){f.close();throw failure;}
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=90,batch="class_job_treasurygametests_683d01208125")
    public static void retiredTreasuryNetCannotTunnelCoverAndActualMageProjectilesRespectTheSameWall(GameTestHelper h){
        var f=new RetiredClassFieldFixture(h,"gate_of_babylon");try{
            var target=f.enemy(6);f.deny(PREFIX+"weapon_gate_net");
            for(int x=-6;x<=6;x++)for(int y=0;y<9;y++)f.block(new BlockPos(8+x,2+y,10),Blocks.STONE);
            f.deny(PREFIX+"weapon_gate_net");f.cast("earth_1");float hp=target.getHealth();
            f.after(12,()->{
                h.assertTrue(target.getHealth()==hp&&!PowerOperations.controlled(target,"root"),"Solid real cover blocks the actual projectile and no retired net leaves a binding lease");
                PowerCombat.clear(f.player);for(int x=-6;x<=6;x++)for(int y=0;y<9;y++)f.block(new BlockPos(8+x,2+y,10),Blocks.AIR);
                f.cast("fire_1");f.after(12,()->{try(f){h.assertTrue(target.getHealth()<hp,"Removing that actual wall admits the separately paid native Mage projectile");f.preserved();h.succeed();}});
            });
        }catch(RuntimeException|Error failure){f.close();throw failure;}
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=90,batch="class_job_treasurygametests_29fa0522a43c")
    public static void repeatedRetiredShutterCommandsCannotCreateAGuardOrConsumeNativeClassResources(GameTestHelper h){
        var f=new RetiredClassFieldFixture(h,"gate_of_babylon");try{
            var target=f.enemy(6);for(int i=0;i<6;i++)f.deny(PREFIX+"golden_shutter");
            f.cast("ice_1");f.after(12,()->{try(f){h.assertTrue(target.getHealth()<target.getMaxHealth(),"A genuinely owned native Mage spell is still useful after every refused shutter command");f.preserved();h.succeed();}});
        }catch(RuntimeException|Error failure){f.close();throw failure;}
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=90,batch="class_job_treasurygametests_a2b738d8e527")
    public static void lowAndFullReservesNeverAuthorizeRetiredTreasuryDominionOrItsUpkeep(GameTestHelper h){
        var f=new RetiredClassFieldFixture(h,"gate_of_babylon");try{
            var target=f.enemy(6);f.state().MP=HunterMana.maximum(f.player)*.1;f.deny(PREFIX+"royal_treasury_dominion");
            f.state().MP=0;HunterAbilityRegistry.cast(f.player,PowerAbilities.byId("fire_1").name());
            h.assertTrue(HunterMana.current(f.player)==0&&PowerCombat.activeConstructs(f.player)==0&&!AbilityCooldowns.isOnCooldown(f.player,"huntersgates","fire_1"),"The real native resource owner also refuses an unaffordable retained Mage spell");
            f.state().MP=HunterMana.maximum(f.player);f.deny(PREFIX+"royal_treasury_dominion");f.cast("fire_1");
            f.after(12,()->{try(f){h.assertTrue(target.getHealth()<target.getMaxHealth(),"Full explicit native reserves admit the actual class spell and never revive retired Treasury autonomy");f.preserved();h.succeed();}});
        }catch(RuntimeException|Error failure){f.close();throw failure;}
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=90,batch="class_job_treasurygametests_11d16798c409")
    public static void obstructedRetiredAperturesCannotChargeAndActualNativeClassSourcesRemainIndependent(GameTestHelper h){
        var f=new RetiredClassFieldFixture(h,"gate_of_babylon");try{
            var target=f.enemy(4);f.deny(PREFIX+"royal_treasury_dominion");
            f.block(new BlockPos(10,3,8),Blocks.STONE);f.block(new BlockPos(6,3,8),Blocks.STONE);
            h.assertTrue(PowerCombat.hasLoadedLineOfSight(f.player,target),"The actual native hostile lane remains clear beside independent obstructions");
            f.deny(PREFIX+"royal_treasury_dominion");f.cast("ice_2");double paid=HunterMana.current(f.player);
            f.after(30,()->{try(f){h.assertTrue(target.getHealth()<target.getMaxHealth()&&PowerOperations.controlled(target,"root")&&HunterMana.current(f.player)==paid,
                    "A separately owned paid Mage control domain operates without retired offensive apertures or sustain charges");f.preserved();h.succeed();}});
        }catch(RuntimeException|Error failure){f.close();throw failure;}
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=90,batch="class_job_treasurygametests_4177bfd24cae")
    public static void exactEarnedClassControllerCancellationStillWorksWhileRetiredTreasuryNetStaysUnavailable(GameTestHelper h){
        try(var f=new RetiredClassFieldFixture(h,"gate_of_babylon")){f.enemy(6);f.deny(PREFIX+"weapon_gate_net");f.preserved();}
        // Reuse the exact real-harm, exact-source revocation regression for a
        // genuinely earned Soul Warden controller; no retired source is granted.
        ControllerRevocationGameTests.exactControllerDiscardDuringDamageCannotCreatePostCleanupControl(h);
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=90,batch="class_job_treasurygametests_fcb92b79701e")
    public static void earnedClassOwnerCleanupStillWorksWhileRetiredTreasuryNetCannotResume(GameTestHelper h){
        try(var f=new RetiredClassFieldFixture(h,"gate_of_babylon")){f.enemy(6);f.deny(PREFIX+"weapon_gate_net");f.preserved();}
        ControllerRevocationGameTests.ownerControllerClearDuringDamageCannotContinueTheRemainingVictims(h);
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=60,batch="class_job_treasurygametests_8d7b77ea7c4c")
    public static void invalidTreasuryModesAndCopiedOldStagesBothFailBeforeWorldAdmission(GameTestHelper h){
        var ability=PowerCatalog.get().abilities().get(PREFIX+"treasury_rain");var parameters=new HashMap<>(ability.steps().getFirst().parameters());parameters.put("mode",new JsonPrimitive("unbounded_army"));
        boolean denied=false;try{FamilyModules.validate("gate_of_babylon",new PowerCatalog.Step(PowerCatalog.Operator.EXTENSION,parameters));}catch(IllegalArgumentException expected){denied=true;}
        h.assertTrue(denied,"Unsupported catalogue modes fail before world operations even for retained archival definitions");
        try(var f=new RetiredClassFieldFixture(h,"gate_of_babylon")){
            f.enemy(6);double mana=HunterMana.current(f.player);HunterAbilityRegistry.cast(f.player,PowerAbilities.byId(ability.id()).name());
            h.assertTrue(HunterMana.current(f.player)==mana&&PowerCombat.activeConstructs(f.player)==0,"A known unlearned retired signature cannot bypass native class admission");
            f.deny(ability.id());f.preserved();
        }h.succeed();
    }
}
