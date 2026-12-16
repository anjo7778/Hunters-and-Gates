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
@Mixin(targets = "com.nexshey.huntersociety.gate.GateWorldRuntime", remap = false)
public abstract class GateRightsNpcSelectionMixin {
    // This expression occurs inside the guild loop before operating cost or assignment.
    // A denied result follows SLHS's own next-guild branch.
    @com.llamalad7.mixinextras.injector.ModifyExpressionValue(method="tryStartNpcRaid",at=@At(value="INVOKE",
            target="Lcom/nexshey/huntersociety/gate/GateWorldRuntime;rankAppropriate(Ljava/util/List;ILjava/util/Random;)Z"),
            require=1,allow=1,remap=false)
    private static boolean hg$guildParty(boolean allowed,
            @com.llamalad7.mixinextras.sugar.Local(argsOnly=true) Entity gate,
            @com.llamalad7.mixinextras.sugar.Local(index=11) net.solocraft.guild.GuildData guild,
            @com.llamalad7.mixinextras.sugar.Local(index=12) com.nexshey.huntersociety.hunter.HunterLifeSimulation.RaidTeam team) {
        if(!allowed || !com.huntersandgates.society.gate.NativeGateClearance.enabled())return allowed;
        return com.huntersandgates.society.gate.IndependentGateClearance.guild(gate,guild,team.members);
    }

    @Inject(method = "isAvailableForNpcRaid(Lnet/minecraft/world/entity/Entity;Lnet/solocraft/guild/GuildSavedData;)Z",
            at = @At("RETURN"), cancellable = true)
    private static void huntersgates$restrictedSite(Entity gate, GuildSavedData guilds, CallbackInfoReturnable<Boolean> callback) {
        if (callback.getReturnValueZ() && !GateAccessService.autonomousAccess(gate.getServer(), gate)) callback.setReturnValue(false);
    }
}
