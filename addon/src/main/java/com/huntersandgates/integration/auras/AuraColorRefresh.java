package com.huntersandgates.integration.auras;

import java.util.Objects;

/** Bounded observation of one local player's effective color, never an Aura on/off owner. */
public final class AuraColorRefresh {
    private String identity;
    private String palette;

    /** The caller reads native visibility and the native predicted-on value before permitting a resync. */
    public boolean observe(String currentIdentity, String currentPalette, boolean nativeAlreadyOn) {
        Objects.requireNonNull(currentIdentity);
        Objects.requireNonNull(currentPalette);
        boolean changed = palette != null && !palette.equals(currentPalette)
                && (!identity.isEmpty() || !currentIdentity.isEmpty());
        identity = currentIdentity;
        palette = currentPalette;
        return changed && nativeAlreadyOn;
    }

    public void reset() { identity = palette = null; }
}
