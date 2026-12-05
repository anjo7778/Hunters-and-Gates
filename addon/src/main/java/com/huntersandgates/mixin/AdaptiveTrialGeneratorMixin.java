package com.huntersandgates.mixin;

import com.huntersandgates.monster.trial.AdaptiveTrialRuntime;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Collection;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import net.solocraft.dungeon.runtime.DungeonRuntimeGenerator;
import net.solocraft.dungeon.runtime.layout.DungeonLayoutTopology;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The original generator remains the sole scale, native identity and placement owner. */
@Mixin(value = DungeonRuntimeGenerator.class, remap = false)
public abstract class AdaptiveTrialGeneratorMixin {
    @Inject(method = "generate(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/resources/ResourceLocation;Lnet/minecraft/core/BlockPos;JLjava/util/Collection;Ljava/lang/Integer;Lnet/solocraft/dungeon/runtime/layout/DungeonLayoutTopology;)Lnet/solocraft/dungeon/runtime/DungeonRuntimeGenerator$GenerationResult;",
            at = @At("HEAD"), cancellable = true, remap = false)
    private static void hg$guardExplicitPracticeOnly(ServerLevel level, ResourceLocation dungeon, BlockPos origin, long seed,
            Collection<ServerPlayer> entrants, Integer forced, DungeonLayoutTopology topology,
            CallbackInfoReturnable<DungeonRuntimeGenerator.GenerationResult> callback) {
        String blocker = AdaptiveTrialRuntime.generatorBlocker(level, dungeon, origin, seed, entrants, forced, topology);
        if (!blocker.isEmpty()) callback.setReturnValue(new DungeonRuntimeGenerator.GenerationResult(false,
                DungeonRuntimeGenerator.GenerationFailure.INVALID_ARGUMENT, blocker, null, null, null, null, 0, 0, 0, 0));
    }

    @WrapOperation(method = "generate(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/resources/ResourceLocation;Lnet/minecraft/core/BlockPos;JLjava/util/Collection;Ljava/lang/Integer;Lnet/solocraft/dungeon/runtime/layout/DungeonLayoutTopology;)Lnet/solocraft/dungeon/runtime/DungeonRuntimeGenerator$GenerationResult;",
            at = @At(value = "INVOKE", target = "Lnet/solocraft/dungeon/runtime/DungeonInstanceSavedData;create(Lnet/minecraft/resources/ResourceLocation;Lnet/minecraft/resources/ResourceKey;JIJ)Lnet/solocraft/dungeon/runtime/DungeonInstanceSavedData$MutationResult;", remap = false), remap = false)
    private static DungeonInstanceSavedData.MutationResult<DungeonInstanceSavedData.Instance> hg$bindOriginalCreation(
            DungeonInstanceSavedData owner, ResourceLocation dungeon, ResourceKey<Level> dimension, long seed, int level, long created,
            Operation<DungeonInstanceSavedData.MutationResult<DungeonInstanceSavedData.Instance>> original) {
        return AdaptiveTrialRuntime.created(owner, dungeon, dimension, seed, level, created,
                original.call(owner, dungeon, dimension, seed, level, created));
    }
}
