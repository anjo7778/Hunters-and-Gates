package com.huntersandgates.history;

import com.huntersandgates.destruction.DestructionLedger;
import com.huntersandgates.integration.WorldIntegrationEvent.DestructionObserved;
import com.huntersandgates.transport.service.DestructionRoadProjection;
import java.util.Objects;
import java.util.UUID;

/** Authenticated observation of the existing journal, never a repair or incident owner. */
public final class DestructionHistoryProjection {
    public enum Physical { UNAVAILABLE, DAMAGED_AIR, ORIGINAL }
    private DestructionHistoryProjection() {}
    public static CityChronicleSource.Update observe(WorldChronicle history, DestructionLedger ledger,
            DestructionObserved event, UUID region, long cycle, Physical physical) {
        Objects.requireNonNull(history); Objects.requireNonNull(region); Objects.requireNonNull(physical);
        if (!DestructionRoadProjection.current(ledger, event, cycle) || event.abandoned())
            return new CityChronicleSource.Update(false, null);
        var entry = event.entry(); var source = DestructionRoadProjection.source(entry);
        if (physical == Physical.DAMAGED_AIR && entry.status() == DestructionLedger.Status.DAMAGED)
            return CityChronicleSource.repairNeeded(history, source, region, cycle);
        if (physical == Physical.ORIGINAL && ledger.paidRestoration(entry.id()).isPresent())
            return CityChronicleSource.repair(history, source, region, 1, 1, 1, cycle);
        return new CityChronicleSource.Update(false, null);
    }
}
