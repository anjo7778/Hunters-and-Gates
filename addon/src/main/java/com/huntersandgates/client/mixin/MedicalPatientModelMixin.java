package com.huntersandgates.client.mixin;

import com.huntersandgates.entity.MedicalStretcherEntity;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Remove the vanilla seated leg angles only for this particular loading aid.
 * Skin layers use the same actual model transforms, not substituted blocks. */
@Mixin(PlayerModel.class)
public abstract class MedicalPatientModelMixin {
    @Inject(method="setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",at=@At("RETURN"))
    private void huntersgates$restingLimbs(LivingEntity living,float limbSwing,float amount,float age,float headYaw,float headPitch,CallbackInfo ci){
        if(!(living instanceof Player)||!living.isAlive()||!(living.getVehicle() instanceof MedicalStretcherEntity))return;
        PlayerModel<?> model=(PlayerModel<?>)(Object)this;
        for(ModelPart part:new ModelPart[]{model.head,model.body,model.leftArm,model.rightArm,model.leftLeg,model.rightLeg})
            part.resetPose();
        model.hat.copyFrom(model.head);
        model.jacket.copyFrom(model.body);
        model.leftSleeve.copyFrom(model.leftArm);model.rightSleeve.copyFrom(model.rightArm);
        model.leftPants.copyFrom(model.leftLeg);model.rightPants.copyFrom(model.rightLeg);
    }
}
