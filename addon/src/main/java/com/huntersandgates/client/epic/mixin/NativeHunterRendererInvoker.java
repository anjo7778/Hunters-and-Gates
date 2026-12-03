package com.huntersandgates.client.epic.mixin;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.solocraft.client.renderer.HunterRenderer;
import net.solocraft.entity.HunterEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Call the transformed native predicates, including optional Society invisibility rules. */
@Mixin(value = HunterRenderer.class, remap = false)
public interface NativeHunterRendererInvoker {
    @Invoker("variantVisible")
    static boolean huntersgates$variantVisible(HunterEntity hunter, EntityDataAccessor<Integer> accessor, int value) {
        throw new AssertionError("Native Hunter renderer invoker was not transformed");
    }

    @Invoker("variantVisibleNoInvis")
    static boolean huntersgates$variantVisibleNoInvis(HunterEntity hunter, EntityDataAccessor<Integer> accessor, int value) {
        throw new AssertionError("Native Hunter renderer invoker was not transformed");
    }
}
