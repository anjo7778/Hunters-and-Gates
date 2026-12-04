package com.huntersandgates.test.mixin;

import com.huntersandgates.evolution.time.OfflineCalendarBatch;
import com.huntersandgates.evolution.time.OfflineCalendarBatchCoordinator;
import com.huntersandgates.test.OfflineCalendarGameplayRestartServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Injects an abrupt process failure after real native persistence, before its acknowledgement. */
@Pseudo
@Mixin(targets = "com.huntersandgates.evolution.time.OfflineCalendarBatchCoordinator", remap = false)
public abstract class OfflineCalendarOwnerInstallObservationMixin {
    @Inject(method = "install", at = @At(value = "INVOKE",
            target = "Lcom/huntersandgates/evolution/time/OfflineCalendarBatchCoordinator$Owner;install(Ljava/util/UUID;Lnet/minecraft/nbt/CompoundTag;Lnet/minecraft/nbt/CompoundTag;)V",
            shift = At.Shift.AFTER))
    private void hg$afterOwnerInstall(OfflineCalendarBatch state, OfflineCalendarBatchCoordinator.Slice slice,
            int budget, CallbackInfoReturnable<OfflineCalendarBatchCoordinator.Update> cir) {
        OfflineCalendarGameplayRestartServer.afterOwnerInstall(state, slice);
    }
}
