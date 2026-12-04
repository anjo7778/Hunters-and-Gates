package com.huntersandgates.integration;

import java.util.Objects;
import java.util.UUID;

/**
 * Immutable notifications from authoritative owners. No world/entity references,
 * deferred mutations, payment authority or simulated native success in a payload.
 * Delivery is synchronous on the owning server thread; these are current-state
 * projections, not a durable event log.
 */
public sealed interface WorldIntegrationEvent permits WorldIntegrationEvent.IncidentRoadClosure,
        WorldIntegrationEvent.IncidentRoadRelease {
    UUID incidentId();

    /** Current incident still requires its source-scoped transport restriction. */
    record IncidentRoadClosure(UUID incidentId, int x, int z, int radius) implements WorldIntegrationEvent {
        public IncidentRoadClosure {
            Objects.requireNonNull(incidentId, "incidentId");
            if (radius < 0 || radius > 256) throw new IllegalArgumentException("Incident radius outside transport bounds");
        }
    }

    /** Resolution or recovery releases only this incident's restrictions. */
    record IncidentRoadRelease(UUID incidentId) implements WorldIntegrationEvent {
        public IncidentRoadRelease { Objects.requireNonNull(incidentId, "incidentId"); }
    }
}
