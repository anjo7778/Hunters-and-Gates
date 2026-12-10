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

/** Native regression for lead-owned SC-008, using real separately paid actors. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeDecoySafetyGameTests {
    @GameTest(batch="decoy_capacity",template="formation_arena",setupTicks=4,timeoutTicks=160)
    public static void realImageBodiesShareOwnerAndRegionalConstructCapacity(GameTestHelper helper){
        var fixtures=new ArrayList<FamilyTestFixture>();
        try{
            var scene=illusionOwner(helper);fixtures.add(scene);
            HunterAbilityRegistry.cast(scene.player,PowerAbilities.byId("illusions_1").name());
            helper.assertTrue(PowerCombat.activeConstructs(scene.player)==3&&!PowerCombat.constructBudget(scene.player,10),
                    "Three real paid image bodies occupy three of the existing twelve owner slots");
            PowerCombat.clear(scene.player);
            var capped=illusionOwner(helper);fixtures.add(capped);
            for(int i=0;i<12;i++)body(helper,capped,i);
            double cappedMana=HunterMana.current(capped.player);
            HunterAbilityRegistry.cast(capped.player,PowerAbilities.byId("illusions_1").name());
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
            HunterAbilityRegistry.cast(paid.player,PowerAbilities.byId("illusions_1").name());
            helper.assertTrue(HunterMana.current(paid.player)<paidMana&&PowerCombat.activeConstructs(paid.player)==3,
                    "At252 regional native bodies a real paid three-image cast fills slots253 through255");
            var filler=FamilyTestFixture.awakened(helper);fixtures.add(filler);filler.player.setPos(scene.player.position());
            if(!filler.player.isAddedToLevel())helper.getLevel().addNewPlayer(filler.player);body(helper,filler,0);
            var denied=illusionOwner(helper);fixtures.add(denied);double mana=HunterMana.current(denied.player);
            helper.assertTrue(!PowerCombat.constructBudget(denied.player,1),"The existing regional256 limit is full including images");
            HunterAbilityRegistry.cast(denied.player,PowerAbilities.byId("illusions_1").name());
            helper.assertTrue(HunterMana.current(denied.player)==mana&&PowerCombat.activeConstructs(denied.player)==0,
                    "A full regional budget cannot admit unpaid or paid excess image bodies");
            PowerCombat.clear(filler.player);PowerCombat.clear(paid.player);
            HunterAbilityRegistry.cast(denied.player,PowerAbilities.byId("illusions_1").name());
            helper.assertTrue(HunterMana.current(denied.player)<mana&&PowerCombat.activeConstructs(denied.player)==3,
                    "Releasing the exact earlier sources restores capacity for an actual paid positive control");
        }finally{for(var fixture:fixtures){PowerCombat.clear(fixture.player);fixture.close();}}
        helper.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=60,batch="class_job_nativedecoysafetygametests_91cf89f0ca73")
    public static void canceledImageWorldAdmissionReleasesEveryReservationAndPaysNothing(GameTestHelper helper){
        try(var fixture=illusionOwner(helper)){
            double mana=HunterMana.current(fixture.player);int[] canceled={0};
            Consumer<EntityJoinLevelEvent> deny=event->{if(event.getEntity() instanceof PowerDecoyEntity image&&image.ownerId().equals(fixture.player.getUUID())){canceled[0]++;event.setCanceled(true);}};
            NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class,deny);
            try{HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId("illusions_1").name());}
            finally{NeoForge.EVENT_BUS.unregister(deny);}
            helper.assertTrue(canceled[0]==3&&PowerCombat.activeConstructs(fixture.player)==0&&HunterMana.current(fixture.player)==mana
                    &&!net.solocraft.api.AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates","illusions_1"),"Native canceled joins release all pending image bodies without a charge or cooldown");
            HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId("illusions_1").name());
            helper.assertTrue(HunterMana.current(fixture.player)<mana&&PowerCombat.activeConstructs(fixture.player)==3,"After veto removal one actual paid image cast is still usable");
        }helper.succeed();
    }
    private static FamilyTestFixture illusionOwner(GameTestHelper helper){
        var fixture=FamilyTestFixture.formationArena(helper,PowerMastery.BEGINNER);
        PowerProfiles.assignForTest(fixture.player,PowerFamily.fromId("illusions").orElseThrow());return fixture;
    }
    private static void body(GameTestHelper helper,FamilyTestFixture owner,int slot){
        var body=PowerConstructEntity.create(owner.player,PowerFamily.SANS,"bone_barrage",PowerConstructEntity.BONE,owner.player.getEyePosition(),new Vec3(0,0,1),0,slot);
        helper.assertTrue(!body.isRemoved()&&helper.getLevel().addFreshEntity(body),"Independent capacity fixture admits one real zero-damage native body");
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=60,batch="class_job_nativedecoysafetygametests_e5b12a4e9c9a")
    public static void damagingAnotherPlayersNativeImageCannotProduceMasteryEvidence(GameTestHelper helper) {
        try(var attacker=FamilyTestFixture.formationArena(helper,PowerMastery.BEGINNER);
                var owner=FamilyTestFixture.awakened(helper)) {
            PowerProfiles.assignForTest(attacker.player,PowerFamily.fromId("soul_manipulation").orElseThrow());
            owner.player.setPos(attacker.player.position().add(0,0,8));owner.player.setNoGravity(true);
            helper.getLevel().addNewPlayer(owner.player);for(int i=0;i<61;i++)owner.player.tick();
            PowerProfiles.assignForTest(owner.player,PowerFamily.fromId("illusions").orElseThrow());
            owner.state().MP=HunterMana.maximum(owner.player);double mana=HunterMana.current(owner.player);
            HunterAbilityRegistry.cast(owner.player,PowerAbilities.byId("illusions_1").name());
            helper.assertTrue(HunterMana.current(owner.player)<mana,"The separate actual owner pays for its native images");
            var images=helper.getLevel().getEntitiesOfClass(PowerDecoyEntity.class,owner.player.getBoundingBox().inflate(8),
                    image->image.ownerId().equals(owner.player.getUUID()));
            helper.assertTrue(images.size()==3,"Native image owner admits the original three attackable bodies");
            var image=images.stream().min(Comparator.comparingDouble(attacker.player::distanceToSqr)).orElseThrow();
            var aim=image.getEyePosition().subtract(attacker.player.getEyePosition());
            attacker.player.setYRot((float)Math.toDegrees(Math.atan2(-aim.x,aim.z)));
            attacker.player.setXRot((float)-Math.toDegrees(Math.atan2(aim.y,Math.hypot(aim.x,aim.z))));
            helper.assertTrue(NativeHunterAccess.isValidTarget(attacker.player,image),"The native hostile-image interaction is actually admitted");
            HunterAbilityRegistry.cast(attacker.player,PowerAbilities.byId("soul_manipulation_1").name());
            helper.assertTrue(!image.isAlive(),"A paid original Soul Tether damages the actually aimed closest native image; selected="+image.getId()+" remaining="+images.stream().filter(PowerDecoyEntity::isAlive).count());
            var progress=PowerProgression.get(attacker.player).orElseThrow().families().get("soul_manipulation");
            helper.assertTrue(progress.earned()==PowerMastery.BEGINNER&&progress.evidence().isEmpty(),
                    "An actual image hit/kill must not be a useful mastery victim: "+progress);
        }
        helper.succeed();
    }
}
