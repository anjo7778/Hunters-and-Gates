package com.huntersandgates.society;

import net.minecraft.nbt.Tag;

/** Server-private extension on a native character, never on a presence entity. */
public interface NativeGrowthCarrier {
    NativeGrowthState hg$getGrowth();
    void hg$setGrowth(NativeGrowthState growth);
    Tag hg$getQuarantinedGrowth();
    void hg$setQuarantinedGrowth(Tag tag);
}
