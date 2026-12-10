package com.huntersandgates.transport.service;

import com.huntersandgates.integration.WorldIntegrationEvent;
import java.util.LinkedHashSet;
import java.util.Objects;

/** Transport owns the actual saved restrictions; this event adapter is a pure, bounded projection. */
final class IncidentRoadProjection {
    private IncidentRoadProjection() {}

    static void apply(TransportState state, WorldIntegrationEvent.RoadEvent event) {
        Objects.requireNonNull(state);
        Objects.requireNonNull(event);
        switch (event) {
            case WorldIntegrationEvent.IncidentRoadClosure closure -> {
                var cells = new LinkedHashSet<String>();
                long minX = Math.floorDiv((long) closure.x() - closure.radius(), 256L);
                long maxX = Math.floorDiv((long) closure.x() + closure.radius(), 256L);
                long minZ = Math.floorDiv((long) closure.z() - closure.radius(), 256L);
                long maxZ = Math.floorDiv((long) closure.z() + closure.radius(), 256L);
                for (long z = minZ; z <= maxZ; z++)
                    for (long x = minX; x <= maxX; x++) cells.add("cell/" + x + "/" + z);
                state.replaceIncidentClosures(closure.incidentId(), cells);
            }
            case WorldIntegrationEvent.IncidentRoadRelease release ->
                    state.replaceIncidentClosures(release.incidentId(), java.util.Set.of());
        }
    }
}
