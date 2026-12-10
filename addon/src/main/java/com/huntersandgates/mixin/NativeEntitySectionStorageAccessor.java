package com.huntersandgates.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.entity.EntitySectionStorage;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Reads the existing section map; never creates a section or loads a chunk. */
@Mixin(PersistentEntitySectionManager.class)
public interface NativeEntitySectionStorageAccessor {
    @Accessor("sectionStorage") EntitySectionStorage<Entity> huntersgates$nativeSectionStorage();
}
