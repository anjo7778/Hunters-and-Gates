package com.huntersandgates.society.generation;

/** Implemented only by the existing native society saved-data mixin. Server-thread use only. */
public interface SocietyGenerationCarrier {
    SocietyGenerationStorage.Snapshot hg$getGenerationSnapshot();
    void hg$setGenerationSnapshot(SocietyGenerationStorage.Snapshot snapshot);
}
