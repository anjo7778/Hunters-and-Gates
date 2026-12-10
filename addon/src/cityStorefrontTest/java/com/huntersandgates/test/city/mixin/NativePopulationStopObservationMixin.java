package com.huntersandgates.test.city.mixin;

import com.huntersandgates.test.city.NativePopulationProof;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Read-only lifecycle notification after all original native stop work. */
@Mixin(MinecraftServer.class)
public abstract class NativePopulationStopObservationMixin {
    @Inject(method="stopServer",at=@At("RETURN"),require=1)
    private void huntersgates$observeDailyNativeStop(CallbackInfo callback){
        NativePopulationProof.completedNormalStop((MinecraftServer)(Object)this);
    }
}
