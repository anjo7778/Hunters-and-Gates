package com.huntersandgates.families.ki.gametest;

import com.huntersandgates.families.ki.KiWave;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.test.FamilyTestFixture;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class KiTrajectoryGameTests {
    private static FamilyTestFixture prepare(GameTestHelper helper) {
        var fixture = FamilyTestFixture.formationArena(helper, PowerMastery.MASTER);
        PowerProfiles.assignForTest(fixture.player, PowerFamily.fromId("ki").orElseThrow());
        var previous = PowerProgression.get(fixture.player).orElseThrow();
        var old = previous.families().get("ki");
        var next = previous.progress("ki", old.preserveLegacy(PowerMastery.MASTER, old.legacyAbilities()));
        if (!next.equals(previous) && !PowerProgression.updatePlayer(fixture.player, previous.revision(), next))
            throw new AssertionError("Cannot seed Ki test mastery");
        PowerProfiles.ensureAwakening(fixture.player);
        fixture.state().MP = HunterMana.maximum(fixture.player);
        net.solocraft.util.CooldownManager.set(fixture.player, "mana_refresh", 12000);
        return fixture;
    }
    private static KiWave cast(GameTestHelper helper, FamilyTestFixture fixture, String id) {
        HunterAbilityRegistry.cast(fixture.player, PowerAbilities.byId(id).name());
        var waves = helper.getLevel().getEntitiesOfClass(KiWave.class, fixture.player.getBoundingBox().inflate(32),
                wave -> wave.ownedBy(fixture.player) && wave.sourceAbility().equals(id));
        helper.assertTrue(waves.size() == 1, "Native registry admits one canonical Ki channel");
        return waves.getFirst();
    }
    @GameTest(template="formation_arena", setupTicks=4, timeoutTicks=80)
    public static void chargeThenOneHitPreservesNativeResourcesAndProtectedAllies(GameTestHelper helper) {
        try (var fixture = prepare(helper); var ally = FamilyTestFixture.awakened(helper)) {
            var actor = fixture.player; var target = FamilyTestFixture.enemy(helper);
            fixture.state().party = "ki_native_allies"; ally.state().party = "ki_native_allies";
            ally.player.setPos(actor.position().add(0, 0, 3)); ally.player.setNoGravity(true);
            helper.getLevel().addNewPlayer(ally.player);
            float targetHealth = target.getHealth(), allyHealth = ally.player.getHealth();
            double before = HunterMana.current(actor);
            var wave = cast(helper, fixture, "ki_focused_lance");
            double after = HunterMana.current(actor);
            helper.assertTrue(after < before && AbilityCooldowns.isOnCooldown(actor, "huntersgates", "ki_focused_lance"),
                    "Native skill pays once at successful world admission");
            for (int i = 0; i < 15; i++) wave.tick();
            helper.assertTrue(target.getHealth() == targetHealth, "Charge geometry cannot deal early damage");
            for (int i = 0; i < 6; i++) wave.tick();
            helper.assertTrue(target.getHealth() < targetHealth && wave.hits() == 1 && ally.player.getHealth() == allyHealth,
                    "One released lance confirms one hostile hit and passes the protected party member safely");
            helper.assertTrue(HunterMana.current(actor) == after, "Delayed hits neither repay nor refund native mana");
            PowerCombat.clear(actor); helper.assertTrue(wave.isRemoved(), "Existing owner cleanup removes the family controller");
            target.discard();
        }
        helper.succeed();
    }
    @GameTest(template="formation_arena", setupTicks=4, timeoutTicks=80)
    public static void newlyObstructedLanceCannotDamageBehindTheWall(GameTestHelper helper) {
        try (var fixture = prepare(helper)) {
            var target = FamilyTestFixture.enemy(helper);
            var wave = cast(helper, fixture, "ki_focused_lance");
            for (int x = 7; x <= 9; x++) for (int y = 2; y <= 5; y++)
                helper.setBlock(new BlockPos(x, y, 12), Blocks.STONE);
            for (int i = 0; i < 20; i++) wave.tick();
            helper.assertTrue(target.getHealth() == target.getMaxHealth() && wave.hits() == 0 && wave.length() < 4,
                    "A wall introduced during charge clips synchronized geometry and actual native damage");
            helper.assertTrue(helper.getBlockState(new BlockPos(8, 3, 12)).is(Blocks.STONE), "Ki does not destroy terrain");
            PowerCombat.clear(fixture.player); target.discard();
        }
        helper.succeed();
    }
    @GameTest(template="formation_arena", setupTicks=4, timeoutTicks=80)
    public static void hostileHitInterruptsChargeAndSecondChannelCannotSpendAgain(GameTestHelper helper) {
        try (var fixture = prepare(helper)) {
            var actor = fixture.player; var target = FamilyTestFixture.enemy(helper);
            var wave = cast(helper, fixture, "ki_focused_lance"); double paid = HunterMana.current(actor);
            HunterAbilityRegistry.cast(actor, PowerAbilities.byId("ki_spiral_wave").name());
            helper.assertTrue(HunterMana.current(actor) == paid && !AbilityCooldowns.isOnCooldown(actor, "huntersgates", "ki_spiral_wave"),
                    "An occupied Ki channel rejects a second allocation without charging another native skill");
            float before = actor.getHealth(); actor.invulnerableTime = 0;
            helper.assertTrue(actor.hurt(actor.damageSources().mobAttack(target), 7) && actor.getHealth() < before,
                    "The interruption is a real hostile native damage event");
            wave.tick();
            helper.assertTrue(wave.isRemoved(), "Confirmed actual hostile damage interrupts the charge");
            helper.assertTrue(target.getHealth() == target.getMaxHealth() && HunterMana.current(actor) == paid,
                    "Interrupted charge delivers no hit and no refund; paid=" + paid + "; actual=" + HunterMana.current(actor));
            PowerCombat.clear(actor); target.discard();
        }
        helper.succeed();
    }
}
