package com.huntersandgates.test;

import com.huntersandgates.classes.HunterClassAccess;
import com.huntersandgates.classes.HunterRole;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.PowerAbilities;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.release.Alpha1Profile;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;
import net.solocraft.api.hunter.HunterClassRegistry;
import net.solocraft.api.skill.HunterAbilityRegistry;
import net.solocraft.api.vessel.VesselRegistry;
import net.solocraft.util.CooldownManager;

/** Reduced-runtime ordinary player skill component; controlled resources and position are fixture inputs. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class Alpha1OrdinaryClassGameTests {
    private Alpha1OrdinaryClassGameTests() {}

    @GameTest(template = "formation_arena", setupTicks = 4, timeoutTicks = 100, batch = "alpha1_ordinary_ranger")
    public static void nativePlayerRangerSlipstreamPaysOnceMovesAndRejectsUnaffordableOrCoolingCasts(GameTestHelper helper) {
        helper.assertTrue(Alpha1Profile.enabled(), "This component must execute under the actual Alpha 1 release profile");
        new RangerCase(helper).start();
    }

    private static final class RangerCase implements AutoCloseable {
        private static final String ID = "wind_2";
        private final GameTestHelper helper;
        private final FamilyTestFixture fixture;
        private final ServerPlayer player;
        private LivingEntity target;
        private Vec3 origin;
        private double mana, xp, gold;
        private int cost;
        private boolean closed;

        private RangerCase(GameTestHelper helper) {
            this.helper = helper;
            fixture = FamilyTestFixture.formationArena(helper, PowerMastery.BEGINNER);
            player = fixture.player;
            helper.testInfo.addListener(new GameTestListener() {
                @Override public void testStructureLoaded(GameTestInfo test) {}
                @Override public void testPassed(GameTestInfo test, GameTestRunner runner) { close(); }
                @Override public void testFailed(GameTestInfo test, GameTestRunner runner) { close(); }
                @Override public void testAddedForRerun(GameTestInfo oldTest, GameTestInfo newTest, GameTestRunner runner) { close(); }
            });
        }

        private void start() { guard(() -> {
            helper.assertTrue(HunterClassRegistry.assign(player, HunterClassRegistry.RANGER),
                    "The original native registry assigns this disposable ordinary Ranger fixture");
            fixture.state().Level = 1;
            fixture.state().prevLevel = 1;
            PowerProfiles.ensureAwakening(player);
            helper.assertTrue(!player.isCreative() && !player.isSpectator() && !fixture.state().Player
                            && VesselRegistry.of(player).isEmpty() && !player.hasData(PowerProfiles.FAMILY)
                            && HunterClassAccess.role(player).filter(role -> role == HunterRole.RANGER).isPresent(),
                    "Paid Ranger mechanics require neither System, a job, a family nor creative resources");
            var ability = PowerAbilities.byId(ID);
            helper.assertTrue(NativeHunterAccess.hasLearned(player, ability.name())
                            && NativeHunterAccess.equip(player, ability.name(), 1)
                            && NativeHunterAccess.equipped(player, 1).equals(ability.name()),
                    "The original learned Ranger technique occupies a real native skill slot");
            target = FamilyTestFixture.enemy(helper);
            origin = player.position();
            xp = fixture.state().Xp;
            gold = fixture.state().golds;
            CooldownManager.set(player, "mana_refresh", 12000);
            AbilityCooldowns.clear(player, "huntersgates", ID);
            fixture.state().MP = 0;
            HunterAbilityRegistry.cast(player, ability.name());
            assertUnaffordable();
            after(2, () -> {
                assertUnaffordable();
                fixture.state().MP = HunterMana.maximum(player);
                mana = HunterMana.current(player);
                cost = HunterMana.cost(player, ability.cost());
                helper.assertTrue(cost > 0 && mana >= cost, "The controlled Survival fixture can pay the unchanged native skill cost");
                HunterAbilityRegistry.cast(player, ability.name());
                assertPaid();
                int operations = PowerOperations.activeCount(player), effects = PowerRuntime.activeCount(player);
                helper.assertTrue(operations > 0, "The original paid Slipstream owns a real native dash operation");
                HunterAbilityRegistry.cast(player, ability.name());
                assertPaid();
                helper.assertTrue(PowerOperations.activeCount(player) == operations && PowerRuntime.activeCount(player) == effects,
                        "Immediate native cooldown refusal creates no second dash or buff");
                after(8, () -> {
                    helper.assertTrue(player.position().distanceToSqr(origin) >= 4,
                            "The original Slipstream must move the native player at least two blocks near a hostile");
                    assertPaid();
                    helper.assertTrue(fixture.state().Level == 1 && fixture.state().Xp == xp && fixture.state().golds == gold
                                    && !NativeHunterAccess.isSystemPlayer(player) && VesselRegistry.of(player).isEmpty(),
                            "Paid ordinary movement grants no native level, XP, gold, System or job");
                    close();
                    helper.succeed();
                });
            });
        }); }

        private void assertUnaffordable() {
            helper.assertTrue(HunterMana.current(player) == 0 && !AbilityCooldowns.isOnCooldown(player, "huntersgates", ID)
                            && PowerOperations.activeCount(player) == 0 && PowerRuntime.activeCount(player) == 0
                            && player.position().distanceToSqr(origin) < 1.0e-8,
                    "The unaffordable original native cast spends nothing and leaves no movement, dash, buff or cooldown");
        }

        private void assertPaid() {
            helper.assertTrue(HunterMana.current(player) == mana - cost && AbilityCooldowns.isOnCooldown(player, "huntersgates", ID),
                    "The actual original Ranger activation pays its native mana and cooldown exactly once");
        }

        private void after(int ticks, Runnable action) {
            helper.runAfterDelay(ticks, () -> { if (!closed && !helper.testInfo.isDone()) guard(action); });
        }

        private void guard(Runnable action) {
            try { action.run(); }
            catch (RuntimeException | Error failure) { close(); throw failure; }
        }

        @Override public void close() {
            if (closed) return;
            closed = true;
            try { PowerCombat.clear(player); }
            finally { try { if (target != null) target.discard(); } finally { fixture.close(); } }
        }
    }
}
