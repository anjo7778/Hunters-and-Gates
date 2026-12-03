package com.huntersandgates.society.mixin;

import com.huntersandgates.society.generation.NativeOriginalPopulationGuard;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import net.solocraft.guild.GuildSavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** One native entry point covers initial bootstrap, finalization and operator revival. */
@Pseudo
@Mixin(targets = "com.nexshey.huntersociety.guild.CanonicalHunterRegistry", remap = false)
public abstract class OriginalCanonicalRegistryMixin {
    @Inject(method = "ensureCanonicalHunters(Lnet/solocraft/guild/GuildSavedData;"
            + "Lcom/nexshey/huntersociety/data/HunterSocietySavedData;)I",
            at = @At("HEAD"), cancellable = true)
    private static void huntersgates$protectOriginalIdentities(GuildSavedData guilds, HunterSocietySavedData owner,
            CallbackInfoReturnable<Integer> callback) {
        if (NativeOriginalPopulationGuard.blockCanonicalRegistration(owner)) callback.setReturnValue(0);
    }
}
