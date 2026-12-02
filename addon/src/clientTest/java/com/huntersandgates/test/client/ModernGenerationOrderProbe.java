package com.huntersandgates.test.client;

import com.huntersandgates.city.infrastructure.FacilityKind;
import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.city.infrastructure.ModernFeatureCoordinator;
import com.huntersandgates.city.infrastructure.ModernFeatureOrder;
import com.huntersandgates.city.infrastructure.ModernFeatureLighting;
import com.huntersandgates.city.infrastructure.ModernTerrainBaseline;
import com.huntersandgates.transport.RoadNetworkServer;
import com.huntersandgates.transport.roads.RoadConstructionServer;
import com.huntersandgates.transport.service.RailInfrastructureServer;
import com.huntersandgates.worldgen.WorldCityServer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.ServerLevelData;

/** Independent fresh modern worlds; only requested FULL chunks are retained.
 * This does not replace the existing schema-3 city-only order acceptance. */
final class ModernGenerationOrderProbe {
    static final int MAX_CHUNKS=384, MIN_COLD_DISTANCE=16;
    static final String HASH_SCOPE="all block registry IDs in complete build-height 16x16 chunks, ordered y/z/x; mutable state properties excluded";
    private static final TicketType<ChunkPos> RETAIN=TicketType.create("huntersgates_modern_order",Comparator.comparingLong(ChunkPos::toLong));
    private static final Set<FacilityKind> KINDS=Set.of(FacilityKind.RAIL_STATION,FacilityKind.BUS_TERMINAL,
            FacilityKind.AIRPORT,FacilityKind.HELIPAD,FacilityKind.PARKING,FacilityKind.PENTHOUSE,
            FacilityKind.TRAINING_CENTER,FacilityKind.SUPERMARKET);
    final String direction;
    final long seed;
    private ServerLevel level;
    private String folder;
    private Map<String,String> identities=Map.of();
    private List<ChunkPos> manifest=List.of(),order=List.of();
    private List<InfrastructurePlan.Facility> facilities=List.of();
    private Set<Long> watched=Set.of();
    private final Set<Long> loaded=ConcurrentHashMap.newKeySet();
    private final List<ChunkPos> requested=new ArrayList<>(),retained=new ArrayList<>();
    private final List<Long> requestNanos=new ArrayList<>();
    private final Map<String,Object> scans=new LinkedHashMap<>();
    private final Map<Block,byte[]> blockIds=new IdentityHashMap<>();
    private int scanIndex,minimumSpawnDistance,minimumPlayerDistance;
    private boolean fresh,cold,finished,stopped;
    private long started;
    private Map<String,Object> costs=Map.of();
    private Map<String,Object> featureOrder=Map.of(),releasedFeatureOrder=Map.of();

    ModernGenerationOrderProbe(String direction,long seed){
        check(direction.equals("forward")||direction.equals("reverse"),"Unknown modern generation order");
        this.direction=direction;this.seed=seed;
    }
    void bind(ServerLevel candidate){
        check(level==null,"Modern order fixture received a second overworld");
        check(candidate.getSeed()==seed&&ModernWorldServer.enabled(candidate),"Fresh modern activation is absent or seed differs");
        check(ModernWorldServer.usesCanonicalFeatures(candidate),"Fresh modern generation lacks its saved canonical FEATURES policy");
        check(ModernWorldServer.usesCanonicalFeatureLight(candidate),"Fresh modern generation lacks its saved native FEATURES light policy");
        fresh=!((ServerLevelData)candidate.getLevelData()).isInitialized();
        check(fresh,"Modern order cannot reuse an initialized world");
        level=candidate;started=System.nanoTime();
        // LevelResource.ROOT resolves to the world's trailing "." component.
        // Preserve the actual save folder identity, not that path sentinel.
        folder=level.getServer().getWorldPath(LevelResource.ROOT).normalize().getFileName().toString();
        identities=identities(level);
        var plan=InfrastructureServer.planFor(level).orElseThrow();
        facilities=plan.facilities().stream().filter(f->KINDS.contains(f.kind()))
                .filter(f->minimumOriginDistance(f)>=24).sorted(Comparator.comparing(InfrastructurePlan.Facility::id)).toList();
        var coordinates=new TreeMap<Long,ChunkPos>();
        for(var f:facilities){var b=f.footprint();
            for(int z=Math.floorDiv(b.minZ(),16);z<=Math.floorDiv(b.maxZ(),16);z++)
                for(int x=Math.floorDiv(b.minX(),16);x<=Math.floorDiv(b.maxX(),16);x++)coordinates.put(ChunkPos.asLong(x,z),new ChunkPos(x,z));
        }
        var road=RoadConstructionServer.planFor(level).orElseThrow();var vertices=road.vertices();
        int stride=Math.max(1,(vertices.size()+31)/32);
        for(int i=0;i<vertices.size();i+=stride){var v=vertices.get(i);int x=Math.floorDiv(v.point().x(),16),z=Math.floorDiv(v.point().z(),16);
            if(Math.max(Math.abs(x),Math.abs(z))>=24)coordinates.put(ChunkPos.asLong(x,z),new ChunkPos(x,z));}
        manifest=coordinates.values().stream().sorted(Comparator.comparingInt((ChunkPos p)->p.x).thenComparingInt(p->p.z)).toList();
        check(manifest.size()>=96&&manifest.size()<=MAX_CHUNKS,"Modern order manifest is outside its fixed exploration bound: "+manifest.size());
        check(facilities.stream().map(InfrastructurePlan.Facility::countryId).distinct().count()==2,"Cold manifest must represent both actual countries");
        check(facilities.stream().anyMatch(f->f.kind()==FacilityKind.AIRPORT)&&facilities.stream().anyMatch(f->f.kind()==FacilityKind.RAIL_STATION),"Cold manifest lacks its native air/rail infrastructure");
        watched=manifest.stream().map(ChunkPos::toLong).collect(java.util.stream.Collectors.toUnmodifiableSet());
        var ordered=new ArrayList<>(manifest);if(direction.equals("reverse"))Collections.reverse(ordered);order=List.copyOf(ordered);
        var survey=WorldCityServer.terrainDiagnosticsFor(level).orElseThrow();var construction=RoadConstructionServer.diagnosticsFor(level).orElseThrow();
        costs=Map.of("native_city_sample_coordinates",survey.sampledCoordinates(),"native_city_base_height_calls",survey.baseHeightCalls(),
                "native_city_sample_nanos",survey.elapsedNanos(),"road_sample_coordinates",construction.terrainCoordinates(),
                "road_base_height_calls",construction.baseHeightCalls(),"road_sample_nanos",construction.terrainNanos(),
                "facilities_planned",plan.facilities().size(),"road_vertices",vertices.size());
    }
    void observe(ServerLevel owner,ChunkPos chunk){if(level==owner&&watched.contains(chunk.toLong()))loaded.add(chunk.toLong());}
    void begin(ServerPlayer player){
        requireLevel(player);check(fresh&&!cold,"Fresh modern order binding failed");
        ChunkPos spawn=new ChunkPos(level.getSharedSpawnPos()),observer=player.chunkPosition();
        minimumSpawnDistance=manifest.stream().mapToInt(p->distance(p,spawn)).min().orElseThrow();
        minimumPlayerDistance=manifest.stream().mapToInt(p->distance(p,observer)).min().orElseThrow();
        check(minimumSpawnDistance>=MIN_COLD_DISTANCE&&minimumPlayerDistance>=MIN_COLD_DISTANCE,"Modern targets are too near initial spawn/player for ordered discovery");
        check(loaded.isEmpty(),"A modern target loaded before ordered discovery");
        for(var p:manifest)check(level.getChunkSource().getChunkNow(p.x,p.z)==null,"A modern target was already FULL");
        cold=true;
    }
    void generateBatch(ServerPlayer player){
        requireLevel(player);check(cold&&!finished,"Modern generation ran outside the cold exploration phase");
        int end=Math.min(order.size(),requested.size()+8);
        while(requested.size()<end){
            var p=order.get(requested.size());requested.add(p);long began=System.nanoTime();
            var chunk=level.getChunk(p.x,p.z,ChunkStatus.FULL,true);
            requestNanos.add(System.nanoTime()-began);
            check(chunk!=null&&chunk.getPersistedStatus().isOrAfter(ChunkStatus.FULL),"Ordered modern request did not complete FULL");
            level.getChunkSource().addRegionTicket(RETAIN,p,0,p);retained.add(p);
            check(retained.size()<=MAX_CHUNKS,"Modern retention budget exceeded");
        }
    }
    void scanBatch(ServerPlayer player){
        requireLevel(player);check(requested.size()==manifest.size(),"Modern scan started before all ordered requests");
        int end=Math.min(manifest.size(),scanIndex+8);
        while(scanIndex<end){var p=manifest.get(scanIndex++);var chunk=level.getChunkSource().getChunkNow(p.x,p.z);
            check(chunk!=null,"Retained modern chunk disappeared; scanning must not request another chunk");
            try{
                var digest=MessageDigest.getInstance("SHA-256");int low=level.getMinBuildHeight(),high=level.getMaxBuildHeight()-1;
                digest.update((p.x+":"+p.z+":"+low+":"+high+"\n").getBytes(StandardCharsets.UTF_8));
                var palette=new TreeMap<String,Integer>();var pos=new BlockPos.MutableBlockPos();
                for(int y=low;y<=high;y++)for(int z=0;z<16;z++)for(int x=0;x<16;x++){
                    Block block=chunk.getBlockState(pos.set(p.getMinBlockX()+x,y,p.getMinBlockZ()+z)).getBlock();
                    byte[] id=blockIds.computeIfAbsent(block,b->(BuiltInRegistries.BLOCK.getKey(b)+"\n").getBytes(StandardCharsets.UTF_8));
                    digest.update(id);palette.merge(BuiltInRegistries.BLOCK.getKey(block).toString(),1,Integer::sum);
                }
                Map<String,Object> scan=new LinkedHashMap<>();scan.put("chunk",List.of(p.x,p.z));scan.put("min_y",low);scan.put("max_y",high);
                scan.put("sha256",HexFormat.of().formatHex(digest.digest()));scan.put("block_counts",palette);
                scan.put("infrastructure_reserved",InfrastructureServer.planFor(level).orElseThrow().reservesChunk(p.x,p.z));
                scan.put("infrastructure_proof",chunk.hasData(InfrastructureServer.CHUNK_PROOF)?chunk.getData(InfrastructureServer.CHUNK_PROOF):"");
                scan.put("construction_proof",chunk.hasData(RoadConstructionServer.CHUNK_PROOF)?chunk.getData(RoadConstructionServer.CHUNK_PROOF):"");
                scan.put("rail_proof",chunk.hasData(RailInfrastructureServer.CHUNK_PROOF)?chunk.getData(RailInfrastructureServer.CHUNK_PROOF):"");
                scans.put(p.x+","+p.z,Map.copyOf(scan));
            }catch(java.security.NoSuchAlgorithmException impossible){throw new IllegalStateException(impossible);}
        }
    }
    Map<String,Object> finish(ServerPlayer player){
        requireLevel(player);check(cold&&requested.size()==manifest.size()&&scans.size()==manifest.size(),"Incomplete modern order generation or full-height scans");
        check(identities(level).equals(identities),"A frozen plan changed during modern generation");
        for(var f:facilities)check(InfrastructureServer.isReady(level,f.id()),"Actual facility completion missing: "+f.id());
        featureOrder=ModernFeatureCoordinator.diagnostics(level);
        finished=true;release();return evidence();
    }
    Map<String,Object> stopped(){
        check(finished&&level!=null&&WorldCityServer.planFor(level).isEmpty()&&!ModernWorldServer.enabled(level),"Modern world did not shut down and release its active plans");
        check(Files.isRegularFile(level.getServer().getWorldPath(LevelResource.ROOT).resolve("level.dat")),"Modern order did not save its actual level");
        releasedFeatureOrder=ModernFeatureCoordinator.diagnostics(level);
        check(releasedFeatureOrder.get("active_sessions").equals(0),"Modern FEATURES retained a closed world");
        stopped=true;return evidence();
    }
    void release(){if(level!=null)for(var p:retained)level.getChunkSource().removeRegionTicket(RETAIN,p,0,p);retained.clear();}
    private Map<String,Object> evidence(){
        Map<String,Object> value=new LinkedHashMap<>();value.put("schema",1);value.put("direction",direction);value.put("seed",seed);value.put("world_folder",folder);
        value.put("identities",identities);value.put("fresh_at_level_load",fresh);value.put("cold_verified",cold);value.put("server_stopped",stopped);
        value.put("minimum_spawn_distance_chunks",minimumSpawnDistance);value.put("minimum_player_distance_chunks",minimumPlayerDistance);
        value.put("manifest",manifest.stream().map(p->List.of(p.x,p.z)).toList());value.put("request_order",requested.stream().map(p->List.of(p.x,p.z)).toList());
        value.put("explicit_full_requests",requested.size());value.put("retained_tickets",retained.size());value.put("hash_scope",HASH_SCOPE);
        value.put("facilities",facilities.stream().map(f->Map.of("id",f.id(),"kind",f.kind().name(),"country",f.countryId(),"city",f.cityId(),"complete",InfrastructureServer.isReady(level,f.id())||stopped)).toList());
        value.put("chunks",Map.copyOf(scans));value.put("planning_cost",costs);value.put("full_request_nanos",List.copyOf(requestNanos));value.put("elapsed_nanos",System.nanoTime()-started);
        value.put("feature_order_policy",ModernFeatureOrder.POLICY);value.put("outer_terrain_policy",ModernTerrainBaseline.POLICY);
        value.put("feature_light_policy",ModernFeatureLighting.POLICY);
        value.put("feature_order",featureOrder);value.put("released_feature_order",releasedFeatureOrder);
        return Map.copyOf(value);
    }
    private void requireLevel(ServerPlayer player){check(level==player.serverLevel()&&level.getServer().isSameThread(),"Modern probe used another world or thread");}
    private static int minimumOriginDistance(InfrastructurePlan.Facility f){var b=f.footprint();int min=Integer.MAX_VALUE;
        for(int z=Math.floorDiv(b.minZ(),16);z<=Math.floorDiv(b.maxZ(),16);z++)for(int x=Math.floorDiv(b.minX(),16);x<=Math.floorDiv(b.maxX(),16);x++)min=Math.min(min,Math.max(Math.abs(x),Math.abs(z)));return min;}
    private static int distance(ChunkPos a,ChunkPos b){return Math.max(Math.abs(a.x-b.x),Math.abs(a.z-b.z));}
    private static Map<String,String> identities(ServerLevel level){return Map.of("cities",WorldCityServer.planFor(level).orElseThrow().fingerprint(),
            "roads",RoadNetworkServer.planFor(level).orElseThrow().fingerprint(),"facilities",InfrastructureServer.planFor(level).orElseThrow().fingerprint(),
            "construction",RoadConstructionServer.planFor(level).orElseThrow().fingerprint(),"rail",RailInfrastructureServer.planFor(level).orElseThrow().fingerprint());}
    private static void check(boolean condition,String message){if(!condition)throw new IllegalStateException(message);}
}
