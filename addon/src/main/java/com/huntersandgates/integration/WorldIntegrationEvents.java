package com.huntersandgates.integration;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.citylife.CityHistoryEvents;
import com.huntersandgates.transport.service.TransportService;
import java.util.Objects;
import net.minecraft.server.MinecraftServer;
import net.neoforged.fml.ModList;

/**
 * Explicit synchronous event routes. Only reviewed handlers may be added.
 * No unbounded callback registry, cross-world queue, asynchronous replay or
 * secondary persistence. Exceptions are visible to the existing owner;
 * handlers must be idempotent because the owner reconciles its saved state.
 */
public final class WorldIntegrationEvents {
    private WorldIntegrationEvents() {}

    public static void publish(MinecraftServer server, WorldIntegrationEvent event) {
        CountryServer.requireThread(server);
        Objects.requireNonNull(event);
        if (!ModList.get().isLoaded("hunter_society")) return;
        switch (event) {
            case WorldIntegrationEvent.RoadEvent road -> TransportService.applyIncidentRoadEvent(server, road);
            case WorldIntegrationEvent.HistoryEvent history -> CityHistoryEvents.consume(server, history);
            case WorldIntegrationEvent.DestructionObserved destruction ->
                    com.huntersandgates.destruction.DestructionIntegrationEvents.consume(server, destruction);
        }
    }
}
