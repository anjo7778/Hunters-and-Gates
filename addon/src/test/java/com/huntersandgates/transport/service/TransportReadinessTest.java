package com.huntersandgates.transport.service;

import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.service.TransportState.Mode;
import com.huntersandgates.transport.service.TransportState.Route;
import com.huntersandgates.transport.service.TransportState.ServiceStatus;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class TransportReadinessTest {
    private static final String DIGEST = "a".repeat(64);
    private static final String LINK = "mtr/test";
    private static Route route(String id, String from, String to, Mode mode, int country,
                               long distance, String digest, List<String> references) {
        return new Route(id, from, to, mode, country, distance, 5, 20, 1,
                ServiceStatus.PROVISIONED, digest, references);
    }

    @Test void nativeLinkBindsBothDirectionsAndExactModeForEveryPublicNativeService() {
        for (Mode mode : List.of(Mode.METRO, Mode.REGIONAL_RAIL, Mode.INTERCITY_RAIL,
                Mode.INTERNATIONAL_RAIL, Mode.FERRY, Mode.FLIGHT)) {
            var link = new NativePassengerLink(LINK, "f/0/0/stop/0", "f/1/0/stop/0", mode, 0, 1, 100);
            assertTrue(link.matches(route(LINK+"/0", link.first(), link.second(), mode, 0, 100, DIGEST, List.of(LINK)), DIGEST));
            assertTrue(link.matches(route(LINK+"/1", link.second(), link.first(), mode, 1, 100, DIGEST, List.of(LINK)), DIGEST));
            assertFalse(link.matches(route(LINK+"/0", link.second(), link.first(), mode, 1, 100, DIGEST, List.of(LINK)), DIGEST));
            assertFalse(link.matches(route(LINK+"/0", link.first(), link.second(), mode, 0, 101, DIGEST, List.of(LINK)), DIGEST));
            assertFalse(link.matches(route(LINK+"/0", link.first(), link.second(), mode, 1, 100, DIGEST, List.of(LINK)), DIGEST));
            assertFalse(link.matches(route(LINK+"/0", link.first(), link.second(), mode, 0, 100, "b".repeat(64), List.of(LINK)), DIGEST));
            assertFalse(link.matches(route(LINK+"/0", link.first(), link.second(), Mode.BUS, 0, 100, DIGEST, List.of(LINK)), DIGEST));
            assertFalse(link.matches(route(LINK+"/0", link.first(), link.second(), mode, 0, 100, DIGEST, List.of("mtr/other")), DIGEST));
            assertFalse(link.matches(route("charter/test", link.first(), link.second(), mode, 0, 100, DIGEST, List.of(LINK)), DIGEST));
        }
    }

    @Test void roadProofMustMatchTheExactRouteNotOnlyAReadyCachedPath() {
        var from = new Point(0, 0); var to = new Point(100, 0);
        var r = route("road/test", "f/0/0/bus_stop/0", "f/0/1/bus_stop/0", Mode.BUS, 0, 100, DIGEST, List.of());
        assertTrue(TransportReadiness.matchesRoadGeometry(r, DIGEST, 100, List.of(from, to), from, to));
        assertFalse(TransportReadiness.matchesRoadGeometry(r, DIGEST, 100, List.of(to, from), from, to));
        assertFalse(TransportReadiness.matchesRoadGeometry(r, "b".repeat(64), 100, List.of(from, to), from, to));
        assertFalse(TransportReadiness.matchesRoadGeometry(r, DIGEST, 99, List.of(from, to), from, to));
        assertFalse(TransportReadiness.matchesRoadGeometry(r, DIGEST, 100, List.of(from), from, to));
    }
}
