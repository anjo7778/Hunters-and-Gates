package com.huntersandgates.monster;

import net.minecraft.nbt.Tag;

/** A marker on the original native Hunter profile, never a duplicate character. */
public interface NativeWithdrawalCarrier {
    Tag hg$getWithdrawal();
    void hg$setWithdrawal(Tag value);
}
