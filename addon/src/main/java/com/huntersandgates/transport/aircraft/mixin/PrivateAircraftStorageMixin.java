package com.huntersandgates.transport.aircraft.mixin;

import com.huntersandgates.transport.service.PrivateAircraftService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.items.IItemHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.przemyk.simpleplanes.container.StorageContainer;
import xyz.przemyk.simpleplanes.entities.PlaneEntity;

@Mixin(value = StorageContainer.class, remap = false)
public abstract class PrivateAircraftStorageMixin {
    @Unique private PlaneEntity huntersgates$aircraft;
    @Inject(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/neoforged/neoforge/items/IItemHandler;Ljava/lang/String;I)V", at = @At("TAIL"))
    private void huntersgates$bindAircraft(int id, Inventory inventory, IItemHandler storage, String chest, int page, CallbackInfo callback) {
        if (inventory.player.getVehicle() instanceof PlaneEntity plane) huntersgates$aircraft = plane;
    }
    @Inject(method = "stillValid", at = @At("HEAD"), cancellable = true)
    private void huntersgates$oneCargoOwner(Player player, CallbackInfoReturnable<Boolean> callback) {
        if (player instanceof ServerPlayer server && huntersgates$aircraft != null && PrivateAircraftService.managed(huntersgates$aircraft)
                && (player.getVehicle() != huntersgates$aircraft || !PrivateAircraftService.mayInteract(server, huntersgates$aircraft))) callback.setReturnValue(false);
    }
}
