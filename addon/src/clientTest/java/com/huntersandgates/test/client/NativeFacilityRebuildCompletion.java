package com.huntersandgates.test.client;

import java.util.concurrent.CompletableFuture;

/** Read-only access to a native task's original return value. No observer future is created. */
public interface NativeFacilityRebuildCompletion {
    CompletableFuture<?> hg$facilityNativeCompletion();
}
