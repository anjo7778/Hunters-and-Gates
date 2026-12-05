package com.huntersandgates.mixin;

import com.huntersandgates.monster.trial.AdaptiveTrialRuntime;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.solocraft.dungeon.ProceduralDungeonRank;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Excludes only the explicit practice identity from the original automatic candidate list. */
@Mixin(targets = "net.solocraft.util.GateSpawnerUtil", remap = false)
public abstract class AdaptiveTrialAutomaticGateMixin {
    @Inject(method = "eligibleDatapackDungeons(ZLnet/solocraft/dungeon/ProceduralDungeonRank;)Ljava/util/List;",
            at = @At("RETURN"), cancellable = true, remap = false)
    private static void hg$keepPracticeManual(boolean red, ProceduralDungeonRank rank,
                                               CallbackInfoReturnable<List<ResourceLocation>> callback) {
        var original = callback.getReturnValue();
        if (original.stream().anyMatch(AdaptiveTrialRuntime::isTrial))
            callback.setReturnValue(original.stream().filter(id -> !AdaptiveTrialRuntime.isTrial(id)).toList());
    }
}
