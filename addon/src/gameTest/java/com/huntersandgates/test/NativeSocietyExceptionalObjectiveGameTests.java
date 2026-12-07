package com.huntersandgates.test;

import com.huntersandgates.monster.*;
import com.nexshey.huntersociety.gate.GateBreakResponseManager;
import java.lang.reflect.Field;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Actual native navigation/combat and existing disaster consequences, never a scripted kill or completion. */
@GameTestHolder("huntersgates") @PrefixGameTestTemplate(false)
public final class NativeSocietyExceptionalObjectiveGameTests {
    private static final TicketType<UUID> TERRAIN=TicketType.create("hg_individual_objective_fixture",UUID::compareTo);
    @GameTest(template="empty",timeoutTicks=12_000,batch="native_individual_objective")
    public static void exceptionalIndividualPursuesObservedThreatThroughRealNativeCombatAndReload(GameTestHelper h){
        if(!ModList.get().isLoaded("hunter_society")){h.succeed();return;}
        NativeSocietyEncounterGameTests.prepareNativeBridge(h);
        var level=h.getLevel();var base=h.absolutePos(new BlockPos(4,40,4));
        var home=MonsterSocietyState.Region.atBlock(base.getX(),base.getZ());
        var center=new BlockPos(Math.clamp(base.getX(),home.x()*256+24,home.x()*256+232),base.getY(),
                Math.clamp(base.getZ(),home.z()*256+24,home.z()*256+232));
        var token=UUID.randomUUID();var chunks=new ArrayList<ChunkPos>();
        for(int x=(center.getX()-48)>>4;x<=(center.getX()+48)>>4;x++)
            for(int z=(center.getZ()-48)>>4;z<=(center.getZ()+48)>>4;z++){
                var chunk=new ChunkPos(x,z);chunks.add(chunk);level.getChunkSource().addRegionTicket(TERRAIN,chunk,2,token,true);
            }
        cleanup(h,()->chunks.forEach(c->level.getChunkSource().removeRegionTicket(TERRAIN,c,2,token,true)));
        h.startSequence().thenWaitUntil(()->{
            h.assertTrue(MonsterTerrain.loadedArea(level,center,48),"Scoped native navigation terrain is loaded");
            for(var chunk:chunks)h.assertTrue(level.isPositionEntityTicking(chunk.getWorldPosition()),"Native fixture entity sections are ticking");
        }).thenExecute(()->start(h,center));
    }
    private static void start(GameTestHelper h,BlockPos center){
        var f=new Fixture(h,center);cleanup(h,f::close);
        try{f.prepare();}catch(RuntimeException|Error failure){f.close();throw failure;}
        h.startSequence().thenWaitUntil(()->h.assertTrue(f.cancelledDeaths==1,
                "The original elite must approach and land a native lethal attack; "+f.diagnostic()))
            .thenExecute(()->{
                var plan=f.plan();
                String cancelledDeath=f.cancelledDeathDiagnostic(plan);
                com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_OBJECTIVE_CANCELLED_DEATH {}",cancelledDeath);
                h.assertTrue(f.guard.position().distanceToSqr(f.start)>4&&plan.closestDistanceSquared()<plan.initialDistanceSquared()-4,
                        "The actual native navigation moved the conserved individual toward its personally selected target: "
                                +"start="+f.start+" displacementSquared="+f.guard.position().distanceToSqr(f.start)
                                +" initialDistanceSquared="+plan.initialDistanceSquared()
                                +" closestDistanceSquared="+plan.closestDistanceSquared()+" "+f.diagnostic());
                h.assertTrue(f.target.isAlive()&&f.target.getLastHurtByMob()==f.guard&&plan.acceptedHits()>0
                                &&plan.status()==EliteObjectives.Status.ACTIVE,
                        "Accepted native attacks are recorded, while the cancelled lethal event grants no objective completion; "+cancelledDeath);
                h.assertTrue(f.state.disasters().incident(f.incident).orElseThrow().confirmedLosses()==0,
                        "The existing disaster owner also rejects the cancelled death");
                h.assertTrue(f.campaign.equals(f.state.campaign(f.home).orElseThrow()),
                        "A specific personal pursuit did not rewrite the colony's independent SUSTAIN campaign");
                NeoForge.EVENT_BUS.unregister(f.cancel);f.listening=false;
            }).thenWaitUntil(()->{
                h.assertTrue(f.plan().status()==EliteObjectives.Status.COMPLETED,
                        "Only another real accepted native attack can complete the exact target; "+f.diagnostic());
                h.assertTrue(f.state.disasters().incident(f.incident).orElseThrow().confirmedLosses()==1,
                        "The original escaped-body owner must confirm the actual casualty");
            }).thenExecute(()->{
                f.completed=f.plan();
                h.assertTrue(!f.target.isAlive()&&f.completed.target().equals(f.target.getUUID())&&f.completed.acceptedHits()>0,
                        "The native post-death callback records this exact body rather than inferred disappearance");
                h.assertTrue(f.state.totalRegionPopulation(f.home)==f.population&&f.state.elite(f.home).orElseThrow().id().equals(f.individual)
                                &&f.state.colony(f.home).orElseThrow().stock()==f.stock-1,
                        "One original projection supply was spent; the champion, population and other resources were conserved");
                var reloaded=MonsterSocietySavedData.load(f.saved.save(new CompoundTag(),f.level.registryAccess()),f.level.registryAccess());
                h.assertTrue(reloaded.healthy(f.level.getSeed())&&Arrays.equals(f.state.encode(),reloaded.state().encode())
                                &&reloaded.state().objectives().current(f.individual).orElseThrow().equals(f.completed)
                                &&reloaded.state().disasters().incident(f.incident).orElseThrow().confirmedLosses()==1,
                        "The existing native SavedData retains exact personal progress and the original world casualty together");
            }).thenIdle(25).thenExecute(()->{
                // A terminal personal objective may legitimately move into the
                // bounded history when ordinary observation starts another
                // pursuit or recovery. Its exact completion is immutable in
                // either location; requiring it to stay current would prohibit
                // the independent decisions this feature is intended to allow.
                var plans=new ArrayList<>(f.state.objectives().history(f.individual));
                plans.add(f.plan());
                var original=plans.stream().filter(p->p.sequence()==f.completed.sequence()).toList();
                long victimPlans=plans.stream().filter(p->f.target.getUUID().equals(p.target())).count();
                long casualties=f.state.disasters().incident(f.incident).orElseThrow().confirmedLosses();
                String replay="original="+f.completed+" retained="+plans+" victimPlans="+victimPlans
                        +" casualties="+casualties;
                h.assertTrue(original.size()==1&&original.getFirst().equals(f.completed)
                                &&victimPlans==1&&casualties==1,
                        "Further real server ticks retain exactly one unchanged original completion and casualty: "+replay);
                h.assertTrue(f.state.objectives().individuals()==1
                                &&f.state.elite(f.home).orElseThrow().id().equals(f.individual)
                                &&plans.stream().allMatch(p->p.individual().equals(f.individual)&&p.home().equals(f.home))
                                &&f.state.objectives().history(f.individual).size()<=EliteObjectives.MAX_HISTORY,
                        "Later decisions belong to the same conserved individual and bounded history: "+replay);
                var reloaded=MonsterSocietySavedData.load(f.saved.save(new CompoundTag(),f.level.registryAccess()),f.level.registryAccess());
                h.assertTrue(reloaded.healthy(f.level.getSeed())&&Arrays.equals(f.state.encode(),reloaded.state().encode()),
                        "Original completion and any subsequent legitimate decision retain their exact existing native checkpoint");
                com.mojang.logging.LogUtils.getLogger().info("HG_NATIVE_OBJECTIVE_REPLAY originalSequence={} currentSequence={} retainedPlans={} originalVictimPlans={} casualties={}",
                        f.completed.sequence(),f.plan().sequence(),plans.size(),victimPlans,casualties);
            }).thenSucceed();
    }
    private static void cleanup(GameTestHelper h,Runnable task){
        h.testInfo.addListener(new GameTestListener(){
            boolean closed;
            private void close(){if(!closed){closed=true;task.run();}}
            public void testStructureLoaded(GameTestInfo info){}
            public void testPassed(GameTestInfo info,GameTestRunner runner){close();}
            public void testFailed(GameTestInfo info,GameTestRunner runner){
                com.mojang.logging.LogUtils.getLogger().error("Native individual objective test failed",info.getError());close();
            }
            public void testAddedForRerun(GameTestInfo old,GameTestInfo next,GameTestRunner runner){close();}
        });
    }
    private static final class Fixture implements AutoCloseable {
        final GameTestHelper h;final ServerLevel level;final MinecraftServer server;final BlockPos center;
        final MonsterSocietyState.Region home;final MonsterSocietyState state;final MonsterSocietySavedData saved;
        final UUID individual,incident=UUID.randomUUID();final MonsterCampaigns.Plan campaign;final int population,stock;
        final List<Runnable> restores=new ArrayList<>();final Map<BlockPos,BlockState> blocks=new LinkedHashMap<>();
        TestHunters observer;MonsterGuardEntity guard;Mob target;Vec3 start;EliteObjectives.Plan completed;
        int cancelledDeaths;boolean listening,closed;
        LivingDeathEvent firstDeathEvent;
        String firstDeathSnapshot="unobserved";
        final Consumer<LivingDeathEvent> cancel=event->{
            if(event.getEntity()==target&&cancelledDeaths==0){
                firstDeathEvent=event;
                firstDeathSnapshot="beforeFixture={"+deathSnapshot(event)+"}";
                cancelledDeaths++;event.setCanceled(true);target.setHealth(6);
                firstDeathSnapshot+=" afterFixture={cancelled="+event.isCanceled()+" health="+target.getHealth()
                        +" maxHealth="+target.getMaxHealth()+" absorption="+target.getAbsorptionAmount()+" alive="+target.isAlive()+"}";
            }
        };
        Fixture(GameTestHelper h,BlockPos center){
            this.h=h;this.center=center;level=h.getLevel();server=level.getServer();
            home=MonsterSocietyState.Region.atBlock(center.getX(),center.getZ());
            state=ExceptionalObjectiveFixture.mature(level.getSeed(),home);saved=new MonsterSocietySavedData(state);
            individual=state.elite(home).orElseThrow().id();campaign=state.campaign(home).orElseThrow();
            population=state.totalRegionPopulation(home);stock=state.colony(home).orElseThrow().stock();
        }
        @SuppressWarnings("unchecked") private void isolate(Class<?> owner,String field,Object replacement){
            try{
                Field f=owner.getDeclaredField(field);f.setAccessible(true);
                var map=(Map<MinecraftServer,Object>)f.get(null);boolean present=map.containsKey(server);Object prior=map.get(server);
                map.put(server,replacement);restores.add(()->{if(present)map.put(server,prior);else map.remove(server);});
            }catch(ReflectiveOperationException failure){throw new AssertionError("Native fixture owner changed: "+field,failure);}
        }
        void prepare(){
            isolate(MonsterSocietyServer.class,"ACTIVE",saved);
            isolate(MonsterGuardRuntime.class,"ACTIVE",new LinkedHashMap<>());
            isolate(MonsterGuardRuntime.class,"CORES",new LinkedHashMap<>());
            for(String field:List.of("WATCHED","DEATHS","REINFORCEMENT","LOADED_THREATS"))
                isolate(NativeMonsterGateBridge.class,field,new LinkedHashMap<>());
            for(int x=-18;x<=18;x++)for(int z=-18;z<=18;z++)for(int y=-1;y<=3;y++){
                var pos=center.offset(x,y,z);
                h.assertTrue(level.getBlockEntity(pos)==null,"Disposable navigation terrain does not replace a native block entity");
                blocks.put(pos,level.getBlockState(pos));level.setBlock(pos,y<0?Blocks.STONE.defaultBlockState():Blocks.AIR.defaultBlockState(),3);
            }
            observer=TestHunters.unawakened(h);observer.player.setGameMode(GameType.CREATIVE);
            observer.player.moveTo(Vec3.atBottomCenterOf(center.offset(0,0,12)));level.addNewPlayer(observer.player);
            try{
                var method=MonsterGuardRuntime.class.getDeclaredMethod("admitGuard",ServerPlayer.class,MonsterSocietySavedData.class,
                        MonsterSocietyState.Region.class,BlockPos.class,boolean.class);method.setAccessible(true);
                guard=(MonsterGuardEntity)method.invoke(null,observer.player,saved,home,center,false);
            }catch(ReflectiveOperationException failure){throw new AssertionError("Existing native physical admission changed",failure);}
            h.assertTrue(guard!=null&&guard.role()==MonsterPresences.Role.EXCEPTIONAL&&guard.individualId().equals(individual)
                            &&level.getEntity(guard.getUUID())==guard&&!guard.isNoAi(),
                    "The existing owner admitted its original champion into the actual level and physical lease table");
            start=guard.position();guard.getRandom().setSeed(41);
            target=EntityType.HUSK.create(level);h.assertTrue(target!=null,"The registered native target exists");
            // Native admission can use any of its eight supported offsets, not
            // just the preferred +6 X column. Keep the intended twelve-block
            // separation on the original flat pad even when admission falls
            // back; the old fixed -6 X spawn could overlap the admitted guard.
            var admitted=guard.blockPosition();
            int xDirection=Integer.signum(admitted.getX()-center.getX());
            int zDirection=Integer.signum(admitted.getZ()-center.getZ());
            h.assertTrue(Math.abs(xDirection)+Math.abs(zDirection)==1,
                    "Native admission used a cardinal projection offset");
            var intruder=new BlockPos(admitted.getX()-12*xDirection,center.getY(),admitted.getZ()-12*zDirection);
            target.setNoAi(true);target.setPersistenceRequired();target.moveTo(Vec3.atBottomCenterOf(intruder));
            h.assertTrue(start.distanceToSqr(target.position())>=144,
                    "Original native pursuit starts at least twelve blocks apart: guard="+start+" target="+target.position());
            target.setHealth(Math.min(12,target.getMaxHealth()));target.setTarget(guard);
            h.assertTrue(level.addFreshEntity(target)&&level.getEntity(target.getUUID())==target,"Actual native intruder joined before observation");
            try{
                var tag=GateBreakResponseManager.class.getDeclaredMethod("tagEscapedMob",Mob.class,UUID.class,int.class,String.class,BlockPos.class);
                tag.setAccessible(true);tag.invoke(null,target,incident,7,"HG observed native objective intruder",center);
            }catch(ReflectiveOperationException failure){throw new AssertionError("Pinned escaped-body provenance changed",failure);}
            h.assertTrue(state.disasters().incident(incident).orElseThrow().tracked()==1&&state.objectives().individuals()==0,
                    "One actual observed escape exists; the test has not selected, moved, struck or completed an individual objective");
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,LivingDeathEvent.class,cancel);listening=true;
        }
        EliteObjectives.Plan plan(){return state.objectives().current(individual).orElseThrow();}
        String cancelledDeathDiagnostic(EliteObjectives.Plan plan){
            return "conjuncts={targetAlive="+target.isAlive()+" lastHurtByGuard="+(target.getLastHurtByMob()==guard)
                    +" acceptedHitsPositive="+(plan.acceptedHits()>0)+" objectiveActive="+(plan.status()==EliteObjectives.Status.ACTIVE)
                    +"} acceptedHits="+plan.acceptedHits()+" objectiveStatus="+plan.status()+" cancelledDeaths="+cancelledDeaths
                    +" firstDeathFinalCancelled="+(firstDeathEvent==null?"unobserved":firstDeathEvent.isCanceled())
                    +" firstDeath="+firstDeathSnapshot+" current={worldTick="+level.getGameTime()+" "+guardObservation()
                    +" targetTicks="+target.tickCount+" targetHealth="+target.getHealth()+" targetMaxHealth="+target.getMaxHealth()
                    +" targetAbsorption="+target.getAbsorptionAmount()
                    +" "+diagnostic()+"}";
        }
        String deathSnapshot(LivingDeathEvent event){
            var source=event.getSource();
            return "worldTick="+level.getGameTime()+" sourceType="+source.typeHolder().unwrapKey()
                    .map(key->key.location().toString()).orElse("unregistered")
                    +" causingEntity="+entityIdentity(source.getEntity())+" causingEntityIsGuard="+(source.getEntity()==guard)
                    +" directEntity="+entityIdentity(source.getDirectEntity())+" directEntityIsGuard="+(source.getDirectEntity()==guard)
                    +" cancelled="+event.isCanceled()+" targetTicks="+target.tickCount+" targetHealth="+target.getHealth()
                    +" targetMaxHealth="+target.getMaxHealth()+" targetAbsorption="+target.getAbsorptionAmount()+" targetAlive="+target.isAlive()
                    +" targetRemoved="+target.isRemoved()+" lastAttacker="+entityIdentity(target.getLastHurtByMob())
                    +" "+guardObservation()+" plan="+state.objectives().current(individual);
        }
        String guardObservation(){
            return guard==null?"guard=missing":"guard={identity="+entityIdentity(guard)+" species="+guard.species()
                    +" leaseSpecies="+(guard.lease()==null?"missing":guard.lease().species())+" role="+guard.role()
                    +" individual="+guard.individualId()+" trait="+state.elite(home).map(elite->elite.trait().name()).orElse("missing")
                    +" ticks="+guard.tickCount+" health="+guard.getHealth()+" absorption="+guard.getAbsorptionAmount()+"}";
        }
        static String entityIdentity(Entity entity){return entity==null?"none":entity.getType()+"/"+entity.getUUID();}
        String diagnostic(){
            return "plan="+state.objectives().current(individual)+" guard="+(guard==null?"missing":guard.position()+" target="+guard.getTarget()
                    +" ai="+!guard.isNoAi()+" path="+guard.getNavigation().getPath()+" ticks="+guard.tickCount)
                    +" victim="+(target==null?"missing":target.getHealth()+" alive="+target.isAlive()+" attacker="+target.getLastHurtByMob());
        }
        @Override public void close(){
            if(closed)return;closed=true;
            if(listening)NeoForge.EVENT_BUS.unregister(cancel);
            if(target!=null)target.discard();
            if(guard!=null){MonsterGuardRuntime.finish(state,guard);guard.discard();}
            if(observer!=null)observer.close();
            for(var iterator=restores.listIterator(restores.size());iterator.hasPrevious();)iterator.previous().run();
            blocks.forEach((pos,block)->level.setBlock(pos,block,3));
        }
    }
    private NativeSocietyExceptionalObjectiveGameTests(){}
}
