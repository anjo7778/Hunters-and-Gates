package com.huntersandgates.test;

import com.huntersandgates.families.spirit_arsenal.PowerArmamentEntity;
import com.huntersandgates.platform.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.test.extensions.*;
import java.util.*;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;
import net.solocraft.util.CooldownManager;

/** Actual prerequisite casts with native payment; no test provider injection. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class FamilyPrerequisiteGameTests {
    private static final String ACTION="arsenal_recall",PREPARE="arsenal_citadel";
    @GameTest(template="empty",batch="class_job_familyprerequisitegametests_93a6eb5416be") public static void plansAreCanonicalSameFamilyNonRecursiveAndBounded(GameTestHelper h){
        var parent=PowerCatalog.get().abilities().get(ACTION);
        var valid=List.of(new FamilyGameTestProbe.Prerequisite(PREPARE,50));
        h.assertTrue(FamilyGameTestProbes.validatePrerequisites(parent,valid).equals(valid),"Declared native prerequisites are preserved");
        reject(h,()->FamilyGameTestProbes.validatePrerequisites(parent,List.of(new FamilyGameTestProbe.Prerequisite("missing_ability",1))));
        reject(h,()->FamilyGameTestProbes.validatePrerequisites(parent,List.of(new FamilyGameTestProbe.Prerequisite("gaster_blaster",1))));
        reject(h,()->FamilyGameTestProbes.validatePrerequisites(parent,List.of(new FamilyGameTestProbe.Prerequisite(ACTION,1))));
        reject(h,()->FamilyGameTestProbes.validatePrerequisites(PowerCatalog.get().abilities().get("shortcut"),List.of(new FamilyGameTestProbe.Prerequisite("sans_authority",1))));
        reject(h,()->FamilyGameTestProbes.validatePrerequisites(parent,Collections.nCopies(4,new FamilyGameTestProbe.Prerequisite(PREPARE,1))));
        reject(h,()->FamilyGameTestProbes.validatePrerequisites(parent,Collections.nCopies(2,new FamilyGameTestProbe.Prerequisite(PREPARE,700))));
        reject(h,()->new FamilyGameTestProbe.Prerequisite(PREPARE,-1));h.succeed();
    }
    private static void reject(GameTestHelper h,Runnable task){try{task.run();}catch(IllegalArgumentException expected){return;}h.assertTrue(false,"Invalid prerequisite plan must fail closed");}

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=260,batch="class_job_familyprerequisitegametests_44baf580629a")
    public static void realPaidPreparationSurvivesUntilDependentNativeRecall(GameTestHelper h){
        var fixture=prepare(h);var actor=fixture.player;var target=FormationGameTests.enemy(h);
        var parent=PowerCatalog.get().abilities().get(ACTION);
        var context=new FamilyGameTestProbe.Context(h,actor,target,parent,false);
        double mana=HunterMana.current(actor);
        int preparationCost=HunterMana.cost(actor,PowerAbilities.byId(PREPARE).cost());
        int actionCost=HunterMana.cost(actor,PowerAbilities.byId(ACTION).cost());
        Runnable cleanup=()->{PowerCombat.clear(actor);target.discard();fixture.close();};
        FamilyPrerequisiteRunner.run(context,List.of(new FamilyGameTestProbe.Prerequisite(PREPARE,50)),ability->true,()->{
            var owned=h.getLevel().getEntitiesOfClass(PowerArmamentEntity.class,actor.getBoundingBox().inflate(64),e->e.ownedBy(actor));
            h.assertTrue(owned.size()==1&&owned.getFirst().sourceAbility().equals(PREPARE),"Real preparation leaves one canonical owned allocation");
            var allocation=owned.getFirst();var id=allocation.getUUID();
            h.assertTrue(HunterMana.current(actor)==mana-preparationCost,"Preparation paid once without a hidden refill");
            FamilyPrerequisiteRunner.castPaid(context,parent);
            h.assertTrue(allocation.getUUID().equals(id)&&!allocation.isRemoved()&&allocation.recalls()==1,"Dependent action reuses the actual paid allocation");
            h.assertTrue(HunterMana.current(actor)==mana-preparationCost-actionCost,"Only the two real native payments were made");
            cleanup.run();h.succeed();
        },cleanup);
    }

    @GameTest(template="formation_arena",setupTicks=4,batch="class_job_familyprerequisitegametests_979888996170")
    public static void dependentActionWithoutAnOwnedPrerequisiteDoesNotPay(GameTestHelper h){
        try(var fixture=prepare(h)){
            var actor=fixture.player;double mana=HunterMana.current(actor);
            HunterAbilityRegistry.cast(actor,PowerAbilities.byId(ACTION).name());
            h.assertTrue(HunterMana.current(actor)==mana&&!AbilityCooldowns.isOnCooldown(actor,"huntersgates",ACTION),"No allocation means no successful action or payment");
            h.assertTrue(h.getLevel().getEntitiesOfClass(PowerArmamentEntity.class,actor.getBoundingBox().inflate(64),e->e.ownedBy(actor)).isEmpty(),"Denied recall cannot manufacture its prerequisite");
            PowerCombat.clear(actor);
        }h.succeed();
    }
    private static TestHunters prepare(GameTestHelper h){
        var fixture=FormationGameTests.prepare(h,PowerMastery.BEGINNER);var actor=fixture.player;
        fixture.qualifyJob(h,com.huntersandgates.monarch.MonarchTechniques.CREATION_MANIFESTATION);
        h.assertTrue(!actor.hasData(PowerProfiles.FAMILY)
                        &&com.huntersandgates.classes.HunterAdvancements.definition(actor).filter(job->job.id().equals("creation")).isPresent(),
                "Arsenal prerequisites require the actual earned Creation job and native claim");
        // Explicit synthetic research for this mechanics fixture follows native
        // job qualification. It is never a job grant or progression playthrough.
        var portfolio=PowerProgression.get(actor).orElseThrow();var progress=portfolio.families().get("spirit_arsenal");
        PowerProgression.updatePlayer(actor,portfolio.revision(),portfolio.progress("spirit_arsenal",progress.preserveLegacy(PowerMastery.TRANSCENDENT,progress.legacyAbilities())));
        PowerProfiles.ensureAwakening(actor);fixture.state().MP=HunterMana.maximum(actor);
        CooldownManager.set(actor,"mana_refresh",12000);
        AbilityCooldowns.clear(actor,"huntersgates",PREPARE);AbilityCooldowns.clear(actor,"huntersgates",ACTION);return fixture;
    }
}
