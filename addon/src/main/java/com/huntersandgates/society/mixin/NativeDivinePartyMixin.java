package com.huntersandgates.society.mixin;

import com.huntersandgates.society.NativeDivineEvolutionRuntime;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.guild.GuildSavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.gate.GateEntryManager", remap = false)
public abstract class NativeDivinePartyMixin {
    @Inject(method = "spawnRaidHelpers", at = @At("RETURN"))
    private static void huntersgates$prospectiveDivineParty(ServerPlayer player, GuildSavedData guilds, CallbackInfo callback) {
        NativeDivineEvolutionRuntime.nativeHelpersSpawned(player);
    }
}
