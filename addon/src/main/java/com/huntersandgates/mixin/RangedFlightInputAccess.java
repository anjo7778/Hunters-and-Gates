package com.huntersandgates.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Read the original vanilla jump input; never synthesize a key or jump. */
@Mixin(LivingEntity.class)
public interface RangedFlightInputAccess {
    @Accessor("jumping") boolean huntersgates$nativeJumpInput();
}
