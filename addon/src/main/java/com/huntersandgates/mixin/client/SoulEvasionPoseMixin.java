package com.huntersandgates.mixin.client;

import com.huntersandgates.families.sans.client.SoulEvasionClient;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EntityRenderDispatcher.class)
abstract class SoulEvasionPoseMixin {
    @WrapOperation(method="render",at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/entity/EntityRenderer;render(Lnet/minecraft/world/entity/Entity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"),require=1,allow=1)
    private void huntersgates$slip(EntityRenderer<?> renderer,Entity body,float yaw,float partial,PoseStack stack,
                                  MultiBufferSource buffers,int light,Operation<Void> original){
        boolean applied=SoulEvasionClient.apply(body,partial,stack);
        try{original.call(renderer,body,yaw,partial,stack,buffers,light);}
        finally{if(applied)stack.popPose();}
    }
}
