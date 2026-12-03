package com.huntersandgates.test;

import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.power.PowerProfiles;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import yesman.epicfight.api.event.EpicFightEventHooks;
import yesman.epicfight.api.event.types.entity.TakeDamageEvent;
import yesman.epicfight.api.utils.AttackResult;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;

/**
 * Exercises the installed global adapter through Epic Fight's actual event hook.
 * These tests supply resolved native results; they do not simulate physical guard
 * input or claim that the native GuardSkill's weapon/animation rules were tested.
 */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class GuardIntegrationGameTests {
    private GuardIntegrationGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void confirmedEpicGuardReachesRegisteredObserverAndDeduplicates(GameTestHelper helper) {
        try (var fixture = TestHunters.awakened(helper)) {
            var player = fixture.player;
            PowerProfiles.assignForTest(player, PowerFamily.KINETIC);
            ServerPlayerPatch patch = actualPatch(helper, fixture);
            float health = player.getHealth();
            var event = income(patch, AttackResult.ResultType.BLOCKED, true, 12);
            var returned = EpicFightEventHooks.Entity.TAKE_DAMAGE_INCOME.postWithListener(event, patch.getEventListener());
            helper.assertTrue(returned == event && event.getEventContext().hasCalledBy("huntersgates:kinetic_guard"),
                    "Common setup must install the actual global context-aware guard observer");
            helper.assertTrue(PowerCombat.kineticEnergy(player) == 6,
                    "A confirmed Epic Fight block must store half its damage through the registered hook");
            helper.assertTrue(event.isCanceled() && event.getResult() == AttackResult.ResultType.BLOCKED
                            && event.getDamage() == 12 && player.getHealth() == health,
                    "Observation must preserve the native cancellation, result, damage and health");

            var duplicate = income(patch, AttackResult.ResultType.BLOCKED, true, 12);
            EpicFightEventHooks.Entity.TAKE_DAMAGE_INCOME.postWithListener(duplicate, patch.getEventListener());
            var shield = new LivingShieldBlockEvent(player,
                    new DamageContainer(player.damageSources().generic(), 12), true);
            NeoForge.EVENT_BUS.post(shield);
            helper.assertTrue(shield.getBlocked() && !shield.isCanceled() && shield.getBlockedDamage() == 12,
                    "The duplicate native shield notification must remain a blocked result");
            helper.assertTrue(PowerCombat.kineticEnergy(player) == 6,
                    "Repeated Epic Fight and vanilla notifications in the same tick cannot double-credit a guard");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void unconfirmedEpicOutcomesAndForeignFamiliesCannotStoreEnergy(GameTestHelper helper) {
        try (var fixture = TestHunters.awakened(helper)) {
            var player = fixture.player;
            PowerProfiles.assignForTest(player, PowerFamily.KINETIC);
            ServerPlayerPatch patch = actualPatch(helper, fixture);
            for (var result : AttackResult.ResultType.values()) {
                for (boolean canceled : new boolean[]{false, true}) {
                    if (result == AttackResult.ResultType.BLOCKED && canceled) continue;
                    var event = income(patch, result, canceled, 12);
                    EpicFightEventHooks.Entity.TAKE_DAMAGE_INCOME.postWithListener(event, patch.getEventListener());
                    helper.assertTrue(event.getEventContext().hasCalledBy("huntersgates:kinetic_guard"),
                            "Negative cases must also pass through the installed observer");
                    helper.assertTrue(PowerCombat.kineticEnergy(player) == 0,
                            "Only a canceled BLOCKED outcome may store energy: " + result + ", canceled=" + canceled);
                    helper.assertTrue(event.getResult() == result && event.isCanceled() == canceled && event.getDamage() == 12,
                            "The observer must not convert another outcome into a guard");
                }
            }
            var zeroDamage = income(patch, AttackResult.ResultType.BLOCKED, true, 0);
            EpicFightEventHooks.Entity.TAKE_DAMAGE_INCOME.postWithListener(zeroDamage, patch.getEventListener());
            helper.assertTrue(PowerCombat.kineticEnergy(player) == 0, "A block with no blocked damage gives no energy");
            PowerProfiles.assignForTest(player, PowerFamily.SANS);
            var foreignFamily = income(patch, AttackResult.ResultType.BLOCKED, true, 12);
            EpicFightEventHooks.Entity.TAKE_DAMAGE_INCOME.postWithListener(foreignFamily, patch.getEventListener());
            helper.assertTrue(PowerCombat.kineticEnergy(player)>0,
                    "A real guard still feeds acquired Kinetic while another owned family is selected");
        }
        try(var foreign=TestHunters.awakened(helper)){
            PowerProfiles.assignForTest(foreign.player,PowerFamily.SANS);
            var patch=actualPatch(helper,foreign);var hit=income(patch,AttackResult.ResultType.BLOCKED,true,12);
            EpicFightEventHooks.Entity.TAKE_DAMAGE_INCOME.postWithListener(hit,patch.getEventListener());
            helper.assertTrue(PowerCombat.kineticEnergy(foreign.player)==0,"A hunter who never acquired Kinetic cannot gain its guard energy");
        }
        helper.succeed();
    }

    private static ServerPlayerPatch actualPatch(GameTestHelper helper, TestHunters fixture) {
        ServerPlayerPatch patch = EpicFightCapabilities.getServerPlayerPatch(fixture.player);
        helper.assertTrue(patch != null && patch.getOriginal() == fixture.player,
                "The exact pinned Epic Fight must supply a native ServerPlayerPatch for the real survival player");
        return patch;
    }

    private static TakeDamageEvent.Income income(ServerPlayerPatch patch, AttackResult.ResultType result,
                                                boolean canceled, float damage) {
        var event = new TakeDamageEvent.Income(patch, patch.getOriginal().damageSources().generic(), damage);
        event.setResult(result);
        if (canceled) {
            event.getEventContext().subscriptionStart("huntersgates_test:resolved_native_outcome");
            event.cancel();
            event.getEventContext().subscriptionEnd();
        }
        return event;
    }
}
