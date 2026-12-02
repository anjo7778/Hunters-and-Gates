package com.huntersandgates.transport.aircraft.mixin;

import com.huntersandgates.transport.service.PrivateAircraftService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.przemyk.simpleplanes.container.ModifyUpgradesContainer;
import xyz.przemyk.simpleplanes.container.PlaneInventoryContainer;
import xyz.przemyk.simpleplanes.entities.PlaneEntity;

@Mixin(value = {PlaneInventoryContainer.class, ModifyUpgradesContainer.class}, remap = false)
public abstract class PrivateAircraftInventoryMixin {
    @Shadow(remap = false) public PlaneEntity planeEntity;
    @Inject(method = "stillValid", at = @At("HEAD"), cancellable = true)
    private void huntersgates$ownerStillPresent(Player player, CallbackInfoReturnable<Boolean> callback) {
        if (player instanceof ServerPlayer server && planeEntity != null && PrivateAircraftService.managed(planeEntity)
                && (!PrivateAircraftService.mayInteract(server, planeEntity) || player.distanceToSqr(planeEntity) > 16 * 16
                || (Object)this instanceof PlaneInventoryContainer && player.getVehicle() != planeEntity
                || (Object)this instanceof ModifyUpgradesContainer && !PrivateAircraftService.mayManageParts(server, planeEntity))) callback.setReturnValue(false);
    }
}
