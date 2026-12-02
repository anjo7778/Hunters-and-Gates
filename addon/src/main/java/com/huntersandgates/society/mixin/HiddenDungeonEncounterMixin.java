package com.huntersandgates.society.mixin;

import com.huntersandgates.society.gate.HiddenDungeonService;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.solocraft.dungeon.runtime.DungeonEncounterRuntime", remap = false)
public abstract class HiddenDungeonEncounterMixin {
    @Inject(method = "onLivingDeath", at = @At("RETURN"))
    private static void hg$nativeSealProgress(LivingDeathEvent event, CallbackInfo callback) {
        HiddenDungeonService.afterNativeDeath(event.getEntity());
    }
}
