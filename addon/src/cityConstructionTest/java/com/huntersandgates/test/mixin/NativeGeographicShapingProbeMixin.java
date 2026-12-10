package com.huntersandgates.test.mixin;

import com.huntersandgates.test.NativeGeographicGradeProof;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.worldgen.CitySites;
import me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.spongepowered.asm.mixin.Mixin;

/** Four selected chunks only; original method always runs once with original arguments. */
@Mixin(value=CityWorldChunkGenerator.class,remap=false)
public abstract class NativeGeographicShapingProbeMixin {
    @WrapMethod(method="shapeCityGround",require=1)
    private void hg$observeOriginalShaping(CityWorldGenerator context,ChunkAccess chunk,CitySites.Site site,Operation<Void> original){
        Object token=NativeGeographicGradeProof.before(this,chunk,site);
        original.call(context,chunk,site);
        NativeGeographicGradeProof.after(token,chunk);
    }
}
