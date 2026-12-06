package com.huntersandgates.mixin;

import com.huntersandgates.monarch.NativeVesselClaimView;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.UUID;
import net.solocraft.util.VesselClaimSavedData;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** Bounded lookup in the sole native claim owner; no copy, cache or second ownership ledger. */
@Mixin(value = VesselClaimSavedData.class, remap = false)
abstract class VesselClaimsMixin implements NativeVesselClaimView {
    @Shadow @Final private Map<String, LinkedHashSet<UUID>> claims;

    @Override public boolean hg$holdsClaim(String key, UUID owner) {
        var holders = claims.get(key);
        return holders != null && holders.contains(owner);
    }

    @Override public boolean hg$hasAnyClaim(UUID owner) {
        return claims.values().stream().anyMatch(holders -> holders.contains(owner));
    }
}
