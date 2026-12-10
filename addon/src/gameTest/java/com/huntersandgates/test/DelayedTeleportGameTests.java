package com.huntersandgates.test;

import com.huntersandgates.entity.PowerEffectEntity;
import com.huntersandgates.platform.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;
import net.solocraft.util.CooldownManager;

/** Native casts finish before these deliberately delayed, server-owned movement outcomes. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class DelayedTeleportGameTests {
    private static final String ID="portals_1";

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_delayedteleportgametests_4086c03cd94f")
    public static void delayedPortalReturnKeepsEarnedJobSourceAcrossNativeClassChangeAndOnePayment(GameTestHelper h){
        LivingEntity threat=null;
        try(var fixture=prepare(h)){
            var actor=fixture.player;var origin=actor.position();double mana=HunterMana.current(actor);
            int cost=HunterMana.cost(actor,PowerAbilities.byId(ID).cost());
            HunterAbilityRegistry.cast(actor,PowerAbilities.byId(ID).name());
            var portal=actor.position();
            h.assertTrue(portal.distanceToSqr(origin)>4&&PowerOperations.has(actor,PowerCatalog.Operator.PORTAL)
                    &&PowerEngine.currentAbility(actor)==null,"Native cast creates a real paired portal and leaves its invocation");
            h.assertTrue(progress(actor).evidence().isEmpty(),"An unthreatened outbound cast earns no mastery");
            double paid=HunterMana.current(actor);
            h.assertTrue(paid==mana-cost&&AbilityCooldowns.isOnCooldown(actor,"huntersgates",ID),"SLR pays activation and starts cooldown once");
            // The same earned Void job remains valid across an actual native
            // ordinary-class change. No independent family selector is used.
            h.assertTrue(net.solocraft.api.hunter.HunterClassRegistry.assign(actor,
                    net.solocraft.api.hunter.HunterClassRegistry.TANKER),"The actual native registry changes the disposable class");
            PowerProfiles.ensureAwakening(actor);
            h.assertTrue(com.huntersandgates.classes.HunterAdvancements.definition(actor).filter(job->job.id().equals("void")).isPresent(),
                    "Changing an ordinary native class cannot manufacture or discard the real earned job/claim");
            var unrelated=PowerProgression.get(actor).orElseThrow().families().get("teleportation");
            actor.setPos(portal.add(3,0,0));tick(h);
            threat=FormationGameTests.enemy(h);threat.setPos(origin.add(2,0,0));
            actor.setPos(portal);tick(h);
            var credited=progress(actor);
            h.assertTrue(actor.position().distanceToSqr(origin)<.001
                    &&credited.evidence().get("portals_intermediate").outcomes()==1,
                    "Returning after invocation ends credits exactly one confirmed teleport to its originating family");
            h.assertTrue(h.getLevel().getEntitiesOfClass(PowerEffectEntity.class,actor.getBoundingBox().inflate(24),
                    effect->effect.actor()==actor&&effect.style()==PowerEffectEntity.PORTAL&&effect.sourceAbility().equals(ID)).size()>=3,
                    "The delayed return retains its authored portal source for visual routing");
            tick(h);actor.setPos(portal);tick(h);
            h.assertTrue(actor.position().distanceToSqr(portal)<.001&&progress(actor).equals(credited)
                    &&PowerProgression.get(actor).orElseThrow().families().get("teleportation").equals(unrelated),
                    "The consumed return cannot move twice, duplicate evidence or credit a different technique of the earned job");
            h.assertTrue(HunterMana.current(actor)==paid&&AbilityCooldowns.isOnCooldown(actor,"huntersgates",ID),
                    "Delayed outcomes do not charge native mana again or restart a second cast");
            PowerCombat.clear(actor);
        }finally{if(threat!=null)threat.discard();}
        h.succeed();
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_delayedteleportgametests_215d7f0fbdb1")
    public static void revokedDelayedLeaseCannotMoveCreditOrChargeItsFormerOwner(GameTestHelper h){
        LivingEntity threat=null;
        try(var fixture=prepare(h)){
            var actor=fixture.player;var origin=actor.position();
            HunterAbilityRegistry.cast(actor,PowerAbilities.byId(ID).name());
            var ability=PowerCatalog.get().abilities().get(ID);
            var lease=PowerEngine.lease(actor,ID,ability.steps().getFirst());
            h.assertTrue(lease!=null&&lease.valid(actor)&&PowerEngine.currentAbility(actor)==null,
                    "An issued server lease outlives the actual native cast invocation");
            double paid=HunterMana.current(actor);var before=progress(actor);
            PowerCombat.clear(actor);threat=FormationGameTests.enemy(h);threat.setPos(origin.add(2,0,0));
            var stopped=actor.position();
            h.assertTrue(!lease.valid(actor)&&!PowerTargets.safeTeleport(actor,origin,lease)
                    &&!PowerTargets.safeTeleport(actor,origin,null),"Revoked and missing leases cannot authorize delayed movement");
            tick(h);
            h.assertTrue(actor.position().equals(stopped)&&progress(actor).equals(before)
                    &&HunterMana.current(actor)==paid&&AbilityCooldowns.isOnCooldown(actor,"huntersgates",ID),
                    "Denied delayed work creates no teleport, mastery, refund or second native payment");
            PowerCombat.clear(actor);
        }finally{if(threat!=null)threat.discard();}
        h.succeed();
    }

    private static TestHunters prepare(GameTestHelper h){
        var fixture=FormationGameTests.prepare(h,PowerMastery.BEGINNER);
        fixture.qualifyJob(h,com.huntersandgates.monarch.MonarchTechniques.VOID_MANIFESTATION);
        PowerProfiles.ensureAwakening(fixture.player);
        h.assertTrue(!fixture.player.hasData(PowerProfiles.FAMILY)
                        &&com.huntersandgates.classes.HunterAdvancements.definition(fixture.player).filter(job->job.id().equals("void")).isPresent(),
                "Real portal mechanics require the actual earned native Void job and claim without a family assignment");
        fixture.state().MP=HunterMana.maximum(fixture.player);
        CooldownManager.set(fixture.player,"mana_refresh",12000);
        AbilityCooldowns.clear(fixture.player,"huntersgates",ID);
        return fixture;
    }
    private static FamilyProgress progress(LivingEntity actor){return PowerProgression.get(actor).orElseThrow().families().get("portals");}
    private static void tick(GameTestHelper h){PowerOperations.tick(new ServerTickEvent.Post(()->true,h.getLevel().getServer()));}
}
