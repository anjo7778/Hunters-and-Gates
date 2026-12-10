package com.huntersandgates.citylife;

import com.huntersandgates.integration.WorldIntegrationEvent.IncidentRoadClosure;
import com.huntersandgates.integration.WorldIntegrationEvent.IncidentRoadRelease;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class IncidentIntegrationEventsTest {
    @Test void allNativeIncidentKindsProjectTheirExistingPolicyWithoutMutatingTheOwner() {
        for (var kind : CityLifeState.IncidentKind.values()) {
            var id = UUID.randomUUID();
            var incident = new CityLifeState.Incident(id, kind, 0, 0, "test", new CityLifeState.Position(-1, 64, 256), 1);
            var expected = new IncidentRoadClosure(id, -1, 256, 32);
            assertEquals(expected, IncidentIntegrationEvents.roadPolicy(incident));
            assertEquals(CityLifeState.IncidentStatus.REPORTED, incident.status());
            incident.status = CityLifeState.IncidentStatus.EVACUATING;
            assertEquals(expected, IncidentIntegrationEvents.roadPolicy(incident));
            incident.status = CityLifeState.IncidentStatus.RESPONDING;
            assertEquals(expected, IncidentIntegrationEvents.roadPolicy(incident));
            incident.nativeResolved = true;
            assertEquals(new IncidentRoadRelease(id), IncidentIntegrationEvents.roadPolicy(incident));
            incident.nativeResolved = false;
            incident.status = CityLifeState.IncidentStatus.RECOVERY;
            assertEquals(new IncidentRoadRelease(id), IncidentIntegrationEvents.roadPolicy(incident));
            incident.status = CityLifeState.IncidentStatus.CLOSED;
            assertEquals(new IncidentRoadRelease(id), IncidentIntegrationEvents.roadPolicy(incident));
        }
    }
}
