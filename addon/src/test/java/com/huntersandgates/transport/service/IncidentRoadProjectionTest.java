package com.huntersandgates.transport.service;

import com.huntersandgates.integration.WorldIntegrationEvent.IncidentRoadClosure;
import com.huntersandgates.integration.WorldIntegrationEvent.IncidentRoadRelease;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class IncidentRoadProjectionTest {
    @Test void repeatedReconciliationDoesNotDuplicateStateAndOtherOwnersRemainIntact() {
        var state = new TransportState();
        var a = UUID.randomUUID(); var b = UUID.randomUUID();
        state.closeRoad("cell/0/0", true);
        var first = new IncidentRoadClosure(a, 0, 0, 32);
        IncidentRoadProjection.apply(state, first);
        long revision = state.changes();
        IncidentRoadProjection.apply(state, first);
        assertEquals(revision, state.changes());
        assertEquals(Set.of("cell/-1/-1", "cell/0/-1", "cell/-1/0", "cell/0/0"), state.closedRoadEdges());
        IncidentRoadProjection.apply(state, new IncidentRoadClosure(b, 0, 0, 32));
        IncidentRoadProjection.apply(state, new IncidentRoadRelease(a));
        assertEquals(4, state.closedRoadEdges().size());
        IncidentRoadProjection.apply(state, new IncidentRoadRelease(b));
        assertEquals(Set.of("cell/0/0"), state.closedRoadEdges());
        revision = state.changes();
        IncidentRoadProjection.apply(state, new IncidentRoadRelease(b));
        assertEquals(revision, state.changes());
    }

    @Test void changingDesiredFootprintReplacesOnlyThatIncidentAndUsesLongCoordinates() {
        var state = new TransportState(); var id = UUID.randomUUID();
        IncidentRoadProjection.apply(state, new IncidentRoadClosure(id, 0, 0, 0));
        IncidentRoadProjection.apply(state, new IncidentRoadClosure(id, -256, -256, 0));
        assertEquals(Set.of("cell/-1/-1"), state.closedRoadEdges());
        IncidentRoadProjection.apply(state, new IncidentRoadClosure(id, Integer.MAX_VALUE, Integer.MIN_VALUE, 256));
        assertEquals(9, state.closedRoadEdges().size());
        assertTrue(state.closedRoadEdges().contains("cell/8388608/-8388609"));
        assertFalse(state.closedRoadEdges().contains("cell/-1/-1"));
    }

    @Test void capacityFailureCannotPartiallyCloseRoads() {
        var state = new TransportState();
        for (int i = 0; i < 16383; i++) state.closeRoad("manual/" + i, true);
        var before = Set.copyOf(state.closedRoadEdges);
        long revision = state.changes();
        assertThrows(IllegalStateException.class, () ->
                IncidentRoadProjection.apply(state, new IncidentRoadClosure(UUID.randomUUID(), 0, 0, 32)));
        assertEquals(before, state.closedRoadEdges);
        assertEquals(revision, state.changes());
    }

    @Test void invalidProjectionCannotMutateTheLedger() {
        var state = new TransportState(); var id = UUID.randomUUID();
        assertThrows(IllegalArgumentException.class, () -> new IncidentRoadClosure(id, 0, 0, 257));
        assertThrows(IllegalArgumentException.class, () -> state.replaceIncidentClosures(id, Set.of("unrelated")));
        assertTrue(state.closedRoadEdges().isEmpty());
        assertEquals(0, state.changes());
    }
}
