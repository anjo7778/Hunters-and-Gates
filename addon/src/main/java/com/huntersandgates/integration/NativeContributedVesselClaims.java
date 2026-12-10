package com.huntersandgates.integration;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.api.vessel.VesselRegistry;
import net.solocraft.network.SololevelingModVariables;
import net.solocraft.util.VesselClaimSavedData;

/** Read-only protection for an existing contributed claim during SLR's legacy reconciliation. */
public final class NativeContributedVesselClaims {
    private NativeContributedVesselClaims() {}

    public static boolean ownsCanonicalClaim(ServerPlayer player) {
        if (player == null || player.getServer() == null || !player.getServer().isSameThread()) return false;
        var vessel = VesselRegistry.of(player).orElse(null);
        if (vessel == null || vessel.hasLegacyJobId()
                || VesselRegistry.byId(vessel.id()).orElse(null) != vessel) return false;
        var state = player.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY, null).orElse(null);
        if (state == null || state.JOB != VesselRegistry.CUSTOM_VESSEL_LEGACY_MIRROR
                || !VesselRegistry.storedIdentity(vessel).equals(state.vesselIdentity)
                || !vessel.kind().legacyType().equals(state.vesselType)) return false;

        // SLR 1.3.3 exposes count(), but no owner lookup. Read its public serialized
        // ledger; another owner's claim is never proof that this player owns one.
        var saved = VesselClaimSavedData.get(player.serverLevel()).save(new CompoundTag(), player.registryAccess());
        var claims = saved.getList("Claims", Tag.TAG_COMPOUND);
        String key = "vessel:" + vessel.id();
        boolean owns = false;
        for (int i = 0; i < claims.size(); i++) {
            var claim = claims.getCompound(i);
            if (!claim.hasUUID("Owner") || !player.getUUID().equals(claim.getUUID("Owner"))) continue;
            if (!claim.contains("Key", Tag.TAG_STRING) || !key.equals(claim.getString("Key"))) return false;
            owns = true;
        }
        return owns;
    }
}
