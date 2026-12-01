package com.huntersandgates.society.mixin;

import com.huntersandgates.society.NativeSocietyPresentationBridge;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Preserve native authorization, actions and wire format; project only outgoing rank labels. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.ui.HunterSocietyHubService", remap = false)
public abstract class HunterSocietyHubPresentationMixin {
    @Inject(method = "buildSnapshot(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/String;"
            + "ILjava/lang/String;Ljava/lang/String;Ljava/lang/String;)Lnet/minecraft/nbt/CompoundTag;",
            at = @At("RETURN"), cancellable = true)
    private static void huntersgates$showRegisteredRank(ServerPlayer viewer, String requestedTab, int page,
                                                       String search, String feedback, String accessMode,
                                                       CallbackInfoReturnable<CompoundTag> callback) {
        callback.setReturnValue(NativeSocietyPresentationBridge.projectHubSnapshot(viewer, callback.getReturnValue()));
    }
}
