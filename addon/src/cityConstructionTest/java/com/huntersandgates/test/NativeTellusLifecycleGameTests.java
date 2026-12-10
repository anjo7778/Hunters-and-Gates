package com.huntersandgates.test;

import com.google.gson.JsonParser;
import com.huntersandgates.cityprovider.CityWorldTellusLifecycle;
import com.huntersandgates.cityprovider.mixin.TellusRefinementStampAccess;
import com.mojang.serialization.JsonOps;
import com.yucareux.tellus.worldgen.EarthChunkGenerator;
import me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Bootstrap/scope checks only. Actual deferred terrain and protected bytes need separate native proof. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeTellusLifecycleGameTests {
    private NativeTellusLifecycleGameTests(){}
    private static ChunkGenerator decode(GameTestHelper h,boolean wrapper){
        try(var in=h.getLevel().getServer().getResourceManager().getResource(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("huntersgates","worldgen/world_preset/modern_civilization.json")).orElseThrow(()->new IllegalStateException("Missing actual native preset")).open()) {
            var root=JsonParser.parseString(new String(in.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            var generator=root.getAsJsonObject("dimensions").getAsJsonObject("minecraft:overworld").getAsJsonObject("generator");
            return ChunkGenerator.CODEC.parse(h.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE),wrapper?generator:generator.getAsJsonObject("terrain_delegate")).getOrThrow();
        }catch(java.io.IOException failure){throw new IllegalStateException(failure);}
    }
    @GameTest(template="formation_arena",timeoutTicks=100)
    public static void nativeTellusOwnerRejectsUnboundWrapper(GameTestHelper h){
        var generator=decode(h,true);h.assertTrue(generator instanceof CityWorldChunkGenerator,"Use the real decoded native wrapper");
        int loaded=h.getLevel().getChunkSource().getLoadedChunksCount();
        h.assertTrue(CityWorldTellusLifecycle.nativeOwner(h.getLevel(),generator)==generator,"An unbound/foreign world cannot acquire terrain callback ownership");
        h.assertTrue(h.getLevel().getChunkSource().getLoadedChunksCount()==loaded,"Rejected owner lookup cannot generate chunks");h.succeed();
    }
    @GameTest(template="formation_arena",timeoutTicks=100)
    public static void nativeTellusDirectOwnerStaysOriginal(GameTestHelper h){
        var generator=decode(h,false);h.assertTrue(generator instanceof EarthChunkGenerator,"Use the original actual Tellus generator");
        h.assertTrue(CityWorldTellusLifecycle.nativeOwner(h.getLevel(),generator)==generator,"Ordinary native ownership remains unchanged");
        h.assertTrue(!CityWorldTellusLifecycle.protectedChunk(h.getLevel(),(EarthChunkGenerator)generator,new net.minecraft.world.level.ChunkPos(h.getLevel().getSharedSpawnPos())),"HG cannot claim another world's native chunk");h.succeed();
    }
    @GameTest(template="formation_arena",timeoutTicks=100)
    public static void pinnedNativeRefinementTokenMixinLinks(GameTestHelper h){
        try{
            var type=Class.forName("com.yucareux.tellus.worldgen.EarthChunkGenerator$PreparedTerrainRefinement",false,EarthChunkGenerator.class.getClassLoader());
            h.assertTrue(TellusRefinementStampAccess.class.isAssignableFrom(type),"The actual pinned private native token must link its required typed invoker");h.succeed();
        }catch(ClassNotFoundException failure){throw new IllegalStateException(failure);}
    }
    @GameTest(template="formation_arena",timeoutTicks=100)
    public static void recordedGeographicProjectionMatchesTheActualPinnedNativeMode(GameTestHelper h){
        String mode=com.yucareux.tellus.worldgen.EarthProjection.projectionModeId();
        for(double scale:new double[]{1,30,1000}){
            var projection=new com.huntersandgates.country.CountryGeography.Projection(mode,scale);
            for(double latitude:new double[]{-80,-35,0,35,80}){
                double expected=com.yucareux.tellus.worldgen.EarthProjection.latToBlockZ(latitude,scale);
                h.assertTrue(Math.abs(projection.z(latitude)-expected)<1e-8,"Offline saved geometry must use the original native latitude projection");
                h.assertTrue(Math.abs(projection.latitude(expected)-com.yucareux.tellus.worldgen.EarthProjection.blockZToLat(expected,scale))<1e-9,"Actual original inverse latitude projection");
            }
            for(double longitude:new double[]{-179,-1,0,139,179})h.assertTrue(Math.abs(projection.x(longitude)-com.yucareux.tellus.worldgen.EarthProjection.longitudeToBlockX(longitude,scale))<1e-8,"Actual original longitude projection");
        }
        h.succeed();
    }
    @GameTest(template="formation_arena",timeoutTicks=200)
    public static void geographicTerrainPairMatchesOriginalNativeColumns(GameTestHelper h){
        var terrain=(EarthChunkGenerator)decode(h,false);
        var height=net.minecraft.world.level.LevelHeightAccessor.create(terrain.getMinY(),terrain.getGenDepth());
        var random=h.getLevel().getChunkSource().randomState();
        var paired=new com.huntersandgates.cityprovider.PairedTellusTerrain(terrain,height,random);
        int x=(int)Math.floor(com.yucareux.tellus.worldgen.EarthProjection.longitudeToBlockX(terrain.settings().spawnLongitude(),terrain.settings().worldScale()));
        int z=(int)Math.floor(com.yucareux.tellus.worldgen.EarthProjection.latToBlockZ(terrain.settings().spawnLatitude(),terrain.settings().worldScale()));
        int loaded=h.getLevel().getChunkSource().getLoadedChunksCount();
        for(int offset:new int[]{0,31}){
            var actual=paired.pair(x+offset,z);
            int floor=me.daddychurchill.CityWorld.worldgen.TellusTerrainBridge.baseHeight(terrain,x+offset,z,net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG,height,random);
            int surface=me.daddychurchill.CityWorld.worldgen.TellusTerrainBridge.baseHeight(terrain,x+offset,z,net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG,height,random);
            h.assertTrue(actual.oceanFloorHeight()==floor&&actual.surfaceHeight()==surface,"Paired actual terrain must equal both original CityWorld native column predicates");
            h.assertTrue(paired.firstFreeY(x+offset,z,net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG)==surface,"Individual queries must also retain original terrain semantics");
        }
        h.assertTrue(paired.baseHeightCallsPerPair()==0&&paired.nativeColumnCallsPerPair()==1,"Exactly one original column per detached pair, no native placeholder height query");
        h.assertTrue(h.getLevel().getChunkSource().getLoadedChunksCount()==loaded,"Detached terrain sampling cannot load chunks");
        h.succeed();
    }
    @GameTest(template="formation_arena",timeoutTicks=100)
    public static void geographicTerrainPolicyFitsOriginalSavedOwnerWithoutChangingLegacy(GameTestHelper h){
        String legacy=com.huntersandgates.cityprovider.CountryAlignedCityWorld.policyIdentity(true,false);
        String geographic=com.huntersandgates.cityprovider.CountryAlignedCityWorld.policyIdentity(true,true);
        h.assertTrue(legacy.equals("huntersgates:country-aligned-cityworld/v2/native-7.3.1+hg.civilization.2/infrastructure/"+
                com.huntersandgates.transport.roads.RoadSurfacePalette.ROADS_POLICY+"/generation_region_biomes_v1/"+CityWorldTellusLifecycle.POLICY),"Existing construction checkpoint identity must remain byte-for-byte unchanged");
        h.assertTrue(geographic.matches("huntersgates:geographic-cityworld/v1/[0-9a-f]{64}")&&geographic.length()<=240,"Complete geographic policy must fit the unchanged saved-owner admission bound");
        h.assertTrue(!geographic.equals(legacy)&&geographic.equals(com.huntersandgates.cityprovider.CountryAlignedCityWorld.policyIdentity(true,true)),"Geographic policy remains distinct and deterministic");
        h.succeed();
    }
}
