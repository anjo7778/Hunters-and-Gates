package com.huntersandgates.cityprovider;

import com.huntersandgates.worldgen.provider.CityGenerationProvider;
import com.huntersandgates.worldgen.provider.CityGenerationProviders;
import com.mojang.serialization.JsonOps;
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
    public CityWorldProvider(){CityGenerationProviders.register(this);}
    @Override public ResourceLocation id(){return ResourceLocation.fromNamespaceAndPath("huntersgates","cityworld");}
    @Override public String version(){return "7.3.1/adapter-1";}
    @Override public boolean supports(ServerLevel level){return level.getChunkSource().getGenerator() instanceof CityWorldChunkGenerator;}
    @Override public String configurationHash(ServerLevel level){
        if(!supports(level))throw new IllegalArgumentException("Not a CityWorld level");
        var generator=(CityWorldChunkGenerator)level.getChunkSource().getGenerator();
        var ops=level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        String encoded=ChunkGenerator.CODEC.encodeStart(ops,generator).getOrThrow().toString();
        String resolved=CityWorldSettingsData.CODEC.encodeStart(JsonOps.INSTANCE,generator.resolvedSettings()).getOrThrow().toString();
        try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest((encoded+"\n"+resolved).getBytes(StandardCharsets.UTF_8)));}
        catch(java.security.NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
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
