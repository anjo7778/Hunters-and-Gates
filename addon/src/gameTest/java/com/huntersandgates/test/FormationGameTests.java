package com.huntersandgates.test;

import com.huntersandgates.entity.*;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.platform.*;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.power.*;
import com.huntersandgates.progression.*;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.gametest.*;
import net.solocraft.api.*;
import net.solocraft.api.skill.HunterAbilityRegistry;

@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class FormationGameTests {
    private static final String WALL="sans_blaster_wall";
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)public static void wallUsesOneControllerWithTwentyFourAnimatedNodePosesAndOneNativeCost(GameTestHelper h){
        try(var fixture=prepare(h,PowerMastery.MASTER)){
            var player=fixture.player;var enemy=enemy(h);double mana=HunterMana.current(player);
            int cost=HunterMana.cost(player,PowerAbilities.byId(WALL).cost());
            HunterAbilityRegistry.cast(player,PowerAbilities.byId(WALL).name());
            var formation=only(h,player);
            h.assertTrue(PowerCombat.activeConstructs(player)==1&&formation.nodeCount()==24,"Twenty-four skulls share one authoritative ticking controller");
            h.assertTrue(HunterMana.current(player)==mana-cost&&AbilityCooldowns.isOnCooldown(player,"huntersgates",WALL),"Native registry charges mana and cooldown once for the entire formation");
            h.assertTrue(formation.visualNodes().stream().filter(PowerFormationEntity.Node::enabled).count()==24
                    &&formation.visualNodes().stream().map(PowerFormationEntity.Node::position).distinct().count()==24
                    &&formation.visualNodes().stream().map(PowerFormationEntity.Node::direction).distinct().count()==24,"Every skull has a distinct position and converging orientation");
            Vec3 start=player.position();player.move(MoverType.SELF,new Vec3(.8,0,0));
            h.assertTrue(player.position().distanceToSqr(start)>.5&&!player.noPhysics,"Charging a wall retains ordinary collision and movement");
            for(int i=0;i<38;i++)formation.tick();
            h.assertTrue(formation.firingNodes()==24,"All twenty-four independently aligned beams enter their firing phase");
            h.assertTrue(enemy.getHealth()<enemy.getMaxHealth(),"Server-authoritative beams damage an eligible hostile");
            float maximum=PowerEngine.damage(player,16)*3;
            for(int i=0;i<20;i++){enemy.tick();formation.tick();}
            h.assertTrue(enemy.getMaxHealth()-enemy.getHealth()<=maximum+.01,"Overlapping skulls share a victim exposure budget rather than multiplying damage twenty-four times");
            PowerCombat.clear(player);h.assertTrue(formation.isRemoved(),"Character lifecycle cleanup immediately discards the shared controller");enemy.discard();
        }
        h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)public static void wallClipsAtTerrainAndProtectsAnAlly(GameTestHelper h){
        try(var fixture=prepare(h,PowerMastery.MASTER);var ally=TestHunters.awakened(h)){
            var player=fixture.player;var enemy=enemy(h);fixture.state().party="formation_test_party";ally.state().party="formation_test_party";
            var p=h.absolutePos(new BlockPos(8,2,12));ally.player.setPos(p.getX()+.5,p.getY(),p.getZ()+.5);ally.player.setNoGravity(true);h.getLevel().addNewPlayer(ally.player);
            for(int x=3;x<=13;x++)for(int y=2;y<=11;y++)h.setBlock(new BlockPos(x,y,11),Blocks.STONE);
            float allyHealth=ally.player.getHealth();
            HunterAbilityRegistry.cast(player,PowerAbilities.byId(WALL).name());var formation=only(h,player);
            for(int i=0;i<60;i++)formation.tick();
            h.assertTrue(enemy.getHealth()==enemy.getMaxHealth()&&ally.player.getHealth()==allyHealth,"Terrain and native party protection prevent beam damage behind a solid wall");
            PowerCombat.clear(player);enemy.discard();
        }
        h.succeed();
    }
    @GameTest(template="formation_arena",setupTicks=4,timeoutTicks=80)public static void unearnedWallAndCanceledAllocationLeaveNativeResourcesUntouched(GameTestHelper h){
        try(var fixture=prepare(h,PowerMastery.BEGINNER)){
            var player=fixture.player;NativeHunterAccess.learn(player,PowerAbilities.byId(WALL).name());double mana=HunterMana.current(player);
            HunterAbilityRegistry.cast(player,PowerAbilities.byId(WALL).name());
            h.assertTrue(HunterMana.current(player)==mana&&!AbilityCooldowns.isOnCooldown(player,"huntersgates",WALL)&&PowerCombat.activeConstructs(player)==0,
                    "A stale learned entry cannot bypass individual mastery or node capacity");
            grant(player,PowerMastery.MASTER);PowerProfiles.ensureAwakening(player);
            var canceled=new java.util.concurrent.atomic.AtomicInteger();
            Consumer<EntityJoinLevelEvent> cancel=e->{if(e.getEntity() instanceof PowerFormationEntity f&&f.ownedBy(player)){canceled.incrementAndGet();e.setCanceled(true);}};
            NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class,cancel);
            try{HunterAbilityRegistry.cast(player,PowerAbilities.byId(WALL).name());}
            finally{NeoForge.EVENT_BUS.unregister(cancel);}
            h.assertTrue(canceled.get()==1&&HunterMana.current(player)==mana&&!AbilityCooldowns.isOnCooldown(player,"huntersgates",WALL)&&PowerCombat.activeConstructs(player)==0,
                    "A canceled world allocation spends no mana or cooldown and leaks no controller");
        }
        h.succeed();
    }
    private static TestHunters prepare(GameTestHelper h,PowerMastery mastery){
        var fixture=TestHunters.awakened(h);var player=fixture.player;
        var pos=h.absolutePos(new BlockPos(8,2,8));player.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);player.setYRot(0);player.setXRot(0);player.setNoGravity(true);h.getLevel().addNewPlayer(player);
        fixture.state().Intelligence=100;PowerProfiles.assignForTest(player,PowerFamily.SANS);grant(player,mastery);PowerProfiles.ensureAwakening(player);
        fixture.state().MP=HunterMana.maximum(player);AbilityCooldowns.clear(player,"huntersgates",WALL);return fixture;
    }
    private static void grant(net.minecraft.server.level.ServerPlayer player,PowerMastery mastery){
        var p=PowerProgression.get(player).orElseThrow();var old=p.families().get("sans");var next=p.progress("sans",old.preserveLegacy(mastery,old.legacyAbilities()));
        if(!next.equals(p)&&!PowerProgression.updatePlayer(player,p.revision(),next))throw new AssertionError("Cannot seed fixture mastery");
    }
    private static LivingEntity enemy(GameTestHelper h){
        var target=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(8,2,14));target.setNoGravity(true);target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);target.setHealth(1000);return target;
    }
    private static PowerFormationEntity only(GameTestHelper h,LivingEntity player){
        var list=h.getLevel().getEntitiesOfClass(PowerFormationEntity.class,player.getBoundingBox().inflate(24),e->e.ownedBy(player));
        h.assertTrue(list.size()==1,"Expected exactly one shared formation controller, got "+list.size()+"; admission="+PowerFormationEntity.lastRejection(player)
                +"; learned="+NativeHunterAccess.hasLearned(player,PowerAbilities.byId(WALL).name())+"; mastery="+PowerProgression.earned(player,"sans")
                +"; cooldown="+AbilityCooldowns.isOnCooldown(player,"huntersgates",WALL)+"; mana="+HunterMana.current(player));return list.getFirst();
    }
}
