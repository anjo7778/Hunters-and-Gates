package com.huntersandgates.mixin;

import com.huntersandgates.progression.NativeStatProjectionConfig;
import net.solocraft.util.ManaRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** One native mana basis boundary, covering maximumMana, costBasis and costFor.
 * Flat reservoirs stay outside that basis. Raw HunterStats are not rewritten. */
@Mixin(value = ManaRules.class, remap = false)
public abstract class NativeProjectedManaBasisMixin {
    @ModifyVariable(method = "maximumManaFor(D)D", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 1, allow = 1)
    private static double hg$uncappedManaIntelligence(double intelligence) {
        return NativeStatProjectionConfig.linear(intelligence);
    }
}
