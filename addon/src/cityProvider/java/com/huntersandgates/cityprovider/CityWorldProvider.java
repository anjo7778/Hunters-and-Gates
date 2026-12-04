package com.huntersandgates.cityprovider;

import com.huntersandgates.worldgen.provider.CityGenerationProvider;
import com.huntersandgates.worldgen.provider.CityGenerationProviders;
import com.mojang.serialization.JsonOps;
import com.google.gson.JsonObject;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Predicate;
import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.api.CityWorldAPI;
import me.daddychurchill.CityWorld.api.LotInfo;
import me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator;
import me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.neoforged.fml.common.Mod;

/** Interoperability via the pinned public native API; no copied generator or competing ownership. */
@Mod("huntersgates_city_provider")
public final class CityWorldProvider implements CityGenerationProvider {
    public CityWorldProvider(){CityGenerationProviders.register(this);}
    @Override public ResourceLocation id(){return ResourceLocation.fromNamespaceAndPath("huntersgates","cityworld");}
    @Override public String version(){return net.neoforged.fml.ModList.get().getModContainerById("cityworld").orElseThrow().getModInfo().getVersion()+"/adapter-2-roads-2.0.0";}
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

        if(earthSettings(encodedTree).isPresent())encoded+="\nTellus projection="+TellusOrigin.projectionMode();
        String resolved=CityWorldSettingsData.CODEC.encodeStart(JsonOps.INSTANCE,generator.resolvedSettings()).getOrThrow().toString();
        try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest((encoded+"\n"+resolved).getBytes(StandardCharsets.UTF_8)));}
        catch(java.security.NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
    }
    @Override public Predicate<BlockState> streetSurfaceMaterials(ServerLevel level){
        if(!supports(level))return state->false;
        var generator=(CityWorldChunkGenerator)level.getChunkSource().getGenerator();
        var ops=level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        var encoded=ChunkGenerator.CODEC.encodeStart(ops,generator).getOrThrow().getAsJsonObject();
        var style=encoded.has("style")?Optional.of(encoded.get("style").getAsString()):Optional.<String>empty();
        // This binding fingerprints the modern street tags. Other styles keep
        // the SPI's conservative material policy until their palettes are bound.
        if(CityWorldGenerator.parseStyle(style)!=CityWorldGenerator.WorldStyle.MODERN)
            return CityGenerationProvider.super.streetSurfaceMaterials(level);
        Set<Block> surface=palette("palette/modern/street/surface");
        if(surface.isEmpty())return CityGenerationProvider.super.streetSurfaceMaterials(level);
        Set<Block> lines=palette("palette/modern/street/lines");
        if(lines.isEmpty()&&palette("palette/street/lines").isEmpty()){
            // Pinned RoadLot uses MaterialProvider road entry 1 (QUARTZ_BLOCK)
            // when both native lines tags are empty. This is original generated
            // marking material, never permission to accept arbitrary quartz.
            lines.add(Blocks.QUARTZ_BLOCK);
        }
        // Unscoped palette overrides are not in this adapter's saved identity,
        // so they cannot widen the accepted materials. The actual sidewalk
        // palette always wins exclusions, including overlapping tag members.
        Set<Block> sidewalk=palette("palette/modern/street/sidewalk");
        if(sidewalk.isEmpty())sidewalk=palette("palette/street/sidewalk");
        if(sidewalk.isEmpty())sidewalk.add(Blocks.STONE_SLAB);
        surface.addAll(lines);surface.removeAll(sidewalk);
        Set<Block> accepted=Set.copyOf(surface);
        return state->state!=null&&accepted.contains(state.getBlock());
    }
    private static Set<Block> palette(String path){
        var key=net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BLOCK,
                ResourceLocation.fromNamespaceAndPath("cityworld",path));
        Set<Block> blocks=new HashSet<>();
        for(var holder:net.minecraft.core.registries.BuiltInRegistries.BLOCK.getTagOrEmpty(key))blocks.add(holder.value());
        return blocks;
    }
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
        if(!generator.get("type").getAsString().equals("cityworld:hg_terrain"))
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
        return new Lot(identity,district,c,nativeLot.lotClass(),nativeLot.interior()==null?"":nativeLot.interior(),nativeLot.streetLevel(),nativeLot.isRoad(),nativeLot.subway(),Optional.ofNullable(nativeLot.schematicName()));
    }
}
