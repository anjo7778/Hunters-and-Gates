package com.huntersandgates.client.mixin;

import com.huntersandgates.client.appearance.EpicBodyContour;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import yesman.epicfight.api.client.model.Mesh;
import yesman.epicfight.api.client.model.SkinnedMesh;
import yesman.epicfight.api.model.Armature;
import yesman.epicfight.api.utils.math.OpenMatrix4f;

/** Optional client-only hook in the pinned Epic Fight native draw pipeline. */
@Pseudo
@Mixin(targets="yesman.epicfight.api.client.model.SkinnedMesh",remap=false)
public abstract class EpicBodyContourMixin {
    @Inject(method="draw(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/client/renderer/RenderType;Lyesman/epicfight/api/client/model/Mesh$DrawingFunction;IFFFFILyesman/epicfight/api/model/Armature;[Lyesman/epicfight/api/utils/math/OpenMatrix4f;)V",
            at=@At("HEAD"),cancellable=true,remap=false,require=1)
    private void huntersgates$bodyContour(PoseStack pose,MultiBufferSource buffers,RenderType type,Mesh.DrawingFunction draw,
            int light,float r,float g,float b,float a,int overlay,Armature armature,OpenMatrix4f[] poses,CallbackInfo ci){
        if(EpicBodyContour.draw((SkinnedMesh)(Object)this,pose,buffers,type,draw,light,r,g,b,a,overlay,armature,poses))ci.cancel();
    }
}
