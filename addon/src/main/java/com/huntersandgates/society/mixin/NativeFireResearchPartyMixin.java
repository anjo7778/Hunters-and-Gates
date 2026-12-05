package com.huntersandgates.society.mixin;

import com.huntersandgates.families.fire.FireResearchAccess;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.guild.GuildSavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The pinned final return follows actual body creation, profile application and the original completed helper roster. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.gate.GateEntryManager", remap = false)
public abstract class NativeFireResearchPartyMixin {
    @Inject(method = "spawnRaidHelpers(Lnet/minecraft/server/level/ServerPlayer;Lnet/solocraft/guild/GuildSavedData;)V",
            at = @At(value = "RETURN", ordinal = 2), require = 1, expect = 1, allow = 1)
    private static void huntersgates$admittedFireResearch(ServerPlayer player, GuildSavedData guilds, CallbackInfo callback) {
        FireResearchAccess.nativeHelpersSpawned(player);
    }
}
