package com.huntersandgates.test;

import com.huntersandgates.power.*;
import com.huntersandgates.policy.PowerMastery;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class DashCompositionGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_dashcompositiongametests_aa3694ffef6a")
    public static void meteorImpactWaitsForTheRealDashDestination(GameTestHelper h){
        var fixture=FormationGameTests.prepare(h,PowerMastery.ADVANCED);var actor=fixture.player;var target=FormationGameTests.enemy(h);
        PowerProfiles.assignForTest(actor,PowerFamily.fromId("saiyan").orElseThrow());PowerProfiles.ensureAwakening(actor);fixture.state().MP=HunterMana.maximum(actor);
        Vec3 start=actor.position();target.setPos(start.add(0,0,11));float health=target.getHealth();double mana=HunterMana.current(actor);
        net.solocraft.util.CooldownManager.set(actor,"mana_refresh",12000);
        HunterAbilityRegistry.cast(actor,PowerAbilities.byId("saiyan_2").name());
        h.assertTrue(target.getHealth()==health&&HunterMana.current(actor)<mana,"The native cast pays once and queues its impact without attacking the original distant location");
        double paid=HunterMana.current(actor);
        h.runAfterDelay(10,()->{try(fixture){
            h.assertTrue(actor.position().distanceToSqr(start)>=36&&target.getHealth()<health,"A real dash closes the gap before its composed area impact damages the hostile");
            h.assertTrue(Math.abs(HunterMana.current(actor)-paid)<.001,"The queued impact spends no second cost and creates no resource refund");
            PowerCombat.clear(actor);target.discard();h.succeed();
        }});
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_dashcompositiongametests_36fa68d5bd63")
    public static void canceledDashCannotLeaveADeferredImpactBehind(GameTestHelper h){
        var fixture=FormationGameTests.prepare(h,PowerMastery.ADVANCED);var actor=fixture.player;var target=FormationGameTests.enemy(h);
        PowerProfiles.assignForTest(actor,PowerFamily.fromId("saiyan").orElseThrow());PowerProfiles.ensureAwakening(actor);fixture.state().MP=HunterMana.maximum(actor);
        target.setPos(actor.position().add(0,0,11));float health=target.getHealth();
        HunterAbilityRegistry.cast(actor,PowerAbilities.byId("saiyan_2").name());PowerCombat.clear(actor);
        h.runAfterDelay(10,()->{try(fixture){h.assertTrue(target.getHealth()==health,"Canceling the owning dash discards its queued area lease");target.discard();h.succeed();}});
    }
}
