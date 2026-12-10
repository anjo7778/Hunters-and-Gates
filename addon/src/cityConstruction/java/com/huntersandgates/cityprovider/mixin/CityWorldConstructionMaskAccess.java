package com.huntersandgates.cityprovider.mixin;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.worldgen.ExternalConstructionMask;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Inspect the native owner's already-bound mask; never replace or mutate its custody. */
@Mixin(value=CityWorldGenerator.class,remap=false)
public interface CityWorldConstructionMaskAccess {
    @Accessor("externalConstruction") ExternalConstructionMask hg$constructionMask();
}
