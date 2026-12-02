package com.huntersandgates.families.cursed_energy.gametest;

import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.test.FamilyTestFixture;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Candidate regression for lead-owned SC-006. No manufactured proof data. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class CursedChargeReceiptGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=60)
    public static void soulLanePaidChargedHitHasExactlyOneUsefulOutcome(GameTestHelper helper) {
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
