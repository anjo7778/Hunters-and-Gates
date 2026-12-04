package com.huntersandgates.transport.service.mixin;

import org.mtr.config.Config;
import org.mtr.core.simulation.Simulator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** MTR's public tick catches up wall time even in manual mode; retain its native quantum and own it by Minecraft ticks. */
@Mixin(value=Simulator.class,remap=false)
public abstract class MtrServerClockMixin {
    @Shadow private void tick(long milliseconds){throw new AssertionError("Native simulation quantum unavailable");}
    @Inject(method="tick()V",at=@At("HEAD"),cancellable=true)
    private void huntersgates$gameClock(CallbackInfo callback){
        if(!Config.getServer().getUseThreadedSimulation()){tick(50);callback.cancel();}
    }
}
