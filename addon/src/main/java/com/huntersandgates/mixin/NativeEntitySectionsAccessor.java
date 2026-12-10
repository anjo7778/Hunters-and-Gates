package com.huntersandgates.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Read-only native registration access, available without optional Society. */
@Mixin(ServerLevel.class)
public interface NativeEntitySectionsAccessor {
    @Accessor("entityManager") PersistentEntitySectionManager<Entity> huntersgates$nativeEntitySections();
}
