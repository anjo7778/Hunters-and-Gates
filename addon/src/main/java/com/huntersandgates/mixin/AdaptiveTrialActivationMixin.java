package com.huntersandgates.mixin;

import com.huntersandgates.monster.trial.AdaptiveTrialRuntime;
import net.minecraft.server.level.ServerLevel;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A changed or quarantined new trial cannot activate an additional native wave. */
@Mixin(targets = "net.solocraft.dungeon.runtime.DungeonEncounterRuntime", remap = false)
public abstract class AdaptiveTrialActivationMixin {
    @Inject(method = "activate(Lnet/minecraft/server/level/ServerLevel;Lnet/solocraft/dungeon/runtime/DungeonInstanceSavedData$Instance;Lnet/solocraft/dungeon/runtime/DungeonInstanceSavedData$EncounterState;)Z",
            at = @At("HEAD"), cancellable = true, remap = false)
    private static void hg$verifyFrozenPractice(ServerLevel level, DungeonInstanceSavedData.Instance instance,
            DungeonInstanceSavedData.EncounterState encounter, CallbackInfoReturnable<Boolean> callback) {
        if (AdaptiveTrialRuntime.isTrial(instance) && !AdaptiveTrialRuntime.instanceBlocker(level, instance).isEmpty())
            callback.setReturnValue(false);
    }
}
