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
    private static EarthChunkGenerator originalTerrain(GameTestHelper h)throws java.io.IOException{
        EarthChunkGenerator earth;
        try(var input=h.getLevel().getServer().getResourceManager().getResource(ResourceLocation.fromNamespaceAndPath("huntersgates","worldgen/world_preset/modern_civilization.json")).orElseThrow().open()){
            var root=JsonParser.parseString(new String(input.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            var generator=root.getAsJsonObject("dimensions").getAsJsonObject("minecraft:overworld").getAsJsonObject("generator").getAsJsonObject("terrain_delegate");
            earth=(EarthChunkGenerator)ChunkGenerator.CODEC.parse(h.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE),generator).getOrThrow();
        }
        return earth;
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
}
