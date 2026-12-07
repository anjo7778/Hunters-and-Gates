package com.huntersandgates.integration.revive.mixin;

import com.huntersandgates.integration.revive.McaCrimeReviveBridge;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Optional exact original native query; preserve all actual restraint actions. */
@Pseudo
@Mixin(targets="dev.otectus.mcacrime.compat.ReviveCompat",remap=false)
public abstract class McaCrimeReviveQueryMixin {
    @Inject(method="downed(Lnet/minecraft/world/entity/LivingEntity;)Z",at=@At("HEAD"),
            cancellable=true,remap=false,require=0)
    private static void huntersgates$existingBleeding(LivingEntity subject,CallbackInfoReturnable<Boolean> result){
        McaCrimeReviveBridge.downed(subject).ifPresent(result::setReturnValue);
    }
}
