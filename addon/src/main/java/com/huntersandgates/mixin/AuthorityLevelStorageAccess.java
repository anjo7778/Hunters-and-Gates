package com.huntersandgates.mixin;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The integrated owner's native level.dat must agree with its player file before a consume commits. */
@Mixin(MinecraftServer.class)
public interface AuthorityLevelStorageAccess {
    @Accessor("storageSource") LevelStorageSource.LevelStorageAccess huntersgates$authorityLevelStorage();
}
