package com.huntersandgates.society;

import net.minecraft.nbt.Tag;

/** Server-private extension on a native character, never on a presence entity. */
public interface NativeGrowthCarrier {
    NativeGrowthState hg$getGrowth();
    void hg$setGrowth(NativeGrowthState growth);
    Tag hg$getQuarantinedGrowth();
    void hg$setQuarantinedGrowth(Tag tag);
    NativePowerState hg$getPowers();
    void hg$setPowers(NativePowerState powers);
    NativePowerMigration hg$getPendingPowers();
    void hg$setPendingPowers(NativePowerMigration migration);
    Tag hg$getQuarantinedPowers();
    void hg$setQuarantinedPowers(Tag tag);
    NativeMonarchState hg$getMonarch();
    void hg$setMonarch(NativeMonarchState state);
    Tag hg$getQuarantinedMonarch();
    void hg$setQuarantinedMonarch(Tag tag);
}
