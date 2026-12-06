package com.huntersandgates.transport.service.mixin;
import org.mtr.client.VehicleRidingMovement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;
@Mixin(value=VehicleRidingMovement.class,remap=false)
public interface MtrClientRidingAccessor {
    @Invoker("sendUpdate") static void huntersgates$sendUpdate(boolean dismount){throw new AssertionError("Native client passenger update unavailable");}
    @Invoker("stopRiding") static void huntersgates$stopRiding(){throw new AssertionError("Native client dismount unavailable");}
}
