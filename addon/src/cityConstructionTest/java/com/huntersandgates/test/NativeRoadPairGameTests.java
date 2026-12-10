package com.huntersandgates.test;

import com.huntersandgates.transport.roads.RoadTerrainSampler;

import com.google.gson.JsonParser;
import com.huntersandgates.cityprovider.PairedTellusTerrain;
import com.mojang.serialization.JsonOps;
import com.yucareux.tellus.worldgen.EarthChunkGenerator;
import com.yucareux.tellus.worldgen.EarthProjection;
import me.daddychurchill.CityWorld.worldgen.TellusTerrainBridge;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Actual original native input through the ordinary road sampler; no terrain writes or chunk requests. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeRoadPairGameTests {
    @GameTest(template="formation_arena",timeoutTicks=200)
    public static void nativeRoadPairMatchesOriginalTellusBridgeAndCachesTheCoordinate(GameTestHelper h)throws java.io.IOException{
        var earth=originalTerrain(h);
        var height=LevelHeightAccessor.create(earth.getMinY(),earth.getGenDepth());var random=h.getLevel().getChunkSource().randomState();
        int x=(int)Math.floor(EarthProjection.longitudeToBlockX(earth.settings().spawnLongitude(),earth.settings().worldScale()));
        int z=(int)Math.floor(EarthProjection.latToBlockZ(earth.settings().spawnLatitude(),earth.settings().worldScale()));
        int chunks=h.getLevel().getChunkSource().getLoadedChunksCount();
        var sampler=RoadTerrainSampler.fromGenerationInputs(new PairedTellusTerrain(earth,height,random));var actual=sampler.sample(x,z);
        h.assertTrue(actual.oceanFloorHeight()==TellusTerrainBridge.baseHeight(earth,x,z,Heightmap.Types.OCEAN_FLOOR_WG,height,random)
                &&actual.surfaceHeight()==TellusTerrainBridge.baseHeight(earth,x,z,Heightmap.Types.WORLD_SURFACE_WG,height,random),"Actual road heights must match both original native column predicates");
        h.assertTrue(sampler.sample(x,z)==actual&&sampler.sampledCoordinates()==1&&sampler.nativeColumnCalls()==1&&sampler.baseHeightCalls()==0,"One paired column and the existing exact-coordinate cache");
        h.assertTrue(h.getLevel().getChunkSource().getLoadedChunksCount()==chunks,"Original road survey cannot generate or request chunks");h.succeed();
    }
    private static me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator originalCityWorld(GameTestHelper h)throws java.io.IOException{
        try(var input=h.getLevel().getServer().getResourceManager().getResource(ResourceLocation.fromNamespaceAndPath("huntersgates","worldgen/world_preset/modern_civilization.json")).orElseThrow().open()){
            var root=JsonParser.parseString(new String(input.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            var generator=root.getAsJsonObject("dimensions").getAsJsonObject("minecraft:overworld").getAsJsonObject("generator");
            return (me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator)ChunkGenerator.CODEC.parse(h.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE),generator).getOrThrow();
        }
    }
    private static EarthChunkGenerator originalTerrain(GameTestHelper h)throws java.io.IOException{
        return (EarthChunkGenerator)originalCityWorld(h).terrainDelegate().orElseThrow();
    }
    @GameTest(template="formation_arena",timeoutTicks=200)
    public static void nativeRoadPairsPreparedConcurrentlyMatchEveryOriginalSerialColumn(GameTestHelper h)throws java.io.IOException{
        var earth=originalTerrain(h);var height=LevelHeightAccessor.create(earth.getMinY(),earth.getGenDepth());
        var random=h.getLevel().getChunkSource().randomState();var source=new PairedTellusTerrain(earth,height,random);
        int x=(int)Math.floor(EarthProjection.longitudeToBlockX(earth.settings().spawnLongitude(),earth.settings().worldScale()));
        int z=(int)Math.floor(EarthProjection.latToBlockZ(earth.settings().spawnLatitude(),earth.settings().worldScale()));
        var coordinates=new java.util.ArrayList<com.huntersandgates.transport.RoadNetworkPlan.Point>();
        for(int index=0;index<6;index++)coordinates.add(new com.huntersandgates.transport.RoadNetworkPlan.Point(x+index*7,z+index*11));
        int loaded=h.getLevel().getChunkSource().getLoadedChunksCount();var sampler=RoadTerrainSampler.fromGenerationInputs(source);
        sampler.prefetch(coordinates);
        for(var point:coordinates){
            var actual=sampler.sample(point.x(),point.z());
            h.assertTrue(actual.oceanFloorHeight()==TellusTerrainBridge.baseHeight(earth,point.x(),point.z(),Heightmap.Types.OCEAN_FLOOR_WG,height,random)
                    &&actual.surfaceHeight()==TellusTerrainBridge.baseHeight(earth,point.x(),point.z(),Heightmap.Types.WORLD_SURFACE_WG,height,random),
                    "Every concurrent original column must match its two original serial bridge predicates");
        }
        h.assertTrue(sampler.sampledCoordinates()==6&&sampler.nativeColumnCalls()==6&&sampler.baseHeightCalls()==0,
                "The existing owner cache receives exactly the six original pairs without duplicate or fabricated heights");
        h.assertTrue(h.getLevel().getChunkSource().getLoadedChunksCount()==loaded,"Detached input preparation cannot request or generate chunks");
        h.succeed();
    }
    @GameTest(template="formation_arena",timeoutTicks=200)
    public static void nativeRoadPairSourceAlsoPreservesOriginalCitySurvey(GameTestHelper h)throws java.io.IOException{
        var earth=originalTerrain(h);var height=LevelHeightAccessor.create(earth.getMinY(),earth.getGenDepth());
        var random=h.getLevel().getChunkSource().randomState();var original=new PairedTellusTerrain(earth,height,random);
        int x=(int)Math.floor(EarthProjection.longitudeToBlockX(earth.settings().spawnLongitude(),earth.settings().worldScale()));
        int z=(int)Math.floor(EarthProjection.latToBlockZ(earth.settings().spawnLatitude(),earth.settings().worldScale()));
        var serialSource=new com.huntersandgates.worldgen.provider.CityPlanningIntegration.HeightSource(){
            public int firstFreeY(int px,int pz,Heightmap.Types type){return original.firstFreeY(px,pz,type);}
            public com.huntersandgates.worldgen.CityTerrainSurvey.Heights pair(int px,int pz){return original.pair(px,pz);}
            public int baseHeightCallsPerPair(){return 0;}public int nativeColumnCallsPerPair(){return 1;}
        };
        var countries=com.huntersandgates.country.CountryModel.generate(9,new com.huntersandgates.country.CountryConfig(1,1024,0,x,z));
        int loaded=h.getLevel().getChunkSource().getLoadedChunksCount();
        var serial=com.huntersandgates.worldgen.CityTerrainSampler.fromGenerationInputs(serialSource);
        var parallel=com.huntersandgates.worldgen.CityTerrainSampler.fromGenerationInputs(original);
        var before=com.huntersandgates.worldgen.CityTerrainSurvey.survey(9,countries,serial);
        var after=com.huntersandgates.worldgen.CityTerrainSurvey.survey(9,countries,parallel);
        h.assertTrue(before.fingerprint().equals(after.fingerprint())&&before.decisions().equals(after.decisions()),"Actual original native paired columns must preserve every serial city decision and sample");
        var a=serial.diagnostics();var b=parallel.diagnostics();
        h.assertTrue(a.sampledCoordinates()==b.sampledCoordinates()&&a.sampleRequests()==b.sampleRequests()
                &&a.nativeColumnCalls()==b.nativeColumnCalls()&&b.nativeColumnCalls()==b.sampledCoordinates()&&b.baseHeightCalls()==0,
                "Native preparation must query the same finite coordinates once without speculative fallback or duplicate native reads");
        h.assertTrue(h.getLevel().getChunkSource().getLoadedChunksCount()==loaded,"Original detached city input preparation cannot request or generate chunks");
        String mode=EarthProjection.projectionModeId(),requested=System.getProperty("tellus.projection.mode",mode);
        h.assertTrue(mode.equals(requested),"The actual pinned native projection must match the selected input profile");
        var report=new java.util.LinkedHashMap<String,Object>();
        report.put("schema",1);report.put("scope","native_input_comparison_only");
        report.put("source",System.getProperty("huntersgates.roadHandlingSource","local"));
        report.put("projection",mode);report.put("requested_projection",requested);report.put("world_scale",earth.settings().worldScale());
        report.put("native_tellus",net.neoforged.fml.ModList.get().getModContainerById("tellus").orElseThrow().getModInfo().getVersion().toString());
        report.put("native_cityworld",net.neoforged.fml.ModList.get().getModContainerById("cityworld").orElseThrow().getModInfo().getVersion().toString());
        report.put("serial_survey",before.fingerprint());report.put("prepared_survey",after.fingerprint());
        report.put("serial_requests",a.sampleRequests());report.put("prepared_requests",b.sampleRequests());
        report.put("serial_coordinates",a.sampledCoordinates());report.put("prepared_coordinates",b.sampledCoordinates());
        report.put("serial_columns",a.nativeColumnCalls());report.put("prepared_columns",b.nativeColumnCalls());
        report.put("serial_base_calls",a.baseHeightCalls());report.put("prepared_base_calls",b.baseHeightCalls());
        report.put("loaded_before",loaded);report.put("loaded_after",h.getLevel().getChunkSource().getLoadedChunksCount());
        var path=net.neoforged.fml.loading.FMLPaths.GAMEDIR.get().resolve("native-terrain-input-result.json");
        h.assertTrue(!java.nio.file.Files.exists(path),"The native input observation must not replace an earlier report");
        java.nio.file.Files.writeString(path,new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(report));
        h.succeed();
    }

    @GameTest(template="formation_arena",timeoutTicks=200)
    public static void nativeRoadPairPreservesActualConstructionWrapperSurvey(GameTestHelper h)throws java.io.IOException{
        var wrapper=originalCityWorld(h);var earth=(EarthChunkGenerator)wrapper.terrainDelegate().orElseThrow();
        var height=LevelHeightAccessor.create(earth.getMinY(),earth.getGenDepth());
        var random=h.getLevel().getChunkSource().randomState();
        int x=(int)Math.floor(EarthProjection.longitudeToBlockX(earth.settings().spawnLongitude(),earth.settings().worldScale()));
        int z=(int)Math.floor(EarthProjection.latToBlockZ(earth.settings().spawnLatitude(),earth.settings().worldScale()));
        var calls=new java.util.concurrent.atomic.AtomicInteger();
        com.huntersandgates.worldgen.provider.CityPlanningIntegration.HeightSource original=(px,pz,type)->{
            calls.incrementAndGet();return wrapper.getBaseHeight(px,pz,type,height,random);
        };
        var countries=com.huntersandgates.country.CountryModel.generate(9,new com.huntersandgates.country.CountryConfig(1,1024,0,x,z));
        int loaded=h.getLevel().getChunkSource().getLoadedChunksCount();
        var serial=com.huntersandgates.worldgen.CityTerrainSampler.fromGenerationInputs(original);
        var paired=com.huntersandgates.worldgen.CityTerrainSampler.fromGenerationInputs(new PairedTellusTerrain(earth,height,random));
        var before=com.huntersandgates.worldgen.CityTerrainSurvey.survey(9,countries,serial);
        var after=com.huntersandgates.worldgen.CityTerrainSurvey.survey(9,countries,paired);
        h.assertTrue(wrapper.externalCities(),"The actual decoded wrapper must use its original external-cities codec");
        h.assertTrue(before.fingerprint().equals(after.fingerprint())&&before.decisions().equals(after.decisions()),
                "Every original wrapper height, sample and adaptive decision must survive native column pairing");
        var a=serial.diagnostics();var b=paired.diagnostics();
        h.assertTrue(a.sampleRequests()==b.sampleRequests()&&a.sampledCoordinates()==b.sampledCoordinates()
                &&calls.get()==2*a.sampledCoordinates()&&a.baseHeightCalls()==calls.get()
                &&b.nativeColumnCalls()==b.sampledCoordinates()&&b.baseHeightCalls()==0,
                "Each original wrapper predicate is actually read; paired columns keep the identical finite coordinate set");
        h.assertTrue(h.getLevel().getChunkSource().getLoadedChunksCount()==loaded,"The consumer comparison cannot request or generate chunks");
        var report=new java.util.LinkedHashMap<String,Object>();
        report.put("schema",1);report.put("scope","actual_construction_wrapper_input_comparison_only");
        report.put("source",System.getProperty("huntersgates.roadHandlingSource","local"));
        report.put("projection",EarthProjection.projectionModeId());report.put("original_survey",before.fingerprint());report.put("paired_survey",after.fingerprint());
        report.put("original_requests",a.sampleRequests());report.put("paired_requests",b.sampleRequests());
        report.put("original_coordinates",a.sampledCoordinates());report.put("paired_coordinates",b.sampledCoordinates());
        report.put("original_wrapper_calls",calls.get());report.put("paired_columns",b.nativeColumnCalls());report.put("paired_base_calls",b.baseHeightCalls());
        report.put("loaded_before",loaded);report.put("loaded_after",h.getLevel().getChunkSource().getLoadedChunksCount());
        var path=net.neoforged.fml.loading.FMLPaths.GAMEDIR.get().resolve("native-terrain-wrapper-result.json");
        h.assertTrue(!java.nio.file.Files.exists(path),"Consumer evidence cannot replace an earlier report");
        java.nio.file.Files.writeString(path,new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(report));h.succeed();
    }

}
