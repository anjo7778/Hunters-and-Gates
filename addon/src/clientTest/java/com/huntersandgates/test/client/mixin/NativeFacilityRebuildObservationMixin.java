package com.huntersandgates.test.client.mixin;

import com.huntersandgates.test.client.NativeFacilityRebuildCompletion;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.renderer.SectionBufferBuilderPack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Development-only original completion observation. No return replacement, callback or scheduling. */
@Mixin(targets = "net.minecraft.client.renderer.chunk.SectionRenderDispatcher$RenderSection$RebuildTask")
public abstract class NativeFacilityRebuildObservationMixin implements NativeFacilityRebuildCompletion {
    @Unique private volatile CompletableFuture<?> hg$facilityNativeCompletion;

    @Inject(method = "doTask(Lnet/minecraft/client/renderer/SectionBufferBuilderPack;)Ljava/util/concurrent/CompletableFuture;",
            at = @At("RETURN"), require = 1)
    private void hg$observeOriginalCompletion(SectionBufferBuilderPack buffers,
                                              CallbackInfoReturnable<CompletableFuture<?>> callback) {
        hg$facilityNativeCompletion = callback.getReturnValue();
    }

    @Override public CompletableFuture<?> hg$facilityNativeCompletion() {
        return hg$facilityNativeCompletion;
    }
}
