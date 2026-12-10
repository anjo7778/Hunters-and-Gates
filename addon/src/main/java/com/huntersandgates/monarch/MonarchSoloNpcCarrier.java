package com.huntersandgates.monarch;

import net.minecraft.nbt.Tag;

/** A native profile reservation prevents a second home presence during a private trial. */
public interface MonarchSoloNpcCarrier {
    Tag hg$getSoloTrial();
    void hg$setSoloTrial(Tag value);
}
