package com.huntersandgates.history;

import com.huntersandgates.country.CountrySavedData;
import com.huntersandgates.country.CountryServer;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.IntStream;
import net.minecraft.server.MinecraftServer;

/**
 * Shared founding transaction boundary for Phase 3.16. Not an alternate
 * new-world picker and not a retrofit from absent metadata.
 */
public final class FoundingHistoryBridge {
    private FoundingHistoryBridge() {}

    /**
     * Called by the owner-authorized founding transaction after its country
     * plan is available but before native population/age initialization.
     * Preparation is side-effect-free. The caller owns the actual new-world
     * authorization, native roster preflight and saved generation settings.
     */
    public static Optional<WorldChronicle> prepare(MinecraftServer server, HunterSocietySavedData data,
            CountrySavedData countries, int generationVersion, long societySeed, WorldChronicle.Era era) {
        CountryServer.requireThread(server);
        Objects.requireNonNull(data);
        Objects.requireNonNull(countries);
        Objects.requireNonNull(era);
        if (server.isDedicatedServer() || server.getSingleplayerProfile() == null ||
                server.getSingleplayerProfile().getId() == null ||
                generationVersion != WorldChronicle.GENERATION_VERSION ||
                !countries.healthy() || data.isWorldAgeInitialized() || data.getSimulationCycle() != 0 ||
                !data.allProfiles().isEmpty() || !data.allHunterProfiles().isEmpty() || !data.allPlayerProfiles().isEmpty() ||
                ((ChronicleCarrier)(Object)data).hg$getChronicleSnapshot().status() != ChronicleStorage.Status.ABSENT)
            return Optional.empty();
        var geography = countries.state();
        long seed = geography.seed();
        var regions = IntStream.range(0, geography.config().countryCount())
                .mapToObj(id -> CivicChronicleSource.countryRegion(seed, id)).toList();
        return Optional.of(WorldChronicle.newWorld(seed, societySeed, 0, era, regions));
    }

    /**
     * Only the founding owner calls this within its successful initialization
     * transaction. No read/rejoin path calls this method automatically.
     */
    public static boolean installPrepared(MinecraftServer server, HunterSocietySavedData data,
                                          WorldChronicle prepared) {
        CountryServer.requireThread(server);
        if (prepared == null || prepared.migrated() || prepared.pendingCount() != 0 ||
                data.isWorldAgeInitialized() || !data.allHunterProfiles().isEmpty()) return false;
        if (prepared.snapshot().events().stream().anyMatch(e -> e.origin() != WorldChronicle.Origin.BACKSTORY)) return false;
        var carrier = (ChronicleCarrier)(Object)data;
        if (carrier.hg$getChronicleSnapshot().status() != ChronicleStorage.Status.ABSENT) return false;
        carrier.hg$setChronicleSnapshot(ChronicleStorage.Snapshot.configured(prepared));
        data.setDirty();
        return true;
    }
}
