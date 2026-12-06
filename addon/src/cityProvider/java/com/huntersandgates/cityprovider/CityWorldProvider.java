package com.huntersandgates.cityprovider;

import com.huntersandgates.worldgen.provider.CityGenerationProvider;
import com.huntersandgates.worldgen.provider.CityGenerationProviders;
import com.mojang.serialization.JsonOps;
import com.google.gson.JsonObject;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import me.daddychurchill.CityWorld.api.CityWorldAPI;
import me.daddychurchill.CityWorld.api.LotInfo;
import me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator;
import me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.neoforged.fml.common.Mod;

/** Interoperability via the pinned public native API; no copied generator or competing ownership. */
@Mod("huntersgates_city_provider")
public final class CityWorldProvider implements CityGenerationProvider {
    public interface PlanningAdapter {
        Optional<com.huntersandgates.worldgen.provider.CityPlanningIntegration> forWorld(ServerLevel level);
    }
    public interface CreationAdapter{Optional<CityGenerationProvider.CreationSelection> forGenerator(ChunkGenerator generator);}
    private static volatile CreationAdapter creationAdapter;
    public static synchronized void installCreationAdapter(CreationAdapter adapter){
        if(adapter==null||creationAdapter!=null)throw new IllegalStateException("Native city creation adapter cannot be replaced");
        creationAdapter=adapter;
    }
    @Override public Optional<CityGenerationProvider.CreationSelection> creation(ChunkGenerator generator){
        var adapter=creationAdapter;return adapter==null?Optional.empty():adapter.forGenerator(generator);
    }
    private static volatile PlanningAdapter planningAdapter;
    public static synchronized void installPlanningAdapter(PlanningAdapter adapter){
        if(adapter==null || planningAdapter!=null)throw new IllegalStateException("Native city planning adapter cannot be replaced");
        planningAdapter=adapter;
    }
    @Override public Optional<com.huntersandgates.worldgen.provider.CityPlanningIntegration> planning(ServerLevel level){
        var adapter=planningAdapter;return adapter==null?Optional.empty():adapter.forWorld(level);
    }
    public CityWorldProvider(){CityGenerationProviders.register(this);}
    @Override public ResourceLocation id(){return ResourceLocation.fromNamespaceAndPath("huntersgates","cityworld");}
    @Override public String version(){return net.neoforged.fml.ModList.get().getModContainerById("cityworld").orElseThrow().getModInfo().getVersion()+(architectureEnabled()?"/adapter-6-architecture-3-roads-2.0.0":"/adapter-2-roads-2.0.0");}
    @Override public boolean supports(ServerLevel level){return level.getChunkSource().getGenerator() instanceof CityWorldChunkGenerator;}
    @Override public String configurationHash(ServerLevel level){
        if(!supports(level))throw new IllegalArgumentException("Not a CityWorld level");
        var generator=(CityWorldChunkGenerator)level.getChunkSource().getGenerator();
        var ops=level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        var encodedTree=ChunkGenerator.CODEC.encodeStart(ops,generator).getOrThrow().getAsJsonObject();
        String encoded=encodedTree.toString();
        // These native palettes change actual generated blocks and must participate in saved-world identity.
        for(String part:java.util.List.of("surface","lines","sidewalk")){
            var key=net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BLOCK,
                    ResourceLocation.fromNamespaceAndPath("cityworld","palette/modern/street/"+part));
            var ids=new java.util.ArrayList<String>();
            for(var holder:net.minecraft.core.registries.BuiltInRegistries.BLOCK.getTagOrEmpty(key))
                ids.add(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(holder.value()).toString());
            java.util.Collections.sort(ids);encoded+="\nStreet "+part+"="+ids;
        }
        encoded+="\nRoads=2.0.0; surface="+com.huntersandgates.transport.roads.RoadSurfacePalette.ROADS_POLICY;

        if(architectureEnabled()){
            encoded+="\nArchitecture="+CityArchitectureIdentity.capture(level);
            // Admission changes native RNG consumption and subsequent choices in the same map.
            // Existing saves must retain their recorded runtime rather than silently adopt this rule.
            encoded+="\nMarket frontage="+CityMarketFrontagePolicy.POLICY;
        }
        var facilities=CityWorldFacilityReservations.fingerprint(level);
        if(facilities.isPresent())encoded+="\nNative facility sites="+facilities.orElseThrow();
        if(earthSettings(encodedTree).isPresent())encoded+="\nTellus projection="+TellusOrigin.projectionMode();
        if(planning(level).isPresent()){
            var geometry=com.huntersandgates.worldgen.WorldCityServer.planFor(level).orElseThrow(()->new IllegalStateException("Native city policy was not installed"));
            var terrain=com.huntersandgates.worldgen.WorldCityServer.terrainFor(level).orElseThrow();
            encoded+="\nHG city policy="+planning(level).orElseThrow().policy()+"\nGeometry="+geometry.fingerprint()+"\nTerrain="+terrain.fingerprint();
        }
        String resolved=CityWorldSettingsData.CODEC.encodeStart(JsonOps.INSTANCE,generator.resolvedSettings()).getOrThrow().toString();
        try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest((encoded+"\n"+resolved).getBytes(StandardCharsets.UTF_8)));}
        catch(java.security.NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
    }
    private static boolean architectureEnabled(){return net.neoforged.fml.ModList.get().isLoaded("huntersgates_city_architecture");}
    @Override public Optional<Origin> countryOrigin(ServerLevel level){
        if(!supports(level))return Optional.empty();
        var ops=level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        var encoded=ChunkGenerator.CODEC.encodeStart(ops,level.getChunkSource().getGenerator()).getOrThrow().getAsJsonObject();
        return earthSettings(encoded).map(TellusOrigin::project);
    }
    private static Optional<JsonObject> earthSettings(JsonObject generator){
        if(!generator.has("terrain_delegate"))return Optional.empty();
        var delegate=generator.getAsJsonObject("terrain_delegate");
        if(!delegate.has("type")||!delegate.get("type").getAsString().equals("tellus:earth"))return Optional.empty();
        if(!java.util.Set.of("cityworld:hg_terrain","cityworld:hg_civilization").contains(generator.get("type").getAsString()))
            throw new IllegalArgumentException("Tellus city terrain requires the reviewed explicit terrain codec; no vanilla fallback is accepted");
        return Optional.of(delegate.getAsJsonObject("settings"));
    }
    /** Optional native types load only for an actual decoded Tellus terrain delegate. */
    private static final class TellusOrigin {
        private static String projectionMode(){return com.yucareux.tellus.worldgen.EarthProjection.projectionModeId();}
        private static Origin project(JsonObject settings){
            double scale=settings.get("world_scale").getAsDouble(),lat=settings.get("spawn_latitude").getAsDouble(),lon=settings.get("spawn_longitude").getAsDouble();
            if(!Double.isFinite(scale)||scale<=0||!Double.isFinite(lat)||!Double.isFinite(lon))
                throw new IllegalArgumentException("Invalid native Tellus geographic origin");
            // Identical public projection and floor operation used by the original native constructor.
            int x=net.minecraft.util.Mth.floor(lon*com.yucareux.tellus.worldgen.EarthProjection.blocksPerDegree(scale));
            int z=net.minecraft.util.Mth.floor(com.yucareux.tellus.worldgen.EarthProjection.latToBlockZ(lat,scale));
            return new Origin(x,z);
        }
    }
    @Override public FacilityAdmission reserveFacility(ServerLevel level,com.huntersandgates.worldgen.provider.CityFacilityReservation reservation){
        return CityWorldFacilityReservations.reserve(level,reservation);
    }
    @Override public Optional<Lot> peekLot(ServerLevel level,ChunkPos chunk){
        if(!supports(level))return Optional.empty();
        return CityWorldAPI.lotAtIfPlanned(level,chunk.getMiddleBlockPosition(64)).map(lot->snapshot(level,lot));
    }
    @Override public CompletableFuture<Optional<Lot>> planLot(ServerLevel level,ChunkPos chunk){
        if(!supports(level))return CompletableFuture.completedFuture(Optional.empty());
        return CityWorldAPI.lotAtAsync(level,chunk.getMiddleBlockPosition(64)).thenApply(lot->lot.map(value->snapshot(level,value)));
    }
    private Lot snapshot(ServerLevel level,LotInfo nativeLot){
        var c=nativeLot.chunk();String identity=id()+"/"+level.dimension().location()+"/"+level.getSeed()+"/lot/"+c.x+"/"+c.z;
        // District identity follows the native ten-chunk platmap, including negative coordinates.
        String district=id()+"/"+level.dimension().location()+"/"+level.getSeed()+"/district/"+Math.floorDiv(c.x,10)+"/"+Math.floorDiv(c.z,10);
        return new Lot(identity,district,c,nativeLot.lotClass(),nativeLot.interior()==null?"":nativeLot.interior(),planning(level).map(adapter->adapter.streetLevel(level,c,nativeLot.streetLevel())).orElse(nativeLot.streetLevel()),nativeLot.isRoad(),nativeLot.subway(),Optional.ofNullable(nativeLot.schematicName()));
    }
}
