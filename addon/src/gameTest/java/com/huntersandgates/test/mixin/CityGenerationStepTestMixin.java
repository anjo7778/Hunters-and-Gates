package com.huntersandgates.test.mixin;

import com.huntersandgates.test.CityGenerationTestControl;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.concurrent.CompletableFuture;
import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.util.StaticCache2D;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatusTasks;
import net.minecraft.world.level.chunk.status.ChunkStep;
import net.minecraft.world.level.chunk.status.WorldGenContext;
import org.spongepowered.asm.mixin.Mixin;

/** Packaged only in the development GameTest mod, never the production addon. */
@Mixin(ChunkStatusTasks.class)
public abstract class CityGenerationStepTestMixin {
    @WrapMethod(method = "generateFeatures", require = 1)
    private static CompletableFuture<ChunkAccess> huntersgates$observeNativeFeatures(WorldGenContext context,
            ChunkStep step, StaticCache2D<GenerationChunkHolder> cache, ChunkAccess chunk,
            Operation<CompletableFuture<ChunkAccess>> original) {
        CompletableFuture<ChunkAccess> result = original.call(context, step, cache, chunk);
        return CityGenerationTestControl.after(context.level(), cache, chunk, result);
    }
}
