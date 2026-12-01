package com.huntersandgates.society.mixin;

import com.huntersandgates.society.civic.CivicService;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelAccessor;
import net.solocraft.guild.GuildGateHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Deny new entry before native permit payment/party allocation. Exit and already committed raid paths stay native. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.gate.GateEntryManager", remap = false)
public abstract class CivicGateEntryMixin {
    @Inject(method = "beforeGateEntry(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity;)Ljava/lang/Boolean;", at = @At("HEAD"), cancellable = true)
    private static void huntersgates$civicGateEntry(LevelAccessor level, Entity gate, Entity actor, CallbackInfoReturnable<Boolean> callback) {
        if (level == null || level.isClientSide() || !(actor instanceof ServerPlayer player)
                || gate == null || !GuildGateHelper.isDeployableGate(gate)) return;
        var permit = CivicService.authorizePlayerGate(player, gate);
        if (!permit.allowed()) {
            player.displayClientMessage(Component.literal(permit.reason()), true);
            // Native Boolean.TRUE means this interaction was handled/blocked, FALSE allows its bypass.
            callback.setReturnValue(Boolean.TRUE);
        }
    }
    @Inject(method = "handleAction(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/String;Ljava/lang/String;)V", at = @At("HEAD"), cancellable = true)
    private static void huntersgates$civicGateAction(ServerPlayer player, String gateId, String action, CallbackInfo callback) {
        if (player == null || action == null || gateId == null) return;
        String choice = action.trim().toLowerCase(Locale.ROOT);
        if (!Set.of("solo", "solo_permit", "guild_help", "public_team", "confirm_public_team", "start_player_party", "join_occupied").contains(choice)) return;
        Entity gate;
        try { gate = GuildGateHelper.findGate(player.serverLevel(), UUID.fromString(gateId)); }
        catch (IllegalArgumentException malformed) { return; }
        if (gate == null || gate.isRemoved()) return;
        var permit = choice.equals("start_player_party") ? CivicService.authorizeParty(player, gate) : CivicService.authorizePlayerGate(player, gate);
        if (!permit.allowed()) { player.displayClientMessage(Component.literal(permit.reason()), true); callback.cancel(); }
    }
}
