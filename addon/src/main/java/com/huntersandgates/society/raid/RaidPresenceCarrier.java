package com.huntersandgates.society.raid;

import net.minecraft.nbt.Tag;

/** Private observation evidence owned by the native Hunter record. */
public interface RaidPresenceCarrier {
    Tag hg$getRaidPresenceEvidence();
    void hg$setRaidPresenceEvidence(Tag evidence);
}
