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
        var fixture=FormationGameTests.prepare(h,PowerMastery.BEGINNER);var actor=fixture.player;var target=FormationGameTests.enemy(h);
        fixture.qualifyJob(h,com.huntersandgates.monarch.MonarchTechniques.CREATION_MANIFESTATION);PowerProfiles.ensureAwakening(actor);fixture.state().MP=HunterMana.maximum(actor);
        Vec3 start=actor.position();target.setPos(start.add(0,0,11));float health=target.getHealth();double mana=HunterMana.current(actor);
        // Retain the original11block far hostile. The actual Creation technique
        // has7block travel plus2.5block impact, so also observe its real9block
        // target and require that the farther original target remains unharmed.
        var reachable=FormationGameTests.enemy(h);reachable.setPos(start.add(0,0,9));float reachableHealth=reachable.getHealth();
        net.solocraft.util.CooldownManager.set(actor,"mana_refresh",12000);
        HunterAbilityRegistry.cast(actor,PowerAbilities.byId("arsenal_blade_step").name());
        h.assertTrue(target.getHealth()==health&&reachable.getHealth()==reachableHealth&&HunterMana.current(actor)<mana,"The native cast pays once and queues its impact without attacking the original distant location");
        double paid=HunterMana.current(actor);
        h.runAfterDelay(10,()->{try(fixture){
            h.assertTrue(actor.position().distanceToSqr(start)>=36&&reachable.getHealth()<reachableHealth&&target.getHealth()==health,"A real Creation dash reaches its authored impact target while the original farther hostile remains outside the smaller actual impact radius");
            h.assertTrue(Math.abs(HunterMana.current(actor)-paid)<.001,"The queued impact spends no second cost and creates no resource refund");
            PowerCombat.clear(actor);target.discard();reachable.discard();h.succeed();
        }});
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_dashcompositiongametests_36fa68d5bd63")
    public static void canceledDashCannotLeaveADeferredImpactBehind(GameTestHelper h){
        var fixture=FormationGameTests.prepare(h,PowerMastery.BEGINNER);var actor=fixture.player;var target=FormationGameTests.enemy(h);
        fixture.qualifyJob(h,com.huntersandgates.monarch.MonarchTechniques.CREATION_MANIFESTATION);PowerProfiles.ensureAwakening(actor);fixture.state().MP=HunterMana.maximum(actor);
        target.setPos(actor.position().add(0,0,11));float health=target.getHealth();
        var reachable=FormationGameTests.enemy(h);reachable.setPos(actor.position().add(0,0,9));float reachableHealth=reachable.getHealth();
        HunterAbilityRegistry.cast(actor,PowerAbilities.byId("arsenal_blade_step").name());PowerCombat.clear(actor);
        h.runAfterDelay(10,()->{try(fixture){h.assertTrue(target.getHealth()==health&&reachable.getHealth()==reachableHealth,"Canceling the owning dash discards its queued area lease");target.discard();reachable.discard();h.succeed();}});
    }
}
