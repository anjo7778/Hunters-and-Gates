package com.huntersandgates.test.client.mixin;

import com.huntersandgates.client.SansConstructRenderer;
import com.huntersandgates.entity.PowerConstructEntity;
import com.huntersandgates.test.client.SansFacingAudit;
import com.mojang.blaze3d.vertex.PoseStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Test JAR only; require the actual production typed hook at both boundaries. */
@Mixin(value=SansConstructRenderer.class,remap=false)
public abstract class SansFacingObservationMixin {
    @Inject(method="applyRotations(Lcom/huntersandgates/entity/PowerConstructEntity;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V",at=@At("HEAD"),remap=false,require=1)
    private void huntersgatesTest$before(PowerConstructEntity e,PoseStack pose,float age,float yaw,float partial,float nativeScale,CallbackInfo callback){SansFacingAudit.before(e,pose);}
    @Inject(method="applyRotations(Lcom/huntersandgates/entity/PowerConstructEntity;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V",at=@At("TAIL"),remap=false,require=1)
    private void huntersgatesTest$after(PowerConstructEntity e,PoseStack pose,float age,float yaw,float partial,float nativeScale,CallbackInfo callback){SansFacingAudit.after(e,pose);}
}
