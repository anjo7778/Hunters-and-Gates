package com.huntersandgates.society.mixin;

import com.huntersandgates.society.gate.GateAccessService;
import net.minecraft.world.entity.Entity;
import net.solocraft.guild.GuildSavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.hunter.IndependentHunterWorldRuntime", remap = false)
public abstract class GateRightsIndependentSelectionMixin {
    @Inject(method = "canClaimForIndependentRaid(Lnet/minecraft/world/entity/Entity;Lnet/solocraft/guild/GuildSavedData;)Z",
            at = @At("RETURN"), cancellable = true)
    private static void huntersgates$restrictedSite(Entity gate, GuildSavedData guilds, CallbackInfoReturnable<Boolean> callback) {
        if (callback.getReturnValueZ() && !GateAccessService.autonomousAccess(gate.getServer(), gate)) callback.setReturnValue(false);
    }
}
