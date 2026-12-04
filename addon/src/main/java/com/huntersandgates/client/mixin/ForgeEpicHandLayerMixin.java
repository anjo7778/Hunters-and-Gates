package com.huntersandgates.client.mixin;

import com.huntersandgates.client.ForgeHammerHand;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
import yesman.epicfight.client.renderer.patched.layer.PatchedItemInHandLayer;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

@Mixin(value=PatchedItemInHandLayer.class,remap=false)
public abstract class ForgeEpicHandLayerMixin {
    private static final String DRAW="renderLayer(Lyesman/epicfight/world/capabilities/entitypatch/LivingEntityPatch;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/layers/RenderLayer;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I[Lyesman/epicfight/api/utils/math/OpenMatrix4f;FFFF)V";
    @ModifyExpressionValue(method=DRAW,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;getMainHandItem()Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack hg$drawOriginalOutsideWork(ItemStack original,@Local(argsOnly=true) LivingEntityPatch<?> patch,
                                                @Local(argsOnly=true) OpenMatrix4f[] poses){
        // Empty only this local render expression; never mutate the real item,
        // its components, native capability or the offhand draw.
        return ForgeHammerHand.epicHand(patch,poses)?ItemStack.EMPTY:original;
    }
    @Inject(method=DRAW,at=@At("TAIL"))
    private void hg$drawWorkTool(LivingEntityPatch<?> patch,LivingEntity actor,RenderLayer<?,?> original,
                                PoseStack pose,MultiBufferSource buffers,int light,OpenMatrix4f[] poses,
                                float bob,float yaw,float pitch,float partial,CallbackInfo callback){
        ForgeHammerHand.renderEpic(patch,poses,pose,buffers,light,partial);
    }
}
