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
    public static void nativeLateCancellationCannotCreditAConsumedCharge(GameTestHelper helper){
        try(var fixture=prepared(helper)){
            var enemy=FamilyTestFixture.enemy(helper);enemy.teleportTo(fixture.player.getX(),fixture.player.getY(),fixture.player.getZ()+2.2);float health=enemy.getHealth();
            Consumer<LivingIncomingDamageEvent> cancel=event->{if(event.getEntity()==enemy)event.setCanceled(true);};
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,cancel);
            try{
                fixture.player.attack(enemy);
                helper.assertTrue(enemy.getHealth()==health&&!com.huntersandgates.platform.PowerOperations.has(fixture.player,com.huntersandgates.platform.PowerCatalog.Operator.COUNTER),
                        "The native attempt consumed the charge, but the later native veto prevented damage");
                assertNoEvidence(helper,fixture);
            }finally{NeoForge.EVENT_BUS.unregister(cancel);enemy.discard();}
        }helper.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=60,batch="class_job_nativecounteroutcomegametests_d3fb81982283")
    public static void absorptionWithoutActualHealthLossCannotCreditACharge(GameTestHelper helper){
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
    public static void nestedHitReusingTheSameDamageSourceCannotStealTheOuterChargeReceipt(GameTestHelper helper){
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
        PowerProfiles.assignForTest(fixture.player,PowerFamily.fromId("cursed_energy").orElseThrow());
        double mana=HunterMana.current(fixture.player);
        HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId("cursed_energy_1").name());
        helper.assertTrue(HunterMana.current(fixture.player)<mana,"Independent real charge setup pays native mana");
        return fixture;
    }
    private static void assertNoEvidence(GameTestHelper helper,FamilyTestFixture fixture){
        var progress=PowerProgression.get(fixture.player).orElseThrow().families().get("cursed_energy");
        helper.assertTrue(progress.earned()==PowerMastery.BEGINNER&&progress.evidence().isEmpty(),"No confirmed charged health damage can manufacture mastery");
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=60,batch="class_job_nativecounteroutcomegametests_f546b9ed4007")
    public static void aPaidActuallyConsumedNativeChargeProducesUsefulHitEvidence(GameTestHelper helper) {
        try(var fixture=FamilyTestFixture.formationArena(helper,PowerMastery.BEGINNER)) {
            PowerProfiles.assignForTest(fixture.player,PowerFamily.fromId("cursed_energy").orElseThrow());
            var before=PowerProgression.get(fixture.player).orElseThrow().families().get("cursed_energy");
            helper.assertTrue(before.earned()==PowerMastery.BEGINNER&&before.evidence().isEmpty(),"Actual independent Beginner without progress injection");
            var enemy=FamilyTestFixture.enemy(helper);
            try {
                enemy.teleportTo(fixture.player.getX(),fixture.player.getY(),fixture.player.getZ()+2.2);
                double mana=HunterMana.current(fixture.player);
                HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId("cursed_energy_1").name());
                helper.assertTrue(HunterMana.current(fixture.player)<mana&&AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates","cursed_energy_1"),
                        "Original Hunter Black Flash is paid through its native registry");
                float health=enemy.getHealth();fixture.player.attack(enemy);float damage=health-enemy.getHealth();
                helper.assertTrue(damage>12,"The real native melee event actually consumed and augmented the charge: damage="+damage);
                var after=PowerProgression.get(fixture.player).orElseThrow().families().get("cursed_energy");
                var evidence=after.evidence().get("cursed_energy_intermediate");
                helper.assertTrue(evidence!=null&&evidence.outcomes()==1,
                        "A paid actually consumed native charge must credit one useful HIT to the authored Beginner milestone; damage="+damage+" progress="+after);
            } finally { enemy.discard(); }
        }
        helper.succeed();
    }
}
