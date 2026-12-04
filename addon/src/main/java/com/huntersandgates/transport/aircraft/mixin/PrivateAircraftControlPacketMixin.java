package com.huntersandgates.transport.aircraft.mixin;

import com.huntersandgates.transport.service.PrivateAircraftService;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.concurrent.CompletableFuture;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import xyz.przemyk.simpleplanes.network.*;

/** Authenticate on the native queued server task, preserving the original
 * packet handlers and flight inputs after the authorization boundary. */
@Mixin(value = {ChangeThrottlePacket.class, PitchPacket.class, YawPacket.class, RotationPacket.class, MoveHeliUpPacket.class, DropPayloadPacket.class}, remap = false)
public abstract class PrivateAircraftControlPacketMixin {
    @WrapOperation(method = "handle", at = @At(value = "INVOKE", target = "Lnet/neoforged/neoforge/network/handling/IPayloadContext;enqueueWork(Ljava/lang/Runnable;)Ljava/util/concurrent/CompletableFuture;"))
    private CompletableFuture<Void> huntersgates$authorizedPilot(IPayloadContext context, Runnable task, Operation<CompletableFuture<Void>> original) {
        return original.call(context, (Runnable)() -> { if (PrivateAircraftService.packetAllowed(context.player(), true)) task.run(); });
    }
}
