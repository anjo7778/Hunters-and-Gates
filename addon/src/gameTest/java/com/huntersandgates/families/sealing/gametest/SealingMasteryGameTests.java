package com.huntersandgates.families.sealing.gametest;

import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.*;
import com.huntersandgates.test.FamilyTestFixture;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Independent native advancement trials. Only the starting stage is fixture setup.
 * No evidence injection, clock edits, resource refills or cooldown resets occur during a trial.
 */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class SealingMasteryGameTests {
    @GameTest(template="formation_arena", setupTicks=4, timeoutTicks=700, batch="sealing_mastery")
    public static void beginnerEarnsIntermediateThroughUsefulNativeBindings(GameTestHelper helper) {
        new Trial(helper, PowerMastery.BEGINNER, PowerMastery.INTERMEDIATE, "sealing_1", new int[]{3}, 120, false).start();
    }
    @GameTest(template="formation_arena", setupTicks=4, timeoutTicks=1600, batch="sealing_mastery")
    public static void intermediateEarnsAdvancedAcrossSeparateHexLockEncounters(GameTestHelper helper) {
        new Trial(helper, PowerMastery.INTERMEDIATE, PowerMastery.ADVANCED, "sealing_2", new int[]{2, 2}, 120, false).start();
    }
    @GameTest(template="formation_arena", setupTicks=4, timeoutTicks=2800, batch="sealing_mastery")
    public static void advancedEarnsExpertThroughContestedLayeredBinding(GameTestHelper helper) {
        new Trial(helper, PowerMastery.ADVANCED, PowerMastery.EXPERT, "sealing_layered_binding", new int[]{2, 2, 2}, 200, false).start();
    }
    @GameTest(template="formation_arena", setupTicks=4, timeoutTicks=4200, batch="sealing_mastery")
    public static void expertEarnsMasterByCombiningRealLayeredBindingsAndHexLocks(GameTestHelper helper) {
        new Trial(helper, PowerMastery.EXPERT, PowerMastery.MASTER, "sealing_2", new int[]{2, 2, 2, 2}, 200, true).start();
    }
    @GameTest(template="formation_arena", setupTicks=4, timeoutTicks=6400, batch="sealing_mastery")
    public static void masterEarnsTranscendentThroughFiveContestedArrayEncounters(GameTestHelper helper) {
        new Trial(helper, PowerMastery.MASTER, PowerMastery.TRANSCENDENT, "sealing_interlocking_seal_array", new int[]{3, 3, 2, 2, 2}, 320, false).start();
    }

    private static final class Trial {
        final GameTestHelper helper;
        final FamilyTestFixture fixture;
        final PowerMastery initial, destination;
        final String ability, milestone;
        final int[] groups;
        final int spacing;
        final boolean combination;
        final double nativeLevel;
        final String nativeRank;
        final boolean systemPlayer;
        final FamilyProgress otherFamily;
        LivingEntity target;
        int group, outcome;

        Trial(GameTestHelper helper, PowerMastery initial, PowerMastery destination, String ability, int[] groups, int spacing, boolean combination) {
            this.helper = helper; this.initial = initial; this.destination = destination; this.ability = ability;
            this.milestone = "sealing_" + destination.name().toLowerCase(java.util.Locale.ROOT);
            this.groups = groups; this.spacing = spacing; this.combination = combination;
            fixture = FamilyTestFixture.formationArena(helper, PowerMastery.BEGINNER);
            PowerProfiles.assignForTest(fixture.player, PowerFamily.fromId("sealing").orElseThrow());
            var portfolio = portfolio(); var prior = portfolio.families().get("sealing");
            var next = portfolio.progress("sealing", prior.preserveLegacy(initial, prior.legacyAbilities()));
            if (!next.equals(portfolio) && !PowerProgression.updatePlayer(fixture.player, portfolio.revision(), next)) throw new AssertionError("Cannot seed starting stage");
            PowerProfiles.ensureAwakening(fixture.player);
            fixture.state().MP = HunterMana.maximum(fixture.player);
            nativeLevel = fixture.state().Level; nativeRank = NativeHunterAccess.rank(fixture.player);
            systemPlayer = NativeHunterAccess.isSystemPlayer(fixture.player);
            otherFamily = portfolio().families().get("sans");
        }
        PowerPortfolio portfolio() { return PowerProgression.get(fixture.player).orElseThrow(); }
        FamilyProgress progress() { return portfolio().families().get("sealing"); }
        void start() { guard(() -> {
            helper.assertTrue(otherFamily != null, "The fixture retains a separate owned Sans progression record");
            helper.assertTrue(progress().earned() == initial && !progress().completed().contains(milestone), "Only the prior stage is seeded");
            if (initial == PowerMastery.BEGINNER) {
                HunterAbilityRegistry.cast(fixture.player, PowerAbilities.byId(ability).name());
                helper.assertTrue(progress().evidence().isEmpty() && progress().earned() == initial, "An actual empty native cast grants no mastery");
            }
            helper.runAfterDelay(120, this::round);
        }); }
        void round() { guard(() -> {
            PowerCombat.clear(fixture.player);
            target = FamilyTestFixture.enemy(helper); target.setPos(fixture.player.position().add(0, 0, 4));
            if (combination) {
                cast("sealing_layered_binding");
                helper.runAfterDelay(10, () -> guard(() -> helper.assertTrue(PowerOperations.controlled(target, "root"), "The combination starts with an actual new Layered Binding")));
                helper.runAfterDelay(40, this::mainCast);
            } else mainCast();
        }); }
        void cast(String id) {
            var definition = PowerAbilities.byId(id); double before = HunterMana.current(fixture.player);
            int cost = HunterMana.cost(fixture.player, definition.cost());
            helper.assertTrue(before >= cost, "Native reserves must cover the whole trial without refills: " + id
                    + ", mana=" + before + ", cost=" + cost + ", group=" + group + ", outcome=" + outcome);
            helper.assertTrue(!AbilityCooldowns.isOnCooldown(fixture.player, "huntersgates", id), "The trial waits for actual native cadence: " + id);
            HunterAbilityRegistry.cast(fixture.player, definition.name());
            helper.assertTrue(AbilityCooldowns.isOnCooldown(fixture.player, "huntersgates", id) && HunterMana.current(fixture.player) == before - cost,
                    "Each useful technique uses one native payment and its real cooldown: " + id + ", mana=" + before
                            + ", cost=" + cost + ", after=" + HunterMana.current(fixture.player)
                            + ", learned=" + NativeHunterAccess.hasLearned(fixture.player, definition.name())
                            + ", stage=" + progress().earned() + ", group=" + group + ", outcome=" + outcome);
        }
        void mainCast() { guard(() -> {
            // Twelve HIGH arrays exceed one native reserve. Use the authored lower-cost
            // alternative after each encounter's array, keeping every real payment intact.
            cast(destination == PowerMastery.TRANSCENDENT && outcome > 0 ? "sealing_1" : ability);
            helper.runAfterDelay(10, this::observe);
        }); }
        void observe() { guard(() -> {
            String mode = ability.equals("sealing_2") ? "suppress" : "root";
            helper.assertTrue(PowerOperations.controlled(target, mode), "Useful control actually reaches the distinct hostile");
            helper.assertTrue(PowerPortfolioNbt.read(PowerPortfolioNbt.write(portfolio())).equals(portfolio()),
                    "Actual partial Sealing evidence survives native NBT serialization before the next outcome");
            target.discard(); target = null;
            outcome++;
            boolean finalOutcome = group == groups.length - 1 && outcome == groups[group];
            if (!finalOutcome) {
                helper.assertTrue(progress().earned() == initial && !progress().completed().contains(milestone),
                        "Fewer than the required spaced useful outcomes cannot award the next stage");
                int delay = spacing;
                if (outcome == groups[group]) { group++; outcome = 0; delay = 700; }
                helper.runAfterDelay(delay, this::round); return;
            }
            helper.assertTrue(progress().earned() == destination && progress().completed().contains(milestone),
                    "Actual native outcomes complete the authored Sealing transition: " + milestone);
            var saved = PowerPortfolioNbt.write(portfolio());
            helper.assertTrue(PowerPortfolioNbt.read(saved.copy()).equals(portfolio()), "Earned mastery and witnesses survive native NBT serialization");
            helper.assertTrue(java.util.Objects.equals(otherFamily, portfolio().families().get("sans")) && fixture.state().Level == nativeLevel
                    && NativeHunterAccess.rank(fixture.player).equals(nativeRank) && NativeHunterAccess.isSystemPlayer(fixture.player) == systemPlayer,
                    "Sealing advancement preserves other family progress, native level/rank and System ownership");
            close(); helper.succeed();
        }); }
        void guard(Runnable action) { try { action.run(); } catch (Throwable failure) { close(); throw failure; } }
        void close() { PowerCombat.clear(fixture.player); if (target != null) target.discard(); fixture.close(); }
    }
}
