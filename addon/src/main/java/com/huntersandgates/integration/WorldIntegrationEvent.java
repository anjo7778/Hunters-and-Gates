package com.huntersandgates.integration;

import com.huntersandgates.history.CityChronicleSource.IncidentType;
import com.huntersandgates.history.CityChronicleSource.Stage;
import java.util.Objects;
import java.util.UUID;

/**
 * Immutable notifications from authoritative owners. No world/entity references,
 * deferred mutations, payment authority or simulated native success in a payload.
 * Delivery is synchronous on the owning server thread; these are current-state
 * projections, not a durable event log.
 */
public sealed interface WorldIntegrationEvent permits WorldIntegrationEvent.RoadEvent,
        WorldIntegrationEvent.HistoryEvent, WorldIntegrationEvent.DestructionObserved {
    sealed interface RoadEvent extends WorldIntegrationEvent permits IncidentRoadClosure, IncidentRoadRelease {
        UUID incidentId();
    }
    sealed interface HistoryEvent extends WorldIntegrationEvent permits IncidentObserved, RepairObserved {
        long cycle();
    }

    /** Exact current journal row; consumers re-read ownership, payment and loaded physical evidence. */
    record DestructionObserved(com.huntersandgates.destruction.DestructionLedger.Entry entry,
                               long journalRevision, long cycle, boolean abandoned) implements WorldIntegrationEvent {
        public DestructionObserved {
            Objects.requireNonNull(entry);
            if (journalRevision < 0 || cycle < 0 || abandoned && entry.status()
                    != com.huntersandgates.destruction.DestructionLedger.Status.STAGED)
                throw new IllegalArgumentException("Invalid destruction observation");
        }
    }

    record IncidentRoadClosure(UUID incidentId, int x, int z, int radius) implements RoadEvent {
        public IncidentRoadClosure {
            Objects.requireNonNull(incidentId, "incidentId");
            if (radius < 0 || radius > 256) throw new IllegalArgumentException("Incident radius outside transport bounds");
        }
    }
    record IncidentRoadRelease(UUID incidentId) implements RoadEvent {
        public IncidentRoadRelease { Objects.requireNonNull(incidentId, "incidentId"); }
    }

    /** Current observed stage, not a command to advance the incident. */
    record IncidentObserved(UUID incidentId, int country, int city, IncidentType type,
                            Stage stage, boolean nativeResolved, long cycle) implements HistoryEvent {
        public IncidentObserved {
            Objects.requireNonNull(incidentId);
            Objects.requireNonNull(type);
            Objects.requireNonNull(stage);
            if (country < 0 || country > 31 || city < 0 || city > 8 || cycle < 0)
                throw new IllegalArgumentException("Invalid incident observation");
        }
    }

    /** Cumulative paid physical work. Skipped blocks do not count as restorations. */
    record RepairObserved(UUID jobId, String facilityId, int country, int restored,
                          int cursor, int total, long cycle) implements HistoryEvent {
        public RepairObserved {
            Objects.requireNonNull(jobId);
            Objects.requireNonNull(facilityId);
            if (facilityId.isBlank() || facilityId.length() > 96 || country < 0 || country > 31
                    || restored < 1 || restored > cursor || cursor > total || total > 128 || cycle < 0)
                throw new IllegalArgumentException("Invalid repair observation");
        }
    }
}
