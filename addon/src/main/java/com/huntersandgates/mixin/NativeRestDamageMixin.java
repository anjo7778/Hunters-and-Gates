package com.huntersandgates.mixin;

import com.huntersandgates.evolution.time.ManualWaitServer;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Observe the actual original player damage write, even if a later heal cancels its net HP change. */
@Mixin(Player.class)
public abstract class NativeRestDamageMixin {
    @WrapOperation(method = "actuallyHurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;setHealth(F)V"), require = 1)
    private void huntersgates$interruptNativeRest(Player player, float health, Operation<Void> original) {
        float before = player.getHealth();
        original.call(player, health);
        if (player instanceof ServerPlayer owner) ManualWaitServer.observedNativeDamage(owner, before, player.getHealth());
    }
}
