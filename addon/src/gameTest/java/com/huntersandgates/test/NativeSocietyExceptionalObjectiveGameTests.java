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
                var observation=f.beginMovementObservation(plan);boolean observationReturned=false;
                try{
                    h.assertTrue(f.observedMovementPredicate(observation,
                            f.observedMovementValue(observation,0,f.observedMovementPosition(observation,f.guard.position()).distanceToSqr(f.start))>4
                            &&f.observedMovementValue(observation,1,plan.closestDistanceSquared())<f.observedMovementValue(observation,2,plan.initialDistanceSquared())-4),
                            "The actual native navigation moved the conserved individual toward its personally selected target");
                    observationReturned=true;
                }finally{f.finishMovementObservation(observation,observationReturned);}
                h.assertTrue(f.target.isAlive()&&f.target.getLastHurtByMob()==f.guard&&plan.acceptedHits()>0
                                &&plan.status()==EliteObjectives.Status.ACTIVE,
                        "Accepted native attacks are recorded, while the cancelled lethal event grants no objective completion");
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
        final Consumer<LivingDeathEvent> cancel=event->{
            observeGuardDeath(event);
            if(event.getEntity()==target&&cancelledDeaths==0){observeTargetCancellation(event);cancelledDeaths++;event.setCanceled(true);target.setHealth(6);}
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
            target.setNoAi(true);target.setPersistenceRequired();target.moveTo(Vec3.atBottomCenterOf(center.offset(-6,0,0)));
            target.setHealth(Math.min(12,target.getMaxHealth()));target.setTarget(guard);
            h.assertTrue(level.addFreshEntity(target)&&level.getEntity(target.getUUID())==target,"Actual native intruder joined before observation");
            try{
                var tag=GateBreakResponseManager.class.getDeclaredMethod("tagEscapedMob",Mob.class,UUID.class,int.class,String.class,BlockPos.class);
                tag.setAccessible(true);tag.invoke(null,target,incident,7,"HG observed native objective intruder",center);
            }catch(ReflectiveOperationException failure){throw new AssertionError("Pinned escaped-body provenance changed",failure);}
            h.assertTrue(state.disasters().incident(incident).orElseThrow().tracked()==1&&state.objectives().individuals()==0,
                    "One actual observed escape exists; the test has not selected, moved, struck or completed an individual objective");
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,LivingDeathEvent.class,cancel);listening=true;
            observeInitial();
        }

        // Four bounded fixture-local observation attempts; no native state is retained.
        private int observationAttempts;
        private static final int OBSERVATION_BYTES=8_192;
        private static final String OBSERVATION_MARKER="HG_NATIVE_OBJECTIVE_OBSERVATION";
        private boolean beginObservation(int bit){
            if(closed||(observationAttempts&bit)!=0)return false;
            observationAttempts|=bit;return true;
        }
        private Map<String,Object> observationRow(String role){
            var row=new LinkedHashMap<String,Object>();
            row.put("schema",1);row.put("role",role);row.put("incident",incident.toString());
            row.put("individual",individual.toString());row.put("snapshot_non_atomic",true);
            row.put("status","observed");row.put("sample_game_tick",Long.toString(level.getGameTime()));
            row.put("sample_guard_tick",guard==null?null:Integer.toString(guard.tickCount));
            return row;
        }
        private static void observationText(Map<String,Object> row,String key,String value){
            boolean truncated=value!=null&&value.length()>128;
            row.put(key,value==null?null:truncated?value.substring(0,128):value);
            row.put(key+"_truncated",truncated);
        }
        private static void observationPosition(Map<String,Object> row,String key,Vec3 value){
            row.put(key+"_available",value!=null);
            row.put(key+"_x",value==null?null:Double.toString(value.x));
            row.put(key+"_y",value==null?null:Double.toString(value.y));
            row.put(key+"_z",value==null?null:Double.toString(value.z));
        }
        private void observationActor(Map<String,Object> row,String key,Entity value){
            row.put(key+"_available",value!=null);
            row.put(key+"_uuid",value==null?null:value.getUUID().toString());
            observationText(row,key+"_class",value==null?null:value.getClass().getName());
            row.put(key+"_same_guard",value==guard&&value!=null);
            row.put(key+"_same_target",value==target&&value!=null);
            row.put(key+"_same_level",value==null?null:value.level()==level);
        }
        private void observationState(Map<String,Object> row){
            observationActor(row,"guard",guard);observationActor(row,"target",target);
            row.put("guard_alive",guard!=null&&guard.isAlive());row.put("guard_removed",guard!=null&&guard.isRemoved());
            row.put("guard_no_ai",guard==null?null:guard.isNoAi());
            row.put("target_alive",target!=null&&target.isAlive());row.put("target_removed",target!=null&&target.isRemoved());
        }
        private static void observationQuote(StringBuilder out,String value){
            out.append('"');
            for(int i=0;i<value.length();i++){
                char c=value.charAt(i);
                if(c=='"'||c=='\\')out.append('\\').append(c);
                else if(c>=32&&c<=126)out.append(c);
                else{
                    out.append("\\u");
                    for(int shift=12;shift>=0;shift-=4)out.append("0123456789abcdef".charAt((c>>shift)&15));
                }
            }
            out.append('"');
        }
        private static String observationJson(Map<String,Object> row){
            var out=new StringBuilder("{");boolean first=true;
            for(var entry:row.entrySet()){
                if(!first)out.append(',');first=false;
                observationQuote(out,entry.getKey());out.append(':');Object value=entry.getValue();
                if(value==null)out.append("null");
                else if(value instanceof Boolean||value instanceof Integer)out.append(value);
                else observationQuote(out,(String)value);
            }
            return out.append('}').toString();
        }
        private String observationRefusal(String role,String reason){
            var row=new LinkedHashMap<String,Object>();
            row.put("schema",1);row.put("role",role);row.put("incident",incident.toString());
            row.put("status","unavailable");row.put("reason",reason);return observationJson(row);
        }
        private void publishObservation(String role,Map<String,Object> row){
            if(closed)return;
            String json;
            try{
                json=observationJson(row); // ASCII escapes make char count the exact UTF-8 byte count.
                if(json.length()>OBSERVATION_BYTES)json=observationRefusal(role,"record_byte_limit");
            }catch(Throwable ignored){observationFailure(role);return;}
            // A logger may fail after accepting output: never retry that publication.
            try{com.mojang.logging.LogUtils.getLogger().info(OBSERVATION_MARKER+" {}",json);}catch(Throwable ignored){}
        }
        private void observationFailure(String role){
            try{
                if(!closed)com.mojang.logging.LogUtils.getLogger().info(OBSERVATION_MARKER+" {}",observationRefusal(role,"observer_error"));
            }catch(Throwable ignored){}
        }
        private void observeInitial(){
            boolean attempted=false;
            try{
                if(!beginObservation(1))return;attempted=true;
                var row=observationRow("initial");observationState(row);
                row.put("center_x",Integer.toString(center.getX()));row.put("center_y",Integer.toString(center.getY()));
                row.put("center_z",Integer.toString(center.getZ()));
                observationPosition(row,"original_start",start);
                observationPosition(row,"guard_position_observed",guard.position());
                observationPosition(row,"target_position_observed",target.position());
                publishObservation("initial",row);
            }catch(Throwable ignored){if(attempted)observationFailure("initial");}
        }
        private void observeDeath(String role,LivingDeathEvent event,net.minecraft.world.entity.LivingEntity victim){
            var row=observationRow(role);observationState(row);
            row.put("event_victim_same_guard",victim==guard);row.put("event_victim_same_target",victim==target);
            row.put("event_canceled_before",event.isCanceled());row.put("cancelled_deaths_before",Integer.toString(cancelledDeaths));
            var source=event.getSource();
            row.put("damage_source_available",source!=null);
            observationActor(row,"source_entity",source==null?null:source.getEntity());
            observationActor(row,"last_attacker_observed",victim.getLastHurtByMob());
            observationPosition(row,"guard_position_observed",guard.position());
            observationPosition(row,"target_position_observed",target.position());
            publishObservation(role,row);
        }
        private void observeTargetCancellation(LivingDeathEvent event){
            boolean attempted=false;
            try{
                if(!beginObservation(2))return;attempted=true;
                observeDeath("target_cancel_before",event,target);
            }catch(Throwable ignored){if(attempted)observationFailure("target_cancel_before");}
        }
        private void observeGuardDeath(LivingDeathEvent event){
            boolean attempted=false;
            try{
                if(closed||guard==null||event.getEntity()!=guard||!beginObservation(4))return;attempted=true;
                observeDeath("guard_death_notification",event,guard);
            }catch(Throwable ignored){if(attempted)observationFailure("guard_death_notification");}
        }
        private static final class MovementObservation {
            final Map<String,Object> row;
            boolean positionEvaluated,displacementEvaluated,closestEvaluated,initialEvaluated,predicateEvaluated,predicate,observerError;
            double x,y,z,displacement,closest,initial;
            MovementObservation(Map<String,Object> row){this.row=row;}
        }
        private MovementObservation beginMovementObservation(EliteObjectives.Plan plan){
            boolean attempted=false;
            try{
                if(!beginObservation(8))return null;attempted=true;
                var row=observationRow("movement_assertion");observationState(row);
                row.put("snapshot_boundary","before_original_predicate");
                row.put("plan_individual",plan.individual().toString());row.put("plan_sequence",Long.toString(plan.sequence()));
                row.put("plan_goal",plan.goal().name());row.put("plan_status",plan.status().name());
                row.put("plan_target",plan.target()==null?null:plan.target().toString());
                row.put("plan_target_same_fixture_target",target!=null&&target.getUUID().equals(plan.target()));
                row.put("plan_started_tick",Long.toString(plan.started()));row.put("plan_observed_tick",Long.toString(plan.observed()));
                row.put("plan_updated_tick",Long.toString(plan.updated()));row.put("plan_last_hit_tick",Long.toString(plan.lastHit()));
                row.put("plan_accepted_hits",Integer.toString(plan.acceptedHits()));
                observationActor(row,"guard_current_target_observed",guard.getTarget());
                observationPosition(row,"original_start",start);
                return new MovementObservation(row);
            }catch(Throwable ignored){if(attempted)observationFailure("movement_assertion");return null;}
        }
        private Vec3 observedMovementPosition(MovementObservation observation,Vec3 value){
            try{
                if(observation!=null&&!closed&&value!=null){
                    observation.x=value.x;observation.y=value.y;observation.z=value.z;observation.positionEvaluated=true;
                }
            }catch(Throwable ignored){if(observation!=null)observation.observerError=true;}
            return value;
        }
        private double observedMovementValue(MovementObservation observation,int operand,double value){
            try{
                if(observation!=null&&!closed){
                    if(operand==0){observation.displacement=value;observation.displacementEvaluated=true;}
                    else if(operand==1){observation.closest=value;observation.closestEvaluated=true;}
                    else if(operand==2){observation.initial=value;observation.initialEvaluated=true;}
                }
            }catch(Throwable ignored){if(observation!=null)observation.observerError=true;}
            return value;
        }
        private boolean observedMovementPredicate(MovementObservation observation,boolean value){
            try{if(observation!=null&&!closed){observation.predicate=value;observation.predicateEvaluated=true;}}
            catch(Throwable ignored){if(observation!=null)observation.observerError=true;}
            return value;
        }
        private void finishMovementObservation(MovementObservation observation,boolean returned){
            try{
                if(observation==null||closed)return;
                var row=observation.row;
                row.put("original_position_evaluated",observation.positionEvaluated);
                row.put("original_position_x",observation.positionEvaluated?Double.toString(observation.x):null);
                row.put("original_position_y",observation.positionEvaluated?Double.toString(observation.y):null);
                row.put("original_position_z",observation.positionEvaluated?Double.toString(observation.z):null);
                row.put("displacement_evaluated",observation.displacementEvaluated);
                row.put("displacement_squared",observation.displacementEvaluated?Double.toString(observation.displacement):null);
                row.put("closest_evaluated",observation.closestEvaluated);
                row.put("closest_squared",observation.closestEvaluated?Double.toString(observation.closest):null);
                row.put("initial_evaluated",observation.initialEvaluated);
                row.put("initial_squared",observation.initialEvaluated?Double.toString(observation.initial):null);
                row.put("predicate_evaluated",observation.predicateEvaluated);
                row.put("predicate_value",observation.predicateEvaluated?observation.predicate:null);
                row.put("assertion_returned",returned);row.put("observer_error",observation.observerError);
                publishObservation("movement_assertion",row);
            }catch(Throwable ignored){observationFailure("movement_assertion");}
        }
        EliteObjectives.Plan plan(){return state.objectives().current(individual).orElseThrow();}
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
