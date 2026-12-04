package com.huntersandgates.test.mixin;

import com.huntersandgates.test.OfflineCalendarGameplayRestartServer;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Test-only observations around actual production hooks; never calls them itself. */
@Pseudo
@Mixin(targets = "com.huntersandgates.evolution.time.OfflineCalendarServer", remap = false)
public abstract class OfflineCalendarGameplayObservationMixin {
    @Inject(method = "beforeLevelLoad", at = @At("HEAD"))
    private static void hg$beforeRecovery(MinecraftServer server, CallbackInfo ci) {
        OfflineCalendarGameplayRestartServer.beforeRecovery(server);
    }

    @Inject(method = "beforeLevelLoad", at = @At("RETURN"))
    private static void hg$afterRecovery(MinecraftServer server, CallbackInfo ci) {
        OfflineCalendarGameplayRestartServer.afterRecovery(server);
    }

    @Inject(method = "afterFinalNativeSave", at = @At("RETURN"))
    private static void hg$afterFinalSave(MinecraftServer server, CallbackInfo ci) {
        OfflineCalendarGameplayRestartServer.afterFinalSave(server);
    }
}
