package com.huntersandgates.mixin;

import com.huntersandgates.dungeon.suppression.SuppressionGateRuntime;
import java.util.Collection;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.dungeon.runtime.DungeonRuntimeGenerator;
import net.solocraft.dungeon.runtime.layout.DungeonLayoutTopology;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Recheck after the original five-tick queue, before any new original instance or placement. */
@Mixin(value = DungeonRuntimeGenerator.class, remap = false)
public abstract class SuppressionGeneratorMixin {
    @Inject(method = "generate(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/resources/ResourceLocation;Lnet/minecraft/core/BlockPos;JLjava/util/Collection;Ljava/lang/Integer;Lnet/solocraft/dungeon/runtime/layout/DungeonLayoutTopology;)Lnet/solocraft/dungeon/runtime/DungeonRuntimeGenerator$GenerationResult;",
            at = @At("HEAD"), cancellable = true)
    private static void hg$beforeNewAshglass(ServerLevel level, ResourceLocation dungeon, BlockPos origin, long seed,
            Collection<ServerPlayer> entrants, Integer forced, DungeonLayoutTopology topology,
            CallbackInfoReturnable<DungeonRuntimeGenerator.GenerationResult> callback) {
        String blocker = SuppressionGateRuntime.generationBlocker(level, dungeon, forced, topology);
        if (!blocker.isEmpty()) callback.setReturnValue(new DungeonRuntimeGenerator.GenerationResult(false,
                DungeonRuntimeGenerator.GenerationFailure.INVALID_ARGUMENT, blocker, null, null, null, null, 0, 0, 0, 0));
    }
}
