package com.huntersandgates.families.gate_of_babylon.gametest;

import com.huntersandgates.families.gate_of_babylon.TreasuryController;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.*;
import com.huntersandgates.test.FamilyTestFixture;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.projectile.Arrow;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Earns every transition through actual paid combat; never submits fabricated receipts. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class TreasuryMasteryPlaythrough {
    @GameTest(template="formation_arena",batch="treasury_mastery_playthrough",setupTicks=4,timeoutTicks=25000)
    public static void beginnerEarnsEveryStageAndThenUsesTheChangedTreasuryRule(GameTestHelper helper){
        var trial=new Trial(helper);
        try{trial.start();}catch(RuntimeException|Error failure){trial.close();throw failure;}
    }
    private static final class Trial {
        final GameTestHelper helper;FamilyTestFixture fixture;Husk witness;TreasuryController dominion;
        double nativeLevel,initialMana,fixtureRecovery,spent,dominionMana;String nativeRank;boolean nativeSystem,closed;
        int outcomes;
        Trial(GameTestHelper helper){this.helper=helper;}
        void later(int ticks,Runnable action){helper.runAfterDelay(ticks,()->{if(closed)return;try{action.run();}catch(RuntimeException|Error failure){close();throw failure;}});}
        void start(){
            fixture=FamilyTestFixture.formationArena(helper,PowerMastery.BEGINNER);
            PowerProfiles.assignForTest(fixture.player,PowerFamily.fromId("gate_of_babylon").orElseThrow());
            helper.assertTrue(progress().equals(FamilyProgress.BEGINNER),"The treasury starts with no seeded stage, challenge witness or legacy technique");
            fixture.state().Intelligence=100;PowerProfiles.ensureAwakening(fixture.player);fixture.state().MP=HunterMana.maximum(fixture.player);
            net.solocraft.util.CooldownManager.set(fixture.player,"mana_refresh",1000000);
            initialMana=HunterMana.current(fixture.player);nativeLevel=fixture.state().Level;nativeRank=NativeHunterAccess.rank(fixture.player);nativeSystem=fixture.state().Player;
            next();
        }
        FamilyProgress progress(){return PowerProgression.get(fixture.player).orElseThrow().families().get("gate_of_babylon");}
        void opponent(){
            witness=EntityType.HUSK.create(helper.getLevel());witness.setNoAi(true);witness.setNoGravity(true);
            witness.setPos(fixture.player.position().add(0,0,6));witness.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);witness.setHealth(1000);
            helper.assertTrue(helper.getLevel().addFreshEntity(witness)&&NativeHunterAccess.isValidTarget(fixture.player,witness),"An independent eligible combat witness enters the loaded arena");
        }
        void cast(String suffix){
            String id="gate_of_babylon_"+suffix;var ability=PowerAbilities.byId(id);double before=HunterMana.current(fixture.player);
            helper.assertTrue(!AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates",id)&&NativeHunterAccess.hasLearned(fixture.player,ability.name()),"Earned stage naturally teaches an available native skill: "+id);
            HunterAbilityRegistry.cast(fixture.player,ability.name());
            int cost=HunterMana.cost(fixture.player,ability.cost());
            helper.assertTrue(AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates",id)&&HunterMana.current(fixture.player)==before-cost,"A real survival cast pays exactly one native initial cost: "+id+" outcome="+outcomes+" mana="+before+" -> "+HunterMana.current(fixture.player)+" cost="+cost+" alive="+fixture.player.isAlive()+" admitted="+PowerCombat.canUseAbility(fixture.player,id));
            spent+=cost;
        }
        void next(){
            // Explicit between-encounter test setup, as in the native family
            // matrix. Never refill between a combination's two paid casts or
            // while observing the Transcendent upkeep/return cycle. No native
            // cooldown is cleared and no mastery witness is manufactured.
            reserve();
            opponent();
            if(outcomes<3||outcomes>=7&&outcomes<13){cast("1");}
            else if(outcomes<7){
                cast("2");later(8,()->{fixture.player.invulnerableTime=0;fixture.player.hurt(fixture.player.damageSources().mobAttack(witness),2);});
            }else if(outcomes<21){
                cast("1");later(32,()->cast("golden_shutter"));later(53,()->{
                    var arrow=new Arrow(EntityType.ARROW,helper.getLevel());arrow.setOwner(witness);arrow.setNoGravity(true);
                    arrow.setPos(fixture.player.getEyePosition().add(0,0,2));arrow.setDeltaMovement(0,0,-.7);helper.getLevel().addFreshEntity(arrow);
                });
            }else cast("weapon_gate_net");
            later(110,this::verifyOutcome);
        }
        void verifyOutcome(){
            outcomes++;int expected=outcomes>=33?5:outcomes>=21?4:outcomes>=13?3:outcomes>=7?2:outcomes>=3?1:0;
            var progress=progress();
            helper.assertTrue(progress.earned().ordinal()==expected,"Real useful outcome "+outcomes+" earns the expected stage, got "+progress);
            int completedBefore=expected==0?0:expected;
            helper.assertTrue(progress.completed().size()==completedBefore,"Only authored consecutive transitions complete");
            // This fixture's embedded transport has no normal connection tick.
            // Invoke the same native-learning synchronization as PlayerTick;
            // it reads the earned record and cannot submit or seed evidence.
            PowerProfiles.ensureAwakening(fixture.player);
            PowerCombat.clear(fixture.player);witness.discard();witness=null;
            if(outcomes==33){
                helper.assertTrue(progress.completed().containsAll(PowerMasteryCatalog.challenges("gate_of_babylon").stream().map(MasteryChallenge::id).toList()),"All five useful-outcome transitions were earned from Beginner");
                later(30,this::transcend);
            }else later(590,this::next); // Actual world ticks separate encounters; no clock edits.
        }
        void transcend(){
            reserve();opponent();cast("royal_treasury_dominion");dominionMana=HunterMana.current(fixture.player);
            dominion=helper.getLevel().getEntitiesOfClass(TreasuryController.class,fixture.player.getBoundingBox().inflate(16),c->c.ownedBy(fixture.player)).getFirst();
            later(125,()->{
                helper.assertTrue(dominion.volleys()>=2&&dominion.hits()>=2&&HunterMana.current(fixture.player)<dominionMana,"Earned Transcendence returns surviving channels and pays useful native upkeep for subsequent volleys");
                helper.assertTrue(fixture.state().Level==nativeLevel&&NativeHunterAccess.rank(fixture.player).equals(nativeRank)&&fixture.state().Player==nativeSystem,"Six-stage mastery changes no Hunter rank, level or System ownership");
                helper.assertTrue(HunterMana.current(fixture.player)<=initialMana+fixtureRecovery-spent&&progress().earned()==PowerMastery.TRANSCENDENT,"Every cast and useful automatic operation consumed the native resource owner; only explicit encounter fixture recovery supplied reserves");
                var portfolio=PowerProgression.get(fixture.player).orElseThrow();helper.assertTrue(PowerPortfolioNbt.read(PowerPortfolioNbt.write(portfolio)).equals(portfolio),"Native portfolio encoding retains all earned stages and witnesses");
                close();helper.succeed();
            });
        }
        void reserve(){double reserve=HunterMana.maximum(fixture.player);fixtureRecovery+=Math.max(0,reserve-HunterMana.current(fixture.player));fixture.state().MP=reserve;}
        void close(){if(closed)return;closed=true;if(witness!=null)witness.discard();if(fixture!=null){PowerCombat.clear(fixture.player);fixture.close();}}
    }
}
