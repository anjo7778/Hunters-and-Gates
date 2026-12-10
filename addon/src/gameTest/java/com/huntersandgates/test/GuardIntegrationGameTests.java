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
    public static void confirmedEpicGuardPreservesNativeResultWithoutRevivingRetiredEnergy(GameTestHelper helper) {
        for(var role:com.huntersandgates.classes.HunterRole.values())try(var fixture=TestHunters.awakened(helper)){
            var player=fixture.player;
            prepareClass(helper,player,role);
            var nativeBefore=fixture.state().serializeNBT(player.registryAccess()).copy();
            ServerPlayerPatch patch=actualPatch(helper,fixture);
            float health=player.getHealth();
            var event=income(patch,AttackResult.ResultType.BLOCKED,true,12);
            var returned=EpicFightEventHooks.Entity.TAKE_DAMAGE_INCOME.postWithListener(event,patch.getEventListener());
            helper.assertTrue(returned==event&&event.getEventContext().hasCalledBy("huntersgates:kinetic_guard"),
                    "The actual registered context-aware observer still sees the native resolved block");
            helper.assertTrue(PowerCombat.kineticEnergy(player)==0,
                    "A confirmed native block cannot revive the retired Kinetic power for "+role);
            helper.assertTrue(event.isCanceled()&&event.getResult()==AttackResult.ResultType.BLOCKED
                            &&event.getDamage()==12&&player.getHealth()==health,
                    "Observation preserves native cancellation, result, damage and health");
            var duplicate=income(patch,AttackResult.ResultType.BLOCKED,true,12);
            EpicFightEventHooks.Entity.TAKE_DAMAGE_INCOME.postWithListener(duplicate,patch.getEventListener());
            var shield=new LivingShieldBlockEvent(player,new DamageContainer(player.damageSources().generic(),12),true);
            NeoForge.EVENT_BUS.post(shield);
            helper.assertTrue(shield.getBlocked()&&!shield.isCanceled()&&shield.getBlockedDamage()==12,
                    "Duplicate vanilla notification retains the original blocked result");
            helper.assertTrue(PowerCombat.kineticEnergy(player)==0
                            &&fixture.state().serializeNBT(player.registryAccess()).equals(nativeBefore)
                            &&player.getData(PowerProfiles.FAMILY).equals("1:kinetic"),
                    "Repeated guard notifications neither restore retired energy nor change native progress or archived data");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void allEpicOutcomesAndArchivedFamiliesKeepRetiredGuardEnergyUnavailable(GameTestHelper helper){
        for(var role:com.huntersandgates.classes.HunterRole.values())try(var fixture=TestHunters.awakened(helper)){
            var player=fixture.player;prepareClass(helper,player,role);
            ServerPlayerPatch patch=actualPatch(helper,fixture);
            for(var result:AttackResult.ResultType.values())for(boolean canceled:new boolean[]{false,true}){
                var event=income(patch,result,canceled,12);
                EpicFightEventHooks.Entity.TAKE_DAMAGE_INCOME.postWithListener(event,patch.getEventListener());
                helper.assertTrue(event.getEventContext().hasCalledBy("huntersgates:kinetic_guard")
                                &&PowerCombat.kineticEnergy(player)==0,
                        "Every native outcome passes the installed observer without reviving retired power: "+role+" / "+result+" / "+canceled);
                helper.assertTrue(event.getResult()==result&&event.isCanceled()==canceled&&event.getDamage()==12,
                        "The observer cannot turn another native result into a guard");
            }
            var zero=income(patch,AttackResult.ResultType.BLOCKED,true,0);
            EpicFightEventHooks.Entity.TAKE_DAMAGE_INCOME.postWithListener(zero,patch.getEventListener());
            helper.assertTrue(PowerCombat.kineticEnergy(player)==0,"A zero-damage native block supplies no retired energy");
            // Restore a different historical save value, never invoke a retired
            // family acquisition API or claim it as an available class power.
            player.setData(PowerProfiles.FAMILY,"1:sans");
            var archived=income(patch,AttackResult.ResultType.BLOCKED,true,12);
            EpicFightEventHooks.Entity.TAKE_DAMAGE_INCOME.postWithListener(archived,patch.getEventListener());
            helper.assertTrue(PowerCombat.kineticEnergy(player)==0&&player.getData(PowerProfiles.FAMILY).equals("1:sans"),
                    "A different archived family cannot bypass the native class or be rewritten by guard observation");
        }
        helper.succeed();
    }

    private static void prepareClass(GameTestHelper helper,net.minecraft.server.level.ServerPlayer player,
            com.huntersandgates.classes.HunterRole role){
        helper.assertTrue(net.solocraft.api.hunter.HunterClassRegistry.assign(player,
                net.solocraft.api.hunter.HunterClassRegistry.byId(net.minecraft.resources.ResourceLocation.parse(role.nativeId())).orElseThrow()),
                "Actual native registry assigns the disposable class fixture");
        player.setData(PowerProfiles.FAMILY,"1:kinetic");
        PowerProfiles.ensureAwakening(player);
        helper.assertTrue(com.huntersandgates.classes.HunterClassAccess.role(player).orElseThrow()==role
                        &&!com.huntersandgates.integration.NativeHunterAccess.isSystemPlayer(player),
                "An old Kinetic save cannot replace the native class or grant System eligibility");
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
