package com.huntersandgates.test;

import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.test.FamilyTestFixture;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;
import java.util.function.Consumer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/** Native regression for lead-owned SC-006. No manufactured proof data. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeCounterOutcomeGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=60,batch="class_job_nativecounteroutcomegametests_60d1bff97278")
    public static void nativeLateCancellationCannotReviveRetiredChargeOrProgress(GameTestHelper helper){
        try(var fixture=prepared(helper)){
            var enemy=FamilyTestFixture.enemy(helper);enemy.teleportTo(fixture.player.getX(),fixture.player.getY(),fixture.player.getZ()+2.2);float health=enemy.getHealth();
            Consumer<LivingIncomingDamageEvent> cancel=event->{if(event.getEntity()==enemy)event.setCanceled(true);};
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,cancel);
            try{
                fixture.player.attack(enemy);
                helper.assertTrue(enemy.getHealth()==health&&!com.huntersandgates.platform.PowerOperations.has(fixture.player,com.huntersandgates.platform.PowerCatalog.Operator.COUNTER),
                        "A retired charge is absent and the actual later native veto still prevents damage");
                assertNoEvidence(helper,fixture);
            }finally{NeoForge.EVENT_BUS.unregister(cancel);enemy.discard();}
        }helper.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=60,batch="class_job_nativecounteroutcomegametests_d3fb81982283")
    public static void nativeAbsorptionCannotReviveRetiredChargeOrProgress(GameTestHelper helper){
        try(var fixture=prepared(helper)){
            var enemy=FamilyTestFixture.enemy(helper);enemy.teleportTo(fixture.player.getX(),fixture.player.getY(),fixture.player.getZ()+2.2);
            enemy.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_ABSORPTION).setBaseValue(100);
            enemy.setAbsorptionAmount(100);float health=enemy.getHealth();
            fixture.player.attack(enemy);
            helper.assertTrue(enemy.getHealth()==health&&enemy.getAbsorptionAmount()<100,"Native absorption consumes the augmented attack without HP loss");
            assertNoEvidence(helper,fixture);enemy.discard();
        }helper.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=60,batch="class_job_nativecounteroutcomegametests_111cf172c395")
    public static void nestedNativeHitCannotCreateARetiredChargeReceipt(GameTestHelper helper){
        try(var fixture=prepared(helper)){
            var enemy=FamilyTestFixture.enemy(helper);enemy.teleportTo(fixture.player.getX(),fixture.player.getY(),fixture.player.getZ()+2.2);float health=enemy.getHealth();boolean[] nested={false};
            Consumer<LivingIncomingDamageEvent> recurse=event->{
                if(event.getEntity()!=enemy||nested[0])return;
                nested[0]=true;enemy.invulnerableTime=0;
                enemy.hurt(event.getSource(),1);event.setCanceled(true);
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,recurse);
            try{
                fixture.player.attack(enemy);
                helper.assertTrue(nested[0]&&enemy.getHealth()<health,"A separate real nested hit reused the outer native DamageSource while the charged outer sequence was canceled");
                assertNoEvidence(helper,fixture);
            }finally{NeoForge.EVENT_BUS.unregister(recurse);enemy.discard();}
        }helper.succeed();
    }
    private static FamilyTestFixture prepared(GameTestHelper helper){
        var fixture=FamilyTestFixture.formationArena(helper,PowerMastery.BEGINNER);
        var actor=fixture.player;
        actor.setData(PowerProfiles.FAMILY,"1:cursed_energy");
        PowerProfiles.ensureAwakening(actor);
        // Reproduce a stale learned identifier from an old save. The actual
        // registry must still deny class-incompatible retired execution.
        var name=PowerAbilities.byId("cursed_energy_1").name();
        com.huntersandgates.integration.NativeHunterAccess.learn(actor,name);
        double mana=HunterMana.current(actor);
        HunterAbilityRegistry.cast(actor,name);
        helper.assertTrue(HunterMana.current(actor)==mana&&!AbilityCooldowns.isOnCooldown(actor,"huntersgates","cursed_energy_1")
                        &&!com.huntersandgates.platform.PowerOperations.has(actor,com.huntersandgates.platform.PowerCatalog.Operator.COUNTER),
                "The registered retired charge cannot spend mana, start cooldown or allocate a counter for a native class");
        return fixture;
    }
    private static void assertNoEvidence(GameTestHelper helper,FamilyTestFixture fixture){
        helper.assertTrue(PowerProgression.get(fixture.player).isEmpty()
                        &&fixture.player.getData(PowerProfiles.CLASS_ADVANCEMENTS).isEmpty()
                        &&fixture.player.getData(PowerProfiles.FAMILY).equals("1:cursed_energy"),
                "Native hits cannot create independent family mastery, a class advancement or overwrite retired saved history");
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=60,batch="class_job_nativecounteroutcomegametests_f546b9ed4007")
    public static void retiredChargeDenialLeavesOrdinaryNativeMeleeAndProgressUntouched(GameTestHelper helper) {
        try(var fixture=prepared(helper)){
            var actor=fixture.player;var enemy=FamilyTestFixture.enemy(helper);
            try{
                enemy.teleportTo(actor.getX(),actor.getY(),actor.getZ()+2.2);
                double mana=HunterMana.current(actor);
                double strength=actor.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
                float health=enemy.getHealth();actor.attack(enemy);
                helper.assertTrue(enemy.getHealth()<health
                                &&actor.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE)==strength
                                &&HunterMana.current(actor)==mana
                                &&!com.huntersandgates.platform.PowerOperations.has(actor,com.huntersandgates.platform.PowerCatalog.Operator.COUNTER)
                                &&!AbilityCooldowns.isOnCooldown(actor,"huntersgates","cursed_energy_1"),
                        "A real ordinary native melee hit remains possible without a retired charge, additional stats or mana payment");
                assertNoEvidence(helper,fixture);
            }finally{enemy.discard();}
        }
        helper.succeed();
    }
}
