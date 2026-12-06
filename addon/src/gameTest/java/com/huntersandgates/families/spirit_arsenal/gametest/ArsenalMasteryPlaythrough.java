package com.huntersandgates.families.spirit_arsenal.gametest;

import com.huntersandgates.families.spirit_arsenal.PowerArmamentEntity;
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

/** Completes the transferred Arsenal implementation's native progression receipt. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class ArsenalMasteryPlaythrough {
    @GameTest(template="formation_arena",batch="arsenal_mastery_playthrough",setupTicks=4,timeoutTicks=25000)
    public static void earnedWeaponRolesLeadToPaidReturningAutonomyWithoutRankOrSystemGrants(GameTestHelper helper){
        var trial=new Trial(helper);try{trial.start();}catch(RuntimeException|Error failure){trial.close();throw failure;}
    }
    private static final class Trial {
        final GameTestHelper h;FamilyTestFixture fixture;Husk witness;PowerArmamentEntity dominion;
        int outcomes;boolean closed,system;double level,manaAfterTranscendence;String rank;
        net.minecraft.world.phys.Vec3 origin;
        Object lifecycleObservation;
        Trial(GameTestHelper h){this.h=h;}
        void armObservation(){try{lifecycleObservation=ArsenalPlayerLifecycleObservation.arm(h,fixture.player);}catch(Throwable ignored){}}
        void observe(String phase,String ability){try{ArsenalPlayerLifecycleObservation.boundary(lifecycleObservation,phase,ability,outcomes);}catch(Throwable ignored){}}
        void closeObservation(){try{ArsenalPlayerLifecycleObservation.close(lifecycleObservation,"original_trial_close");}catch(Throwable ignored){}finally{lifecycleObservation=null;}}
        void later(int delay,Runnable action){h.runAfterDelay(delay,()->{if(closed)return;try{observe("scheduled_callback",null);action.run();}catch(RuntimeException|Error failure){close();throw failure;}});}
        FamilyProgress progress(){return PowerProgression.get(fixture.player).orElseThrow().families().get("spirit_arsenal");}
        void start(){
            fixture=FamilyTestFixture.formationArena(h,PowerMastery.BEGINNER);armObservation();PowerProfiles.assignForTest(fixture.player,PowerFamily.fromId("spirit_arsenal").orElseThrow());
            h.assertTrue(progress().equals(FamilyProgress.BEGINNER),"Arsenal begins without seeded stages, challenge witnesses or legacy grants");
            fixture.state().Intelligence=100;net.solocraft.util.CooldownManager.set(fixture.player,"mana_refresh",1000000);
            origin=fixture.player.position();
            h.onEachTick(()->{if(!closed){observe("tick_entry",null);fixture.player.tick();observe("tick_return_doTick_entry",null);fixture.player.doTick();observe("doTick_return",null);}});
            level=fixture.state().Level;rank=NativeHunterAccess.rank(fixture.player);system=fixture.state().Player;next();
        }
        void reserve(){fixture.state().MP=HunterMana.maximum(fixture.player);}
        void opponent(){witness=EntityType.HUSK.create(h.getLevel());witness.setNoAi(true);witness.setNoGravity(true);witness.setPos(fixture.player.position().add(0,0,3));witness.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);witness.setHealth(1000);h.assertTrue(h.getLevel().addFreshEntity(witness),"A fresh eligible combat witness enters the loaded arena");}
        void cast(String id){
            observe("cast_entry",id);
            var skill=PowerAbilities.byId(id);double before=HunterMana.current(fixture.player);
            h.assertTrue(!AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates",id)&&NativeHunterAccess.hasLearned(fixture.player,skill.name()),"Native learning and elapsed cooldown admit the earned weapon technique: "+id);
            boolean nativeCastReturned=HunterAbilityRegistry.cast(fixture.player,skill.name());
            boolean nativeCooldown=AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates",id);
            double checkedMana=Double.NaN,checkedCost=Double.NaN;
            boolean paid=nativeCooldown&&(checkedMana=HunterMana.current(fixture.player))==before-(checkedCost=HunterMana.cost(fixture.player,skill.cost()));
            String originalMessage="Each survival weapon technique pays its single native initial cost: "+id+" outcome="+outcomes+" mana="+before+" -> "+HunterMana.current(fixture.player)+" cost="+HunterMana.cost(fixture.player,skill.cost())+" position="+fixture.player.position()+" mastery="+progress().earned()+" constructs="+PowerCombat.activeConstructs(fixture.player);
            try {if(!paid)ArsenalCastFailureObservation.failed(h,fixture.player,witness,id,outcomes,before,nativeCastReturned,nativeCooldown,checkedMana,checkedCost,originalMessage);}
            finally {h.assertTrue(paid,originalMessage);}
        }
        void arrow(){var arrow=new Arrow(EntityType.ARROW,h.getLevel());arrow.setOwner(witness);arrow.setNoGravity(true);arrow.setPos(fixture.player.getEyePosition().add(0,0,2));arrow.setDeltaMovement(0,0,-.7);h.getLevel().addFreshEntity(arrow);}
        void next(){
            observe("next_entry",null);
            // Native fixture recovery only between quiet encounters; no refill
            // or deadline reset inside a combination or autonomous observation.
            // Reset only the independent encounter fixture, after the former
            // source was cleaned up and the real quiet world ticks elapsed.
            fixture.player.setPos(origin);fixture.player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);fixture.player.setYRot(0);fixture.player.setXRot(0);
            reserve();opponent();
            if(outcomes<3){cast("arsenal_guard");later(8,()->{fixture.player.invulnerableTime=0;fixture.player.hurt(fixture.player.damageSources().mobAttack(witness),2);});}
            else if(outcomes<7)cast("spirit_arsenal");
            else if(outcomes<13)cast("arsenal_pinning_lances");
            else if(outcomes<21){cast("arsenal_pinning_lances");later(32,()->cast("arsenal_parrying_constellation"));later(56,this::arrow);}
            else cast("arsenal_thousandfold_phalanx");
            later(110,this::verifyOutcome);
        }
        void verifyOutcome(){
            observe("outcome_entry",null);
            outcomes++;int stage=outcomes>=33?5:outcomes>=21?4:outcomes>=13?3:outcomes>=7?2:outcomes>=3?1:0;
            h.assertTrue(progress().earned().ordinal()==stage&&progress().completed().size()==stage,"Actual useful weapon outcome "+outcomes+" earns the consecutive stage: "+progress());
            PowerProfiles.ensureAwakening(fixture.player);PowerCombat.clear(fixture.player);witness.discard();witness=null;
            if(outcomes==33)later(30,this::transcend);else later(590,this::next);
        }
        void transcend(){
            observe("transcend_entry",null);
            reserve();opponent();cast("arsenal_infinite_blade_dominion");manaAfterTranscendence=HunterMana.current(fixture.player);
            dominion=h.getLevel().getEntitiesOfClass(PowerArmamentEntity.class,fixture.player.getBoundingBox().inflate(24),c->c.ownedBy(fixture.player)).getFirst();
            later(30,this::arrow);later(125,()->{
                h.assertTrue(dominion.volleys()>=2&&dominion.hits()>=2&&dominion.interceptions()>0&&HunterMana.current(fixture.player)<manaAfterTranscendence,"Earned Dominion returns survivors into later useful volleys, protects against a real threat and pays native upkeep");
                h.assertTrue(fixture.state().Level==level&&NativeHunterAccess.rank(fixture.player).equals(rank)&&fixture.state().Player==system,"Arsenal mastery changes no native Hunter level, rank or System ownership");
                var portfolio=PowerProgression.get(fixture.player).orElseThrow();h.assertTrue(PowerPortfolioNbt.read(PowerPortfolioNbt.write(portfolio)).equals(portfolio)&&progress().completed().size()==5,"All five stable milestones survive native portfolio encoding");
                close();h.succeed();
            });
        }
        void close(){if(closed)return;closed=true;closeObservation();if(witness!=null)witness.discard();if(fixture!=null){PowerCombat.clear(fixture.player);fixture.close();}}
    }
}
