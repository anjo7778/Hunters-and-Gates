package com.huntersandgates.families.sans.clienttest.mixin;

import com.huntersandgates.client.appearance.SansPlayerEyeLayer;
import com.huntersandgates.families.sans.clienttest.SansEyeClientProbe;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
import yesman.epicfight.client.world.capabilites.entitypatch.player.AbstractClientPlayerPatch;

/** The pinned optional adapter is required in the full-pack client test profile. */
@Mixin(targets="com.huntersandgates.client.appearance.EpicFightEyeBridge$Loaded$Eye",remap=false)
public abstract class SansEpicEyeObservationMixin {
    @Inject(method="renderLayer(Lyesman/epicfight/client/world/capabilites/entitypatch/player/AbstractClientPlayerPatch;Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/huntersandgates/client/appearance/SansPlayerEyeLayer;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I[Lyesman/epicfight/api/utils/math/OpenMatrix4f;FFFF)V",at=@At("HEAD"))
    private void huntersgates$beginPatchedEye(AbstractClientPlayerPatch<AbstractClientPlayer> patch,AbstractClientPlayer player,
            SansPlayerEyeLayer original,PoseStack pose,MultiBufferSource buffers,int light,OpenMatrix4f[] poses,
            float bob,float yaw,float pitch,float partial,CallbackInfo ci){
        SansEyeClientProbe.beginLayer(player,"epicfight_native");
    }
    @Inject(method="renderLayer(Lyesman/epicfight/client/world/capabilites/entitypatch/player/AbstractClientPlayerPatch;Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/huntersandgates/client/appearance/SansPlayerEyeLayer;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I[Lyesman/epicfight/api/utils/math/OpenMatrix4f;FFFF)V",at=@At("RETURN"))
    private void huntersgates$endPatchedEye(AbstractClientPlayerPatch<AbstractClientPlayer> patch,AbstractClientPlayer player,
            SansPlayerEyeLayer original,PoseStack pose,MultiBufferSource buffers,int light,OpenMatrix4f[] poses,
            float bob,float yaw,float pitch,float partial,CallbackInfo ci){
        SansEyeClientProbe.endLayer(player);
    }
}
