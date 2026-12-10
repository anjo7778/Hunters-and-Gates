package com.huntersandgates.mixin;

import com.huntersandgates.monster.intelligence.NativePerceptionGate;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.control.LookControl;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Combat-target entity aiming only; direct remembered points and unrelated attention are unaffected. */
@Mixin(LookControl.class)
public abstract class NativeLookControlPerceptionMixin {
    @Shadow @Final protected Mob mob;

    @Inject(method = "setLookAt(Lnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"), cancellable = true)
    private void huntersgates$perceivedLook(Entity target, CallbackInfo callback) {
        if (NativePerceptionGate.blocksCombatNavigation(mob, target)) callback.cancel();
    }

    @Inject(method = "setLookAt(Lnet/minecraft/world/entity/Entity;FF)V", at = @At("HEAD"), cancellable = true)
    private void huntersgates$perceivedLookWithSpeed(Entity target, float yaw, float pitch, CallbackInfo callback) {
        if (NativePerceptionGate.blocksCombatNavigation(mob, target)) callback.cancel();
    }
}
