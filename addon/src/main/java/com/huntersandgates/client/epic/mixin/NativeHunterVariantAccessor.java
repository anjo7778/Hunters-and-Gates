package com.huntersandgates.client.epic.mixin;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Captured fields in the exact pinned SLR native skin layers, without copying their catalogue. */
@Mixin(targets = {"net.solocraft.client.renderer.HunterRenderer$1", "net.solocraft.client.renderer.HunterRenderer$2"}, remap = false)
public interface NativeHunterVariantAccessor {
    @Accessor("val$accessor") EntityDataAccessor<Integer> huntersgates$variantAccessor();
    @Accessor("val$value") int huntersgates$variantValue();
    @Accessor("val$tex") ResourceLocation huntersgates$variantTexture();
}
