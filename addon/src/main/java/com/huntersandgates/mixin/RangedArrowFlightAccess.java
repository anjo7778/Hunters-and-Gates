package com.huntersandgates.mixin;

import net.minecraft.world.entity.projectile.AbstractArrow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Read the actual native flight state; never release or move an arrow. */
@Mixin(AbstractArrow.class)
public interface RangedArrowFlightAccess {
    @Accessor("inGround") boolean huntersgates$arrowInGround();
}
