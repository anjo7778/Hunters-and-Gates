package com.huntersandgates.mixin.client;

import com.huntersandgates.client.appearance.NativeArmorGlow;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** NeoForge's 1.21.1 Model overload is the real post-extension armor draw. */
@Mixin(HumanoidArmorLayer.class)
public abstract class NativeArmorGlowMixin {
    @Shadow @Final private HumanoidModel<?> innerModel;
    @Shadow @Final private HumanoidModel<?> outerModel;

    @Inject(method="renderModel(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/model/Model;ILnet/minecraft/resources/ResourceLocation;)V",
            at=@At("TAIL"),require=0)
    private void huntersgates$afterNativeArmor(PoseStack pose,MultiBufferSource buffers,int light,
                                              Model model,int color,ResourceLocation texture,CallbackInfo ci){
        // A client item extension may substitute arbitrary geometry. Never
        // overlay a custom model: only the layer's own native UV model.
        if(model!=innerModel&&model!=outerModel)return;
        NativeArmorGlow.afterNativeLayer(model,pose,buffers,light,texture);
    }
}
