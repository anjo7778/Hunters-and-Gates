package com.p1nero.wukong.clienttest.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.p1nero.wukong.clienttest.WukongClientSmoke;
import com.p1nero.wukong.item.JinGuBang;
import com.p1nero.wukong.item.client.JinGuBangRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import software.bernie.geckolib.cache.object.BakedGeoModel;

/** Passive observers; neither replaces rendering nor supplies a model, pose, or texture. */
@Mixin(value=JinGuBangRenderer.class,remap=false)
public abstract class StaffRenderObservationMixin {
    @Inject(method="getTextureLocation(Lcom/p1nero/wukong/item/JinGuBang;)Lnet/minecraft/resources/ResourceLocation;",at=@At("RETURN"))
    private void texture(JinGuBang item,CallbackInfoReturnable<ResourceLocation> ci){
        WukongClientSmoke.texture(ci.getReturnValue());
    }
    @Inject(method="actuallyRender(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/p1nero/wukong/item/JinGuBang;Lsoftware/bernie/geckolib/cache/object/BakedGeoModel;Lnet/minecraft/client/renderer/RenderType;Lnet/minecraft/client/renderer/MultiBufferSource;Lcom/mojang/blaze3d/vertex/VertexConsumer;ZFIII)V",at=@At("RETURN"))
    private void rendered(PoseStack pose,JinGuBang item,BakedGeoModel model,RenderType type,
            MultiBufferSource buffers,VertexConsumer vertices,boolean repeat,float partial,int light,int overlay,int colour,CallbackInfo ci){
        var renderer=(JinGuBangRenderer)(Object)this;
        WukongClientSmoke.rendered(renderer.getCurrentItemStack(),((GeoItemPerspectiveAccess)renderer).wukongTestPerspective(),model,pose,light,colour);
    }
}
