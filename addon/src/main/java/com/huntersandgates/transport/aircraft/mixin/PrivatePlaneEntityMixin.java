package com.huntersandgates.transport.aircraft.mixin;

import com.huntersandgates.transport.service.PrivateAircraftService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.przemyk.simpleplanes.entities.PlaneEntity;
import xyz.przemyk.simpleplanes.setup.SimplePlanesItems;
import xyz.przemyk.simpleplanes.setup.SimplePlanesUpgrades;
import xyz.przemyk.simpleplanes.upgrades.UpgradeType;

@Mixin(value = PlaneEntity.class, remap = false)
public abstract class PrivatePlaneEntityMixin {
    @Unique private Vec3 huntersgates$beforeMovement;
    @Inject(method = "interact", at = @At("HEAD"), cancellable = true)
    private void huntersgates$keys(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> callback) {
        if (!(player instanceof ServerPlayer server)) return;
        var plane = (PlaneEntity)(Object)this;
        if (!PrivateAircraftService.managed(plane)) return;
        var item = player.getItemInHand(hand).getItem();
        boolean parts = item == SimplePlanesItems.WRENCH.get() || SimplePlanesUpgrades.ITEM_UPGRADE_MAP.containsKey(item) || SimplePlanesUpgrades.LARGE_ITEM_UPGRADE_MAP.containsKey(item);
        if (!PrivateAircraftService.mayInteract(server, plane) || parts && !PrivateAircraftService.mayManageParts(server, plane)) callback.setReturnValue(InteractionResult.FAIL);
    }
    @Inject(method = "openContainer", at = @At("HEAD"), cancellable = true)
    private void huntersgates$inventory(Player player, int container, CallbackInfo callback) {
        if (player instanceof ServerPlayer server && !PrivateAircraftService.mayInteract(server, (PlaneEntity)(Object)this)) callback.cancel();
    }
    @Inject(method = "canAddUpgrade", at = @At("HEAD"), cancellable = true)
    private void huntersgates$oneRegisteredBody(UpgradeType upgrade, CallbackInfoReturnable<Boolean> callback) {
        if (PrivateAircraftService.managed((PlaneEntity)(Object)this) && upgrade == SimplePlanesUpgrades.FOLDING.get()) callback.setReturnValue(false);
    }
    @Inject(method = "dropItem", at = @At("HEAD"), cancellable = true)
    private void huntersgates$registeredSalvage(CallbackInfo callback) {
        var plane = (PlaneEntity)(Object)this;
        if (PrivateAircraftService.managed(plane)) { PrivateAircraftService.salvage(plane); callback.cancel(); }
    }
    @Inject(method = "tick", at = @At("HEAD"))
    private void huntersgates$beginNativeTick(CallbackInfo callback) {
        var plane = (PlaneEntity)(Object)this; huntersgates$beforeMovement = plane.position(); PrivateAircraftService.beforeNativeTick(plane);
    }
    @Inject(method = "tick", at = @At("TAIL"))
    private void huntersgates$recordNativeDistance(CallbackInfo callback) {
        if (huntersgates$beforeMovement != null) PrivateAircraftService.afterNativeTick((PlaneEntity)(Object)this, huntersgates$beforeMovement);
    }
}
