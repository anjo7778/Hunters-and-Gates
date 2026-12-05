package com.huntersandgates.transport.vehicle.mixin;

import mcinterface1211.WrapperItemStack;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** The exact native wrapper, without copying or interpreting its private NBT implementation. */
@Mixin(value = WrapperItemStack.class, remap = false)
public interface MtsItemStackAccess {
    @Invoker("<init>")
    static WrapperItemStack hg$wrap(ItemStack stack) { throw new AssertionError("MTS item wrapper invoker did not apply"); }

    @Accessor("stack") ItemStack hg$stack();
}
