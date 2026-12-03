package com.huntersandgates.mixin.client;

import com.huntersandgates.families.sans.client.OsteoforgeHeldVisual;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The common native held-item draw, not a combat or equipment hook. */
@Mixin(ItemInHandRenderer.class)
abstract class OsteoforgeHeldItemMixin {
    @Inject(method="renderItem",at=@At("HEAD"),cancellable=true)
    private void huntersgates$heldBone(LivingEntity actor,ItemStack stack,ItemDisplayContext context,boolean left,
                                     PoseStack pose,MultiBufferSource buffers,int light,CallbackInfo ci){
        if(OsteoforgeHeldVisual.render(actor,stack,context,left,pose,buffers,light))ci.cancel();
    }
}
