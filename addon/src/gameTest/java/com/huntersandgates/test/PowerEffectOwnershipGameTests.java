package com.huntersandgates.test;

import com.huntersandgates.platform.*;
import com.huntersandgates.power.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Real paid Mage Frost Lance exercises precise source-owned potion cleanup. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class PowerEffectOwnershipGameTests {
    private static final String ID="ice_1";

    @GameTest(template="empty",timeoutTicks=40)
    public static void cleanupRemovesAnUncontestedOwnedDebuff(GameTestHelper h) {
        var test=new Scenario(h);
        test.afterHit(()->{
            PowerRuntime.clear(test.fixture.player);
            h.assertTrue(!test.target.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),"Cancellation removes the actual paid source potion immediately");
            test.succeed();
        });
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void cleanupPreservesStrongerExternalPotionWithoutRevivingOurHiddenEffect(GameTestHelper h) {
        var test=new Scenario(h);
        test.afterHit(()->{
            test.target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,10,3));
            PowerRuntime.clear(test.fixture.player);
            var replacement=test.target.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
            h.assertTrue(replacement!=null&&replacement.getAmplifier()==3&&replacement.getDuration()==10,
                    "Removing the paid class contribution preserves the external source's exact stronger potion");
            for(int tick=0;tick<12;tick++)test.target.tick();
            h.assertTrue(!test.target.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),
                    "The canceled lower effect cannot return from vanilla's hidden potion chain");
            test.succeed();
        });
    }

    @GameTest(template="empty",timeoutTicks=40)
    public static void cleanupPreservesLongerWeakerExternalPotionAndPreexistingSources(GameTestHelper h) {
        var test=new Scenario(h);
        test.afterHit(()->{
            test.target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,200,0));
            PowerRuntime.clear(test.fixture.player);
            var external=test.target.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
            h.assertTrue(external!=null&&external.getAmplifier()==0&&external.getDuration()==200,
                    "Cleanup restores a weaker external contribution that vanilla had placed behind the actual class source");
            var step=PowerCatalog.get().abilities().get(ID).steps().getFirst();
            var lease=PowerEngine.lease(test.fixture.player,ID,step);
            h.assertTrue(lease!=null&&lease.valid(test.fixture.player),"The real native Mage still admits its canonical Frost Lance step");
            h.assertTrue(!PowerRuntime.applyStatus(test.fixture.player,test.target,
                            new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,80,2),lease)
                            &&test.target.getEffect(MobEffects.MOVEMENT_SLOWDOWN)==external,
                    "A new canonical source contribution cannot claim or overwrite an existing foreign effect");
            test.succeed();
        });
    }

    private static final class Scenario implements AutoCloseable {
        final GameTestHelper h;final TestHunters fixture;
        final net.minecraft.world.entity.monster.Husk target;
        final double mana;final int cost;boolean closed;
        Scenario(GameTestHelper h){
            this.h=h;fixture=TestHunters.awakened(h);
            h.testInfo.addListener(new GameTestListener(){
                public void testStructureLoaded(GameTestInfo test){}
                public void testPassed(GameTestInfo test,GameTestRunner runner){close();}
                public void testFailed(GameTestInfo test,GameTestRunner runner){close();}
                public void testAddedForRerun(GameTestInfo oldTest,GameTestInfo newTest,GameTestRunner runner){close();}
            });
            var actor=fixture.player;var pos=h.absolutePos(new BlockPos(3,2,2));
            actor.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);actor.setYRot(0);actor.setXRot(0);actor.setNoGravity(true);
            h.getLevel().addNewPlayer(actor);
            h.assertTrue(net.solocraft.api.hunter.HunterClassRegistry.assign(actor,net.solocraft.api.hunter.HunterClassRegistry.COMBAT_MAGE),
                    "Exact-effect regressions use the actual ordinary native Mage");
            PowerProfiles.ensureAwakening(actor);fixture.state().MP=HunterMana.maximum(actor);
            net.solocraft.util.CooldownManager.set(actor,"mana_refresh",12000);
            h.assertTrue(!actor.hasData(PowerProfiles.FAMILY),"The real Mage needs no superhero family grant");
            target=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(3,2,4));target.setNoGravity(true);
            mana=HunterMana.current(actor);cost=NativeCastCommits.previewPlayerMana(actor,PowerCatalog.get().abilities().get(ID));
        }
        void afterHit(Runnable action){
            var actor=fixture.player;HunterAbilityRegistry.cast(actor,PowerAbilities.byId(ID).name());
            payment();
            h.runAfterDelay(10,()->{try{
                var potion=target.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
                h.assertTrue(potion!=null&&potion.getAmplifier()==2,"The genuinely paid native Frost Lance applies its real potion on impact");
                action.run();
            }catch(RuntimeException|Error error){close();throw error;}});
        }
        void payment(){h.assertTrue(cost>0&&HunterMana.current(fixture.player)==mana-cost
                &&AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates",ID),"One real native cast pays exactly once and cleanup cannot refund or charge it again");}
        void succeed(){payment();close();h.succeed();}
        public void close(){if(closed)return;closed=true;try{PowerCombat.clear(fixture.player);}finally{try{if(target!=null)target.discard();}finally{fixture.close();}}}
    }
}
