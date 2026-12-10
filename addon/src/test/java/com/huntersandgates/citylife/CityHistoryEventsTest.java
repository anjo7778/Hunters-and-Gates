package com.huntersandgates.citylife;

import com.huntersandgates.history.CityChronicleSource;
import com.huntersandgates.integration.WorldIntegrationEvent.IncidentObserved;
import com.huntersandgates.integration.WorldIntegrationEvent.RepairObserved;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class CityHistoryEventsTest {
    @Test void eventMatchesOnlyTheCurrentIncidentStageResolutionIdentityAndCycle() {
        var incident = new CityLifeState.Incident(UUID.randomUUID(), CityLifeState.IncidentKind.GATE_BREAK,
                0, 0, "test", new CityLifeState.Position(0, 64, 0), 1);
        var reported = CityHistoryEvents.snapshot(incident, 2);
        assertEquals(CityChronicleSource.Stage.REPORTED, reported.stage());
        assertTrue(CityHistoryEvents.current(reported, incident, 2));
        assertFalse(CityHistoryEvents.current(reported, incident, 3));
        incident.status = CityLifeState.IncidentStatus.RESPONDING;
        assertFalse(CityHistoryEvents.current(reported, incident, 2));
        var responding = CityHistoryEvents.snapshot(incident, 2);
        incident.nativeResolved = true;
        assertFalse(CityHistoryEvents.current(responding, incident, 2));
        assertFalse(CityHistoryEvents.current(new IncidentObserved(UUID.randomUUID(), 0, 0,
                responding.type(), responding.stage(), true, 2), incident, 2));
        assertTrue(CityHistoryEvents.current(CityHistoryEvents.snapshot(incident, 2), incident, 2));
    }

    @Test void repairObservationRequiresActualRestorationAndExactCumulativeJobState() {
        var p = new CityLifeState.Property("test", "PARK", "Park", 0, 0, 0, 0);
        var blocks = List.of(new CityLifeState.RepairBlock(new CityLifeState.Position(0,64,0), "minecraft:stone", Map.of()),
                new CityLifeState.RepairBlock(new CityLifeState.Position(1,64,0), "minecraft:stone", Map.of()));
        var job = new CityLifeState.RepairJob(UUID.randomUUID(), p.id(), blocks, 1);
        assertNull(CityHistoryEvents.snapshot(p, job, 2));
        job.cursor = 1; // inspected/skipped, not restored
        assertNull(CityHistoryEvents.snapshot(p, job, 2));
        job.restored = 1;
        var partial = CityHistoryEvents.snapshot(p, job, 2);
        assertTrue(CityHistoryEvents.current(partial, p, job, 2));
        job.cursor = 2;
        assertFalse(CityHistoryEvents.current(partial, p, job, 2));
        var finished = CityHistoryEvents.snapshot(p, job, 2);
        assertEquals(1, finished.restored());
        assertEquals(2, finished.total());
        assertTrue(CityHistoryEvents.current(finished, p, job, 2));
        assertFalse(CityHistoryEvents.current(finished, p, job, 3));
        assertFalse(CityHistoryEvents.current(finished, null, job, 2));
        assertThrows(IllegalArgumentException.class,
                () -> new RepairObserved(job.id(), p.id(), 0, 0, 2, 2, 2));
    }
}
