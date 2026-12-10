package com.huntersandgates.mixin;

import com.huntersandgates.integration.NativeContributedVesselClaims;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.util.VesselManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Keep native contributed claims that the legacy-only login/respawn lookup cannot resolve. */
@Mixin(value = VesselManager.class, remap = false)
abstract class NativeContributedVesselReconcileMixin {
    @WrapOperation(method = "reconcileExistingPlayer(Lnet/minecraft/server/level/ServerPlayer;)V",
            at = @At(value = "INVOKE", target = "Lnet/solocraft/util/VesselManager;releaseClaim(Lnet/minecraft/server/level/ServerPlayer;)V", remap = false),
            remap = false, require = 1, expect = 1, allow = 1)
    private static void huntersgates$keepExistingContributedClaim(ServerPlayer player, Operation<Void> original) {
        if (!NativeContributedVesselClaims.ownsCanonicalClaim(player)) original.call(player);
    }
}
