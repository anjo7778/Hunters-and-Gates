package com.huntersandgates.test;

import com.huntersandgates.platform.PowerOperations;
import com.huntersandgates.platform.PowerRuntime;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.PowerAbilities;
import com.huntersandgates.power.PowerCombat;
import com.huntersandgates.power.PowerFamily;
import com.huntersandgates.power.PowerProfiles;
import com.huntersandgates.progression.PowerProgression;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;
import net.solocraft.util.CooldownManager;

/** Actual original paid sources and native vetoes; prepared, not executed.
 * Controlled legacy fixture certificates never earn redesigned Authority. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class RangedRuntimeRetirementGameTests {
    private static final String TWO_OWNERS="alpha2_ranged_familycontrolretirementpreservesanotheractualcaster";
    @BeforeBatch(batch=TWO_OWNERS) public static void prepareTwoNativeOwners(net.minecraft.server.level.ServerLevel level){PvpBatchFixture.enableSharedJobs(level);}
    @AfterBatch(batch=TWO_OWNERS) public static void restoreTwoNativeOwners(net.minecraft.server.level.ServerLevel level){PvpBatchFixture.restoreSharedJobs(level);}
    /** Explicit finite two-owner physics world, never exclusive-job acquisition evidence. */
    private static TestHunters prepareShared(GameTestHelper h){
        var f=TestHunters.awakened(h);
        try{
            f.qualifyUnrestrictedJob(h,"judgment");f.loadEmptyArchivedJobResearch(h);
            var portfolio=PowerProgression.get(f.player).orElseThrow();var old=portfolio.families().get("sans");
            var next=portfolio.progress("sans",old.preserveLegacy(PowerMastery.ADVANCED,old.legacyAbilities()));
            h.assertTrue(next.equals(portfolio)||PowerProgression.updatePlayer(f.player,portfolio.revision(),next),"Explicit controlled native job research");
            f.player.setPos(h.absoluteVec(new net.minecraft.world.phys.Vec3(8.5,2,8.5)));f.player.setYRot(0);f.player.setXRot(0);f.player.setNoGravity(true);
            h.getLevel().addNewPlayer(f.player);for(int i=0;i<61;i++)f.player.tick();f.state().Intelligence=100;
            PowerProfiles.ensureAwakening(f.player);f.state().MP=HunterMana.maximum(f.player);return f;
        }catch(RuntimeException|Error failure){try{f.close();}catch(RuntimeException|Error cleanup){failure.addSuppressed(cleanup);}throw failure;}
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="alpha2_ranged_familycontrolretirementpreservesanotheractualcaster")
    public static void familyControlRetirementPreservesAnotherActualCaster(GameTestHelper h){
        try(var f=prepareShared(h);
            var other=prepareShared(h)){
            var first=FormationGameTests.enemy(h);
            var second=h.spawnWithNoFreeWill(EntityType.HUSK,new net.minecraft.core.BlockPos(18,2,8));
            other.player.setPos(h.absoluteVec(new net.minecraft.world.phys.Vec3(12.5,2,8.5)));
            other.player.setYRot(-90);other.player.setXRot(0);
            try{
                var ability=PowerAbilities.byId("sans_blue_soul");
                h.assertTrue(HunterAbilityRegistry.cast(f.player,ability.name())&&HunterAbilityRegistry.cast(other.player,ability.name())
                                &&PowerOperations.controlled(first,"blue_soul")&&PowerOperations.controlled(second,"blue_soul"),
                        "Two original casters pay for independent native gravity controls");
                var firstMarkers=h.getLevel().getEntitiesOfClass(com.huntersandgates.entity.PowerEffectEntity.class,
                        first.getBoundingBox().inflate(2),e->e.ownedBy(f.player)&&e.style()==com.huntersandgates.entity.PowerEffectEntity.SOUL_STATE);
                var secondMarkers=h.getLevel().getEntitiesOfClass(com.huntersandgates.entity.PowerEffectEntity.class,
                        second.getBoundingBox().inflate(2),e->e.ownedBy(other.player)&&e.style()==com.huntersandgates.entity.PowerEffectEntity.SOUL_STATE);
                h.assertTrue(firstMarkers.size()==1&&secondMarkers.size()==1,"Both original control markers are present");
                var otherSession=PowerCombat.castSession(other.player);double paid=HunterMana.current(f.player);
                try(var held=PowerCombat.retireFamilySession(f.player,PowerFamily.SANS).orElseThrow()){
                    h.assertTrue(PowerOperations.retireFamily(f.player,PowerFamily.SANS)>=1
                                    &&!PowerOperations.controlled(first,"blue_soul")&&firstMarkers.getFirst().isRemoved()
                                    &&PowerOperations.controlled(second,"blue_soul")&&!secondMarkers.getFirst().isRemoved(),
                            "Original control recovery releases only the retiring caster, retaining the other's physical source");
                    h.assertTrue(HunterMana.current(f.player)==paid&&PowerCombat.isCurrentSession(other.player,otherSession),
                            "Retirement refunds no paid cast and preserves the other actor's session");
                }
            }finally{PowerCombat.clear(f.player);PowerCombat.clear(other.player);first.discard();second.discard();}
        }
        h.succeed();
    }

    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=110,batch="alpha2_ranged_originalpaidstatusremovalvetostayspendingandretainsforeigncontribution")
    public static void originalPaidStatusRemovalVetoStaysPendingAndRetainsForeignContribution(GameTestHelper h){
        // The native class model has no independent Fire job or Ash Veil
        // entitlement. Exercise the same original owned-status retirement
        // through a real Frost selection and its paid winter-domain slowness.
        var fixture=FamilyTestFixture.awakened(h);fixture.qualifyNativeJobIdentity(h,"frost");var actor=fixture.player;
        actor.setPos(h.absoluteVec(new net.minecraft.world.phys.Vec3(8.5,2,8.5)));actor.setYRot(0);actor.setXRot(0);actor.setNoGravity(true);
        h.getLevel().addNewPlayer(actor);for(int i=0;i<61;i++)actor.tick();fixture.state().Intelligence=100;
        var target=FamilyTestFixture.enemy(h);target.setPos(actor.position().add(0,0,3));
        var family=PowerFamily.fromId("ice").orElseThrow();String id="monarch_frost_domain";
        var portfolio=PowerProgression.get(actor).orElseThrow();var old=portfolio.families().get("ice");
        var next=portfolio.progress("ice",old.preserveLegacy(PowerMastery.TRANSCENDENT,old.legacyAbilities()));
        if(!next.equals(portfolio))h.assertTrue(PowerProgression.updatePlayer(actor,portfolio.revision(),next),"Original legacy fixture admits its actual native Frost technique");
        PowerProfiles.ensureAwakening(actor);fixture.state().MP=HunterMana.maximum(actor);CooldownManager.set(actor,"mana_refresh",12000);
        AbilityCooldowns.clear(actor,"huntersgates",id);
        boolean[] veto={false},started={false},closed={false};PowerCombat.FamilyRetirement[] held={null};
        Consumer<MobEffectEvent.Remove> removal=event->{if(veto[0]&&event.getEntity()==target)event.setCanceled(true);};
        Object[] addedHolder={null};
        Runnable cleanup=()->{
            if(closed[0])return;closed[0]=true;veto[0]=false;
            NeoForge.EVENT_BUS.unregister(removal);if(addedHolder[0]!=null)NeoForge.EVENT_BUS.unregister(addedHolder[0]);
            if(held[0]!=null){held[0].close();held[0]=null;}
            try{PowerCombat.clear(actor);target.discard();}finally{fixture.close();}
        };
        h.testInfo.addListener(new GameTestListener(){
            @Override public void testStructureLoaded(GameTestInfo test){}
            @Override public void testPassed(GameTestInfo test,GameTestRunner runner){cleanup.run();}
            @Override public void testFailed(GameTestInfo test,GameTestRunner runner){cleanup.run();}
            @Override public void testAddedForRerun(GameTestInfo oldTest,GameTestInfo newTest,GameTestRunner runner){cleanup.run();}
        });
        Consumer<MobEffectEvent.Added> added=event->{
            if(started[0]||event.getEntity()!=target||event.getEffectSource()!=actor
                    ||!event.getEffectInstance().getEffect().equals(MobEffects.MOVEMENT_SLOWDOWN))return;
            started[0]=true;h.runAfterDelay(1,()->{
                try{
                    double paid=HunterMana.current(actor);var session=PowerCombat.castSession(actor);
                    held[0]=PowerCombat.retireFamilySession(actor,family).orElseThrow();veto[0]=true;
                    h.assertTrue(PowerRuntime.retireFamily(actor,family)==PowerRuntime.StatusRelease.PENDING
                                    &&target.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),
                            "A real native removal veto remains physically present and cannot be certified as settled");
                    var foreign=new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,60,2);
                    h.assertTrue(target.addEffect(foreign,target),"An actual independent native foreign contribution enters during pending cleanup");
                    veto[0]=false;
                    h.runAfterDelay(12,()->{
                        try{
                            var current=target.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
                            h.assertTrue(PowerRuntime.retireFamily(actor,family)!=PowerRuntime.StatusRelease.PENDING
                                            &&current!=null&&current.getAmplifier()==2
                                            &&!((CompoundTag)current.save()).contains("hidden_effect",Tag.TAG_COMPOUND),
                                    "Original settlement retries preserve the foreign carrier and remove the old owned hidden contribution");
                            h.assertTrue(HunterMana.current(actor)==paid&&PowerCombat.isCurrentSession(actor,session)
                                            &&AbilityCooldowns.isOnCooldown(actor,"huntersgates",id),
                                    "Settlement does not refund payment, reset cooldown or replace the actor session");
                            cleanup.run();h.succeed();
                        }catch(RuntimeException|Error failure){cleanup.run();throw failure;}
                    });
                }catch(RuntimeException|Error failure){cleanup.run();throw failure;}
            });
        };
        addedHolder[0]=added;NeoForge.EVENT_BUS.addListener(MobEffectEvent.Remove.class,removal);NeoForge.EVENT_BUS.addListener(MobEffectEvent.Added.class,added);
        try{h.assertTrue(HunterAbilityRegistry.cast(actor,PowerAbilities.byId(id).name()),"The genuine original registry casts its paid native source");}
        catch(RuntimeException|Error failure){cleanup.run();throw failure;}
    }
}
