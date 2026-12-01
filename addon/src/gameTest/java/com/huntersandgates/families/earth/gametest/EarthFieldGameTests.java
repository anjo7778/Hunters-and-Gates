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
    private static FamilyTestFixture prepare(GameTestHelper h){
        var f=FamilyTestFixture.formationArena(h,PowerMastery.TRANSCENDENT);
        PowerProfiles.assignForTest(f.player,PowerFamily.fromId("earth").orElseThrow());
        var p=PowerProgression.get(f.player).orElseThrow();var old=p.families().get("earth");
        var next=p.progress("earth",old.preserveLegacy(PowerMastery.MASTER,old.legacyAbilities()));
        if(!next.equals(p))h.assertTrue(PowerProgression.updatePlayer(f.player,p.revision(),next),"Seed only independent Earth fixture mastery");
        PowerProfiles.ensureAwakening(f.player);f.state().MP=HunterMana.maximum(f.player);return f;
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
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
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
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
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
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
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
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
