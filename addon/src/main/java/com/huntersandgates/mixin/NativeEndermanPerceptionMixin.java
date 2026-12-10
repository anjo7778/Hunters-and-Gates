package com.huntersandgates.mixin;

import com.huntersandgates.monster.intelligence.NativePerceptionGate;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.EnderMan;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Target-directed native pursuit is voluntary; unrelated random defensive teleports retain their owner. */
@Mixin(EnderMan.class)
public abstract class NativeEndermanPerceptionMixin {
    @Inject(method = "teleportTowards", at = @At("HEAD"), cancellable = true)
    private void huntersgates$perceivedTeleportTarget(Entity target, CallbackInfoReturnable<Boolean> callback) {
        if (NativePerceptionGate.blocksCombatNavigation((EnderMan) (Object) this, target)) callback.setReturnValue(false);
    }
}
