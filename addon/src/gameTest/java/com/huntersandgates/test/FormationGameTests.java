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
    @GameTest(template="formation_arena",batch="class_judgment_layouts",setupTicks=4,timeoutTicks=100)
    public static void authoredBlasterLayoutsUseBoundedSharedSimulationThroughSixtyFourNodes(GameTestHelper h){
        try(var fixture=prepare(h,PowerMastery.TRANSCENDENT)){
            var player=fixture.player;var target=enemy(h);var counts=new HashSet<Integer>();
            for(var skill:PowerCatalog.get().abilities().values()){
                if(!skill.family().equals("sans")||PowerSustain.autonomous(skill)||skill.steps().stream().noneMatch(s->s.type()==PowerCatalog.Operator.BEAM&&s.integer("node_count",0)>0))continue;
                if(skill.id().equals("sans_blastermination")){
                    fixture.state().Level=81;fixture.state().prevLevel=81;PowerProfiles.ensureAwakening(player);
                }
                PowerCombat.clear(player);fixture.state().MP=HunterMana.maximum(player);target.setHealth(target.getMaxHealth());target.invulnerableTime=0;
                HunterAbilityRegistry.cast(player,PowerAbilities.byId(skill.id()).name());var controller=only(h,player);
                int expected=skill.steps().getFirst().integer("node_count",0);counts.add(expected);
                h.assertTrue(PowerCombat.activeConstructs(player)==1&&controller.nodeCount()==expected,
                        "All visible skulls use one authoritative entity: "+skill.id());
                h.assertTrue(controller.visualNodes().size()==expected&&controller.visualNodes().stream().allMatch(n->
                                PowerCombat.isLoadedAndUnobstructed(h.getLevel(),player,new net.minecraft.world.phys.AABB(n.position().subtract(.35,.35,.35),n.position().add(.35,.35,.35)))
                                        &&PowerCombat.blockedEnd(h.getLevel(),player,player.getEyePosition(),n.position()).distanceToSqr(n.position())<.001),
                        "Every configured skull has a clear loaded origin: "+skill.id());
                for(int i=0;i<controller.chargeTicks()+5;i++)controller.tick();
                if(skill.steps().getFirst().text("behavior","offense").equals("offense"))
                    h.assertTrue(controller.firingNodes()>0&&target.getHealth()<target.getMaxHealth(),"Formation emits real clipped damaging beams: "+skill.id());
                else h.assertTrue(controller.firingNodes()==0,"Defensive skulls do not pretend to counter before an incoming threat: "+skill.id());
            }
            h.assertTrue(counts.containsAll(Set.of(2,4,8,16,24,32,64)),"Progressive allocation counts are exercised in Minecraft");
            PowerCombat.clear(player);target.discard();
        }
        h.succeed();
    }
    @GameTest(template="formation_arena",batch="class_judgment_blastermination",setupTicks=4,timeoutTicks=140)
    public static void blasterminationUsesActualStaggeredMovingClippedRays(GameTestHelper h){
        try(var fixture=prepare(h,PowerMastery.MASTER)){
            var player=fixture.player;var target=enemy(h);var id="sans_blastermination";
            try{
                fixture.state().Level=81;fixture.state().prevLevel=81;PowerProfiles.ensureAwakening(player);
                fixture.state().MP=HunterMana.maximum(player);
                var ability=PowerCatalog.get().abilities().get(id);
                double before=HunterMana.current(player);
                int cost=HunterMana.cost(player,PowerAbilities.byId(id).cost());
                HunterAbilityRegistry.cast(player,ability.name());
                var formation=only(h,player);
                h.assertTrue(cost>0&&HunterMana.current(player)==before-cost&&AbilityCooldowns.isOnCooldown(player,"huntersgates",id),
                        "All twelve rays use one real native payment and cooldown");
                for(int i=0;i<35;i++)formation.tick();
                h.assertTrue(formation.firingNodes()==0,"Every skull telegraphs before its own fire window");
                formation.tick();
                h.assertTrue(formation.firingNodes()==1&&target.getHealth()<target.getMaxHealth(),"First ray fires and hits through actual native geometry");
                var first=formation.visualNodes().getFirst().direction();
                formation.tick();formation.tick();
                h.assertTrue(formation.firingNodes()==2,"The second ray begins two ticks later");
                h.assertTrue(first.distanceToSqr(formation.visualNodes().getFirst().direction())>.0001,
                        "The authoritative ray direction changes during its own sweep");
                for(int i=38;i<58;i++)formation.tick();
                h.assertTrue(formation.firingNodes()==12&&PowerCombat.activeConstructs(player)==1,
                        "The entire twelve-node formation overlaps in one shared native controller");
                // Cover occupies the whole aperture of this formation's firing lane.
                // Rather than asserting a Z boundary for rays that may turn away
                // from the wall, compare each synchronized segment to its real
                // server block trace at the same origin and direction.
                for(int x=0;x<16;x++)for(int y=2;y<12;y++)h.setBlock(new BlockPos(x,y,11),Blocks.STONE);
                formation.tick();formation.tick();
                int clipped=0;
                for(var node:formation.visualNodes())if(node.length()>0){
                    var unclipped=node.position().add(node.direction().scale(32));
                    var end=PowerCombat.blockedEnd(h.getLevel(),formation,node.position(),unclipped);
                    h.assertTrue(Math.abs(node.position().distanceTo(end)-node.length())<.02,
                            "Rendered sweep length must agree with actual loaded-terrain clipping");
                    if(node.length()<31.9)clipped++;
                }
                h.assertTrue(clipped>0,"At least one actual sweep ray encounters the newly placed cover");
                PowerCombat.clear(player);h.assertTrue(formation.isRemoved(),"Owner cleanup immediately retires the sweeping formation");
            }finally{target.discard();PowerCombat.clear(player);}
        }
        h.succeed();
    }
    @GameTest(template="formation_arena",batch="class_judgment_counter",setupTicks=4,timeoutTicks=100)
    public static void counterRequiresRealHostileInterceptionAndStopsWithItsLease(GameTestHelper h){
        try(var fixture=prepare(h,PowerMastery.ADVANCED);var ally=TestHunters.awakened(h)){
            var player=fixture.player;var enemy=enemy(h);var id="sans_counter_blaster";
            HunterAbilityRegistry.cast(player,PowerAbilities.byId(id).name());var controller=only(h,player);
            for(int i=0;i<controller.chargeTicks()+1;i++)controller.tick();
            h.assertTrue(controller.firingNodes()==0&&enemy.getHealth()==enemy.getMaxHealth(),"A ready counter does not attack without an incoming hostile trajectory");
            var arrow=new net.minecraft.world.entity.projectile.Arrow(EntityType.ARROW,h.getLevel());arrow.setOwner(enemy);arrow.setNoGravity(true);
            arrow.setPos(player.getEyePosition().add(0,0,2));arrow.setDeltaMovement(0,0,-1);h.getLevel().addFreshEntity(arrow);
            controller.tick();controller.tick();
            h.assertTrue(arrow.isRemoved()&&controller.interceptions()==1,"A real predicted hostile arrow is intercepted by one finite charged reaction");
            controller.tick();controller.tick();
            h.assertTrue(controller.firingNodes()==2&&enemy.getHealth()<enemy.getMaxHealth(),"The counter beams punish their actual hostile attacker after interception");
            fixture.state().party="counter_allies";ally.state().party="counter_allies";h.getLevel().addNewPlayer(ally.player);
            var friendly=new net.minecraft.world.entity.projectile.Arrow(EntityType.ARROW,h.getLevel());friendly.setOwner(ally.player);friendly.setNoGravity(true);
            friendly.setPos(player.getEyePosition().add(0,0,2));friendly.setDeltaMovement(0,0,-1);h.getLevel().addFreshEntity(friendly);
            controller.tick();controller.tick();h.assertTrue(!friendly.isRemoved(),"An allied projectile cannot trigger a hostile interception");
            PowerCombat.clear(player);h.assertTrue(controller.isRemoved(),"Ending the canonical lease removes the charged defense and pending counter");
            friendly.discard();enemy.discard();
        }
        h.succeed();
    }
    @GameTest(template="formation_arena",batch="class_judgment_wall_payment",setupTicks=4,timeoutTicks=80)public static void wallUsesOneControllerWithTwentyFourAnimatedNodePosesAndOneNativeCost(GameTestHelper h){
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
    @GameTest(template="formation_arena",batch="class_judgment_wall_clipping",setupTicks=4,timeoutTicks=80)public static void wallClipsAtTerrainAndProtectsAnAlly(GameTestHelper h){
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
    @GameTest(template="formation_arena",batch="class_judgment_wall_denial",setupTicks=4,timeoutTicks=80)public static void unearnedWallAndCanceledAllocationLeaveNativeResourcesUntouched(GameTestHelper h){
        try(var fixture=prepare(h,PowerMastery.BEGINNER)){
            var player=fixture.player;NativeHunterAccess.learn(player,PowerAbilities.byId(WALL).name());double mana=HunterMana.current(player);
            HunterAbilityRegistry.cast(player,PowerAbilities.byId(WALL).name());
            h.assertTrue(HunterMana.current(player)==mana&&!AbilityCooldowns.isOnCooldown(player,"huntersgates",WALL)&&PowerCombat.activeConstructs(player)==0,
                    "A stale learned entry cannot bypass the native class and earned job requirement");
            fixture.qualifyJob(h,com.huntersandgates.monarch.MonarchTechniques.JUDGMENT_MANIFESTATION);
            grant(player,PowerMastery.MASTER);PowerProfiles.ensureAwakening(player);
            h.assertTrue(HunterMana.current(player)==mana,"Guarded native job selection supplies no free mana refill");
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
    static TestHunters prepare(GameTestHelper h,PowerMastery mastery){
        var fixture=TestHunters.awakened(h);var player=fixture.player;
        var pos=h.absolutePos(new BlockPos(8,2,8));player.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);player.setYRot(0);player.setXRot(0);player.setNoGravity(true);h.getLevel().addNewPlayer(player);
        for(int i=0;i<61;i++)player.tick();
        fixture.state().Intelligence=100;
        if(mastery!=PowerMastery.BEGINNER){
            try{
                fixture.qualifyJob(h,com.huntersandgates.monarch.MonarchTechniques.JUDGMENT_MANIFESTATION);
                fixture.loadEmptyArchivedJobResearch(h);
                grant(player,mastery);
            }catch(RuntimeException|Error failure){
                try{fixture.close();}catch(RuntimeException|Error cleanup){failure.addSuppressed(cleanup);}
                throw failure;
            }
        }
        PowerProfiles.ensureAwakening(player);
        fixture.state().MP=HunterMana.maximum(player);AbilityCooldowns.clear(player,"huntersgates",WALL);return fixture;
    }
    private static void grant(net.minecraft.server.level.ServerPlayer player,PowerMastery mastery){
        var p=PowerProgression.get(player).orElseThrow();var old=p.families().get("sans");var next=p.progress("sans",old.preserveLegacy(mastery,old.legacyAbilities()));
        if(!next.equals(p)&&!PowerProgression.updatePlayer(player,p.revision(),next))throw new AssertionError("Cannot seed fixture mastery");
    }
    /** Same-caster pre-protection reference, including the explicitly earned job
     * stage once. The profile/formation under test must still divide this fixed
     * reference across its nodes; no damage tolerance or hit count is expanded. */
    static float magicBudget(GameTestHelper h,TestHunters fixture,double base,double expectedStageBonus){
        h.assertTrue(com.huntersandgates.families.sans.SansPassiveRules.stage(fixture.player).magic()==expectedStageBonus
                        &&!com.huntersandgates.families.sans.SansCombatStates.overdrive(fixture.player)
                        &&!com.huntersandgates.families.sans.SansCombatStates.authority(fixture.player),
                "The reference budget belongs to the actual declared native job stage without another stance multiplier");
        return (float)(PowerEngine.damage(fixture.player,base)*(1+expectedStageBonus));
    }
    static LivingEntity enemy(GameTestHelper h){
        var target=h.spawnWithNoFreeWill(EntityType.HUSK,new BlockPos(8,2,14));target.setNoGravity(true);target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);target.setHealth(1000);return target;
    }
    static PowerFormationEntity only(GameTestHelper h,LivingEntity player){
        var list=h.getLevel().getEntitiesOfClass(PowerFormationEntity.class,player.getBoundingBox().inflate(24),e->e.ownedBy(player));
        h.assertTrue(list.size()==1,"Expected exactly one shared formation controller, got "+list.size()+"; admission="+PowerFormationEntity.lastRejection(player)
                +"; learned="+NativeHunterAccess.hasLearned(player,PowerAbilities.byId(WALL).name())+"; mastery="+PowerProgression.earned(player,"sans")
                +"; cooldown="+AbilityCooldowns.isOnCooldown(player,"huntersgates",WALL)+"; mana="+HunterMana.current(player));return list.getFirst();
    }
}
