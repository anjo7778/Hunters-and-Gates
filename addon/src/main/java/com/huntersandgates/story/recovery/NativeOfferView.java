package com.huntersandgates.story.recovery;

import java.util.UUID;

/** Read-only view of an existing pinned SLR offer; never creates player progress. */
public interface NativeOfferView {
    boolean huntersgates$hasInitialOffer(UUID player);
}
