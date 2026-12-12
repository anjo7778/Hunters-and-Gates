package com.huntersandgates.mixin;

import com.huntersandgates.progression.NativeStatProjectionConfig;
import com.huntersandgates.progression.UncappedStatChannels;
import com.huntersandgates.society.NpcMonarchProgress;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** NativeGrowthState already checks the verified sovereign identity before calling
 * project(). Keep those callers, their persistence and fatigue owners unchanged.
 * Only derived power is adjusted; no modification to NPC level or career history. */
@Mixin(value = NpcMonarchProgress.class, remap = false)
public abstract class NativeProjectedNpcMonarchMixin {
    @Inject(method = "project(J)J", at = @At("HEAD"), cancellable = true, require = 1, allow = 1)
    private void hg$uncappedSovereignProjection(long baseline, CallbackInfoReturnable<Long> ci) {
        NpcMonarchProgress owner = (NpcMonarchProgress)(Object)this;
        if (NativeStatProjectionConfig.enabled() && owner.bound())
            ci.setReturnValue(UncappedStatChannels.npcProjection(baseline, owner.level()));
    }
}
