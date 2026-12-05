package com.huntersandgates.society.mixin;

import com.huntersandgates.dungeon.suppression.SuppressionGateRuntime;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.solocraft.guild.GuildData;
import net.solocraft.guild.GuildGateHelper;
import net.solocraft.guild.GuildSavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Optional original party contracts recheck Ashglass before their own reservation/payment. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.gate.GateEntryManager", remap = false)
public abstract class SuppressionSocietyGateMixin {
    @Inject(method = "handleAction(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/String;Ljava/lang/String;)V",
            at = @At("HEAD"), cancellable = true)
    private static void hg$ashglassBeforePartyChoice(ServerPlayer player, String gateId, String action, CallbackInfo callback) {
        if (action == null || !Set.of("guild_help", "public_team", "confirm_public_team")
                .contains(action.trim().toLowerCase(Locale.ROOT))) return;
        String blocker = SuppressionGateRuntime.beforeNativeEntry(player, hg$ashglassFindGate(player, gateId, false));
        if (!blocker.isEmpty()) { hg$ashglassTell(player, blocker); callback.cancel(); }
    }
    @Inject(method = "beginRaid(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/entity/Entity;Lnet/solocraft/guild/GuildData;Ljava/util/List;Ljava/lang/String;Lnet/solocraft/guild/GuildSavedData;J)V",
            at = @At("HEAD"), cancellable = true)
    private static void hg$ashglassBeforeNativePartyPayment(ServerPlayer player, Entity gate, GuildData guild,
            List<?> helpers, String mode, GuildSavedData guilds, long cost, CallbackInfo callback) {
        String blocker = SuppressionGateRuntime.beforeNativeEntry(player, gate);
        if (!blocker.isEmpty()) { hg$ashglassTell(player, blocker); callback.cancel(); }
    }
    @Inject(method = "beginIndependentRaid(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/entity/Entity;Ljava/util/List;Lnet/solocraft/guild/GuildSavedData;)V",
            at = @At("HEAD"), cancellable = true)
    private static void hg$ashglassBeforeIndependentPayment(ServerPlayer player, Entity gate, List<?> helpers,
            GuildSavedData guilds, CallbackInfo callback) {
        String blocker = SuppressionGateRuntime.beforeNativeEntry(player, gate);
        if (!blocker.isEmpty()) { hg$ashglassTell(player, blocker); callback.cancel(); }
    }
    @Inject(method = "storePendingPublicParty(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/entity/Entity;Ljava/util/List;Z)V",
            at = @At("HEAD"), cancellable = true)
    private static void hg$ashglassBeforePublicReservation(ServerPlayer player, Entity gate, List<?> helpers,
            boolean remote, CallbackInfo callback) {
        String blocker = SuppressionGateRuntime.beforeNativeEntry(player, gate);
        if (!blocker.isEmpty()) { hg$ashglassTell(player, blocker); callback.cancel(); }
    }
    @Inject(method = "startRemoteMatchmaking(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/String;)Ljava/lang/String;",
            at = @At("HEAD"), cancellable = true)
    private static void hg$ashglassBeforeRemoteReservation(ServerPlayer player, String gateId,
            CallbackInfoReturnable<String> callback) {
        String blocker = SuppressionGateRuntime.beforeNativeEntry(player, hg$ashglassFindGate(player, gateId, true));
        if (!blocker.isEmpty()) callback.setReturnValue(blocker);
    }
    @Inject(method = "beginJoinOccupiedRaid(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/entity/Entity;Lnet/solocraft/guild/GuildSavedData;)V",
            at = @At("HEAD"), cancellable = true)
    private static void hg$ashglassBeforeOccupiedEntry(ServerPlayer player, Entity gate, GuildSavedData guilds,
            CallbackInfo callback) {
        String blocker = SuppressionGateRuntime.beforeNativeEntry(player, gate);
        if (!blocker.isEmpty()) { hg$ashglassTell(player, blocker); callback.cancel(); }
    }
    @Unique private static void hg$ashglassTell(ServerPlayer player, String message) {
        if (player != null) player.displayClientMessage(Component.literal(message), true);
    }
    @Unique private static Entity hg$ashglassFindGate(ServerPlayer player, String id, boolean overworld) {
        if (player == null || player.getServer() == null || id == null || id.length() != 36) return null;
        try {
            var uuid = UUID.fromString(id);
            return uuid.toString().equals(id) ? GuildGateHelper.findGate(overworld ? player.getServer().overworld() : player.serverLevel(), uuid) : null;
        } catch (IllegalArgumentException malformed) { return null; }
    }
}
