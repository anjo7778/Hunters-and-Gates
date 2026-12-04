package com.huntersandgates.test.client;

import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.CityLifeService;
import com.huntersandgates.society.*;
import com.huntersandgates.transport.RoadNetworkPlan.SiteKey;
import com.huntersandgates.transport.service.*;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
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
    private static final int CANDIDATE_LIMIT=3,CANDIDATE_STRIDE=4096,COPY_MIN_Y=64;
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
    private final Map<Long,Vehicle> previousFleet;
    private final Map<BlockPos,BlockState> originalBlocks=new LinkedHashMap<>();
    private final Set<Long> forcedChunks=new LinkedHashSet<>();
    private boolean closed;

    @SuppressWarnings("unchecked") NativeBoardingAirFixture(ServerPlayer player)throws Exception {
        level=player.serverLevel();
        check(ModernWorldServer.enabled(level),"The original creation path must authorize the actual modern terminal");
        check(RailInfrastructureServer.nativeReady(level),"The prior native owner must finish asynchronous registration before component isolation");
        data=HunterSocietySavedData.get(level);carrier=(SocietyServicesCarrier)(Object)data;
        previousServices=carrier.hg$getServices();previousQuarantine=carrier.hg$getQuarantinedServices();
        infrastructureOwners=(Map<ServerLevel,InfrastructureSavedData>)field(InfrastructureServer.class,"ACTIVE").get(null);
        previousInfrastructure=infrastructureOwners.get(level);
        railOwners=(Map<ServerLevel,Object>)field(RailInfrastructureServer.class,"ACTIVE").get(null);previousRail=railOwners.get(level);
        fleetCache=(Map<ServerLevel,Map<Long,Vehicle>>)field(MtrJourneyServer.class,"FLEET_CACHE").get(null);previousFleet=fleetCache.get(level);
        boolean cleanupReady=false;
        try {
            var placement=choosePlacement();
            var a=placement.origin();var b=placement.destination();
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
            cleanupReady=true;
            var completed=InfrastructureSavedData.create(infrastructure);
            for(var facility:infrastructure.facilities())build(facility,completed);
            carrier.hg$setServices(new SocietyServicesState());carrier.hg$setQuarantinedServices(null);
            var society=SocietyServices.state(level.getServer()).cityLife();society.bind(infrastructure.fingerprint());society.density(0);
            for(var facility:infrastructure.facilities())society.registerFacility(facility.id(),facility.kind().name(),facility.countryId(),facility.cityId(),facility.address());
            infrastructureOwners.put(level,completed);
            // This is the same pending native owner used by the original AIR
            // fixture, installed only after real endpoint construction. Its
            // ordinary tick performs registration/configuration/departures.
            fleetCache.remove(level);railOwners.put(level,installedRail);
            NeoForge.EVENT_BUS.addListener((ServerStoppingEvent event)->{if(event.getServer()==level.getServer())close();});
            var setup=new LinkedHashMap<String,Object>(Map.of("link",LINK,"origin",origin.id(),"destination",destination.id(),
                    "infrastructure_fingerprint",infrastructure.fingerprint(),"native_plan_fingerprint",plan.fingerprint(),
                    "endpoint_chunks",forcedChunks.size(),"physical_changes",originalBlocks.size(),"world_tick",level.getGameTime(),"dimension",level.dimension().location().toString(),
                    "scope","Production-template two-airport component; natural native registration/dispatch; no manually installed aircraft/doors/clock/rider"));
            setup.put("placement_preflight",placement.receipt());NativeBoardingComponentDiagnostic.setup(setup);
        } catch(Exception|Error failure){
            // Before plan construction succeeds, there are no fixture blocks or
            // owners to restore. Do not clear the original world's services or
            // native landmark state when an uninstalled candidate is rejected.
            try{if(cleanupReady)close();else releaseForcedChunks(forcedChunks);}
            catch(Exception|Error cleanupFailure){failure.addSuppressed(cleanupFailure);}
            throw failure;
        }
    }
    private record Endpoint(String role,InfrastructurePlan.Facility facility){}
    private record Placement(InfrastructurePlan.Facility origin,InfrastructurePlan.Facility destination,Map<String,Object> receipt){}
    private record Conflict(String role,BlockPos position,String type){}

    /** Only three fixed pairs are eligible. Normal FULL chunk generation keeps
     * the original owners; candidate preflight never writes a fixture block or
     * installs an owner. Chunk BE positions include both live and pending NBT.
     * A second scan after both volumes are FULL catches neighbor-generation
     * writes to chunks checked early in the loading pass. */
    private Placement choosePlacement(){
        long started=System.nanoTime();int requestedChunks=0;
        var rejected=new ArrayList<Map<String,Object>>(CANDIDATE_LIMIT);
        for(int index=0;index<CANDIDATE_LIMIT;index++){
            int x=X+index*CANDIDATE_STRIDE,z=Z+index*CANDIDATE_STRIDE;
            var a=facility(0,1,94,x,z);var b=facility(1,0,95,x+1472,z+320);
            var endpoints=List.of(new Endpoint("origin",a),new Endpoint("destination",b));
            var chunks=new LinkedHashMap<Long,LevelChunk>();var acquired=new LinkedHashSet<Long>();
            Conflict conflict=null;String conflictPhase="load";boolean selected=false;int released=0;
            try{
                loadCandidate:
                for(var endpoint:endpoints){
                    var box=endpoint.facility().footprint();
                    for(int cx=box.minX()>>4;cx<=box.maxX()>>4;cx++)for(int cz=box.minZ()>>4;cz<=box.maxZ()>>4;cz++){
                        long key=ChunkPos.asLong(cx,cz);
                        if(!level.getForcedChunks().contains(key)){
                            acquired.add(key);level.setChunkForced(cx,cz,true);
                        }
                        var chunk=level.getChunk(cx,cz);chunks.put(key,chunk);requestedChunks++;
                        // Reject a known conflict immediately; the selected
                        // pair must additionally pass the complete second scan.
                        conflict=conflict(chunk,endpoint);if(conflict!=null)break loadCandidate;
                    }
                }
                if(conflict==null){
                    conflictPhase="full_pair_rescan";
                    completePair:
                    for(var endpoint:endpoints){
                        var box=endpoint.facility().footprint();
                        for(int cx=box.minX()>>4;cx<=box.maxX()>>4;cx++)for(int cz=box.minZ()>>4;cz<=box.maxZ()>>4;cz++){
                            conflict=conflict(chunks.get(ChunkPos.asLong(cx,cz)),endpoint);
                            if(conflict!=null)break completePair;
                        }
                    }
                }
                if(conflict==null){
                    var receipt=new LinkedHashMap<String,Object>();receipt.put("schema",1);
                    receipt.put("candidate_limit",CANDIDATE_LIMIT);receipt.put("candidate_index",index);
                    receipt.put("candidate_origin_base",List.of(X,Y,Z));receipt.put("candidate_stride",List.of(CANDIDATE_STRIDE,0,CANDIDATE_STRIDE));
                    receipt.put("destination_offset",List.of(1472,0,320));receipt.put("copy_min_y",COPY_MIN_Y);
                    receipt.put("checked_endpoints",endpoints.stream().map(NativeBoardingAirFixture::endpointReceipt).toList());
                    receipt.put("chosen_coordinates",Map.of("origin",List.of(x,Y,z),"destination",List.of(x+1472,Y,z+320)));
                    receipt.put("checked_chunks",chunks.size());receipt.put("owned_forced_chunks",acquired.size());
                    receipt.put("total_full_chunks_requested",requestedChunks);receipt.put("elapsed_millis",(System.nanoTime()-started)/1_000_000L);
                    receipt.put("rejected_candidates",List.copyOf(rejected));
                    var placement=new Placement(a,b,Map.copyOf(receipt));
                    forcedChunks.addAll(acquired);selected=true;return placement;
                }
            }finally{if(!selected)released=releaseForcedChunks(acquired);}
            var record=new LinkedHashMap<String,Object>();record.put("candidate_index",index);record.put("role",conflict.role());record.put("phase",conflictPhase);
            record.put("position",List.of(conflict.position().getX(),conflict.position().getY(),conflict.position().getZ()));
            record.put("block_entity_type",conflict.type());record.put("checked_chunks",chunks.size());
            record.put("acquired_forced_chunks",acquired.size());record.put("released_forced_chunks",released);
            record.put("remaining_owned_forced_chunks",acquired.stream().filter(level.getForcedChunks()::contains).count());
            rejected.add(Map.copyOf(record));LOG.info("Native boarding component rejected fixed placement candidate {}: {}",index,new com.google.gson.Gson().toJson(record));
        }
        throw new IllegalStateException("Component placement preflight exhausted "+CANDIDATE_LIMIT+" fixed candidate pairs: "+new com.google.gson.Gson().toJson(rejected));
    }
    private static Conflict conflict(LevelChunk chunk,Endpoint endpoint){
        var facility=endpoint.facility();var box=facility.footprint();
        var at=chunk.getBlockEntitiesPos().stream().filter(p->box.contains(p.getX(),p.getZ())&&p.getY()>=COPY_MIN_Y&&p.getY()<=facility.maximumY())
                .min(Comparator.<BlockPos>comparingInt(p->p.getY()).thenComparingInt(p->p.getX()).thenComparingInt(p->p.getZ())).orElse(null);
        if(at==null)return null;
        var entity=chunk.getBlockEntities().get(at);String type;
        if(entity!=null)type=blockEntityType(entity);
        else{
            var pending=chunk.getBlockEntityNbt(at);type=pending==null?"":pending.getString("id");
            if(type.isBlank()||type.equals("DUMMY")){
                entity=chunk.getBlockEntity(at);
                check(entity!=null,"Component preflight cannot identify a pre-existing block entity at "+at.toShortString());
                type=blockEntityType(entity);
            }
        }
        return new Conflict(endpoint.role(),at.immutable(),type);
    }
    private static String blockEntityType(BlockEntity entity){
        var key=BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(entity.getType());
        check(key!=null,"Component pre-existing block entity has an unregistered type at "+entity.getBlockPos().toShortString());return key.toString();
    }
    private static Map<String,Object> endpointReceipt(Endpoint endpoint){
        var facility=endpoint.facility();var box=facility.footprint();
        return Map.of("role",endpoint.role(),"facility_id",facility.id(),"footprint",List.of(box.minX(),box.minZ(),box.maxX(),box.maxZ()),
                "min_y",COPY_MIN_Y,"max_y",facility.maximumY(),"checked_chunks",box.chunks(),
                "volume_positions",(long)box.width()*box.depth()*(facility.maximumY()-COPY_MIN_Y+1),"conflicting_original_block_entities",0);
    }
    private int releaseForcedChunks(Set<Long> owned){
        for(long chunk:owned)level.setChunkForced(ChunkPos.getX(chunk),ChunkPos.getZ(chunk),false);
        check(owned.stream().noneMatch(level.getForcedChunks()::contains),"Component could not release its placement-preflight chunk ownership");
        return owned.size();
    }
    private void build(InfrastructurePlan.Facility facility,InfrastructureSavedData completed){
        var box=facility.footprint();
        for(int cx=box.minX()>>4;cx<=box.maxX()>>4;cx++)for(int cz=box.minZ()>>4;cz<=box.maxZ()>>4;cz++){
            long key=ChunkPos.asLong(cx,cz);if(!level.getForcedChunks().contains(key)){level.setChunkForced(cx,cz,true);forcedChunks.add(key);}
            var proto=new ProtoChunk(new ChunkPos(cx,cz),UpgradeData.EMPTY,level,level.registryAccess().registryOrThrow(Registries.BIOME),null);
            proto.setPersistedStatus(ChunkStatus.CARVERS);
            for(int x=cx*16;x<cx*16+16;x++)for(int z=cz*16;z<cz*16+16;z++)for(int y=64;y<70;y++)proto.setBlockState(new BlockPos(x,y,z),Blocks.STONE.defaultBlockState(),false);
            // Original RoadFurniture proto fixture also supplies its y=70 base.
            for(int x=cx*16;x<cx*16+16;x++)for(int z=cz*16;z<cz*16+16;z++)proto.setBlockState(new BlockPos(x,70,z),Blocks.STONE.defaultBlockState(),false);
            InfrastructureGeneration.build(proto,infrastructure);RailInfrastructureGeneration.build(proto,plan);
            check(proto.hasData(InfrastructureServer.CHUNK_PROOF)&&infrastructure.fingerprint().equals(proto.getData(InfrastructureServer.CHUNK_PROOF)),"Real production airport transaction proof missing");
            for(int x=Math.max(cx*16,box.minX());x<=Math.min(cx*16+15,box.maxX());x++)for(int z=Math.max(cz*16,box.minZ());z<=Math.min(cz*16+15,box.maxZ());z++)for(int y=64;y<=facility.maximumY();y++){
                var at=new BlockPos(x,y,z);var next=proto.getBlockState(at);var old=level.getBlockState(at);if(old.equals(next))continue;
                var existing=level.getBlockEntity(at);
                if(existing!=null)throw new IllegalStateException("Component cannot overwrite a pre-existing block entity at "+at.toShortString()+" type="+blockEntityType(existing));
                originalBlocks.putIfAbsent(at,old);level.setBlock(at,next,2);
                var source=proto.getBlockEntity(at);var live=level.getBlockEntity(at);
                if(source!=null){check(live!=null,"Production endpoint block entity missing");live.loadWithComponents(source.saveWithFullMetadata(level.registryAccess()),level.registryAccess());}
                check(level.getBlockState(at).equals(next),"Production endpoint transaction not physically present");
            }
            completed.markComplete(cx,cz);
        }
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
        boolean nativeRemovalCompleted=false,blocksRestored=false;
        try {
            if(railOwners.get(level)==installedRail){if(previousRail==null)railOwners.remove(level);else railOwners.put(level,previousRail);}
            if(previousFleet==null)fleetCache.remove(level);else fleetCache.put(level,previousFleet);
            var simulator=MtrNativeAdapter.simulator(level).orElseThrow(()->
                    new IllegalStateException("Native component simulator disappeared before cleanup"));
            {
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
            }
            nativeRemovalCompleted=true;
        } finally {
            try{
                originalBlocks.forEach((at,state)->{
                    level.setBlock(at,state,2);
                    check(level.getBlockState(at).equals(state),"Component could not restore an original block");
                });
                blocksRestored=true;
            }
            finally{
                for(long chunk:forcedChunks)level.setChunkForced(ChunkPos.getX(chunk),ChunkPos.getZ(chunk),false);
                CityLifeService.stopped(level.getServer());if(previousInfrastructure==null)infrastructureOwners.remove(level);else infrastructureOwners.put(level,previousInfrastructure);
                carrier.hg$setServices(previousServices);carrier.hg$setQuarantinedServices(previousQuarantine);data.setDirty();
                NativeBoardingComponentDiagnostic.cleanup(Map.of("closed",true,"successful",nativeRemovalCompleted&&blocksRestored,
                        "native_removal_completed",nativeRemovalCompleted,"original_blocks_restored",blocksRestored,
                        "restored_rail_owner",railOwners.get(level)==previousRail,
                        "restored_infrastructure_owner",infrastructureOwners.get(level)==previousInfrastructure,
                        "restored_service_owner",carrier.hg$getServices()==previousServices,
                        "remaining_owned_forced_chunks",forcedChunks.stream().filter(level.getForcedChunks()::contains).count()));
            }
        }
    }
    private static void check(boolean value,String message){if(!value)throw new IllegalStateException(message);}
}
