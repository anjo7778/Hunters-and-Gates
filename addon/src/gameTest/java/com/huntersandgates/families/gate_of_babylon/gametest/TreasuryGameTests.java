package com.huntersandgates.families.gate_of_babylon.gametest;

import com.google.gson.JsonPrimitive;
import com.huntersandgates.families.gate_of_babylon.*;
import com.huntersandgates.platform.*;
import com.huntersandgates.platform.extensions.FamilyModules;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.*;
import com.huntersandgates.test.FamilyTestFixture;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class TreasuryGameTests {
    private static final String PREFIX="gate_of_babylon_";
    private static FamilyTestFixture prepare(GameTestHelper helper){
        var fixture=FamilyTestFixture.formationArena(helper,PowerMastery.TRANSCENDENT);
        PowerProfiles.assignForTest(fixture.player,PowerFamily.fromId("gate_of_babylon").orElseThrow());
        var portfolio=PowerProgression.get(fixture.player).orElseThrow();var prior=portfolio.families().get("gate_of_babylon");
        var next=portfolio.progress("gate_of_babylon",prior.preserveLegacy(PowerMastery.TRANSCENDENT,prior.legacyAbilities()));
        if(!next.equals(portfolio)&&!PowerProgression.updatePlayer(fixture.player,portfolio.revision(),next))throw new AssertionError("Cannot prepare treasury earned-stage fixture");
        PowerProfiles.ensureAwakening(fixture.player);fixture.state().MP=HunterMana.maximum(fixture.player);
        net.solocraft.util.CooldownManager.set(fixture.player,"mana_refresh",12000);return fixture;
    }
    private static TreasuryController cast(GameTestHelper helper,FamilyTestFixture fixture,String suffix){
        String id=PREFIX+suffix;HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId(id).name());
        var found=helper.getLevel().getEntitiesOfClass(TreasuryController.class,fixture.player.getBoundingBox().inflate(32),c->c.ownedBy(fixture.player)&&c.sourceAbility().equals(id));
        helper.assertTrue(found.size()==1,"One native treasury cast admits one controller: "+id);return found.getFirst();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void sixtyFourPortalsUseOneControllerAndProtectAllies(GameTestHelper helper){
        try(var fixture=prepare(helper);var ally=FamilyTestFixture.awakened(helper)){
            var target=FamilyTestFixture.enemy(helper);fixture.state().party="treasury_protection";ally.state().party="treasury_protection";
            helper.getLevel().addNewPlayer(ally.player);ally.player.setPos(target.position().add(0,0,-1));float friendlyHealth=ally.player.getHealth();
            double before=HunterMana.current(fixture.player);var treasury=cast(helper,fixture,"treasury_rain");
            helper.assertTrue(treasury.nodeCount()==64&&PowerCombat.activeConstructs(fixture.player)==1,"Sixty-four separately posed channels are one shared entity");
            helper.assertTrue(HunterMana.current(fixture.player)==before-HunterMana.cost(fixture.player,AbilityCost.APEX),"The native registry charges once for the whole formation");
            for(int i=0;i<85&&!treasury.isRemoved();i++)treasury.tick();
            helper.assertTrue(treasury.hits()==1&&target.getHealth()<target.getMaxHealth()&&ally.player.getHealth()==friendlyHealth,"Overlapping weapons share one victim exposure and cannot damage native allies");
            helper.assertTrue(!treasury.save(new net.minecraft.nbt.CompoundTag()),"Projected channels are never persistent world loot or entities");
            PowerCombat.clear(fixture.player);helper.assertTrue(treasury.isRemoved()&&PowerCombat.activeConstructs(fixture.player)==0,"Existing session cleanup removes every portal and weapon");target.discard();
        }helper.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=90)
    public static void wallsClipWeaponsAndCannotLeaveBindingLeases(GameTestHelper helper){
        try(var fixture=prepare(helper)){
            var target=FamilyTestFixture.enemy(helper);var treasury=cast(helper,fixture,"weapon_gate_net");float health=target.getHealth();
            var wall=BlockPos.containing(fixture.player.position().add(0,0,2));
            for(int x=-6;x<=6;x++)for(int y=0;y<9;y++)helper.getLevel().setBlockAndUpdate(wall.offset(x,y,0),Blocks.STONE.defaultBlockState());
            for(int i=0;i<70&&!treasury.isRemoved();i++)treasury.tick();
            helper.assertTrue(treasury.hits()==0&&target.getHealth()==health,"Solid cover blocks projected collision and native pinning");
            PowerCombat.clear(fixture.player);
            for(int x=-6;x<=6;x++)for(int y=0;y<9;y++)helper.getLevel().setBlockAndUpdate(wall.offset(x,y,0),Blocks.AIR.defaultBlockState());target.discard();
        }helper.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=90)
    public static void aSpentShutterCannotBeRestoredByCatalogueCommands(GameTestHelper helper){
        try(var fixture=prepare(helper)){
            var target=FamilyTestFixture.enemy(helper);var treasury=cast(helper,fixture,"golden_shutter");for(int i=0;i<18;i++)treasury.tick();
            var arrow=new Arrow(EntityType.ARROW,helper.getLevel());arrow.setOwner(target);arrow.setNoGravity(true);arrow.setPos(fixture.player.getEyePosition().add(0,0,3));arrow.setDeltaMovement(0,0,-.6);helper.getLevel().addFreshEntity(arrow);
            for(int i=0;i<3;i++)treasury.tick();
            helper.assertTrue(treasury.interceptions()==1&&arrow.isRemoved(),"An actual hostile projectile consumes exactly one ready shutter");
            for(int i=0;i<6;i++)treasury.retask();
            helper.assertTrue(treasury.nodes().stream().filter(n->n.role()==TreasuryAllocation.Role.RETIRED).count()==1,"Commands reassign existing channels and never restore a retired aperture");
            PowerCombat.clear(fixture.player);target.discard();
        }helper.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=90)
    public static void dominionPaysOnlyUsefulNativeUpkeepAndHonorsReserves(GameTestHelper helper){
        try(var fixture=prepare(helper)){
            var target=FamilyTestFixture.enemy(helper);target.setPos(fixture.player.position().add(0,0,15));var treasury=cast(helper,fixture,"royal_treasury_dominion");
            fixture.state().MP=HunterMana.maximum(fixture.player)*.1;double low=HunterMana.current(fixture.player);for(int i=0;i<24;i++)treasury.tick();
            helper.assertTrue(treasury.volleys()==0&&HunterMana.current(fixture.player)==low,"A low native reserve leaves the treasury dormant without a free launch");
            fixture.state().MP=HunterMana.maximum(fixture.player);for(int i=0;i<30;i++)treasury.tick();
            helper.assertTrue(treasury.volleys()==1&&HunterMana.current(fixture.player)==HunterMana.maximum(fixture.player)-HunterMana.cost(fixture.player,AbilityCost.NOMINAL),"One useful volley pays native upkeep once rather than once per visible weapon");
            PowerCombat.clear(fixture.player);target.discard();
        }helper.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=60)
    public static void wrongModesAndUnlearnedStagesFailBeforeWorldAdmission(GameTestHelper helper){
        var ability=PowerCatalog.get().abilities().get(PREFIX+"treasury_rain");var parameters=new HashMap<>(ability.steps().getFirst().parameters());parameters.put("mode",new JsonPrimitive("unbounded_army"));
        boolean denied=false;try{FamilyModules.validate("gate_of_babylon",new PowerCatalog.Step(PowerCatalog.Operator.EXTENSION,parameters));}catch(IllegalArgumentException expected){denied=true;}
        helper.assertTrue(denied,"An unsupported family mode fails before world operations");
        try(var fixture=FamilyTestFixture.formationArena(helper,PowerMastery.BEGINNER)){
            PowerProfiles.assignForTest(fixture.player,PowerFamily.fromId("gate_of_babylon").orElseThrow());PowerProfiles.ensureAwakening(fixture.player);fixture.state().MP=HunterMana.maximum(fixture.player);
            double before=HunterMana.current(fixture.player);HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId(ability.id()).name());
            helper.assertTrue(PowerCombat.activeConstructs(fixture.player)==0&&HunterMana.current(fixture.player)==before,"Mastery and native learning checks cannot be bypassed by invoking a known signature name");
        }helper.succeed();
    }
}
