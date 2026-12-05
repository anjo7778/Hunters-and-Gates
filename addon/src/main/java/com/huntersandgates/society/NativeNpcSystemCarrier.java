package com.huntersandgates.society;

import net.minecraft.nbt.Tag;

/** Independent optional state on the same original Hunter profile, never a player attachment. */
public interface NativeNpcSystemCarrier {
    NativeNpcSystemState hg$getNpcSystem();
    void hg$setNpcSystem(NativeNpcSystemState state);
    Tag hg$getQuarantinedNpcSystem();
    void hg$setQuarantinedNpcSystem(Tag original);
}
