package com.huntersandgates.families.poison.gametest;

import com.huntersandgates.families.poison.CorrosiveGlob;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.test.FamilyTestFixture;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class CorrosiveGlobGameTests {
    private static FamilyTestFixture prepare(GameTestHelper helper) {
        var fixture=FamilyTestFixture.formationArena(helper,PowerMastery.ADVANCED);
        PowerProfiles.assignForTest(fixture.player,PowerFamily.fromId("poison").orElseThrow());
        var previous=PowerProgression.get(fixture.player).orElseThrow();
        var old=previous.families().get("poison");
        var next=previous.progress("poison",old.preserveLegacy(PowerMastery.ADVANCED,old.legacyAbilities()));
        if(!next.equals(previous)&&!PowerProgression.updatePlayer(fixture.player,previous.revision(),next))
            throw new AssertionError("Cannot seed component-test Poison mastery");
        PowerProfiles.ensureAwakening(fixture.player);fixture.state().MP=HunterMana.maximum(fixture.player);
        net.solocraft.util.CooldownManager.set(fixture.player,"mana_refresh",12000);return fixture;
    }
    private static CorrosiveGlob cast(GameTestHelper helper,FamilyTestFixture fixture) {
        HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId("poison_corrosive_spit").name());
        var globs=helper.getLevel().getEntitiesOfClass(CorrosiveGlob.class,
                fixture.player.getBoundingBox().inflate(24),g->g.ownedBy(fixture.player));
        helper.assertTrue(globs.size()==1,"Native Poison input creates one finite canonical glob");return globs.getFirst();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)
    public static void actualCorrosiveDeliveryDamagesOnceAndProtectsThePartyMember(GameTestHelper helper) {
        try(var fixture=prepare(helper);var ally=FamilyTestFixture.awakened(helper)) {
            var target=FamilyTestFixture.enemy(helper);target.setPos(fixture.player.position().add(0,0,5));
            fixture.state().party=ally.state().party="corrosive_ally_scope";
            ally.player.setPos(fixture.player.position().add(0,0,2));ally.player.setNoGravity(true);
            helper.getLevel().addNewPlayer(ally.player);
            float targetHealth=target.getHealth(),allyHealth=ally.player.getHealth();
            double before=HunterMana.current(fixture.player);var glob=cast(helper,fixture);double paid=HunterMana.current(fixture.player);
            helper.assertTrue(paid<before,"The actual native registry pays once for the admitted glob");
            for(int i=0;i<12;i++)glob.tick();
            helper.assertTrue(glob.impacted()&&glob.hits()==1&&target.getHealth()<targetHealth
                    &&ally.player.getHealth()==allyHealth,"Swept hostile contact has one bounded native hit and preserves protected allies");
            float after=target.getHealth();for(int i=0;i<10;i++)if(!glob.isRemoved())glob.tick();
            helper.assertTrue(glob.isRemoved()&&target.getHealth()==after&&HunterMana.current(fixture.player)==paid,
                    "Impact presentation cannot deal repeated damage or refund native energy");
            target.discard();PowerCombat.clear(fixture.player);
        }
        helper.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)
    public static void wallInsertedDuringCorrosiveFlightStopsDamageAndPreservesTerrain(GameTestHelper helper) {
        try(var fixture=prepare(helper)) {
            var target=FamilyTestFixture.enemy(helper);target.setPos(fixture.player.position().add(0,0,5));
            float health=target.getHealth();var glob=cast(helper,fixture);glob.tick();
            var wall=BlockPos.containing(fixture.player.position().add(0,1,3));
            for(int y=-1;y<=1;y++)helper.getLevel().setBlock(wall.above(y),Blocks.STONE.defaultBlockState(),3);
            for(int i=0;i<15;i++)if(!glob.isRemoved())glob.tick();
            helper.assertTrue(glob.impacted()&&glob.hits()==0&&target.getHealth()==health,
                    "Current terrain clips the swept glob and occludes its acid impact damage");
            helper.assertTrue(helper.getLevel().getBlockState(wall).is(Blocks.STONE),"Corrosion does not destroy terrain");
            for(int y=-1;y<=1;y++)helper.getLevel().setBlock(wall.above(y),Blocks.AIR.defaultBlockState(),3);
            target.discard();PowerCombat.clear(fixture.player);
        }
        helper.succeed();
    }
}
