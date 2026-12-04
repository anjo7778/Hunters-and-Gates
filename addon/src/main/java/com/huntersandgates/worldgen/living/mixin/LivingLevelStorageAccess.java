package com.huntersandgates.worldgen.living.mixin;

import net.minecraft.world.level.storage.LevelStorageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(LevelStorageSource.LevelStorageAccess.class)
public interface LivingLevelStorageAccess {
    @Invoker("checkLock")
    void huntersgates$requireLivingWorldLock();
}
