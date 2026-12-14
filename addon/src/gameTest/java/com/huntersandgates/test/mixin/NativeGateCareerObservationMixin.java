package com.huntersandgates.test.mixin;

import com.huntersandgates.families.sans.ranged.JudgmentDevelopment;
import com.huntersandgates.test.NativeGateClearObservation;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Observe the unmodified arguments BEFORE the independent player eligibility check.
 * No Judgment claim, mastery or credit is inferred for the lifecycle fixture. */
@Mixin(value = JudgmentDevelopment.class, remap = false)
abstract class NativeGateCareerObservationMixin {
    @Inject(method = "cleared(Lnet/minecraft/server/level/ServerPlayer;Ljava/util/UUID;IZ)V",
            at = @At("HEAD"), require = 1)
    private static void huntersgates$observeClear(ServerPlayer player, UUID gate, int rank, boolean red, CallbackInfo callback) {
        NativeGateClearObservation.career(player, gate, rank, red);
    }
}
