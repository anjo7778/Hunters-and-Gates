package com.huntersandgates.monster.trial;

import net.minecraft.nbt.CompoundTag;

/** Extension of the original native Instance, with no public raw-data mutation API. */
public interface AdaptiveTrialCarrier {
    AdaptiveTrialSlot hg$adaptiveTrial();
    CompoundTag hg$encodeOriginalInstance();
    void hg$freezeAdaptiveTrial(AdaptiveTrialRuntime.CreationPermit permit);
}
