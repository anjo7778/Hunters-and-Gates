package com.huntersandgates.mixin;

import net.minecraft.world.level.saveddata.SavedData;
import net.solocraft.dungeon.runtime.DungeonInstanceSavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The original loader, without its computeIfAbsent convenience creating an owner on inspection. */
@Mixin(value = DungeonInstanceSavedData.class, remap = false)
public interface SuppressionInstanceReadAccess {
    @Accessor("FACTORY") static SavedData.Factory<DungeonInstanceSavedData> hg$originalFactory() {
        throw new AssertionError("Original dungeon factory accessor is unavailable");
    }
}
