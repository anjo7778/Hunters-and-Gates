package com.huntersandgates.progression;

/** Read-only observation inside the original attribute calculation; never persisted or used as a stat owner. */
public interface NativeAttributeProjection {
    record Sample(double unsanitized, double sanitized) {}
    Sample hg$physicalProjection();
}
