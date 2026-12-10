package com.huntersandgates.citylife;

import com.huntersandgates.integration.WorldIntegrationEvent;
import com.huntersandgates.integration.WorldIntegrationEvents;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;

/** Projects current saved incident state; never creates an incident or dispatches civilians itself. */
final class IncidentIntegrationEvents {
    private IncidentIntegrationEvents() {}

    static WorldIntegrationEvent.RoadEvent roadPolicy(CityLifeState.Incident incident) {
        Objects.requireNonNull(incident);
        if (incident.nativeResolved() || incident.status() == CityLifeState.IncidentStatus.RECOVERY
                || incident.status() == CityLifeState.IncidentStatus.CLOSED)
            return new WorldIntegrationEvent.IncidentRoadRelease(incident.id());
        return new WorldIntegrationEvent.IncidentRoadClosure(incident.id(),
                incident.position().x(), incident.position().z(), 32);
    }

    static void reconcile(MinecraftServer server, CityLifeState.Incident incident) {
        WorldIntegrationEvents.publish(server, roadPolicy(incident));
    }

    static void release(MinecraftServer server, UUID incident) {
        WorldIntegrationEvents.publish(server, new WorldIntegrationEvent.IncidentRoadRelease(incident));
    }
}
