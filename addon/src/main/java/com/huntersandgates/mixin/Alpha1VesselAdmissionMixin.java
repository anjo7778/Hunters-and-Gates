package com.huntersandgates.mixin;

import com.huntersandgates.classes.HunterAdvancements;
import com.huntersandgates.release.Alpha1Profile;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.api.vessel.VesselRegistry;
import net.solocraft.util.VesselManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The pinned native legacy assignment claims before writing JOB, without calling
 * VesselRegistry.assign. Guard its actual entry point before either mutation.
 * The same native method also reconciles existing players on login and respawn. */
@Mixin(value = VesselManager.class, remap = false)
abstract class Alpha1VesselAdmissionMixin {
    @Inject(method = "assignPlayer(Lnet/minecraft/server/level/ServerPlayer;Lnet/solocraft/util/VesselManager$VesselDefinition;ZZ)Lnet/solocraft/util/VesselManager$AssignmentResult;",
            at = @At("HEAD"), cancellable = true)
    private static void huntersgates$releaseAdmission(ServerPlayer player, VesselManager.VesselDefinition definition,
            boolean enforceLimit, boolean grantEntitlements, CallbackInfoReturnable<VesselManager.AssignmentResult> callback) {
        if (!Alpha1Profile.scopedAcquisitions()) return;
        var vessel = definition == null ? null : VesselRegistry.byStoredIdentity(definition.identity()).orElse(null);
        if (!HunterAdvancements.permitsAssignment(player, vessel)) callback.setReturnValue(VesselManager.AssignmentResult.INVALID);
    }
}
