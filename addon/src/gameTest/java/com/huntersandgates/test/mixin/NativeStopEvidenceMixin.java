package com.huntersandgates.test.mixin;

import com.huntersandgates.test.NativeStopEvidence;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Observational only; no tick, save, cleanup, scheduling or production state is changed. */
@Mixin(MinecraftServer.class)
public abstract class NativeStopEvidenceMixin {
    @Inject(method="stopServer",at=@At("RETURN"),require=1)
    private void huntersgates$observeSuccessfulNativeStop(CallbackInfo callback){NativeStopEvidence.completed((MinecraftServer)(Object)this);}
}
