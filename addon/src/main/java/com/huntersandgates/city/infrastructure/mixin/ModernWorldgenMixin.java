package com.huntersandgates.city.infrastructure.mixin;

import com.huntersandgates.city.infrastructure.InfrastructureGeneration;
import com.huntersandgates.city.infrastructure.InfrastructureServer;
import com.huntersandgates.city.infrastructure.ModernWorldServer;
import com.huntersandgates.city.infrastructure.ModernGenerationQuarantine;
import com.huntersandgates.city.infrastructure.ModernFeatureCoordinator;
import com.huntersandgates.city.infrastructure.ModernFeatureLighting;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.huntersandgates.transport.roads.RoadConstructionServer;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** All original first-party construction commits after ordinary FEATURES, to this chunk only. */
@Mixin(ChunkGenerator.class)
public abstract class ModernWorldgenMixin {
    @WrapMethod(method="applyBiomeDecoration")
    private void huntersgates$completeModernChunk(WorldGenLevel level,ChunkAccess chunk,StructureManager manager,Operation<Void> original){
        if(!(level instanceof WorldGenRegion region)||!ModernWorldServer.enabled(region.getLevel())){original.call(level,chunk,manager);return;}
        ModernGenerationQuarantine.requireUsable(region.getLevel());
        if(chunk.hasData(InfrastructureServer.GENERATION_PROOF))throw new IllegalStateException("A previously started modern FEATURES chunk cannot be regenerated");
        chunk.setData(InfrastructureServer.GENERATION_PROOF,"started");chunk.setUnsaved(true);
        ModernFeatureCoordinator.ReadScope scope=null;ModernFeatureLighting.Scope lightScope=null;
        try{
            scope=ModernFeatureCoordinator.beginNativeFeature(region.getLevel(),chunk.getPos());
            lightScope=ModernFeatureLighting.begin(region.getLevel(),chunk.getPos());
            original.call(level,chunk,manager);
            RoadConstructionServer.generate(region,chunk);
            InfrastructureGeneration.generate(region,chunk);
            if(!com.huntersandgates.release.Alpha1Profile.reducedRuntime())
                com.huntersandgates.transport.service.RailInfrastructureGeneration.generate(region,chunk);
            chunk.setData(InfrastructureServer.GENERATION_PROOF,"committed");chunk.setUnsaved(true);
        }catch(RuntimeException|Error failure){
            chunk.setData(InfrastructureServer.GENERATION_PROOF,"failed");chunk.setUnsaved(true);
            ModernGenerationQuarantine.failed(region.getLevel(),chunk.getPos(),failure);throw failure;
        }finally{try{ModernFeatureLighting.end(lightScope);}finally{ModernFeatureCoordinator.endNativeFeature(scope);}}
    }
    @WrapOperation(method="tryGenerateStructure",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/levelgen/structure/StructureStart;isValid()Z"),require=1,allow=1)
    private boolean huntersgates$reserveModernSites(StructureStart start,Operation<Boolean> original,@Local(argsOnly=true) StructureManager manager){
        if(!original.call(start))return false;
        var accessor=((StructureManagerAccessor)(Object)manager).huntersgates$level();
        ServerLevel level=accessor instanceof ServerLevel server?server:accessor instanceof WorldGenRegion region?region.getLevel():null;
        if(level==null||!ModernWorldServer.enabled(level))return true;
        var infrastructure=InfrastructureServer.planFor(level).orElse(null);var roads=RoadConstructionServer.planFor(level).orElse(null);
        var box=start.getBoundingBox();
        // Reject a conflicting newly planned structure before it ever acquires references or writes blocks.
        // A structure's complete footprint is tested, not only its origin chunk.
        long count=(Math.floorDiv((long)box.maxX(),16)-Math.floorDiv((long)box.minX(),16)+1)
                *(Math.floorDiv((long)box.maxZ(),16)-Math.floorDiv((long)box.minZ(),16)+1);
        if(count>4096)throw new IllegalStateException("Structure reservation exceeds the reviewed modern-world footprint budget");
        for(int z=Math.floorDiv(box.minZ(),16);z<=Math.floorDiv(box.maxZ(),16);z++)for(int x=Math.floorDiv(box.minX(),16);x<=Math.floorDiv(box.maxX(),16);x++){
            if(infrastructure!=null&&infrastructure.reservesChunk(x,z)||roads!=null&&roads.reservesChunk(x,z)
                    ||!com.huntersandgates.release.Alpha1Profile.reducedRuntime()
                        &&com.huntersandgates.transport.service.RailInfrastructureServer.reservesChunk(level,x,z))return false;
        }
        return true;
    }
}
