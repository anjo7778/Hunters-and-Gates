package com.huntersandgates.test;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.huntersandgates.city.infrastructure.*;
import com.huntersandgates.food.*;
import com.huntersandgates.food.world.*;
import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.storage.LevelResource;

/** Observes original FEATURES generation and the normal saved Food queue.
 * Supplies no blocks, money, stock, actors, commissioning command or owner. */
final class NativeFoodDistrictTrial implements AutoCloseable {
    private final ServerLevel level;
    private final InfrastructurePlan plan;
    private final InfrastructurePlan.Facility facility,retail;
    private final JsonObject previous;
    private final List<ChunkPos> chunks=new ArrayList<>();
    private final Set<ChunkPos> tickets=new LinkedHashSet<>();
    private int cursor,waiting;
    private Map<String,Object> observation;

    NativeFoodDistrictTrial(ServerLevel level,JsonObject previous){
        this.level=level;this.previous=previous;
        plan=InfrastructureServer.planFor(level).orElseThrow();
        facility=plan.foodDistricts().stream().findFirst().orElseThrow();
        retail=plan.facility(FoodDistrictReservations.retailId(facility.site())).orElseThrow();
        var box=facility.footprint();var peer=retail.footprint();
        for(int z=Math.floorDiv(Math.min(box.minZ(),peer.minZ()),16);z<=Math.floorDiv(Math.max(box.maxZ(),peer.maxZ()),16);z++)
            for(int x=Math.floorDiv(Math.min(box.minX(),peer.minX()),16);x<=Math.floorDiv(Math.max(box.maxX(),peer.maxX()),16);x++)chunks.add(new ChunkPos(x,z));
        require(!chunks.isEmpty()&&chunks.size()<=80,"Food observation exceeds its finite original reservation");
    }
    boolean tick(){
        if(observation!=null)return true;
        if(cursor<chunks.size()){
            var pos=chunks.get(cursor++);
            // Isolated fixture tickets expose normal loaded gameplay. They are
            // retired before native stop and never installed by production.
            if(!level.getForcedChunks().contains(pos.toLong())){level.setChunkForced(pos.x,pos.z,true);tickets.add(pos);}
            var chunk=level.getChunk(pos.x,pos.z,ChunkStatus.FULL,true);
            require(chunk.hasData(InfrastructureServer.GENERATION_PROOF)&&"committed".equals(chunk.getData(InfrastructureServer.GENERATION_PROOF)),"Food land bypassed original native FEATURES");
            if(plan.reservesChunk(pos.x,pos.z))require(chunk.hasData(InfrastructureServer.CHUNK_PROOF)&&plan.fingerprint().equals(chunk.getData(InfrastructureServer.CHUNK_PROOF)),"Food land lost original infrastructure receipt");
            return false;
        }
        var food=FoodRuntime.existingData(level.getServer());
        require(food!=null&&food.healthy(),"Original food owner is unavailable");
        var district=food.districts().stream().filter(d->d.id.equals(FoodDistrictReservations.districtId(facility.site()))).findFirst().orElseThrow();
        if(!district.commissioned){require(++waiting<=6000,"Normal Food commissioning did not finish: cursor="+district.nextBlock);return false;}
        require(FoodRuntime.enabled(level.getServer())&&FoodCityDistricts.ready(level.getServer(),food),"Generated food remains paused after commissioning");
        require(InfrastructureServer.checkpointFor(level).orElseThrow().foodOwnerBound(),"Original root did not persist Food admission");
        require(InfrastructureServer.checkpointFor(level).orElseThrow().landReady(facility.id()),"Generated Food land lacks actual completion receipts");
        var rows=new ArrayList<Map<String,Object>>();
        for(var site:district.plan().sites()){
            require(FoodDistrictBuilder.ready(level,site),"Generated premise lacks native container, entrance or dock: "+site.id());
            var business=food.economy().business(site.id());
            require(business!=null&&business.kind().name().equals(site.kind())&&business.position().equals(FoodRuntime.position(level,site.counter())),"Generated business lost its original owner/counter: "+site.id());
            rows.add(Map.of("id",site.id(),"kind",site.kind(),"counter",List.of(site.counter().getX(),site.counter().getY(),site.counter().getZ()),
                    "workers",business.workers().stream().map(w->w.id().toString()).sorted().toList()));
        }
        require(rows.size()==19,"A generated food district must retain all nineteen original premises");
        for(var label:district.plan().signs())require(level.getBlockEntity(label.position()) instanceof SignBlockEntity sign&&sign.isWaxed(),"Normal commissioning did not label its original signs");
        var record=new LinkedHashMap<String,Object>();record.put("schema",1);record.put("facility",facility.id());record.put("retail",retail.id());
        record.put("district",district.id);record.put("layout",district.layout);record.put("geometry",district.fingerprint);
        record.put("infrastructure",plan.fingerprint());record.put("original_owner_bound",true);record.put("commissioned",true);
        record.put("premises",rows);record.put("native_chunks",chunks.stream().map(c->List.of(c.x,c.z)).toList());
        // Inventory, crops, wages and daily work can legitimately change. The
        // frozen original geometry and worker identities cannot be reseeded.
        if(previous!=null)require(new Gson().toJsonTree(record).equals(previous),"Generated Food geometry or original identities changed across actual process reopen");
        observation=Map.copyOf(record);return true;
    }
    void verifySaved(){
        require(observation!=null,"Food observation did not complete before native stop");
        var food=FoodSavedData.readPrimary(level.getServer().getWorldPath(LevelResource.ROOT).resolve("data"),level.registryAccess()).orElseThrow();
        require(food.healthy(),"Native stop did not preserve the original Food primary");
        var id=FoodDistrictReservations.districtId(facility.site());
        var district=food.districts().stream().filter(d->d.id.equals(id)).findFirst().orElseThrow();
        require(district.commissioned&&district.fingerprint.equals(FoodDistrictTemplate.plan(facility).fingerprint()),"Native stop lost completed original Food queue");
        for(var site:district.plan().sites())require(food.economy().business(site.id())!=null,"Native stop lost original Food business: "+site.id());
    }
    Map<String,Object> record(){return observation==null?Map.of():observation;}
    @Override public void close(){for(var pos:tickets)level.setChunkForced(pos.x,pos.z,false);tickets.clear();}
    private static void require(boolean condition,String message){if(!condition)throw new IllegalStateException(message);}
}
