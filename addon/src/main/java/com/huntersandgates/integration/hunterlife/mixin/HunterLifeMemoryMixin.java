package com.huntersandgates.integration.hunterlife.mixin;

import com.huntersandgates.integration.hunterlife.HunterLifeMemoryAccess;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.Tag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The exact native save/load already persists these encoded snapshots verbatim. */
@Pseudo
@Mixin(targets = "com.hunterbond.HunterMemory", remap = false)
public interface HunterLifeMemoryMixin extends HunterLifeMemoryAccess {
    @Override @Accessor("map") Map<UUID, Tag> hg$nativeSnapshots();
}
