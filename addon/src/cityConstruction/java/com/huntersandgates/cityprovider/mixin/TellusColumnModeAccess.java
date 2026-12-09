package com.huntersandgates.cityprovider.mixin;

import com.yucareux.tellus.worldgen.EarthChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Required typed access to the pinned native special spawn path; never changes its state. */
@Mixin(value=EarthChunkGenerator.class,remap=false)
public interface TellusColumnModeAccess {
    @Invoker("isFastSpawnMode") boolean hg$isFastSpawnMode();
}
