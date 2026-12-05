package com.huntersandgates.society.mixin;

import com.huntersandgates.society.gate.AdaptiveTrialSocietyRewards;
import com.nexshey.huntersociety.data.SocietyGuildProfile;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.solocraft.guild.GuildData;
import net.solocraft.guild.GuildGateHelper;
import net.solocraft.guild.GuildSavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** New operation admission only; recall, transfer, extraction, casualties and existing operation settlement remain original. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.gate.GateOperationsManager", remap = false)
public abstract class AdaptiveTrialSocietyOperationsMixin {
    @Shadow private static UUID parseUuid(String raw) { throw new AssertionError(); }

    @Inject(method = "deploy(Lnet/minecraft/server/level/ServerPlayer;Lnet/solocraft/guild/GuildData;Ljava/lang/String;Ljava/lang/String;Lnet/solocraft/guild/GuildSavedData;)Ljava/lang/String;",
            at = @At("HEAD"), cancellable = true)
    private static void hg$noPracticeDeploymentBeforeNativeCosts(ServerPlayer player, GuildData guild, String gate,
            String team, GuildSavedData guilds, CallbackInfoReturnable<String> callback) {
        if (hg$practice(player, gate)) callback.setReturnValue(AdaptiveTrialSocietyRewards.OPERATIONS_BLOCKED);
    }

    @Inject(method = "claim(Lnet/minecraft/server/level/ServerPlayer;Lnet/solocraft/guild/GuildData;Ljava/lang/String;Lnet/solocraft/guild/GuildSavedData;)Ljava/lang/String;",
            at = @At("HEAD"), cancellable = true)
    private static void hg$noPracticeMiningBeforeNativeTreasuryAndReserve(ServerPlayer player, GuildData guild, String gate,
            GuildSavedData guilds, CallbackInfoReturnable<String> callback) {
        if (hg$practice(player, gate)) callback.setReturnValue(AdaptiveTrialSocietyRewards.OPERATIONS_BLOCKED);
    }

    @Inject(method = "claimForNpc(Lnet/minecraft/server/MinecraftServer;Lnet/solocraft/guild/GuildData;Lcom/nexshey/huntersociety/data/SocietyGuildProfile;Lnet/minecraft/world/entity/Entity;)Z",
            at = @At("HEAD"), cancellable = true)
    private static void hg$noPracticeNpcMiningBeforeNativeTreasuryAndReserve(MinecraftServer server, GuildData guild,
            SocietyGuildProfile profile, Entity gate, CallbackInfoReturnable<Boolean> callback) {
        if (AdaptiveTrialSocietyRewards.practice(gate)) callback.setReturnValue(false);
    }

    @Unique private static boolean hg$practice(ServerPlayer player, String raw) {
        if (player == null || player.getServer() == null) return false;
        UUID id = parseUuid(raw);
        return id != null && AdaptiveTrialSocietyRewards.practice(GuildGateHelper.findGate(player.serverLevel(), id));
    }
}
