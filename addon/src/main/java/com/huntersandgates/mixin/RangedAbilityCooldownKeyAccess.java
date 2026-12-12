package com.huntersandgates.mixin;

import net.solocraft.api.AbilityCooldowns;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Read the pinned native ability-key owner instead of inventing another key. */
@Mixin(value=AbilityCooldowns.class,remap=false)
public interface RangedAbilityCooldownKeyAccess {
    @Invoker("key") static String nativeKey(String namespace,String path){throw new AssertionError();}
}
