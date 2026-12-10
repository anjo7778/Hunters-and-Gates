package com.huntersandgates.test;

import com.huntersandgates.families.sans.*;
import com.huntersandgates.families.sans.gametest.SansQualificationFixture;
import com.huntersandgates.platform.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class SansGasterSequenceGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100,batch="class_job_sansgastersequencegametests_8f5d84fcf914")
    public static void constellationRetainsQuotedTitanPriceChargeAndFiniteExposure(GameTestHelper h){
        var f=FormationGameTests.prepare(h,PowerMastery.TRANSCENDENT);var target=FormationGameTests.enemy(h);
        Runnable close=()->{PowerCombat.clear(f.player);target.discard();f.close();};
        try {
            f.state().Level=100;f.state().prevLevel=100;SansQualificationFixture.newTranscendent(f.player);PowerProfiles.ensureAwakening(f.player);
            f.state().Mana=HunterMana.maximum(f.player);f.state().MP=f.state().Mana;
            net.solocraft.util.CooldownManager.set(f.player,"mana_refresh",12000);
            target.getAttribute(Attributes.ARMOR).setBaseValue(0);target.getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(0);
            h.assertTrue(SansBlasterProfiles.preferred(f.player,SansBlasterProfiles.Profile.TITAN),"Actual earned Titan preference admitted");
            double before=HunterMana.current(f.player);
            HunterAbilityRegistry.cast(f.player,PowerCatalog.get().abilities().get("sans_gaster_constellation").name());
            h.assertTrue(before-HunterMana.current(f.player)==Math.ceil(HunterMana.maximum(f.player)*.10),"Deployment remains exactly ten percent for every quoted variant");
            var source=h.getLevel().getEntitiesOfClass(SansGasterController.class,f.player.getBoundingBox().inflate(10),s->s.ownedBy(f.player)).getFirst();
            h.assertTrue(SansBlasterProfiles.preferred(f.player,SansBlasterProfiles.Profile.STANDARD),"A future preference may change without rewriting the live source");
            float health=target.getHealth();
            h.runAfterDelay(10,()->{try{
                double mana=HunterMana.current(f.player);int price=SansBlasterProfiles.weightedPrice((int)Math.ceil(HunterMana.maximum(f.player)*.02),2.75);
                h.assertTrue(source.volley(f.player)&&HunterMana.current(f.player)==mana-price,"The actual live volley pays its captured three-Titan mean price");
                h.assertTrue(source.visualNodes().stream().allMatch(n->n.profile()==SansBlasterProfiles.Profile.TITAN.ordinal()),"All twelve skulls retain their paid composition");
            }catch(RuntimeException|Error error){close.run();throw error;}});
            h.runAfterDelay(35,()->{try{h.assertTrue(target.getHealth()==health,"Titan keeps its longer thirty-five-tick charge");}catch(RuntimeException|Error error){close.run();throw error;}});
            h.runAfterDelay(58,()->{try{
                double actual=health-target.getHealth(),budget=.6*2.2*FormationGameTests.magicBudget(h,f,12,.15);
                h.assertTrue(actual>0&&actual<=budget+.01,"Three Titan nodes share at most 1.32 same-caster Gaster budgets: "+actual+" / "+budget);
                close.run();h.succeed();
            }catch(RuntimeException|Error error){close.run();throw error;}});
        }catch(RuntimeException|Error error){close.run();throw error;}
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100,batch="class_job_sansgastersequencegametests_554d214c34b1")
    public static void constellationUsesOnePaidSourceAndFiniteThreeNodeBudget(GameTestHelper h){
        var f=FormationGameTests.prepare(h,PowerMastery.TRANSCENDENT);var target=FormationGameTests.enemy(h);
        try {
            f.state().Level=100;f.state().prevLevel=100;SansQualificationFixture.newTranscendent(f.player);PowerProfiles.ensureAwakening(f.player);
            f.state().Mana=HunterMana.maximum(f.player);f.state().MP=f.state().Mana;
            net.solocraft.util.CooldownManager.set(f.player,"mana_refresh",12000);
            target.getAttribute(Attributes.ARMOR).setBaseValue(0);target.getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(0);
            h.assertTrue(!SansAutomaticControls.blasters(f.player),"Independent offense begins disabled");
            double before=HunterMana.current(f.player);int admission=(int)Math.ceil(HunterMana.maximum(f.player)*.10);
            HunterAbilityRegistry.cast(f.player,PowerCatalog.get().abilities().get("sans_gaster_constellation").name());
            var sources=h.getLevel().getEntitiesOfClass(SansGasterController.class,f.player.getBoundingBox().inflate(10),s->s.ownedBy(f.player));
            h.assertTrue(sources.size()==1&&HunterMana.current(f.player)==before-admission,"One source and exact native10% deployment");
            var source=sources.getFirst();float health=target.getHealth();
            h.runAfterDelay(10,()->{
                try{
                    h.assertTrue(target.getHealth()==health&&source.visualNodes().size()==12,"Twelve idle skulls do not grant unarmed automatic shots");
                    double mana=HunterMana.current(f.player);int volley=(int)Math.ceil(HunterMana.maximum(f.player)*.02);
                    h.assertTrue(source.volley(f.player)&&HunterMana.current(f.player)==mana-volley,"Explicit three-node volley pays native2% once");
                    h.assertTrue(!source.volley(f.player),"A paid volley cannot duplicate inside its two-second cadence");
                }catch(RuntimeException|Error error){PowerCombat.clear(f.player);target.discard();f.close();throw error;}
            });
            h.runAfterDelay(18,()->h.assertTrue(target.getHealth()==health,"One-second native charging tell precedes actual damage"));
            h.runAfterDelay(35,()->{
                try{
                    double expected=.6*FormationGameTests.magicBudget(h,f,12,.15),actual=health-target.getHealth();
                    h.assertTrue(actual>0&&actual<=expected+.01,"Three nodes divide at most0.6nativeGaster budget, got"+actual+" vs"+expected);
                    h.assertTrue(source.visualNodes().size()==12,"Paid formation remains12logical nodes in one body");
                    double balance=HunterMana.current(f.player);PowerCombat.clear(f.player);
                    h.assertTrue(source.isRemoved()&&!source.volley(f.player)&&HunterMana.current(f.player)==balance,"Revoked source cannot issue another shot or refund");
                    target.discard();f.close();h.succeed();
                }catch(RuntimeException|Error error){PowerCombat.clear(f.player);target.discard();f.close();throw error;}
            });
        }catch(RuntimeException|Error error){PowerCombat.clear(f.player);target.discard();f.close();throw error;}
    }
}
