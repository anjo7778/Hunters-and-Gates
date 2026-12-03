package com.huntersandgates.transport.service;

/** Optional timestamp carried with an original native vehicle snapshot, without a second vehicle record. */
public interface NativeVehicleClockSample {
    long huntersgates$nativeSnapshotMillis();
}
