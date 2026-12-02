package com.huntersandgates.society.mixin;

import com.huntersandgates.society.gate.GateAccessService;
import com.huntersandgates.society.civic.GateRightsState.Mode;
import com.nexshey.huntersociety.gate.GateRaidPartyManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.solocraft.guild.GuildGateHelper;
import net.solocraft.guild.GuildSavedData;
import java.util.UUID;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.gate.GateRaidPartyManager", remap = false)
public abstract class CivicPartyStartMixin {
    @Inject(method = "validateStart(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/entity/Entity;)Lcom/nexshey/huntersociety/gate/GateRaidPartyManager$StartCheck;", at = @At("RETURN"), cancellable = true)
    private static void huntersgates$civicParty(ServerPlayer player, Entity gate, CallbackInfoReturnable<GateRaidPartyManager.StartCheck> callback) {
        if (callback.getReturnValue() == null || !callback.getReturnValue().allowed()) return;
        var permit = GateAccessService.authorizeParty(player, gate);
        if (!permit.allowed()) callback.setReturnValue(new GateRaidPartyManager.StartCheck(false, permit.reason()));
    }

    @Inject(method = {
            "createLobby(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/entity/Entity;Lnet/solocraft/guild/GuildSavedData;)Ljava/lang/String;",
            "joinLobby(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/entity/Entity;Lnet/solocraft/guild/GuildSavedData;)Ljava/lang/String;"
    }, at = @At("HEAD"), cancellable = true)
    private static void huntersgates$beforeLobby(ServerPlayer player, Entity gate, GuildSavedData guilds,
                                                CallbackInfoReturnable<String> callback) {
        if (player == null || gate == null) return;
        var permit = GateAccessService.authorize(player, gate, Mode.PARTY);
        if (!permit.allowed()) callback.setReturnValue(permit.reason());
    }

    @Inject(method = "joinFromFinder(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/String;)Ljava/lang/String;",
            at = @At("HEAD"), cancellable = true)
    private static void huntersgates$beforeFinderJoin(ServerPlayer player, String gateId, CallbackInfoReturnable<String> callback) {
        if (player == null || player.getServer() == null || gateId == null) return;
        Entity gate;
        try { gate = GuildGateHelper.findGate(player.getServer().overworld(), UUID.fromString(gateId)); }
        catch (IllegalArgumentException malformed) { return; }
        if (gate == null || gate.isRemoved()) return;
        var permit = GateAccessService.authorize(player, gate, Mode.PARTY);
        if (!permit.allowed()) callback.setReturnValue(permit.reason());
    }
}
