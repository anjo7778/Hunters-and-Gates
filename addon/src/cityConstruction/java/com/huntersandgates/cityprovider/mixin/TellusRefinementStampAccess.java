package com.huntersandgates.cityprovider.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Exact pinned native job token, observed without manufacturing a refinement. */
@Mixin(targets="com.yucareux.tellus.worldgen.EarthChunkGenerator$PreparedTerrainRefinement",remap=false)
public interface TellusRefinementStampAccess {
    @Invoker("generationStamp") long hg$generationStamp();
}
