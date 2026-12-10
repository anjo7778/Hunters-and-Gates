package com.huntersandgates.monster.intelligence.hunter;

import net.minecraft.nbt.Tag;

/** Attachment to the existing native Hunter identity. */
public interface NativeHunterKnowledgeCarrier {
    HunterKnowledge hg$getMonsterKnowledge();
    void hg$setMonsterKnowledge(HunterKnowledge value);
    Tag hg$getQuarantinedMonsterKnowledge();
    void hg$setQuarantinedMonsterKnowledge(Tag value);
}
