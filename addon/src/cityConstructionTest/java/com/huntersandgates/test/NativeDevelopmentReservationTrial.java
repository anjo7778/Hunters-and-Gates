package com.huntersandgates.test;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.citylife.CityLifeService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/** Observes the normally generated shop through the original full-construction
 * fixture and its real new-server reopen. No reflected plan, direct block
 * writer, development receipt, demand, money or worker is supplied here. This
 * qualifies reservation persistence, not a completed construction journey. */
final class NativeDevelopmentReservationTrial {
    private final ServerLevel level;
    private final InfrastructurePlan plan;
    private final InfrastructurePlan.Facility shop;
    private final boolean society;
    private final JsonObject previous;
    private final List<ChunkPos> chunks=new ArrayList<>();
    private int cursor,waiting;
    private Map<String,Object> observation;

    NativeDevelopmentReservationTrial(ServerLevel level,JsonObject previous){
        this.level=level;this.previous=previous;
        plan=InfrastructureServer.planFor(level).orElseThrow();
        society=net.neoforged.fml.ModList.get().isLoaded("hunter_society");
        shop=plan.powerFacilities().stream().filter(f->f.kind()==FacilityKind.SHOP).findFirst().orElseThrow(
                ()->new IllegalStateException("Native construction seed has no enrolled shop to observe"));
        require(shop.municipalDevelopmentLot()==society,"Fresh construction capability must match the actual Society owner");
        var box=shop.footprint();
        for(int z=Math.floorDiv(box.minZ(),16);z<=Math.floorDiv(box.maxZ(),16);z++)
            for(int x=Math.floorDiv(box.minX(),16);x<=Math.floorDiv(box.maxX(),16);x++)chunks.add(new ChunkPos(x,z));
        require(!chunks.isEmpty()&&chunks.size()<=4,"Shop observation must remain inside its original finite reservation");
    }

    boolean tick()throws Exception{
        if(observation!=null)return true;
        if(cursor<chunks.size()){
            var position=chunks.get(cursor++);
            var chunk=level.getChunk(position.x,position.z,ChunkStatus.FULL,true);
            require(chunk.hasData(InfrastructureServer.GENERATION_PROOF)
                    &&"committed".equals(chunk.getData(InfrastructureServer.GENERATION_PROOF)),
                    "Shop must come from the original committed native FEATURES operation");
            require(chunk.hasData(InfrastructureServer.CHUNK_PROOF)
                    &&plan.fingerprint().equals(chunk.getData(InfrastructureServer.CHUNK_PROOF)),
                    "Native shop chunk must retain the exact original infrastructure proof");
            return false;
        }
        var saved=InfrastructureServer.checkpointFor(level).orElseThrow();
        if(!saved.landReady(shop.id())){
            require(++waiting<=100,"Actual shop chunk completion did not reach the original saved owner");return false;
        }
        require(InfrastructureServer.planFor(level).orElseThrow().fingerprint().equals(plan.fingerprint()),
                "Native observation cannot replace the frozen facility plan");
        var digest=MessageDigest.getInstance("SHA-256");var box=shop.footprint();int initial=0,superstructure=0;
        for(int z=box.minZ();z<=box.maxZ();z++)for(int x=box.minX();x<=box.maxX();x++)
            for(int y=shop.minimumY();y<=shop.maximumY();y++){
                var position=new BlockPos(x,y,z);var expected=DevelopmentBlueprint.initialBlock(shop,x,y,z);
                var actual=level.getBlockState(position);
                require(expected!=null&&DevelopmentBlueprint.matches(actual,expected),
                        "Normally generated shop differs from its original capability-selected template at "+position);
                require(!actual.hasBlockEntity()||level.getBlockEntity(position)!=null,
                        "An authored native shop inventory or terminal is missing");
                if(!actual.isAir()){
                    if(DevelopmentBlueprint.initialCell(shop,position))initial++;else superstructure++;
                }
                digest.update((actual.toString()+"\n").getBytes(StandardCharsets.UTF_8));
            }
        boolean ready=InfrastructureServer.isReady(level,shop.id());
        require(initial>0&&ready!=society,"A deferred native reservation cannot publish a completed service");
        require(society?superstructure==0:superstructure>0,"Optional absence must retain the complete original shop");
        boolean property=false,business=false;
        if(society){
            var state=CityLifeService.state(level.getServer());
            require(state!=null,"The actual Society owner must be available");
            property=state.property(shop.id())!=null;business=state.business(shop.id())!=null;
            require(!property&&!business,"Deferred physical land must not register property or retail prematurely");
        }
        var record=new LinkedHashMap<String,Object>();record.put("schema",1);record.put("facility",shop.id());
        record.put("template",shop.templateId());record.put("society_present",society);record.put("deferred",shop.municipalDevelopmentLot());
        record.put("land_ready",true);record.put("service_ready",ready);record.put("property_registered",property);record.put("business_registered",business);
        record.put("initial_cells",initial);record.put("superstructure_cells",superstructure);
        record.put("native_chunks",chunks.stream().map(c->List.of(c.x,c.z)).toList());
        record.put("block_sha256",java.util.HexFormat.of().formatHex(digest.digest()));record.put("plan_sha256",plan.fingerprint());
        if(previous!=null)require(new Gson().toJsonTree(record).equals(previous),
                "The exact native shop policy, blocks, admission and owner identity must survive the new-server reopen");
        observation=Map.copyOf(record);return true;
    }
    Map<String,Object> record(){return observation==null?Map.of():observation;}
    private static void require(boolean condition,String message){if(!condition)throw new IllegalStateException(message);}
}
