package com.huntersandgates.society.mixin;

import net.minecraft.server.level.ChunkMap;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Route targeted controller checkpoints through the native chunk serializer. */
@Mixin(ChunkMap.class)
public interface WorkshopChunkMapInvoker {
    @Invoker("save") boolean huntersgates$saveWorkshopChunk(ChunkAccess chunk);
}
