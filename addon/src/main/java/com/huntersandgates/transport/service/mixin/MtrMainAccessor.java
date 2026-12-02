package com.huntersandgates.transport.service.mixin;

import org.mtr.MTR;
import org.mtr.core.Main;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = MTR.class, remap = false)
public interface MtrMainAccessor {
    @Accessor("main") static Main huntersgates$main() { throw new AssertionError("Native MTR accessor was not applied"); }
}
