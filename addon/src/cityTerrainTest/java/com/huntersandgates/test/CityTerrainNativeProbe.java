package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.worldgen.provider.CityGenerationProviders;
import com.huntersandgates.worldgen.provider.CityProviderServer;
import com.yucareux.tellus.worldgen.EarthChunkGenerator;
import com.yucareux.tellus.worldgen.EarthProjection;
import java.nio.file.Files;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import me.daddychurchill.CityWorld.api.CityWorldAPI;
import me.daddychurchill.CityWorld.api.LotInfo;
import me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator;
import me.daddychurchill.CityWorld.worldgen.TellusTerrainBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Fresh normal dedicated world only; no player input, grants, fabricated terrain or alternate transport. */
@EventBusSubscriber(modid=HuntersGatesTestMod.MOD_ID,value=Dist.DEDICATED_SERVER)
public final class CityTerrainNativeProbe {
    private static final List<Map<String,Object>> CHECKS=new ArrayList<>();
    private static MinecraftServer server;
    private static ServerLevel world;
    private static EarthChunkGenerator earth;
    private static CompletableFuture<List<LotInfo>> pending;
    private static long started;
    private static boolean finished;
    private static int phase;
    private static void require(boolean condition,String reason){if(!condition)throw new IllegalStateException(reason);}
    @SubscribeEvent public static void started(ServerStartedEvent event){
        if(!Boolean.getBoolean("huntersgates.cityTerrainNative"))return;
        server=event.getServer();world=server.overworld();started=System.nanoTime();
        try{
            require(server.isDedicatedServer()&&Files.isRegularFile(FMLPaths.GAMEDIR.get().resolve("city-terrain-native.marker")),"Fresh marked dedicated terrain trial required");
            require(world.getSeed()==9,"Exact trial seed must survive native world creation");
            require(world.getChunkSource().getGenerator() instanceof CityWorldChunkGenerator,"The real overworld must use the explicit CityWorld terrain wrapper");
            var city=(CityWorldChunkGenerator)world.getChunkSource().getGenerator();
            require(city.terrainDelegate().orElseThrow() instanceof EarthChunkGenerator,"The actual retained delegate must be original Tellus Earth");
            earth=(EarthChunkGenerator)city.terrainDelegate().orElseThrow();TellusTerrainBridge.validate(earth);
            int x=Mth.floor(earth.settings().spawnLongitude()*EarthProjection.blocksPerDegree(earth.settings().worldScale()));
            int z=Mth.floor(EarthProjection.latToBlockZ(earth.settings().spawnLatitude(),earth.settings().worldScale()));
            var spawn=world.getSharedSpawnPos();
            require(spawn.getX()==x&&spawn.getZ()==z,"Native Tellus geographic spawn may not silently become zero/ocean");
            var provider=CityGenerationProviders.forWorld(world).orElseThrow();var origin=provider.countryOrigin(world).orElseThrow();
            var config=CountryServer.data(server).state().config();
            require(origin.x()==x&&origin.z()==z&&config.originX()==x&&config.originZ()==z,"Fresh political geography must retain the actual native projected origin");
            var binding=CityProviderServer.bindingFor(world).orElseThrow();
            require(binding.version().contains("hg.terrain.1"),"Saved provider identity must distinguish the source-built terrain version");
            CHECKS.add(Map.of("name","actual_native_delegate_spawn_and_country_origin","spawn",List.of(x,spawn.getY(),z),"provider_version",provider.version(),"configuration_hash",provider.configurationHash(world)));
            var heights=new ArrayList<Integer>();
            for(int dx:new int[]{-512,0,512})for(int dz:new int[]{-512,0,512}){
                int raw=TellusTerrainBridge.baseHeight(earth,x+dx,z+dz,Heightmap.Types.OCEAN_FLOOR_WG,world,world.getChunkSource().randomState());
                require(raw>world.getMinBuildHeight()&&raw<world.getMaxBuildHeight(),"Native geographic column must fit the standard world height");heights.add(raw);
            }
            require(heights.stream().distinct().count()>=2,"Geographic samples must contain actual terrain variation, not one flat fast-spawn placeholder");
            CHECKS.add(Map.of("name","actual_geographic_column_variation","heights",heights));
            pending=CompletableFuture.supplyAsync(()->CityWorldAPI.findLots(world,spawn,lot->lot.isRoad()&&lot.naturePercent()<.6,2048,1,60_000L));phase=1;report("running",null);
        }catch(Throwable failure){finish(failure);}
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post event){
        if(server==null||event.getServer()!=server||finished)return;
        try{
            require(System.nanoTime()-started<240_000_000_000L,"Bounded combined terrain component timed out");
            if(!pending.isDone())return;
            var found=pending.join();require(!found.isEmpty(),"Bounded native planning found no required actual city/rural lot");
            var lot=found.getFirst();var chunk=lot.chunk();world.getChunk(chunk.x,chunk.z,ChunkStatus.FULL,true);
            if(phase==1){
                int paved=0,clear=0;var materials=new TreeMap<String,Integer>();
                for(int z=chunk.getMinBlockZ();z<=chunk.getMaxBlockZ();z++)for(int x=chunk.getMinBlockX();x<=chunk.getMaxBlockX();x++){
                    boolean p=false,c=false;
                    for(int y=lot.streetLevel()-3;y<=lot.streetLevel()+4;y++){
                        var pos=new BlockPos(x,y,z);String id=BuiltInRegistries.BLOCK.getKey(world.getBlockState(pos).getBlock()).toString();
                        if(id.equals("roads:asphalt")||id.contains("concrete")||id.contains("terracotta")||id.contains("quartz")||id.equals("minecraft:white_wool")){
                            p=true;materials.merge(id,1,Integer::sum);if(world.getBlockState(pos.above()).isAir()&&world.getBlockState(pos.above(2)).isAir())c=true;
                        }
                    }
                    if(p)paved++;if(c)clear++;
                }
                require(paved>=32&&clear>=32,"Actual FULL city road lacks physical paving or two-block clearance");
                require(materials.getOrDefault("roads:asphalt",0)>=32,"The selected city palette must physically generate native Roads asphalt");
                CHECKS.add(Map.of("name","physical_city_road_on_native_geographic_terrain","chunk",List.of(chunk.x,chunk.z),"paved_columns",paved,"clear_columns",clear,"materials",materials));
                pending=CompletableFuture.supplyAsync(()->CityWorldAPI.findLots(world,world.getSharedSpawnPos(),entry->!entry.isRoad()&&entry.naturePercent()>.95,1024,1,30_000L));phase=2;report("running",null);
            }else{
                int supported=0;var heights=new ArrayList<Integer>();
                for(int dz:new int[]{2,6,10,14})for(int dx:new int[]{2,6,10,14}){
                    int x=chunk.getMinBlockX()+dx,z=chunk.getMinBlockZ()+dz;
                    int raw=TellusTerrainBridge.baseHeight(earth,x,z,Heightmap.Types.OCEAN_FLOOR_WG,world,world.getChunkSource().randomState());heights.add(raw);
                    var floor=world.getBlockState(new BlockPos(x,raw-2,z));if(!floor.isAir()&&floor.getFluidState().isEmpty())supported++;
                }
                require(supported>=8,"Actual rural FULL chunk must retain native geographic ground, not empty decorative metadata");
                CHECKS.add(Map.of("name","physical_native_rural_ground","chunk",List.of(chunk.x,chunk.z),"supported_columns",supported,"native_heights",heights));finish(null);
            }
        }catch(Throwable failure){finish(failure);}
    }
    private static void finish(Throwable failure){
        finished=true;
        try{report(failure==null?"passed":"failed",failure);if(failure!=null)com.mojang.logging.LogUtils.getLogger().error("HG_CITY_TERRAIN_NATIVE_FAILED",failure);}
        finally{if(server!=null)server.halt(false);}
    }
    private static void report(String status,Throwable failure){
        try{
            var data=new LinkedHashMap<String,Object>();data.put("schema",1);data.put("status",status);data.put("source",System.getProperty("huntersgates.cityTerrainSource","local"));
            data.put("updated_utc",Instant.now().toString());data.put("scope","combined terrain component only; no complete city, player, NPC, transportation or performance acceptance");data.put("checks",List.copyOf(CHECKS));
            if(failure!=null)data.put("error",failure.toString());Files.writeString(FMLPaths.GAMEDIR.get().resolve("city-terrain-native-result.json"),new GsonBuilder().setPrettyPrinting().create().toJson(data));
        }catch(Exception failureToRecord){throw new IllegalStateException("Cannot preserve terrain proof",failureToRecord);}
    }
}
