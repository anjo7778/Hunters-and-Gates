package com.huntersandgates.families.dragon.gametest;

import com.huntersandgates.families.dragon.BreathSweepController;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.PowerProgression;
import com.huntersandgates.test.FamilyTestFixture;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class BreathSweepGameTests {
    private static final String SWEEP = "dragon_breath_sweep";
    private static FamilyTestFixture dragon(GameTestHelper helper) {
        var fixture=FamilyTestFixture.formationArena(helper,PowerMastery.BEGINNER);
        PowerProfiles.assignForTest(fixture.player,PowerFamily.fromId("dragon").orElseThrow());
        var portfolio=PowerProgression.get(fixture.player).orElseThrow();var prior=portfolio.families().get("dragon");
        var next=portfolio.progress("dragon",prior.preserveLegacy(PowerMastery.ADVANCED,prior.legacyAbilities()));
        helper.assertTrue(next.equals(portfolio)||PowerProgression.updatePlayer(fixture.player,portfolio.revision(),next),"Independent starting Dragon mastery attaches");
        PowerProfiles.ensureAwakening(fixture.player);fixture.state().MP=HunterMana.maximum(fixture.player);return fixture;
    }
    private static BreathSweepController cast(GameTestHelper helper,FamilyTestFixture fixture) {
        double before=HunterMana.current(fixture.player);int cost=HunterMana.cost(fixture.player,PowerAbilities.byId(SWEEP).cost());
        HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId(SWEEP).name());
        var fields=helper.getLevel().getEntitiesOfClass(BreathSweepController.class,fixture.player.getBoundingBox().inflate(12),b->b.ownedBy(fixture.player));
        helper.assertTrue(fields.size()==1&&before-HunterMana.current(fixture.player)==cost
                &&fields.getFirst().fundedActive()&&fields.getFirst().leaseValid()
                &&AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates",SWEEP),"One real native payment activates one source-owned breath channel");
        return fields.getFirst();
    }
    private static LivingEntity target(GameTestHelper helper,LivingEntity actor,Vec3 offset) {
        var target=FamilyTestFixture.enemy(helper);target.setPos(actor.position().add(offset));target.setDeltaMovement(Vec3.ZERO);return target;
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="dragon_breath")
    public static void onePaidChannelClipsItsDamageAndNeverSavesASecondActivation(GameTestHelper helper) {
        LivingEntity target=null;
        try(var fixture=dragon(helper)) {
            target=target(helper,fixture.player,new Vec3(0,0,5));float before=target.getHealth();var breath=cast(helper,fixture);
            helper.assertTrue(!breath.save(new CompoundTag()),"A temporary breath cannot become a saved or reloaded activation");
            // Dedicated deterministic controller integration; the matrix separately
            // exercises elapsed native player/NPC cadence without manual ticks.
            for(int tick=0;tick<66&&!breath.isRemoved();tick++)breath.tick();
            helper.assertTrue(target.getHealth()<before&&breath.confirmedHits()>0&&breath.confirmedHits()<=2
                    &&breath.isRemoved()&&PowerCombat.activeConstructs(fixture.player)==0,
                    "One victim receives at most two accepted contacts and the finite channel fully retires");
            PowerCombat.clear(fixture.player);
        }finally{if(target!=null)target.discard();}
        helper.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="dragon_breath")
    public static void newTerrainDuringChargeClipsTheLiveStreamWithoutDamagingThroughIt(GameTestHelper helper) {
        LivingEntity target=null;var original=new LinkedHashMap<BlockPos,BlockState>();
        try(var fixture=dragon(helper)) {
            target=target(helper,fixture.player,new Vec3(0,0,5));float before=target.getHealth();var breath=cast(helper,fixture);
            for(int tick=0;tick<8;tick++)breath.tick();
            var start=BlockPos.containing(fixture.player.position());
            for(int x=-2;x<=2;x++)for(int y=0;y<4;y++){
                var position=start.offset(x,y,2);original.put(position,helper.getLevel().getBlockState(position));
                helper.getLevel().setBlockAndUpdate(position,Blocks.STONE.defaultBlockState());
            }
            for(int tick=0;tick<58&&!breath.isRemoved();tick++)breath.tick();
            helper.assertTrue(target.getHealth()==before&&breath.confirmedHits()==0&&breath.beam().lengthSqr()<9&&breath.isRemoved(),
                    "The currently loaded wall clips the synchronized endpoint and prevents all through-wall hits");
            PowerCombat.clear(fixture.player);
        }finally{original.forEach((pos,state)->helper.getLevel().setBlockAndUpdate(pos,state));if(target!=null)target.discard();}
        helper.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="dragon_breath")
    public static void exactChannelRemovalDuringSettledDamageStopsTheRemainingVictims(GameTestHelper helper) {
        var targets=new ArrayList<LivingEntity>();
        try(var fixture=dragon(helper)) {
            for(var offset:List.of(new Vec3(0,0,4),new Vec3(.15,0,5),new Vec3(-.15,0,5.5)))targets.add(target(helper,fixture.player,offset));
            var breath=cast(helper,fixture);boolean[] removed={false};
            Consumer<LivingDamageEvent.Post> cancel=event->{
                if(targets.contains(event.getEntity())&&event.getSource().getEntity()==fixture.player&&!removed[0]){removed[0]=true;breath.discard();}
            };
            NeoForge.EVENT_BUS.addListener(LivingDamageEvent.Post.class,cancel);
            try{for(int tick=0;tick<66&&!breath.isRemoved();tick++)breath.tick();}
            finally{NeoForge.EVENT_BUS.unregister(cancel);}
            helper.assertTrue(removed[0]&&breath.isRemoved()&&!breath.leaseValid()
                    &&targets.stream().filter(t->t.getHealth()<t.getMaxHealth()).count()==1&&PowerCombat.activeConstructs(fixture.player)==0,
                    "Real settled damage can retire this exact source, and no later victim or controller escapes cleanup");
            PowerCombat.clear(fixture.player);
        }finally{targets.forEach(net.minecraft.world.entity.Entity::discard);}
        helper.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="dragon_breath")
    public static void failedPostAdmissionNativeSpendCannotFundDelayedBreathDamage(GameTestHelper helper) {
        var fixture=dragon(helper);LivingEntity target=null;
        try(fixture) {
            target=target(helper,fixture.player,new Vec3(0,0,5));float before=target.getHealth();
            var pending=new BreathSweepController[1];boolean[] drained={false};
            Consumer<net.neoforged.neoforge.event.entity.EntityJoinLevelEvent> drain=event->{
                if(event.getEntity() instanceof BreathSweepController breath&&breath.ownedBy(fixture.player)){
                    pending[0]=breath;drained[0]=HunterMana.spend(fixture.player,(int)HunterMana.current(fixture.player));
                }
            };
            NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent.class,drain);
            try{HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId(SWEEP).name());}
            finally{NeoForge.EVENT_BUS.unregister(drain);}
            helper.assertTrue(drained[0]&&pending[0]!=null&&HunterMana.current(fixture.player)==0,"The actual world-join callback spends native MP between precheck and final cast payment");
            for(int tick=0;tick<66&&!pending[0].isRemoved();tick++)pending[0].tick();
            helper.assertTrue(target.getHealth()==before&&pending[0].confirmedHits()==0&&pending[0].isRemoved()
                    &&!pending[0].fundedActive()&&!AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates",SWEEP)
                    &&PowerCombat.activeConstructs(fixture.player)==0,"An admitted but unpaid source cannot run a free delayed attack or keep capacity");
        }finally{PowerCombat.clear(fixture.player);if(target!=null)target.discard();}
        helper.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="dragon_breath")
    public static void joinTimeTicksCannotActivateOrAdvanceTheUnpaidMouthPlan(GameTestHelper helper) {
        try(var fixture=dragon(helper)) {
            boolean[] observed={false};int[] sounds={0};
            Consumer<net.neoforged.neoforge.event.PlayLevelSoundEvent.AtPosition> listen=event->{
                if(event.getLevel()==helper.getLevel()&&event.getSound()!=null
                    &&event.getSound().value()==net.minecraft.sounds.SoundEvents.ENDER_DRAGON_GROWL
                    &&event.getPosition().distanceToSqr(fixture.player.position())<=4)sounds[0]++;
            };
            Consumer<net.neoforged.neoforge.event.entity.EntityJoinLevelEvent> inspect=event->{
                if(event.getEntity() instanceof BreathSweepController breath&&breath.ownedBy(fixture.player)) {
                    helper.assertTrue(breath.pendingFunding()&&!breath.fundedActive()&&!breath.leaseValid(),
                        "Actual world admission sees a dormant source without an effect lease");
                    for(int tick=0;tick<16;tick++)breath.tick();
                    helper.assertTrue(!breath.isRemoved()&&breath.phaseAge()==0&&breath.controllerAge()==0&&breath.confirmedHits()==0&&sounds[0]==0,
                        "Join callbacks cannot run the paid charge, sound or damaging family tick");
                    observed[0]=true;
                }
            };
            NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.PlayLevelSoundEvent.AtPosition.class,listen);
            NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent.class,inspect);
            try {
                var breath=cast(helper,fixture);
                helper.assertTrue(observed[0]&&breath.fundedActive()&&breath.phaseAge()==0&&sounds[0]==0,"Actual native payment activates once without advancing the charge or emitting its sound");
                breath.tick();helper.assertTrue(breath.phaseAge()==1&&breath.confirmedHits()==0&&sounds[0]==1,"The first active production tick starts the real charge and its single native sound");
            } finally {
                NeoForge.EVENT_BUS.unregister(inspect);NeoForge.EVENT_BUS.unregister(listen);PowerCombat.clear(fixture.player);
            }
        }
        helper.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="dragon_breath")
    public static void joinTimeAimChangeRejectsTheStalePlanBeforeNativePayment(GameTestHelper helper) {
        try(var fixture=dragon(helper)) {
            double mana=HunterMana.current(fixture.player);var pending=new BreathSweepController[1];
            Consumer<net.neoforged.neoforge.event.entity.EntityJoinLevelEvent> turn=event->{
                if(event.getEntity() instanceof BreathSweepController breath&&breath.ownedBy(fixture.player)) {
                    pending[0]=breath;fixture.player.setYRot(90);
                }
            };
            NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent.class,turn);
            try{HunterAbilityRegistry.cast(fixture.player,PowerAbilities.byId(SWEEP).name());}
            finally{NeoForge.EVENT_BUS.unregister(turn);}
            helper.assertTrue(pending[0]!=null&&pending[0].isRemoved()&&HunterMana.current(fixture.player)==mana
                &&!AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates",SWEEP)&&PowerCombat.activeConstructs(fixture.player)==0,
                "Pure fresh validation rejects changed native aim without cost, cooldown or a surviving source");
            PowerCombat.clear(fixture.player);
        }
        helper.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80,batch="dragon_breath")
    public static void steepSteeringKeepsTheEndpointWithinTheActorRelativeRange(GameTestHelper helper) {
        try(var fixture=dragon(helper)) {
            fixture.player.setXRot(-89);var breath=cast(helper,fixture);
            for(float pitch:new float[]{-89,0,89}) {
                fixture.player.setXRot(pitch);
                for(int tick=0;tick<8;tick++) {
                    breath.tick();
                    helper.assertTrue(!breath.isRemoved()&&breath.position().add(breath.beam()).distanceToSqr(fixture.player.position())<=144.0001,
                        "Current clipped endpoint respects the full three-dimensional twelve-block budget including native eye height");
                }
            }
            PowerCombat.clear(fixture.player);
        }
        helper.succeed();
    }
}
