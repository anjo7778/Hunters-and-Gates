package com.huntersandgates.food.mixin;

import net.minecraft.server.level.ChunkMap;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** The same original targeted chunk serializer used by workshop checkpoints,
 * available to original Food crops when optional Society is absent as well. */
@Mixin(ChunkMap.class)
public interface FoodChunkMapInvoker {
    @Invoker("save") boolean huntersgates$saveFoodChunk(ChunkAccess chunk);
}
