package com.huntersandgates.families.soul_manipulation.gametest;

import com.huntersandgates.families.mind_manipulation.CognitionLinks;
import com.huntersandgates.families.shrine.ShrineCuts;
import com.huntersandgates.families.soul_manipulation.SoulLinks;
import com.huntersandgates.platform.*;
import com.huntersandgates.platform.extensions.LeasedFamilyController;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.test.FamilyTestFixture;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Lane-owned actual techniques exercise the shared funding owner, never issue payment flags. */
@GameTestHolder("huntersgates")
public final class ConceptualFundingGameTests {
    private record Technique(String family,String ability,Class<? extends LeasedFamilyController> type) {}
    private static final List<Technique> TECHNIQUES=List.of(
            new Technique("shrine","shrine_crosscut_lanes",ShrineCuts.class),
            new Technique("mind_manipulation","mind_manipulation_conflicting_command",CognitionLinks.class),
            new Technique("soul_manipulation","soul_manipulation_soul_pin",SoulLinks.class));
    private ConceptualFundingGameTests() {}
    @GameTestGenerator public static Collection<TestFunction> fundedTechniques(){
        var tests=new ArrayList<TestFunction>();
        for(var technique:TECHNIQUES)for(int scenario=0;scenario<3;scenario++){
            int kind=scenario;
            tests.add(new TestFunction("soul_concept_funding","huntersgates:concept_funding_"+technique.family()+"_"+kind,
                    "huntersgates:formation_arena",100,4,true,helper->run(helper,technique,kind)));
        }
        return tests;
    }
    private static FamilyTestFixture prepare(GameTestHelper helper,Technique technique){
        var fixture=FamilyTestFixture.formationArena(helper,PowerMastery.BEGINNER);
        PowerProfiles.assignForTest(fixture.player,PowerFamily.fromId(technique.family()).orElseThrow());
        var portfolio=PowerProgression.get(fixture.player).orElseThrow();var progress=portfolio.families().get(technique.family());
        helper.assertTrue(PowerProgression.updatePlayer(fixture.player,portfolio.revision(),portfolio.progress(technique.family(),
                progress.preserveLegacy(PowerMastery.TRANSCENDENT,progress.legacyAbilities()))),"Independent funding fixture seeds only its permitted test stage");
        PowerProfiles.ensureAwakening(fixture.player);fixture.state().MP=HunterMana.maximum(fixture.player);return fixture;
    }
    private static void run(GameTestHelper helper,Technique technique,int kind){
        var fixture=prepare(helper,technique);var target=(Mob)FamilyTestFixture.enemy(helper);
        target.teleportTo(fixture.player.getX(),fixture.player.getY(),fixture.player.getZ()+2.2);
        if(technique.family().equals("mind_manipulation")){target.setNoAi(false);target.setTarget(fixture.player);}
        float health=target.getHealth();double mana=HunterMana.current(fixture.player);
        var ability=PowerAbilities.byId(technique.ability());
        LeasedFamilyController[] admitted={null};boolean[] pending={false};
        Consumer<EntityJoinLevelEvent> inspect=event->{
            if(technique.type().isInstance(event.getEntity())&&event.getEntity()instanceof LeasedFamilyController source&&source.ownedBy(fixture.player)){
                admitted[0]=source;source.tick();
                pending[0]=source.pendingFunding()&&!source.fundedActive()&&!source.leaseValid()&&!source.renderAdmitted()
                        &&source.controllerAge()==0&&PowerCombat.activeConstructs(fixture.player)==1
                        &&HunterMana.current(fixture.player)==mana&&target.getHealth()==health
                        &&!PowerOperations.controlled(target,"confuse")&&!PowerOperations.controlled(target,"interrupt")
                        &&!PowerOperations.controlled(target,"soul_lock");
                if(kind==1)helper.assertTrue(HunterMana.spend(fixture.player,(int)HunterMana.current(fixture.player))
                                &&HunterMana.current(fixture.player)<HunterMana.cost(fixture.player,ability.cost()),
                        "A real external native debit leaves insufficient cast reserves during dormant admission");
                if(kind==2)target.teleportTo(fixture.player.getX(),fixture.player.getY(),fixture.player.getZ()+24);
            }
        };
        try {
            NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class,inspect);
            try{HunterAbilityRegistry.cast(fixture.player,ability.name());}finally{NeoForge.EVENT_BUS.unregister(inspect);}
            helper.assertTrue(pending[0]&&admitted[0]!=null,"The actual technique admits one counted dormant body without prepayment gameplay or presentation");
            if(kind!=0){
                helper.assertTrue(admitted[0].isRemoved()&&!admitted[0].fundedActive()&&!admitted[0].renderAdmitted()
                                &&PowerCombat.activeConstructs(fixture.player)==0&&target.getHealth()==health
                                &&!AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates",technique.ability())
                                &&(kind==1?HunterMana.current(fixture.player)<HunterMana.cost(fixture.player,ability.cost()):HunterMana.current(fixture.player)==mana),
                        "Failed native funding or fresh target-plan veto retires only pending work without a free effect or opted-in cooldown");
                target.discard();fixture.close();helper.succeed();return;
            }
            helper.assertTrue(admitted[0].fundedActive()&&admitted[0].leaseValid()&&admitted[0].renderAdmitted()
                            &&HunterMana.current(fixture.player)==mana-HunterMana.cost(fixture.player,ability.cost())
                            &&AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates",technique.ability()),
                    "Only the exact successful native payment activates the real technique and its presentation");
            helper.runAfterDelay(12,()->{
                try {
                    var source=admitted[0];
                    boolean useful=source instanceof ShrineCuts cuts?cuts.confirmedHits()>0&&target.getHealth()<health
                            :source instanceof CognitionLinks cognition?cognition.confirmedControls()>0
                            :source instanceof SoulLinks souls&&souls.confirmedPins()==1;
                    helper.assertTrue(useful,"The paid scoped source performs its real family mechanic after native activation");
                }finally{target.discard();fixture.close();}
                helper.succeed();
            });
        }catch(RuntimeException|Error failure){target.discard();fixture.close();throw failure;}
    }
}
