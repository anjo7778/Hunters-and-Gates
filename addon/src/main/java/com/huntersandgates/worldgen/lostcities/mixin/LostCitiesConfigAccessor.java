package com.huntersandgates.worldgen.lostcities.mixin;

import java.util.List;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Reads the exact supported runtime's configured IDs without altering its global cache. */
@Pseudo
@Mixin(targets = "mcjty.lostcities.setup.Config", remap = false)
public interface LostCitiesConfigAccessor {
    @Accessor(value = "AVOID_STRUCTURES", remap = false)
    static ModConfigSpec.ConfigValue<List<? extends String>> huntersgates$avoidStructures() {
        throw new AssertionError("Lost Cities configuration accessor was not transformed");
    }
}
