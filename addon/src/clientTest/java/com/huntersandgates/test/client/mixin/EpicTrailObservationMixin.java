package com.huntersandgates.test.client.mixin;

import com.huntersandgates.test.client.NativeEpicTrailSmoke;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Test only: passive observation immediately before native vertex submission. */
@Pseudo
@Mixin(targets="yesman.epicfight.client.particle.AbstractTrailParticle",remap=false)
public abstract class EpicTrailObservationMixin {
    @Inject(method="render(Lcom/mojang/blaze3d/vertex/VertexConsumer;Lnet/minecraft/client/Camera;F)V",
            at=@At(value="INVOKE",target="Lcom/mojang/blaze3d/vertex/VertexConsumer;addVertex(FFF)Lcom/mojang/blaze3d/vertex/VertexConsumer;",ordinal=0,remap=false),
            remap=false,require=0)
    private void huntersgatesTest$nativeTrail(VertexConsumer vertices,Camera camera,float partial,CallbackInfo ci){
        NativeEpicTrailSmoke.observe(this);
        com.huntersandgates.test.client.NativeWomTrailSmoke.observe(this);
    }
}
