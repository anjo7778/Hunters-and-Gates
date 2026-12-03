package com.huntersandgates.society.mixin;

import com.huntersandgates.equipment.NativeAegisDiscovery;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.guild.GuildSavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Only the completed native helper-spawn transaction can witness an actual raid body. */
@Pseudo
@Mixin(targets="com.nexshey.huntersociety.gate.GateEntryManager",remap=false)
public abstract class AegisNativePartyWitnessMixin {
    @Inject(method="spawnRaidHelpers",at=@At("RETURN"))
    private static void huntersgates$witnessOriginalHelper(ServerPlayer player,GuildSavedData guilds,CallbackInfo callback){
        NativeAegisDiscovery.nativeHelpersSpawned(player);
    }
}
