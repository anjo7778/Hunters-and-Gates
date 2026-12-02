package com.huntersandgates.families.chakra.gametest;

import com.huntersandgates.families.chakra.ChakraWeave;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.test.FamilyTestFixture;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class ChakraWeaveGameTests {
    private static FamilyTestFixture prepare(GameTestHelper helper) {
        var fixture = FamilyTestFixture.formationArena(helper, PowerMastery.MASTER);
        PowerProfiles.assignForTest(fixture.player, PowerFamily.fromId("chakra").orElseThrow());
        var previous = PowerProgression.get(fixture.player).orElseThrow();
        var old = previous.families().get("chakra");
        var next = previous.progress("chakra", old.preserveLegacy(PowerMastery.MASTER, old.legacyAbilities()));
        if (!next.equals(previous) && !PowerProgression.updatePlayer(fixture.player, previous.revision(), next))
            throw new AssertionError("Cannot seed component-test Chakra mastery");
        PowerProfiles.ensureAwakening(fixture.player);
        fixture.state().MP = HunterMana.maximum(fixture.player);
        net.solocraft.util.CooldownManager.set(fixture.player, "mana_refresh", 12000);
        return fixture;
    }
    private static LivingEntity enemy(GameTestHelper helper, FamilyTestFixture fixture, double x, double z) {
        var target = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(8, 3, 12));
        target.setPos(fixture.player.position().add(x, 0, z)); target.setNoGravity(true); return target;
    }
    private static ChakraWeave cast(GameTestHelper helper, FamilyTestFixture fixture, String id) {
        HunterAbilityRegistry.cast(fixture.player, PowerAbilities.byId(id).name());
        var weaves = helper.getLevel().getEntitiesOfClass(ChakraWeave.class,
                fixture.player.getBoundingBox().inflate(24), w -> w.ownedBy(fixture.player));
        helper.assertTrue(weaves.size() == 1, "Real native cast allocates one Chakra attention channel");
        return weaves.getFirst();
    }
    @GameTest(template="formation_arena", setupTicks=4, timeoutTicks=80)
    public static void wallAndSeparationSeverIndividualStrandsWithoutHoldingTheVictim(GameTestHelper helper) {
        try (var fixture = prepare(helper)) {
            var a = enemy(helper, fixture, 0, 5); var b = enemy(helper, fixture, 4, 5);
            var weave = cast(helper, fixture, "chakra_thread_net"); weave.tick();
            helper.assertTrue(weave.bindings() == 2 && PowerOperations.controlled(a, "tether")
                    && PowerOperations.controlled(b, "tether"), "Two useful native restraints are independently allocated");
            var wall = BlockPos.containing(fixture.player.position().add(0, 1, 2));
            helper.getLevel().setBlock(wall, Blocks.STONE.defaultBlockState(), 3);
            weave.tick();
            helper.assertTrue(!PowerOperations.controlled(a, "tether") && PowerOperations.controlled(b, "tether")
                    && weave.bindings() == 1, "A new wall cuts only the occluded strand and releases its target immediately");
            b.setPos(fixture.player.position().add(0, 0, 17)); weave.tick();
            helper.assertTrue(weave.isRemoved() && !PowerOperations.controlled(b, "tether"),
                    "Separation releases the last target and retires the paid controller without reacquisition");
            helper.getLevel().setBlock(wall, Blocks.AIR.defaultBlockState(), 3);
            a.discard(); b.discard(); PowerCombat.clear(fixture.player);
        }
        helper.succeed();
    }
    @GameTest(template="formation_arena", setupTicks=4, timeoutTicks=80)
    public static void replacedStrandAndControllerCleanupPreserveAnotherCastersControl(GameTestHelper helper) {
        try (var fixture = prepare(helper); var other = prepare(helper)) {
            fixture.state().party = other.state().party = "chakra_scope_test";
            other.player.setPos(fixture.player.position().add(1, 0, -2));
            var a = enemy(helper, fixture, 0, 4); var b = enemy(helper, fixture, 1, 5);
            var weave = cast(helper, fixture, "chakra_thread_net"); weave.tick();
            helper.assertTrue(weave.bindings() == 2, "Original net actually owns two restraints");
            HunterAbilityRegistry.cast(other.player, PowerAbilities.byId("chakra_1").name());
            helper.assertTrue(AbilityCooldowns.isOnCooldown(other.player, "huntersgates", "chakra_1"),
                    "The competing restraint is a real paid native skill from another caster");
            weave.tick(); PowerCombat.clear(fixture.player);
            helper.assertTrue(weave.isRemoved() && !PowerOperations.controlled(a, "tether")
                    && PowerOperations.controlled(b, "tether"),
                    "Retiring the old source cannot erase the newer caster's canonical binding");
            PowerCombat.clear(other.player); a.discard(); b.discard();
        }
        helper.succeed();
    }
    @GameTest(template="formation_arena", setupTicks=4, timeoutTicks=80)
    public static void palmWindupPaysOnceProtectsAlliesAndRejectsConcurrentChannels(GameTestHelper helper) {
        try (var fixture = prepare(helper); var ally = FamilyTestFixture.awakened(helper)) {
            var target = enemy(helper, fixture, 0, 3);
            fixture.state().party = ally.state().party = "chakra_contact_allies";
            ally.player.setPos(fixture.player.position().add(0, 0, 2)); ally.player.setNoGravity(true);
            helper.getLevel().addNewPlayer(ally.player);
            double before = HunterMana.current(fixture.player); float health = target.getHealth(), protectedHealth = ally.player.getHealth();
            var weave = cast(helper, fixture, "chakra_spiral_palm"); double paid = HunterMana.current(fixture.player);
            helper.assertTrue(paid < before, "The native registry pays for the admitted contact channel once");
            HunterAbilityRegistry.cast(fixture.player, PowerAbilities.byId("chakra_lattice").name());
            helper.assertTrue(HunterMana.current(fixture.player) == paid
                    && !AbilityCooldowns.isOnCooldown(fixture.player, "huntersgates", "chakra_lattice"),
                    "A concurrent weave is rejected without another charge or deadline");
            for (int i = 0; i < 5; i++) weave.tick();
            helper.assertTrue(target.getHealth() == health, "A visible forming palm cannot hit before contact timing");
            for (int i = 0; i < 5; i++) weave.tick();
            helper.assertTrue(target.getHealth() < health && weave.hits() == 1
                    && ally.player.getHealth() == protectedHealth && HunterMana.current(fixture.player) == paid,
                    "One actual hostile contact preserves party protection and native accounting");
            PowerCombat.clear(fixture.player); target.discard();
        }
        helper.succeed();
    }
    @GameTest(template="formation_arena", setupTicks=4, timeoutTicks=80)
    public static void retreatDuringPalmWindupProducesNoHitOrRefund(GameTestHelper helper) {
        try (var fixture = prepare(helper)) {
            var target = enemy(helper, fixture, 0, 3); float health = target.getHealth();
            var weave = cast(helper, fixture, "chakra_spiral_palm"); double paid = HunterMana.current(fixture.player);
            for (int i = 0; i < 5; i++) weave.tick();
            target.setPos(fixture.player.position().add(0, 0, 5));
            for (int i = 0; i < 16; i++) weave.tick();
            helper.assertTrue(weave.isRemoved() && weave.hits() == 0 && target.getHealth() == health
                    && HunterMana.current(fixture.player) == paid, "A retreat defeats contact; spent native energy is not refunded");
            PowerCombat.clear(fixture.player); target.discard();
        }
        helper.succeed();
    }
}
