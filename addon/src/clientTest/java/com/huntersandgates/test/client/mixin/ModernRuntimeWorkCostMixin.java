package com.huntersandgates.test.client.mixin;

import com.huntersandgates.test.client.ModernRuntimeCostProbe;
import com.huntersandgates.transport.service.TransportState;
import java.util.List;
import java.util.UUID;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = TransportState.class, remap = false)
public abstract class ModernRuntimeWorkCostMixin {
    @Inject(method = "work", at = @At("RETURN"))
    private void hg$observeOriginalWork(long cycle, int budget, CallbackInfoReturnable<List<UUID>> cir) {
        ModernRuntimeCostProbe.returnedWork((TransportState) (Object) this, budget, cir.getReturnValue());
    }
}
