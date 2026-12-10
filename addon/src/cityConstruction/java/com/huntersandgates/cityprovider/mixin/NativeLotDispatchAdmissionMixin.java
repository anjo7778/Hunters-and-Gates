package com.huntersandgates.cityprovider.mixin;

import com.huntersandgates.cityprovider.NativeProceduralAdmission;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.Context.DataContext;
import me.daddychurchill.CityWorld.Plats.PlatLot;
import me.daddychurchill.CityWorld.Support.*;
import me.daddychurchill.CityWorld.compat.BiomeGrid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Original dispatch covers native subclasses too; every context is restored on success or exception. */
@Mixin(value=PlatMap.class,remap=false)
public abstract class NativeLotDispatchAdmissionMixin {
    @WrapOperation(method="generateChunk",at=@At(value="INVOKE",target="Lme/daddychurchill/CityWorld/Plats/PlatLot;generateChunk(Lme/daddychurchill/CityWorld/CityWorldGenerator;Lme/daddychurchill/CityWorld/Support/PlatMap;Lme/daddychurchill/CityWorld/Support/InitialBlocks;Lme/daddychurchill/CityWorld/compat/BiomeGrid;Lme/daddychurchill/CityWorld/Context/DataContext;II)V"),require=1)
    private void hg$nativeBuildingInitial(PlatLot lot,CityWorldGenerator generator,PlatMap map,InitialBlocks chunk,BiomeGrid biomes,DataContext context,int x,int z,Operation<Void> original){
        try(var ignored=NativeProceduralAdmission.enter(lot,generator,map,chunk.chunkData.getMinBuildHeight(),chunk.chunkData.getMaxBuildHeight())){
            original.call(lot,generator,map,chunk,biomes,context,x,z);
        }
    }
    @WrapOperation(method="generateBlocks",at=@At(value="INVOKE",target="Lme/daddychurchill/CityWorld/Plats/PlatLot;generateBlocks(Lme/daddychurchill/CityWorld/CityWorldGenerator;Lme/daddychurchill/CityWorld/Support/PlatMap;Lme/daddychurchill/CityWorld/Support/RealBlocks;Lme/daddychurchill/CityWorld/Context/DataContext;II)V"),require=1)
    private void hg$nativeBuildingDecoration(PlatLot lot,CityWorldGenerator generator,PlatMap map,RealBlocks chunk,DataContext context,int x,int z,Operation<Void> original){
        try(var ignored=NativeProceduralAdmission.enter(lot,generator,map,chunk.minY,chunk.maxY+1)){
            original.call(lot,generator,map,chunk,context,x,z);
        }
    }
}
