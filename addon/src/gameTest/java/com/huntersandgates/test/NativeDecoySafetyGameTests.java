package com.huntersandgates.test;

import com.huntersandgates.entity.PowerDecoyEntity;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.test.FamilyTestFixture;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;
import java.util.*;
import java.util.function.Consumer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import com.huntersandgates.entity.PowerConstructEntity;
import net.minecraft.world.phys.Vec3;

/** Images are retired as class skills. Explicit zero-damage image bodies below
 * are engine-only fixtures for the existing shared capacity/temporary-victim
 * boundary, never evidence of an obtainable or paid illusion class ability.
 * Native registry payment/admission uses the actual ordinary Mage projectile. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeDecoySafetyGameTests {
    @GameTest(batch="decoy_capacity",template="formation_arena",setupTicks=4,timeoutTicks=160)
    public static void engineImageBodiesShareCapacityWithoutGrantingRetiredClassSkills(GameTestHelper helper){
        var fixtures=new ArrayList<FamilyTestFixture>();
        try{
            var scene=illusionOwner(helper);fixtures.add(scene);
            denyRetired(helper,scene);images(helper,scene);
            helper.assertTrue(PowerCombat.activeConstructs(scene.player)==3&&!PowerCombat.constructBudget(scene.player,10),
                    "Three explicit engine image bodies occupy three of the existing twelve owner slots");
            PowerCombat.clear(scene.player);
            var capped=illusionOwner(helper);fixtures.add(capped);
            for(int i=0;i<12;i++)body(helper,capped,i);
            double cappedMana=HunterMana.current(capped.player);
            denyRetired(helper,capped);var excess=PowerDecoyEntity.create(capped.player,capped.player.position(),120);helper.assertTrue(excess.isRemoved(),"A full owner budget refuses even an engine image fixture");
            helper.assertTrue(HunterMana.current(capped.player)==cappedMana&&!net.solocraft.api.AbilityCooldowns.isOnCooldown(capped.player,"huntersgates","illusions_1")
                    &&PowerCombat.activeConstructs(capped.player)==12,"A full native owner budget denies images without payment or a new body");
            PowerCombat.clear(capped.player);
            // Explicit independent capacity setup: genuine admitted native bodies,
            // with no manufactured budget counters, damage or mastery witnesses.
            for(int group=0;group<21;group++){
                var owner=FamilyTestFixture.awakened(helper);fixtures.add(owner);owner.player.setPos(scene.player.position());
                if(!owner.player.isAddedToLevel())helper.getLevel().addNewPlayer(owner.player);
                for(int i=0;i<12;i++)body(helper,owner,i);
            }
            var paid=illusionOwner(helper);fixtures.add(paid);
            double paidMana=HunterMana.current(paid.player);
            images(helper,paid);
            helper.assertTrue(HunterMana.current(paid.player)==paidMana&&PowerCombat.activeConstructs(paid.player)==3,
                    "At252 regional native bodies three explicit engine image bodies fills slots253 through255");
            var filler=FamilyTestFixture.awakened(helper);fixtures.add(filler);filler.player.setPos(scene.player.position());
            if(!filler.player.isAddedToLevel())helper.getLevel().addNewPlayer(filler.player);body(helper,filler,0);
            var denied=illusionOwner(helper);fixtures.add(denied);double mana=HunterMana.current(denied.player);
            helper.assertTrue(!PowerCombat.constructBudget(denied.player,1),"The existing regional256 limit is full including images");
            denyRetired(helper,denied);
            helper.assertTrue(HunterMana.current(denied.player)==mana&&PowerCombat.activeConstructs(denied.player)==0,
                    "A full regional budget cannot admit excess image bodies");
            PowerCombat.clear(filler.player);PowerCombat.clear(paid.player);
            images(helper,denied);
            helper.assertTrue(HunterMana.current(denied.player)==mana&&PowerCombat.activeConstructs(denied.player)==3,
                    "Releasing the exact earlier sources restores capacity for an explicit engine positive control");
        }finally{for(var fixture:fixtures){PowerCombat.clear(fixture.player);fixture.close();}}
        helper.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=60,batch="class_job_nativedecoysafetygametests_91cf89f0ca73")
    public static void canceledNativeMageAdmissionPaysNothingAndRetiredImagesNeverJoin(GameTestHelper helper){
        try(var fixture=illusionOwner(helper)){
            helper.assertTrue(net.solocraft.api.hunter.HunterClassRegistry.assign(fixture.player,net.solocraft.api.hunter.HunterClassRegistry.COMBAT_MAGE),"Actual ordinary native Mage fixture");
            fixture.state().Level=1;fixture.state().prevLevel=1;PowerProfiles.ensureAwakening(fixture.player);fixture.state().MP=HunterMana.maximum(fixture.player);
            double mana=HunterMana.current(fixture.player);int[] canceled={0},imageJoins={0};
            Consumer<EntityJoinLevelEvent> deny=event->{
                if(event.getEntity() instanceof PowerDecoyEntity image&&image.ownerId().equals(fixture.player.getUUID()))imageJoins[0]++;
                if(event.getEntity() instanceof PowerConstructEntity projectile&&projectile.ownedBy(fixture.player)&&projectile.sourceAbility().equals("fire_1")){canceled[0]++;event.setCanceled(true);}
            };
            NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class,deny);
            try{denyRetired(helper,fixture);HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId("fire_1").name());}
            finally{NeoForge.EVENT_BUS.unregister(deny);}
            helper.assertTrue(imageJoins[0]==0&&canceled[0]==1&&PowerCombat.activeConstructs(fixture.player)==0&&HunterMana.current(fixture.player)==mana
                    &&!net.solocraft.api.AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates","fire_1"),"Retired images never join; one vetoed actual Mage projectile releases its reservation without charge/cooldown");
            HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId("fire_1").name());
            helper.assertTrue(HunterMana.current(fixture.player)==mana-HunterMana.cost(fixture.player,PowerAbilities.byId("fire_1").cost())&&PowerCombat.activeConstructs(fixture.player)==1,
                    "After veto removal one genuinely paid native Mage projectile remains usable");
        }helper.succeed();
    }
    private static FamilyTestFixture illusionOwner(GameTestHelper helper){
        var fixture=FamilyTestFixture.formationArena(helper,PowerMastery.BEGINNER);
        return fixture;
    }
    private static void denyRetired(GameTestHelper helper,FamilyTestFixture fixture){
        var retired=PowerAbilities.byId("illusions_1");NativeHunterAccess.learn(fixture.player,retired.name());
        var before=fixture.state().serializeNBT(fixture.player.registryAccess()).copy();int bodies=PowerCombat.activeConstructs(fixture.player);
        HunterAbilityRegistry.cast(fixture.player,retired.name());
        helper.assertTrue(fixture.state().serializeNBT(fixture.player.registryAccess()).equals(before)&&PowerCombat.activeConstructs(fixture.player)==bodies
                        &&!net.solocraft.api.AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates","illusions_1"),"A copied retired image entry never changes native payment, cooldown or construct capacity");
        NativeHunterAccess.forget(fixture.player,retired.name());
    }
    private static void images(GameTestHelper helper,FamilyTestFixture owner){
        for(int i=0;i<3;i++){var image=PowerDecoyEntity.create(owner.player,owner.player.position().add(i-1,0,1),120);
            helper.assertTrue(!image.isRemoved()&&helper.getLevel().addFreshEntity(image),"One explicit zero-damage engine image body occupies its real shared slot");}
    }
    private static void body(GameTestHelper helper,FamilyTestFixture owner,int slot){
        var body=PowerConstructEntity.create(owner.player,PowerFamily.SANS,"bone_barrage",PowerConstructEntity.BONE,owner.player.getEyePosition(),new Vec3(0,0,1),0,slot);
        helper.assertTrue(!body.isRemoved()&&helper.getLevel().addFreshEntity(body),"Independent capacity fixture admits one real zero-damage native body");
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=60,batch="class_job_nativedecoysafetygametests_e5b12a4e9c9a")
    public static void actualMageDamageAgainstEngineImagesCannotReviveArchivedResearch(GameTestHelper helper) {
        var attacker=FamilyTestFixture.formationArena(helper,PowerMastery.BEGINNER);var owner=FamilyTestFixture.awakened(helper);
        try {
            helper.assertTrue(net.solocraft.api.hunter.HunterClassRegistry.assign(attacker.player,net.solocraft.api.hunter.HunterClassRegistry.COMBAT_MAGE),"Actual ordinary Mage owns this damaging cast");
            attacker.state().Level=1;attacker.state().prevLevel=1;PowerProfiles.ensureAwakening(attacker.player);
            var archive=com.huntersandgates.progression.PowerPortfolioNbt.write(com.huntersandgates.progression.PowerPortfolio.EMPTY.acquire("soul_manipulation"));
            attacker.player.setData(PowerProfiles.FAMILY,"1:soul_manipulation");attacker.player.setData(PowerProfiles.PROGRESSION,archive.copy());
            owner.player.setPos(attacker.player.position().add(0,0,8));owner.player.setNoGravity(true);
            helper.getLevel().addNewPlayer(owner.player);for(int i=0;i<61;i++)owner.player.tick();
            denyRetired(helper,owner);
            owner.state().MP=HunterMana.maximum(owner.player);double mana=HunterMana.current(owner.player);
            images(helper,owner);
            helper.assertTrue(HunterMana.current(owner.player)==mana,"Explicit engine image setup neither charges nor claims a class skill");
            var images=helper.getLevel().getEntitiesOfClass(PowerDecoyEntity.class,owner.player.getBoundingBox().inflate(8),
                    image->image.ownerId().equals(owner.player.getUUID()));
            helper.assertTrue(images.size()==3,"Native image owner admits the original three attackable bodies");
            var image=images.stream().min(Comparator.comparingDouble(attacker.player::distanceToSqr)).orElseThrow();
            var aim=image.getEyePosition().subtract(attacker.player.getEyePosition());
            attacker.player.setYRot((float)Math.toDegrees(Math.atan2(-aim.x,aim.z)));
            attacker.player.setXRot((float)-Math.toDegrees(Math.atan2(aim.y,Math.hypot(aim.x,aim.z))));
            helper.assertTrue(NativeHunterAccess.isValidTarget(attacker.player,image),"The native hostile-image interaction is actually admitted");
            attacker.state().MP=HunterMana.maximum(attacker.player);double before=HunterMana.current(attacker.player);
            HunterAbilityRegistry.cast(attacker.player,PowerAbilities.byId("fire_1").name());
            helper.assertTrue(HunterMana.current(attacker.player)==before-HunterMana.cost(attacker.player,PowerAbilities.byId("fire_1").cost())
                            &&net.solocraft.api.AbilityCooldowns.isOnCooldown(attacker.player,"huntersgates","fire_1"),"The actual ordinary Mage pays for its native projectile");
            helper.runAfterDelay(12,()->{try(attacker;owner){
                helper.assertTrue(!image.isAlive(),"The actual aimed paid Mage projectile damages the closest engine image");
                helper.assertTrue(PowerProgression.get(attacker.player).isEmpty()&&archive.equals(attacker.player.getData(PowerProfiles.PROGRESSION))
                                &&attacker.player.getData(PowerProfiles.FAMILY).equals("1:soul_manipulation"),"Temporary image damage cannot create progression or revive/rewrite the complete old research archive");
                helper.succeed();
            }});
        }catch(RuntimeException|Error failure){try{attacker.close();}finally{owner.close();}throw failure;}
    }
}
