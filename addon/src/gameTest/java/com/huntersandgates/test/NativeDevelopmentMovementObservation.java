package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.city.infrastructure.DevelopmentBlueprint;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.society.SocietyServicesCarrier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Opt-in, bounded observation of the original development worker. This
 * GameTest-source listener never drives work or queries a new native path.
 * The original full-shop test and its acceptance contract remain unchanged. */
@EventBusSubscriber(modid=HuntersGatesTestMod.MOD_ID)
public final class NativeDevelopmentMovementObservation {
    private static final boolean ENABLED=Boolean.getBoolean("huntersgates.development.observeMovement53");
    private static final int FIRST=64,TAIL=256,NODES=64;
    private static final Map<String,Window> WINDOWS=new LinkedHashMap<>();
    private static MinecraftServer observedServer;
    private static CityLifeState.DevelopmentProject observedProject;
    private static List<DevelopmentBlueprint.Step> steps=List.of();
    private static UUID observedWorker;
    private static long firstTick=-1,lastTick=-1;
    private static long entityPreCalls,entityPostCalls,serverPostCalls;
    private static String observationError="";
    private static java.lang.reflect.Field savedDataCache;
    private NativeDevelopmentMovementObservation(){}

    private static final class Window {
        long observed;
        final List<Map<String,Object>> first=new ArrayList<>();
        final ArrayDeque<Map<String,Object>> tail=new ArrayDeque<>();
        void add(Map<String,Object> row){
            row.put("phase_sequence",++observed);
            if(first.size()<FIRST)first.add(row);
            else{tail.addLast(row);while(tail.size()>TAIL)tail.removeFirst();}
        }
        Map<String,Object> result(){return Map.of("observed",observed,"first",first,"tail",List.copyOf(tail));}
    }
    @SubscribeEvent(priority=EventPriority.LOWEST,receiveCanceled=true)
    public static void beforeEntity(EntityTickEvent.Pre event){
        if(ENABLED&&event.getEntity() instanceof Villager body&&body.level() instanceof ServerLevel level){
            entityPreCalls++;
            observe("entity_pre_lowest",level,body,event.isCanceled());
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void afterEntity(EntityTickEvent.Post event){
        if(ENABLED&&event.getEntity() instanceof Villager body&&body.level() instanceof ServerLevel level){
            entityPostCalls++;
            observe("entity_post_lowest",level,body,false);
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void afterServer(ServerTickEvent.Post event){
        if(!ENABLED)return;
        serverPostCalls++;if(observedServer==null)observedServer=event.getServer();
        if(!ModList.get().isLoaded("hunter_society"))return;
        var state=existingState(event.getServer());var project=state==null?null:state.development();
        if(project==null||project.worker()==null)return;
        var level=event.getServer().overworld();
        if(level.getEntity(project.worker()) instanceof Villager body)observe("server_post_lowest",level,body,false);
    }
    private static void observe(String phase,ServerLevel level,Villager body,boolean canceled){
        if(!ModList.get().isLoaded("hunter_society")||level!=level.getServer().overworld()
                ||!body.isAlive()||body.isRemoved()||observedWorker!=null&&!observedWorker.equals(body.getUUID()))return;
        try{
            var state=existingState(level.getServer());var project=state==null?null:state.development();
            if(project==null||project.cursor()<52||project.cursor()>54||!body.getUUID().equals(project.worker())
                    ||level.getEntity(project.worker())!=body||observedProject!=null&&project!=observedProject)return;
            var worker=state.civilian(project.worker());if(worker==null)return;
            if(observedProject==null){
                var facility=InfrastructureServer.facility(level,project.facility()).orElse(null);
                if(facility==null)return;
                observedServer=level.getServer();observedProject=project;observedWorker=project.worker();
                steps=DevelopmentBlueprint.steps(facility);firstTick=level.getGameTime();
            }
            lastTick=level.getGameTime();
            var row=new LinkedHashMap<String,Object>();
            row.put("tick",lastTick);row.put("day_time",level.getDayTime());row.put("entity_tick",body.tickCount);
            row.put("pre_event_canceled",canceled);row.put("cursor",project.cursor());row.put("escrow",project.escrow());
            row.put("cargo_item",field(project,"cargoItem"));row.put("cargo_count",field(project,"cargoCount"));
            row.put("last_paid_tick",field(project,"lastBuildTick"));
            row.put("position",vector(body.position()));row.put("delta",vector(body.getDeltaMovement()));
            row.put("on_ground",body.onGround());row.put("passenger",body.isPassenger());
            row.put("body_box",List.of(body.getBoundingBox().minX,body.getBoundingBox().minY,body.getBoundingBox().minZ,
                    body.getBoundingBox().maxX,body.getBoundingBox().maxY,body.getBoundingBox().maxZ));
            row.put("horizontal_collision",body.horizontalCollision);row.put("vertical_collision",body.verticalCollision);
            row.put("native_speed",body.getSpeed());row.put("forward_input",field(body,"zza"));
            row.put("strafe_input",field(body,"xxa"));row.put("jumping",field(body,"jumping"));
            row.put("native_profession",String.valueOf(BuiltInRegistries.VILLAGER_PROFESSION.getKey(body.getVillagerData().getProfession())));
            row.put("city_job",worker.job().name());row.put("city_routine",worker.routine().name());
            row.put("location",worker.location());row.put("destination",worker.destination());
            row.put("trip",worker.trip()==null?"":worker.trip().toString());
            if(project.cursor()<steps.size())row.put("work_target",position(steps.get(project.cursor()).position()));
            var navigation=body.getNavigation();var active=navigation.getPath();var control=body.getMoveControl();
            row.put("navigation_done",navigation.isDone());row.put("navigation_tick",field(navigation,"tick"));
            row.put("navigation_cache_target",String.valueOf(navigation.getTargetPos()));row.put("navigation_path",path(active));
            row.put("move_control",Map.of("operation",field(control,"operation"),"has_wanted",control.hasWanted(),
                    "wanted",List.of(control.getWantedX(),control.getWantedY(),control.getWantedZ()),"speed_modifier",control.getSpeedModifier()));
            var brain=body.getBrain();var walk=brain.getMemory(MemoryModuleType.WALK_TARGET).orElse(null);
            row.put("brain_walk_target",walk==null?Map.of("present",false):Map.of("present",true,
                    "position",vector(walk.getTarget().currentPosition()),"block",position(walk.getTarget().currentBlockPosition()),
                    "close_enough",walk.getCloseEnoughDist(),"speed_modifier",walk.getSpeedModifier()));
            var brainPath=brain.getMemory(MemoryModuleType.PATH).orElse(null);row.put("brain_path",path(brainPath));
            row.put("brain_path_is_navigation_path",brainPath!=null&&brainPath==active);
            row.put("brain_activities",brain.getActiveActivities().stream().map(a->String.valueOf(BuiltInRegistries.ACTIVITY.getKey(a))).sorted().toList());
            row.put("brain_cannot_reach_since",brain.getMemory(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE).orElse(-1L));
            var job=brain.getMemory(MemoryModuleType.JOB_SITE).orElse(null);
            row.put("brain_job_site",job==null?Map.of("present",false):Map.of("present",true,
                    "dimension",job.dimension().location().toString(),"block",position(job.pos())));
            WINDOWS.computeIfAbsent(phase,key->new Window()).add(row);
        }catch(RuntimeException failure){observationError=failure.toString();}
    }
    /** Inspect only already-loaded native SavedData. Calling a normal service
     * accessor could initialize or bind state, which an observer must not do. */
    private static CityLifeState existingState(MinecraftServer server){
        try{
            if(savedDataCache==null){
                savedDataCache=net.minecraft.world.level.storage.DimensionDataStorage.class.getDeclaredField("cache");
                savedDataCache.setAccessible(true);
            }
            var cache=(Map<?,?>)savedDataCache.get(server.overworld().getDataStorage());
            for(var data:cache.values())if(data instanceof SocietyServicesCarrier carrier){
                if(carrier.hg$getQuarantinedServices()!=null)return null;
                var services=carrier.hg$getServices();return services==null?null:services.cityLife();
            }
        }catch(ReflectiveOperationException|RuntimeException failure){observationError=failure.toString();}
        return null;
    }
    private static Map<String,Object> path(net.minecraft.world.level.pathfinder.Path path){
        if(path==null)return Map.of("present",false);
        var row=new LinkedHashMap<String,Object>();row.put("present",true);
        row.put("object_identity",System.identityHashCode(path));row.put("target",position(path.getTarget()));
        row.put("can_reach",path.canReach());row.put("done",path.isDone());row.put("node_count",path.getNodeCount());
        row.put("next_index",path.getNextNodeIndex());
        row.put("next",path.isDone()?List.of():position(path.getNextNodePos()));
        row.put("end",path.getEndNode()==null?List.of():position(path.getEndNode().asBlockPos()));
        var nodes=new ArrayList<List<Integer>>();for(int i=0;i<Math.min(NODES,path.getNodeCount());i++)nodes.add(position(path.getNode(i).asBlockPos()));
        row.put("nodes",nodes);row.put("nodes_truncated",path.getNodeCount()>NODES);return row;
    }
    private static Object field(Object owner,String name){
        for(Class<?> type=owner.getClass();type!=null;type=type.getSuperclass())try{
            var field=type.getDeclaredField(name);field.setAccessible(true);var value=field.get(owner);
            return value==null?"null":value instanceof Number||value instanceof Boolean||value instanceof String?value:value.toString();
        }catch(NoSuchFieldException absent){continue;}
        catch(ReflectiveOperationException|RuntimeException unavailable){return "unavailable:"+unavailable.getClass().getSimpleName();}
        return "unavailable:missing_field";
    }
    private static List<Double> vector(Vec3 value){return List.of(value.x,value.y,value.z);}
    private static List<Integer> position(BlockPos value){return List.of(value.getX(),value.getY(),value.getZ());}
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void stopped(ServerStoppedEvent event){
        if(!ENABLED||observedServer!=null&&observedServer!=event.getServer())return;
        try{
            var result=new LinkedHashMap<String,Object>();result.put("scope","Read-only actual worker observations around cursors52-54; no path query, work call, movement, Brain/clock mutation or acceptance change.");
            result.put("property","huntersgates.development.observeMovement53");result.put("event_priority","LOWEST; relative order among LOWEST city/observer listeners is unspecified. Cursor and last-paid-tick fields record the observed phase.");
            result.put("project_observed",observedProject!=null);
            result.put("listener_calls",Map.of("villager_pre",entityPreCalls,"villager_post",entityPostCalls,"server_post",serverPostCalls));
            result.put("worker",String.valueOf(observedWorker));result.put("first_tick",firstTick);result.put("last_tick",lastTick);
            result.put("limits",Map.of("first_per_phase",FIRST,"tail_per_phase",TAIL,"path_nodes",NODES));
            result.put("observation_error",observationError);var windows=new LinkedHashMap<String,Object>();
            WINDOWS.forEach((key,value)->windows.put(key,value.result()));result.put("phases",windows);
            var folder=Path.of("development-journey-evidence");Files.createDirectories(folder);
            Files.writeString(folder.resolve("movement-53-phases.json"),new GsonBuilder().setPrettyPrinting().create().toJson(result)+"\n");
        }catch(Exception failure){com.mojang.logging.LogUtils.getLogger().error("Could not save optional development movement observations",failure);}
        finally{WINDOWS.clear();observedServer=null;observedProject=null;observedWorker=null;steps=List.of();firstTick=-1;lastTick=-1;observationError="";entityPreCalls=0;entityPostCalls=0;serverPostCalls=0;}
    }
}
