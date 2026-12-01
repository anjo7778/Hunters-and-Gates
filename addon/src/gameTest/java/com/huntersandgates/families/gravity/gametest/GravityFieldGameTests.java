package com.huntersandgates.families.gravity.gametest;

import com.huntersandgates.families.gravity.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.test.FamilyTestFixture;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class GravityFieldGameTests {
    private static FamilyTestFixture prepare(GameTestHelper helper) {
        var fixture = FamilyTestFixture.formationArena(helper, PowerMastery.TRANSCENDENT);
        PowerProfiles.assignForTest(fixture.player, PowerFamily.fromId("gravity").orElseThrow());
        var portfolio = PowerProgression.get(fixture.player).orElseThrow();
        var old = portfolio.families().get("gravity");
        var seeded = portfolio.progress("gravity", old.preserveLegacy(PowerMastery.TRANSCENDENT, old.legacyAbilities()));
        if (!seeded.equals(portfolio) && !PowerProgression.updatePlayer(fixture.player, portfolio.revision(), seeded))
            throw new AssertionError("Cannot prepare independent test mastery");
        PowerProfiles.ensureAwakening(fixture.player);
        fixture.state().MP = HunterMana.maximum(fixture.player);
        net.solocraft.util.CooldownManager.set(fixture.player, "mana_refresh", 12000);
        return fixture;
    }
    private static GravityField cast(GameTestHelper helper, FamilyTestFixture fixture, String id) {
        double mana = HunterMana.current(fixture.player);
        HunterAbilityRegistry.cast(fixture.player, PowerAbilities.byId(id).name());
        var fields = helper.getLevel().getEntitiesOfClass(GravityField.class, fixture.player.getBoundingBox().inflate(32),
                field -> field.ownedBy(fixture.player) && field.sourceAbility().equals(id));
        helper.assertTrue(fields.size() == 1 && HunterMana.current(fixture.player) < mana
                && AbilityCooldowns.isOnCooldown(fixture.player, "huntersgates", id), "One real native cast admits and pays for the entire field: " + id);
        return fields.getFirst();
    }

    @GameTest(template="formation_arena", setupTicks=4, timeoutTicks=95)
    public static void noAiVictimActuallyMovesWithoutChangingNativeFlags(GameTestHelper helper) {
        var fixture = prepare(helper); var target = FamilyTestFixture.enemy(helper); ((Mob) target).setNoAi(true);
        Vec3 before = target.position(); boolean gravity = target.isNoGravity(), collision = target.noPhysics;
        var field = cast(helper, fixture, "gravity_lift_field");
        helper.runAfterDelay(35, () -> { try (fixture) {
            helper.assertTrue(target.getY() > before.y + .3 && target.getY() <= before.y + 3.001,
                    "A real NoAI mob receives bounded external displacement rather than a velocity-only fixture");
            helper.assertTrue(((Mob) target).isNoAi() && target.isNoGravity() == gravity && target.noPhysics == collision,
                    "The native AI/collision/gravity owner remains unchanged");
            helper.assertTrue(field.forceChanges() > 0 && !field.save(new CompoundTag()) && PowerCombat.activeConstructs(fixture.player) == 1,
                    "One leased unsaved controller owns the entire visible allocation");
            PowerCombat.clear(fixture.player); helper.assertTrue(field.isRemoved(), "Common owner cleanup removes the field");
            target.discard(); helper.succeed();
        }});
    }

    @GameTest(template="formation_arena", setupTicks=4, timeoutTicks=95)
    public static void normalVictimUsesNativeTravelAndStillRespectsLiftCeiling(GameTestHelper helper) {
        var fixture = prepare(helper); var target = FamilyTestFixture.enemy(helper); ((Mob) target).setNoAi(false);
        double before = target.getY(); var field = cast(helper, fixture, "gravity_lift_field");
        helper.runAfterDelay(35, () -> { try (fixture) {
            helper.assertTrue(target.getY() > before + .3 && target.getY() <= before + 3.05 && !((Mob) target).isNoAi(),
                    "Ordinary native travel integrates a finite lift without switching AI or exceeding its ceiling; rise="
                            + (target.getY() - before) + ", noAi=" + ((Mob) target).isNoAi() + " " + field.diagnostic());
            PowerCombat.clear(fixture.player); target.discard(); helper.succeed();
        }});
    }

    @GameTest(template="formation_arena", setupTicks=4, timeoutTicks=70)
    public static void fullyResistantTargetCannotCreateAFalseUsefulCastOrPayment(GameTestHelper helper) {
        try (var fixture = prepare(helper)) {
            var target = FamilyTestFixture.enemy(helper);
            target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            double mana = HunterMana.current(fixture.player); Vec3 before = target.position();
            HunterAbilityRegistry.cast(fixture.player, PowerAbilities.byId("gravity_lift_field").name());
            helper.assertTrue(HunterMana.current(fixture.player) == mana && target.position().equals(before)
                    && PowerCombat.activeConstructs(fixture.player) == 0
                    && !AbilityCooldowns.isOnCooldown(fixture.player, "huntersgates", "gravity_lift_field"),
                    "A fully resistant target denies force allocation, payment, cooldown and manufactured lift evidence");
            target.discard();
        } helper.succeed();
    }

    @GameTest(template="formation_arena", setupTicks=4, timeoutTicks=95)
    public static void loadedCeilingClipsTheWholeBodyWithoutPhaseOrUncheckedStepUp(GameTestHelper helper) {
        var fixture = prepare(helper); var target = FamilyTestFixture.enemy(helper); ((Mob) target).setNoAi(true);
        double before = target.getY(); var field = cast(helper, fixture, "gravity_lift_field");
        BlockPos roof = BlockPos.containing(target.position()).above(3);
        for (int x=-1; x<=1; x++) for (int z=-1; z<=1; z++) helper.getLevel().setBlockAndUpdate(roof.offset(x,0,z), Blocks.STONE.defaultBlockState());
        helper.runAfterDelay(40, () -> { try (fixture) {
            helper.assertTrue(target.getY() > before + .2 && target.getBoundingBox().maxY <= roof.getY() + .001
                    && !target.noPhysics && ((Mob) target).isNoAi(), "Real native collision clips the full lifted body beneath a loaded ceiling");
            PowerCombat.clear(fixture.player); target.discard();
            for (int x=-1; x<=1; x++) for (int z=-1; z<=1; z++) helper.getLevel().setBlockAndUpdate(roof.offset(x,0,z), Blocks.AIR.defaultBlockState());
            helper.succeed();
        }});
    }

    @GameTest(template="formation_arena", setupTicks=4, timeoutTicks=115)
    public static void fallingStarRequiresRealRiseAndRecordsOneNativeGroundImpact(GameTestHelper helper) {
        var fixture = prepare(helper); var target = FamilyTestFixture.enemy(helper); ((Mob) target).setNoAi(true);
        double before = target.getY(); var field = cast(helper, fixture, "gravity_falling_star");
        helper.runAfterDelay(23, () -> helper.assertTrue(target.getY() > before + .3,
                "A slam must first earn observed physical rise"));
        helper.runAfterDelay(85, () -> { try (fixture) {
            helper.assertTrue(field.groundedSlams() == 1 && field.impacts() == 1 && target.getHealth() < target.getMaxHealth(),
                    "The observed native floor collision produces exactly one attributed impact before later native damage knockback");
            PowerCombat.clear(fixture.player); target.discard(); helper.succeed();
        }});
    }

    @GameTest(template="formation_arena", setupTicks=4, timeoutTicks=85)
    public static void cancellationEndsTheWholeAllocationAndCannotContinueMovingANoAiVictim(GameTestHelper helper) {
        var fixture = prepare(helper); var target = FamilyTestFixture.enemy(helper); ((Mob) target).setNoAi(true);
        var field = cast(helper, fixture, "gravity_three_field_conjunction");
        helper.runAfterDelay(28, () -> {
            helper.assertTrue(field.anchors().size() == 3 && field.forceChanges() > 0, "Three distinct axes share one active native controller");
            PowerCombat.clear(fixture.player); Vec3 stopped = target.position();
            helper.runAfterDelay(6, () -> { try (fixture) {
                helper.assertTrue(field.isRemoved() && PowerCombat.activeConstructs(fixture.player) == 0 && target.position().equals(stopped),
                        "Revoking the canonical owner cancels every logical node and every future external displacement");
                target.discard(); helper.succeed();
            }});
        });
    }
}
