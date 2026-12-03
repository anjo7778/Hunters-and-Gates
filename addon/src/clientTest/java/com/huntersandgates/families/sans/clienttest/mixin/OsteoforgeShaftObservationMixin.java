package com.huntersandgates.families.sans.clienttest.mixin;

import com.huntersandgates.families.sans.client.OsteoforgeRenderer;
import com.huntersandgates.families.sans.clienttest.OsteoforgeHeldRenderObservation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Observe the pose actually supplied to the authenticated bone vertices. */
@Mixin(value=OsteoforgeRenderer.class,remap=false)
public abstract class OsteoforgeShaftObservationMixin {
    @Inject(method="shaft",at=@At("HEAD"))
    private static void huntersgates$shaftPose(VertexConsumer vertices,PoseStack pose,int bone,CallbackInfo ci){
        OsteoforgeHeldRenderObservation.shaft(pose);
    }
}
