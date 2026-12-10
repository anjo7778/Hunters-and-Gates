package com.huntersandgates.cityprovider.mixin;

import com.huntersandgates.cityprovider.NativeProceduralAdmission;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import me.daddychurchill.CityWorld.Support.*;
import me.daddychurchill.CityWorld.compat.BiomeGrid;
import org.spongepowered.asm.mixin.Mixin;

/** Scope the entire original dispatch, including native post-lot fittings/spawns.
 * A declined whole building invokes neither its original lot nor its post-pass. */
@Mixin(value=PlatMap.class,remap=false)
public abstract class NativeLotDispatchAdmissionMixin {
    @WrapMethod(method="generateChunk",require=1)
    private void hg$nativeBuildingInitial(InitialBlocks chunk,BiomeGrid biomes,Operation<Void> original){
        var map=(PlatMap)(Object)this;var lot=map.getMapLot(chunk.sectionX,chunk.sectionZ);
        if(lot==null){original.call(chunk,biomes);return;}
        try(var admission=NativeProceduralAdmission.enter(lot,map.generator,map,chunk.chunkData.getMinBuildHeight(),chunk.chunkData.getMaxBuildHeight())){
            admission.call(()->original.call(chunk,biomes));
        }
    }
    @WrapMethod(method="generateBlocks",require=1)
    private void hg$nativeBuildingDecoration(RealBlocks chunk,Operation<Void> original){
        var map=(PlatMap)(Object)this;var lot=map.getMapLot(chunk.sectionX,chunk.sectionZ);
        if(lot==null){original.call(chunk);return;}
        try(var admission=NativeProceduralAdmission.enter(lot,map.generator,map,chunk.minY,chunk.maxY+1)){
            admission.call(()->original.call(chunk));
        }
    }
}
