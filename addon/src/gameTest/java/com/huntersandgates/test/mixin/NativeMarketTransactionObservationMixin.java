package com.huntersandgates.test.mixin;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
/** Passive original receipt admission; no redirect, cancellation or mutation. */
@Pseudo
@Mixin(targets="com.nexshey.huntersociety.data.HunterMarketWorldState",remap=false)
public abstract class NativeMarketTransactionObservationMixin {
    @Inject(method="addTransaction",at=@At("HEAD"),remap=false,require=1)
    private void huntersgates$observeOriginalReceipt(@Coerce Object transaction,CallbackInfo callback){
        com.huntersandgates.test.NativeMarketIncomeObservation.transaction(transaction);
    }
}
