package com.huntersandgates.society.mixin;

import com.huntersandgates.monster.trial.AdaptiveTrialRuntime;
import com.huntersandgates.society.gate.AdaptiveTrialSocietyRewards;
import net.minecraft.resources.ResourceLocation;
import net.solocraft.dungeon.DatapackDungeonGateHandler;
import net.solocraft.dungeon.ProceduralDungeonRank;
import net.solocraft.entity.DatapackGateEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** This optional mixin is registered only with Society: an old paid operation cannot be rebound as practice. */
@Pseudo
@Mixin(value = DatapackDungeonGateHandler.class, remap = false)
public abstract class AdaptiveTrialSocietySelectionMixin {
    @Inject(method = "bind(Lnet/solocraft/entity/DatapackGateEntity;Lnet/minecraft/resources/ResourceLocation;Lnet/solocraft/dungeon/ProceduralDungeonRank;)Z",
            at = @At("HEAD"), cancellable = true)
    private static void hg$preserveOriginalPaidOperationBeforeSelection(DatapackGateEntity gate, ResourceLocation dungeon,
            ProceduralDungeonRank rank, CallbackInfoReturnable<Boolean> callback) {
        if (AdaptiveTrialRuntime.isTrial(dungeon) && AdaptiveTrialSocietyRewards.hasOriginalOperation(gate)) callback.setReturnValue(false);
    }
}
