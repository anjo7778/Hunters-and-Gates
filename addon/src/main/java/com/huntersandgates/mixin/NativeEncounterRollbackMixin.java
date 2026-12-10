package com.huntersandgates.mixin;

import com.huntersandgates.integration.NativeEncounterRollback;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData.EncounterState;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData.Instance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "net.solocraft.dungeon.runtime.DungeonEncounterRuntime", remap = false)
public abstract class NativeEncounterRollbackMixin {
    // Pinned SLR 1.3.3 has exactly these two partial-success rollback consumers:
    // marker-count failure and trackMob failure. The original list and consumer
    // still own iteration, removal, exceptions and the later resetProgress.
    @WrapOperation(method = "activate(Lnet/minecraft/server/level/ServerLevel;"
            + "Lnet/solocraft/dungeon/runtime/DungeonInstanceSavedData$Instance;"
            + "Lnet/solocraft/dungeon/runtime/DungeonInstanceSavedData$EncounterState;)Z",
            at = @At(value = "INVOKE", target = "Ljava/util/List;forEach(Ljava/util/function/Consumer;)V",
                    remap = false), remap = false, require = 2, expect = 2, allow = 2)
    private static void huntersgates$originalFailedActivation(List<Mob> successes, Consumer<? super Mob> consumer,
            Operation<Void> original, @Local(argsOnly = true) ServerLevel level,
            @Local(argsOnly = true) Instance instance, @Local(argsOnly = true) EncounterState encounter) {
        original.call(successes, (Consumer<Mob>) body ->
                NativeEncounterRollback.originalConsumer(level, instance, encounter, body, consumer));
    }
}
