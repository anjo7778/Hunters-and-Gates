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

    /** Per-world admission: an unrelated installed provider cannot authorize streets. */
    public static boolean available(ServerLevel level) {
        CountryServer.requireThread(level.getServer());
        var published=com.huntersandgates.worldgen.provider.CityProviderServer.publishedProvider(level);
        if(published.isPresent())return published.orElseThrow().planning(level).filter(value->value.fullInfrastructure(level)).isPresent();
        if(com.huntersandgates.worldgen.provider.CityGenerationProviders.forWorld(level).isPresent())return false;
        return available();
    }

    private static CityStreetProvider planned(ServerLevel level) {
        var published=com.huntersandgates.worldgen.provider.CityProviderServer.publishedProvider(level);
        if(published.isEmpty())return null;
        var planning=published.orElseThrow().planning(level).filter(value->value.fullInfrastructure(level))
                .orElseThrow(()->new IllegalStateException("Bound native profile does not authorize construction street inputs"));
        return new PlannedCityStreetProvider(planning.policy(),WorldCityServer.planFor(level).orElseThrow(),
                WorldCityServer.terrainFor(level).orElseThrow());
    }

    public static CityStreetProvider selected(ServerLevel level) {
        CountryServer.requireThread(level.getServer());
        var nativeProvider=planned(level);if(nativeProvider!=null)return nativeProvider;
        if(com.huntersandgates.worldgen.provider.CityGenerationProviders.forWorld(level).isPresent())
            throw new IllegalStateException("Unbound native world cannot acquire legacy streets");
        requireAvailable();
        return new LostCitiesStreetProvider(level.dimension().location().toString(),
                LostCitiesIntegration.selectedProfile(level));
    }

    /** Preserve infrastructure's explicit owned-profile planning semantics. */
    public static CityStreetProvider owned(ServerLevel level) {
        CountryServer.requireThread(level.getServer());
        var nativeProvider=planned(level);if(nativeProvider!=null)return nativeProvider;
        if(com.huntersandgates.worldgen.provider.CityGenerationProviders.forWorld(level).isPresent())
            throw new IllegalStateException("Unbound native world cannot acquire legacy streets");
        requireAvailable();
        return new LostCitiesStreetProvider(level.dimension().location().toString(),
                LostCitiesIntegration.PROFILE);
    }

    private static void requireAvailable() {
        if (!available()) throw new IllegalStateException("Reviewed city street provider is unavailable");
    }
}
