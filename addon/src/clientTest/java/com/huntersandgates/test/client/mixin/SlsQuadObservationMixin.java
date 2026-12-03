package com.huntersandgates.test.client.mixin;

import com.huntersandgates.test.client.NativeSlsWindowSmoke;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Development-only observation of an exact inspected native render call. */
@Pseudo
@Mixin(targets="com.nexs.sls.client.hud.HologramStyle",remap=false)
public abstract class SlsQuadObservationMixin {
    @Inject(method="fillTexturedQuad(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/resources/ResourceLocation;FFFF)V",
            at=@At("HEAD"),remap=false,require=0)
    private static void huntersgatesTest$observe(PoseStack pose,ResourceLocation texture,
                                                float x0,float y0,float x1,float y1,CallbackInfo callback){
        NativeSlsWindowSmoke.observe(texture);
    }
}
