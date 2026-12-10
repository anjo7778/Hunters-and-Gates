package com.huntersandgates.test.client.mixin;

import com.huntersandgates.city.infrastructure.InfrastructurePlan;
import com.huntersandgates.test.client.NativeGarageStorageObservation;
import com.huntersandgates.transport.service.TransportService;
import com.huntersandgates.transport.service.TransportState;
import com.huntersandgates.transport.vehicle.RoadTrafficServer;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Observes the actual rejected invocation without repeating or replacing its authority decision. */
@Mixin(value = RoadTrafficServer.class, remap = false)
public abstract class NativeGarageStorageObservationMixin {
    @Unique private static final ThreadLocal<Boolean> hg$originalGarageAccess = new ThreadLocal<>();

    @Inject(method = "store", at = @At("HEAD"), require = 1, allow = 1)
    private static void hg$beginStore(ServerPlayer player, UUID id,
                                      CallbackInfoReturnable<TransportService.TripResult> cir) {
        hg$originalGarageAccess.remove();
    }

    @WrapOperation(method = "store", at = @At(value = "INVOKE",
            target = "Lcom/huntersandgates/citylife/CityLifeService;canUseGarage(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/String;)Z"),
            require = 1, allow = 1)
    private static boolean hg$observeOriginalGarageAccess(ServerPlayer player, String garage,
                                                          Operation<Boolean> operation) {
        boolean original = operation.call(player, garage);
        hg$originalGarageAccess.set(original);
        return original;
    }

    @Inject(method = "store", at = @At(value = "INVOKE", ordinal = 1,
            target = "Lcom/huntersandgates/transport/vehicle/RoadTrafficServer;fail(Ljava/lang/String;)Lcom/huntersandgates/transport/service/TransportService$TripResult;"),
            require = 1, allow = 1)
    private static void hg$observeRejectedStore(ServerPlayer player, UUID id,
            CallbackInfoReturnable<TransportService.TripResult> cir,
            @Local TransportState.Vehicle vehicle, @Local Entity raw, @Local InfrastructurePlan.Facility garage) {
        NativeGarageStorageObservation.rejected(player, id, vehicle, raw, garage, hg$originalGarageAccess.get());
    }

    @Inject(method = "store", at = @At("RETURN"))
    private static void hg$endStore(ServerPlayer player, UUID id,
                                    CallbackInfoReturnable<TransportService.TripResult> cir) {
        hg$originalGarageAccess.remove();
    }
}
