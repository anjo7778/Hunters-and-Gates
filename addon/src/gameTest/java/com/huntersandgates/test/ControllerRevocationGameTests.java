package com.huntersandgates.test;

import com.huntersandgates.families.sans.MonarchJudgmentDomain;
import com.huntersandgates.platform.*;
import com.huntersandgates.platform.extensions.FamilyConstructs;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.PowerProgression;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Husk;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

/** Real earned Soul Warden retaliation proves the same shared controller reservation/cancellation boundary; retired Earth fields grant no class entitlement. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class ControllerRevocationGameTests {
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_controllerrevocationgametests_223637e39f42")
    public static void exactControllerDiscardDuringDamageCannotCreatePostCleanupControl(GameTestHelper h){cancelDuringHit(h,false);}
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="class_job_controllerrevocationgametests_595de1c393ea")
    public static void ownerControllerClearDuringDamageCannotContinueTheRemainingVictims(GameTestHelper h){cancelDuringHit(h,true);}
    private static void cancelDuringHit(GameTestHelper h,boolean clearOwner){
        try(var fixture=prepare(h);var lineage=com.huntersandgates.test.monarch.MonarchLineageFixture.prepare(fixture.player,com.huntersandgates.monarch.MonarchTechniques.JUDGMENT_DOMAIN)){
            var actor=fixture.player;var first=FamilyTestFixture.enemy(h);
            first.setPos(actor.position().add(0,0,3));
            Husk second=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(10,2,13));second.setNoAi(true);second.setNoGravity(true);
            var fields=new MonarchJudgmentDomain[1];boolean[] canceled={false};
            Consumer<LivingDamageEvent.Post> cancel=event->{if(event.getEntity()==first&&event.getSource().getEntity()==actor&&!canceled[0]){
                canceled[0]=true;if(clearOwner)FamilyConstructs.clear(actor);else fields[0].discard();
            }};
            double mana=HunterMana.current(actor);
            HunterAbilityRegistry.cast(actor,PowerAbilities.byId(com.huntersandgates.monarch.MonarchTechniques.JUDGMENT_DOMAIN).name());
            fields[0]=h.getLevel().getEntitiesOfClass(MonarchJudgmentDomain.class,actor.getBoundingBox().inflate(20),f->f.ownedBy(actor)).getFirst();
            // A retained active class controller must retaliate only after actual
            // native harm. Preserve the original two hostile positions and
            //32tick observation; no receipt or verdict is injected.
            actor.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200);actor.setHealth(200);
            h.assertTrue(com.huntersandgates.test.monarch.MonarchLineageFixture.hostileHit(actor,first,12)>=4
                            &&com.huntersandgates.test.monarch.MonarchLineageFixture.hostileHit(actor,second,12)>=4,
                    "Two real hostile native hits arm actual ordered retaliation with its authored control threshold");
            float secondHp=second.getHealth();NeoForge.EVENT_BUS.addListener(LivingDamageEvent.Post.class,cancel);
            try{for(int tick=0;tick<32&&!fields[0].isRemoved();tick++)fields[0].tick();}
            finally{NeoForge.EVENT_BUS.unregister(cancel);}
            h.assertTrue(canceled[0]&&first.getHealth()<first.getMaxHealth()&&HunterMana.current(actor)<mana,"The initially admitted paid damage remains real");
            h.assertTrue(fields[0].isRemoved()&&!fields[0].leaseValid()&&!PowerOperations.controlled(first,"root")&&!PowerOperations.controlled(first,"blue_soul")
                    &&second.getHealth()==secondHp&&PowerCombat.activeConstructs(actor)==0,
                    "Closed source leases deny later controls/hits after exact-source or owner-controller cleanup");
            first.discard();second.discard();PowerCombat.clear(actor);
        }h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=60,batch="class_job_controllerrevocationgametests_7620cff1fb47")
    public static void sourceRetiredInsideWorldJoinCannotEscapeItsPendingReservation(GameTestHelper h){
        try(var fixture=prepare(h);var lineage=com.huntersandgates.test.monarch.MonarchLineageFixture.prepare(fixture.player,com.huntersandgates.monarch.MonarchTechniques.JUDGMENT_DOMAIN)){
            var actor=fixture.player;var target=FamilyTestFixture.enemy(h);double mana=HunterMana.current(actor);int[] joins={0};
            Consumer<EntityJoinLevelEvent> cancel=event->{if(event.getEntity() instanceof MonarchJudgmentDomain field&&field.ownedBy(actor)){joins[0]++;FamilyConstructs.clear(actor);}};
            NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class,cancel);
            try{HunterAbilityRegistry.cast(actor,PowerAbilities.byId(com.huntersandgates.monarch.MonarchTechniques.JUDGMENT_DOMAIN).name());}
            finally{NeoForge.EVENT_BUS.unregister(cancel);}
            h.assertTrue(joins[0]==1&&PowerCombat.activeConstructs(actor)==0&&HunterMana.current(actor)==mana
                    &&!AbilityCooldowns.isOnCooldown(actor,"huntersgates",com.huntersandgates.monarch.MonarchTechniques.JUDGMENT_DOMAIN),"A retired pending source creates no paid allocation or capacity leak");
            h.assertTrue(h.getLevel().getEntitiesOfClass(MonarchJudgmentDomain.class,actor.getBoundingBox().inflate(20),f->f.ownedBy(actor)&&!f.isRemoved()).isEmpty(),"No live unowned field escapes world admission");
            HunterAbilityRegistry.cast(actor,PowerAbilities.byId(com.huntersandgates.monarch.MonarchTechniques.JUDGMENT_DOMAIN).name());
            h.assertTrue(PowerCombat.activeConstructs(actor)==1&&HunterMana.current(actor)<mana,"A later genuine source still admits normally");
            target.discard();PowerCombat.clear(actor);
        }h.succeed();
    }
    private static FamilyTestFixture prepare(GameTestHelper h){
        var fixture=FamilyTestFixture.formationArena(h,PowerMastery.BEGINNER);
        try{
            fixture.qualifyNativeJob(h,com.huntersandgates.monarch.MonarchTechniques.JUDGMENT_MANIFESTATION);
            PowerProfiles.ensureAwakening(fixture.player);fixture.state().MP=HunterMana.maximum(fixture.player);return fixture;
        }catch(RuntimeException|Error failure){try{fixture.close();}catch(RuntimeException|Error cleanup){failure.addSuppressed(cleanup);}throw failure;}
    }
}
