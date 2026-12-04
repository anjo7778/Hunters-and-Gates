package com.huntersandgates.story.recovery.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Pinned private record, exposed only for a read of its native offer receipt. */
@Mixin(targets = "net.solocraft.util.CartenonProgressSavedData$PlayerProgress", remap = false)
public interface CartenonPlayerProgressAccess {
    @Accessor("gateOffered") boolean huntersgates$gateOffered();
}
