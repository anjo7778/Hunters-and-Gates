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
    @Inject(method = "onLivingDeath", at = @At("HEAD"))
    private static void hg$observeNativeMaterialSource(LivingDeathEvent event, CallbackInfo callback) {
        if(net.neoforged.fml.ModList.get().isLoaded("hunter_society"))
            com.huntersandgates.immersion.NativeDungeonMaterialWork.beforeNativeDeath(event);
    }
    @Inject(method = "onLivingDeath", at = @At("RETURN"))
    private static void hg$nativeSealProgress(LivingDeathEvent event, CallbackInfo callback) {
        HiddenDungeonService.afterNativeDeath(event.getEntity());
    }
}
