package com.huntersandgates.test.client.mixin;

import com.huntersandgates.test.client.NativeFerryBoardingObservation;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Observe the original admission result without changing its return value. */
@Mixin(targets="com.huntersandgates.transport.service.MtrTicketGuard",remap=false)
public abstract class NativeFerryRejectionObservationMixin {
    @Inject(method="reject",at=@At("RETURN"),require=1,allow=1)
    private static void hg$recordOriginalRejection(ServerPlayer player,long vehicle,String reason,
            CallbackInfoReturnable<Boolean> callback) {
        NativeFerryBoardingObservation.rejected(player,vehicle,reason);
    }
}
