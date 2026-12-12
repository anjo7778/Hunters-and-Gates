package com.huntersandgates.test;

import com.huntersandgates.entity.*;
import com.huntersandgates.platform.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Arrow;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class AbsoluteJudgmentGameTests {
    private static final String ID="sans_absolute_judgment";
    private static void configure(LivingEntity actor,AutomationControls controls){
        var p=PowerProgression.get(actor).orElseThrow();if(!PowerPreferences.configure(actor,p.revision(),"sans",controls))throw new AssertionError("Cannot configure owned stance");
    }
    private static PowerFormationEntity cast(GameTestHelper h,TestHunters fixture){
        net.solocraft.util.CooldownManager.set(fixture.player,"mana_refresh",12000);
        HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId(ID).name());return FormationGameTests.only(h,fixture.player);
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_absolutejudgmentgametests_0e8b2ae9c84b")
    public static void weakThreatsGetSmallMixedAllocationsAndManualWallRemainsManual(GameTestHelper h){
        try(var fixture=FormationGameTests.prepare(h,PowerMastery.TRANSCENDENT)){
            var actor=fixture.player;var target=FormationGameTests.enemy(h);target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(30);target.setHealth(30);
            fixture.state().Level=40;fixture.state().prevLevel=40;PowerProfiles.ensureAwakening(actor);
            double mana=HunterMana.current(actor);var stance=cast(h,fixture);
            h.assertTrue(fixture.state().Player&&fixture.state().Level==40&&stance.isAutonomous()&&stance.nodeCount()==3,
                    "An actual earned level40 Soul Warden retains its System and claim while allocating only three nodes against a small threat; nodes="+stance.nodeCount()+", system="+fixture.state().Player+", level="+fixture.state().Level);
            double initial=HunterMana.current(actor);h.assertTrue(initial<mana,"The native skill registry pays the stance activation");
            for(int i=0;i<18;i++)stance.tick();
            h.assertTrue(target.getHealth()<30&&stance.autonomousVolleys()==1&&HunterMana.current(actor)==initial-HunterMana.cost(actor,AbilityCost.NOMINAL),
                    "A coordinated useful volley pays one additional native upkeep cost rather than one cost per visual node");
            h.assertTrue(stance.visualNodes().stream().anyMatch(n->n.kind()==PowerConstructEntity.BONE)
                    &&stance.visualNodes().stream().anyMatch(n->n.kind()==PowerConstructEntity.BLASTER),"Licensed skulls and bones share one authoritative entity");
            fixture.state().MP=HunterMana.maximum(actor);AbilityCooldowns.clear(actor,"huntersgates","sans_blaster_wall");
            HunterAbilityRegistry.cast(actor,PowerAbilities.byId("sans_blaster_wall").name());
            h.assertTrue(PowerCombat.activeConstructs(actor)==2,"A separate manually activated wall coexists with the small autonomous allocation");
            var dispatcher=actor.getServer().getCommands().getDispatcher();var source=actor.createCommandSourceStack();
            double beforeDismiss=HunterMana.current(actor);var session=PowerCombat.castSession(actor);
            int clock=AbilityCooldowns.remainingTicks(actor,"huntersgates",ID);
            h.assertTrue(dispatcher.execute("hunterpowers automation fire dismiss",source)==0
                            &&!stance.isRemoved()&&PowerCombat.activeConstructs(actor)==2,
                    "An earned job cannot dismiss a family it does not own");
            boolean editRejected=false;
            try{dispatcher.execute("hunterpowers automation sans offense true",source);}
            catch(com.mojang.brigadier.exceptions.CommandSyntaxException expected){editRejected=true;}
            h.assertTrue(editRejected,"Restoring dismissal does not restore retired family preference commands");
            h.assertTrue(dispatcher.execute("hunterpowers automation sans dismiss",source)==1
                            &&stance.isRemoved()&&PowerCombat.activeConstructs(actor)==1,
                    "Manual dismissal stops the stance while retaining the explicitly cast wall");
            h.assertTrue(HunterMana.current(actor)==beforeDismiss&&PowerCombat.isCurrentSession(actor,session)
                            &&AbilityCooldowns.remainingTicks(actor,"huntersgates",ID)==clock,
                    "Dismissal grants no refund, clock reset or replacement combat session");
            PowerCombat.clear(actor);target.discard();
        }catch(com.mojang.brigadier.exceptions.CommandSyntaxException error){throw new AssertionError(error);}
        h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_absolutejudgmentgametests_88d2e4807727")
    public static void nativeResourceReserveStopsOffenseAndDefenseWithoutFreeImmunity(GameTestHelper h){
        try(var fixture=FormationGameTests.prepare(h,PowerMastery.TRANSCENDENT)){
            var actor=fixture.player;var target=FormationGameTests.enemy(h);var stance=cast(h,fixture);
            configure(actor,AutomationControls.DEFAULT.limits(16,8,90));fixture.state().MP=HunterMana.maximum(actor)*.2;
            double mana=HunterMana.current(actor);for(int i=0;i<34;i++)stance.tick();
            h.assertTrue(stance.autonomousVolleys()==0&&target.getHealth()==target.getMaxHealth()&&HunterMana.current(actor)==mana,
                    "An exhausted stance remains dormant above the configured native reserve and cannot generate free damage");
            target.setPos(actor.position().add(0,0,2));float health=actor.getHealth();actor.invulnerableTime=0;actor.hurt(actor.damageSources().mobAttack(target),4);
            h.assertTrue(actor.getHealth()<health&&stance.interceptions()==0&&stance.evasions()==0&&HunterMana.current(actor)==mana,
                    "Insufficient native resources cannot create a free dodge, guard or permanent immunity");PowerCombat.clear(actor);target.discard();
        }
        h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_absolutejudgmentgametests_bcfd61816fcc")
    public static void defenseOnlyCountersRequireAnActualHostileInterception(GameTestHelper h){
        try(var fixture=FormationGameTests.prepare(h,PowerMastery.TRANSCENDENT)){
            var actor=fixture.player;var target=FormationGameTests.enemy(h);
            configure(actor,AutomationControls.DEFAULT.toggle("offense",false).toggle("bones",false).toggle("reposition",false));
            var stance=cast(h,fixture);for(int i=0;i<14;i++)stance.tick();
            h.assertTrue(stance.firingNodes()==0&&stance.autonomousVolleys()==0&&target.getHealth()==target.getMaxHealth(),"Defense-only settings do not preemptively attack");
            var arrow=new Arrow(EntityType.ARROW,h.getLevel());arrow.setOwner(target);arrow.setNoGravity(true);
            arrow.setPos(actor.getEyePosition().add(0,0,2));arrow.setDeltaMovement(0,0,-1);h.getLevel().addFreshEntity(arrow);
            stance.tick();stance.tick();
            h.assertTrue(arrow.isRemoved()&&stance.interceptions()==1&&stance.firingNodes()>0&&target.getHealth()<target.getMaxHealth(),
                    "A real hostile projectile activates a resource-paid counter at its actual attacker");
            configure(actor,AutomationControls.DEFAULT.toggle("offense",false).toggle("defense",false).toggle("counters",false));
            stance.tick();stance.tick();h.assertTrue(stance.nodeCount()==0&&stance.firingNodes()==0,"Disabling every supported action immediately retracts the autonomous allocation");
            PowerCombat.clear(actor);h.assertTrue(stance.isRemoved(),"Lifecycle cleanup removes all pending counters");target.discard();
        }
        h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_absolutejudgmentgametests_06c6123197ac")
    public static void nearbyPartyAllyProtectionSpendsTheOwnersNativeMana(GameTestHelper h){
        try(var fixture=FormationGameTests.prepare(h,PowerMastery.TRANSCENDENT);var ally=TestHunters.awakened(h)){
            var actor=fixture.player;fixture.state().party="absolute_party";ally.state().party="absolute_party";
            ally.player.setPos(actor.position().add(2,0,0));ally.player.setNoGravity(true);h.getLevel().addNewPlayer(ally.player);
            for(int i=0;i<61;i++)ally.player.tick(); // Expire actual vanilla join grace before testing a hostile hit.
            var target=FormationGameTests.enemy(h);target.setPos(ally.player.position().add(0,0,2));
            configure(actor,AutomationControls.DEFAULT.toggle("offense",false).toggle("reposition",false));var stance=cast(h,fixture);
            for(int i=0;i<14;i++)stance.tick();double mana=HunterMana.current(actor),allyMana=HunterMana.current(ally.player);float health=ally.player.getHealth();
            ally.player.invulnerableTime=0;ally.player.hurt(ally.player.damageSources().mobAttack(target),4);
            h.assertTrue(ally.player.getHealth()==health&&stance.interceptions()==1&&HunterMana.current(actor)<mana&&HunterMana.current(ally.player)==allyMana,
                    "A nearby party ally is protected by the real owner's paid guard, without a second inventory, mana pool or identity; health="+health+"->"+ally.player.getHealth()+", reactions="+stance.interceptions()+", ownerMP="+mana+"->"+HunterMana.current(actor)+", allyMP="+allyMana+"->"+HunterMana.current(ally.player)+", allied="+PowerTargets.ally(actor,ally.player)+", targetValid="+com.huntersandgates.integration.NativeHunterAccess.isValidTarget(actor,target));
            configure(actor,AutomationControls.DEFAULT.toggle("offense",false).toggle("allies",false));
            ally.player.invulnerableTime=0;ally.player.hurt(ally.player.damageSources().mobAttack(target),4);
            h.assertTrue(ally.player.getHealth()<health,"Disabling ally protection takes effect on the next incoming attack");PowerCombat.clear(actor);target.discard();
        }
        h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_absolutejudgmentgametests_f5f29562ea2f")
    public static void realCriticalAttackTriggersOnePaidSafeEmergencyEscape(GameTestHelper h){
        var fixture=FormationGameTests.prepare(h,PowerMastery.TRANSCENDENT);var actor=fixture.player;var enemy=FormationGameTests.enemy(h);
        enemy.setPos(actor.position().add(0,0,2));configure(actor,AutomationControls.DEFAULT.toggle("offense",false).toggle("counters",false));
        var stance=cast(h,fixture);for(int i=0;i<14;i++)stance.tick();
        var before=actor.position();double mana=HunterMana.current(actor);actor.setHealth(2);actor.invulnerableTime=0;
        actor.hurt(actor.damageSources().mobAttack(enemy),10);
        h.assertTrue(actor.isAlive()&&actor.getHealth()==2&&actor.position().distanceToSqr(before)>4&&stance.evasions()==1
                        &&HunterMana.current(actor)==mana-HunterMana.cost(actor,AbilityCost.NOMINAL),
                "A genuinely critical hostile attack triggers one loaded safe escape at a real native resource cost");
        h.runAfterDelay(25,()->{try(fixture){
            configure(actor,AutomationControls.DEFAULT.toggle("offense",false).toggle("defense",false));
            enemy.setPos(actor.position().add(0,0,2));actor.setHealth(actor.getMaxHealth());actor.invulnerableTime=0;
            float health=actor.getHealth();actor.hurt(actor.damageSources().mobAttack(enemy),4);
            h.assertTrue(actor.getHealth()<health&&stance.evasions()==1,"Disabling defense cannot leave an invisible invulnerable stance after an escape");
            PowerCombat.clear(actor);enemy.discard();h.succeed();
        }});
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_absolutejudgmentgametests_d0554cdb4ca7")
    public static void nativeHunterUpkeepUsesExistingFatigueAndExactCanonicalLease(GameTestHelper h){
        if(!net.neoforged.fml.ModList.get().isLoaded("hunter_society")){h.succeed();return;}
        try(var fixture=new ManagedFamilyFixture(h,PowerFamily.SANS)){
            fixture.qualifyMonarch(PowerCatalog.get().abilities().get(ID));fixture.reset();
            var actor=fixture.hunter;configure(actor,AutomationControls.DEFAULT.limits(16,4,0));
            h.assertTrue(PowerProgression.get(actor).orElseThrow().families().get("sans").earned()==PowerMastery.TRANSCENDENT,
                    "The explicit mechanics fixture restores research to the actual earned Judgment group before its first cast");
            h.assertTrue(PowerEngine.castNpc(actor,PowerCatalog.get().abilities().get(ID)),
                    "The native policy-admitted Transcendent Hunter activates its own stance; "+fixture.diagnostic(ID)
                            +" formation_rejection="+PowerFormationEntity.lastRejection(actor));
            var stance=FormationGameTests.only(h,actor);int fatigue=fixture.fatigue();for(int i=0;i<16;i++)stance.tick();
            h.assertTrue(stance.autonomousVolleys()==1&&fixture.fatigue()>fatigue&&stance.nodeCount()<=4,
                    "Autonomous followups consume the same native fatigue owner and obey per-character construct limits");
            PowerCombat.clear(actor);stance.tick();h.assertTrue(stance.isRemoved(),"Invalidating the native session immediately ends its controller");
        }
        h.succeed();
    }
}
