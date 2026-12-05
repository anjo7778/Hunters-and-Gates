package com.huntersandgates.progression.epic.mixin;

import com.huntersandgates.progression.epic.NativeEpicPhysicalRuntime;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Optional observation only; the original setter runs with its original argument. */
@Mixin(value = DamageContainer.class, remap = false)
public abstract class EpicPhysicalContainerMixin {
    @Inject(method = "setNewDamage(F)V", at = @At("HEAD"), require = 1, expect = 1, allow = 1)
    private void hg$observeActualLaterWrite(float amount, CallbackInfo callback) {
        NativeEpicPhysicalRuntime.damageWritten((DamageContainer) (Object) this);
    }
}
