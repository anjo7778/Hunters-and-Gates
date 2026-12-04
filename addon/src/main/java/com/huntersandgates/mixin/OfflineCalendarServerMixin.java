package com.huntersandgates.mixin;

import com.huntersandgates.evolution.time.OfflineCalendarServer;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Exact pinned native lifecycle seams, before level loading and after final normal saves. */
@Mixin(MinecraftServer.class)
public abstract class OfflineCalendarServerMixin {
    @Inject(method = "loadLevel", at = @At("HEAD"), require = 1)
    private void huntersgates$recoverOfflineBeforeWorldLoad(CallbackInfo callback) {
        OfflineCalendarServer.beforeLevelLoad((MinecraftServer) (Object) this);
    }

    @Inject(method = "saveAllChunks", at = @At("HEAD"), cancellable = true, require = 1)
    private void huntersgates$preserveInterruptedOfflineOwners(boolean suppressLog, boolean flush, boolean forced,
            CallbackInfoReturnable<Boolean> callback) {
        if (OfflineCalendarServer.blocksNativeSave((MinecraftServer) (Object) this)) callback.setReturnValue(false);
    }

    @Inject(method = "stopServer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/MinecraftServer;saveAllChunks(ZZZ)Z", shift = At.Shift.AFTER), require = 1)
    private void huntersgates$captureVerifiedOfflineDeparture(CallbackInfo callback) {
        OfflineCalendarServer.afterFinalNativeSave((MinecraftServer) (Object) this);
    }
}
