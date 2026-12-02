package com.huntersandgates.society.generation;

/** Implemented only by the native society saved-data mixin. Server-thread use only. */
public interface SocietyGenerationCarrier {
    SocietyGenerationStorage.Snapshot hg$getGenerationSnapshot();

    /** First write for a verified new-world request only; refuses loaded or populated native data. */
    boolean hg$initializeGeneration(SocietyGenerationSettings settings);

    /** Internal native deserializer hook; not a runtime settings mutation API. */
    void hg$restoreGenerationSnapshot(SocietyGenerationStorage.Snapshot snapshot);
}
