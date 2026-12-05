package com.huntersandgates.society;

/** Optional terminal provenance on the original NPC, independent of growth, powers and Systems. */
public interface NativeDivineEvolutionCarrier {
    NativeDivineEvolutionCodec.Slot hg$getDivineEvolution();
    void hg$setDivineEvolution(NativeDivineEvolutionCodec.Slot slot);
}
