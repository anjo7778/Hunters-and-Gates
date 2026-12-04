package com.huntersandgates.test;

import com.huntersandgates.entity.PowerFormationEntity;
import com.huntersandgates.families.sans.*;
import com.huntersandgates.platform.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import java.util.*;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** All384 ordinary combinations use the real native executor, clocks, observed rays and payment.
 * Prior level100/Transcendent mastery is disclosed fixture setup, not natural earned progression. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class SansV2MatrixGameTests {
    @GameTestGenerator public static Collection<TestFunction> combinations(){
        var tests=new ArrayList<TestFunction>();int index=0;
        for(var formation:SansV2BlasterMatrix.Formation.values())for(var firing:SansV2BlasterMatrix.Firing.values())for(var targeting:SansV2BlasterMatrix.Targeting.values()){
            String id="huntersgates:sans_v2_matrix_"+formation.name().toLowerCase(Locale.ROOT)+"_"+firing.name().toLowerCase(Locale.ROOT)+"_"+targeting.name().toLowerCase(Locale.ROOT);
            tests.add(new TestFunction("sans_v2_matrix_"+(index++/6),id,"huntersgates:formation_arena",160,4,true,h->run(h,formation,firing,targeting)));
        }
        return tests;
    }
    private static void run(GameTestHelper h, SansV2BlasterMatrix.Formation formation,SansV2BlasterMatrix.Firing firing,SansV2BlasterMatrix.Targeting targeting){
        var fixture=FormationGameTests.prepare(h,PowerMastery.TRANSCENDENT);var owner=fixture.player;var target=FormationGameTests.enemy(h);
        boolean[] closed={false};Runnable cleanup=()->{if(!closed[0]){closed[0]=true;target.discard();PowerCombat.clear(owner);fixture.close();}};
        try{
            fixture.state().Level=fixture.state().prevLevel=100;PowerProfiles.ensureAwakening(owner);SansV2Loadouts.migrate(owner);
            net.solocraft.util.CooldownManager.set(owner,"mana_refresh",12000);fixture.state().MP=HunterMana.maximum(owner);
            owner.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,target.getEyePosition());owner.setYHeadRot(owner.getYRot());
            h.assertTrue(SansV2BlasterMatrix.formation(owner,formation.name())&&SansV2BlasterMatrix.firing(owner,firing.name())
                    &&SansV2BlasterMatrix.targeting(owner,targeting.name())&&SansBlasterProfiles.quantity(owner,3),"Every matrix option retains its independent actual learned qualification");
            var a=PowerCatalog.get().abilities().get(SansV2Loadouts.selected(owner,SansV2Powers.GASTER_BLASTER_MANIPULATION));var quote=SansBlasterProfiles.snapshot(owner,a);
            h.assertTrue(quote.matrix().formation()==formation&&quote.matrix().firing()==firing&&quote.matrix().targeting()==targeting,"The captured native composition matches the selected independent settings");
            int price=NativeCastCommits.previewPlayerMana(owner,a);double balance=HunterMana.current(owner);float health=target.getHealth();
            h.assertTrue(quote.matrixDamageMultiplier()>=1&&quote.matrixDamageMultiplier()<=1.15
                    &&(firing!=SansV2BlasterMatrix.Firing.CHARGED||quote.matrixDamageMultiplier()>1),"Charged Standard trades its longer warning and actual bounded paid premium for finite extra damage");
            var receipts=new ArrayList<NativeCastCommits.Receipt>();
            try(var watch=NativeCastCommits.observe(owner,100,receipts::add).orElseThrow()){HunterAbilityRegistry.cast(owner,a.name());}
            var sources=h.getLevel().getEntitiesOfClass(PowerFormationEntity.class,owner.getBoundingBox().inflate(32),s->s.ownedBy(owner));
            h.assertTrue(sources.size()==1&&sources.getFirst().nodeCount()==3&&sources.getFirst().renderAdmitted()&&receipts.size()==1
                    &&price>0&&receipts.getFirst().paidAmount()==price&&HunterMana.current(owner)==balance-price,"Exactly one actual native payment/cooldown admits three logical skulls");
            var source=sources.getFirst();boolean[] fired={false},intersected={false};
            h.onEachTick(()->{if(closed[0]||source.isRemoved())return;try{
                h.assertTrue(source.nodeCount()==3&&source.visualNodes().size()<=3,"No matrix combination grows its admitted simulation allocation");
                for(var node:source.visualNodes())if(node.enabled()){
                    h.assertTrue(Double.isFinite(node.position().lengthSqr())&&Double.isFinite(node.direction().lengthSqr())&&Float.isFinite(node.length())&&node.length()>=0&&node.length()<=1024,"All actual warned/firing geometry remains finite");
                    if(node.length()>0){
                        fired[0]=true;var end=node.position().add(node.direction().scale(node.length()));
                        h.assertTrue(PowerCombat.blockedEnd(h.getLevel(),source,node.position(),end).distanceToSqr(end)<.005,"Actual rays stop at native loaded terrain");
                        if(target.getBoundingBox().inflate(.3).clip(node.position(),end).isPresent())intersected[0]=true;
                    }
                }
            }catch(RuntimeException|Error error){cleanup.run();throw error;}});
            int base=a.steps().getFirst().integer("charge_ticks",30),lastCharge=quote.chargeTicks(0,base)+(firing==SansV2BlasterMatrix.Firing.RAPID_FIRE?8:0);
            h.runAfterDelay(lastCharge+8,()->{try{
                h.assertTrue(fired[0],"The actual matrix source completes its warning and emits a real clipped firing ray");
                h.assertTrue(!intersected[0]||target.getHealth()<health,"A real observed intersection delivers native damage; legitimate manual misses are preserved");
                double budget=quote.matrixDamageBudget(PowerEngine.damage(owner,a.steps().getFirst().number("damage",0)),a.steps().getFirst().integer("duration_ticks",20));
                h.assertTrue(health-target.getHealth()<=budget+.05,"Changing firing geometry never copies the source's complete finite per-victim damage package");
                h.assertTrue(HunterMana.current(owner)==balance-price&&AbilityCooldowns.isOnCooldown(owner,"huntersgates",a.id()),"Finite ordinary firing adds no recurring cost, refund or cleared clock");
                PowerCombat.clear(owner);h.assertTrue(source.isRemoved(),"The exact native source retires all logical nodes on owner cleanup");h.succeed();
            }finally{cleanup.run();}});
        }catch(RuntimeException|Error error){cleanup.run();throw error;}
    }
}
