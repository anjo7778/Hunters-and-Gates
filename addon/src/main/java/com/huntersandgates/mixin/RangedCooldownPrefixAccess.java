package com.huntersandgates.mixin;

import net.solocraft.util.CooldownManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Read-only original native clock storage names; no replacement clock. */
@Mixin(value=CooldownManager.class,remap=false)
public interface RangedCooldownPrefixAccess {
    @Accessor("PREFIX") static String expiryPrefix(){throw new AssertionError();}
    @Accessor("FULL_DURATION_PREFIX") static String fullDurationPrefix(){throw new AssertionError();}
}
