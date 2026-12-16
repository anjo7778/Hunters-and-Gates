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

    /** Only for the exact fresh object, synchronously bracketing its first add.
     * A lookup miss on a recovered save, in an unloaded chunk or after removal
     * is never proof that a provider did not take custody. */
    public static boolean unpublished(ServerLevel level, Entity body) {
        if (level == null || body == null || body.level() != level || !level.getServer().isSameThread()
                || !(level instanceof NativeEntitySectionsAccessor access)
                || body.isRemoved() || body.isAddedToLevel() || !level.hasChunkAt(body.blockPosition())
                || !level.isPositionEntityTicking(body.blockPosition()) || level.getEntity(body.getUUID()) != null) return false;
        var manager = access.huntersgates$nativeEntitySections();
        if (manager.isLoaded(body.getUUID()) || !(manager instanceof NativeEntitySectionStorageAccessor storage)) return false;
        var section = storage.huntersgates$nativeSectionStorage().getSection(SectionPos.asLong(body.blockPosition()));
        return section == null || section.getEntities().noneMatch(e -> e == body || e.getUUID().equals(body.getUUID()));
    }

    private NativeEntityRegistration() {}
}
