package com.huntersandgates.society.mixin;

import net.solocraft.entity.HunterEntity;
import org.spongepowered.asm.mixin.Mixin;

/** Apply the checked native-handler compatibility seam after native mixins merge. */
@Mixin(value = HunterEntity.class, priority = 900)
public abstract class FactionHunterIdentityMixin {}
