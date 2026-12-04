package com.huntersandgates.client.mixin;

import com.huntersandgates.client.ForgeHammerHand;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Cosmetic native hand draw only; never writes or substitutes an inventory stack. */
@Mixin(ItemInHandLayer.class)
public abstract class ForgeNativeHandLayerMixin {
    @Inject(method="renderArmWithItem",at=@At("HEAD"),cancellable=true)
    private void hg$drawOriginalOutsideWork(LivingEntity actor,ItemStack stack,ItemDisplayContext context,HumanoidArm arm,
                                           PoseStack pose,MultiBufferSource buffers,int light,CallbackInfo callback){
        if(arm==actor.getMainArm()&&((RenderLayer<?,?>)(Object)this).getParentModel() instanceof HumanoidModel<?> model
                &&ForgeHammerHand.nativeHand(model,actor))callback.cancel();
    }
    @Inject(method="render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
            at=@At("TAIL"))
    private void hg$drawWorkTool(PoseStack pose,MultiBufferSource buffers,int light,LivingEntity actor,
                                float limb,float amount,float partial,float age,float yaw,float pitch,CallbackInfo callback){
        if(((RenderLayer<?,?>)(Object)this).getParentModel() instanceof HumanoidModel<?> model)
            ForgeHammerHand.renderNative(model,actor,pose,buffers,light,partial);
    }
}
