package com.huntersandgates.test.city.mixin;

import com.huntersandgates.test.city.NativeRegionalFoodProof;
import com.huntersandgates.transport.service.TransportState;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Read-only observations of the actual original runtime callbacks. */
@Mixin(targets="com.huntersandgates.food.NativeRegionalFoodFreight",remap=false)
public abstract class NativeRegionalCarrierObservationMixin {
    @Inject(method="acceptLoadingHandoff",at=@At("RETURN"))
    private static void hg$observeLoading(ServerLevel level,TransportState.Trip trip,UUID vehicle,CallbackInfoReturnable<Boolean> callback){
        NativeRegionalFoodProof.observeOriginalCarrierHandoff(level,trip,vehicle,"loading",Boolean.TRUE.equals(callback.getReturnValue()));
    }
    @Inject(method="acceptArrivalHandoff",at=@At("RETURN"))
    private static void hg$observeArrival(ServerLevel level,TransportState.Trip trip,UUID vehicle,CallbackInfoReturnable<Boolean> callback){
        NativeRegionalFoodProof.observeOriginalCarrierHandoff(level,trip,vehicle,"arrival",Boolean.TRUE.equals(callback.getReturnValue()));
    }
}
