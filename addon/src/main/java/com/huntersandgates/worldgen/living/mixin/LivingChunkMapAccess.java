package com.huntersandgates.worldgen.living.mixin;

import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ChunkTaskPriorityQueueSorter;
import net.minecraft.util.thread.ProcessorHandle;
import net.minecraft.util.thread.BlockableEventLoop;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ChunkMap.class)
public interface LivingChunkMapAccess {
    @Invoker("getUpdatingChunkIfPresent")
    ChunkHolder huntersgates$livingHolder(long position);

    @Invoker("save")
    boolean huntersgates$saveLivingChunk(ChunkAccess chunk);

    @Accessor("worldgenMailbox")
    ProcessorHandle<ChunkTaskPriorityQueueSorter.Message<Runnable>> huntersgates$livingWorldgenMailbox();

    @Accessor("mainThreadExecutor")
    BlockableEventLoop<Runnable> huntersgates$livingMainThreadExecutor();
}
