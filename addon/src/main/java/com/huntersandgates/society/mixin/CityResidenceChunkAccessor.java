package com.huntersandgates.society.mixin;

import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Original resident holder at native visibility loss; never acquires terrain. */
@Mixin(ChunkMap.class)
public interface CityResidenceChunkAccessor {
    @Invoker("getVisibleChunkIfPresent") ChunkHolder hg$residenceChunk(long position);
}
