package com.huntersandgates.test.client.mixin;

import com.huntersandgates.test.client.RenderedEraFoundingSmoke;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Records the actual committing task; the original native commit runs exactly once. */
@Mixin(targets = "net.minecraft.client.renderer.chunk.SectionRenderDispatcher$RenderSection$RebuildTask", remap = false)
public abstract class EraSectionCompiledObservationMixin {
    @WrapOperation(method = "lambda$doTask$1(Lnet/minecraft/client/renderer/chunk/SectionRenderDispatcher$CompiledSection;Ljava/util/List;Ljava/lang/Throwable;)Lnet/minecraft/client/renderer/chunk/SectionRenderDispatcher$SectionTaskResult;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/chunk/SectionRenderDispatcher$RenderSection;setCompiled(Lnet/minecraft/client/renderer/chunk/SectionRenderDispatcher$CompiledSection;)V", remap = false),
            remap = false, require = 1)
    private void huntersgatesTest$committed(SectionRenderDispatcher.RenderSection section,
                                          SectionRenderDispatcher.CompiledSection compiled, Operation<Void> original) {
        original.call(section, compiled);
        RenderedEraFoundingSmoke.meshCommitted(section, compiled, this);
    }
}
