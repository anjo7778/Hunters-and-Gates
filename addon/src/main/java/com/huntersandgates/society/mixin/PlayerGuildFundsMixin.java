package com.huntersandgates.society.mixin;

import com.huntersandgates.currency.WorldCredits;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The native world-market boundary; private SLR shops/rewards never call this class. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.market.PlayerGuildFunds", remap = false)
public abstract class PlayerGuildFundsMixin {
    @Inject(method = "balance(Lnet/minecraft/server/level/ServerPlayer;)J", at = @At("HEAD"), cancellable = true, require = 1)
    private static void huntersgates$creditsBalance(ServerPlayer player, CallbackInfoReturnable<Long> callback) {
        if (!WorldCredits.usesCredits(player)) return;
        callback.setReturnValue(WorldCredits.balance(player));
    }
    @Inject(method = "spend(Lnet/minecraft/server/level/ServerPlayer;J)Z", at = @At("HEAD"), cancellable = true, require = 1)
    private static void huntersgates$spendCredits(ServerPlayer player, long amount, CallbackInfoReturnable<Boolean> callback) {
        if (!WorldCredits.usesCredits(player)) return;
        callback.setReturnValue(WorldCredits.spend(player, amount));
    }
    @Inject(method = "add(Lnet/minecraft/server/level/ServerPlayer;J)Z", at = @At("HEAD"), cancellable = true, require = 1)
    private static void huntersgates$receiveCredits(ServerPlayer player, long amount, CallbackInfoReturnable<Boolean> callback) {
        if (!WorldCredits.usesCredits(player)) return;
        callback.setReturnValue(WorldCredits.add(player, amount));
    }
}
