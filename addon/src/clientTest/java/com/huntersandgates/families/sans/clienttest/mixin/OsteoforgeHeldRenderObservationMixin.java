package com.huntersandgates.families.sans.clienttest.mixin;

import com.huntersandgates.families.sans.client.OsteoforgeHeldVisual;
import com.huntersandgates.families.sans.clienttest.OsteoforgeHeldRenderObservation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Observes the actual production call without replacing values or rendering. */
@Mixin(value=OsteoforgeHeldVisual.class,remap=false)
public abstract class OsteoforgeHeldRenderObservationMixin {
    @Inject(method="render(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Z)Z",at=@At("HEAD"))
    private static void huntersgates$beginHeld(LivingEntity actor,ItemStack stack,ItemStack visualStack,
            ItemDisplayContext context,boolean left,PoseStack pose,MultiBufferSource buffers,boolean handle,
            CallbackInfoReturnable<Boolean> ci){OsteoforgeHeldRenderObservation.begin(actor,stack,context,handle);}
    @Inject(method="applyNativeStaffTransform",at=@At("HEAD"))
    private static void huntersgates$beforeNativeTransform(PoseStack pose,CompoundTag value,CallbackInfo ci){
        OsteoforgeHeldRenderObservation.beforeTransform(pose,value);
    }
    @Inject(method="applyNativeStaffTransform",at=@At("RETURN"))
    private static void huntersgates$afterNativeTransform(PoseStack pose,CompoundTag value,CallbackInfo ci){
        OsteoforgeHeldRenderObservation.afterTransform(pose,value);
    }
    @Inject(method="render(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Z)Z",at=@At("RETURN"))
    private static void huntersgates$endHeld(LivingEntity actor,ItemStack stack,ItemStack visualStack,
            ItemDisplayContext context,boolean left,PoseStack pose,MultiBufferSource buffers,boolean handle,
            CallbackInfoReturnable<Boolean> ci){OsteoforgeHeldRenderObservation.end(ci.getReturnValueZ());}
}
