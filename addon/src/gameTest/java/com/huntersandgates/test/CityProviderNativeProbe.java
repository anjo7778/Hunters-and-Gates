package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.huntersandgates.worldgen.provider.CityGenerationProvider;
import com.huntersandgates.worldgen.provider.CityGenerationProviders;
import com.huntersandgates.worldgen.provider.CityProviderServer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import me.daddychurchill.CityWorld.api.CityWorldAPI;
import me.daddychurchill.CityWorld.api.LotInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Normal dedicated server: GameTestServer omits extra dimensions. Never operates on player saves. */
@EventBusSubscriber(modid=HuntersGatesTestMod.MOD_ID,value=Dist.DEDICATED_SERVER)
public final class CityProviderNativeProbe {
    private static final List<Map<String,Object>> CHECKS=new ArrayList<>();
    private static MinecraftServer server;
    private static ServerLevel city;
    private static CityGenerationProvider provider;
    private static CompletableFuture<?> pending;
    private static int phase;
    private static long started;
    private static boolean finished;
    private static final long FIXTURE_SEED=9L;
    private static final ChunkPos COLD=new ChunkPos(-131,227);
    private CityProviderNativeProbe(){}
    private static void require(boolean condition,String message){if(!condition)throw new IllegalStateException(message);}
    @SubscribeEvent public static void started(ServerStartedEvent event){
        if(!Boolean.getBoolean("huntersgates.cityProviderNative"))return;
        server=event.getServer();started=System.nanoTime();
        try{
            require(server.isDedicatedServer(),"Provider native proof requires a normal dedicated server");
            require(Files.isRegularFile(FMLPaths.GAMEDIR.get().resolve("city-provider-native.marker")),"Missing isolated native-test marker");
            require(server.overworld().getChunkSource().getGenerator() instanceof FlatLevelSource,"Unselected native main world is the fixture's real flat generator");
            require(CityGenerationProviders.forWorld(server.overworld()).isEmpty()&&CityProviderServer.bindingFor(server.overworld()).isEmpty(),"The adapter must not adopt a flat native world");
            CHECKS.add(Map.of("name","unselected_native_generator_not_adopted"));
            var key=ResourceKey.create(Registries.DIMENSION,ResourceLocation.fromNamespaceAndPath("huntersgates","city_provider_native_test"));
            city=server.getLevel(key);require(city!=null,"The ordinary native server must load its actual CityWorld dimension");
            require(server.overworld().getSeed()==FIXTURE_SEED&&city.getSeed()==FIXTURE_SEED,
                "The reproducible native component must retain its declared seed without changing its generator settings");
            provider=CityGenerationProviders.forWorld(city).orElseThrow();
            verifyCivicCapabilities(provider);
            CHECKS.add(Map.of("name","native_civic_capability_metadata_controls",
                    "scope","actual provider predicates only; no physical home, police facility or population admission"));
            require(!city.hasChunk(COLD.x,COLD.z),"Metadata-only target starts unloaded");provider.peekLot(city,COLD);
            require(!city.hasChunk(COLD.x,COLD.z),"Nonblocking metadata must not request chunks");
            pending=provider.planLot(city,COLD);phase=1;report("running",null);
        }catch(Throwable failure){finish(failure);}
    }
    private static void verifyCivicCapabilities(CityGenerationProvider actual){
        require(actual.id().toString().equals("huntersgates:cityworld"),"Civic capability controls require the actual selected CityWorld provider");
        require(actual.nativeHomeLot(civicLot("HouseLot","",false,false,false)),"Pinned Rural.HouseLot exposes its explicit residence capability");
        for(String interior:List.of("City hall","Courthouse"))
            require(actual.nativeGovernmentLot(civicLot("GovernmentBuildingLot",interior,false,false,false)),
                    "The original governmental interior remains eligible for a separate explicit civic-use check: "+interior);
        for(String type:List.of("FloatingHouseLot","FloodedHouseLot","SandDunesHouseLot","SnowDunesHouseLot","StoreBuildingLot","GovernmentBuildingLot","ApartmentLot"))
            require(!actual.nativeHomeLot(civicLot(type,"House",false,false,false)),"Unqualified native residence type rejected: "+type);
        for(String interior:List.of("School","","Police","city hall","Courthouse annex"))
            require(!actual.nativeGovernmentLot(civicLot("GovernmentBuildingLot",interior,false,false,false)),
                    "Unknown or non-governmental interior cannot become police-use premises: "+interior);
        for(String type:List.of("HouseLot","StoreBuildingLot","PoliceLot","GenericBuildingLot"))
            require(!actual.nativeGovernmentLot(civicLot(type,"City hall",false,false,false)),"Interior text cannot promote a different native lot class: "+type);
        for(int excluded=0;excluded<3;excluded++){
            boolean road=excluded==0,schematic=excluded==1,retail=excluded==2;
            require(!actual.nativeHomeLot(civicLot("HouseLot","",road,schematic,retail))
                            &&!actual.nativeGovernmentLot(civicLot("GovernmentBuildingLot","City hall",road,schematic,retail)),
                    "Road, schematic or retail metadata cannot silently acquire native civic capability");
        }
        require(!actual.nativeHomeLot(null)&&!actual.nativeGovernmentLot(null),"Absent metadata grants no civic capability");
    }
    private static CityGenerationProvider.Lot civicLot(String type,String interior,boolean road,boolean schematic,boolean retail){
        return new CityGenerationProvider.Lot("fixture/civic/lot","fixture/civic/district",new ChunkPos(-2,3),type,interior,64,
                road,false,schematic?java.util.Optional.of("fixture.schematic"):java.util.Optional.empty(),
                retail?java.util.Optional.of(new CityGenerationProvider.Retail("SMALL","BOOKS")):java.util.Optional.empty());
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post event){
        if(server==null||event.getServer()!=server||finished)return;
        try{
            require(System.nanoTime()-started<180_000_000_000L,"Bounded native provider proof timed out");
            if(!pending.isDone())return;
            if(phase==1){
                @SuppressWarnings("unchecked") var planned=(java.util.Optional<CityGenerationProvider.Lot>)pending.join();
                var lot=planned.orElseThrow();
                require(!city.hasChunk(COLD.x,COLD.z),"Async native planning must not materialize a terrain chunk");
                require(provider.peekLot(city,COLD).orElseThrow().equals(lot),"Native warm snapshot agrees with native async plan");
                require(lot.id().endsWith("/lot/-131/227")&&lot.district().endsWith("/district/-14/22"),"Stable lot/district identity must use negative-coordinate floor division");
                CHECKS.add(Map.of("name","native_planning_without_chunk_generation","lot",lot.id(),"district",lot.district()));
                pending=CompletableFuture.supplyAsync(()->CityWorldAPI.findLots(city,BlockPos.ZERO,entry->entry.isRoad()&&entry.naturePercent()<.6,512,1,30_000L));phase=2;report("running",null);
            }else if(phase==2){
                @SuppressWarnings("unchecked") var found=(List<LotInfo>)pending.join();require(!found.isEmpty(),"The bounded native plan must contain an urban road");
                var lot=found.getFirst();var chunk=lot.chunk();
                var snapshot=provider.peekLot(city,chunk).orElseThrow();
                require(snapshot.road()&&snapshot.nativeType().equals(lot.lotClass()),"Provider snapshot must describe the actual native road");
                long before=System.nanoTime();city.getChunk(chunk.x,chunk.z,ChunkStatus.FULL,true);
                int paved=0,clear=0;Map<String,Integer> materials=new TreeMap<>();
                for(int z=chunk.getMinBlockZ();z<=chunk.getMaxBlockZ();z++)for(int x=chunk.getMinBlockX();x<=chunk.getMaxBlockX();x++){
                    boolean pavement=false,walkable=false;
                    for(int y=snapshot.streetLevel()-3;y<=snapshot.streetLevel()+4;y++){
                        var pos=new BlockPos(x,y,z);var state=city.getBlockState(pos);var id=BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
                        boolean made=id.equals("roads:asphalt")||id.contains("concrete")||id.contains("terracotta")||id.contains("quartz")||id.equals("minecraft:white_wool");
                        if(made){materials.merge(id,1,Integer::sum);pavement=true;}
                        if(made&&city.getBlockState(pos.above()).isAir()&&city.getBlockState(pos.above(2)).isAir())walkable=true;
                    }
                    if(pavement)paved++;if(walkable)clear++;
                }
                require(paved>=32&&clear>=32,"Native FULL road lacks physical paving/clearance: paved="+paved+", clear="+clear+", materials="+materials);
                require(materials.getOrDefault("roads:asphalt",0)>=32,"The selected city palette must physically generate native Roads asphalt");
                require(provider.peekLot(city,chunk).orElseThrow().equals(snapshot),"Generated terrain must retain its original translated native metadata");
                CHECKS.add(Map.of("name","native_full_road_blocks_and_clearance","chunk",List.of(chunk.x,chunk.z),"native_base_street_level",lot.streetLevel(),"street_level",snapshot.streetLevel(),"paved_columns",paved,"clear_columns",clear,"materials",materials,"generation_wall_ms",(System.nanoTime()-before)/1_000_000));
                finish(null);
            }
        }catch(Throwable failure){finish(failure);}
    }
    private static void finish(Throwable failure){
        finished=true;
        try{
            report(failure==null?"passed":"failed",failure);
            if(failure!=null)com.mojang.logging.LogUtils.getLogger().error("HG_CITY_PROVIDER_NATIVE_FAILED",failure);
            else com.mojang.logging.LogUtils.getLogger().info("HG_CITY_PROVIDER_NATIVE_PASSED: {} native component checks",CHECKS.size());
        }finally{if(server!=null)server.halt(false);}
    }
    private static void report(String status,Throwable failure){
        try{
            var data=new java.util.LinkedHashMap<String,Object>();data.put("schema",1);data.put("status",status);data.put("scope","native provider component only; not whole-city/NPC/transport/performance acceptance");
            data.put("fixture_seed",FIXTURE_SEED);data.put("native_seed",city==null?null:city.getSeed());
            data.put("source",System.getProperty("huntersgates.cityProviderNativeSource","local"));data.put("updated_utc",Instant.now().toString());data.put("elapsed_ms",(System.nanoTime()-started)/1_000_000);data.put("checks",List.copyOf(CHECKS));
            if(failure!=null)data.put("error",failure.toString());
            Files.writeString(FMLPaths.GAMEDIR.get().resolve("city-provider-native-result.json"),new GsonBuilder().setPrettyPrinting().create().toJson(data));
        }catch(Exception writeFailure){throw new IllegalStateException("Cannot preserve native provider proof",writeFailure);}
    }
}
