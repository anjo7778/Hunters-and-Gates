package com.huntersandgates.test.client;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.society.*;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.transport.service.*;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ChunkResult;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import org.mtr.core.data.Rail;
import org.mtr.core.data.TransportMode;
import org.mtr.core.data.Vehicle;
import org.mtr.core.operation.DeleteDataRequest;

/** Disposable rendered component, adapted from the reviewed native charter
 * catalog fixture. Production templates build its physical endpoints before
 * the ordinary native registration tick starts. This is not world-generation,
 * flight, arrival or save/reopen acceptance. */
final class NativeBoardingAirFixture implements AutoCloseable {
    static final String LINK="mtr/native_rendered_boarding_component";
    private static final int X=1_231_000,Z=1_231_000,Y=72;
    private static final int MAX_LOADING=4,COPY_POSITIONS_PER_TICK=2048,MAX_PROGRESS_LOGS=1024;
    private static final TicketType<ChunkPos> PRELOAD=TicketType.create("huntersgates_boarding_component_preload",Comparator.comparingLong(ChunkPos::toLong));
    private static final org.slf4j.Logger LOG=com.mojang.logging.LogUtils.getLogger();
    final ServerLevel level;
    final RailInfrastructurePlan plan;
    final RailInfrastructurePlan.Stop origin,destination;
    final InfrastructurePlan infrastructure;
    private final HunterSocietySavedData data;
    private final SocietyServicesCarrier carrier;
    private final SocietyServicesState previousServices;
    private final Tag previousQuarantine;
    private final Map<ServerLevel,InfrastructureSavedData> infrastructureOwners;
    private final InfrastructureSavedData previousInfrastructure;
    private final Map<ServerLevel,Object> railOwners;
    private final Object previousRail,installedRail;
    private final Map<ServerLevel,Map<Long,Vehicle>> fleetCache;
    private Map<Long,Vehicle> previousFleet;
    private final Map<BlockPos,BlockState> originalBlocks=new LinkedHashMap<>();
    private final Set<Long> forcedChunks=new LinkedHashSet<>();
    private final Set<ChunkPos> preloadTickets=new LinkedHashSet<>();
    private final ArrayDeque<EndpointChunk> unrequested=new ArrayDeque<>();
    private final Map<EndpointChunk,CompletableFuture<ChunkResult<ChunkAccess>>> loading=new LinkedHashMap<>();
    private final InfrastructureSavedData completed;
    private final SocietyServicesState componentServices=new SocietyServicesState();
    private final java.lang.reflect.Method nativeFullRequest;
    private final long constructionStarted=System.nanoTime();
    private final int endpointChunks;
    private EndpointChunk copying;
    private ProtoChunk template;
    private int copyIndex,completedChunks;
    private long lastBuildTick=Long.MIN_VALUE;
    private int requestedChunks,returnedRequests,fullChunks,progressLogs;
    private long lastProgressLogTick=Long.MIN_VALUE;
    private String operation="constructing";
    private String failedOperation="",failureClass="";
    private EndpointChunk operationChunk;
    private boolean nativeInstalled;
    private volatile boolean closed;
    private record EndpointChunk(InfrastructurePlan.Facility facility,ChunkPos position) {}

    @SuppressWarnings("unchecked") NativeBoardingAirFixture(ServerPlayer player)throws Exception {
        level=player.serverLevel();
        nativeFullRequest=ServerChunkCache.class.getDeclaredMethod("getChunkFutureMainThread",int.class,int.class,ChunkStatus.class,boolean.class);
        check(nativeFullRequest.getReturnType()==CompletableFuture.class,"Pinned native FULL request descriptor changed");
        nativeFullRequest.setAccessible(true);
        check(ModernWorldServer.enabled(level),"The original creation path must authorize the actual modern terminal");
        check(RailInfrastructureServer.nativeReady(level),"The prior native owner must finish asynchronous registration before component isolation");
        data=HunterSocietySavedData.get(level);carrier=(SocietyServicesCarrier)(Object)data;
        previousServices=carrier.hg$getServices();previousQuarantine=carrier.hg$getQuarantinedServices();
        infrastructureOwners=(Map<ServerLevel,InfrastructureSavedData>)field(InfrastructureServer.class,"ACTIVE").get(null);
        previousInfrastructure=infrastructureOwners.get(level);
        railOwners=(Map<ServerLevel,Object>)field(RailInfrastructureServer.class,"ACTIVE").get(null);previousRail=railOwners.get(level);
        fleetCache=(Map<ServerLevel,Map<Long,Vehicle>>)field(MtrJourneyServer.class,"FLEET_CACHE").get(null);
        var a=facility(0,1,94,X,Z);var b=facility(1,0,95,X+1472,Z+320);
        var first=AirportGeometry.layout(a,-1);var second=AirportGeometry.layout(b,1);
        origin=stop(first,false);destination=stop(second,false);
        var stops=List.of(origin,destination,stop(first,true),stop(second,true));
        var tracks=new TreeMap<String,RailInfrastructurePlan.Track>();
        var put=RailInfrastructurePlan.class.getDeclaredMethod("put",Map.class,Rail.class);put.setAccessible(true);
        for(var layout:List.of(first,second))for(var rail:List.of(
                MtrNativeAdapter.straight(layout.sidingStart(),layout.sidingEnd(),TransportMode.AIRPLANE,false,true),
                MtrNativeAdapter.straight(layout.sidingEnd(),layout.gateStart(),TransportMode.AIRPLANE,false,false),
                MtrNativeAdapter.straight(layout.gateStart(),layout.gateEnd(),TransportMode.AIRPLANE,true,false),layout.runway()))put.invoke(null,tracks,rail);
        var pc=RailInfrastructurePlan.class.getDeclaredConstructor(String.class,List.class,List.class,List.class,Map.class);pc.setAccessible(true);
        plan=(RailInfrastructurePlan)pc.newInstance("f".repeat(64),stops,
                List.of(new RailInfrastructurePlan.Link(LINK,origin.id(),destination.id(),Math.round(Math.hypot(1472,320)),List.of())),List.of(),tracks);
        var ic=InfrastructurePlan.class.getDeclaredConstructor(long.class,String.class,String.class,List.class,List.class,List.class);ic.setAccessible(true);
        infrastructure=(InfrastructurePlan)ic.newInstance(79L,"a".repeat(64),"b".repeat(64),List.of(a,b),List.of(),List.of());
        var checkpoint=Class.forName(RailInfrastructureServer.class.getName()+"$Checkpoint");
        var cc=checkpoint.getDeclaredConstructor(String.class,boolean.class,CompoundTag.class);cc.setAccessible(true);
        var ac=Class.forName(RailInfrastructureServer.class.getName()+"$Active").getDeclaredConstructor(RailInfrastructurePlan.class,checkpoint);ac.setAccessible(true);
        installedRail=ac.newInstance(plan,cc.newInstance(plan.fingerprint(),false,null));
        var simulator=MtrNativeAdapter.simulator(level).orElseThrow();
        for(var entry:stops)if(entry.depot())check(!simulator.depotIdMap.containsKey(MtrNativeAdapter.stableId("depot/"+entry.id())),"Component native identity already exists");
        completed=InfrastructureSavedData.create(infrastructure);
        for(var facility:infrastructure.facilities()){
            var box=facility.footprint();
            for(int cx=box.minX()>>4;cx<=box.maxX()>>4;cx++)for(int cz=box.minZ()>>4;cz<=box.maxZ()>>4;cz++)unrequested.add(new EndpointChunk(facility,new ChunkPos(cx,cz)));
        }
        endpointChunks=unrequested.size();check(endpointChunks<=192,"Component endpoint chunk budget exceeded");
        // Register before any ticket or physical mutation so a failed/partial
        // setup also releases the fixture's own resources on normal shutdown.
        NeoForge.EVENT_BUS.addListener((ServerStoppingEvent event)->{if(event.getServer()==level.getServer())close();});
        LOG.info("Native boarding component setup: {} endpoint chunks; at most {} asynchronous FULL requests and {} copied positions per server tick",endpointChunks,MAX_LOADING,COPY_POSITIONS_PER_TICK);
        progress("prepared",null,true);
    }
    boolean advance(){
        check(level.getServer().isSameThread(),"Component construction must remain on the actual server thread");
        check(!closed,"Component construction continued after cleanup");if(nativeInstalled)return true;
        long tick=level.getGameTime();if(tick==lastBuildTick)return false;lastBuildTick=tick;
        try {
            while(loading.size()<MAX_LOADING&&!unrequested.isEmpty()){
                var next=unrequested.removeFirst();var pos=next.position();preloadTickets.add(pos);
                progress("add_preload_ticket",next,false);
                level.getChunkSource().addRegionTicket(PRELOAD,pos,0,pos);
                requestedChunks++;progress("native_request_call",next,true);
                // The pinned public wrapper either managedBlocks here or
                // queues this same method on a different executor. Invoke the
                // original nonblocking scheduler on its required server thread
                // and retain its unchanged future. No tick or future is forced.
                var future=requestFull(pos);
                loading.put(next,future);returnedRequests++;progress("native_request_return",next,true);
            }
            if(copying==null&&!loading.isEmpty()){
                var next=loading.entrySet().iterator().next();if(!next.getValue().isDone()){progress("waiting_full",next.getKey(),false);return false;}
                var loaded=next.getValue().join().orElse(null);var work=next.getKey();var pos=work.position();
                check(loaded!=null&&loaded.getPersistedStatus().isOrAfter(ChunkStatus.FULL),"Component FULL request failed");
                check(level.getChunkSource().getChunkNow(pos.x,pos.z)!=null,"Component FULL future completed without a live chunk");
                fullChunks++;progress("full_received",work,true);
                long key=pos.toLong();if(!level.getForcedChunks().contains(key)){
                    // Record ownership before the native call; unlike the old
                    // cold path, getChunkNow above has already proved FULL.
                    forcedChunks.add(key);progress("retain_full_chunk",work,false);level.setChunkForced(pos.x,pos.z,true);
                }
                level.getChunkSource().removeRegionTicket(PRELOAD,pos,0,pos);preloadTickets.remove(pos);
                copying=work;progress("build_template",work,false);template=buildTemplate(work);copyIndex=0;loading.remove(work);
                progress("template_ready",work,false);
                return false; // Yield a real tick between template and copy.
            }
            if(copying!=null){
                progress("copy_slice",copying,false);
                copySlice();if(copying!=null)return false;
            }
            if(!unrequested.isEmpty()||!loading.isEmpty())return false;
            check(completedChunks==endpointChunks&&preloadTickets.isEmpty(),"Component endpoints are incomplete");
            check(railOwners.get(level)==previousRail&&infrastructureOwners.get(level)==previousInfrastructure&&carrier.hg$getServices()==previousServices,"Original component owners changed during asynchronous construction");
            progress("install_native_owner",null,true);
            carrier.hg$setServices(componentServices);carrier.hg$setQuarantinedServices(null);
            var society=SocietyServices.state(level.getServer()).cityLife();society.bind(infrastructure.fingerprint());society.density(0);
            for(var facility:infrastructure.facilities())society.registerFacility(facility.id(),facility.kind().name(),facility.countryId(),facility.cityId(),facility.address());
            infrastructureOwners.put(level,completed);
            // This is the same pending native owner used by the original AIR
            // fixture, installed only after real endpoint construction. Its
            // ordinary tick performs registration/configuration/departures.
            // The original fleet cache refreshes during those real setup ticks;
            // preserve its current value at the actual ownership transition.
            previousFleet=fleetCache.remove(level);railOwners.put(level,installedRail);nativeInstalled=true;
            progress("native_owner_installed",null,true);
            NativeBoardingComponentDiagnostic.setup(Map.of("link",LINK,"origin",origin.id(),"destination",destination.id(),
                    "infrastructure_fingerprint",infrastructure.fingerprint(),"native_plan_fingerprint",plan.fingerprint(),
                    "endpoint_chunks",forcedChunks.size(),"physical_changes",originalBlocks.size(),"world_tick",level.getGameTime(),"dimension",level.dimension().location().toString(),
                    "scope","Production-template two-airport component; natural native registration/dispatch; no manually installed aircraft/doors/clock/rider"));
            return true;
        } catch(RuntimeException|Error failure){
            failedOperation=operation;failureClass=failure.getClass().getName();progress("failed",operationChunk,true);close();throw failure;
        }
    }
    @SuppressWarnings("unchecked") private CompletableFuture<ChunkResult<ChunkAccess>> requestFull(ChunkPos pos){
        check(level.getServer().isSameThread(),"Native FULL scheduling must remain on the actual server thread");
        if(closed)throw new IllegalStateException("Component closed before its FULL request");
        try {
            return (CompletableFuture<ChunkResult<ChunkAccess>>)Objects.requireNonNull(
                    nativeFullRequest.invoke(level.getChunkSource(),pos.x,pos.z,ChunkStatus.FULL,true),"Native FULL request returned null");
        } catch(java.lang.reflect.InvocationTargetException failure){
            var cause=failure.getCause();
            if(cause instanceof RuntimeException runtime)throw runtime;
            if(cause instanceof Error error)throw error;
            throw new IllegalStateException("Original native FULL scheduling failed",cause);
        } catch(ReflectiveOperationException failure){
            throw new IllegalStateException("Pinned native FULL scheduler could not be invoked",failure);
        }
    }
    /** Server-owned counters and nonblocking future flags only. The client
     * receives an immutable copy, never a cross-thread query into this fixture. */
    private void progress(String stage,EndpointChunk work,boolean transition){
        operation=stage;operationChunk=work;
        long tick=level.getGameTime();
        boolean log=progressLogs<MAX_PROGRESS_LOGS&&(transition||lastProgressLogTick==Long.MIN_VALUE||tick-lastProgressLogTick>=40);
        if(log){progressLogs++;lastProgressLogTick=tick;}
        var state=new LinkedHashMap<String,Object>();state.put("operation",stage);state.put("world_tick",tick);
        state.put("failed_operation",failedOperation);state.put("failure_class",failureClass);
        state.put("elapsed_millis",(System.nanoTime()-constructionStarted)/1_000_000L);
        state.put("operation_chunk",work==null?List.of():List.of(work.position().x,work.position().z));
        state.put("endpoint_chunks",endpointChunks);state.put("requested_chunks",requestedChunks);
        state.put("native_method_returns",returnedRequests);state.put("full_chunks_received",fullChunks);
        state.put("completed_chunks",completedChunks);state.put("unrequested_chunks",unrequested.size());
        state.put("copy_chunk",copying==null?List.of():List.of(copying.position().x,copying.position().z));state.put("copy_position_index",template==null?0:copyIndex);
        state.put("physical_changes",originalBlocks.size());state.put("tracked_forced_chunks",forcedChunks.size());state.put("tracked_preload_tickets",preloadTickets.size());
        state.put("native_installed",nativeInstalled);state.put("closed",closed);
        state.put("loading",loading.entrySet().stream().map(e->Map.<String,Object>of("chunk",List.of(e.getKey().position().x,e.getKey().position().z),
                "done",e.getValue().isDone(),"cancelled",e.getValue().isCancelled(),"exceptional",e.getValue().isCompletedExceptionally())).toList());
        state.put("logged_observations",progressLogs);state.put("log_limit",MAX_PROGRESS_LOGS);state.put("log_limit_reached",progressLogs==MAX_PROGRESS_LOGS);
        NativeBoardingComponentDiagnostic.setupProgress(state);
        if(log)LOG.info("HG_NATIVE_BOARDING_SETUP {}",new com.google.gson.Gson().toJson(state));
    }
    private ProtoChunk buildTemplate(EndpointChunk work){
            int cx=work.position().x,cz=work.position().z;
            var proto=new ProtoChunk(new ChunkPos(cx,cz),UpgradeData.EMPTY,level,level.registryAccess().registryOrThrow(Registries.BIOME),null);
            proto.setPersistedStatus(ChunkStatus.CARVERS);
            for(int x=cx*16;x<cx*16+16;x++)for(int z=cz*16;z<cz*16+16;z++)for(int y=64;y<70;y++)proto.setBlockState(new BlockPos(x,y,z),Blocks.STONE.defaultBlockState(),false);
            // Original RoadFurniture proto fixture also supplies its y=70 base.
            for(int x=cx*16;x<cx*16+16;x++)for(int z=cz*16;z<cz*16+16;z++)proto.setBlockState(new BlockPos(x,70,z),Blocks.STONE.defaultBlockState(),false);
            InfrastructureGeneration.build(proto,infrastructure);RailInfrastructureGeneration.build(proto,plan);
            check(proto.hasData(InfrastructureServer.CHUNK_PROOF)&&infrastructure.fingerprint().equals(proto.getData(InfrastructureServer.CHUNK_PROOF)),"Real production airport transaction proof missing");
            return proto;
    }
    private void copySlice(){
            var facility=copying.facility();var box=facility.footprint();int cx=copying.position().x,cz=copying.position().z;
            check(level.getChunkSource().getChunkNow(cx,cz)!=null,"Retained component chunk disappeared before physical copy");
            int x0=Math.max(cx*16,box.minX()),x1=Math.min(cx*16+15,box.maxX()),z0=Math.max(cz*16,box.minZ()),z1=Math.min(cz*16+15,box.maxZ());
            int height=facility.maximumY()-64+1,widthZ=z1-z0+1,positions=(x1-x0+1)*widthZ*height;
            int end=Math.min(positions,copyIndex+COPY_POSITIONS_PER_TICK);
            for(;copyIndex<end;copyIndex++){
                int column=copyIndex/height,x=x0+column/widthZ,z=z0+column%widthZ,y=64+copyIndex%height;
                var at=new BlockPos(x,y,z);var next=template.getBlockState(at);var old=level.getBlockState(at);if(old.equals(next))continue;
                check(level.getBlockEntity(at)==null,"Component cannot overwrite a pre-existing block entity");originalBlocks.putIfAbsent(at,old);level.setBlock(at,next,2);
                var source=template.getBlockEntity(at);var live=level.getBlockEntity(at);
                if(source!=null){check(live!=null,"Production endpoint block entity missing");live.loadWithComponents(source.saveWithFullMetadata(level.registryAccess()),level.registryAccess());}
                check(level.getBlockState(at).equals(next),"Production endpoint transaction not physically present");
            }
            if(copyIndex<positions)return;
            completed.markComplete(cx,cz);completedChunks++;var finished=copying;copying=null;template=null;progress("copy_complete",finished,true);
            if(completedChunks%16==0||completedChunks==endpointChunks)LOG.info("Native boarding component setup: {}/{} chunks physically complete at world tick {}",completedChunks,endpointChunks,level.getGameTime());
    }
    static InfrastructurePlan.Facility facility(int country,int city,int index,int x,int z){return new InfrastructurePlan.Facility(
            "f/"+country+"/"+city+"/airport/"+index,new SiteKey(country,city),FacilityKind.AIRPORT,
            new InfrastructurePlan.Footprint(x,z,x+191,z+95),Y-1,Direction.NORTH,InfrastructurePlan.TEMPLATE_POLICY,List.of());}
    private static RailInfrastructurePlan.Stop stop(AirportGeometry.Layout layout,boolean depot){
        var a=depot?layout.sidingStart():layout.gateStart();var b=depot?layout.sidingEnd():layout.gateEnd();
        return new RailInfrastructurePlan.Stop((depot?"depot/":"")+layout.facility().id(),layout.facility(),a,b,
                MtrNativeAdapter.straight(a,b,TransportMode.AIRPLANE,!depot,depot),depot);
    }
    private static java.lang.reflect.Field field(Class<?> type,String name)throws ReflectiveOperationException{var f=type.getDeclaredField(name);f.setAccessible(true);return f;}
    @Override public void close(){
        if(closed)return;closed=true;
        progress("closing",operationChunk,true);
        try {
            if(railOwners.get(level)==installedRail){
                if(previousRail==null)railOwners.remove(level);else railOwners.put(level,previousRail);
                if(previousFleet==null)fleetCache.remove(level);else fleetCache.put(level,previousFleet);
            }
            if(nativeInstalled)MtrNativeAdapter.simulator(level).ifPresent(simulator->{
                var remove=new DeleteDataRequest();
                for(var stop:plan.stops())if(stop.depot()){
                    long id=MtrNativeAdapter.stableId("depot/"+stop.id());var depot=simulator.depotIdMap.get(id);
                    if(depot!=null)for(long route:depot.getRouteIds())remove.addRouteId(route);remove.addDepotId(id);
                    simulator.sidings.stream().filter(s->s.containsPos(stop.inside())&&s.containsPos(stop.entrance())).forEach(s->remove.addSidingId(s.getId()));
                }else{
                    remove.addStationId(MtrNativeAdapter.stableId("station/"+stop.id()));
                    simulator.platforms.stream().filter(p->p.containsPos(stop.inside())&&p.containsPos(stop.entrance())).forEach(p->remove.addPlatformId(p.getId()));
                }
                remove.addRouteId(MtrNativeAdapter.stableId("route/"+LINK));plan.tracks().forEach(t->remove.addRailId(t.rail().getHexId()));remove.delete(simulator);
            });
        } finally {
            try{originalBlocks.forEach((at,state)->level.setBlock(at,state,2));}
            finally{
                for(var pos:new ArrayList<>(preloadTickets)){level.getChunkSource().removeRegionTicket(PRELOAD,pos,0,pos);preloadTickets.remove(pos);}
                loading.clear();unrequested.clear();copying=null;template=null;
                for(long chunk:forcedChunks)level.setChunkForced(ChunkPos.getX(chunk),ChunkPos.getZ(chunk),false);
                if(infrastructureOwners.get(level)==completed){if(previousInfrastructure==null)infrastructureOwners.remove(level);else infrastructureOwners.put(level,previousInfrastructure);}
                if(carrier.hg$getServices()==componentServices){CityLifeService.stopped(level.getServer());carrier.hg$setServices(previousServices);carrier.hg$setQuarantinedServices(previousQuarantine);data.setDirty();}
                progress("closed",null,true);
                NativeBoardingComponentDiagnostic.cleanup(Map.of("closed",true,"restored_rail_owner",railOwners.get(level)==previousRail,
                        "restored_infrastructure_owner",infrastructureOwners.get(level)==previousInfrastructure,
                        "restored_service_owner",carrier.hg$getServices()==previousServices,
                        "remaining_owned_forced_chunks",forcedChunks.stream().filter(level.getForcedChunks()::contains).count(),
                        "remaining_owned_preload_tickets",preloadTickets.size()));
            }
        }
    }
    private static void check(boolean value,String message){if(!value)throw new IllegalStateException(message);}
}
