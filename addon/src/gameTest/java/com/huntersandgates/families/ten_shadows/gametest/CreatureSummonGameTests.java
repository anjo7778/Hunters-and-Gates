package com.huntersandgates.families.ten_shadows.gametest;

import com.huntersandgates.test.FamilyTestFixture;

import com.huntersandgates.entity.PowerSummonEntity;
import com.huntersandgates.platform.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class CreatureSummonGameTests {
    private static FamilyTestFixture prepare(GameTestHelper h){
        var fixture=FamilyTestFixture.formationArena(h,PowerMastery.ADVANCED);var actor=fixture.player;PowerProfiles.assignForTest(actor,PowerFamily.fromId("ten_shadows").orElseThrow());
        var p=PowerProgression.get(actor).orElseThrow();var old=p.families().get("ten_shadows");var next=p.progress("ten_shadows",old.preserveLegacy(PowerMastery.ADVANCED,old.legacyAbilities()));
        if(!next.equals(p)&&!PowerProgression.updatePlayer(actor,p.revision(),next))throw new AssertionError("Cannot seed existing summon mastery");
        PowerProfiles.ensureAwakening(actor);fixture.state().MP=HunterMana.maximum(actor);return fixture;
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=90,batch="class_job_creaturesummongametests_25610884dbb3")
    public static void leasedAnimatedHoundsDealAttributedDamageAndNeverBecomePermanentPets(GameTestHelper h){
        var fixture=prepare(h);var actor=fixture.player;var target=FamilyTestFixture.enemy(h);double mana=HunterMana.current(actor);
        HunterAbilityRegistry.cast(actor,PowerAbilities.byId("ten_shadows_1").name());
        var pack=h.getLevel().getEntitiesOfClass(PowerSummonEntity.class,actor.getBoundingBox().inflate(16),p->p.ownedBy(actor));
        h.assertTrue(pack.size()==2&&pack.stream().allMatch(p->p.model().equals("wolf")&&!p.getType().canSerialize())&&pack.stream().map(PowerSummonEntity::variant).distinct().count()==2&&HunterMana.current(actor)<mana,
                "The native paid skill creates exactly two attackable unsaved licensed creatures");
        h.runAfterDelay(35,()->{try(fixture){
            h.assertTrue(target.getHealth()<target.getMaxHealth()&&target.getLastHurtByMob()==actor,
                    "The bounded controller moves its actual creatures and attributes useful combat damage to their existing Hunter");
            h.assertTrue(pack.stream().allMatch(p->p.ownedBy(actor)&&!com.huntersandgates.integration.NativeHunterAccess.isValidTarget(actor,p)),"Summons remain protected from their own Hunter");
            PowerCombat.clear(actor);h.assertTrue(pack.stream().allMatch(p->p.isRemoved()),"Ending the lease removes every summoned body and its runtime controller");target.discard();h.succeed();
        }});
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=90,batch="class_job_creaturesummongametests_854102f64bed")
    public static void animatedDeerPrioritizesTheMostWoundedNativePartyAlly(GameTestHelper h){
        var fixture=prepare(h);var ally=FamilyTestFixture.awakened(h);var actor=fixture.player;fixture.state().party="deer_support";ally.state().party="deer_support";
        ally.player.setPos(actor.position().add(2,0,0));ally.player.setNoGravity(true);h.getLevel().addNewPlayer(ally.player);for(int i=0;i<61;i++)ally.player.tick();
        actor.setHealth(14);ally.player.setHealth(2);float before=ally.player.getHealth();
        HunterAbilityRegistry.cast(actor,PowerAbilities.byId("ten_shadows_round_deer").name());
        var deer=h.getLevel().getEntitiesOfClass(PowerSummonEntity.class,actor.getBoundingBox().inflate(16),p->p.ownedBy(actor));
        h.assertTrue(deer.size()==1&&deer.getFirst().model().equals("stag")&&deer.getFirst().getBbHeight()>2,"A properly sized attackable stag keeps its original antler silhouette");
        h.runAfterDelay(25,()->{try(fixture;ally){
            h.assertTrue(ally.player.getHealth()>before&&PowerRuntime.activeCount(actor)==1,"The finite support summon recovers the wounded eligible teammate");
            var body=deer.getFirst();body.hurt(body.damageSources().genericKill(),10000);
            h.assertTrue(body.isRemoved()&&h.getLevel().getEntitiesOfClass(ItemEntity.class,body.getBoundingBox().inflate(2)).isEmpty(),"Defeated temporary creatures disappear before native or vanilla reward/drop payouts");
            PowerCombat.clear(actor);h.succeed();
        }});
    }
}
