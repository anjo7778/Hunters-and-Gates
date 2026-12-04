package com.huntersandgates.test.mixin;

import com.huntersandgates.test.NativeGateClearObservation;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.guild.GuildSavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.gate.GateEntryManager", remap = false)
abstract class NativeGateClearSettlementObservationMixin {
    @Inject(method = "finishRaid(Lnet/minecraft/server/level/ServerPlayer;Lnet/solocraft/guild/GuildSavedData;)V",
            at = @At("HEAD"), require = 1, allow = 1, remap = false)
    private static void huntersgates$observeBeforeSettlement(ServerPlayer player, GuildSavedData guilds, CallbackInfo callback) {
        NativeGateClearObservation.settlement(player, false);
    }

    @Inject(method = "finishRaid(Lnet/minecraft/server/level/ServerPlayer;Lnet/solocraft/guild/GuildSavedData;)V",
            at = @At("RETURN"), require = 1, allow = 1, remap = false)
    private static void huntersgates$observeAfterSettlement(ServerPlayer player, GuildSavedData guilds, CallbackInfo callback) {
        NativeGateClearObservation.settlement(player, true);
    }
}
