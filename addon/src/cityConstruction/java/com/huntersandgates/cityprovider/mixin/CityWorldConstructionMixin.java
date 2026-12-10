package com.huntersandgates.cityprovider.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.spongepowered.asm.mixin.Mixin;

/** Registered only with the exact source-verified optional native civilization implementation. */
@Mixin(value=CityWorldChunkGenerator.class,remap=false)
public abstract class CityWorldConstructionMixin {
    @WrapMethod(method="applyBiomeDecoration",require=1)
    private void huntersgates$completeNativeCity(WorldGenLevel level,ChunkAccess chunk,StructureManager manager,Operation<Void> original){
        com.huntersandgates.city.infrastructure.ModernChunkGeneration.complete(level,chunk,manager,()->original.call(level,chunk,manager));
    }
}
