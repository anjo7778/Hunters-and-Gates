package com.huntersandgates.test;

import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.cityprovider.NativeClipboardAdmission;
import com.huntersandgates.cityprovider.mixin.CityWorldConstructionMaskAccess;
import com.huntersandgates.worldgen.WorldCityServer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import me.daddychurchill.CityWorld.Plats.FinishedBuildingLot;
import me.daddychurchill.CityWorld.Plats.PlatLot;
import me.daddychurchill.CityWorld.Plats.Urban.OfficeBuildingLot;
import me.daddychurchill.CityWorld.Plats.Urban.StoreBuildingLot;
import me.daddychurchill.CityWorld.Plats.Urban.LibraryBuildingLot;
import me.daddychurchill.CityWorld.Support.PlatMap;
import me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** Observes a complete original connected building through normal FULL generation; no copied building/writer. */
final class NativeOriginalBuildingProof {
    private static final int MAX_PLANNED_CHUNKS=1024,MAX_BUILDING_CHUNKS=16;
    record Selection(String nativeClass,List<ChunkPos> chunks,int groundY,int country,int city){
        Selection{chunks=List.copyOf(chunks);}
    }
    private NativeOriginalBuildingProof(){}
    static Selection select(ServerLevel level){
        var generator=(CityWorldChunkGenerator)level.getChunkSource().getGenerator();
        var context=generator.getContext(level);var mask=((CityWorldConstructionMaskAccess)(Object)context).hg$constructionMask();
        var geometry=WorldCityServer.planFor(level).orElseThrow();var terrain=WorldCityServer.terrainFor(level).orElseThrow();
        Set<Long> inspected=new HashSet<>();int budget=0;
        for(var site:geometry.sites())if(terrain.admitted(site.countryId(),site.cityId())){
            int centerX=site.centerX()>>4,centerZ=site.centerZ()>>4;
            int radius=Math.min(12,Math.max(1,site.radius()/16));
            for(int ring=0;ring<=radius;ring++)for(int dz=-ring;dz<=ring;dz++)for(int dx=-ring;dx<=ring;dx++){
                if(Math.max(Math.abs(dx),Math.abs(dz))!=ring)continue;
                int x=centerX+dx,z=centerZ+dz;
                if(!site.containsChunk(x,z)||!inspected.add(ChunkPos.asLong(x,z))||mask.blocksBuildings(x,z))continue;
                if(++budget>MAX_PLANNED_CHUNKS)throw new IllegalStateException("No complete original building within the bounded native plan search");
                var map=context.getPlatMap(x,z);var lot=map.getMapLot(x,z);
                // These exact original classes inherit the native finished-building geometry contract.
                if(lot==null||(lot.getClass()!=OfficeBuildingLot.class&&lot.getClass()!=StoreBuildingLot.class&&lot.getClass()!=LibraryBuildingLot.class))continue;
                var building=(FinishedBuildingLot)lot;List<ChunkPos> connected=new ArrayList<>();boolean valid=true;
                var nativeSite=context.citySites.siteAt(x*16+8,z*16+8);if(nativeSite==null)continue;
                for(int mz=0;mz<PlatMap.Width;mz++)for(int mx=0;mx<PlatMap.Width;mx++){
                    PlatLot other=map.getLot(mx,mz);if(other==null||!building.isConnected(other))continue;
                    int cx=map.originX+mx,cz=map.originZ+mz;var peer=context.citySites.siteAt(cx*16+8,cz*16+8);
                    if(mask.blocksBuildings(cx,cz)||!site.containsChunk(cx,cz)||!nativeSite.equals(peer))valid=false;
                    connected.add(new ChunkPos(cx,cz));
                }
                if(!valid||connected.isEmpty()||connected.size()>MAX_BUILDING_CHUNKS)continue;
                connected.sort(Comparator.comparingInt((ChunkPos c)->c.z).thenComparingInt(c->c.x));
                int minX=connected.stream().mapToInt(c->c.x).min().orElseThrow(),maxX=connected.stream().mapToInt(c->c.x).max().orElseThrow();
                int minZ=connected.stream().mapToInt(c->c.z).min().orElseThrow(),maxZ=connected.stream().mapToInt(c->c.z).max().orElseThrow();
                var complete=com.huntersandgates.cityprovider.NativeProceduralAdmission.completeBounds(lot,map,level.getMinBuildHeight(),level.getMaxBuildHeight());
                // This representative whole-building observer collects native lot
                // chunks only. Never certify a partial extra roof envelope;
                // separate native eave controls cover that original geometry.
                if(complete.minX()!=minX*16||complete.maxX()!=maxX*16+15||complete.minZ()!=minZ*16||complete.maxZ()!=maxZ*16+15)continue;
                try{NativeClipboardAdmission.requireFootprint(mask,complete,level.getMinBuildHeight(),level.getMaxBuildHeight());}
                catch(IllegalStateException reserved){continue;}
                return new Selection(lot.getClass().getName(),connected,nativeSite.level(),site.countryId(),site.cityId());
            }
        }
        throw new IllegalStateException("No complete unreserved original CityWorld finished building in admitted geographic cities");
    }
    static Map<String,Object> observe(ServerLevel level,Selection selection)throws Exception{
        var generator=(CityWorldChunkGenerator)level.getChunkSource().getGenerator();var context=generator.getContext(level);
        var digest=MessageDigest.getInstance("SHA-256");var encoded=new IdentityHashMap<BlockState,byte[]>();
        long solid=0,glass=0,doors=0,inspected=0;var mask=((CityWorldConstructionMaskAccess)(Object)context).hg$constructionMask();
        for(var cp:selection.chunks()){
            require(!mask.blocksBuildings(cp.x,cp.z),"A complete original building entered another owner's reservation");
            var chunk=level.getChunk(cp.x,cp.z);
            require(chunk.hasData(InfrastructureServer.GENERATION_PROOF)&&"committed".equals(chunk.getData(InfrastructureServer.GENERATION_PROOF)),"An original building chunk lacks its ordinary committed FEATURES transaction");
            var lot=context.getPlatMap(cp.x,cp.z).getMapLot(cp.x,cp.z);
            require(lot!=null&&lot.getClass().getName().equals(selection.nativeClass()),"Original native building identity changed during construction");
            digest.update((cp.x+","+cp.z+"\n").getBytes(StandardCharsets.UTF_8));
            for(int y=level.getMinBuildHeight();y<level.getMaxBuildHeight();y++)for(int z=cp.getMinBlockZ();z<=cp.getMaxBlockZ();z++)for(int x=cp.getMinBlockX();x<=cp.getMaxBlockX();x++){
                var at=new BlockPos(x,y,z);var state=chunk.getBlockState(at);inspected++;
                digest.update(encoded.computeIfAbsent(state,s->(s.toString()+"\n").getBytes(StandardCharsets.UTF_8)));
                if(y>selection.groundY()){
                    if(!state.isAir()&&state.getFluidState().isEmpty()&&!state.getCollisionShape(level,at).isEmpty())solid++;
                    if(BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().contains("glass"))glass++;
                    if(state.getBlock() instanceof DoorBlock)doors++;
                }
            }
        }
        require(inspected==(long)selection.chunks().size()*16*16*level.getHeight(),"Every original building column and build-height block must be observed");
        require(solid>=128&&glass>=4&&doors>=2,"Original native building lacks actual above-ground structure, windows or an entrance");
        var out=new LinkedHashMap<String,Object>();out.put("name","actual_complete_original_cityworld_building_constructed");
        out.put("native_class",selection.nativeClass());out.put("country",selection.country());out.put("city",selection.city());out.put("ground_y",selection.groundY());
        out.put("chunks",selection.chunks().stream().map(c->List.of(c.x,c.z)).toList());out.put("full_chunks",selection.chunks().size());
        out.put("min_y",level.getMinBuildHeight());out.put("max_y_exclusive",level.getMaxBuildHeight());out.put("inspected_blocks",inspected);
        out.put("above_ground_structural_blocks",solid);out.put("glass_blocks",glass);out.put("door_blocks",doors);
        out.put("block_sha256",HexFormat.of().formatHex(digest.digest()));return Collections.unmodifiableMap(out);
    }
    private static void require(boolean value,String message){if(!value)throw new IllegalStateException(message);}
}
