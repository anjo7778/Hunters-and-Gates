package com.huntersandgates.test.extensions;

import com.huntersandgates.families.spirit_arsenal.PowerArmamentEntity;
import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.extensions.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.test.FamilyTestFixture;
import java.util.*;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.util.CooldownManager;

/** Local probe instances observe real existing Arsenal casts; discovery and the catalogue remain untouched. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class FamilyPreparationHookGameTests {
    private static final String PREPARE="arsenal_citadel",ACTION="arsenal_recall";

    @GameTest(template="empty",setupTicks=4,timeoutTicks=20,batch="class_job_familypreparationhookgametests_886d11926262")
    public static void reviewedMovementMetadataIsScopedWithoutGrantingRuntimeNpcIntent(GameTestHelper h){
        var movement=new FamilyModule.Handler(){
            public Set<String> parameters(){return Set.of();}
            public boolean nativeMovement(){return true;}
            public void validate(PowerCatalog.Step step){}
            public boolean execute(FamilyExecution execution){throw new AssertionError("Metadata query must never execute a power");}
        };
        var stationary=new FamilyModule.Handler(){
            public Set<String> parameters(){return Set.of();}
            public void validate(PowerCatalog.Step step){}
            public boolean execute(FamilyExecution execution){throw new AssertionError("Metadata query must never execute a power");}
        };
        var module=new FamilyModule(){
            public String familyId(){return "gravity";}
            public void register(Registrar registrar){registrar.handler("movement",movement);registrar.handler("stationary",stationary);}
        };
        var registry=FamilyModuleRegistry.create(List.of(module));
        var step=new PowerCatalog.Step(PowerCatalog.Operator.EXTENSION,Map.of("handler",new com.google.gson.JsonPrimitive("gravity:movement")));
        h.assertTrue(registry.nativeMovement("gravity",step),"The reviewed family handler advertises its fixture movement need");
        h.assertTrue(!registry.nativeMovement("gravity",new PowerCatalog.Step(PowerCatalog.Operator.EXTENSION,Map.of("handler",new com.google.gson.JsonPrimitive("gravity:stationary"))))
                &&!registry.nativeMovement("fire",step)&&!registry.nativeMovement("gravity",null)
                &&!registry.nativeMovement("gravity",new PowerCatalog.Step(PowerCatalog.Operator.EXTENSION,Map.of("handler",new com.google.gson.JsonPrimitive("gravity:missing"))))
                &&!registry.nativeMovement("gravity",new PowerCatalog.Step(PowerCatalog.Operator.BUFF,step.parameters())),
                "Default, foreign, missing, null and non-extension metadata remain denied");
        h.assertTrue(!movement.npcMayMove(null,step)&&!movement.npcUseful(null,step),"Fixture metadata does not grant native intent or action admission");
        h.succeed();
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=260,batch="class_job_familypreparationhookgametests_1ca35efeaecf")
    public static void setupRunsOnceBeforePaidPrerequisiteAndSurvivesReadinessRetries(GameTestHelper h){
        var fixture=prepare(h);var actor=fixture.player;var target=FamilyTestFixture.enemy(h);
        var parent=PowerCatalog.get().abilities().get(ACTION);
        var context=new FamilyGameTestProbe.Context(h,actor,target,parent,false);
        double initial=HunterMana.current(actor);int prepareCost=HunterMana.cost(actor,PowerAbilities.byId(PREPARE).cost());
        int actionCost=HunterMana.cost(actor,PowerAbilities.byId(ACTION).cost());
        int[] setups={0},castSetups={0},readyChecks={0},actionChecks={0};var order=new ArrayList<String>();
        Runnable cleanup=cleanup(fixture,target);
        var probe=new FamilyGameTestProbe(){
            @Override public String familyId(){return "spirit_arsenal";}
            @Override public boolean supports(PowerCatalog.Ability ability){return ability==parent;}
            @Override public List<Prerequisite> prerequisites(PowerCatalog.Ability ability){return List.of(new Prerequisite(PREPARE,50));}
            @Override public void beforePreparation(Context c){
                setups[0]++;order.add("setup");target.setPos(actor.position().add(0,0,6));
                h.assertTrue(HunterMana.current(actor)==initial&&!AbilityCooldowns.isOnCooldown(actor,"huntersgates",PREPARE)
                        &&owned(c).isEmpty(),"Setup precedes native payment and creates no allocation");
            }
            @Override public void beforeCast(Context c){
                castSetups[0]++;order.add("paid preparation");
                h.assertTrue(setups[0]==1&&owned(c).size()==1&&HunterMana.current(actor)==initial-prepareCost
                        &&target.distanceToSqr(actor)>16,"Real paid preparation finishes while the target remains outside child contact range");
                target.setPos(actor.position().add(0,0,2.2));order.add("placement");
            }
            @Override public Object capture(Context c){
                order.add("capture");var allocations=owned(c);
                h.assertTrue(setups[0]==1&&castSetups[0]==1&&readyChecks[0]>=3&&actionChecks[0]>=3&&allocations.size()==1
                        &&target.distanceToSqr(actor)<9&&HunterMana.current(actor)==initial-prepareCost,
                        "Observation-only capture follows paid preparation and one final placement despite both readiness retry phases");
                return allocations.getFirst().getUUID();
            }
            @Override public void verify(Context c,Object before){
                var allocations=owned(c);
                h.assertTrue(order.equals(List.of("setup","paid preparation","placement","capture","paid action"))&&allocations.size()==1
                        &&allocations.getFirst().getUUID().equals(before)&&allocations.getFirst().recalls()==1,
                        "Dependent native action retains the exact prepared allocation and setup/capture order");
                h.assertTrue(HunterMana.current(actor)==initial-prepareCost-actionCost,"Only the two actual native casts spend mana");
            }
        };
        FamilyPrerequisiteRunner.run(context,probe.prerequisites(parent),ability->{
            h.assertTrue(setups[0]==1,"Readiness checks never precede setup or repeat it");
            if(ability.id().equals(PREPARE))return readyChecks[0]++>=2;
            h.assertTrue(castSetups[0]==0&&target.distanceToSqr(actor)>16,"Target stays outside child contact range through all dependent readiness checks");
            return actionChecks[0]++>=2;
        },()->{
            probe.beforeCast(context);var before=probe.capture(context);FamilyPrerequisiteRunner.castPaid(context,parent);order.add("paid action");probe.verify(context,before);
            cleanup.run();h.succeed();
        },cleanup,()->probe.beforePreparation(context));
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_familypreparationhookgametests_a7a86b67e855")
    public static void noPrerequisiteSetupAlsoRunsOnceAcrossFinalReadinessRetries(GameTestHelper h){
        var fixture=prepare(h);var actor=fixture.player;var target=FamilyTestFixture.enemy(h);
        var ability=PowerCatalog.get().abilities().get(PREPARE);
        var context=new FamilyGameTestProbe.Context(h,actor,target,ability,false);
        double initial=HunterMana.current(actor);int cost=HunterMana.cost(actor,PowerAbilities.byId(PREPARE).cost());
        int[] setups={0},castSetups={0},checks={0};Runnable cleanup=cleanup(fixture,target);
        FamilyPrerequisiteRunner.run(context,List.of(),candidate->{
            h.assertTrue(setups[0]==1&&castSetups[0]==0&&HunterMana.current(actor)==initial,"Unpaid final retries retain setup and do not run beforeCast early");
            return checks[0]++>=2;
        },()->{
            h.assertTrue(setups[0]==1,"Independent setup precedes final controlled cast setup");castSetups[0]++;
            FamilyPrerequisiteRunner.castPaid(context,ability);
            h.assertTrue(setups[0]==1&&castSetups[0]==1&&owned(context).size()==1&&HunterMana.current(actor)==initial-cost,
                    "An empty plan has one preparation/cast setup and one real native action payment");
            cleanup.run();h.succeed();
        },cleanup,()->setups[0]++);
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=40,batch="class_job_familypreparationhookgametests_a3f62ed93210")
    public static void failedSetupCleansUpBeforeAnyNativePayment(GameTestHelper h){
        var fixture=prepare(h);var actor=fixture.player;var target=FamilyTestFixture.enemy(h);
        var context=new FamilyGameTestProbe.Context(h,actor,target,PowerCatalog.get().abilities().get(ACTION),false);
        double initial=HunterMana.current(actor);int[] cleanups={0};boolean rejected=false;
        Runnable finish=cleanup(fixture,target);
        try{
            try{
                FamilyPrerequisiteRunner.run(context,List.of(new FamilyGameTestProbe.Prerequisite(PREPARE,1)),candidate->true,
                        ()->{throw new AssertionError("Failed setup cannot reach the dependent action");},()->cleanups[0]++,
                        ()->{throw new IllegalStateException("Expected fixture setup failure");});
            }catch(IllegalStateException expected){rejected=true;}
            h.assertTrue(rejected&&cleanups[0]==1&&HunterMana.current(actor)==initial&&owned(context).isEmpty()
                    &&!AbilityCooldowns.isOnCooldown(actor,"huntersgates",PREPARE),"Setup failure runs cleanup once and never manufactures or pays preparation");
        }finally{finish.run();}
        h.succeed();
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100,batch="class_job_familypreparationhookgametests_509deb2ecbad")
    public static void failedControlledCastSetupCleansPaidStateWithoutRefundOrAction(GameTestHelper h){
        var fixture=prepare(h);var actor=fixture.player;var target=FamilyTestFixture.enemy(h);
        var context=new FamilyGameTestProbe.Context(h,actor,target,PowerCatalog.get().abilities().get(ACTION),false);
        double initial=HunterMana.current(actor);int cost=HunterMana.cost(actor,PowerAbilities.byId(PREPARE).cost());
        Runnable finish=cleanup(fixture,target);
        // Complete a real native preparation/wait before exercising a synchronous
        // controlled cast setup failure; no clock, cooldown or allocation is fabricated.
        FamilyPrerequisiteRunner.castPaid(context,PowerCatalog.get().abilities().get(PREPARE));
        h.runAfterDelay(50,()->{
            try{
                h.assertTrue(owned(context).size()==1&&HunterMana.current(actor)==initial-cost,"A real paid allocation is present before the failing cast setup");
                int[] castSetups={0},cleanups={0};boolean rejected=false;
                try{
                    FamilyPrerequisiteRunner.run(context,List.of(),candidate->true,
                            ()->{castSetups[0]++;throw new IllegalStateException("Expected controlled cast setup failure");},
                            ()->{cleanups[0]++;PowerCombat.clear(actor);},()->{});
                }catch(IllegalStateException expected){rejected=true;}
                h.assertTrue(rejected&&castSetups[0]==1&&cleanups[0]==1&&owned(context).isEmpty()
                        &&HunterMana.current(actor)==initial-cost&&AbilityCooldowns.isOnCooldown(actor,"huntersgates",PREPARE)
                        &&!AbilityCooldowns.isOnCooldown(actor,"huntersgates",ACTION),
                        "Controlled cast setup failure cleans once without refund, fabricated action or deadline reset");
            }finally{finish.run();}
            h.succeed();
        });
    }

    private static List<PowerArmamentEntity> owned(FamilyGameTestProbe.Context c){return c.helper().getLevel().getEntitiesOfClass(
            PowerArmamentEntity.class,c.actor().getBoundingBox().inflate(64),entity->entity.ownedBy(c.actor()));}
    private static Runnable cleanup(FamilyTestFixture fixture,net.minecraft.world.entity.LivingEntity target){
        boolean[] closed={false};return ()->{if(!closed[0]){closed[0]=true;PowerCombat.clear(fixture.player);target.discard();fixture.close();}};
    }
    private static FamilyTestFixture prepare(GameTestHelper h){
        var fixture=FamilyTestFixture.formationArena(h,PowerMastery.BEGINNER);var actor=fixture.player;
        fixture.qualifyNativeJob(h,com.huntersandgates.monarch.MonarchTechniques.CREATION_MANIFESTATION);
        h.assertTrue(!actor.hasData(PowerProfiles.FAMILY)
                        &&com.huntersandgates.classes.HunterAdvancements.definition(actor).filter(job->job.id().equals("creation")).isPresent(),
                "Preparation hook fixture owns its guarded native Creation job and claim");
        // This explicitly seeded research tests original paid mechanics only.
        var portfolio=PowerProgression.get(actor).orElseThrow();var old=portfolio.families().get("spirit_arsenal");
        h.assertTrue(PowerProgression.updatePlayer(actor,portfolio.revision(),portfolio.progress("spirit_arsenal",old.preserveLegacy(PowerMastery.TRANSCENDENT,old.legacyAbilities()))),"Independent fixture admits existing Arsenal skills");
        PowerProfiles.ensureAwakening(actor);fixture.state().MP=HunterMana.maximum(actor);
        CooldownManager.set(actor,"mana_refresh",12000);AbilityCooldowns.clear(actor,"huntersgates",PREPARE);AbilityCooldowns.clear(actor,"huntersgates",ACTION);
        return fixture;
    }
}
