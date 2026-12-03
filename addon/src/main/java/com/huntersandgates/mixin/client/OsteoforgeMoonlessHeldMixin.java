package com.huntersandgates.mixin.client;

import com.huntersandgates.families.sans.client.OsteoforgeHeldVisual;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

/** Keep both original Moonless joint transforms and substitute geometry only
 * for the authenticated, currently manifested Eclipse weapon. */
@Pseudo
@Mixin(targets="reascer.wom.renderer.RenderMoonless",remap=false)
abstract class OsteoforgeMoonlessHeldMixin {
    @Redirect(method="renderItemInHand",at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/entity/ItemRenderer;renderStatic(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;IILcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/level/Level;I)V",ordinal=0))
    private void huntersgates$eclipseBlade(ItemRenderer renderer,ItemStack part,ItemDisplayContext context,int light,int overlay,
            PoseStack pose,MultiBufferSource buffers,Level level,int seed,ItemStack held,LivingEntityPatch<?> patch,
            InteractionHand hand,OpenMatrix4f[] joints,MultiBufferSource nativeBuffers,PoseStack nativePose,int nativeLight,float partial){
        if(hand!=InteractionHand.MAIN_HAND||!OsteoforgeHeldVisual.renderMoonless(patch.getOriginal(),held,part,context,pose,buffers,false))
            renderer.renderStatic(part,context,light,overlay,pose,buffers,level,seed);
    }
    @Redirect(method="renderItemInHand",at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/entity/ItemRenderer;renderStatic(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;IILcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/level/Level;I)V",ordinal=1))
    private void huntersgates$eclipseGrip(ItemRenderer renderer,ItemStack part,ItemDisplayContext context,int light,int overlay,
            PoseStack pose,MultiBufferSource buffers,Level level,int seed,ItemStack held,LivingEntityPatch<?> patch,
            InteractionHand hand,OpenMatrix4f[] joints,MultiBufferSource nativeBuffers,PoseStack nativePose,int nativeLight,float partial){
        if(hand!=InteractionHand.MAIN_HAND||!OsteoforgeHeldVisual.renderMoonless(patch.getOriginal(),held,part,context,pose,buffers,true))
            renderer.renderStatic(part,context,light,overlay,pose,buffers,level,seed);
    }
}
