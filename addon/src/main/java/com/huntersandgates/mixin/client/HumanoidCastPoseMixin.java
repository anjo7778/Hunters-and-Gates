package com.huntersandgates.mixin.client;

import com.huntersandgates.families.sans.client.SansCastClient;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Vanilla players and native hunter renderer retain their existing model, skin and locomotion. */
@Mixin(HumanoidModel.class)
public abstract class HumanoidCastPoseMixin<T extends LivingEntity> {
    @Inject(method="setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",at=@At("RETURN"))
    private void hg$smallCastGesture(T actor,float limb,float limbAmount,float age,float yaw,float pitch,CallbackInfo callback){
        SansCastClient.pose(actor,(HumanoidModel<?>)(Object)this,age);
    }
}
