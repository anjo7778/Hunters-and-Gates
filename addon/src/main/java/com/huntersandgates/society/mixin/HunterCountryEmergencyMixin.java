package com.huntersandgates.society.mixin;

import com.huntersandgates.society.NativeSocietyCountryBridge;
import com.huntersandgates.society.raid.NativeEmergencyTactics;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.nexshey.huntersociety.data.GuildOperationRecord;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import java.util.Collection;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.solocraft.guild.GuildData;
import net.solocraft.guild.GuildSavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.gate.EmergencyOperationsManager", remap = false)
public abstract class HunterCountryEmergencyMixin {
    @WrapMethod(method="resolveOne",remap=false,require=1)
    private static void hg$contextualEmergency(MinecraftServer server,GuildSavedData guilds,
            HunterSocietySavedData data,GuildOperationRecord incident,long cycle,boolean notifyPlayers,Operation<Void> original) {
        NativeEmergencyTactics.resolve(server,guilds,data,incident,cycle,notifyPlayers,original);
    }

    @Inject(method = "resolveOne", at = @At("HEAD"), cancellable = true)
    private static void hg$deferUnresolvedPolicy(MinecraftServer server, GuildSavedData guilds,
            HunterSocietySavedData data, GuildOperationRecord incident, long cycle,
            boolean notifyPlayers, CallbackInfo callback) {
        // Returning an empty candidate set would finalize this as unanswered. Keep
        // the native EMERGENCY_OPEN record untouched so repaired policy can resume it.
        if (!NativeSocietyCountryBridge.emergencyResolutionAvailable(server)) callback.cancel();
    }

    @WrapOperation(method = "strongestResponder", at = @At(value = "INVOKE",
            target = "Lnet/solocraft/guild/GuildSavedData;allGuilds()Ljava/util/Collection;"))
    private static Collection<GuildData> hg$lawfulCandidates(GuildSavedData data, Operation<Collection<GuildData>> original,
                                                            @Local(argsOnly = true) UUID excludedGuild) {
        return NativeEmergencyTactics.prefer(
                NativeSocietyCountryBridge.emergencyCandidates(original.call(data), excludedGuild),excludedGuild);
    }
    @WrapOperation(method = "resolveOne", at = @At(value = "INVOKE",
            target = "Lcom/nexshey/huntersociety/data/HunterSocietySavedData;recordOperation(Lcom/nexshey/huntersociety/data/GuildOperationRecord;)V"))
    private static void hg$attribute(HunterSocietySavedData data, GuildOperationRecord response, Operation<Void> original,
                                     @Local(argsOnly = true) MinecraftServer server,
                                     @Local(argsOnly = true) GuildOperationRecord incident) {
        NativeSocietyCountryBridge.attributeResponse(server, incident, response);
        original.call(data, response);
        NativeSocietyCountryBridge.responseRecorded(server, response);
    }
}
