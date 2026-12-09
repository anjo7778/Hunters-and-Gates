package com.huntersandgates.monarch;

import java.util.UUID;

/** Read-only membership query on the existing native ledger; exposes neither its map nor mutations. */
public interface NativeVesselClaimView {
    boolean hg$holdsClaim(String key, UUID owner);
    boolean hg$hasAnyClaim(UUID owner);
    java.util.Set<UUID> hg$claimHolders(String key);
    java.util.Set<String> hg$claimKeys(UUID owner);
}
