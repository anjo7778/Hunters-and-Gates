package com.huntersandgates.test;

import com.huntersandgates.families.sans.SansGasterController;
import com.huntersandgates.families.sans.gametest.SansQualificationFixture;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.extensions.FamilyDamageObservations;
import com.huntersandgates.platform.extensions.FamilyExecution;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.progression.PowerProgression;
import java.util.ArrayList;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;
import net.solocraft.api.hunter.HunterClassRegistry;
import net.solocraft.api.skill.HunterAbilityRegistry;
import net.solocraft.util.CooldownManager;

/** Prepared player-first native evidence controls using an actual original
 * paid source. Legacy fixture setup never earns redesigned trial certificates. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class RangedPaidEvidenceGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=120,batch="alpha2_ranged_paidevidencerequiresoneactualnativedamagesequence")
    public static void paidEvidenceRequiresOneActualNativeDamageSequence(GameTestHelper h){run(h,false);}
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=120,batch="alpha2_ranged_reentrantdamagecannotbecometheouterpaidsourceoutcome")
    public static void reentrantDamageCannotBecomeTheOuterPaidSourceOutcome(GameTestHelper h){run(h,true);}

    private static void run(GameTestHelper h,boolean nested){
        var f=TestHunters.unawakened(h);f.observeNativePresences();var actor=f.player;
        actor.setGameMode(GameType.SURVIVAL);GameType.SURVIVAL.updatePlayerAbilities(actor.getAbilities());actor.onUpdateAbilities();
        h.assertTrue(HunterClassRegistry.assign(actor,HunterClassRegistry.FIGHTER),"Actual native player awakening fixture");
        f.qualifyJobIdentity(h,"judgment");
        var portfolio=PowerProgression.get(actor).orElseThrow();var old=portfolio.families().get("sans");
        var next=portfolio.progress("sans",old.preserveLegacy(PowerMastery.TRANSCENDENT,old.legacyAbilities()));
        if(!next.equals(portfolio))h.assertTrue(PowerProgression.updatePlayer(actor,portfolio.revision(),next),"Controlled original legacy mastery");
        f.state().Level=100;f.state().prevLevel=100;f.state().Intelligence=100;SansQualificationFixture.newTranscendent(actor);
        var pos=h.absolutePos(new BlockPos(8,2,8));actor.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
        actor.setYRot(0);actor.setXRot(0);actor.setNoGravity(true);
        for(int i=0;i<61;i++)actor.tick();
        PowerProfiles.ensureAwakening(actor);f.state().Mana=HunterMana.maximum(actor);f.state().MP=f.state().Mana;
        CooldownManager.set(actor,"mana_refresh",12000);AbilityCooldowns.clear(actor,"huntersgates","sans_gaster_constellation");
        var target=FormationGameTests.enemy(h);float health=target.getHealth();
        var facts=new ArrayList<FamilyExecution.PaidDamage>();
        var subscription=FamilyDamageObservations.open(actor,()->true,t->t==target,facts::add).orElseThrow();
        boolean[] closed={false},seenNested={false};SansGasterController[] source={null};
        Object[] hook={null};
        Runnable cleanup=()->{
            if(closed[0])return;closed[0]=true;
            if(hook[0]!=null)NeoForge.EVENT_BUS.unregister(hook[0]);subscription.close();
            try{PowerCombat.clear(actor);target.discard();}finally{f.close();}
        };
        h.testInfo.addListener(new GameTestListener(){
            @Override public void testStructureLoaded(GameTestInfo test){}
            @Override public void testPassed(GameTestInfo test,GameTestRunner runner){cleanup.run();}
            @Override public void testFailed(GameTestInfo test,GameTestRunner runner){cleanup.run();}
            @Override public void testAddedForRerun(GameTestInfo oldTest,GameTestInfo newTest,GameTestRunner runner){cleanup.run();}
        });
        if(nested){
            Consumer<LivingIncomingDamageEvent> listener=event->{
                if(seenNested[0]||event.getEntity()!=target||event.getSource().getEntity()!=actor)return;
                seenNested[0]=true;target.invulnerableTime=0;
                h.assertTrue(NativeHunterAccess.hurt(actor,target,1),"A real nested native hurt enters the same physical target");
                h.runAfterDelay(1,()->{
                    try{
                        h.assertTrue(target.getHealth()<health&&facts.isEmpty()&&source[0].fundedActive()&&source[0].leaseValid(),
                                "Real damage happened with the paid source still active, but no outer fact includes the nested sequence");
                        cleanup.run();h.succeed();
                    }catch(RuntimeException|Error failure){cleanup.run();throw failure;}
                });
            };
            hook[0]=listener;NeoForge.EVENT_BUS.addListener(LivingIncomingDamageEvent.class,listener);
        }
        try{
            double before=HunterMana.current(actor);
            h.assertTrue(HunterAbilityRegistry.cast(actor,com.huntersandgates.platform.PowerCatalog.get().abilities().get("sans_gaster_constellation").name()),
                    "Original native registry creates its genuinely paid source");
            var sources=h.getLevel().getEntitiesOfClass(SansGasterController.class,actor.getBoundingBox().inflate(12),s->s.ownedBy(actor));
            h.assertTrue(sources.size()==1&&HunterMana.current(actor)<before,"Exactly one source with an actual native entry debit");
            source[0]=sources.getFirst();
            h.assertTrue(source[0].volley(actor),"One explicit paid original volley is admitted");
            if(!nested)h.runAfterDelay(48,()->{
                try{
                    double total=facts.stream().mapToDouble(FamilyExecution.PaidDamage::actualHealthAndAbsorptionLost).sum();
                    h.assertTrue(!facts.isEmpty()&&total>0&&total<=health-target.getHealth()+.001
                                    &&facts.stream().allMatch(fact->fact.actor()==actor&&fact.originalTarget()==target&&fact.entryManaPaid()>0&&fact.nativeInvocation()!=null)
                                    &&facts.stream().map(FamilyExecution.PaidDamage::event).distinct().count()==facts.size(),
                            "Only actual immutable native sequence amounts produce distinct opaque facts from the real paid source");
                    cleanup.run();h.succeed();
                }catch(RuntimeException|Error failure){cleanup.run();throw failure;}
            });
        }catch(RuntimeException|Error failure){cleanup.run();throw failure;}
    }
}
