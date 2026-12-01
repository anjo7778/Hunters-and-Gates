package com.huntersandgates.families.sealing.gametest;

import com.huntersandgates.families.sealing.*;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.test.FamilyTestFixture;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.HunterMana;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.skill.HunterAbilityRegistry;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class SealArrayGameTests {
    private static FamilyTestFixture prepare(GameTestHelper helper) {
        var fixture = FamilyTestFixture.formationArena(helper, PowerMastery.TRANSCENDENT);
        PowerProfiles.assignForTest(fixture.player, PowerFamily.fromId("sealing").orElseThrow());
        var portfolio = PowerProgression.get(fixture.player).orElseThrow(); var prior = portfolio.families().get("sealing");
        var next = portfolio.progress("sealing", prior.preserveLegacy(PowerMastery.TRANSCENDENT, prior.legacyAbilities()));
        if (!next.equals(portfolio) && !PowerProgression.updatePlayer(fixture.player, portfolio.revision(), next)) throw new AssertionError("Cannot seed fixture mastery");
        PowerProfiles.ensureAwakening(fixture.player); fixture.state().MP = HunterMana.maximum(fixture.player); return fixture;
    }
    private static SealArrayController cast(GameTestHelper helper, FamilyTestFixture fixture, String id) {
        double before = HunterMana.current(fixture.player);
        HunterAbilityRegistry.cast(fixture.player, PowerAbilities.byId(id).name());
        var arrays = helper.getLevel().getEntitiesOfClass(SealArrayController.class, fixture.player.getBoundingBox().inflate(12), f -> f.ownedBy(fixture.player));
        helper.assertTrue(arrays.size() == 1 && HunterMana.current(fixture.player) < before, "One real native cast pays for one canonical seal controller");
        return arrays.getFirst();
    }
    @GameTest(template="formation_arena", setupTicks=4, timeoutTicks=80)
    public static void brokenRootReleasesNativeBindingWithoutDamage(GameTestHelper helper) {
        try (var fixture = prepare(helper)) {
            var target = FamilyTestFixture.enemy(helper); target.setPos(fixture.player.position().add(0, 0, 4));
            float health = target.getHealth(); var array = cast(helper, fixture, "sealing_layered_binding");
            for (int i = 0; i < 5; i++) array.tick();
            helper.assertTrue(PowerOperations.controlled(target, "root") && array.confirmedBindings() == 1, "Actual hostile root is confirmed once");
            var block = array.support(0); var prior = helper.getLevel().getBlockState(block);
            helper.getLevel().setBlockAndUpdate(block, Blocks.AIR.defaultBlockState());
            try { for (int i = 0; i < 5; i++) array.tick(); }
            finally { helper.getLevel().setBlockAndUpdate(block, prior); }
            helper.assertTrue(array.isRemoved() && !PowerOperations.controlled(target, "root") && target.getHealth() == health, "Breaking a real prerequisite ends all descendants, restores movement and invents no damage");
            target.discard();
        } helper.succeed();
    }
    @GameTest(template="formation_arena", setupTicks=4, timeoutTicks=80)
    public static void revokingSessionReleasesOnlyOwnedControl(GameTestHelper helper) {
        try (var fixture = prepare(helper)) {
            var target = FamilyTestFixture.enemy(helper); target.setPos(fixture.player.position().add(0, 0, 4));
            target.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100, 0));
            var array = cast(helper, fixture, "sealing_living_seal_script");
            for (int i = 0; i < 5; i++) array.tick();
            helper.assertTrue(PowerOperations.controlled(target, "suppress"), "Living script admits one source-owned suppression");
            PowerCombat.clear(fixture.player); array.tick();
            helper.assertTrue(array.isRemoved() && !PowerOperations.controlled(target, "suppress") && target.hasEffect(MobEffects.DAMAGE_RESISTANCE), "Canonical revocation releases this script and preserves an unrelated potion");
            target.discard();
        } helper.succeed();
    }
    @GameTest(template="formation_arena", setupTicks=4, timeoutTicks=80)
    public static void unsupportedTerrainRefusesControllerAdmission(GameTestHelper helper) {
        try (var fixture = prepare(helper)) {
            var initial = cast(helper, fixture, "sealing_prepared_script");
            var block = initial.support(0); var prior = helper.getLevel().getBlockState(block);
            PowerCombat.clear(fixture.player); fixture.state().MP = HunterMana.maximum(fixture.player);
            AbilityCooldowns.clear(fixture.player, "huntersgates", "sealing_prepared_script");
            helper.getLevel().setBlockAndUpdate(block, Blocks.AIR.defaultBlockState());
            try {
                HunterAbilityRegistry.cast(fixture.player, PowerAbilities.byId("sealing_prepared_script").name());
                var arrays = helper.getLevel().getEntitiesOfClass(SealArrayController.class, fixture.player.getBoundingBox().inflate(12), f -> f.ownedBy(fixture.player));
                helper.assertTrue(arrays.isEmpty(), "A missing prerequisite cannot produce a floating support network");
            } finally { helper.getLevel().setBlockAndUpdate(block, prior); }
        } helper.succeed();
    }
    @GameTest(template="formation_arena", setupTicks=4, timeoutTicks=80)
    public static void paidReweavePreservesSpentExpressionAndOriginalControllerAge(GameTestHelper helper) {
        try (var fixture = prepare(helper)) {
            var target = FamilyTestFixture.enemy(helper); target.setPos(fixture.player.position().add(0, 0, 4));
            var array = cast(helper, fixture, "sealing_living_seal_script");
            for (int i = 0; i < 5; i++) array.tick();
            int spent = array.spentMask(); helper.assertTrue(spent != 0, "The native suppression has spent a real expression");
            var block = array.support(1); var prior = helper.getLevel().getBlockState(block);
            helper.getLevel().setBlockAndUpdate(block, Blocks.AIR.defaultBlockState());
            try { for (int i = 0; i < 5; i++) array.tick(); }
            finally { helper.getLevel().setBlockAndUpdate(block, prior); }
            helper.assertTrue(!array.isRemoved() && (array.activeMask() & 2) == 0, "Only the broken branch is released");
            int age = array.controllerAge(); double mana = HunterMana.current(fixture.player);
            var ability = PowerAbilities.byId("sealing_prepared_script"); int cost = HunterMana.cost(fixture.player, ability.cost());
            HunterAbilityRegistry.cast(fixture.player, ability.name());
            var arrays = helper.getLevel().getEntitiesOfClass(SealArrayController.class, fixture.player.getBoundingBox().inflate(12), f -> f.ownedBy(fixture.player));
            helper.assertTrue(arrays.size() == 1 && arrays.getFirst() == array && (array.activeMask() & 2) != 0, "A paid preparation repairs the existing script instead of spawning a duplicate");
            helper.assertTrue(array.controllerAge() == age && array.spentMask() == spent && HunterMana.current(fixture.player) == mana - cost,
                    "Exactly one native payment repairs one node without restoring a charge or resetting lifetime");
            PowerCombat.clear(fixture.player); target.discard();
        } helper.succeed();
    }
    @GameTest(template="formation_arena", setupTicks=4, timeoutTicks=80)
    public static void scriptCleanupPreservesAReplacementControlFromAnotherLease(GameTestHelper helper) {
        try (var fixture = prepare(helper)) {
            var target = FamilyTestFixture.enemy(helper); target.setPos(fixture.player.position().add(0, 0, 4));
            var array = cast(helper, fixture, "sealing_layered_binding");
            for (int i = 0; i < 5; i++) array.tick();
            helper.assertTrue(PowerOperations.controlled(target, "root"), "The initial script owns a real binding");
            HunterAbilityRegistry.cast(fixture.player, PowerAbilities.byId("sealing_1").name());
            array.discard();
            helper.assertTrue(PowerOperations.controlled(target, "root"), "Releasing this controller cannot erase the newer native Binding Sigil lease");
            PowerCombat.clear(fixture.player); target.discard();
        } helper.succeed();
    }
}
