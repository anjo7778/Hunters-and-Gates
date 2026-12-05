package com.huntersandgates.integration;

import com.huntersandgates.mixin.NativeEntitySectionsAccessor;
import com.huntersandgates.mixin.NativeEntitySectionStorageAccessor;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

/** Exact current native ownership, including a registered HIDDEN section.
 * Public entity lookup exposes only tracked bodies. These reads require both
 * the native known UUID and the same object in its existing current section. */
public final class NativeEntityRegistration {
    public static boolean contains(ServerLevel level, Entity body) {
        if (level == null || body == null || body.level() != level || !level.getServer().isSameThread()
                || !(level instanceof NativeEntitySectionsAccessor access)) return false;
        Entity visible = level.getEntity(body.getUUID());
        if (visible != null && visible != body) return false;
        var manager = access.huntersgates$nativeEntitySections();
        if (!manager.isLoaded(body.getUUID()) || !(manager instanceof NativeEntitySectionStorageAccessor sections)) return false;
        var section = sections.huntersgates$nativeSectionStorage().getSection(SectionPos.asLong(body.blockPosition()));
        return section != null && section.getEntities().anyMatch(member -> member == body);
    }

    private NativeEntityRegistration() {}
}
