package com.huntersandgates.families.sans.clienttest.mixin;

import com.huntersandgates.families.sans.clienttest.SansVictimMotionClientProbe;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

/** Non-canceling observation after the pinned Epic Fight renderer submits the
 * actual body mesh. A prepared but canceled model is deliberately insufficient. */
@Mixin(targets="yesman.epicfight.client.renderer.patched.entity.PatchedLivingEntityRenderer",remap=false)
public abstract class SansVictimBodyObservationMixin {
    @Inject(method="render(Lnet/minecraft/world/entity/LivingEntity;Lyesman/epicfight/world/capabilities/entitypatch/LivingEntityPatch;Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;Lnet/minecraft/client/renderer/MultiBufferSource;Lcom/mojang/blaze3d/vertex/PoseStack;IF)V",
            at=@At(value="INVOKE",target="Lyesman/epicfight/api/client/model/SkinnedMesh;draw(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/client/renderer/RenderType;IFFFFILyesman/epicfight/api/model/Armature;[Lyesman/epicfight/api/utils/math/OpenMatrix4f;)V",shift=At.Shift.AFTER))
    private void huntersgates$observeActualVictimBody(LivingEntity entity,LivingEntityPatch<?> patch,
            LivingEntityRenderer<?,?> renderer,MultiBufferSource buffers,PoseStack pose,int packedLight,float partial,CallbackInfo ci){
        SansVictimMotionClientProbe.bodyDrawn(entity,patch,pose,partial);
    }
}
