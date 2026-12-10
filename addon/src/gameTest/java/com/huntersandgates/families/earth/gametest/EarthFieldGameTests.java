package com.huntersandgates.families.earth.gametest;

import com.huntersandgates.test.*;
import com.huntersandgates.platform.*;
import com.huntersandgates.power.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.*;

/** Fault grids/terraces are retired class entries. Real Mage Stone Spear and
 * Frozen Ground are separate positive controls; neither is represented as a
 * surviving ground-wave mechanic. Original six native case deadlines remain. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class EarthFieldGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100,batch="class_job_earthfieldgametests_91ef3fdf5c68")
    public static void anEarlySilhouetteCannotReviveRetiredFaultCellsOrBlockAnOpenMageSpear(GameTestHelper h){silhouette(h,11);}
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100,batch="class_job_earthfieldgametests_14aa8e22558a")
    public static void aMiddleSilhouetteCannotReviveRetiredFaultCellsOrBlockAnOpenMageSpear(GameTestHelper h){silhouette(h,13);}
    private static void silhouette(GameTestHelper h,int z){
        var f=new RetiredClassFieldFixture(h,"earth");
        try{
            var target=f.enemy(7);f.deny("earth_fault_line");f.block(new BlockPos(9,3,z),Blocks.STONE);f.deny("earth_fault_line");
            f.cast("earth_1");
            f.after(12,()->{try(f){h.assertTrue(target.getHealth()<target.getMaxHealth(),"The actual paid Mage Stone Spear traverses the still-open center lane without a retired grid or changed activation clock");
                h.assertTrue(h.getBlockState(new BlockPos(9,3,z)).is(Blocks.STONE),"Spellwork cannot edit the independent silhouette block");f.preserved();h.succeed();}});
        }catch(RuntimeException|Error failure){f.close();throw failure;}
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100,batch="class_job_earthfieldgametests_d9f12a5a9693")
    public static void nativeMageStoneSpearPreservesPartyAlliesAndTerrainWithoutRetiredGroundCells(GameTestHelper h){
        var f=new RetiredClassFieldFixture(h,"earth");
        try{
            var ally=f.own(FamilyTestFixture.awakened(h));var target=f.enemy(6);
            f.state().party="class_stone_allies";ally.state().party=f.state().party;
            h.getLevel().addNewPlayer(ally.player);ally.player.setPos(target.position());float hp=ally.player.getHealth();
            f.deny("earth_fault_line");f.cast("earth_1");
            f.after(12,()->{try(f){h.assertTrue(target.getHealth()<target.getMaxHealth()&&ally.player.getHealth()==hp,"One actually paid native Stone Spear damages its hostile and preserves the native party ally");
                h.assertTrue(h.getBlockState(new BlockPos(8,1,12)).is(Blocks.STONE)&&h.getBlockState(new BlockPos(8,3,12)).isAir(),"Actual class projectiles neither raise nor farm terrain");
                PowerCombat.clear(f.player);h.assertTrue(PowerCombat.activeConstructs(f.player)==0,"Owner cleanup removes the real native projectile");f.preserved();h.succeed();}});
        }catch(RuntimeException|Error failure){f.close();throw failure;}
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100,batch="class_job_earthfieldgametests_f8eaa3498b40")
    public static void actualMageFrozenGroundOwnsItsRootAndRetiredTerracesCannotReplaceIt(GameTestHelper h){
        var f=new RetiredClassFieldFixture(h,"earth");
        try{
            var target=f.enemy(4);f.deny("earth_terraced_battlefield");f.cast("ice_2");
            f.after(30,()->{try(f){h.assertTrue(PowerOperations.controlled(target,"root")&&target.getHealth()<target.getMaxHealth(),"A real in-range Frozen Ground pulse damages and roots its eligible native hostile");
                f.deny("earth_terraced_battlefield");h.assertTrue(PowerOperations.controlled(target,"root"),"A refused retired source cannot replace the actual class control lease");
                PowerCombat.clear(f.player);h.assertTrue(!PowerOperations.controlled(target,"root")&&PowerRuntime.activeCount(f.player)==0,"Ending the actual Mage source releases its own transient binding");f.preserved();h.succeed();}});
        }catch(RuntimeException|Error failure){f.close();throw failure;}
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100,batch="class_job_earthfieldgametests_ee9fd09fc89f")
    public static void missingGroundCannotAuthorizeAnInvisibleRetiredFaultDuringActualMageSpellwork(GameTestHelper h){
        var f=new RetiredClassFieldFixture(h,"earth");
        try{
            var target=f.enemy(6);f.deny("earth_fault_line");f.block(new BlockPos(8,1,9),Blocks.AIR);f.deny("earth_fault_line");
            f.cast("earth_1");f.after(12,()->{try(f){h.assertTrue(target.getHealth()<target.getMaxHealth(),"The retained Mage projectile has its own real line of sight and does not claim a connected ground grid");
                h.assertTrue(h.getBlockState(new BlockPos(8,1,9)).isAir(),"No invisible fault repairs or edits the authored support gap");f.preserved();h.succeed();}});
        }catch(RuntimeException|Error failure){f.close();throw failure;}
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100,batch="class_job_earthfieldgametests_892bbf795527")
    public static void airborneGapAndBlockedGroundNeverRestoreRetiredFaultEntitlement(GameTestHelper h){
        var f=new RetiredClassFieldFixture(h,"earth");
        try{
            var target=f.enemy(6);var ground=target.position();target.setPos(ground.add(0,3,0));f.deny("earth_fault_line");target.setPos(ground);
            f.block(new BlockPos(8,1,14),Blocks.AIR);f.deny("earth_fault_line");f.block(new BlockPos(8,1,14),Blocks.STONE);
            f.block(new BlockPos(9,2,13),Blocks.STONE);f.deny("earth_fault_line");f.block(new BlockPos(9,2,13),Blocks.AIR);
            f.block(new BlockPos(8,1,9),Blocks.AIR);f.deny("earth_fault_line");f.block(new BlockPos(8,1,9),Blocks.STONE);f.deny("earth_fault_line");
            f.cast("earth_1");f.after(12,()->{try(f){h.assertTrue(target.getHealth()<target.getMaxHealth(),"A genuinely owned and paid native Mage projectile is still usable after every unsupported/blocked retired attempt");f.preserved();h.succeed();}});
        }catch(RuntimeException|Error failure){f.close();throw failure;}
    }
}
