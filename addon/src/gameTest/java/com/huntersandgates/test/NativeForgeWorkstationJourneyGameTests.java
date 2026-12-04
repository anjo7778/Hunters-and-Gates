package com.huntersandgates.test;

import com.huntersandgates.citylife.ForgePresentation;
import com.huntersandgates.country.CountryConfig;
import com.huntersandgates.country.CountrySavedData;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.country.CountryState;
import com.huntersandgates.entity.ForgeHammerEntity;
import com.huntersandgates.society.SocietyServices;
import com.huntersandgates.society.life.LifeState;
import com.nexshey.huntersociety.combat.HunterTacticalCombatGoal;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.pathfinder.Path;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.entity.HunterEntity;

/** Elapsed native movement and strike proof. No direct tick calls, position
 * changes after setup, replacement actor, fabricated products or extra wages.
 * The disposable explicit facility is not evidence of generated-world travel. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeForgeWorkstationJourneyGameTests {
    private NativeForgeWorkstationJourneyGameTests(){}
    private record Walk(HunterEntity body,Vec3 original,ItemStack hand,long gold,long stock){}

    @GameTest(template="empty",batch="huntersgates_native_forge_workstation_journey",timeoutTicks=240)
    public static void blacksmithWalksToActualAnvilAndCompletesTimedStrike(GameTestHelper helper)throws Exception{
        runJourney(helper,false);
    }

    @GameTest(template="empty",batch="huntersgates_native_forge_workstation_combat",timeoutTicks=240)
    public static void blacksmithNativeCombatPreemptsWorkstationMovement(GameTestHelper helper)throws Exception{
        runJourney(helper,true);
    }

    @SuppressWarnings("unchecked")
    private static void runJourney(GameTestHelper helper,boolean interruptWithCombat)throws Exception{
        List<Runnable> cleanup=new ArrayList<>();
        boolean[] armed={false},finished={false};
        Runnable close=()->{
            if(finished[0])return;
            finished[0]=true;
            for(int i=cleanup.size()-1;i>=0;i--)cleanup.get(i).run();
        };
        helper.testInfo.addListener(new GameTestListener(){
            @Override public void testStructureLoaded(GameTestInfo info){}
            @Override public void testPassed(GameTestInfo info,GameTestRunner runner){close.run();}
            @Override public void testFailed(GameTestInfo info,GameTestRunner runner){close.run();}
            @Override public void testAddedForRerun(GameTestInfo old,GameTestInfo next,GameTestRunner runner){close.run();}
        });
        try{
            var fixture=new NativeSocietyCityLifeGameTests.Fixture(helper,true);
            cleanup.add(fixture::close);
            var level=fixture.level;var server=level.getServer();
            var data=fixture.data;long cycle=Math.max(0,data.getSimulationCycle());

            // Give this disposable smith an actual regional residence even if
            // the ordinary biography scheduler observes it during the test.
            var field=CountryServer.class.getDeclaredField("ACTIVE");field.setAccessible(true);
            var countries=(Map<MinecraftServer,CountrySavedData>)field.get(null);
            var previous=countries.get(server);
            var country=new CountryState(level.getSeed(),CountryConfig.defaults());
            var localCountry=new CountrySavedData(country);
            countries.put(server,localCountry);
            cleanup.add(()->{if(previous==null)countries.remove(server);else countries.put(server,previous);});
            var smith=new SocietyHunterProfile(UUID.randomUUID(),null,"HG workstation smith","E","Fighter");
            smith.level=1;smith.potential=50;smith.awakeningPower=100;smith.powerCeiling=500;smith.marketGold=1000;
            smith.markIndependent();HunterProgressionRules.recalculatePower(smith);data.putHunterProfile(smith);
            cleanup.add(()->data.allHunterProfiles().remove(smith));
            var home=country.country(0).cities().getFirst();
            helper.assertTrue(country.enroll(smith.hunterId,false,"HG fixture",home.x(),home.z(),true,null,cycle).residence()==0,
                    "Native residence is the same country as the explicit workshop");
            var services=SocietyServices.state(server);
            services.life().enroll(smith.hunterId,LifeState.Career.BLACKSMITH,LifeState.Specialty.FRONTLINE,"Workstation test",false,25,false,cycle,0,0);
            services.life().observe(smith.hunterId,cycle,0,0,true,false,0,LifeState.Routine.WORKING);

            // Combat needs a real supported tactical area, not just the
            // narrow anvil corridor used by the uninterrupted walking test.
            BlockPos point=fixture.workshop.entrance().relative(Direction.SOUTH,interruptWithCombat?12:6);
            BlockPos anvil=point.relative(Direction.EAST,6);
            List<ChunkPos> required=new ArrayList<>(),forced=new ArrayList<>();
            cleanup.add(()->{for(var chunk:forced)level.setChunkForced(chunk.x,chunk.z,false);});
            var box=fixture.workshop.footprint();
            int minX=interruptWithCombat?box.minX()+1:point.getX()-3;
            int maxX=interruptWithCombat?box.maxX()-1:point.getX()+9;
            int minZ=interruptWithCombat?box.minZ()+1:point.getZ()-3;
            int maxZ=interruptWithCombat?box.maxZ()-1:point.getZ()+3;
            for(int cx=(minX-1)>>4;cx<=(maxX+1)>>4;cx++)
                for(int cz=(minZ-1)>>4;cz<=(maxZ+1)>>4;cz++){
                    var chunk=new ChunkPos(cx,cz);required.add(chunk);
                    if(!level.getForcedChunks().contains(chunk.toLong())){
                        level.setChunkForced(cx,cz,true);forced.add(chunk);
                    }
                }
            for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++){
                var pos=new BlockPos(x,point.getY(),z);
                level.setBlock(pos.below(),Blocks.SMOOTH_STONE.defaultBlockState(),3);
                for(int y=0;y<3;y++)level.setBlock(pos.above(y),Blocks.AIR.defaultBlockState(),3);
            }
            if(interruptWithCombat){
                // A real workshop boundary prevents the artificial elevated
                // fixture from ending in an unsupported cliff. No changes to
                // native tactical goals, target selection or navigation.
                for(int x=box.minX();x<=box.maxX();x++)for(int z=box.minZ();z<=box.maxZ();z++){
                    if(x!=box.minX()&&x!=box.maxX()&&z!=box.minZ()&&z!=box.maxZ())continue;
                    var pos=new BlockPos(x,point.getY(),z);
                    level.setBlock(pos.below(),Blocks.SMOOTH_STONE.defaultBlockState(),3);
                    for(int y=0;y<3;y++)level.setBlock(pos.above(y),Blocks.SMOOTH_STONE.defaultBlockState(),3);
                }
                com.mojang.logging.LogUtils.getLogger().info("HG_FORGE_COMBAT_FLOOR min=({}, {}, {}) max=({}, {}, {})",minX,point.getY(),minZ,maxX,point.getY(),maxZ);
            }
            level.setBlock(anvil,Blocks.ANVIL.defaultBlockState(),3);
            helper.assertTrue(fixture.workshop.usableBounds().contains(Vec3.atBottomCenterOf(point))
                    &&fixture.workshop.usableBounds().contains(Vec3.atCenterOf(anvil)),
                    "Both ends of the supported corridor are inside the actual ready workshop");
            var observer=TestHunters.unawakened(helper);
            cleanup.add(observer::close);
            observer.player.setPos(Vec3.atBottomCenterOf(point.relative(Direction.SOUTH,2)));
            observer.player.setNoGravity(true);
            level.addNewPlayer(observer.player);fixture.registerPlayer(observer.player);
            Walk[] walk={null};Vec3[] last={null};int[] preparing={0},ticks={0};UUID[] strike={null};
            WrappedGoal[] idle={null};Husk[] threat={null};Path[] interruptedPath={null};int[] combatAt={-1};
            cleanup.add(()->{
                // Clear the actual native presence before dropping the profile,
                // including a partially initialized factory result on failure.
                if(smith.presenceEntityId!=null&&level.getEntity(smith.presenceEntityId) instanceof HunterEntity body)
                    for(var hammer:level.getEntitiesOfClass(ForgeHammerEntity.class,body.getBoundingBox().inflate(12)))
                        if(hammer.ownedBy(body))hammer.discard();
                HunterPresenceManager.clearProfile(server,smith);ForgePresentation.stopped(server);
            });
            // Diagnostic observer only: capture the native state before the
            // LOWEST-priority production presentation consumes this tick.
            var probe=new JourneyProbe();
            java.util.function.Consumer<EntityTickEvent.Post> beforeForge=event->{
                if(walk[0]!=null&&event.getEntity()==walk[0].body())probe.observe(walk[0].body(),smith);
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,false,EntityTickEvent.Post.class,beforeForge);
            cleanup.add(()->NeoForge.EVENT_BUS.unregister(beforeForge));
            helper.onEachTick(()->{
                if(finished[0])return;
                try{
                    if(walk[0]==null){
                        // Forcing a chunk schedules entity IO; it does not make
                        // a newly added body visible or ticking synchronously.
                        boolean ready=required.stream().allMatch(chunk->level.areEntitiesLoaded(chunk.toLong())
                                &&level.isPositionEntityTicking(new BlockPos(chunk.getMiddleBlockX(),point.getY(),chunk.getMiddleBlockZ())));
                        // Preparation shares the unchanged 240-tick GameTest deadline.
                        // Native entity IO may legitimately take over 40 ticks.
                        if(!ready){preparing[0]++;return;}
                        // syncIdentity alone is not presence admission: native
                        // reconciliation correctly retires unanchored bodies.
                        helper.assertTrue(HunterPresenceManager.anchorProfileAt(server,smith,point,UUID.randomUUID()),
                                "The native presence owner accepts the actual workshop anchor");
                        var nativeBody=smith.presenceEntityId==null?null:level.getEntity(smith.presenceEntityId);
                        helper.assertTrue(nativeBody instanceof HunterEntity,
                                "The native presence factory materializes the original smith beside the real observer");
                        var body=(HunterEntity)nativeBody;
                        helper.assertTrue(smith.presenceAnchored&&!smith.presenceAmbient&&!body.isNoAi()
                                &&HunterPresenceManager.profileFor(data,body)==smith,
                                "Native presence admission retains an anchored identity and enabled original AI");
                        body.setOnGround(true); // Initial contact with the explicit supported fixture floor.
                        var observation=new Walk(body,body.position(),body.getMainHandItem().copy(),smith.marketGold,
                                services.commerce().lots().stream().filter(l->l.owner.id().equals(smith.hunterId)).count());
                        walk[0]=observation;last[0]=observation.original();
                        ForgePresentation.begin(server,data,smith);
                        helper.assertTrue(body.position().equals(observation.original())&&!body.getNavigation().isDone()
                                &&body.getNavigation().getPath()!=null&&body.getNavigation().getPath().canReach(),
                                "The ordinary presentation requests real native navigation without moving the body immediately");
                        idle[0]=body.goalSelector.getAvailableGoals().stream()
                                .filter(goal->goal.getPriority()==7&&goal.getGoal() instanceof RandomStrollGoal)
                                .findFirst().orElseThrow();
                        helper.assertTrue(!idle[0].isRunning(),"The actual original idle goal is initially inactive");
                        // Request the original native idle behavior. Its normal
                        // selector must defer it while work owns movement.
                        ((RandomStrollGoal)idle[0].getGoal()).trigger();
                        probe.observe(body,smith);
                        com.mojang.logging.LogUtils.getLogger().info("HG_FORGE_JOURNEY_BEGIN origin={} intendedAnvil={} {}",
                                observation.original(),anvil,probe.last);
                        if(interruptWithCombat)com.mojang.logging.LogUtils.getLogger().info("HG_FORGE_COMBAT_GOALS {}",
                                JourneyProbe.goals(body,false));
                        return;
                    }
                    var observation=walk[0];var body=observation.body();var original=observation.original();
                    probe.after(body);
                    helper.assertTrue(probe.error==null,"Read-only journey diagnostic failed: "+probe.error);
                    if(++ticks[0]>=200){
                        // Preserve full diagnostics in the log rather than the
                        // native failure book, whose page has a 1024-char limit.
                        com.mojang.logging.LogUtils.getLogger().error("HG_FORGE_JOURNEY_TIMEOUT combat={} preparation={} position={} pathDone={} strike={} origin={} anvil={} firstEnd={} last={}",
                                interruptWithCombat,preparing[0],body.position(),body.getNavigation().isDone(),strike[0],original,anvil,probe.firstEnd,probe.last);
                        helper.fail(interruptWithCombat?"Native combat did not establish a reachable replacement path; see HG_FORGE_JOURNEY_TIMEOUT":"Native smith did not complete an anvil strike; see HG_FORGE_JOURNEY_TIMEOUT");
                    }
                    helper.assertTrue(body.isAlive()&&!body.isRemoved(),
                            "The original native smith remains alive; removal="+body.getRemovalReason()+" anchored="+smith.presenceAnchored+" presence="+smith.presenceEntityId);
                    helper.assertTrue(level.getEntity(body.getUUID())==body,
                            "The native entity manager retains the exact original loaded smith UUID");
                    helper.assertTrue(HunterPresenceManager.profileFor(data,body)==smith&&body.getUUID().equals(smith.presenceEntityId),
                            "The same authoritative native profile owns the original smith body");
                    helper.assertTrue(body.position().distanceToSqr(last[0])<=4,
                            "No discontinuous relocation substitutes for ordinary walking");
                    last[0]=body.position();
                    helper.assertTrue(fixture.workshop.usableBounds().contains(body.position()),
                            "Native walking remains inside the workshop");
                    if(interruptWithCombat){
                        if(threat[0]==null){
                            helper.assertTrue(!idle[0].isRunning(),"The requested original idle stroll cannot replace a live work route");
                            if(body.tickCount<6||body.position().distanceToSqr(original)<=.04) return;
                            helper.assertTrue(body.getEntityData().get(HunterEntity.DATA_HunterClass).equals("Fighter"),
                                    "The original native Fighter supplies the real combat interruption control");
                            var hostile=EntityType.HUSK.create(level);
                            helper.assertTrue(hostile!=null,"A real hostile target can be created in the native level");
                            hostile.setPos(Vec3.atBottomCenterOf(point.relative(Direction.EAST,4).relative(Direction.SOUTH,2)));
                            cleanup.add(hostile::discard);
                            helper.assertTrue(level.addFreshEntity(hostile),"The native hostile is physically present beside the walking smith");
                            threat[0]=hostile;interruptedPath[0]=body.getNavigation().getPath();combatAt[0]=body.tickCount;
                            body.setTarget(hostile);
                            return;
                        }
                        // Managed Society actors install this original native
                        // priority-two combat owner above their legacy melee goal.
                        var combat=body.goalSelector.getAvailableGoals().stream()
                                .filter(goal->goal.getPriority()==2&&goal.getGoal() instanceof HunterTacticalCombatGoal&&goal.isRunning())
                                .findFirst().orElse(null);
                        var combatPath=body.getNavigation().getPath();
                        if(combat==null||combatPath==null||!combatPath.canReach()||body.getNavigation().isDone()){
                            // Read-only admission diagnostics, including owners
                            // installed by the actual native combat runtime.
                            if(ticks[0]%20==0)com.mojang.logging.LogUtils.getLogger().info(
                                    "HG_FORGE_COMBAT_WAIT bodyTicks={} target={} threatAlive={} threatPosition={} actualPath={} goals={}",
                                    body.tickCount,body.getTarget(),threat[0].isAlive(),threat[0].position(),
                                    JourneyProbe.path(body.getNavigation().getPath()),JourneyProbe.goals(body,true));
                            return;
                        }
                        helper.assertTrue(body.tickCount>combatAt[0]&&body.getTarget()==threat[0]&&threat[0].isAlive()
                                &&combatPath!=null&&combatPath!=interruptedPath[0]&&combatPath.canReach()
                                &&!body.getNavigation().isDone()&&!probe.active(body),
                                "The original higher-priority tactical combat goal cancels forge ownership and retains its own live native path");
                        helper.assertTrue(smith.marketGold==observation.gold()
                                &&services.commerce().lots().stream().filter(l->l.owner.id().equals(smith.hunterId)).count()==observation.stock(),
                                "Native combat preemption cannot replay crafting or wages");
                        com.mojang.logging.LogUtils.getLogger().info("HG_FORGE_JOURNEY_COMBAT preparation={} elapsed={} bodyTicks={} target={} combatGoal={} combatPath={} position={}",
                                preparing[0],ticks[0],body.tickCount,threat[0].getUUID(),combat.getGoal().getClass().getName(),JourneyProbe.path(combatPath),body.position());
                        close.run();helper.succeed();return;
                    }
                    if(strike[0]!=null&&!probe.active(body)&&idle[0].isRunning()){
                        com.mojang.logging.LogUtils.getLogger().info("HG_FORGE_JOURNEY_IDLE_RESUMED preparation={} elapsed={} bodyTicks={} position={}",
                                preparing[0],ticks[0],body.tickCount,body.position());
                        close.run();helper.succeed();return;
                    }
                    helper.assertTrue(!idle[0].isRunning(),"The original idle stroll yields until the bounded work sequence finishes");
                    if(strike[0]!=null){
                        // The first actual impact is already proven. Keep the
                        // same tick/movement budget until native idle resumes.
                        return;
                    }
                    var hammers=level.getEntitiesOfClass(ForgeHammerEntity.class,body.getBoundingBox().inflate(8),
                            h->h.ownedBy(body)&&h.anvil().equals(anvil)&&!h.isRemoved());
                    for(var hammer:hammers){
                        if(hammer.age()<ForgeHammerEntity.IMPACT_TICK)continue;
                        helper.assertTrue(body.position().distanceToSqr(original)>4
                                &&body.position().distanceToSqr(Vec3.atBottomCenterOf(anvil))<=1.5*1.5
                                &&Math.abs(body.getY()-anvil.getY())<=.5
                                &&body.getEyePosition().distanceToSqr(Vec3.atCenterOf(anvil))<=3.5*3.5
                                &&body.getNavigation().isDone(),
                                "The original body actually walked beside the anvil on the same floor before its timed cosmetic impact");
                        helper.assertTrue(ItemStack.matches(observation.hand(),body.getMainHandItem())&&smith.marketGold==observation.gold()
                                &&services.commerce().lots().stream().filter(l->l.owner.id().equals(smith.hunterId)).count()==observation.stock()
                                &&level.getBlockState(anvil).is(Blocks.ANVIL),
                                "Walking and forging presentation preserve original equipment, stock, wallet and workstation");
                        strike[0]=hammer.getUUID();
                        com.mojang.logging.LogUtils.getLogger().info("HG_FORGE_JOURNEY_IMPACT preparation={} elapsed={} bodyTicks={} hammerAge={} origin={} position={} anvil={}",
                                preparing[0],ticks[0],body.tickCount,hammer.age(),original,body.position(),anvil);
                        return;
                    }
                }catch(RuntimeException|Error failure){close.run();throw failure;}
            });
            armed[0]=true;
        }finally{if(!armed[0])close.run();}
    }

    /** Read-only test instrumentation. No path, clock, AI or actor mutation. */
    private static final class JourneyProbe {
        private final java.lang.reflect.Field active,goals;
        private final java.lang.reflect.Method workplace,existing,reachable,localPath;
        private Object observed;
        String last="unobserved",firstEnd="none",error;
        JourneyProbe()throws Exception{
            active=ForgePresentation.class.getDeclaredField("ACTIVE");active.setAccessible(true);
            goals=Mob.class.getDeclaredField("goalSelector");goals.setAccessible(true);
            Class<?> facility=com.huntersandgates.city.infrastructure.InfrastructurePlan.Facility.class;
            workplace=ForgePresentation.class.getDeclaredMethod("workplace",HunterEntity.class,SocietyHunterProfile.class);
            existing=ForgePresentation.class.getDeclaredMethod("existingAnvil",ServerLevel.class,facility,BlockPos.class);
            reachable=ForgePresentation.class.getDeclaredMethod("reachableAnvil",ServerLevel.class,HunterEntity.class,facility,BlockPos.class);
            localPath=ForgePresentation.class.getDeclaredMethod("localPath",ServerLevel.class,facility,Path.class);
            for(var method:List.of(workplace,existing,reachable,localPath))method.setAccessible(true);
        }
        private Object sequence(HunterEntity body)throws Exception{return ((Map<?,?>)active.get(null)).get(body);}
        boolean active(HunterEntity body){
            try{return sequence(body)!=null;}catch(Exception failure){throw new IllegalStateException(failure);}
        }
        private static Object value(Object record,String name)throws Exception{
            var method=record.getClass().getDeclaredMethod(name);method.setAccessible(true);return method.invoke(record);
        }
        private static String path(Path path){return path==null?"null":"id="+System.identityHashCode(path)+",target="+path.getTarget()
                +",nodes="+path.getNodeCount()+",index="+path.getNextNodeIndex()+",done="+path.isDone()+",reachable="+path.canReach();}
        private static String goals(HunterEntity body,boolean runningOnly){
            return body.goalSelector.getAvailableGoals().stream().filter(goal->!runningOnly||goal.isRunning())
                    .map(goal->goal.getPriority()+":"+goal.getGoal().getClass().getName()+goal.getGoal().getFlags()).toList().toString();
        }
        void observe(HunterEntity body,SocietyHunterProfile smith){
            try{
                Object current=sequence(body);
                if(current==null)return;
                observed=current;
                var level=(ServerLevel)body.level();long now=level.getGameTime();
                var site=(com.huntersandgates.city.infrastructure.InfrastructurePlan.Facility)workplace.invoke(null,body,smith);
                var anvil=(BlockPos)value(current,"anvil");var approach=(Path)value(current,"approach");
                long deadline=(Long)value(current,"deadline");
                boolean ownProfile=SocietyServices.nativeData(level.getServer()).getHunterProfile(smith.hunterId)==smith
                        &&HunterPresenceManager.profileFor(SocietyServices.nativeData(level.getServer()),body)==smith;
                boolean busy=com.huntersandgates.society.commerce.WorkshopPresentation.ownsActivity(body);
                boolean exists=site!=null&&anvil!=null&&(Boolean)existing.invoke(null,level,site,anvil);
                boolean reach=site!=null&&anvil!=null&&(Boolean)reachable.invoke(null,level,body,site,anvil);
                boolean pathValid=site!=null&&approach!=null&&(Boolean)localPath.invoke(null,level,site,approach);
                String guard=busy?"workshop-owns-activity":!ownProfile?"profile-changed":site==null?"workplace-invalid"
                        :!site.id().equals(value(current,"facility"))?"facility-changed":anvil!=null&&!exists?"anvil-changed"
                        :approach!=null&&body.isNoAi()?"ai-disabled":approach!=null&&now>deadline?"approach-expired"
                        :approach!=null&&body.getNavigation().getPath()!=approach?"route-replaced":approach!=null&&!pathValid?"path-invalid"
                        :approach!=null&&!reach?(body.getNavigation().isDone()?"path-done-outside-reach":"walking")
                        :!body.getNavigation().isDone()&&approach==null?"other-navigation":anvil!=null&&!reach?"station-out-of-reach"
                        :now<(Long)value(current,"next")?"waiting-for-swing":"swing-ready";
                String running=((GoalSelector)goals.get(body)).getAvailableGoals().stream().filter(g->g.isRunning())
                        .map(g->g.getPriority()+":"+g.getGoal().getClass().getName()+g.getGoal().getFlags()).toList().toString();
                last="bodyTicks="+body.tickCount+" worldTick="+now+" guard="+guard+" position="+body.position()
                        +" selectedAnvil="+anvil+" distanceSq="+(anvil==null?-1:body.position().distanceToSqr(Vec3.atBottomCenterOf(anvil)))
                        +" expectedPath={"+path(approach)+"} actualPath={"+path(body.getNavigation().getPath())+"} deadline="+deadline
                        +" next="+value(current,"next")+" remaining="+value(current,"remaining")+" target="+body.getTarget()
                        +" operational="+smith.operationalState+" country="+SocietyServices.state(level.getServer()).life().person(smith.hunterId).country()
                        +" nativeGoals="+running;
            }catch(Exception failure){error=failure.toString();}
        }
        void after(HunterEntity body){
            try{if(observed!=null&&sequence(body)==null&&firstEnd.equals("none")){
                firstEnd=last;com.mojang.logging.LogUtils.getLogger().info("HG_FORGE_JOURNEY_FIRST_END {}",firstEnd);
            }}catch(Exception failure){error=failure.toString();}
        }
    }
}
