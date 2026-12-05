package com.huntersandgates.society;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.society.DivineTransitGeometry.*;
import static org.junit.jupiter.api.Assertions.*;

/** Geometry controls only. Native generation, current party identity and actual travel require the separate native gate. */
final class DivineTransitGeometryTest {
    private static Volume box(int x0, int z0, int x1, int z1) { return new Volume(x0, 96, z0, x1, 101, z1); }
    private static DivineTransitGeometry corridor() {
        return new DivineTransitGeometry(List.of(box(0, 0, 9, 9), box(16, 0, 25, 9)), List.of(box(8, 3, 17, 5)));
    }

    @Test void recordedCorridorKeepsTransitButCannotBecomeRoomAdmissionOrOutcome() {
        var geometry = corridor();
        assertTrue(geometry.inRoom(4, 97, 4)); assertTrue(geometry.inRoom(20, 97, 4));
        assertFalse(geometry.inRoom(12, 97, 4)); assertTrue(geometry.contains(12, 97, 4));
        assertTrue(geometry.containsSegment(4.5, 97, 4.5, 20.5, 97, 4.5));
        assertTrue(geometry.containsSegment(20.5, 97, 4.5, 4.5, 97, 4.5));
    }

    @Test void outerHullAndShellReservationNeverFillAnUncarvedGap() {
        var geometry = corridor();
        // The enclosing room hull and a typical one-block shell would include these exterior cells.
        assertFalse(geometry.contains(12, 97, 2)); assertFalse(geometry.contains(12, 97, 6));
        assertFalse(geometry.containsSegment(4.5, 97, 1.5, 20.5, 97, 1.5));
        assertFalse(geometry.containsSegment(20.5, 97, 1.5, 4.5, 97, 1.5));
    }

    @Test void recordedTurnMustBeFollowedInsteadOfCuttingDiagonallyThroughTheHull() {
        var geometry = new DivineTransitGeometry(List.of(box(0, 0, 3, 3), box(12, 12, 15, 15)),
                List.of(box(2, 1, 13, 2), box(12, 1, 13, 13)));
        assertFalse(geometry.containsSegment(1.5, 97, 1.5, 13.5, 97, 13.5));
        assertTrue(geometry.containsSegment(1.5, 97, 1.5, 12.5, 97, 1.5));
        assertTrue(geometry.containsSegment(12.5, 97, 1.5, 12.5, 97, 13.5));
        assertTrue(geometry.containsSegment(12.5, 97, 13.5, 13.5, 97, 13.5));
    }

    @Test void exactBlockVolumeEdgesDoNotGrantTheAdjacentExteriorFace() {
        var geometry = corridor();
        assertTrue(geometry.contains(12.5, 97, 5.999999)); assertFalse(geometry.contains(12.5, 97, 6));
        assertFalse(geometry.containsSegment(4.5, 97, 6, 20.5, 97, 6));
        assertTrue(geometry.containsSegment(4.5, 97, 3, 20.5, 97, 3));
        assertFalse(geometry.contains(12, 95, 4)); assertFalse(geometry.contains(12, 102, 4));
    }

    @Test void disconnectedOrForeignConnectionCannotFillThisInstancesMissingSpace() {
        var geometry = new DivineTransitGeometry(corridor().rooms(), List.of(box(100, 3, 120, 5)));
        assertFalse(geometry.contains(12, 97, 4));
        assertFalse(geometry.containsSegment(4.5, 97, 4.5, 20.5, 97, 4.5));
        assertFalse(new DivineTransitGeometry(corridor().rooms(), List.of()).contains(12, 97, 4));
    }

    @Test void adjacentRecordedCellsCoverTheirSharedBoundaryWithoutAnInventedTolerance() {
        var geometry = new DivineTransitGeometry(List.of(box(0, 0, 3, 3), box(7, 0, 10, 3)), List.of(box(4, 1, 6, 2)));
        assertTrue(geometry.containsSegment(2.5, 97, 1.5, 8.5, 97, 1.5));
        assertFalse(new DivineTransitGeometry(geometry.rooms(), List.of(box(5, 1, 6, 2)))
                .containsSegment(2.5, 97, 1.5, 8.5, 97, 1.5));
    }

    @Test void geometryIsAnImmutableBoundedSnapshot() {
        var rooms = new ArrayList<>(corridor().rooms()); var connections = new ArrayList<>(corridor().connections());
        var captured = new DivineTransitGeometry(rooms, connections);
        rooms.clear(); connections.clear(); assertTrue(captured.contains(12, 97, 4));
        assertThrows(UnsupportedOperationException.class, () -> captured.connections().clear());
        assertThrows(IllegalArgumentException.class, () -> new DivineTransitGeometry(List.of(), List.of()));
        assertThrows(IllegalArgumentException.class, () -> new DivineTransitGeometry(Collections.nCopies(MAX_ROOMS + 1, box(0, 0, 1, 1)), List.of()));
        assertThrows(IllegalArgumentException.class, () -> new DivineTransitGeometry(captured.rooms(), Collections.nCopies(MAX_CONNECTIONS + 1, box(0, 0, 1, 1))));
        assertThrows(IllegalArgumentException.class, () -> new Volume(2, 96, 0, 1, 100, 1));
    }

    @Test void nonfiniteAndOutsideZeroLengthSegmentsRemainDenied() {
        var geometry = corridor();
        assertTrue(geometry.containsSegment(12.5, 97, 4.5, 12.5, 97, 4.5));
        assertFalse(geometry.containsSegment(12.5, 97, 8.5, 12.5, 97, 8.5));
        assertFalse(geometry.containsSegment(Double.NaN, 97, 4.5, 4.5, 97, 4.5));
        assertFalse(geometry.containsSegment(4.5, 97, 4.5, Double.POSITIVE_INFINITY, 97, 4.5));
    }
}
