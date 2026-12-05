package com.huntersandgates.society.mixin;

import com.huntersandgates.society.gate.AdaptiveTrialSocietyRewards;
import net.minecraft.world.entity.Entity;
import net.solocraft.guild.GuildSavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.gate.GateWorldRuntime", remap = false)
public abstract class AdaptiveTrialNpcSelectionMixin {
    @Inject(method = "isAvailableForNpcRaid(Lnet/minecraft/world/entity/Entity;Lnet/solocraft/guild/GuildSavedData;)Z",
            at = @At("HEAD"), cancellable = true)
    private static void hg$keepAutonomousGuildRaidsOutsidePractice(Entity gate, GuildSavedData guilds,
            CallbackInfoReturnable<Boolean> callback) {
        if (AdaptiveTrialSocietyRewards.practice(gate)) callback.setReturnValue(false);
    }
}
