package com.huntersandgates.test.mixin;

import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.level.ChunkPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Test-only native observations. No job, token or terrain state is created or edited. */
@Pseudo
@Mixin(targets="com.yucareux.tellus.worldgen.EarthChunkGenerator",remap=false)
public interface NativeTellusRefinementStateAccess {
    @Accessor(value="terrainGenerationStamps",remap=false)
    ConcurrentHashMap<Long,Long> hg$nativeRefinementStamps();
    @Invoker(value="hasPendingTerrainRefinement",remap=false)
    boolean hg$nativeRefinementPending(ChunkPos chunk);
}
