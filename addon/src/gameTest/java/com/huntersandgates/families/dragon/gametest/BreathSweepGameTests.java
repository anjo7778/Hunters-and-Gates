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
                &&AbilityCooldowns.isOnCooldown(fixture.player,"huntersgates",SWEEP),"One real native payment admits one source-owned breath channel");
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
                    &&PowerCombat.activeConstructs(fixture.player)==0,"An admitted but unpaid source cannot run a free delayed attack or keep capacity");
        }finally{PowerCombat.clear(fixture.player);if(target!=null)target.discard();}
        helper.succeed();
    }
}
