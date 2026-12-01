package com.huntersandgates.families.beast_transformation.gametest;

import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.test.FamilyTestFixture;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class BeastRoarGameTests {
    private static final String ROAR = "beast_transformation_territorial_roar";
    static FamilyTestFixture beast(GameTestHelper helper) {
        var fixture = FamilyTestFixture.formationArena(helper, PowerMastery.BEGINNER);
        PowerProfiles.assignForTest(fixture.player, PowerFamily.fromId("beast_transformation").orElseThrow());
        var portfolio = PowerProgression.get(fixture.player).orElseThrow(); var prior = portfolio.families().get("beast_transformation");
        var next = portfolio.progress("beast_transformation", prior.preserveLegacy(PowerMastery.ADVANCED, prior.legacyAbilities()));
        helper.assertTrue(next.equals(portfolio) || PowerProgression.updatePlayer(fixture.player, portfolio.revision(), next), "Independent starting mastery fixture attaches");
        PowerProfiles.ensureAwakening(fixture.player); fixture.state().MP = HunterMana.maximum(fixture.player); return fixture;
    }
    private static LivingEntity threat(GameTestHelper helper, LivingEntity actor, Vec3 offset) {
        var target = FamilyTestFixture.enemy(helper); target.setPos(actor.position().add(offset)); target.setDeltaMovement(Vec3.ZERO); return target;
    }
    @GameTest(template="formation_arena", setupTicks=4, timeoutTicks=80, batch="beast_roar")
    public static void roarPaysOnceForFourFrontalThreatsAndReleasesOnlyItsControl(GameTestHelper helper) {
        var targets = new ArrayList<LivingEntity>();
        try (var fixture = beast(helper)) {
            var player = fixture.player;
            for (var offset : List.of(new Vec3(0,0,2),new Vec3(2,0,3),new Vec3(-2,0,3),new Vec3(0,0,5.5),new Vec3(-3,0,3))) targets.add(threat(helper, player, offset));
            var behind = threat(helper, player, new Vec3(0,0,-3)); targets.add(behind);
            var high = threat(helper, player, new Vec3(0,4,2)); targets.add(high);
            double before = HunterMana.current(player); int cost = HunterMana.cost(player, PowerAbilities.byId(ROAR).cost());
            HunterAbilityRegistry.cast(player, PowerAbilities.byId(ROAR).name());
            helper.assertTrue(before - HunterMana.current(player) == cost && AbilityCooldowns.isOnCooldown(player, "huntersgates", ROAR), "One real roar pays one native cost and cooldown");
            helper.assertTrue(targets.stream().filter(t -> PowerOperations.controlled(t,"root")).count() == 4
                    && !PowerOperations.controlled(behind,"root") && !PowerOperations.controlled(high,"root"), "Four admitted frontal threats share one finite roar; rear and high threats are excluded");
            helper.assertTrue(targets.stream().allMatch(t -> t.getHealth() == t.getMaxHealth()), "Useful crowd control does not invent destructive damage");
            PowerCombat.clear(player);
            helper.assertTrue(targets.stream().noneMatch(t -> PowerOperations.controlled(t,"root")), "Revoking the source releases every owned root immediately");
        } finally { targets.forEach(net.minecraft.world.entity.Entity::discard); }
        helper.succeed();
    }
    @GameTest(template="formation_arena", setupTicks=4, timeoutTicks=80, batch="beast_roar")
    public static void blockedAndRearThreatsCannotSpendARoarOrCreateMastery(GameTestHelper helper) {
        var targets = new ArrayList<LivingEntity>(); var original = new LinkedHashMap<BlockPos,BlockState>();
        try (var fixture = beast(helper)) {
            var player = fixture.player; var floor = BlockPos.containing(player.position());
            targets.add(threat(helper, player, new Vec3(0,0,4))); targets.add(threat(helper, player, new Vec3(0,0,-3)));
            for (int x=-1;x<=1;x++) for (int y=0;y<4;y++) {
                var position = floor.offset(x,y,2); original.put(position,helper.getLevel().getBlockState(position));
                helper.getLevel().setBlockAndUpdate(position,Blocks.STONE.defaultBlockState());
            }
            double before = HunterMana.current(player); var progress = PowerProgression.get(player).orElseThrow();
            HunterAbilityRegistry.cast(player, PowerAbilities.byId(ROAR).name());
            helper.assertTrue(HunterMana.current(player) == before && !AbilityCooldowns.isOnCooldown(player,"huntersgates",ROAR)
                    && targets.stream().noneMatch(t -> PowerOperations.controlled(t,"root")) && PowerProgression.get(player).orElseThrow().equals(progress),
                    "A blocked or rear target cannot grant an effect, debit or fabricated mastery outcome");
        } finally { original.forEach((pos,state) -> helper.getLevel().setBlockAndUpdate(pos,state)); targets.forEach(net.minecraft.world.entity.Entity::discard); }
        helper.succeed();
    }
}
