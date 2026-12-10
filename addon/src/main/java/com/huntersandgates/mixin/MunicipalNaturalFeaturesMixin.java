package com.huntersandgates.mixin;

import com.huntersandgates.citylife.MunicipalNaturalDepositProvenance;
import java.util.concurrent.CompletableFuture;
import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.util.StaticCache2D;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatusTasks;
import net.minecraft.world.level.chunk.status.ChunkStep;
import net.minecraft.world.level.chunk.status.WorldGenContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Continue the original FEATURES future with bounded read-only observations.
 * No task/executor, generation pass, block placement or world owner is added. */
@Mixin(ChunkStatusTasks.class)
public abstract class MunicipalNaturalFeaturesMixin {
    @Inject(method="generateFeatures",at=@At("RETURN"),cancellable=true)
    private static void hg$observeOriginalFeatures(WorldGenContext context,ChunkStep step,
            StaticCache2D<GenerationChunkHolder> neighbors,ChunkAccess input,
            CallbackInfoReturnable<CompletableFuture<ChunkAccess>> callback){
        if(!MunicipalNaturalDepositProvenance.captures(context.level()))return;
        callback.setReturnValue(callback.getReturnValue().thenApply(chunk->{
            MunicipalNaturalDepositProvenance.observeFeatures(context.level(),chunk);return chunk;
        }));
    }
}
