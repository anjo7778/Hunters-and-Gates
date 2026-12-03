package com.huntersandgates.history;

/** Attached to the existing native Society save, not a replacement world owner. */
public interface ChronicleCarrier {
    ChronicleStorage.Snapshot hg$getChronicleSnapshot();
    void hg$setChronicleSnapshot(ChronicleStorage.Snapshot snapshot);
}
