package com.huntersandgates.families.fire.gametest;

import com.huntersandgates.families.fire.PowerFieldEntity;
import com.huntersandgates.families.fire.PowerMarks;

import com.huntersandgates.test.FamilyTestFixture;

import com.huntersandgates.entity.*;
import com.huntersandgates.platform.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.core.BlockPos;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class FireFieldGameTests {
    private static FamilyTestFixture prepare(GameTestHelper h){
        var f=FamilyTestFixture.formationArena(h,PowerMastery.TRANSCENDENT);PowerProfiles.assignForTest(f.player,PowerFamily.fromId("fire").orElseThrow());
        var p=PowerProgression.get(f.player).orElseThrow();var old=p.families().get("fire");var next=p.progress("fire",old.preserveLegacy(PowerMastery.TRANSCENDENT,old.legacyAbilities()));
        if(!next.equals(p)&&!PowerProgression.updatePlayer(f.player,p.revision(),next))throw new AssertionError("Cannot seed reference mastery");
        PowerProfiles.ensureAwakening(f.player);f.state().MP=HunterMana.maximum(f.player);net.solocraft.util.CooldownManager.set(f.player,"mana_refresh",12000);return f;
    }
    private static PowerFieldEntity cast(GameTestHelper h,FamilyTestFixture f,String id){
        HunterAbilityRegistry.cast(f.player,PowerAbilities.byId(id).name());var fields=h.getLevel().getEntitiesOfClass(PowerFieldEntity.class,f.player.getBoundingBox().inflate(32),p->p.ownedBy(f.player)&&p.sourceAbility().equals(id));
        h.assertTrue(fields.size()==1,"A paid native cast creates exactly one shared field: "+id);return fields.getFirst();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_firefieldgametests_b024e1b80a3b")
    public static void pillarUsesAnActualClippedColumnWithoutChangingTerrain(GameTestHelper h){
        var fixture=prepare(h);var actor=fixture.player;var target=FamilyTestFixture.enemy(h);var field=cast(h,fixture,"fire_flame_pillar");
        h.assertTrue(field.cells().size()==1&&field.cells().getFirst().height()==5&&PowerCombat.activeConstructs(actor)==1,"The full five-block column is one bounded controller");
        h.assertTrue(field.shouldRenderAtSqrDistance(16*16)&&!field.shouldRenderAtSqrDistance(100*100),"Distance culling follows the visible field footprint rather than its tiny controller body");
        h.runAfterDelay(18,()->{try(fixture){
            h.assertTrue(target.getHealth()<target.getMaxHealth()&&field.pulses()>0,"The actual server column damages its eligible occupant");
            h.assertTrue(h.getBlockState(new BlockPos(8,1,14)).is(Blocks.STONE)&&h.getBlockState(new BlockPos(8,3,14)).isAir(),"No fire blocks or destructive terrain replacements are introduced");
            PowerCombat.clear(actor);h.assertTrue(field.isRemoved(),"Clearing the existing character owner ends every field");target.discard();h.succeed();
        }});
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_firefieldgametests_6014bd0d8e0d")
    public static void chargedFirebreakConsumesARealWardAndProtectsNoOneAfterCleanup(GameTestHelper h){
        try(var fixture=prepare(h)){
            var actor=fixture.player;var target=FamilyTestFixture.enemy(h);var field=cast(h,fixture,"fire_firebreak");for(int i=0;i<12;i++)field.tick();
            var arrow=new Arrow(EntityType.ARROW,h.getLevel());arrow.setOwner(target);arrow.setNoGravity(true);arrow.setPos(actor.getEyePosition().add(0,0,3));arrow.setDeltaMovement(0,0,-1);h.getLevel().addFreshEntity(arrow);
            field.tick();field.tick();h.assertTrue(arrow.isRemoved()&&field.interceptions()==1&&field.cells().stream().filter(c->c.role()==PowerFieldEntity.SPENT).count()==1,
                    "A real hostile trajectory spends one finite charged cell");
            PowerCombat.clear(actor);target.setPos(actor.position().add(0,0,2));float health=actor.getHealth();actor.invulnerableTime=0;actor.hurt(actor.damageSources().mobAttack(target),4);
            h.assertTrue(actor.getHealth()<health,"An ended firebreak cannot leave an invisible permanent guard");target.discard();
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_firefieldgametests_2d4a9628dcfe")
    public static void primordialUpkeepAndWarmthRecyclingUseNativeCostsAndFiniteOwnedCells(GameTestHelper h){
        try(var fixture=prepare(h)){
            var actor=fixture.player;var target=FamilyTestFixture.enemy(h);target.setPos(actor.position().add(0,0,3.5));var field=cast(h,fixture,"fire_primordial_flame");double mana=HunterMana.current(actor);
            for(int i=0;i<22;i++)field.tick();h.assertTrue(target.getHealth()<target.getMaxHealth()&&HunterMana.current(actor)==mana-HunterMana.cost(actor,AbilityCost.NOMINAL),"A useful dominion pulse pays existing native upkeep once");
            actor.setHealth(10);HunterAbilityRegistry.cast(actor,PowerAbilities.byId("fire_warmth_transfer").name());
            h.assertTrue(actor.getHealth()==13&&field.recycled()==1&&field.cells().stream().filter(c->c.role()==PowerFieldEntity.WARD).count()==1,
                    "Real allied recovery consumes an offensive zone and changes its mechanical role into a finite defensive ward");
            PowerCombat.clear(actor);h.assertTrue(field.isRemoved(),"The recycled ward shares the original owner's lifecycle");target.discard();
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_firefieldgametests_e0c137ed60e9")
    public static void reservesAndMissingOwnedZonesCannotGenerateFreeCombustionOrRecovery(GameTestHelper h){
        try(var fixture=prepare(h)){
            var actor=fixture.player;var target=FamilyTestFixture.enemy(h);target.setPos(actor.position().add(0,0,3.5));actor.setHealth(10);double original=HunterMana.current(actor);
            HunterAbilityRegistry.cast(actor,PowerAbilities.byId("fire_warmth_transfer").name());h.assertTrue(actor.getHealth()==10&&HunterMana.current(actor)==original&&!AbilityCooldowns.isOnCooldown(actor,"huntersgates","fire_warmth_transfer"),"No owned charged zone means no healing, mana payment or cooldown");
            var field=cast(h,fixture,"fire_primordial_flame");var p=PowerProgression.get(actor).orElseThrow();PowerPreferences.configure(actor,p.revision(),"fire",AutomationControls.DEFAULT.limits(16,8,90));fixture.state().MP=HunterMana.maximum(actor)*.2;
            double mana=HunterMana.current(actor);for(int i=0;i<42;i++)field.tick();
            h.assertTrue(field.pulses()==0&&target.getHealth()==target.getMaxHealth()&&HunterMana.current(actor)==mana,"Native reserves prevent free autonomous combustion");
            fixture.state().MP=HunterMana.maximum(actor);for(int i=0;i<20;i++)field.tick();
            h.assertTrue(field.pulses()>0&&target.getHealth()<target.getMaxHealth(),"The same exposed target is hit once native resources become available; the earlier failure was the reserve, not an empty field");PowerCombat.clear(actor);target.discard();
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_firefieldgametests_e01d74a7134e")
    public static void kindleCoexistsWithSoulGravityAndEndsWithItsOwner(GameTestHelper h){
        try(var fixture=prepare(h)){
            var actor=fixture.player;var target=FamilyTestFixture.enemy(h);HunterAbilityRegistry.cast(actor,PowerAbilities.byId("sans_blue_soul").name());fixture.state().MP=HunterMana.maximum(actor);
            HunterAbilityRegistry.cast(actor,PowerAbilities.byId("fire_kindled_mark").name());
            h.assertTrue(PowerOperations.controlled(target,"blue_soul")&&PowerMarks.has(actor,target,"fire"),"An ember imprint cannot overwrite an unrelated family's physical control lease");
            PowerCombat.clear(actor);h.assertTrue(!PowerMarks.has(actor,target,"fire")&&!PowerOperations.controlled(target,"blue_soul"),"Owner cleanup releases both independent transient expressions");target.discard();
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_firefieldgametests_80ce62dcaaf4")
    public static void kindledColumnConsumesOneMarkOnlyAfterAnActualChainedIgnition(GameTestHelper h){
        try(var fixture=prepare(h)){
            var actor=fixture.player;var target=FamilyTestFixture.enemy(h);
            HunterAbilityRegistry.cast(actor,PowerAbilities.byId("fire_kindled_mark").name());
            h.assertTrue(PowerMarks.has(actor,target,"fire")&&target.getHealth()==target.getMaxHealth(),"Placing an imprint alone causes no fake damage outcome");
            var secondary=FamilyTestFixture.enemy(h);secondary.setPos(target.position().add(2.2,0,0));
            var field=cast(h,fixture,"fire_flame_pillar");for(int i=0;i<14;i++)field.tick();
            h.assertTrue(target.getHealth()<target.getMaxHealth()&&secondary.getHealth()<secondary.getMaxHealth()
                    &&!PowerMarks.has(actor,target,"fire"),"A real hit consumes one owned mark and chains outside the original column footprint");
            PowerCombat.clear(actor);target.discard();secondary.discard();
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=100,batch="class_job_firefieldgametests_95fba06203f9")
    public static void ashLeasesEndOnExitAndPreserveASeparatePotionOnCleanup(GameTestHelper h){
        var fixture=prepare(h);var actor=fixture.player;var target=FamilyTestFixture.enemy(h);target.setPos(actor.position().add(0,0,4));
        HunterAbilityRegistry.cast(actor,PowerAbilities.byId("fire_ash_veil").name());
        h.runAfterDelay(22,()->{
            h.assertTrue(target.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS)&&target.getHealth()==target.getMaxHealth(),"Ash applies a real owned blindness without invented damage");
            target.setPos(actor.position().add(0,0,9));
            h.runAfterDelay(2,()->{
                h.assertTrue(!target.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS),"Leaving the finite ash area releases its blindness");
                target.setPos(actor.position().add(0,0,4));
                h.runAfterDelay(22,()->{try(fixture){
                    h.assertTrue(target.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS),"Returning to a live field can be affected by another real pulse");
                    target.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.BLINDNESS,200,1));
                    PowerCombat.clear(actor);var external=target.getEffect(net.minecraft.world.effect.MobEffects.BLINDNESS);
                    h.assertTrue(external!=null&&external.getAmplifier()==1&&external.getDuration()>150,"Cleanup removes only the field's contribution and retains an external potion");
                    target.discard();h.succeed();
                }});
            });
        });
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_firefieldgametests_03bdc42d5f0e")
    public static void fireImmunityAndNativeFriendlyRulesRemainValidInsideAColumn(GameTestHelper h){
        try(var fixture=prepare(h);var ally=FamilyTestFixture.awakened(h)){
            var actor=fixture.player;var target=FamilyTestFixture.enemy(h);var field=cast(h,fixture,"fire_flame_pillar");
            fixture.state().party="fire_friends";ally.state().party="fire_friends";h.getLevel().addNewPlayer(ally.player);ally.player.setPos(target.position());
            var immune=EntityType.BLAZE.create(h.getLevel());h.assertTrue(immune!=null,"A fire-immune fixture exists");immune.setNoAi(true);immune.setNoGravity(true);immune.setPos(target.position());h.getLevel().addFreshEntity(immune);
            float friendlyHealth=ally.player.getHealth(),immuneHealth=immune.getHealth();for(int i=0;i<14;i++)field.tick();
            h.assertTrue(target.getHealth()<target.getMaxHealth()&&ally.player.getHealth()==friendlyHealth&&immune.getHealth()==immuneHealth,
                    "The same live column damages a hostile while excluding a native party ally and a fire-immune creature");
            PowerCombat.clear(actor);target.discard();immune.discard();
        }h.succeed();
    }
}
