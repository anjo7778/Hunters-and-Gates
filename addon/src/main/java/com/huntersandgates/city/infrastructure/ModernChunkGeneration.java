package com.huntersandgates.city.infrastructure;

import com.huntersandgates.transport.roads.RoadConstructionServer;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.chunk.ChunkAccess;

/** One canonical construction commit at the actual selected generator's outer FEATURES boundary. */
public final class ModernChunkGeneration {
    private ModernChunkGeneration(){}
    public static void complete(WorldGenLevel level,ChunkAccess chunk,StructureManager manager,Runnable original){
        if(!(level instanceof WorldGenRegion region)||!ModernWorldServer.enabled(region.getLevel())){original.run();return;}
        ModernGenerationQuarantine.requireUsable(region.getLevel());
        if(chunk.hasData(InfrastructureServer.GENERATION_PROOF))throw new IllegalStateException("A previously started modern FEATURES chunk cannot be regenerated");
        chunk.setData(InfrastructureServer.GENERATION_PROOF,"started");chunk.setUnsaved(true);
        ModernFeatureCoordinator.ReadScope scope=null;ModernFeatureLighting.Scope lightScope=null;
        try{
            scope=ModernFeatureCoordinator.beginNativeFeature(region.getLevel(),chunk.getPos());
            lightScope=ModernFeatureLighting.begin(region.getLevel(),chunk.getPos());
            original.run();
            RoadConstructionServer.generate(region,chunk);
            InfrastructureGeneration.generate(region,chunk);
            com.huntersandgates.transport.service.RailInfrastructureGeneration.generate(region,chunk);
            chunk.setData(InfrastructureServer.GENERATION_PROOF,"committed");chunk.setUnsaved(true);
        }catch(RuntimeException|Error failure){
            chunk.setData(InfrastructureServer.GENERATION_PROOF,"failed");chunk.setUnsaved(true);
            ModernGenerationQuarantine.failed(region.getLevel(),chunk.getPos(),failure);throw failure;
        }finally{try{ModernFeatureLighting.end(lightScope);}finally{ModernFeatureCoordinator.endNativeFeature(scope);}}
    }
}
