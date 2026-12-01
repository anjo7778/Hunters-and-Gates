package com.huntersandgates.families.cursed_energy.gametest;

import com.huntersandgates.families.cursed_energy.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.test.FamilyTestFixture;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class CursedEnergyGameTests {
    private static FamilyTestFixture prepare(GameTestHelper helper) {
        var fixture=FamilyTestFixture.formationArena(helper,PowerMastery.BEGINNER);
        PowerProfiles.assignForTest(fixture.player,PowerFamily.fromId("cursed_energy").orElseThrow());
        var portfolio=PowerProgression.get(fixture.player).orElseThrow();var old=portfolio.families().get("cursed_energy");
        helper.assertTrue(PowerProgression.updatePlayer(fixture.player,portfolio.revision(),
                portfolio.progress("cursed_energy",old.preserveLegacy(PowerMastery.TRANSCENDENT,old.legacyAbilities()))),"Explicit family fixture stage seed");
        PowerProfiles.ensureAwakening(fixture.player);fixture.state().MP=HunterMana.maximum(fixture.player);return fixture;
    }
    private static void cast(FamilyTestFixture fixture,String id) { HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId(id).name()); }
    private static CursedExpression expression(GameTestHelper helper,FamilyTestFixture fixture,String id) {
        var fields=helper.getLevel().getEntitiesOfClass(CursedExpression.class,fixture.player.getBoundingBox().inflate(24),
                field->field.ownedBy(fixture.player)&&field.sourceAbility().equals(id));
        helper.assertTrue(fields.size()==1,"A real native cast must admit exactly one cursed expression: "+id);return fields.getFirst();
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=70)
    public static void aLearnedDependentTechniqueCannotInventPreparation(GameTestHelper helper) {
        try(var fixture=prepare(helper)) {
            var enemy=FamilyTestFixture.enemy(helper);double mana=HunterMana.current(fixture.player);
            cast(fixture,"cursed_energy_divergent_strike");
            helper.assertTrue(HunterMana.current(fixture.player)==mana&&PowerCombat.activeConstructs(fixture.player)==0,
                    "No prepared flow means no dependent cast, native payment or invented allocation");
            enemy.discard();
        }
        helper.succeed();
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)
    public static void canceledAdmissionCannotConsumeOrDuplicatePreparedNodes(GameTestHelper helper) {
        var fixture=prepare(helper);var enemy=FamilyTestFixture.enemy(helper);
        cast(fixture,"cursed_energy_cursed_flow");
        var flow=expression(helper,fixture,"cursed_energy_cursed_flow");
        helper.runAfterDelay(8,()->{
            try {
                int available=flow.available();double mana=HunterMana.current(fixture.player);
                var cancellations=new java.util.concurrent.atomic.AtomicInteger();
                Consumer<EntityJoinLevelEvent> reject=event->{
                    if(event.getEntity()instanceof CursedExpression field&&field.mode().equals("divergent")) { cancellations.incrementAndGet();event.setCanceled(true); }
                };
                NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class,reject);
                try { cast(fixture,"cursed_energy_divergent_strike"); } finally { NeoForge.EVENT_BUS.unregister(reject); }
                helper.assertTrue(cancellations.get()==1&&flow.available()==available&&HunterMana.current(fixture.player)==mana
                        &&PowerCombat.activeConstructs(fixture.player)==1,
                        "Canceled child admission preserves existing paid flow, spends nothing and leaks no controller");
            } finally { enemy.discard();fixture.close(); }
            helper.succeed();
        });
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)
    public static void earlyNativeContactSpendsTheFlashAttemptWithoutAnAutomaticCritical(GameTestHelper helper) {
        var fixture=prepare(helper);var enemy=FamilyTestFixture.enemy(helper);
        enemy.teleportTo(fixture.player.getX(),fixture.player.getY(),fixture.player.getZ()+2.2);
        cast(fixture,"cursed_energy_cursed_flow");
        helper.runAfterDelay(8,()->{
            cast(fixture,"cursed_energy_precision_black_flash");
            var flash=expression(helper,fixture,"cursed_energy_precision_black_flash");
            helper.runAfterDelay(1,()->fixture.player.attack(enemy));
            helper.runAfterDelay(40,()->{
                try {
                    helper.assertTrue(flash.nodes()==0&&flash.confirmedReactions()==0,
                            "An actual early native hit consumes its allocation but cannot automatically become Black Flash");
                } finally { enemy.discard();fixture.close(); }
                helper.succeed();
            });
        });
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void escapingTheDelayedImpactDoesNotRefundOrBypassRange(GameTestHelper helper) {
        var fixture=prepare(helper);var enemy=FamilyTestFixture.enemy(helper);
        enemy.teleportTo(fixture.player.getX(),fixture.player.getY(),fixture.player.getZ()+2.2);
        cast(fixture,"cursed_energy_cursed_flow");
        helper.runAfterDelay(8,()->{
            cast(fixture,"cursed_energy_divergent_strike");
            var divergent=expression(helper,fixture,"cursed_energy_divergent_strike");
            helper.runAfterDelay(2,()->{
                fixture.player.attack(enemy);float health=enemy.getHealth();
                helper.assertTrue(health<enemy.getMaxHealth()&&divergent.nodes()==0,"A real native contact spends the prepared attempt");
                enemy.teleportTo(enemy.getX()+20,enemy.getY(),enemy.getZ());
                helper.runAfterDelay(35,()->{
                    try {
                        helper.assertTrue(divergent.confirmedReactions()==0&&divergent.nodes()==0&&enemy.getHealth()==health,
                                "The delayed release respects current range and cannot restore a spent node after an escape");
                    } finally { enemy.discard();fixture.close(); }
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100)
    public static void aVictimLeavingTheDomainCannotReceiveItsPendingRelease(GameTestHelper helper) {
        var fixture=prepare(helper);var enemy=FamilyTestFixture.enemy(helper);
        enemy.teleportTo(fixture.player.getX(),fixture.player.getY(),fixture.player.getZ()+2.2);
        cast(fixture,"cursed_energy_cursed_flow");
        helper.runAfterDelay(8,()->{
            cast(fixture,"cursed_energy_personal_domain");
            var domain=expression(helper,fixture,"cursed_energy_personal_domain");
            helper.runAfterDelay(2,()->{
                fixture.player.attack(enemy);float health=enemy.getHealth();
                helper.assertTrue(health<enemy.getMaxHealth()&&domain.nodes()==1,"A real in-boundary contact spends one of the domain's two nodes");
                enemy.teleportTo(fixture.player.getX(),fixture.player.getY(),fixture.player.getZ()+7);
                helper.runAfterDelay(35,()->{
                    try {
                        helper.assertTrue(domain.confirmedReactions()==0&&domain.nodes()==1&&enemy.getHealth()==health,
                                "Leaving the five-block domain defeats a pending release even inside the general source range");
                    } finally { enemy.discard();fixture.close(); }
                    helper.succeed();
                });
            });
        });
    }
}
