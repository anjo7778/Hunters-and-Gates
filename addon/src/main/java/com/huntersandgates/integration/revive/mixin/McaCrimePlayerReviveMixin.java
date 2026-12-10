package com.huntersandgates.integration.revive.mixin;

import com.huntersandgates.integration.revive.McaCrimeReviveBridge;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keep ReviveCompat's initialization/config gate and upstream diagnostics unchanged. */
@Pseudo
@Mixin(targets = "dev.otectus.mcacrime.compat.revive.PlayerReviveAdapter", remap = false)
public abstract class McaCrimePlayerReviveMixin {
    @Inject(method = "downed(Lnet/minecraft/world/entity/LivingEntity;)Z", at = @At("HEAD"),
            cancellable = true, require = 1)
    private static void hg$readExistingNativeBleeding(LivingEntity entity, CallbackInfoReturnable<Boolean> result) {
        McaCrimeReviveBridge.readExistingDowned(entity).ifPresent(result::setReturnValue);
    }
}
