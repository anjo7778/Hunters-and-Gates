package com.huntersandgates.families.earth.gametest;

import com.huntersandgates.families.earth.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.*;
import com.huntersandgates.test.FamilyTestFixture;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class EarthFieldGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100,batch="class_job_earthfieldgametests_91ef3fdf5c68")
    public static void removingTheEarlySilhouetteCannotAdvanceSurvivingFaultCells(GameTestHelper h){
        removedSilhouetteRetainsAuthoredTiming(h,11);
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100,batch="class_job_earthfieldgametests_14aa8e22558a")
    public static void removingTheMiddleSilhouetteCannotAdvanceSurvivingFaultCells(GameTestHelper h){
        removedSilhouetteRetainsAuthoredTiming(h,13);
    }
    private static void removedSilhouetteRetainsAuthoredTiming(GameTestHelper h,int removedZ){
        try(var fixture=prepare(h)){
            var actor=fixture.player;var target=FamilyTestFixture.enemy(h);
            var third=actor.position().add(0,0,7);target.setPos(third);target.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            HunterAbilityRegistry.cast(actor,PowerAbilities.byId("earth_fault_line").name());
            var fields=h.getLevel().getEntitiesOfClass(FaultField.class,actor.getBoundingBox().inflate(20),f->f.ownedBy(actor));
            h.assertTrue(fields.size()==1&&fields.getFirst().cells().size()==4,"All four authored sectors are initially admitted");
            var field=fields.getFirst();float before=target.getHealth();
            // Only the selected cell's wide silhouette is blocked. The narrow
            // center route and every later sector remain loaded and connected.
            h.setBlock(new BlockPos(9,3,removedZ),Blocks.STONE);
            for(int age=0;age<20;age++)field.tick();
            var survivor=field.cells().stream().filter(c->c.position().distanceToSqr(third)<.001).findFirst().orElseThrow();
            h.assertTrue(field.cells().size()==3&&survivor.phase()==-4,
                    "Pruning an earlier silhouette keeps the third sector's original age-24 activation offset");
            h.assertTrue(target.getHealth()==before,"The surviving third sector cannot hit at age 20 after list compaction");
            for(int age=20;age<24;age++)field.tick();
            survivor=field.cells().stream().filter(c->c.position().distanceToSqr(third)<.001).findFirst().orElseThrow();
            h.assertTrue(survivor.phase()==0,"The surviving sector becomes active at its authored age 24");
            for(int age=24;age<30;age++)field.tick();
            h.assertTrue(target.getHealth()<before,"The first admitted exposure after the original activation still causes real damage");
            h.setBlock(new BlockPos(9,3,removedZ),Blocks.AIR);target.discard();PowerCombat.clear(actor);
        }h.succeed();
    }
    private static FamilyTestFixture prepare(GameTestHelper h){
        var f=FamilyTestFixture.formationArena(h,PowerMastery.TRANSCENDENT);
        PowerProfiles.assignForTest(f.player,PowerFamily.fromId("earth").orElseThrow());
        var p=PowerProgression.get(f.player).orElseThrow();var old=p.families().get("earth");
        var next=p.progress("earth",old.preserveLegacy(PowerMastery.MASTER,old.legacyAbilities()));
        if(!next.equals(p))h.assertTrue(PowerProgression.updatePlayer(f.player,p.revision(),next),"Seed only independent Earth fixture mastery");
        PowerProfiles.ensureAwakening(f.player);f.state().MP=HunterMana.maximum(f.player);return f;
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100,batch="class_job_earthfieldgametests_d9f12a5a9693")
    public static void groundEruptionUsesOnePaidControllerAndLeavesEveryWorldBlockUntouched(GameTestHelper h){
        try(var fixture=prepare(h);var ally=FamilyTestFixture.awakened(h)){
            var actor=fixture.player;var target=FamilyTestFixture.enemy(h);
            fixture.state().party="stone_allies";ally.state().party="stone_allies";
            h.getLevel().addNewPlayer(ally.player);ally.player.setPos(target.position());
            double mana=HunterMana.current(actor);
            HunterAbilityRegistry.cast(actor,PowerAbilities.byId("earth_fault_line").name());
            var fields=h.getLevel().getEntitiesOfClass(FaultField.class,actor.getBoundingBox().inflate(20),f->f.ownedBy(actor));
            h.assertTrue(fields.size()==1&&fields.getFirst().cells().size()==4&&PowerCombat.activeConstructs(actor)==1,
                    "Four advancing ground sectors use one canonical controller");
            h.assertTrue(HunterMana.current(actor)==mana-HunterMana.cost(actor,PowerAbilities.byId("earth_fault_line").cost()),"The native cast pays once for all sectors");
            var field=fields.getFirst();float health=ally.player.getHealth();for(int i=0;i<36;i++)field.tick();
            h.assertTrue(target.getHealth()<target.getMaxHealth()&&ally.player.getHealth()==health,"The same eruption hits a hostile and preserves the native party ally");
            h.assertTrue(h.getBlockState(new BlockPos(8,1,12)).is(Blocks.STONE)&&h.getBlockState(new BlockPos(8,3,12)).isAir(),"Raised stone is presentation, with no terrain edits or farmable blocks");
            PowerCombat.clear(actor);h.assertTrue(field.isRemoved()&&PowerCombat.activeConstructs(actor)==0,"Owner cleanup removes every ground sector");target.discard();
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100,batch="class_job_earthfieldgametests_f8eaa3498b40")
    public static void terraceBindingUsesTheReviewedControlAndEndsWithItsOwnController(GameTestHelper h){
        try(var fixture=prepare(h)){
            var actor=fixture.player;var target=FamilyTestFixture.enemy(h);
            HunterAbilityRegistry.cast(actor,PowerAbilities.byId("earth_terraced_battlefield").name());
            var fields=h.getLevel().getEntitiesOfClass(FaultField.class,actor.getBoundingBox().inflate(20),f->f.ownedBy(actor));
            h.assertTrue(fields.size()==1,"The native terrace allocation is admitted");var field=fields.getFirst();
            for(int i=0;i<30;i++)field.tick();
            h.assertTrue(field.heldCount()==1&&com.huntersandgates.platform.PowerOperations.controlled(target,"root"),
                    "A real Earth hit admits the reviewed source-owned root control");
            field.discard();h.assertTrue(!com.huntersandgates.platform.PowerOperations.controlled(target,"root"),
                    "Ending this exact controller releases its own transient binding");target.discard();
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100,batch="class_job_earthfieldgametests_ee9fd09fc89f")
    public static void anOpenedSupportGapSeversTheFaultAndCannotLeaveAnInvisibleField(GameTestHelper h){
        try(var fixture=prepare(h)){
            var actor=fixture.player;var target=FamilyTestFixture.enemy(h);
            HunterAbilityRegistry.cast(actor,PowerAbilities.byId("earth_fault_line").name());
            var fields=h.getLevel().getEntitiesOfClass(FaultField.class,actor.getBoundingBox().inflate(20),f->f.ownedBy(actor));
            h.assertTrue(fields.size()==1,"A supported native fault exists before counterplay");
            h.setBlock(new BlockPos(8,1,9),Blocks.AIR);fields.getFirst().tick();fields.getFirst().tick();
            h.assertTrue(fields.getFirst().isRemoved()&&PowerCombat.activeConstructs(actor)==0,"Breaking the root support severs every connected sector and its canonical allocation");
            target.discard();
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100,batch="class_job_earthfieldgametests_892bbf795527")
    public static void airborneTargetsAndDisconnectedGroundCannotAdmitAPaidFault(GameTestHelper h){
        try(var fixture=prepare(h)){
            var actor=fixture.player;var target=FamilyTestFixture.enemy(h);target.setPos(target.position().add(0,3,0));
            double mana=HunterMana.current(actor);HunterAbilityRegistry.cast(actor,PowerAbilities.byId("earth_fault_line").name());
            h.assertTrue(PowerCombat.activeConstructs(actor)==0&&HunterMana.current(actor)==mana&&!AbilityCooldowns.isOnCooldown(actor,"huntersgates","earth_fault_line"),"Airborne threats cannot make an unsupported ground strike appear useful");
            target.setPos(target.position().add(0,-3,0));
            h.setBlock(new BlockPos(8,1,14),Blocks.AIR);
            HunterAbilityRegistry.cast(actor,PowerAbilities.byId("earth_fault_line").name());
            h.assertTrue(PowerCombat.activeConstructs(actor)==0&&HunterMana.current(actor)==mana,
                    "A hovering target over a hole cannot count as grounded just because its height matches the field");
            h.setBlock(new BlockPos(8,1,14),Blocks.STONE);
            h.setBlock(new BlockPos(9,2,13),Blocks.STONE);
            HunterAbilityRegistry.cast(actor,PowerAbilities.byId("earth_fault_line").name());
            h.assertTrue(PowerCombat.activeConstructs(actor)==0&&HunterMana.current(actor)==mana,
                    "A side obstruction inside the complete stone silhouette prevents an overlapping extrusion");
            h.setBlock(new BlockPos(9,2,13),Blocks.AIR);
            h.setBlock(new BlockPos(8,1,9),Blocks.AIR);
            HunterAbilityRegistry.cast(actor,PowerAbilities.byId("earth_fault_line").name());
            h.assertTrue(PowerCombat.activeConstructs(actor)==0&&HunterMana.current(actor)==mana,"A severed ground path cannot tunnel beneath the gap or charge a failed allocation");
            h.setBlock(new BlockPos(8,1,9),Blocks.STONE);
            HunterAbilityRegistry.cast(actor,PowerAbilities.byId("earth_fault_line").name());
            h.assertTrue(PowerCombat.activeConstructs(actor)==1&&HunterMana.current(actor)<mana,
                    "Restoring supported, open ground admits a real paid cast: the earlier denials were the counters, not an unusable fixture");
            PowerCombat.clear(actor);target.discard();
        }h.succeed();
    }
}
