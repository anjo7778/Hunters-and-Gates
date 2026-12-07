package com.huntersandgates.families.sans.clienttest.mixin;

import com.huntersandgates.appearance.SansEyePulse;
import com.huntersandgates.appearance.VisualQuality;
import com.huntersandgates.client.appearance.SansPlayerEyeLayer;
import com.huntersandgates.families.sans.clienttest.SansEyeClientProbe;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Non-canceling observations of the real native player layer and shared eye renderer. */
@Mixin(value=SansPlayerEyeLayer.class,remap=false)
public abstract class SansEyeDrawObservationMixin {
    @Inject(method="render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/player/AbstractClientPlayer;FFFFFF)V",at=@At("HEAD"))
    private void huntersgates$beginEyeLayer(PoseStack pose,MultiBufferSource buffers,int light,AbstractClientPlayer player,
            float swing,float amount,float partial,float age,float yaw,float pitch,CallbackInfo ci){
        SansEyeClientProbe.beginLayer(player,"native_humanoid");
        SansEyeClientProbe.layerPartial(player,partial);
    }
    @Inject(method="render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/player/AbstractClientPlayer;FFFFFF)V",at=@At("RETURN"))
    private void huntersgates$endEyeLayer(PoseStack pose,MultiBufferSource buffers,int light,AbstractClientPlayer player,
            float swing,float amount,float partial,float age,float yaw,float pitch,CallbackInfo ci){
        var layer=(SansPlayerEyeLayer)(Object)this;
        SansEyeClientProbe.ordinaryLayerReturn(player,SansPlayerEyeLayer.canRender(player),
                layer.getParentModel().head.visible,partial);
        SansEyeClientProbe.endLayer(player);
    }
    @Inject(method="renderEyeForPlayer",at=@At("RETURN"))
    private static void huntersgates$observePlayerEyeReturn(AbstractClientPlayer player,PoseStack pose,
            MultiBufferSource buffers,SansEyePulse.Cue cue,double partial,VisualQuality quality,
            CallbackInfoReturnable<Integer> ci){
        SansEyeClientProbe.actualPlayerRendererReturn(player,ci.getReturnValue());
    }
    @Inject(method="renderEye",at=@At("HEAD"))
    private static void huntersgates$observeEyePose(PoseStack pose,MultiBufferSource buffers,SansEyePulse.Cue cue,
            double partial,VisualQuality quality,CallbackInfoReturnable<Integer> ci){
        SansEyeClientProbe.eye(pose,cue,partial);
    }
}
