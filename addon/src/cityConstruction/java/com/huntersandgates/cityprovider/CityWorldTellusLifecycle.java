package com.huntersandgates.cityprovider;

import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.transport.roads.RoadConstructionServer;
import com.huntersandgates.transport.service.RailInfrastructureServer;
import com.huntersandgates.worldgen.WorldCityServer;
import com.huntersandgates.worldgen.provider.CityProviderServer;
import com.yucareux.tellus.worldgen.EarthChunkGenerator;
import me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.neoforged.fml.ModList;

/** Native owner forwarding only; no terrain tasks, queue, clock or block writer is introduced. */
public final class CityWorldTellusLifecycle {
    public static final String POLICY="tellus_native_deferred_guard_v1";
    private CityWorldTellusLifecycle(){}
    private static boolean pinned(){
        return ModList.get().getModContainerById("tellus").map(m->m.getModInfo().getVersion().toString().equals("0.8.4")).orElse(false)
            &&ModList.get().getModContainerById("cityworld").map(m->m.getModInfo().getVersion().toString().equals("7.3.1+hg.civilization.2")).orElse(false);
    }
    private static CityWorldChunkGenerator admitted(ServerLevel level,ChunkGenerator original){
        if(!pinned()||!(original instanceof CityWorldChunkGenerator city)||!city.externalConstruction()
                ||!WorldCityServer.usesNativeProvider(level)||!ModernWorldServer.enabled(level)
                ||CityProviderServer.bindingFor(level).isEmpty())return null;
        return city;
    }
    public static ChunkGenerator nativeOwner(ServerLevel level,ChunkGenerator original){
        var city=admitted(level,original);
        if(city==null)return original;
        var terrain=city.terrainDelegate().orElse(null);
        return terrain instanceof EarthChunkGenerator?terrain:original;
    }
    public static boolean protectedChunk(WorldGenLevel world,EarthChunkGenerator terrain,ChunkPos chunk){
        ServerLevel level=world instanceof ServerLevel s?s:world instanceof WorldGenRegion region?region.getLevel():null;
        if(level==null)return false;
        var city=admitted(level,level.getChunkSource().getGenerator());
        if(city==null||city.terrainDelegate().orElse(null)!=terrain)return false;
        var roads=RoadConstructionServer.planFor(level);
        var facilities=InfrastructureServer.planFor(level);
        var rail=RailInfrastructureServer.planFor(level);
        if(roads.isEmpty()||facilities.isEmpty()||rail.isEmpty())return true;
        return city.getContext(level).citySites.influencing(chunk.x,chunk.z)!=null
            ||roads.orElseThrow().reservesChunk(chunk.x,chunk.z)
            ||facilities.orElseThrow().reservesChunk(chunk.x,chunk.z)
            ||rail.orElseThrow().reservesChunk(chunk.x,chunk.z);
    }
}
