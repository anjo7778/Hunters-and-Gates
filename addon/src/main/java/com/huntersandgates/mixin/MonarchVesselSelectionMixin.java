package com.huntersandgates.mixin;

import com.huntersandgates.monarch.MonarchNativeAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.util.JobChangeQuestManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Adds the selected world-mode limit to the actual native entry point, including incoming selection packets. */
@Mixin(value = JobChangeQuestManager.class, remap = false)
abstract class MonarchVesselSelectionMixin {
    @Inject(method = "selectVessel(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/String;Ljava/lang/String;)V",
            at = @At("HEAD"), cancellable = true)
    private static void huntersgates$monarchPolicy(ServerPlayer player, String type, String identity, CallbackInfo callback) {
        var denial = MonarchNativeAccess.selectionDenial(player, type, identity);
        if (denial.isPresent()) {
            if (player != null) player.sendSystemMessage(Component.literal(denial.get()));
            callback.cancel();
        }
    }
}
