package com.huntersandgates.mixin;

import com.huntersandgates.monster.trial.AdaptiveTrialRuntime;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.procedures.DungeonDimensionPlayerLeavesDimensionProcedure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Only the post-intro story award is excluded; the original saved anchor, gate close, reset and prune still execute. */
@Mixin(value = DungeonDimensionPlayerLeavesDimensionProcedure.class, remap = false)
public abstract class AdaptiveTrialReturnStoryMixin {
    @Inject(method = "recordStoryDungeonClear(Lnet/minecraft/server/level/ServerPlayer;Ljava/lang/String;Ljava/util/Optional;)V",
            at = @At("HEAD"), cancellable = true, remap = false)
    private static void hg$practiceIsNotAStoryDungeonClear(ServerPlayer player, String dungeonTag,
            Optional<DungeonInstanceSavedData.Instance> instance, CallbackInfo callback) {
        if (instance != null && instance.filter(AdaptiveTrialRuntime::isTrial).isPresent()) callback.cancel();
    }
}
