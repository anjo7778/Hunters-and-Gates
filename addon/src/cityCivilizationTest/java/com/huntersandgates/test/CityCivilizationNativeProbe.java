package com.huntersandgates.test;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.huntersandgates.country.CountryServer;
import com.huntersandgates.worldgen.*;
import com.huntersandgates.worldgen.provider.*;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import me.daddychurchill.CityWorld.api.CityWorldAPI;
import me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Real fresh/reopened main world, original country owner, native generator and disk-backed checkpoints. */
@EventBusSubscriber(modid=HuntersGatesTestMod.MOD_ID,value=Dist.DEDICATED_SERVER)
public final class CityCivilizationNativeProbe {
    private static final boolean REOPEN=Boolean.getBoolean("huntersgates.cityCivilizationReopen");
    private static final List<Map<String,Object>> CHECKS=new ArrayList<>();
    private static ServerLevel level;private static Throwable failure;private static boolean finished,started;
    private static long began;private static int cursor,roadChunks;
    private static CityTerrainSurvey.Decision selected;private static String geometry,survey,configuration,physical;
    private static JsonObject original;
    private static java.util.concurrent.CompletableFuture<java.util.Optional<CityGenerationProvider.Lot>> pendingMetadata;
    private CityCivilizationNativeProbe(){}
    private static void require(boolean value,String message){if(!value)throw new IllegalStateException(message);}
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void begin(LevelEvent.Load event){
        if(Boolean.getBoolean("huntersgates.cityCivilizationNative") && event.getLevel() instanceof ServerLevel candidate && candidate.dimension().equals(Level.OVERWORLD))began=System.nanoTime();
    }
    @SubscribeEvent(priority=EventPriority.LOW) public static void loaded(LevelEvent.Load event){
        if(!Boolean.getBoolean("huntersgates.cityCivilizationNative")||!(event.getLevel() instanceof ServerLevel candidate)||!candidate.dimension().equals(Level.OVERWORLD))return;
        level=candidate;
        try{
            require(Files.isRegularFile(FMLPaths.GAMEDIR.get().resolve("city-provider-native.marker")),"Isolated native marker is required");
            require(level.getChunkSource().getLoadedChunksCount()==0,"HG geometry must be installed before any world chunks");
            require(WorldCityServer.usesNativeProvider(level),"HG native city activation did not run");
            var plan=WorldCityServer.planFor(level).orElseThrow();var terrain=WorldCityServer.terrainFor(level).orElseThrow();
            require(terrain.admittedSiteCount()>0,"The genuine raw terrain survey admitted no actual city sites");
            geometry=plan.fingerprint();survey=terrain.fingerprint();
            var nativeGenerator=(CityWorldChunkGenerator)level.getChunkSource().getGenerator();
            var nativeOwner=nativeGenerator.getContext(level);
            require(nativeGenerator.externalCities()&&nativeOwner.getPlatMapCount()==0,"CityWorld must have no earlier random/planned city lots");
            nativePolicyContracts(nativeGenerator);
            int actual=0;
            for(var decision:terrain.decisions()){
                var site=nativeOwner.citySites.siteAt(decision.selectedX(),decision.selectedZ());
                if(decision.admitted()){
                    require(site!=null&&site.centreX()==decision.selectedX()&&site.centreZ()==decision.selectedZ(),"Native city center disagrees with saved country terrain decision");
                    require(site.level()==71+6*(com.huntersandgates.transport.roads.RoadConstructionPlan.initialCityGrade(decision)-71)/6&&site.radius()*1.12<=decision.radius(),"Native shifted grade/core exceeds the HG approved footprint");actual++;
                    if(selected==null)selected=decision;
                }
            }
            require(actual==terrain.admittedSiteCount(),"Every admitted HG city must bind exactly one native core");
            var detached=CityTerrainSampler.fromGenerationInputs(nativeGenerator,null,level.getMinBuildHeight(),level.getHeight());
            require(!detached.supported(),"Generic unreviewed generator inputs must stay denied outside explicit provider capture");
            CHECKS.add(Map.of("name","hg_saved_sites_bound_before_native_planning","logical_sites",plan.siteCount(),"admitted_sites",actual,"loaded_chunks",0,"native_platmaps",0,"geometry",geometry,"survey",survey));
            if(REOPEN){
                original=com.google.gson.JsonParser.parseString(Files.readString(FMLPaths.GAMEDIR.get().resolve("city-civilization-native-result.json"))).getAsJsonObject();
                require(original.get("status").getAsString().equals("passed")&&original.get("source").getAsString().equals(source()),"Real reopen requires source-matched original passing evidence");
                require(WorldCityServer.terrainDiagnosticsFor(level).isEmpty(),"A real reopen must restore saved samples without resurveying terrain");
                require(original.get("geometry").getAsString().equals(geometry)&&original.get("survey").getAsString().equals(survey),"Saved geometry or original native terrain decisions changed");
                CHECKS.add(Map.of("name","real_reopen_restores_without_terrain_resurvey"));
            }else{
                var diagnostics=WorldCityServer.terrainDiagnosticsFor(level).orElseThrow();
                require(diagnostics.sampledCoordinates()>0&&diagnostics.sampledCoordinates()<=CityTerrainSampler.MAX_SAMPLE_COORDINATES&&diagnostics.baseHeightCalls()==2L*diagnostics.sampledCoordinates(),"Actual raw native height work exceeded/misreported the finite survey");
                CHECKS.add(Map.of("name","actual_detached_native_terrain_survey","coordinates",diagnostics.sampledCoordinates(),"native_height_calls",diagnostics.baseHeightCalls()));
            }
        }catch(Throwable error){failure=error;}
    }
    @SubscribeEvent public static void started(ServerStartedEvent event){
        if(!Boolean.getBoolean("huntersgates.cityCivilizationNative"))return;
        if(failure!=null){finish(event.getServer(),failure);return;}
        try{
            var provider=CityGenerationProviders.forWorld(level).orElseThrow();configuration=CityProviderServer.bindingFor(level).orElseThrow().configurationHash();
            require(provider.configurationHash(level).equals(configuration),"Native provider binding omitted current saved city policy");
            if(REOPEN)require(original.get("configuration").getAsString().equals(configuration),"Saved provider binding changed across actual new server");
            event.getServer().saveEverything(false,true,true);net.neoforged.neoforge.common.IOUtilities.waitUntilIOWorkerComplete();
            var file=event.getServer().getWorldPath(LevelResource.ROOT).resolve("data/"+WorldCitySavedData.NAME+".dat");
            var nbt=net.minecraft.nbt.NbtIo.readCompressed(file,net.minecraft.nbt.NbtAccounter.create(1_048_576)).getCompound("data");
            var saved=WorldCitySavedData.load(nbt,level.registryAccess());
            require(saved.usesNativeProvider()&&saved.schema()==4&&saved.matches(WorldCityServer.planFor(level).orElseThrow())&&saved.restoreSurvey(level.getSeed(),CountryServer.data(event.getServer()).state().countries()).fingerprint().equals(survey),"Actual saved native schema/geography cannot be restored");
            CHECKS.add(Map.of("name","actual_saved_native_checkpoint_and_provider","schema",saved.schema(),"provider",saved.providerPolicy(),"configuration",configuration));
            started=true;
        }catch(Throwable error){finish(event.getServer(),error);}
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post event){
        if(!started||finished||event.getServer()!=level.getServer())return;
        try{
            require(System.nanoTime()-began<600_000_000_000L,"Native country/city proof exceeded ten real minutes");
            // One actual FULL chunk per real server tick; this never fabricates blocks or injects evidence.
            int dx=cursor%3-1,dz=cursor/3-1;
            int cx=Math.floorDiv(selected.selectedX(),16)+dx,cz=Math.floorDiv(selected.selectedZ(),16)+dz;
            var position=new net.minecraft.world.level.ChunkPos(cx,cz);
            var adapter=CityGenerationProviders.forWorld(level).orElseThrow();
            if(pendingMetadata==null){pendingMetadata=adapter.planLot(level,position);return;}
            if(!pendingMetadata.isDone())return;
            var metadata=pendingMetadata.join().orElseThrow();pendingMetadata=null;
            var chunk=level.getChunk(cx,cz,ChunkStatus.FULL,true);
            var lot=CityWorldAPI.lotAtIfPlanned(level,chunk.getPos().getMiddleBlockPosition(64)).orElseThrow();
            int grade=com.huntersandgates.transport.roads.RoadConstructionPlan.initialCityGrade(selected);
            int groundSupport=0,firstFloorSupport=0;
            for(int z=chunk.getPos().getMinBlockZ();z<=chunk.getPos().getMaxBlockZ();z++)for(int x=chunk.getPos().getMinBlockX();x<=chunk.getPos().getMaxBlockX();x++){
                var ground=new BlockPos(x,grade,z);var floor=ground.above();
                if(!chunk.getBlockState(ground).getCollisionShape(level,ground).isEmpty())groundSupport++;
                if(!chunk.getBlockState(floor).getCollisionShape(level,floor).isEmpty())firstFloorSupport++;
            }
            require(groundSupport+firstFloorSupport>0,"Actual native grade/first-floor planes have no solid support: "+lot.lotClass());
            if(lot.isRoad()){
                var pavement=new BlockPos(chunk.getPos().getMiddleBlockX(),grade,chunk.getPos().getMiddleBlockZ());
                require(!chunk.getBlockState(pavement).getCollisionShape(level,pavement).isEmpty()
                        &&chunk.getBlockState(pavement.above()).getCollisionShape(level,pavement.above()).isEmpty()
                        &&chunk.getBlockState(pavement.above(2)).getCollisionShape(level,pavement.above(2)).isEmpty()
                        &&chunk.getFluidState(pavement.above()).isEmpty(),"Actual native road surface/standing clearance is not at its saved shifted grade");
                roadChunks++;
            }
            require(metadata.streetLevel()==grade,"Native lot metadata returned an unshifted street level");
            CHECKS.add(Map.of("name","actual_native_chunk_"+cursor,"chunk",List.of(cx,cz),"ground_y",grade,"logical_native_y",lot.streetLevel(),"native_type",lot.lotClass(),"metadata_y",metadata.streetLevel(),"native_road",lot.isRoad(),"ground_support_blocks",groundSupport,"first_floor_support_blocks",firstFloorSupport,"metadata_api_ready",true));
            if(++cursor<9)return;
            require(roadChunks>0,"The physical proof must include actual native road-grade observations");
            CHECKS.add(Map.of("name","actual_native_road_surfaces_match_saved_grade","road_chunks",roadChunks));
            // Real block fingerprint is independent of mutable chunk serialization/timestamps.
            var digest=java.security.MessageDigest.getInstance("SHA-256");
            for(int z=selected.selectedZ()-8;z<=selected.selectedZ()+8;z++)for(int x=selected.selectedX()-8;x<=selected.selectedX()+8;x++)for(int y=grade-2;y<=grade+12;y++){
                digest.update((level.getBlockState(new BlockPos(x,y,z)).toString()+"\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));
            }
            physical=java.util.HexFormat.of().formatHex(digest.digest());
            if(REOPEN)require(original.get("physical_sha256").getAsString().equals(physical),"Actual city blocks changed across native save/new-server reopen");
            CHECKS.add(Map.of("name","actual_generated_city_blocks_persist","sha256",physical));
            event.getServer().saveEverything(false,true,true);net.neoforged.neoforge.common.IOUtilities.waitUntilIOWorkerComplete();finish(event.getServer(),null);
        }catch(Throwable error){finish(event.getServer(),error);}
    }
    private static void nativePolicyContracts(CityWorldChunkGenerator generator){
        var calls=new java.util.concurrent.atomic.AtomicInteger();
        var detached=new me.daddychurchill.CityWorld.worldgen.CitySites(991,64,63,(x,z)->{calls.incrementAndGet();return 71;},(x,z)->false,generator.resolvedSettings().cities(),false);
        detached.requireExternalPolicy();boolean unbound=false,overlap=false,changed=false;
        try{detached.siteAt(-4096,-8192);}catch(IllegalStateException expected){unbound=true;}
        var site=new me.daddychurchill.CityWorld.worldgen.CitySites.Site(-4096,-8192,32,71,1,0,1);
        try{detached.bindExternalSites(List.of(site,site));}catch(IllegalArgumentException expected){overlap=true;}
        require(unbound&&overlap&&calls.get()==0,"Missing/overlapping native policy must never sample or fall back to random native cities");
        CHECKS.add(Map.of("name","unbound_and_conflicting_native_policy_denied","random_height_calls",calls.get()));
        detached.bindExternalSites(List.of(site));detached.bindExternalSites(List.of(site));
        try{detached.bindExternalSites(List.of());}catch(IllegalStateException expected){changed=true;}
        require(changed&&site.equals(detached.siteAt(-4096,-8192))&&site.equals(detached.nearest(-4096,-8192,0))
                &&detached.touches(-4097,-8193,3)&&detached.siteAt(400_000,400_000)==null&&calls.get()==0,
                "Frozen native policy changed, negative spatial lookup failed, or a random city leaked outside the admitted cores");
        CHECKS.add(Map.of("name","frozen_native_policy_and_negative_coordinates","random_height_calls",calls.get()));
    }
    private static String source(){return System.getProperty("huntersgates.cityProviderNativeSource","local");}
    private static void finish(MinecraftServer server,Throwable error){
        if(finished)return;finished=true;
        try{
            var data=new java.util.LinkedHashMap<String,Object>();data.put("schema",1);data.put("status",error==null?"awaiting_native_stop":"failed");data.put("mode",REOPEN?"reopen":"fresh");data.put("source",source());
            data.put("native_version",net.neoforged.fml.ModList.get().getModContainerById("cityworld").orElseThrow().getModInfo().getVersion().toString());data.put("geometry",geometry);data.put("survey",survey);data.put("configuration",configuration);data.put("physical_sha256",physical);data.put("elapsed_ms",(System.nanoTime()-began)/1_000_000);data.put("checks",CHECKS);
            if(error!=null){data.put("error",error.toString());error.printStackTrace();}
            if(error==null)NativeStopEvidence.observe(server,()->{
                try{
                    net.neoforged.neoforge.common.IOUtilities.waitUntilIOWorkerComplete();
                    for(String owner:new String[]{WorldCitySavedData.NAME,CityProviderServer.CHECKPOINT,com.huntersandgates.country.CountrySavedData.NAME}){
                        var file=server.getWorldPath(LevelResource.ROOT).resolve("data/"+owner+".dat");
                        data.put(owner+"_sha256",java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file))));
                    }
                    data.put("native_stop_completed",true);data.put("elapsed_ms",(System.nanoTime()-began)/1_000_000);data.put("status","passed");
                }catch(Throwable failed){data.put("status","failed");data.put("error",failed.toString());}
                try{Files.writeString(FMLPaths.GAMEDIR.get().resolve(REOPEN?"city-civilization-reopen-result.json":"city-civilization-native-result.json"),new GsonBuilder().setPrettyPrinting().create().toJson(data));}
                catch(Exception failed){failed.printStackTrace();}
            });
            Files.writeString(FMLPaths.GAMEDIR.get().resolve(REOPEN?"city-civilization-reopen-result.json":"city-civilization-native-result.json"),new GsonBuilder().setPrettyPrinting().create().toJson(data));
        }catch(Exception writing){writing.printStackTrace();}finally{server.halt(false);}
    }
}
