package com.huntersandgates.test.mixin;

import com.huntersandgates.test.NativeEncounterRollbackGameTests;
import com.huntersandgates.test.NativeHiddenEncounterRollbackGameTests;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Test-only baseline after native post-add stabilization, before its success
 * returns to the original activation loop. Inert outside the armed fixture. */
@Mixin(targets = "net.solocraft.dungeon.runtime.DungeonMobLevelAdapter", remap = false)
public abstract class NativeEncounterRollbackSpawnObservationMixin {
    @WrapOperation(method = "spawnExact(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/EntityType;"
            + "Lnet/minecraft/resources/ResourceLocation;Lnet/minecraft/core/BlockPos;F"
            + "Lnet/solocraft/dungeon/runtime/DungeonMobLevelAdapter$SpawnSpec;)"
            + "Lnet/solocraft/dungeon/runtime/DungeonMobLevelAdapter$SpawnResult;",
            at = @At(value = "INVOKE", target = "Lnet/solocraft/dungeon/DungeonMobHealthCompatibilityGuard;"
                    + "stabilize(Lnet/minecraft/world/entity/Entity;)V", remap = false),
            remap = false, require = 1, expect = 1, allow = 1)
    private static void huntersgates$observeOriginalSpawn(Entity entity, Operation<Void> original) {
        original.call(entity);
        NativeEncounterRollbackGameTests.afterNativeSpawnStabilized(entity);
        NativeHiddenEncounterRollbackGameTests.afterNativeSpawnStabilized(entity);
    }
}
