package com.huntersandgates.worldgen.living.mixin;

import com.huntersandgates.worldgen.LivingNativeFeatureCompletion;
import java.util.concurrent.CompletableFuture;
import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.util.StaticCache2D;
import net.minecraft.util.profiling.jfr.callback.ProfiledDuration;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.status.ChunkStep;
import net.minecraft.world.level.chunk.status.WorldGenContext;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Inert unless an explicit Living native completion invocation owns this worker. */
@Mixin(ChunkStep.class)
public abstract class LivingChunkStepMixin {
    @Shadow @Final private ChunkStatus targetStatus;

    @Inject(method = "apply", at = @At("HEAD"), require = 1)
    private void huntersgates$livingStep(WorldGenContext context, StaticCache2D<GenerationChunkHolder> cache,
            ChunkAccess chunk, CallbackInfoReturnable<CompletableFuture<ChunkAccess>> callback) {
        LivingNativeFeatureCompletion.enteredNativeStep(context.level(), targetStatus, chunk);
    }

    @Inject(method = "completeChunkGeneration", at = @At("HEAD"), require = 1)
    private void huntersgates$livingPublication(ChunkAccess chunk, ProfiledDuration duration,
            CallbackInfoReturnable<ChunkAccess> callback) {
        LivingNativeFeatureCompletion.beforeNativePublication(targetStatus, chunk);
    }
}
