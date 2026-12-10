package com.huntersandgates.families.spirit_arsenal.gametest;

import com.huntersandgates.families.spirit_arsenal.PowerArmamentEntity;

import com.huntersandgates.test.FamilyTestFixture;

import com.huntersandgates.entity.*;
import com.huntersandgates.platform.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Arrow;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class ArmamentGameTests {
    private static FamilyTestFixture prepare(GameTestHelper h){
        var f=FamilyTestFixture.formationArena(h,PowerMastery.BEGINNER);
        f.qualifyNativeJob(h,com.huntersandgates.monarch.MonarchTechniques.CREATION_MANIFESTATION);
        var portfolio=PowerProgression.get(f.player).orElseThrow();var prior=portfolio.families().get("spirit_arsenal");
        var next=portfolio.progress("spirit_arsenal",prior.preserveLegacy(PowerMastery.TRANSCENDENT,prior.legacyAbilities()));
        if(!next.equals(portfolio)&&!PowerProgression.updatePlayer(f.player,portfolio.revision(),next))throw new AssertionError("Cannot prepare existing family mastery");
        PowerProfiles.ensureAwakening(f.player);f.state().MP=HunterMana.maximum(f.player);net.solocraft.util.CooldownManager.set(f.player,"mana_refresh",12000);return f;
    }
    private static PowerArmamentEntity cast(GameTestHelper h,FamilyTestFixture f,String id){
        HunterAbilityRegistry.cast(f.player,PowerAbilities.byId(id).name());
        var found=h.getLevel().getEntitiesOfClass(PowerArmamentEntity.class,f.player.getBoundingBox().inflate(64),e->e.ownedBy(f.player)&&e.sourceAbility().equals(id));
        h.assertTrue(found.size()==1,"A paid native cast creates exactly one weapon allocation: "+id);return found.getFirst();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_armamentgametests_805ba5ea749a")
    public static void thirtyTwoRealWeaponTrajectoriesShareOneControllerAndExposureBudget(GameTestHelper h){
        try(var f=prepare(h);var ally=FamilyTestFixture.awakened(h)){
            var actor=f.player;var target=FamilyTestFixture.enemy(h);f.state().party="arsenal_ally";ally.state().party="arsenal_ally";
            h.getLevel().addNewPlayer(ally.player);ally.player.setPos(target.position().add(0,0,-1));float health=ally.player.getHealth();
            double before=HunterMana.current(actor);var formation=cast(h,f,"arsenal_thousandfold_phalanx");
            h.assertTrue(formation.nodeCount()==32&&PowerCombat.activeConstructs(actor)==1&&HunterMana.current(actor)<before,"Thirty-two separately positioned blades share one native payment and server entity");
            for(int i=0;i<55&&!formation.isRemoved();i++)formation.tick();
            h.assertTrue(formation.hits()==1&&target.getHealth()<target.getMaxHealth()&&ally.player.getHealth()==health,"Real paths cause one shared exposure while preserving native allies");
            h.assertTrue(!formation.save(new net.minecraft.nbt.CompoundTag()),"Projections cannot become persistent world entities or inventory items");
            PowerCombat.clear(actor);h.assertTrue(formation.isRemoved(),"The character's existing cleanup removes the whole allocation");target.discard();
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_armamentgametests_6c4b93fd0d9a")
    public static void aRealInterceptConsumesOneGuardWithoutConjuringAFreeReplacement(GameTestHelper h){
        try(var f=prepare(h)){
            var actor=f.player;var target=FamilyTestFixture.enemy(h);var formation=cast(h,f,"arsenal_blade_guard");for(int i=0;i<12;i++)formation.tick();
            var arrow=new Arrow(EntityType.ARROW,h.getLevel());arrow.setOwner(target);arrow.setNoGravity(true);arrow.setPos(actor.getEyePosition().add(0,0,2));arrow.setDeltaMovement(0,0,-1);h.getLevel().addFreshEntity(arrow);
            formation.tick();formation.tick();
            h.assertTrue(arrow.isRemoved()&&formation.interceptions()==1&&formation.blades().stream().filter(b->b.role()==PowerArmamentEntity.SPENT).count()==1,
                    "An actual hostile projectile spends exactly one finite guard blade");
            for(int i=0;i<30;i++)formation.tick();
            h.assertTrue(formation.blades().stream().filter(b->b.role()==PowerArmamentEntity.SPENT).count()==1,"Waiting does not regenerate a spent guard for free");
            PowerCombat.clear(actor);target.discard();
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_armamentgametests_1502ded0711b")
    public static void recallReleasesRealPinsConservesBladesAndCannotRefundResources(GameTestHelper h){
        try(var f=prepare(h)){
            var actor=f.player;var target=FamilyTestFixture.enemy(h);var formation=cast(h,f,"arsenal_pinning_lances");
            for(int i=0;i<38;i++)formation.tick();
            h.assertTrue(target.getHealth()<target.getMaxHealth()&&PowerOperations.controlled(target,"root"),"A lance must actually hit before it can pin a native-valid hostile");
            double before=HunterMana.current(actor);HunterAbilityRegistry.cast(actor,PowerAbilities.byId("arsenal_recall").name());
            h.assertTrue(!PowerOperations.controlled(target,"root")&&formation.recalls()==1&&formation.nodeCount()==4&&HunterMana.current(actor)<before,
                    "Recall vacates binding and attack roles, preserves the original four-blade allocation and pays its native cost");
            for(int i=0;i<25;i++)formation.tick();
            h.assertTrue(formation.blades().stream().noneMatch(b->b.role()==PowerArmamentEntity.FLYING||b.role()==PowerArmamentEntity.PINNED),"Recalled projections do not silently relaunch offense");
            PowerCombat.clear(actor);target.discard();
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_armamentgametests_7e3658e58dc3")
    public static void dominionUsesFiniteAllocationPaidNativeUpkeepAndManualCeasefire(GameTestHelper h){
        try(var f=prepare(h)){
            var actor=f.player;var target=FamilyTestFixture.enemy(h);var p=PowerProgression.get(actor).orElseThrow();
            PowerPreferences.configure(actor,p.revision(),"spirit_arsenal",AutomationControls.DEFAULT.limits(16,4,25));
            var formation=cast(h,f,"arsenal_infinite_blade_dominion");double mana=HunterMana.current(actor);
            for(int i=0;i<34;i++)formation.tick();
            h.assertTrue(formation.nodeCount()==4&&formation.volleys()==1&&formation.hits()>0&&HunterMana.current(actor)==mana-HunterMana.cost(actor,AbilityCost.NOMINAL),
                    "A useful autonomous volley uses the saved four-blade maximum and the original native mana pool");
            HunterAbilityRegistry.cast(actor,PowerAbilities.byId("arsenal_recall").name());int volleys=formation.volleys();
            for(int i=0;i<60;i++)formation.tick();
            h.assertTrue(formation.recalls()==1&&formation.volleys()==volleys,"A manual recall ceases autonomous offense without creating replacements");
            PowerCombat.clear(actor);target.discard();
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_armamentgametests_e093e725444d")
    public static void defenseOnlyDominionAllocatesRealGuardsAndPaysOnlyForARealThreat(GameTestHelper h){
        try(var f=prepare(h)){
            var actor=f.player;var target=FamilyTestFixture.enemy(h);var p=PowerProgression.get(actor).orElseThrow();
            PowerPreferences.configure(actor,p.revision(),"spirit_arsenal",AutomationControls.DEFAULT.limits(16,4,25).toggle("offense",false).toggle("counters",false));
            var formation=cast(h,f,"arsenal_infinite_blade_dominion");double mana=HunterMana.current(actor);for(int i=0;i<20;i++)formation.tick();
            h.assertTrue(formation.volleys()==0&&formation.blades().stream().filter(b->b.role()==PowerArmamentEntity.GUARD).count()==4&&HunterMana.current(actor)==mana,"Defense-only allocation creates useful guards without idle upkeep or offensive flights");
            var arrow=new Arrow(EntityType.ARROW,h.getLevel());arrow.setOwner(target);arrow.setNoGravity(true);arrow.setPos(actor.getEyePosition().add(0,0,2));arrow.setDeltaMovement(0,0,-1);h.getLevel().addFreshEntity(arrow);formation.tick();formation.tick();
            h.assertTrue(arrow.isRemoved()&&formation.interceptions()==1&&HunterMana.current(actor)==mana-HunterMana.cost(actor,AbilityCost.NOMINAL)
                    &&formation.blades().stream().noneMatch(b->b.role()==PowerArmamentEntity.FLYING),"One eligible interception spends native upkeep and a finite guard; disabled counters stay disabled");
            PowerCombat.clear(actor);target.discard();
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100,batch="class_job_armamentgametests_10f615788cbf")
    public static void reservesDenyAutonomyAndUnavailableBladesDoNotChargeAnEmptyVolley(GameTestHelper h){
        try(var f=prepare(h)){
            var actor=f.player;var target=FamilyTestFixture.enemy(h);target.setPos(actor.position().add(0,0,23.5));var p=PowerProgression.get(actor).orElseThrow();
            PowerPreferences.configure(actor,p.revision(),"spirit_arsenal",AutomationControls.DEFAULT.limits(24,4,90));
            var formation=cast(h,f,"arsenal_infinite_blade_dominion");f.state().MP=HunterMana.maximum(actor)*.2;double low=HunterMana.current(actor);
            for(int i=0;i<18;i++)formation.tick();h.assertTrue(formation.volleys()==0&&HunterMana.current(actor)==low,"Native reserve prevents a free autonomous launch");
            p=PowerProgression.get(actor).orElseThrow();PowerPreferences.configure(actor,p.revision(),"spirit_arsenal",AutomationControls.DEFAULT.limits(24,4,25));f.state().MP=HunterMana.maximum(actor);
            for(int i=0;i<28;i++)formation.tick();double paid=HunterMana.current(actor);
            h.assertTrue(formation.volleys()==1&&paid==HunterMana.maximum(actor)-HunterMana.cost(actor,AbilityCost.NOMINAL),"The next useful window launches one paid volley");
            for(int i=0;i<30;i++)formation.tick();
            h.assertTrue(formation.volleys()==1&&HunterMana.current(actor)==paid,"A window with every offensive blade in flight or returning cannot charge an empty volley");
            PowerCombat.clear(actor);target.discard();
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=60,batch="class_job_armamentgametests_0d59b3b68889")
    public static void recallWithoutOwnedProjectionsCannotCreateBladesOrRefundMana(GameTestHelper h){
        try(var f=prepare(h)){
            double before=HunterMana.current(f.player);HunterAbilityRegistry.cast(f.player,PowerAbilities.byId("arsenal_recall").name());
            h.assertTrue(HunterMana.current(f.player)==before&&!AbilityCooldowns.isOnCooldown(f.player,"huntersgates","arsenal_recall")&&PowerCombat.activeConstructs(f.player)==0,
                    "A missing conserved allocation means no recall effect, resource payment, refund or cooldown");
        }h.succeed();
    }
}
