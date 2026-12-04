package com.huntersandgates.client.mixin;

import com.huntersandgates.entity.MedicalStretcherEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Visual-only reclining transform. The server's ordinary rider position,
 * health, combat rules, collision and dismount remain authoritative. */
@Mixin(PlayerRenderer.class)
public abstract class MedicalPatientRendererMixin {
    @Inject(method="setupRotations(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V",
            at=@At("HEAD"),cancellable=true)
    private void huntersgates$recline(AbstractClientPlayer player,PoseStack pose,float age,float yaw,float partial,float scale,CallbackInfo ci){
        if(!(player.getVehicle() instanceof MedicalStretcherEntity stretcher)||!player.isAlive())return;
        // Match the stretcher's interpolated world pose, with the head toward
        // the negative-Z mattress end. Vanilla's own scale/translate follows.
        pose.translate(Mth.lerp(partial,stretcher.xOld,stretcher.getX())-Mth.lerp(partial,player.xOld,player.getX()),
                Mth.lerp(partial,stretcher.yOld,stretcher.getY())-Mth.lerp(partial,player.yOld,player.getY())+.83,
                Mth.lerp(partial,stretcher.zOld,stretcher.getZ())-Mth.lerp(partial,player.zOld,player.getZ()));
        pose.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(partial,stretcher.yRotO,stretcher.getYRot())));
        pose.translate(0,0,-.94);
        pose.mulPose(Axis.XP.rotationDegrees(90));
        ci.cancel();
    }
}
