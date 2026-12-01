package com.huntersandgates.society.mixin;

import com.huntersandgates.society.gate.GateAccessService;
import com.nexshey.huntersociety.data.SocietyGuildProfile;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.solocraft.guild.GuildData;
import net.solocraft.guild.GuildGateHelper;
import net.solocraft.guild.GuildSavedData;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Native ownership remains authoritative; its actual transitions invalidate supplemental grants. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.gate.GateOperationsManager", remap = false)
public abstract class GateRightsOwnershipMixin {
    @Inject(method = "clearOwnership(Lnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"))
    private static void huntersgates$releaseGrants(Entity gate, CallbackInfo callback) {
        if (gate != null) GateAccessService.ownershipChanged(gate.getServer(), gate.getUUID());
    }

    @Inject(method = "transferRights(Lnet/minecraft/server/MinecraftServer;Ljava/util/UUID;Lnet/solocraft/guild/GuildData;Lnet/solocraft/guild/GuildData;)Ljava/lang/String;",
            at = @At(value = "FIELD", target = "Lcom/nexshey/huntersociety/data/GateMiningOperation;guildId:Ljava/util/UUID;", opcode = Opcodes.PUTFIELD), require = 1)
    private static void huntersgates$transferGrants(MinecraftServer server, UUID gateId, GuildData seller, GuildData buyer,
                                                   CallbackInfoReturnable<String> callback) {
        GateAccessService.ownershipChanged(server, gateId);
    }

    @Inject(method = "claim(Lnet/minecraft/server/level/ServerPlayer;Lnet/solocraft/guild/GuildData;Ljava/lang/String;Lnet/solocraft/guild/GuildSavedData;)Ljava/lang/String;",
            at = @At("HEAD"), cancellable = true)
    private static void huntersgates$beforePlayerClaim(ServerPlayer player, GuildData guild, String gateId,
            GuildSavedData guilds, CallbackInfoReturnable<String> callback) {
        if (player == null || gateId == null) return;
        Entity gate;
        try { gate = GuildGateHelper.findGate(player.serverLevel(), UUID.fromString(gateId)); }
        catch (IllegalArgumentException malformed) { return; }
        if (gate == null || gate.isRemoved()) return;
        var permission = GateAccessService.authorizeClaim(player.getServer(), gate);
        if (!permission.allowed()) callback.setReturnValue(permission.reason());
    }

    @Inject(method = "claimForNpc(Lnet/minecraft/server/MinecraftServer;Lnet/solocraft/guild/GuildData;Lcom/nexshey/huntersociety/data/SocietyGuildProfile;Lnet/minecraft/world/entity/Entity;)Z",
            at = @At("HEAD"), cancellable = true)
    private static void huntersgates$beforeNpcClaim(MinecraftServer server, GuildData guild, SocietyGuildProfile profile,
                                                   Entity gate, CallbackInfoReturnable<Boolean> callback) {
        if (server != null && gate != null && !GateAccessService.authorizeClaim(server, gate).allowed()) callback.setReturnValue(false);
    }
}
