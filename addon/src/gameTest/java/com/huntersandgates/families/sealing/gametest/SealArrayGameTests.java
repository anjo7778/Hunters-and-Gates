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
    @GameTest(template="formation_arena", setupTicks=4, timeoutTicks=80)
    public static void intactRoutersCannotBindThroughBrokenLeafExpressions(GameTestHelper helper) {
        try (var fixture = prepare(helper)) {
            var target = FamilyTestFixture.enemy(helper); target.setPos(fixture.player.position().add(0, 0, 4));
            var array = cast(helper, fixture, "sealing_layered_binding");
            var first = array.support(2); var second = array.support(3);
            var firstState = helper.getLevel().getBlockState(first); var secondState = helper.getLevel().getBlockState(second);
            helper.getLevel().setBlockAndUpdate(first, Blocks.AIR.defaultBlockState());
            helper.getLevel().setBlockAndUpdate(second, Blocks.AIR.defaultBlockState());
            try { for (int i = 0; i < 5; i++) array.tick(); }
            finally {
                helper.getLevel().setBlockAndUpdate(first, firstState);
                helper.getLevel().setBlockAndUpdate(second, secondState);
            }
            helper.assertTrue(!array.isRemoved() && array.activeMask() == 3, "The root and router survive the broken leaf supports");
            helper.assertTrue(array.confirmedBindings() == 0 && !PowerOperations.controlled(target, "root"),
                    "Intact routing glyphs cannot bypass broken expression prerequisites");
            PowerCombat.clear(fixture.player); target.discard();
        } helper.succeed();
    }
    @GameTest(template="formation_arena", setupTicks=4, timeoutTicks=300)
    public static void livingAttentionReleasesRecoversAndNeverSuppressesTheSameVictimTwice(GameTestHelper helper) {
        var fixture = prepare(helper);
        var targets = java.util.stream.IntStream.range(0, 3).mapToObj(i -> {
            var target = FamilyTestFixture.enemy(helper); target.setPos(fixture.player.position().add((i - 1) * 1.2, 0, 3)); return target;
        }).toList();
        var array = cast(helper, fixture, "sealing_living_seal_script");
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(array.confirmedBindings() == 1 && targets.stream().filter(t -> PowerOperations.controlled(t, "suppress")).count() == 1,
                    "Living Script spends only one expression at a time despite three eligible hostiles");
        });
        helper.runAfterDelay(75, () -> {
            helper.assertTrue(array.confirmedBindings() == 1 && targets.stream().noneMatch(t -> PowerOperations.controlled(t, "suppress")),
                    "The first actual control expires before the network recovery gap ends");
        });
        helper.runAfterDelay(110, () -> helper.assertTrue(array.confirmedBindings() == 2
                && targets.stream().filter(t -> PowerOperations.controlled(t, "suppress")).count() == 1,
                "Expired focus frees attention for a distinct hostile after recovery"));
        helper.runAfterDelay(190, () -> helper.assertTrue(array.confirmedBindings() == 3
                && targets.stream().filter(t -> PowerOperations.controlled(t, "suppress")).count() == 1,
                "The third distinct hostile uses one remaining leaf expression: confirmed=" + array.confirmedBindings()
                        + ", positions=" + targets.stream().map(t -> t.position().subtract(fixture.player.position())).toList()));
        helper.runAfterDelay(260, () -> {
            try {
                helper.assertTrue(!array.isRemoved() && array.confirmedBindings() == 3 && Integer.bitCount(array.spentMask()) == 3
                        && targets.stream().noneMatch(t -> PowerOperations.controlled(t, "suppress")),
                        "The lifetime budget prevents re-suppressing any previous victim while the original script remains visible");
                helper.succeed();
            } finally { PowerCombat.clear(fixture.player); targets.forEach(net.minecraft.world.entity.Entity::discard); fixture.close(); }
        });
    }
    @GameTest(template="formation_arena", setupTicks=4, timeoutTicks=80)
    public static void preparedScriptWaitsForAnActualCrossingAndSpendsOnlyOneTripSeal(GameTestHelper helper) {
        try (var fixture = prepare(helper)) {
            var target = FamilyTestFixture.enemy(helper); target.setPos(fixture.player.position().add(0, 0, 7));
            var second = FamilyTestFixture.enemy(helper); second.setPos(fixture.player.position().add(0, 0, 8));
            float health = target.getHealth(); var array = cast(helper, fixture, "sealing_prepared_script");
            for (int i = 0; i < 5; i++) array.tick();
            helper.assertTrue(array.confirmedBindings() == 0 && !PowerOperations.controlled(target, "root"),
                    "Preparation waits for a real local crossing instead of binding every visible hostile");
            target.setPos(array.nodes().get(2));
            for (int i = 0; i < 5; i++) array.tick();
            helper.assertTrue(array.confirmedBindings() == 1 && PowerOperations.controlled(target, "root") && target.getHealth() == health,
                    "Crossing a supported leaf spends one real short native binding without fabricated damage");
            second.setPos(array.nodes().get(1));
            for (int i = 0; i < 5; i++) array.tick();
            helper.assertTrue(array.confirmedBindings() == 1 && Integer.bitCount(array.spentMask()) == 1 && !PowerOperations.controlled(second, "root"),
                    "The other leaf cannot multiply the single paid trip-seal budget");
            PowerCombat.clear(fixture.player); target.discard(); second.discard();
        } helper.succeed();
    }
}
