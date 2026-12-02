package com.huntersandgates.transport.service;

import com.huntersandgates.transport.RoadNetworkPlan.Point;
import com.huntersandgates.transport.roads.RoadConstructionPlan;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class RoadVehicleRouteTest {
    private static final Point ORIGIN = new Point(0, 0), DESTINATION = new Point(1024, 0);

    @Test void existingClosuresSelectAnActualConnectedDetourAndPreserveFrozenGeometry() throws Exception {
        var plan = rectangle(); var router = new RoadVehicleRoute(plan); var snapshot = plan.snapshot();
        var direct = router.route(ORIGIN, DESTINATION).orElseThrow();
        Set<String> closed = Set.of(RoadVehicleRoute.cell(512, 0));
        var detour = router.route(ORIGIN, DESTINATION, closed).orElseThrow();
        assertEquals(1024, direct.distance()); assertEquals(2048, detour.distance());
        assertEquals(List.of(ORIGIN, new Point(0, -512), new Point(1024, -512), DESTINATION), detour.points());
        assertTrue(detour.cells().stream().noneMatch(closed::contains));
        assertEquals(snapshot, plan.snapshot());
        assertEquals(detour.points(), router.restore(detour.references()).orElseThrow().points());
    }

    @Test void midSpanRerouteBacktracksOnTheSameRoadInsteadOfSkippingAClosedSection() throws Exception {
        var plan = rectangle(); var router = new RoadVehicleRoute(plan);
        Set<String> closed = Set.of(RoadVehicleRoute.cell(512, 0));
        var rerouted = router.routeFromRoad(new Point(128, 3), DESTINATION, closed).orElseThrow();
        assertEquals(List.of(new Point(128, 0), ORIGIN, new Point(0, -512), new Point(1024, -512), DESTINATION), rerouted.points());
        assertEquals(2176, rerouted.distance()); assertTrue(rerouted.cells().stream().noneMatch(closed::contains));
        for (int at = 0; at <= rerouted.distance(); at += 16) {
            var sample = rerouted.sample(at, 0);
            assertFalse(plan.surface((int) Math.floor(sample.x()), (int) Math.floor(sample.z())).orElseThrow().shoulder());
        }
        var beyond = router.routeFromRoad(new Point(896, 0), DESTINATION, closed).orElseThrow();
        assertEquals(List.of(new Point(896, 0), DESTINATION), beyond.points());
        assertEquals(128, beyond.distance(), "A closure behind the traveler does not force a return across it");
    }

    @Test void blockedAndOffRoadStartsCannotInventAConnectionOrLoadTerrain() throws Exception {
        var router = new RoadVehicleRoute(rectangle());
        Set<String> closed = Set.of(RoadVehicleRoute.cell(512, 0), RoadVehicleRoute.cell(0, -256));
        assertTrue(router.routeFromRoad(new Point(128, 0), DESTINATION, closed).isEmpty());
        assertTrue(router.routeFromRoad(new Point(512, 0), DESTINATION, closed).isEmpty());
        assertTrue(router.routeFromRoad(new Point(128, 64), DESTINATION, Set.of()).isEmpty());
        assertTrue(router.routeFromRoad(new Point(128, RoadConstructionPlan.HALF_WIDTH + 1), DESTINATION, Set.of()).isEmpty());
        assertTrue(router.routeFromRoad(new Point(128, 0), new Point(2048, 0), Set.of()).isEmpty());
    }

    @Test void remainingRouteRetainsTheCurrentClosureCellButOmitsCellsAlreadyPassed() throws Exception {
        var path = new RoadVehicleRoute(rectangle()).route(ORIGIN, DESTINATION).orElseThrow();
        assertEquals(path.cells(), path.remainingCells(0));
        assertTrue(path.remainingCells(767.25).contains(RoadVehicleRoute.cell(512, 0)));
        assertFalse(path.remainingCells(767.5).contains(RoadVehicleRoute.cell(512, 0)));
        assertEquals(List.of(RoadVehicleRoute.cell(1024, 0)), path.remainingCells(path.distance()));
        var returning = new RoadVehicleRoute(rectangle()).route(DESTINATION, ORIGIN).orElseThrow();
        assertTrue(returning.remainingCells(256.5).contains(RoadVehicleRoute.cell(768, 0)));
        assertFalse(returning.remainingCells(256.75).contains(RoadVehicleRoute.cell(768, 0)));
    }

    @Test void anOpenApronAndCenterlineCannotCrossClosedCellsBetweenThem() throws Exception {
        Point corner = new Point(255, 255), destination = new Point(-769, 255), position = new Point(259, 259);
        var router = new RoadVehicleRoute(rectangle(corner, destination));
        Set<String> closed = Set.of(RoadVehicleRoute.cell(255, 259), RoadVehicleRoute.cell(259, 255));
        assertFalse(closed.contains(RoadVehicleRoute.cell(position.x(), position.z())));
        assertFalse(closed.contains(RoadVehicleRoute.cell(corner.x(), corner.z())));
        assertTrue(router.routeFromRoad(position, destination, Set.of()).isPresent(), "The paved turning apron is a valid ordinary starting position");
        assertTrue(router.route(corner, destination, closed).isPresent(), "The graph beyond the short lane projection remains open");
        assertTrue(router.routeFromRoad(position, destination, closed).isEmpty(), "Neither open endpoint authorizes crossing the closed cells on the apron");
    }

    private static RoadConstructionPlan rectangle() throws Exception { return rectangle(ORIGIN, DESTINATION); }
    private static RoadConstructionPlan rectangle(Point origin, Point destination) throws Exception {
        var points = List.of(origin, destination, new Point(origin.x(), origin.z() - 512), new Point(destination.x(), destination.z() - 512));
        var snapshot = new RoadConstructionPlan.Snapshot(RoadConstructionPlan.POLICY, "a".repeat(64), "b".repeat(64), "c".repeat(64),
                new RoadConstructionPlan.SurveyPolicy(RoadConstructionPlan.SURVEY_POLICY, RoadConstructionPlan.MIN_SURVEY_CELL),
                List.of(), List.of(), List.of(), List.of(), points.stream().map(point -> new RoadConstructionPlan.Vertex(point, 162)).toList(),
                List.of(new RoadConstructionPlan.Span(0, 1), new RoadConstructionPlan.Span(0, 2), new RoadConstructionPlan.Span(1, 3), new RoadConstructionPlan.Span(2, 3)), "d".repeat(64));
        var constructor = RoadConstructionPlan.class.getDeclaredConstructor(RoadConstructionPlan.Snapshot.class); constructor.setAccessible(true);
        return constructor.newInstance(snapshot);
    }
}
