package com.huntersandgates.mixin;

import com.huntersandgates.platform.PowerOperations;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Preserve exact native damage-sequence identity after HP settlement. */
@Mixin(value=CommonHooks.class,remap=false)
public abstract class ChargedDamageCommitMixin {
    @Inject(method="onLivingDamagePost",at=@At("HEAD"))
    private static void hg$confirmConsumedCharge(LivingEntity target,DamageContainer damage,CallbackInfo callback){
        PowerOperations.confirmChargedHit(target,damage);
    }
}
