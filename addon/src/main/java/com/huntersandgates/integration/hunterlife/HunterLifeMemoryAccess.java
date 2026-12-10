package com.huntersandgates.integration.hunterlife;

import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.Tag;

/** Access to the existing native snapshots; this introduces no second saved-data owner. */
public interface HunterLifeMemoryAccess {
    Map<UUID, Tag> hg$nativeSnapshots();
}
