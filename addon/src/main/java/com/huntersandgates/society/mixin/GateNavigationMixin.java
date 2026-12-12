package com.huntersandgates.society.mixin;

import com.huntersandgates.society.gate.NativeGateNavigation;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.guild.GuildSavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Observe original native actions; never change their result or registration policy. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.gate.GateEntryManager", remap = false)
public abstract class GateNavigationMixin {
    @Inject(method = "registerRaidFinderTarget(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/String;)Ljava/lang/String;",
            at = @At("RETURN"), require = 1, remap = false)
    private static void huntersgates$registeredDestination(ServerPlayer player, String gateKey, CallbackInfoReturnable<String> callback) {
        huntersgates$observeSelection(player, gateKey);
    }

    @Inject(method = "startRemoteMatchmaking(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/String;)Ljava/lang/String;",
            at = @At("RETURN"), require = 1, remap = false)
    private static void huntersgates$registeredMatchmaking(ServerPlayer player, String gateKey, CallbackInfoReturnable<String> callback) {
        huntersgates$observeSelection(player, gateKey);
    }

    @Inject(method = "cancelRaidFinder(Lnet/minecraft/server/level/ServerPlayer;)Ljava/lang/String;",
            at = @At("RETURN"), require = 1, remap = false)
    private static void huntersgates$cancelledDestination(ServerPlayer player, CallbackInfoReturnable<String> callback) {
        NativeGateNavigation.cancelled(player);
    }

    @Inject(method = "finishRaid(Lnet/minecraft/server/level/ServerPlayer;Lnet/solocraft/guild/GuildSavedData;)V",
            at = @At("HEAD"), require = 1, remap = false)
    private static void huntersgates$nativeCompletion(ServerPlayer player, GuildSavedData guilds, CallbackInfo callback) {
        NativeGateNavigation.finished(player);
    }

    @Inject(method = "onPlayerLoggedOut(Lnet/minecraft/server/level/ServerPlayer;)V",
            at = @At("RETURN"), require = 1, remap = false)
    private static void huntersgates$loggedOut(ServerPlayer player, CallbackInfo callback) {
        NativeGateNavigation.loggedOut(player);
    }

    @Unique
    private static void huntersgates$observeSelection(ServerPlayer player, String gateKey) {
        if (player == null || gateKey == null || !player.getPersistentData().hasUUID("hs_raid_finder_gate")) return;
        UUID requested;
        try { requested = UUID.fromString(gateKey); }
        catch (IllegalArgumentException malformed) { return; }
        if (requested.equals(player.getPersistentData().getUUID("hs_raid_finder_gate"))) {
            NativeGateNavigation.registered(player);
        }
    }
}
