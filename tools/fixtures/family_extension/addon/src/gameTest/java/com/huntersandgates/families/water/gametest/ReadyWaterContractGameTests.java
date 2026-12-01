package com.huntersandgates.families.water.gametest;

import com.huntersandgates.families.water.*;

import com.google.gson.JsonPrimitive;
import com.huntersandgates.platform.*;
import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.test.FamilyTestFixture;
import java.util.HashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class ReadyWaterContractGameTests {
    private static FamilyTestFixture prepare(GameTestHelper helper){
        var fixture=FamilyTestFixture.formationArena(helper,PowerMastery.TRANSCENDENT);
        PowerProfiles.assignForTest(fixture.player,PowerFamily.fromId("water").orElseThrow());
        PowerProfiles.ensureAwakening(fixture.player);fixture.state().MP=HunterMana.maximum(fixture.player);return fixture;
    }
    private static ReadyWaterCells cast(GameTestHelper helper,FamilyTestFixture fixture){
        HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId(ReadyWaterModule.ABILITY).name());
        var cells=helper.getLevel().getEntitiesOfClass(ReadyWaterCells.class,fixture.player.getBoundingBox().inflate(16),e->e.ownedBy(fixture.player));
        helper.assertTrue(cells.size()==1,"A real native cast admits exactly one extension controller");return cells.getFirst();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=70)
    public static void defaultNpcDenialAndUnknownModeFailClosed(GameTestHelper helper){
        var step=PowerCatalog.get().abilities().get(ReadyWaterModule.ABILITY).steps().getFirst();
        helper.assertTrue(!new ReadyWaterModule.DefaultDenied().npcUseful(null,step),"A handler has no autonomous NPC admission without an explicit useful-intent hook");
        var data=new HashMap<>(step.parameters());data.put("mode",new JsonPrimitive("unreviewed"));
        boolean denied=false;try{FamilyModules.validate("water",new PowerCatalog.Step(PowerCatalog.Operator.EXTENSION,data));}catch(IllegalArgumentException expected){denied=true;}
        helper.assertTrue(denied,"An unsupported family field mode is rejected before world execution");
        helper.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=70)
    public static void ownerSessionRevocationRemovesOneControllerAndEveryNode(GameTestHelper helper){
        try(var fixture=prepare(helper)){
            var target=FamilyTestFixture.enemy(helper);var field=cast(helper,fixture);
            PowerCombat.clear(fixture.player);field.tick();
            helper.assertTrue(field.isRemoved()&&PowerCombat.activeConstructs(fixture.player)==0,"Revoking the existing owner session ends all nine nodes without a family-specific global cleanup switch");target.discard();
        }helper.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=70)
    public static void occludedOccupantsCannotBeHitAndTheMovingBodyRechecksLoadedCollision(GameTestHelper helper){
        try(var fixture=prepare(helper)){
            var target=FamilyTestFixture.enemy(helper);var field=cast(helper,fixture);float health=target.getHealth();
            var wall=BlockPos.containing(fixture.player.position().add(0,0,2));
            for(int x=-2;x<=2;x++)for(int y=0;y<=3;y++)helper.getLevel().setBlockAndUpdate(wall.offset(x,y,0),Blocks.STONE.defaultBlockState());
            for(int i=0;i<11;i++)field.tick();
            helper.assertTrue(target.getHealth()==health&&field.hits()==0,"A loaded solid wall blocks real native target exposure");
            field.setPos(wall.getX()+.5,wall.getY()+.5,wall.getZ()+.5);field.tick();
            helper.assertTrue(field.isRemoved(),"A controller rechecks loaded collision after moving away from its admitted position");
            for(int x=-2;x<=2;x++)for(int y=0;y<=3;y++)helper.getLevel().setBlockAndUpdate(wall.offset(x,y,0),Blocks.AIR.defaultBlockState());target.discard();
        }helper.succeed();
    }
}
