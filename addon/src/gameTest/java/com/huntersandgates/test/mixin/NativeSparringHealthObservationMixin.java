package com.huntersandgates.test.mixin;

import com.huntersandgates.test.NativeSocietySparringGameTests;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Export the actual original HP write separately from the persisted learned receipt. */
@Mixin(LivingEntity.class)
public abstract class NativeSparringHealthObservationMixin {
    @WrapOperation(method="actuallyHurt",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;setHealth(F)V"),require=1,allow=1)
    private void hg$originalHp(LivingEntity actor,float health,Operation<Void> original,DamageSource source,float input){
        float before=actor.getHealth();original.call(actor,health);
        NativeSocietySparringGameTests.actualHealthWrite(actor,source,before,actor.getHealth());
    }
}
