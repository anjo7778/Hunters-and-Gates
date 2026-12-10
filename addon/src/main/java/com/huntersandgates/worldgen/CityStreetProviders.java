package com.huntersandgates.worldgen;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.worldgen.lostcities.LostCitiesIntegration;
import com.huntersandgates.worldgen.lostcities.LostCitiesStreetProvider;
import net.minecraft.server.level.ServerLevel;

/**
 * Common-safe provider selection. The only production provider presently
 * admitted is the exact pinned Lost Cities runtime. Do not resolve its native
 * geometry helpers before the existing optional-runtime readiness check.
 * An absent provider is not an empty or successful physical city.
 */
public final class CityStreetProviders {
    private CityStreetProviders() {}

    public static boolean available() {
        return LostCitiesIntegration.available();
    }

    public static CityStreetProvider selected(ServerLevel level) {
        CountryServer.requireThread(level.getServer());
        requireAvailable();
        return new LostCitiesStreetProvider(level.dimension().location().toString(),
                LostCitiesIntegration.selectedProfile(level));
    }

    /** Preserve infrastructure's explicit owned-profile planning semantics. */
    public static CityStreetProvider owned(ServerLevel level) {
        CountryServer.requireThread(level.getServer());
        requireAvailable();
        return new LostCitiesStreetProvider(level.dimension().location().toString(),
                LostCitiesIntegration.PROFILE);
    }

    private static void requireAvailable() {
        if (!available()) throw new IllegalStateException("Reviewed city street provider is unavailable");
    }
}
