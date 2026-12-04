package com.huntersandgates.test.mixin;

import com.huntersandgates.evolution.time.OfflineCalendarGameplayStore;
import com.huntersandgates.test.OfflineCalendarGameplayRestartServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Retains the original terminal batch before its verified ordinary retirement. */
@Pseudo
@Mixin(targets = "com.huntersandgates.evolution.time.OfflineCalendarGameplayStore", remap = false)
public abstract class OfflineCalendarTerminalObservationMixin {
    @Inject(method = "retireTerminal", at = @At("HEAD"))
    private void hg$beforeRetire(OfflineCalendarGameplayStore.Checkpoint expected, CallbackInfo ci) {
        OfflineCalendarGameplayRestartServer.beforeTerminalRetirement(expected);
    }
}
