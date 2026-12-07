package com.huntersandgates.mixin;

import com.huntersandgates.monster.intelligence.NativePerceptionGate;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Native bow strafing calls Mob.lookAt directly rather than LookControl. */
@Mixin(Mob.class)
public abstract class NativeMobAimPerceptionMixin {
    @Inject(method = "lookAt", at = @At("HEAD"), cancellable = true)
    private void huntersgates$perceivedBodyAim(Entity target, float yaw, float pitch, CallbackInfo callback) {
        if (NativePerceptionGate.blocksCombatNavigation((Mob) (Object) this, target)) callback.cancel();
    }
}
